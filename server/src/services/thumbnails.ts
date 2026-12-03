import fs from 'node:fs/promises';
import path from 'node:path';
import crypto from 'node:crypto';
import os from 'node:os';
import { execFile } from 'node:child_process';
import { promisify } from 'node:util';
import sharp from 'sharp';
import { PREVIEW_CACHE_DIR, THUMB_CACHE_DIR, ensureDataDirs } from '../config.js';

const execFileAsync = promisify(execFile);

export type ImageVariant = 'thumb' | 'preview';

function cacheKey(filePath: string, mtimeMs: number, variant: ImageVariant): string {
  const hash = crypto
    .createHash('sha1')
    .update(`${filePath}|${mtimeMs}|${variant}`)
    .digest('hex');
  return `${hash}.webp`;
}

async function decodeHeicWithMacSips(srcPath: string): Promise<Buffer | null> {
  if (process.platform !== 'darwin') return null;
  const tmpFile = path.join(
    os.tmpdir(),
    `photoclean-heic-${crypto.randomBytes(6).toString('hex')}.jpg`
  );
  try {
    await execFileAsync('sips', ['-s', 'format', 'jpeg', srcPath, '--out', tmpFile]);
    const buf = await fs.readFile(tmpFile);
    return buf;
  } catch {
    return null;
  } finally {
    await fs.unlink(tmpFile).catch(() => {});
  }
}

export async function loadSharpInput(srcPath: string): Promise<string | Buffer> {
  const ext = path.extname(srcPath).toLowerCase();
  if (ext === '.heic' || ext === '.heif') {
    // Try sharp directly first; if libvips lacks HEIC decoder, fallback to macOS sips
    try {
      await sharp(srcPath).metadata();
      return srcPath;
    } catch {
      const decoded = await decodeHeicWithMacSips(srcPath);
      if (decoded) return decoded;
      throw new Error(
        `无法解码 HEIC 文件 (${path.basename(srcPath)})，请在导出时转为 JPG 或安装带 HEIF 支持的解码器`
      );
    }
  }
  return srcPath;
}

const inFlight = new Map<string, Promise<string>>();

export async function getOrCreateImageVariant(
  srcPath: string,
  mtimeMs: number,
  variant: ImageVariant
): Promise<string> {
  ensureDataDirs();
  const dir = variant === 'thumb' ? THUMB_CACHE_DIR : PREVIEW_CACHE_DIR;
  const key = cacheKey(srcPath, mtimeMs, variant);
  const targetPath = path.join(dir, key);

  try {
    const st = await fs.stat(targetPath);
    if (st.size > 0) return targetPath;
  } catch {
    // generate below
  }

  const existingPromise = inFlight.get(targetPath);
  if (existingPromise) return existingPromise;

  const work = (async () => {
    const maxDim = variant === 'thumb' ? 320 : 1440;
    const quality = variant === 'thumb' ? 76 : 84;
    const input = await loadSharpInput(srcPath);
    const tmpPath = `${targetPath}.${crypto.randomBytes(4).toString('hex')}.tmp`;

    try {
      await sharp(input, { failOn: 'none' })
        .rotate() // respect EXIF orientation
        .resize({
          width: maxDim,
          height: maxDim,
          fit: 'inside',
          withoutEnlargement: true,
        })
        .webp({ quality })
        .toFile(tmpPath);

      await fs.rename(tmpPath, targetPath);
      return targetPath;
    } catch (err) {
      await fs.unlink(tmpPath).catch(() => {});
      throw err;
    } finally {
      inFlight.delete(targetPath);
    }
  })();

  inFlight.set(targetPath, work);
  return work;
}

export async function clearThumbnailCache(): Promise<{ clearedFiles: number; freedBytes: number }> {
  let clearedFiles = 0;
  let freedBytes = 0;
  for (const dir of [THUMB_CACHE_DIR, PREVIEW_CACHE_DIR]) {
    const entries = await fs.readdir(dir).catch(() => []);
    for (const file of entries) {
      const full = path.join(dir, file);
      try {
        const st = await fs.stat(full);
        freedBytes += st.size;
        await fs.unlink(full);
        clearedFiles++;
      } catch {
        // ignore
      }
    }
  }
  return { clearedFiles, freedBytes };
}
