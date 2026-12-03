import fs from 'node:fs/promises';
import path from 'node:path';
import sharp from 'sharp';
import exifr from 'exifr';
import { SUPPORTED_MEDIA_EXTENSIONS, SUPPORTED_VIDEO_EXTENSIONS } from '../config.js';
import { getDb, getSetting } from '../db/database.js';
import { loadSharpInput } from './thumbnails.js';

export interface ScanProgress {
  scanning: boolean;
  folderId: number | null;
  folderName: string;
  totalFiles: number;
  processedFiles: number;
  addedFiles: number;
  updatedFiles: number;
  removedFiles: number;
  phase: 'idle' | 'discovering' | 'analyzing' | 'clustering' | 'done' | 'error';
  error?: string;
}

const scanState: ScanProgress = {
  scanning: false,
  folderId: null,
  folderName: '',
  totalFiles: 0,
  processedFiles: 0,
  addedFiles: 0,
  updatedFiles: 0,
  removedFiles: 0,
  phase: 'idle',
};

export function getScanProgress(): ScanProgress {
  return { ...scanState };
}

/**
 * Computes a 64-bit difference hash (dHash) as a 16-char hex string,
 * plus Laplacian sharpness variance & exposure balance score.
 */
export async function analyzeImageMetrics(srcPath: string): Promise<{
  width: number;
  height: number;
  dhash: string;
  sharpness: number;
  exposureScore: number;
  qualityScore: number;
}> {
  const input = await loadSharpInput(srcPath);
  const img = sharp(input, { failOn: 'none' }).rotate();
  const meta = await img.metadata();
  const width = meta.width || 0;
  const height = meta.height || 0;

  // 1) dHash on 9x8 grayscale
  const dhashBuf = await sharp(input, { failOn: 'none' })
    .rotate()
    .grayscale()
    .resize(9, 8, { fit: 'fill' })
    .raw()
    .toBuffer();

  let bits = 0n;
  for (let y = 0; y < 8; y++) {
    for (let x = 0; x < 8; x++) {
      const left = dhashBuf[y * 9 + x];
      const right = dhashBuf[y * 9 + x + 1];
      bits = (bits << 1n) | (left > right ? 1n : 0n);
    }
  }
  const dhash = bits.toString(16).padStart(16, '0');

  // 2) Sharpness (3x3 Laplacian variance) & Exposure on 160x160 grayscale
  const { data: gray, info } = await sharp(input, { failOn: 'none' })
    .rotate()
    .grayscale()
    .resize(160, 160, { fit: 'inside', withoutEnlargement: true })
    .raw()
    .toBuffer({ resolveWithObject: true });

  const w = info.width;
  const h = info.height;
  let lapSum = 0;
  let lapSqSum = 0;
  let count = 0;

  for (let y = 1; y < h - 1; y++) {
    for (let x = 1; x < w - 1; x++) {
      const c = gray[y * w + x];
      const lap =
        gray[(y - 1) * w + x] +
        gray[(y + 1) * w + x] +
        gray[y * w + (x - 1)] +
        gray[y * w + (x + 1)] -
        4 * c;
      lapSum += lap;
      lapSqSum += lap * lap;
      count++;
    }
  }

  const meanLap = count > 0 ? lapSum / count : 0;
  const sharpness = count > 0 ? Math.max(0, lapSqSum / count - meanLap * meanLap) : 0;

  // Exposure: reward balanced mean brightness near 128 and penalize clipped pixels
  let brightSum = 0;
  let clipped = 0;
  for (let i = 0; i < gray.length; i++) {
    const v = gray[i];
    brightSum += v;
    if (v <= 8 || v >= 247) clipped++;
  }
  const meanBright = gray.length > 0 ? brightSum / gray.length : 128;
  const clippedRatio = gray.length > 0 ? clipped / gray.length : 0;
  const exposureScore = Math.max(
    0,
    Math.min(100, 100 - Math.abs(meanBright - 128) * 0.55 - clippedRatio * 80)
  );

  // Resolution bonus (up to 15 pts)
  const megapixels = (width * height) / 1_000_000;
  const resScore = Math.min(15, Math.sqrt(Math.max(0, megapixels)) * 4);
  // Normalize sharpness logarithmically so crisp photos clearly beat blurry ones
  const sharpNorm = Math.min(70, Math.log10(sharpness + 1) * 20);
  const qualityScore = Number((sharpNorm + exposureScore * 0.15 + resScore).toFixed(2));

  return { width, height, dhash, sharpness: Number(sharpness.toFixed(2)), exposureScore: Number(exposureScore.toFixed(2)), qualityScore };
}

