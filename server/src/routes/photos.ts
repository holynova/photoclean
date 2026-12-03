import type { FastifyInstance } from 'fastify';
import fs from 'node:fs';
import path from 'node:path';
import { getDb } from '../db/database.js';
import { getOrCreateImageVariant } from '../services/thumbnails.js';
import { trashPhotos, restoreQuarantinedPhoto, type TrashMode } from '../services/trasher.js';
import { ensureYearbooksForActivePhotos, recomputeSimilarStacks } from '../services/scanner.js';

interface PhotoRow {
  id: number;
  folder_id: number;
  path: string;
  filename: string;
  ext: string;
  size_bytes: number;
  mtime_ms: number;
  taken_at: number;
  year: number;
  month: number;
  day: number;
  width: number;
  height: number;
  camera_make: string;
  camera_model: string;
  is_screenshot: number;
  is_favorite: number;
  media_type?: string;
  duration_ms?: number;
  sharpness: number;
  exposure_score: number;
  quality_score: number;
  stack_id: string | null;
  status: string;
}

const VIDEO_MIME_MAP: Record<string, string> = {
  '.mp4': 'video/mp4',
  '.mov': 'video/quicktime',
  '.m4v': 'video/x-m4v',
  '.webm': 'video/webm',
  '.mkv': 'video/x-matroska',
  '.avi': 'video/x-msvideo',
};

