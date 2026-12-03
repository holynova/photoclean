import type { FastifyInstance } from 'fastify';
import { getAllSettings, getDb, setSetting } from '../db/database.js';
import { clearThumbnailCache } from '../services/thumbnails.js';
import { recomputeSimilarStacks } from '../services/scanner.js';
import { DATA_DIR } from '../config.js';

export async function statsRoutes(app: FastifyInstance): Promise<void> {
  app.get('/api/stats', async () => {
    const db = getDb();

    const overview = db
      .prepare(
        `SELECT
           COUNT(*) as total_photos,
           COALESCE(SUM(size_bytes), 0) as total_bytes,
           SUM(CASE WHEN is_favorite = 1 THEN 1 ELSE 0 END) as favorite_count,
           SUM(CASE WHEN is_screenshot = 1 THEN 1 ELSE 0 END) as screenshot_count,
           COUNT(DISTINCT stack_id) as stack_count
         FROM photos WHERE status = 'active'`
      )
      .get() as {
      total_photos: number;
      total_bytes: number;
      favorite_count: number;
      screenshot_count: number;
      stack_count: number;
    };

    const cleanupTotals = db
      .prepare(
        `SELECT
           COUNT(*) as sessions_count,
           COALESCE(SUM(deleted_count), 0) as total_deleted,
           COALESCE(SUM(freed_bytes), 0) as total_freed_bytes
         FROM cleanup_sessions`
      )
      .get() as {
      sessions_count: number;
      total_deleted: number;
      total_freed_bytes: number;
    };

    const cleanedMonths = db
      .prepare(
        `SELECT year, month, cleaned_at, deleted_count, freed_bytes, kept_count, cleared_days
         FROM month_cleanups
         ORDER BY year DESC, month DESC`
      )
      .all() as Array<{
      year: number;
      month: number;
      cleaned_at: number;
      deleted_count: number;
      freed_bytes: number;
      kept_count: number;
      cleared_days: string;
    }>;

    const recentSessions = db
      .prepare(
        `SELECT id, year, month, created_at, deleted_count, freed_bytes, trash_mode
         FROM cleanup_sessions
         ORDER BY created_at DESC
         LIMIT 30`
      )
      .all();

    const quarantinedCount = (
      db
        .prepare(`SELECT COUNT(*) as c FROM photos WHERE status = 'quarantined'`)
        .get() as { c: number }
    ).c;

    return {
      overview,
      cleanupTotals,
      cleanedMonths: cleanedMonths.map((m) => ({
        ...m,
        cleared_days: JSON.parse(m.cleared_days || '[]') as number[],
      })),
      recentSessions,
      quarantinedCount,
      dataDir: DATA_DIR,
      platform: process.platform,
    };
  });

  app.get('/api/settings', async () => {
    return { settings: getAllSettings(), platform: process.platform, dataDir: DATA_DIR };
  });

  app.patch('/api/settings', async (req) => {
    const body = (req.body || {}) as Record<string, string | number | boolean>;
    let needRecluster = false;

    for (const [k, v] of Object.entries(body)) {
      if (['trash_mode', 'sound_enabled', 'theme', 'similarity_threshold', 'similarity_window_sec'].includes(k)) {
        setSetting(k, String(v));
        if (k === 'similarity_threshold' || k === 'similarity_window_sec') {
          needRecluster = true;
        }
      }
    }

    if (needRecluster) {
      recomputeSimilarStacks();
    }

    return { settings: getAllSettings() };
  });

  app.post('/api/cache/clear', async () => {
    return clearThumbnailCache();
  });
}