export function hammingDistanceHex64(a: string, b: string): number {
  if (!a || !b || a.length !== 16 || b.length !== 16) return 64;
  let x = BigInt('0x' + a) ^ BigInt('0x' + b);
  let dist = 0;
  while (x > 0n) {
    x &= x - 1n;
    dist++;
  }
  return dist;
}

function detectScreenshot(
  filename: string,
  ext: string,
  cameraMake: string,
  cameraModel: string,
  width: number,
  height: number
): boolean {
  const lower = filename.toLowerCase();
  if (
    lower.includes('screenshot') ||
    lower.includes('screen shot') ||
    lower.includes('截屏') ||
    lower.includes('截图') ||
    lower.startsWith('wx_camera_') === false && lower.startsWith('snipaste')
  ) {
    return true;
  }
  // PNG without camera EXIF and typical phone/desktop aspect ratio
  if (ext === '.png' && !cameraMake && !cameraModel && width > 0 && height > 0) {
    const ratio = Math.max(width, height) / Math.min(width, height);
    if ((ratio >= 1.55 && ratio <= 2.3) || (width >= 1000 && height >= 600)) {
      return true;
    }
  }
  return false;
}

async function discoverImages(dir: string, out: string[] = []): Promise<string[]> {
  const entries = await fs.readdir(dir, { withFileTypes: true }).catch(() => []);
  for (const entry of entries) {
    if (entry.name.startsWith('.') || entry.name === 'node_modules' || entry.name === '.flipyear-trash') {
      continue;
    }
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      await discoverImages(full, out);
    } else if (entry.isFile()) {
      const ext = path.extname(entry.name).toLowerCase();
      if (SUPPORTED_MEDIA_EXTENSIONS.has(ext)) {
        out.push(full);
      }
    }
  }
  return out;
}

const YEAR_ACCENTS = [
  '#C84B31', // 朱砂红
  '#2D5A4C', // 松林绿
  '#3B5998', // 靛青蓝
  '#B87333', // 琥珀铜
  '#7A4988', // 暮光紫
  '#8C4A32', // 陶土棕
  '#2E6F73', // 青瓷色
];

export function ensureYearbooksForActivePhotos(): void {
  const db = getDb();
  const years = db
    .prepare(`SELECT DISTINCT year FROM photos WHERE status = 'active' ORDER BY year DESC`)
    .all() as Array<{ year: number }>;

  const upsert = db.prepare(
    `INSERT OR IGNORE INTO yearbooks (year, title, accent_color) VALUES (?, ?, ?)`
  );
  for (const { year } of years) {
    const accent = YEAR_ACCENTS[Math.abs(year) % YEAR_ACCENTS.length];
    upsert.run(year, `我的 ${year}`, accent);
  }
}

/**
 * Clusters active photos into burst/similar stacks using time window + dHash Hamming distance.
 */
