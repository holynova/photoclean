import fs from 'node:fs/promises';
import path from 'node:path';
import crypto from 'node:crypto';
import trash from 'trash';
import { QUARANTINE_DIR, ensureDataDirs } from '../config.js';
import { getDb, getSetting } from '../db/database.js';
import { isPathInsideFolder } from './fsBrowser.js';

export type TrashMode = 'system' | 'quarantine';

export interface TrashResult {
  deletedIds: number[];
  failed: Array<{ id: number; reason: string }>;
  freedBytes: number;
  modeUsed: TrashMode;
}

function assertAuthorizedPath(filePath: string): boolean {
  const db = getDb();
  const folders = db.prepare('SELECT path FROM folders').all() as Array<{ path: string }>;
  return folders.some((f) => isPathInsideFolder(filePath, f.path));
}

async function moveToQuarantine(srcPath: string): Promise<string> {
  ensureDataDirs();
  const ext = path.extname(srcPath);
  const base = path.basename(srcPath, ext);
  const unique = `${Date.now()}-${crypto.randomBytes(3).toString('hex')}-${base}${ext}`;
  const dest = path.join(QUARANTINE_DIR, unique);
  try {
    await fs.rename(srcPath, dest);
  } catch {
    // Cross-device move fallback (e.g. external drive -> home quarantine)
    await fs.copyFile(srcPath, dest);
    await fs.unlink(srcPath);
  }
  return dest;
}

export async function trashPhotos(
  photoIds: number[],
  requestedMode?: TrashMode
): Promise<TrashResult> {
  const db = getDb();
  const mode: TrashMode =
    requestedMode || (getSetting('trash_mode', 'system') === 'quarantine' ? 'quarantine' : 'system');

  const deletedIds: number[] = [];
  const failed: Array<{ id: number; reason: string }> = [];
  let freedBytes = 0;
  let actualMode: TrashMode = mode;

  const getPhoto = db.prepare(
    `SELECT id, path, size_bytes, status FROM photos WHERE id = ?`
  );
  const markTrashed = db.prepare(
    `UPDATE photos SET status = ?, quarantine_path = ?, trashed_at = ? WHERE id = ?`
  );

  const now = Date.now();

  for (const id of photoIds) {
    const photo = getPhoto.get(id) as
      | { id: number; path: string; size_bytes: number; status: string }
      | undefined;

    if (!photo || photo.status !== 'active') continue;
    if (!assertAuthorizedPath(photo.path)) {
      failed.push({ id, reason: '文件路径不在已授权的相册目录中' });
      continue;
    }

    try {
      await fs.access(photo.path);
    } catch {
      // File already missing on disk — mark trashed cleanly
      markTrashed.run('trashed', null, now, id);
      deletedIds.push(id);
      freedBytes += photo.size_bytes;
      continue;
    }

    if (mode === 'quarantine') {
      try {
        const qPath = await moveToQuarantine(photo.path);
        markTrashed.run('quarantined', qPath, now, id);
        deletedIds.push(id);
        freedBytes += photo.size_bytes;
      } catch (err) {
        failed.push({ id, reason: (err as Error).message });
      }
    } else {
      try {
        await trash(photo.path);
        markTrashed.run('trashed', null, now, id);
        deletedIds.push(id);
        freedBytes += photo.size_bytes;
      } catch (err) {
        // Fallback to quarantine if OS trash is unavailable on external/NAS volume
        try {
          const qPath = await moveToQuarantine(photo.path);
          markTrashed.run('quarantined', qPath, now, id);
          deletedIds.push(id);
          freedBytes += photo.size_bytes;
          actualMode = 'quarantine';
        } catch (err2) {
          failed.push({
            id,
            reason: `回收站失败: ${(err as Error).message}; 隔离区失败: ${(err2 as Error).message}`,
          });
        }
      }
    }
  }

  return { deletedIds, failed, freedBytes, modeUsed: actualMode };
}

export async function restoreQuarantinedPhoto(photoId: number): Promise<boolean> {
  const db = getDb();
  const row = db
    .prepare(
      `SELECT id, path, quarantine_path, status FROM photos WHERE id = ? AND status = 'quarantined'`
    )
    .get(photoId) as
    | { id: number; path: string; quarantine_path: string | null; status: string }
    | undefined;

  if (!row || !row.quarantine_path) return false;

  await fs.mkdir(path.dirname(row.path), { recursive: true });
  try {
    await fs.rename(row.quarantine_path, row.path);
  } catch {
    await fs.copyFile(row.quarantine_path, row.path);
    await fs.unlink(row.quarantine_path);
  }

  db.prepare(
    `UPDATE photos SET status = 'active', quarantine_path = NULL, trashed_at = NULL WHERE id = ?`
  ).run(photoId);

  return true;
}
