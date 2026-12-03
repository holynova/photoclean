import type { FastifyInstance } from 'fastify';
import { getDb } from '../db/database.js';
import { ensureYearbooksForActivePhotos } from '../services/scanner.js';

export async function bookRoutes(app: FastifyInstance): Promise<void> {
  // List all yearbooks + quick cleanup recommendation
  app.get('/api/yearbooks', async () => {
    ensureYearbooksForActivePhotos();
    const db = getDb();

    const rows = db
      .prepare(
        `SELECT
           y.year,
           y.title,
           y.cover_photo_id,
           y.accent_color,
           COUNT(p.id) as photo_count,
           COALESCE(SUM(p.size_bytes), 0) as total_bytes,
           COUNT(DISTINCT p.month) as active_months
         FROM yearbooks y
         JOIN photos p ON p.year = y.year AND p.status = 'active'
         GROUP BY y.year
         ORDER BY y.year DESC`
      )
      .all() as Array<{
      year: number;
      title: string;
      cover_photo_id: number | null;
      accent_color: string;
      photo_count: number;
      total_bytes: number;
      active_months: number;
    }>;

    const getBestCover = db.prepare(
      `SELECT id FROM photos
       WHERE year = ? AND status = 'active'
       ORDER BY is_favorite DESC, is_screenshot ASC, quality_score DESC, taken_at DESC
       LIMIT 1`
    );

    const getCleanedMonths = db.prepare(
      `SELECT month, cleaned_at, deleted_count, freed_bytes, kept_count, cleared_days
       FROM month_cleanups WHERE year = ?`
    );

    const yearbooks = rows.map((r) => {
      let coverId = r.cover_photo_id;
      if (coverId) {
        const stillActive = db
          .prepare(`SELECT id FROM photos WHERE id = ? AND status = 'active'`)
          .get(coverId);
        if (!stillActive) coverId = null;
      }
      if (!coverId) {
        const best = getBestCover.get(r.year) as { id: number } | undefined;
        coverId = best?.id ?? null;
      }

      const cleanedRows = getCleanedMonths.all(r.year) as Array<{
        month: number;
        cleaned_at: number;
        deleted_count: number;
        freed_bytes: number;
        kept_count: number;
        cleared_days: string;
      }>;

      return {
        ...r,
        cover_photo_id: coverId,
        cleaned_months_count: cleanedRows.length,
        cleaned_months: cleanedRows.map((c) => c.month),
      };
    });

    // Recommend an uncleaned month with the most photos for the "开始清理" CTA
    const recommended = db
      .prepare(
        `SELECT p.year, p.month, COUNT(p.id) as photo_count, COALESCE(SUM(p.size_bytes), 0) as total_bytes
         FROM photos p
         LEFT JOIN month_cleanups mc ON mc.year = p.year AND mc.month = p.month
         WHERE p.status = 'active' AND mc.year IS NULL
         GROUP BY p.year, p.month
         ORDER BY photo_count DESC, p.year DESC, p.month DESC
         LIMIT 1`
      )
      .get() as
      | { year: number; month: number; photo_count: number; total_bytes: number }
      | undefined;

    const fallbackRecommended =
      recommended ||
      (db
        .prepare(
          `SELECT year, month, COUNT(id) as photo_count, COALESCE(SUM(size_bytes), 0) as total_bytes
           FROM photos WHERE status = 'active'
           GROUP BY year, month
           ORDER BY year DESC, month DESC
           LIMIT 1`
        )
        .get() as
        | { year: number; month: number; photo_count: number; total_bytes: number }
        | undefined) ||
      null;

    return {
      yearbooks,
      recommendedCleanup: fallbackRecommended,
    };
  });

  // Update yearbook title, cover photo, or accent color
  app.patch('/api/yearbooks/:year', async (req, reply) => {
    const year = Number((req.params as { year: string }).year);
    if (!Number.isInteger(year)) {
      return reply.code(400).send({ error: '无效的年份' });
    }
    const body = (req.body || {}) as {
      title?: string;
      cover_photo_id?: number | null;
      accent_color?: string;
    };
    const db = getDb();
    const existing = db.prepare('SELECT * FROM yearbooks WHERE year = ?').get(year) as
      | { year: number; title: string; cover_photo_id: number | null; accent_color: string }
      | undefined;

    if (!existing) {
      return reply.code(404).send({ error: '未找到该年份的年鉴' });
    }

    const nextTitle = body.title !== undefined ? body.title.trim() || `${year} 年鉴` : existing.title;
    const nextCover =
      body.cover_photo_id !== undefined ? body.cover_photo_id : existing.cover_photo_id;
    const nextAccent =
      body.accent_color !== undefined ? body.accent_color : existing.accent_color;

    db.prepare(
      `UPDATE yearbooks SET title = ?, cover_photo_id = ?, accent_color = ? WHERE year = ?`
    ).run(nextTitle, nextCover, nextAccent, year);

    return {
      year,
      title: nextTitle,
      cover_photo_id: nextCover,
      accent_color: nextAccent,
    };
  });

  // Full flipbook data for a single year (all 12 months with day-level calendar thumbnails + cleanup badges)
  app.get('/api/yearbooks/:year', async (req, reply) => {
    const year = Number((req.params as { year: string }).year);
    if (!Number.isInteger(year)) {
      return reply.code(400).send({ error: '无效的年份' });
    }

    const db = getDb();
    const book = db.prepare('SELECT * FROM yearbooks WHERE year = ?').get(year) as
      | { year: number; title: string; cover_photo_id: number | null; accent_color: string }
      | undefined;

    if (!book) {
      return reply.code(404).send({ error: '未找到该年鉴' });
    }

    const photos = db
      .prepare(
        `SELECT id, filename, ext, size_bytes, taken_at, year, month, day,
                width, height, camera_make, camera_model,
                is_screenshot, is_favorite, sharpness, quality_score, stack_id
         FROM photos
         WHERE year = ? AND status = 'active'
         ORDER BY taken_at ASC, id ASC`
      )
      .all(year) as Array<{
      id: number;
      filename: string;
      ext: string;
      size_bytes: number;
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
      sharpness: number;
      quality_score: number;
      stack_id: string | null;
    }>;

    const cleanups = db
      .prepare(`SELECT * FROM month_cleanups WHERE year = ?`)
      .all(year) as Array<{
      year: number;
      month: number;
      cleaned_at: number;
      deleted_count: number;
      freed_bytes: number;
      kept_count: number;
      cleared_days: string;
    }>;
    const cleanupMap = new Map(cleanups.map((c) => [c.month, c]));

    const months = [];
    for (let m = 1; m <= 12; m++) {
      const mPhotos = photos.filter((p) => p.month === m);
      const dayMap = new Map<
        number,
        {
          day: number;
          count: number;
          coverPhotoId: number;
          photoIds: number[];
          hasFavorite: boolean;
        }
      >();

      for (const p of mPhotos) {
        let entry = dayMap.get(p.day);
        if (!entry) {
          entry = {
            day: p.day,
            count: 0,
            coverPhotoId: p.id,
            photoIds: [],
            hasFavorite: false,
          };
          dayMap.set(p.day, entry);
        }
        entry.count++;
        entry.photoIds.push(p.id);
        if (p.is_favorite) entry.hasFavorite = true;
      }

      // Pick best cover per day
      for (const [day, entry] of dayMap) {
        const dayPhotos = mPhotos.filter((p) => p.day === day);
        dayPhotos.sort(
          (a, b) =>
            b.is_favorite - a.is_favorite ||
            a.is_screenshot - b.is_screenshot ||
            b.quality_score - a.quality_score
        );
        entry.coverPhotoId = dayPhotos[0].id;
      }

      const cleanup = cleanupMap.get(m);
      const stackIds = new Set(mPhotos.map((p) => p.stack_id).filter(Boolean));
      const totalBytes = mPhotos.reduce((acc, p) => acc + p.size_bytes, 0);

      months.push({
        month: m,
        photoCount: mPhotos.length,
        totalBytes,
        stackCount: stackIds.size,
        screenshotCount: mPhotos.filter((p) => p.is_screenshot).length,
        days: Array.from(dayMap.values()).sort((a, b) => a.day - b.day),
        cleanup: cleanup
          ? {
              cleanedAt: cleanup.cleaned_at,
              deletedCount: cleanup.deleted_count,
              freedBytes: cleanup.freed_bytes,
              keptCount: cleanup.kept_count,
              clearedDays: JSON.parse(cleanup.cleared_days || '[]') as number[],
            }
          : null,
      });
    }

    let coverPhotoId = book.cover_photo_id;
    if (!coverPhotoId || !photos.some((p) => p.id === coverPhotoId)) {
      const sorted = [...photos].sort(
        (a, b) =>
          b.is_favorite - a.is_favorite ||
          a.is_screenshot - b.is_screenshot ||
          b.quality_score - a.quality_score
      );
      coverPhotoId = sorted[0]?.id ?? null;
    }

    return {
      yearbook: {
        ...book,
        cover_photo_id: coverPhotoId,
        photo_count: photos.length,
        total_bytes: photos.reduce((s, p) => s + p.size_bytes, 0),
      },
      months,
      photos,
    };
  });

  // On This Day ("那年今日")
  app.get('/api/on-this-day', async (req) => {
    const query = req.query as { month?: string; day?: string };
    const now = new Date();
    const month = Number(query.month) || now.getMonth() + 1;
    const day = Number(query.day) || now.getDate();

    const db = getDb();
    const photos = db
      .prepare(
        `SELECT id, filename, size_bytes, taken_at, year, month, day,
                width, height, camera_make, camera_model, is_screenshot, is_favorite, quality_score
         FROM photos
         WHERE status = 'active' AND month = ? AND day = ?
         ORDER BY year DESC, taken_at ASC`
      )
      .all(month, day) as Array<{
      id: number;
      filename: string;
      size_bytes: number;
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
      quality_score: number;
    }>;

    // Group by year
    const byYear = new Map<number, typeof photos>();
    for (const p of photos) {
      if (!byYear.has(p.year)) byYear.set(p.year, []);
      byYear.get(p.year)!.push(p);
    }

    const groups = Array.from(byYear.entries())
      .sort((a, b) => b[0] - a[0])
      .map(([year, items]) => ({
        year,
        yearsAgo: Math.max(0, now.getFullYear() - year),
        photos: items,
      }));

    return { month, day, totalPhotos: photos.length, groups };
  });

  // Custom Flipbooks CRUD
  app.get('/api/custom-books', async () => {
    const db = getDb();
    const books = db
      .prepare(
        `SELECT cb.*,
                (SELECT COUNT(*) FROM custom_book_photos cbp
                 JOIN photos p ON p.id = cbp.photo_id
                 WHERE cbp.book_id = cb.id AND p.status = 'active') as photo_count
         FROM custom_books cb
         ORDER BY cb.created_at DESC`
      )
      .all() as Array<{
      id: number;
      title: string;
      subtitle: string;
      cover_photo_id: number | null;
      accent_color: string;
      created_at: number;
      photo_count: number;
    }>;

    const getFirstPhoto = db.prepare(
      `SELECT p.id FROM custom_book_photos cbp
       JOIN photos p ON p.id = cbp.photo_id
       WHERE cbp.book_id = ? AND p.status = 'active'
       ORDER BY cbp.sort_order ASC, p.taken_at ASC
       LIMIT 1`
    );

    return {
      books: books.map((b) => {
        const first = getFirstPhoto.get(b.id) as { id: number } | undefined;
        return {
          ...b,
          cover_photo_id: b.cover_photo_id || first?.id || null,
        };
      }),
    };
  });

  app.get('/api/custom-books/:id', async (req, reply) => {
    const id = Number((req.params as { id: string }).id);
    const db = getDb();
    const book = db.prepare('SELECT * FROM custom_books WHERE id = ?').get(id);
    if (!book) return reply.code(404).send({ error: '主题翻页书不存在' });

    const photos = db
      .prepare(
        `SELECT p.id, p.filename, p.size_bytes, p.taken_at, p.year, p.month, p.day,
                p.width, p.height, p.camera_make, p.camera_model, p.is_favorite, p.is_screenshot
         FROM custom_book_photos cbp
         JOIN photos p ON p.id = cbp.photo_id
         WHERE cbp.book_id = ? AND p.status = 'active'
         ORDER BY cbp.sort_order ASC, p.taken_at ASC`
      )
      .all(id);

    return { book, photos };
  });

  app.post('/api/custom-books', async (req, reply) => {
    const body = (req.body || {}) as {
      title?: string;
      subtitle?: string;
      accent_color?: string;
      photoIds?: number[];
    };
    if (!body.title?.trim()) {
      return reply.code(400).send({ error: '请输入主题书名称' });
    }
    const db = getDb();
    const photoIds = Array.isArray(body.photoIds) ? body.photoIds : [];
    const coverId = photoIds[0] ?? null;
    const res = db
      .prepare(
        `INSERT INTO custom_books (title, subtitle, cover_photo_id, accent_color, created_at)
         VALUES (?, ?, ?, ?, ?)`
      )
      .run(
        body.title.trim(),
        (body.subtitle || '').trim(),
        coverId,
        body.accent_color || '#C84B31',
        Date.now()
      );
    const bookId = Number(res.lastInsertRowid);

    const ins = db.prepare(
      `INSERT OR IGNORE INTO custom_book_photos (book_id, photo_id, sort_order) VALUES (?, ?, ?)`
    );
    photoIds.forEach((pid, idx) => ins.run(bookId, pid, idx));

    return { id: bookId, ok: true };
  });

  app.patch('/api/custom-books/:id', async (req, reply) => {
    const id = Number((req.params as { id: string }).id);
    const body = (req.body || {}) as {
      title?: string;
      subtitle?: string;
      accent_color?: string;
      cover_photo_id?: number | null;
      photoIds?: number[];
    };
    const db = getDb();
    const existing = db.prepare('SELECT * FROM custom_books WHERE id = ?').get(id) as
      | {
          id: number;
          title: string;
          subtitle: string;
          accent_color: string;
          cover_photo_id: number | null;
        }
      | undefined;
    if (!existing) return reply.code(404).send({ error: '主题翻页书不存在' });

    db.prepare(
      `UPDATE custom_books SET title = ?, subtitle = ?, accent_color = ?, cover_photo_id = ? WHERE id = ?`
    ).run(
      body.title !== undefined ? body.title.trim() || existing.title : existing.title,
      body.subtitle !== undefined ? body.subtitle.trim() : existing.subtitle,
      body.accent_color || existing.accent_color,
      body.cover_photo_id !== undefined ? body.cover_photo_id : existing.cover_photo_id,
      id
    );

    if (Array.isArray(body.photoIds)) {
      db.prepare('DELETE FROM custom_book_photos WHERE book_id = ?').run(id);
      const ins = db.prepare(
        `INSERT OR IGNORE INTO custom_book_photos (book_id, photo_id, sort_order) VALUES (?, ?, ?)`
      );
      body.photoIds.forEach((pid, idx) => ins.run(id, pid, idx));
    }

    return { ok: true };
  });

  // Slidebox-style one-tap archive photo into a Custom Book (P1)
  app.post('/api/custom-books/:id/photos', async (req, reply) => {
    const bookId = Number((req.params as { id: string }).id);
    const body = (req.body || {}) as { photoId?: number };
    const photoId = Number(body.photoId);
    if (!Number.isInteger(bookId) || !Number.isInteger(photoId)) {
      return reply.code(400).send({ error: '参数无效' });
    }
    const db = getDb();
    const book = db.prepare('SELECT id, cover_photo_id FROM custom_books WHERE id = ?').get(bookId) as
      | { id: number; cover_photo_id: number | null }
      | undefined;
    if (!book) return reply.code(404).send({ error: '相册不存在' });

    const maxOrder = (
      db.prepare('SELECT COALESCE(MAX(sort_order), -1) as m FROM custom_book_photos WHERE book_id = ?').get(bookId) as { m: number }
    ).m;
    db.prepare(
      `INSERT OR IGNORE INTO custom_book_photos (book_id, photo_id, sort_order) VALUES (?, ?, ?)`
    ).run(bookId, photoId, maxOrder + 1);

    if (!book.cover_photo_id) {
      db.prepare('UPDATE custom_books SET cover_photo_id = ? WHERE id = ?').run(photoId, bookId);
    }
    return { ok: true, bookId, photoId };
  });

  // Annual Cleanup Report for 3:4 Xiaohongshu Poster Export (P2)
  app.get('/api/annual-report/:year', async (req, reply) => {
    const year = Number((req.params as { year: string }).year);
    if (!Number.isInteger(year)) {
      return reply.code(400).send({ error: '无效的年份' });
    }
    const db = getDb();
    const photos = db
      .prepare(
        `SELECT id, month, day, size_bytes, is_favorite, is_screenshot, quality_score, COALESCE(media_type, 'image') as media_type
         FROM photos
         WHERE year = ? AND status = 'active'
         ORDER BY is_favorite DESC, is_screenshot ASC, quality_score DESC`
      )
      .all(year) as Array<{
      id: number;
      month: number;
      day: number;
      size_bytes: number;
      is_favorite: number;
      is_screenshot: number;
      quality_score: number;
      media_type: string;
    }>;

    const cleanups = db
      .prepare(`SELECT month, deleted_count, freed_bytes, cleaned_at FROM month_cleanups WHERE year = ?`)
      .all(year) as Array<{ month: number; deleted_count: number; freed_bytes: number; cleaned_at: number }>;
    const cleanupMap = new Map(cleanups.map((c) => [c.month, c]));

    const sessions = db
      .prepare(`SELECT COALESCE(SUM(deleted_count), 0) as deleted, COALESCE(SUM(freed_bytes), 0) as freed FROM cleanup_sessions WHERE year = ?`)
      .get(year) as { deleted: number; freed: number };

    const months = Array.from({ length: 12 }, (_, idx) => {
      const m = idx + 1;
      const c = cleanupMap.get(m);
      return {
        month: m,
        cleaned: Boolean(c),
        photoCount: photos.filter((p) => p.month === m).length,
        deletedCount: c?.deleted_count || 0,
        freedBytes: c?.freed_bytes || 0,
      };
    });

    const totalDeleted = Math.max(
      sessions.deleted,
      cleanups.reduce((s, c) => s + c.deleted_count, 0)
    );
    const totalFreed = Math.max(
      sessions.freed,
      cleanups.reduce((s, c) => s + c.freed_bytes, 0)
    );

    const highlightPhotoIds = photos
      .filter((p) => p.media_type !== 'video')
      .slice(0, 6)
      .map((p) => p.id);

    return {
      year,
      deletedCount: totalDeleted,
      freedBytes: totalFreed,
      keptCount: photos.length,
      cleanedMonthsCount: cleanups.length,
      months,
      highlightPhotoIds,
    };
  });

  app.delete('/api/custom-books/:id', async (req) => {
    const id = Number((req.params as { id: string }).id);
    const db = getDb();
    db.prepare('DELETE FROM custom_books WHERE id = ?').run(id);
    return { ok: true };
  });
}