export function recomputeSimilarStacks(): number {
  const db = getDb();
  const threshold = Number(getSetting('similarity_threshold', '10')) || 10;
  const windowMs = (Number(getSetting('similarity_window_sec', '180')) || 180) * 1000;

  const photos = db
    .prepare(
      `SELECT id, year, month, taken_at, dhash
       FROM photos
       WHERE status = 'active' AND COALESCE(media_type, 'image') = 'image' AND dhash != ''
       ORDER BY taken_at ASC, id ASC`
    )
    .all() as Array<{
    id: number;
    year: number;
    month: number;
    taken_at: number;
    dhash: string;
  }>;

  db.prepare(`UPDATE photos SET stack_id = NULL WHERE status = 'active'`).run();

  // Union-find clustering within sliding time window
  const parent = new Map<number, number>();
  for (const p of photos) parent.set(p.id, p.id);

  const find = (x: number): number => {
    let r = x;
    while (parent.get(r) !== r) r = parent.get(r)!;
    let curr = x;
    while (curr !== r) {
      const next = parent.get(curr)!;
      parent.set(curr, r);
      curr = next;
    }
    return r;
  };
  const union = (a: number, b: number) => {
    const ra = find(a);
    const rb = find(b);
    if (ra !== rb) parent.set(rb, ra);
  };

  for (let i = 0; i < photos.length; i++) {
    const a = photos[i];
    for (let j = i + 1; j < photos.length; j++) {
      const b = photos[j];
      if (b.taken_at - a.taken_at > windowMs) break;
      if (a.year !== b.year || a.month !== b.month) continue;
      if (hammingDistanceHex64(a.dhash, b.dhash) <= threshold) {
        union(a.id, b.id);
      }
    }
  }

  const groups = new Map<number, Array<{ id: number; year: number; month: number }>>();
  for (const p of photos) {
    const root = find(p.id);
    if (!groups.has(root)) groups.set(root, []);
    groups.get(root)!.push(p);
  }

  const updateStack = db.prepare(`UPDATE photos SET stack_id = ? WHERE id = ?`);
  let stackCount = 0;

  db.exec('BEGIN');
  try {
    for (const [, members] of groups) {
      if (members.length < 2) continue;
      stackCount++;
      const first = members[0];
      const stackKey = `${first.year}-${String(first.month).padStart(2, '0')}-stk-${first.id}`;
      for (const m of members) {
        updateStack.run(stackKey, m.id);
      }
    }
    db.exec('COMMIT');
  } catch (err) {
    db.exec('ROLLBACK');
    throw err;
  }

  return stackCount;
}