function buildVideoPosterSvg(filename: string, sizeBytes: number): string {
  const mb = sizeBytes >= 1024 * 1024 * 1024
    ? `${(sizeBytes / (1024 * 1024 * 1024)).toFixed(2)} GB`
    : `${(sizeBytes / (1024 * 1024)).toFixed(1)} MB`;
  const ext = path.extname(filename).replace('.', '').toUpperCase() || 'MP4';
  const safeName = filename.replace(/[<>&"']/g, '').slice(0, 26);
  return `<svg xmlns="http://www.w3.org/2000/svg" width="600" height="720" viewBox="0 0 600 720">
    <defs>
      <linearGradient id="vbg" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="#271828"/>
        <stop offset="50%" stop-color="#141622"/>
        <stop offset="100%" stop-color="#09090D"/>
      </linearGradient>
    </defs>
    <rect width="600" height="720" fill="url(#vbg)"/>
    <circle cx="300" cy="310" r="68" fill="rgba(255,255,255,0.12)" stroke="rgba(255,255,255,0.28)" stroke-width="2"/>
    <polygon points="282,278 282,342 336,310" fill="#FFFFFF"/>
    <rect x="220" y="410" width="160" height="38" rx="19" fill="rgba(239,68,68,0.85)"/>
    <text x="300" y="435" text-anchor="middle" fill="#FFFFFF" font-family="Georgia,serif" font-size="20" font-weight="700">${ext} · ${mb}</text>
    <text x="300" y="486" text-anchor="middle" fill="rgba(255,255,255,0.62)" font-family="sans-serif" font-size="18">${safeName}</text>
  </svg>`;
}

const MIME_MAP: Record<string, string> = {
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.png': 'image/png',
  '.webp': 'image/webp',
  '.gif': 'image/gif',
  '.avif': 'image/avif',
  '.bmp': 'image/bmp',
  '.tif': 'image/tiff',
  '.tiff': 'image/tiff',
};

export async function photoRoutes(app: FastifyInstance): Promise<void> {
  // List all active photos (compact, for pickers like custom book builder)
  app.get('/api/photos', async (req) => {
    const q = req.query as { year?: string; month?: string; favorites?: string; limit?: string };
    const db = getDb();
    const where: string[] = [`status = 'active'`];
    const params: Array<number | string> = [];

    if (q.year) {
      where.push('year = ?');
      params.push(Number(q.year));
    }
    if (q.month) {
      where.push('month = ?');
      params.push(Number(q.month));
    }
    if (q.favorites === '1' || q.favorites === 'true') {
      where.push('is_favorite = 1');
    }

    const limit = Math.min(2000, Number(q.limit) || 500);
    const photos = db
      .prepare(
        `SELECT id, filename, size_bytes, taken_at, year, month, day,
                width, height, is_screenshot, is_favorite, quality_score, stack_id
         FROM photos
         WHERE ${where.join(' AND ')}
         ORDER BY taken_at DESC
         LIMIT ?`
      )
      .all(...params, limit);

    return { photos };
  });

  // Stream cached thumbnail / preview / original image
  app.get('/api/photos/:id/image', async (req, reply) => {
    const id = Number((req.params as { id: string }).id);
    const variant = ((req.query as { size?: string }).size || 'thumb') as
      | 'thumb'
      | 'preview'
      | 'original';

    const db = getDb();
    const row = db
      .prepare(`SELECT path, filename, ext, size_bytes, mtime_ms, status, quarantine_path, COALESCE(media_type, 'image') as media_type FROM photos WHERE id = ?`)
      .get(id) as
      | {
          path: string;
          filename: string;
          ext: string;
          size_bytes: number;
          mtime_ms: number;
          status: string;
          quarantine_path: string | null;
          media_type: string;
        }
      | undefined;

    if (!row) return reply.code(404).send({ error: '照片不存在' });

    const actualPath =
      row.status === 'quarantined' && row.quarantine_path ? row.quarantine_path : row.path;

    if (!fs.existsSync(actualPath)) {
      return reply.code(404).send({ error: '原始图片文件已不存在' });
    }

    if (row.media_type === 'video') {
      if (variant === 'original') {
        const stat = fs.statSync(actualPath);
        const range = req.headers.range;
        const mime = VIDEO_MIME_MAP[row.ext.toLowerCase()] || 'video/mp4';
        if (range) {
          const match = /bytes=(\d+)-(\d*)/.exec(range);
          const start = match ? Number(match[1]) : 0;
          const end = match && match[2] ? Math.min(Number(match[2]), stat.size - 1) : stat.size - 1;
          reply.code(206);
          reply.header('Content-Range', `bytes ${start}-${end}/${stat.size}`);
          reply.header('Accept-Ranges', 'bytes');
          reply.header('Content-Length', end - start + 1);
          reply.type(mime);
          return reply.send(fs.createReadStream(actualPath, { start, end }));
        }
        reply.header('Accept-Ranges', 'bytes');
        reply.header('Content-Length', stat.size);
        reply.type(mime);
        return reply.send(fs.createReadStream(actualPath));
      }
      reply.header('Cache-Control', 'public, max-age=3600');
      reply.type('image/svg+xml');
      return reply.send(buildVideoPosterSvg(row.filename, row.size_bytes));
    }

    if (variant === 'original' && MIME_MAP[row.ext.toLowerCase()]) {
      reply.header('Cache-Control', 'public, max-age=3600');
      reply.type(MIME_MAP[row.ext.toLowerCase()]);
      return reply.send(fs.createReadStream(actualPath));
    }

    try {
      const targetVariant = variant === 'thumb' ? 'thumb' : 'preview';
      const cached = await getOrCreateImageVariant(actualPath, row.mtime_ms, targetVariant);
      reply.header('Cache-Control', 'public, max-age=86400');
      reply.type('image/webp');
      return reply.send(fs.createReadStream(cached));
    } catch (err) {
      // Fallback to original file if browser supports it
      const mime = MIME_MAP[path.extname(actualPath).toLowerCase()];
      if (mime) {
        reply.type(mime);
        return reply.send(fs.createReadStream(actualPath));
      }
      return reply.code(500).send({ error: (err as Error).message });
    }
  });

  // Toggle favorite
  app.patch('/api/photos/:id/favorite', async (req, reply) => {
    const id = Number((req.params as { id: string }).id);
    const body = (req.body || {}) as { is_favorite?: boolean };
    const db = getDb();
    const row = db
      .prepare('SELECT id, is_favorite FROM photos WHERE id = ?')
      .get(id) as { id: number; is_favorite: number } | undefined;
    if (!row) return reply.code(404).send({ error: '照片不存在' });

    const next =
      body.is_favorite !== undefined ? (body.is_favorite ? 1 : 0) : row.is_favorite ? 0 : 1;
    db.prepare('UPDATE photos SET is_favorite = ? WHERE id = ?').run(next, id);
    return { id, is_favorite: Boolean(next) };
  });

  // Get Arc-Flow cleanup deck for a specific year + month (groups similar/burst photos into stacks!)
  app.get('/api/cleanup/:year/:month', async (req, reply) => {
    const { year: yStr, month: mStr } = req.params as { year: string; month: string };
    const { sort = 'date' } = req.query as { sort?: 'date' | 'size' | 'suggested' };
    const year = Number(yStr);
    const month = Number(mStr);
    if (!Number.isInteger(year) || !Number.isInteger(month) || month < 1 || month > 12) {
      return reply.code(400).send({ error: '无效的年月参数' });
    }

    const db = getDb();
    const photos = db
      .prepare(
        `SELECT id, folder_id, path, filename, ext, size_bytes, mtime_ms,
                taken_at, year, month, day, width, height,
                camera_make, camera_model, is_screenshot, is_favorite,
                COALESCE(media_type, 'image') as media_type, COALESCE(duration_ms, 0) as duration_ms,
                sharpness, exposure_score, quality_score, stack_id, status
         FROM photos
         WHERE year = ? AND month = ? AND status = 'active'
         ORDER BY taken_at ASC, id ASC`
      )
      .all(year, month) as unknown as PhotoRow[];

    // Group by stack_id (or singleton)
    const stackMap = new Map<string, PhotoRow[]>();
    const items: Array<{
      key: string;
      isStack: boolean;
      bestPhoto: PhotoRow;
      photos: PhotoRow[];
      day: number;
      takenAt: number;
      totalBytes: number;
      reclaimableStackBytes: number;
      suggestedScore: number;
    }> = [];

    for (const p of photos) {
      if (p.stack_id) {
        if (!stackMap.has(p.stack_id)) stackMap.set(p.stack_id, []);
        stackMap.get(p.stack_id)!.push(p);
      } else {
        const suggestedScore =
          (p.is_screenshot ? 60 : 0) +
          (p.sharpness < 80 ? 30 : 0) +
          (p.size_bytes > 4 * 1024 * 1024 ? 15 : 0) -
          (p.is_favorite ? 100 : 0);

        items.push({
          key: `photo-${p.id}`,
          isStack: false,
          bestPhoto: p,
          photos: [p],
          day: p.day,
          takenAt: p.taken_at,
          totalBytes: p.size_bytes,
          reclaimableStackBytes: p.size_bytes,
          suggestedScore,
        });
      }
    }

    for (const [stackId, members] of stackMap) {
      // Pick the best shot: Favorites first -> Not screenshot -> Highest quality (sharpness + exposure + resolution)
      const ranked = [...members].sort(
        (a, b) =>
          b.is_favorite - a.is_favorite ||
          a.is_screenshot - b.is_screenshot ||
          b.quality_score - a.quality_score ||
          b.sharpness - a.sharpness
      );
      const bestPhoto = ranked[0];
      const totalBytes = ranked.reduce((sum, m) => sum + m.size_bytes, 0);
      const reclaimableStackBytes = totalBytes - bestPhoto.size_bytes;

      items.push({
        key: `stack-${stackId}`,
        isStack: ranked.length > 1,
        bestPhoto,
        photos: ranked,
        day: bestPhoto.day,
        takenAt: Math.min(...ranked.map((m) => m.taken_at)),
        totalBytes,
        reclaimableStackBytes: ranked.length > 1 ? reclaimableStackBytes : bestPhoto.size_bytes,
        suggestedScore: ranked.length > 1 ? 85 + ranked.length * 5 : 10,
      });
    }

    if (sort === 'size') {
      items.sort((a, b) => b.totalBytes - a.totalBytes || a.takenAt - b.takenAt);
    } else if (sort === 'suggested') {
      items.sort((a, b) => b.suggestedScore - a.suggestedScore || a.takenAt - b.takenAt);
    } else {
      items.sort((a, b) => a.takenAt - b.takenAt);
    }

    const totalBytes = photos.reduce((s, p) => s + p.size_bytes, 0);
    const existingCleanup = db
      .prepare(`SELECT * FROM month_cleanups WHERE year = ? AND month = ?`)
      .get(year, month);

    return {
      year,
      month,
      totalPhotos: photos.length,
      totalBytes,
      stackCount: Array.from(stackMap.values()).filter((m) => m.length > 1).length,
      screenshotCount: photos.filter((p) => p.is_screenshot).length,
      items,
      existingCleanup: existingCleanup || null,
    };
  });

  // Storage Diagnostics + Global Progress Ring data (P0)
  app.get('/api/diagnostics', async () => {
    const db = getDb();
    const active = db
      .prepare(
        `SELECT id, filename, ext, size_bytes, year, month, day, is_screenshot, is_favorite,
                COALESCE(media_type, 'image') as media_type, COALESCE(duration_ms, 0) as duration_ms,
                quality_score, sharpness, stack_id
         FROM photos
         WHERE status = 'active'`
      )
      .all() as unknown as PhotoRow[];

    const videos = active
      .filter((p) => p.media_type === 'video')
      .sort((a, b) => b.size_bytes - a.size_bytes);
    const videoBytes = videos.reduce((s, p) => s + p.size_bytes, 0);

    const screenshots = active
      .filter((p) => p.media_type !== 'video' && p.is_screenshot === 1)
      .sort((a, b) => b.size_bytes - a.size_bytes);
    const screenshotBytes = screenshots.reduce((s, p) => s + p.size_bytes, 0);

    const stacks = new Map<string, PhotoRow[]>();
    for (const p of active) {
      if (p.stack_id) {
        if (!stacks.has(p.stack_id)) stacks.set(p.stack_id, []);
        stacks.get(p.stack_id)!.push(p);
      }
    }
    let similarRedundantCount = 0;
    let similarReclaimableBytes = 0;
    let similarStackCount = 0;
    const similarPreviewIds: number[] = [];
    for (const members of stacks.values()) {
      if (members.length < 2) continue;
      similarStackCount++;
      const ranked = [...members].sort(
        (a, b) => b.is_favorite - a.is_favorite || b.quality_score - a.quality_score || b.sharpness - a.sharpness
      );
      similarPreviewIds.push(ranked[0].id);
      for (let i = 1; i < ranked.length; i++) {
        similarRedundantCount++;
        similarReclaimableBytes += ranked[i].size_bytes;
      }
    }

    const activeMonthKeys = new Set(active.map((p) => `${p.year}-${p.month}`));
    const cleanedMonths = db
      .prepare(`SELECT year, month, deleted_count, freed_bytes FROM month_cleanups`)
      .all() as Array<{ year: number; month: number; deleted_count: number; freed_bytes: number }>;
    const cleanedKeys = new Set(cleanedMonths.map((c) => `${c.year}-${c.month}`));
    const sessionTotals = db
      .prepare(`SELECT COALESCE(SUM(deleted_count), 0) as deleted, COALESCE(SUM(freed_bytes), 0) as freed FROM cleanup_sessions`)
      .get() as { deleted: number; freed: number };

    const totalMonthsUniverse = new Set([...activeMonthKeys, ...cleanedKeys]).size;
    const monthProgress = totalMonthsUniverse > 0 ? cleanedKeys.size / totalMonthsUniverse : 0;
    const itemProgress =
      active.length + sessionTotals.deleted > 0
        ? sessionTotals.deleted / (active.length + sessionTotals.deleted)
        : 0;
    const percent = Math.min(100, Math.round(Math.max(monthProgress, itemProgress) * 100));

    return {
      totalReclaimableBytes: videoBytes + similarReclaimableBytes + screenshotBytes,
      totalReclaimableCount: videos.length + similarRedundantCount + screenshots.length,
      largeVideos: {
        count: videos.length,
        bytes: videoBytes,
        largestBytes: videos[0]?.size_bytes || 0,
        previewIds: videos.slice(0, 4).map((v) => v.id),
      },
      similarBursts: {
        stackCount: similarStackCount,
        redundantCount: similarRedundantCount,
        bytes: similarReclaimableBytes,
        previewIds: similarPreviewIds.slice(0, 4),
      },
      screenshots: {
        count: screenshots.length,
        bytes: screenshotBytes,
        previewIds: screenshots.slice(0, 4).map((s) => s.id),
      },
      globalProgress: {
        percent,
        cleanedMonths: cleanedKeys.size,
        totalActiveMonths: totalMonthsUniverse,
        deletedCount: sessionTotals.deleted,
        freedBytes: sessionTotals.freed,
        totalActivePhotos: active.length,
      },
    };
  });

  // Special Cleanup Decks: Big Videos, Screenshots, Similar Bursts, Random Blind-Box 20 (P0)
  app.get('/api/cleanup/special', async (req) => {
    const q = req.query as { mode?: string; limit?: string };
    const mode = q.mode || 'random';
    const limit = Math.min(100, Math.max(5, Number(q.limit) || 20));
    const db = getDb();

    const allActive = db
      .prepare(
        `SELECT id, folder_id, path, filename, ext, size_bytes, mtime_ms,
                taken_at, year, month, day, width, height,
                camera_make, camera_model, is_screenshot, is_favorite,
                COALESCE(media_type, 'image') as media_type, COALESCE(duration_ms, 0) as duration_ms,
                sharpness, exposure_score, quality_score, stack_id, status
         FROM photos
         WHERE status = 'active'`
      )
      .all() as unknown as PhotoRow[];

    const items: Array<{
      key: string;
      isStack: boolean;
      bestPhoto: PhotoRow;
      photos: PhotoRow[];
      day: number;
      takenAt: number;
      totalBytes: number;
      reclaimableStackBytes: number;
      suggestedScore: number;
    }> = [];

    if (mode === 'similar') {
      const stacks = new Map<string, PhotoRow[]>();
      for (const p of allActive) {
        if (p.stack_id) {
          if (!stacks.has(p.stack_id)) stacks.set(p.stack_id, []);
          stacks.get(p.stack_id)!.push(p);
        }
      }
      for (const [sid, members] of stacks) {
        if (members.length < 2) continue;
        const ranked = [...members].sort(
          (a, b) => b.is_favorite - a.is_favorite || b.quality_score - a.quality_score || b.sharpness - a.sharpness
        );
        const totalBytes = ranked.reduce((s, m) => s + m.size_bytes, 0);
        items.push({
          key: `stack-${sid}`,
          isStack: true,
          bestPhoto: ranked[0],
          photos: ranked,
          day: ranked[0].day,
          takenAt: Math.min(...ranked.map((m) => m.taken_at)),
          totalBytes,
          reclaimableStackBytes: totalBytes - ranked[0].size_bytes,
          suggestedScore: 90 + ranked.length * 5,
        });
      }
      items.sort((a, b) => b.reclaimableStackBytes - a.reclaimableStackBytes);
    } else {
      let filtered = allActive;
      if (mode === 'videos') {
        filtered = allActive.filter((p) => p.media_type === 'video').sort((a, b) => b.size_bytes - a.size_bytes);
      } else if (mode === 'screenshots') {
        filtered = allActive.filter((p) => p.is_screenshot === 1).sort((a, b) => b.size_bytes - a.size_bytes);
      } else {
        // Random blind-box shuffle (Fisher-Yates)
        filtered = [...allActive];
        for (let i = filtered.length - 1; i > 0; i--) {
          const j = Math.floor(Math.random() * (i + 1));
          [filtered[i], filtered[j]] = [filtered[j], filtered[i]];
        }
        filtered = filtered.slice(0, limit);
      }
      for (const p of filtered) {
        items.push({
          key: `special-${mode}-${p.id}`,
          isStack: false,
          bestPhoto: p,
          photos: [p],
          day: p.day,
          takenAt: p.taken_at,
          totalBytes: p.size_bytes,
          reclaimableStackBytes: p.size_bytes,
          suggestedScore: p.size_bytes,
        });
      }
    }

    const totalBytes = items.reduce((s, i) => s + i.totalBytes, 0);
    return {
      year: 0,
      month: 0,
      mode,
      totalPhotos: items.reduce((s, i) => s + i.photos.length, 0),
      totalBytes,
      stackCount: items.filter((i) => i.isStack).length,
      screenshotCount: items.filter((i) => i.bestPhoto.is_screenshot === 1).length,
      items,
      existingCleanup: null,
    };
  });

  // Commit cleanup: move selected photos to Trash/Recycle Bin (or Quarantine) and stamp the month if completed
  app.post('/api/cleanup/commit', async (req, reply) => {
    const body = (req.body || {}) as {
      year?: number;
      month?: number;
      photoIds?: number[];
      markMonthComplete?: boolean;
      trashMode?: TrashMode;
    };

    const photoIds = Array.isArray(body.photoIds) ? body.photoIds.map(Number).filter(Number.isInteger) : [];
    const db = getDb();

    // Record which days had photos BEFORE deletion so we know which days were cleared completely (⭐ star days)
    const daysBefore = new Set<number>();
    if (body.year && body.month) {
      const rows = db
        .prepare(
          `SELECT DISTINCT day FROM photos WHERE year = ? AND month = ? AND status = 'active'`
        )
        .all(body.year, body.month) as Array<{ day: number }>;
      for (const r of rows) daysBefore.add(r.day);
    }

    const result =
      photoIds.length > 0
        ? await trashPhotos(photoIds, body.trashMode)
        : { deletedIds: [], failed: [], freedBytes: 0, modeUsed: body.trashMode || 'system' };

    recomputeSimilarStacks();
    ensureYearbooksForActivePhotos();

    let keptPhotos: Array<{ id: number; day: number }> = [];
    let clearedDays: number[] = [];

    if (body.year && body.month) {
      keptPhotos = db
        .prepare(
          `SELECT id, day FROM photos
           WHERE year = ? AND month = ? AND status = 'active'
           ORDER BY taken_at ASC`
        )
        .all(body.year, body.month) as Array<{ id: number; day: number }>;

      const daysAfter = new Set(keptPhotos.map((p) => p.day));
      clearedDays = Array.from(daysBefore)
        .filter((d) => !daysAfter.has(d))
        .sort((a, b) => a - b);

      if (result.deletedIds.length > 0) {
        db.prepare(
          `INSERT INTO cleanup_sessions (year, month, created_at, deleted_count, freed_bytes, trash_mode)
           VALUES (?, ?, ?, ?, ?, ?)`
        ).run(
          body.year,
          body.month,
          Date.now(),
          result.deletedIds.length,
          result.freedBytes,
          result.modeUsed
        );
      }

      if (body.markMonthComplete) {
        const prev = db
          .prepare(`SELECT * FROM month_cleanups WHERE year = ? AND month = ?`)
          .get(body.year, body.month) as
          | { deleted_count: number; freed_bytes: number; cleared_days: string }
          | undefined;

        const prevCleared: number[] = prev ? JSON.parse(prev.cleared_days || '[]') : [];
        const mergedCleared = Array.from(new Set([...prevCleared, ...clearedDays])).sort(
          (a, b) => a - b
        );

        db.prepare(
          `INSERT INTO month_cleanups (year, month, cleaned_at, deleted_count, freed_bytes, kept_count, cleared_days)
           VALUES (?, ?, ?, ?, ?, ?, ?)
           ON CONFLICT(year, month) DO UPDATE SET
             cleaned_at = excluded.cleaned_at,
             deleted_count = month_cleanups.deleted_count + excluded.deleted_count,
             freed_bytes = month_cleanups.freed_bytes + excluded.freed_bytes,
             kept_count = excluded.kept_count,
             cleared_days = excluded.cleared_days`
        ).run(
          body.year,
          body.month,
          Date.now(),
          result.deletedIds.length,
          result.freedBytes,
          keptPhotos.length,
          JSON.stringify(mergedCleared)
        );
      }
    } else if (result.deletedIds.length > 0) {
      db.prepare(
        `INSERT INTO cleanup_sessions (year, month, created_at, deleted_count, freed_bytes, trash_mode)
         VALUES (?, ?, ?, ?, ?, ?)`
      ).run(0, 0, Date.now(), result.deletedIds.length, result.freedBytes, result.modeUsed);
    }

    // Update folder counts
    db.exec(`
      UPDATE folders SET photo_count = (
        SELECT COUNT(*) FROM photos p WHERE p.folder_id = folders.id AND p.status = 'active'
      )
    `);

    return {
      ...result,
      keptCount: keptPhotos.length,
      keptPhotos,
      clearedDays,
    };
  });

  // List quarantined photos (when using Quarantine mode or fallback)
  app.get('/api/quarantine', async () => {
    const db = getDb();
    const photos = db
      .prepare(
        `SELECT id, filename, path, size_bytes, taken_at, year, month, day, trashed_at
         FROM photos
         WHERE status = 'quarantined'
         ORDER BY trashed_at DESC`
      )
      .all();
    return { photos };
  });

  // Restore a quarantined photo back to its original folder
  app.post('/api/quarantine/:id/restore', async (req, reply) => {
    const id = Number((req.params as { id: string }).id);
    const ok = await restoreQuarantinedPhoto(id);
    if (!ok) return reply.code(404).send({ error: '未找到可还原的隔离区照片' });
    recomputeSimilarStacks();
    ensureYearbooksForActivePhotos();
    return { ok: true };
  });
}
