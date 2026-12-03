import os from 'node:os';
import path from 'node:path';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));

export const PROJECT_ROOT = path.resolve(__dirname, '../..');
export const WEB_DIST_DIR = path.join(PROJECT_ROOT, 'web', 'dist');

export const DATA_DIR =
  process.env.PHOTOCLEAN_DATA_DIR ||
  path.join(os.homedir(), '.photoclean');

export const DB_PATH = path.join(DATA_DIR, 'photoclean.db');
export const THUMB_CACHE_DIR = path.join(DATA_DIR, 'cache', 'thumbs');
export const PREVIEW_CACHE_DIR = path.join(DATA_DIR, 'cache', 'previews');
export const QUARANTINE_DIR = path.join(DATA_DIR, 'quarantine');
export const DEMO_LIBRARY_DIR = path.join(DATA_DIR, 'demo-photos');

export const PORT = Number(process.env.PHOTOCLEAN_PORT || process.env.PORT || 3456);
export const HOST = process.env.PHOTOCLEAN_HOST || '127.0.0.1';

export const SUPPORTED_IMAGE_EXTENSIONS = new Set([
  '.jpg',
  '.jpeg',
  '.png',
  '.webp',
  '.gif',
  '.avif',
  '.heic',
  '.heif',
  '.bmp',
  '.tif',
  '.tiff',
]);

export const SUPPORTED_VIDEO_EXTENSIONS = new Set([
  '.mp4',
  '.mov',
  '.m4v',
  '.webm',
  '.mkv',
  '.avi',
]);

export const SUPPORTED_MEDIA_EXTENSIONS = new Set([
  ...SUPPORTED_IMAGE_EXTENSIONS,
  ...SUPPORTED_VIDEO_EXTENSIONS,
]);

export function ensureDataDirs(): void {
  for (const dir of [DATA_DIR, THUMB_CACHE_DIR, PREVIEW_CACHE_DIR, QUARANTINE_DIR]) {
    fs.mkdirSync(dir, { recursive: true });
  }
}