export async function scanFolder(folderId: number): Promise<ScanProgress> {
  if (scanState.scanning) {
    return getScanProgress();
  }

  const db = getDb();
  const folder = db
    .prepare('SELECT id, path, name FROM folders WHERE id = ?')
    .get(folderId) as { id: number; path: string; name: string } | undefined;

  if (!folder) {
    throw new Error('文件夹不存在');
  }

  Object.assign(scanState, {
    scanning: true,
    folderId: folder.id,
    folderName: folder.name,
    totalFiles: 0,
    processedFiles: 0,
    addedFiles: 0,
    updatedFiles: 0,
    removedFiles: 0,
    phase: 'discovering',
    error: undefined,
  });

  try {
    const files = await discoverImages(folder.path);
    scanState.totalFiles = files.length;
    scanState.phase = 'analyzing';

    const existingRows = db
      .prepare(`SELECT id, path, size_bytes, mtime_ms, status FROM photos WHERE folder_id = ?`)
      .all(folder.id) as Array<{
      id: number;
      path: string;
      size_bytes: number;
      mtime_ms: number;
      status: string;
    }>;

    const existingMap = new Map(existingRows.map((r) => [r.path, r]));
    const discoveredSet = new Set(files);

    const insertPhoto = db.prepare(`
      INSERT INTO photos (
        folder_id, path, filename, ext, size_bytes, mtime_ms,
        taken_at, year, month, day, width, height,
        camera_make, camera_model, is_screenshot, media_type, duration_ms,
        dhash, sharpness, exposure_score, quality_score, status
      ) VALUES (
        ?, ?, ?, ?, ?, ?,
        ?, ?, ?, ?, ?, ?,
        ?, ?, ?, ?, ?,
        ?, ?, ?, ?, 'active'
      )
    `);

    const updatePhoto = db.prepare(`
      UPDATE photos SET
        size_bytes = ?, mtime_ms = ?, taken_at = ?, year = ?, month = ?, day = ?,
        width = ?, height = ?, camera_make = ?, camera_model = ?, is_screenshot = ?,
        media_type = ?, duration_ms = ?,
        dhash = ?, sharpness = ?, exposure_score = ?, quality_score = ?, status = 'active'
      WHERE id = ?
    `);

    for (const filePath of files) {
      try {
        const stat = await fs.stat(filePath);
        const mtimeMs = Math.round(stat.mtimeMs);
        const existing = existingMap.get(filePath);

        if (
          existing &&
          existing.status === 'active' &&
          existing.size_bytes === stat.size &&
          existing.mtime_ms === mtimeMs
        ) {
          scanState.processedFiles++;
          continue;
        }

        const filename = path.basename(filePath);
        const ext = path.extname(filename).toLowerCase();
        const isVideo = SUPPORTED_VIDEO_EXTENSIONS.has(ext);
        const mediaType = isVideo ? 'video' : 'image';

        // Parse EXIF date & camera info (images only)
        let takenDate = stat.birthtimeMs > 0 && stat.birthtimeMs < stat.mtimeMs
          ? new Date(stat.birthtimeMs)
          : new Date(stat.mtimeMs);
        let cameraMake = '';
        let cameraModel = '';

        if (!isVideo) {
          try {
            const exif = await exifr.parse(filePath, {
              pick: ['DateTimeOriginal', 'CreateDate', 'ModifyDate', 'Make', 'Model'],
            });
            if (exif) {
              const dt = exif.DateTimeOriginal || exif.CreateDate || exif.ModifyDate;
              if (dt instanceof Date && !Number.isNaN(dt.getTime())) {
                takenDate = dt;
              }
              if (typeof exif.Make === 'string') cameraMake = exif.Make.trim();
              if (typeof exif.Model === 'string') cameraModel = exif.Model.trim();
            }
          } catch {
            // Non-EXIF image (e.g. PNG/WebP/GIF)
          }
        }

        let metrics = {
          width: isVideo ? 1920 : 0,
          height: isVideo ? 1080 : 0,
          dhash: '',
          sharpness: 0,
          exposureScore: 50,
          qualityScore: isVideo ? 45 : 20,
        };
        if (!isVideo) {
          try {
            metrics = await analyzeImageMetrics(filePath);
          } catch {
            // Keep fallback metrics if image decode fails
          }
        }

        const isScreenshot = isVideo
          ? 0
          : detectScreenshot(
              filename,
              ext,
              cameraMake,
              cameraModel,
              metrics.width,
              metrics.height
            )
            ? 1
            : 0;

        // Rough duration estimate for video if metadata unavailable (~2.5 MB/s)
        const durationMs = isVideo ? Math.max(3000, Math.round((stat.size / (2.5 * 1024 * 1024)) * 1000)) : 0;

        const takenAt = takenDate.getTime();
        const year = takenDate.getFullYear();
        const month = takenDate.getMonth() + 1;
        const day = takenDate.getDate();

        if (existing) {
          updatePhoto.run(
            stat.size,
            mtimeMs,
            takenAt,
            year,
            month,
            day,
            metrics.width,
            metrics.height,
            cameraMake,
            cameraModel,
            isScreenshot,
            mediaType,
            durationMs,
            metrics.dhash,
            metrics.sharpness,
            metrics.exposureScore,
            metrics.qualityScore,
            existing.id
          );
          scanState.updatedFiles++;
        } else {
          insertPhoto.run(
            folder.id,
            filePath,
            filename,
            ext,
            stat.size,
            mtimeMs,
            takenAt,
            year,
            month,
            day,
            metrics.width,
            metrics.height,
            cameraMake,
            cameraModel,
            isScreenshot,
            mediaType,
            durationMs,
            metrics.dhash,
            metrics.sharpness,
            metrics.exposureScore,
            metrics.qualityScore
          );
          scanState.addedFiles++;
        }
      } catch {
        // skip unreadable file
      }
      scanState.processedFiles++;
    }

    // Remove records of active files that disappeared on disk
    const deleteStmt = db.prepare(`DELETE FROM photos WHERE id = ?`);
    for (const existing of existingRows) {
      if (existing.status === 'active' && !discoveredSet.has(existing.path)) {
        deleteStmt.run(existing.id);
        scanState.removedFiles++;
      }
    }

    scanState.phase = 'clustering';
    recomputeSimilarStacks();
    ensureYearbooksForActivePhotos();

    const activeCount = (
      db
        .prepare(`SELECT COUNT(*) as c FROM photos WHERE folder_id = ? AND status = 'active'`)
        .get(folder.id) as { c: number }
    ).c;

    db.prepare(`UPDATE folders SET last_scanned_at = ?, photo_count = ? WHERE id = ?`).run(
      Date.now(),
      activeCount,
      folder.id
    );

    scanState.phase = 'done';
  } catch (err) {
    scanState.phase = 'error';
    scanState.error = (err as Error).message;
  } finally {
    scanState.scanning = false;
  }

  return getScanProgress();
}

export async function scanAllFolders(): Promise<void> {
  const db = getDb();
  const folders = db.prepare('SELECT id FROM folders ORDER BY id ASC').all() as Array<{
    id: number;
  }>;
  for (const f of folders) {
    await scanFolder(f.id);
  }
}
