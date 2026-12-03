import { DatabaseSync } from 'node:sqlite';
import { DB_PATH, ensureDataDirs } from '../config.js';

let dbInstance: DatabaseSync | null = null;

export function getDb(): DatabaseSync {
  if (!dbInstance) {
    ensureDataDirs();
    dbInstance = new DatabaseSync(DB_PATH);
    dbInstance.exec('PRAGMA journal_mode = WAL;');
    dbInstance.exec('PRAGMA foreign_keys = ON;');
    initSchema(dbInstance);
  }
  return dbInstance;
}

export function initSchema(db: DatabaseSync): void {
  db.exec(`
    CREATE TABLE IF NOT EXISTS folders (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      path TEXT UNIQUE NOT NULL,
      name TEXT NOT NULL,
      added_at INTEGER NOT NULL,
      last_scanned_at INTEGER DEFAULT 0,
      photo_count INTEGER DEFAULT 0
    );

    CREATE TABLE IF NOT EXISTS photos (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      folder_id INTEGER NOT NULL REFERENCES folders(id) ON DELETE CASCADE,
      path TEXT UNIQUE NOT NULL,
      filename TEXT NOT NULL,
      ext TEXT NOT NULL,
      size_bytes INTEGER NOT NULL,
      mtime_ms INTEGER NOT NULL,
      taken_at INTEGER NOT NULL,
      year INTEGER NOT NULL,
      month INTEGER NOT NULL,
      day INTEGER NOT NULL,
      width INTEGER DEFAULT 0,
      height INTEGER DEFAULT 0,
      camera_make TEXT DEFAULT '',
      camera_model TEXT DEFAULT '',
      is_screenshot INTEGER DEFAULT 0,
      is_favorite INTEGER DEFAULT 0,
      media_type TEXT DEFAULT 'image',
      duration_ms INTEGER DEFAULT 0,
      dhash TEXT DEFAULT '',
      sharpness REAL DEFAULT 0,
      exposure_score REAL DEFAULT 0,
      quality_score REAL DEFAULT 0,
      stack_id TEXT DEFAULT NULL,
      status TEXT DEFAULT 'active',
      quarantine_path TEXT DEFAULT NULL,
      trashed_at INTEGER DEFAULT NULL
    );

    CREATE INDEX IF NOT EXISTS idx_photos_status_ymd ON photos(status, year, month, day);
    CREATE INDEX IF NOT EXISTS idx_photos_status_md ON photos(status, month, day);
    CREATE INDEX IF NOT EXISTS idx_photos_folder ON photos(folder_id);
    CREATE INDEX IF NOT EXISTS idx_photos_stack ON photos(stack_id);

    CREATE TABLE IF NOT EXISTS yearbooks (
      year INTEGER PRIMARY KEY,
      title TEXT NOT NULL,
      cover_photo_id INTEGER DEFAULT NULL,
      accent_color TEXT DEFAULT ''
    );

    CREATE TABLE IF NOT EXISTS month_cleanups (
      year INTEGER NOT NULL,
      month INTEGER NOT NULL,
      cleaned_at INTEGER NOT NULL,
      deleted_count INTEGER NOT NULL DEFAULT 0,
      freed_bytes INTEGER NOT NULL DEFAULT 0,
      kept_count INTEGER NOT NULL DEFAULT 0,
      cleared_days TEXT NOT NULL DEFAULT '[]',
      PRIMARY KEY (year, month)
    );

    CREATE TABLE IF NOT EXISTS cleanup_sessions (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      year INTEGER NOT NULL,
      month INTEGER NOT NULL,
      created_at INTEGER NOT NULL,
      deleted_count INTEGER NOT NULL,
      freed_bytes INTEGER NOT NULL,
      trash_mode TEXT NOT NULL DEFAULT 'system'
    );

    CREATE TABLE IF NOT EXISTS custom_books (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      title TEXT NOT NULL,
      subtitle TEXT DEFAULT '',
      cover_photo_id INTEGER DEFAULT NULL,
      accent_color TEXT DEFAULT '#C84B31',
      created_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS custom_book_photos (
      book_id INTEGER NOT NULL REFERENCES custom_books(id) ON DELETE CASCADE,
      photo_id INTEGER NOT NULL REFERENCES photos(id) ON DELETE CASCADE,
      sort_order INTEGER DEFAULT 0,
      PRIMARY KEY (book_id, photo_id)
    );

    CREATE TABLE IF NOT EXISTS settings (
      key TEXT PRIMARY KEY,
      value TEXT NOT NULL
    );
  `);

  // Idempotent migrations for existing databases created before video support
  const photoCols = db.prepare(`PRAGMA table_info(photos)`).all() as Array<{ name: string }>;
  const colSet = new Set(photoCols.map((c) => c.name));
  if (!colSet.has('media_type')) {
    db.exec(`ALTER TABLE photos ADD COLUMN media_type TEXT DEFAULT 'image'`);
  }
  if (!colSet.has('duration_ms')) {
    db.exec(`ALTER TABLE photos ADD COLUMN duration_ms INTEGER DEFAULT 0`);
  }

  const defaults: Array<[string, string]> = [
    ['trash_mode', 'system'],
    ['sound_enabled', 'true'],
    ['theme', 'light'],
    ['similarity_threshold', '10'],
    ['similarity_window_sec', '180'],
  ];

  const insertSetting = db.prepare(
    'INSERT OR IGNORE INTO settings (key, value) VALUES (?, ?)'
  );
  for (const [key, value] of defaults) {
    insertSetting.run(key, value);
  }
}

export function getSetting(key: string, fallback = ''): string {
  const db = getDb();
  const row = db
    .prepare('SELECT value FROM settings WHERE key = ?')
    .get(key) as { value: string } | undefined;
  return row ? row.value : fallback;
}

export function setSetting(key: string, value: string): void {
  const db = getDb();
  db.prepare(
    'INSERT INTO settings (key, value) VALUES (?, ?) ON CONFLICT(key) DO UPDATE SET value = excluded.value'
  ).run(key, value);
}

export function getAllSettings(): Record<string, string> {
  const db = getDb();
  const rows = db.prepare('SELECT key, value FROM settings').all() as Array<{
    key: string;
    value: string;
  }>;
  const out: Record<string, string> = {};
  for (const r of rows) out[r.key] = r.value;
  return out;
}

export function closeDb(): void {
  if (dbInstance) {
    dbInstance.close();
    dbInstance = null;
  }
}
