import type { FastifyInstance } from 'fastify';
import fs from 'node:fs/promises';
import path from 'node:path';
import { getDb } from '../db/database.js';
import { browseDirectory, pickNativeFolder } from '../services/fsBrowser.js';
import {
  getScanProgress,
  scanFolder,
  scanAllFolders,
  recomputeSimilarStacks,
  ensureYearbooksForActivePhotos,
} from '../services/scanner.js';
import { generateDemoLibrary } from '../services/demoGen.js';

export async function folderRoutes(app: FastifyInstance): Promise<void> {
  // List all configured folders
  app.get('/api/folders', async () => {
    const db = getDb();
    const folders = db
      .prepare(
        `SELECT f.id, f.path, f.name, f.added_at, f.last_scanned_at,
                (SELECT COUNT(*) FROM photos p WHERE p.folder_id = f.id AND p.status = 'active') as photo_count,
                (SELECT COALESCE(SUM(p.size_bytes), 0) FROM photos p WHERE p.folder_id = f.id AND p.status = 'active') as total_bytes
         FROM folders f
         ORDER BY f.added_at DESC`
      )
      .all();
    return { folders, scan: getScanProgress() };
  });

  // Browse local filesystem directories (cross-platform Mac & Windows)
  app.get('/api/fs/browse', async (req) => {
    const { path: reqPath } = req.query as { path?: string };
    return browseDirectory(reqPath);
  });

  // Optional native OS folder picker
  app.post('/api/fs/pick', async () => {
    const selectedPath = await pickNativeFolder();
    return { path: selectedPath };
  });

  // Add a folder and start scanning
  app.post('/api/folders', async (req, reply) => {
    const body = req.body as { path?: string; name?: string } | undefined;
    if (!body?.path) {
      return reply.code(400).send({ error: '请提供有效的文件夹路径' });
    }
    const resolved = path.resolve(body.path);
    try {
      const st = await fs.stat(resolved);
      if (!st.isDirectory()) {
        return reply.code(400).send({ error: '所选路径不是一个文件夹' });
      }
    } catch {
      return reply.code(400).send({ error: '找不到该文件夹，请检查路径是否存在' });
    }

    const db = getDb();
    const existing = db
      .prepare('SELECT id, path, name FROM folders WHERE path = ?')
      .get(resolved) as { id: number; path: string; name: string } | undefined;

    let folderId: number;
    if (existing) {
      folderId = existing.id;
    } else {
      const name = body.name?.trim() || path.basename(resolved) || resolved;
      const result = db
        .prepare('INSERT INTO folders (path, name, added_at) VALUES (?, ?, ?)')
        .run(resolved, name, Date.now());
      folderId = Number(result.lastInsertRowid);
    }

    // Run scan synchronously if fast, or return immediately? Running in background lets UI poll smoothly,
    // wait: for small folders it finishes almost instantly; let's fire and track via /api/scan/status
    void scanFolder(folderId);

    const folder = db.prepare('SELECT * FROM folders WHERE id = ?').get(folderId);
    return { folder, scan: getScanProgress() };
  });

  // Remove a folder from index (NEVER deletes files on disk!)
  app.delete('/api/folders/:id', async (req, reply) => {
    const { id } = req.params as { id: string };
    const folderId = Number(id);
    if (!Number.isInteger(folderId)) {
      return reply.code(400).send({ error: '无效的文件夹 ID' });
    }
    const db = getDb();
    db.prepare('DELETE FROM folders WHERE id = ?').run(folderId);
    recomputeSimilarStacks();
    ensureYearbooksForActivePhotos();
    return { ok: true };
  });

  // Trigger scan for one folder or all folders
  app.post('/api/scan', async (req) => {
    const body = (req.body || {}) as { folderId?: number };
    if (body.folderId) {
      void scanFolder(body.folderId);
    } else {
      void scanAllFolders();
    }
    return { scan: getScanProgress() };
  });

  app.get('/api/scan/status', async () => {
    return { scan: getScanProgress() };
  });

  // Generate built-in realistic demo photo library & scan it
  app.post('/api/demo/generate', async () => {
    const { dir, generatedCount } = await generateDemoLibrary();
    const db = getDb();
    let existing = db
      .prepare('SELECT id FROM folders WHERE path = ?')
      .get(dir) as { id: number } | undefined;

    let folderId: number;
    if (existing) {
      folderId = existing.id;
    } else {
      const res = db
        .prepare('INSERT INTO folders (path, name, added_at) VALUES (?, ?, ?)')
        .run(dir, 'PhotoClean 体验相册', Date.now());
      folderId = Number(res.lastInsertRowid);
    }

    const scanResult = await scanFolder(folderId);
    return { dir, generatedCount, folderId, scan: scanResult };
  });
}
