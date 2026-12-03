export interface FolderInfo {
  id: number;
  path: string;
  name: string;
  added_at: number;
  last_scanned_at: number;
  photo_count: number;
  total_bytes: number;
}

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

export interface BrowseResult {
  currentPath: string;
  parentPath: string | null;
  entries: Array<{ name: string; path: string }>;
  quickLinks: Array<{ label: string; path: string }>;
  platform: string;
}

export interface YearbookSummary {
  year: number;
  title: string;
  cover_photo_id: number | null;
  accent_color: string;
  photo_count: number;
  total_bytes: number;
  active_months: number;
  cleaned_months_count: number;
  cleaned_months: number[];
}

export interface RecommendedCleanup {
  year: number;
  month: number;
  photo_count: number;
  total_bytes: number;
}

export interface PhotoMeta {
  id: number;
  filename: string;
  ext?: string;
  size_bytes: number;
  taken_at: number;
  year: number;
  month: number;
  day: number;
  width: number;
  height: number;
  camera_make?: string;
  camera_model?: string;
  is_screenshot: number;
  is_favorite: number;
  media_type?: 'image' | 'video';
  duration_ms?: number;
  sharpness?: number;
  exposure_score?: number;
  quality_score?: number;
  stack_id?: string | null;
  path?: string;
}

export interface DaySummary {
  day: number;
  count: number;
  coverPhotoId: number;
  photoIds: number[];
  hasFavorite: boolean;
}

export interface MonthCleanupRecord {
  cleanedAt: number;
  deletedCount: number;
  freedBytes: number;
  keptCount: number;
  clearedDays: number[];
}

export interface MonthSummary {
  month: number;
  photoCount: number;
  totalBytes: number;
  stackCount: number;
  screenshotCount: number;
  days: DaySummary[];
  cleanup: MonthCleanupRecord | null;
}

export interface YearbookDetail {
  yearbook: {
    year: number;
    title: string;
    cover_photo_id: number | null;
    accent_color: string;
    photo_count: number;
    total_bytes: number;
  };
  months: MonthSummary[];
  photos: PhotoMeta[];
}

export interface CleanupDeckItem {
  key: string;
  isStack: boolean;
  bestPhoto: PhotoMeta;
  photos: PhotoMeta[];
  day: number;
  takenAt: number;
  totalBytes: number;
  reclaimableStackBytes: number;
  suggestedScore: number;
}

export interface CleanupDeckResponse {
  year: number;
  month: number;
  totalPhotos: number;
  totalBytes: number;
  stackCount: number;
  screenshotCount: number;
  items: CleanupDeckItem[];
  existingCleanup: unknown | null;
}

export interface CommitCleanupResponse {
  deletedIds: number[];
  failed: Array<{ id: number; reason: string }>;
  freedBytes: number;
  modeUsed: 'system' | 'quarantine';
  keptCount: number;
  keptPhotos: Array<{ id: number; day: number }>;
  clearedDays: number[];
}

export interface OnThisDayResponse {
  month: number;
  day: number;
  totalPhotos: number;
  groups: Array<{
    year: number;
    yearsAgo: number;
    photos: PhotoMeta[];
  }>;
}

export interface CustomBookSummary {
  id: number;
  title: string;
  subtitle: string;
  cover_photo_id: number | null;
  accent_color: string;
  created_at: number;
  photo_count: number;
}

export interface StatsResponse {
  overview: {
    total_photos: number;
    total_bytes: number;
    favorite_count: number;
    screenshot_count: number;
    stack_count: number;
  };
  cleanupTotals: {
    sessions_count: number;
    total_deleted: number;
    total_freed_bytes: number;
  };
  cleanedMonths: Array<{
    year: number;
    month: number;
    cleaned_at: number;
    deleted_count: number;
    freed_bytes: number;
    kept_count: number;
    cleared_days: number[];
  }>;
  recentSessions: Array<{
    id: number;
    year: number;
    month: number;
    created_at: number;
    deleted_count: number;
    freed_bytes: number;
    trash_mode: string;
  }>;
  quarantinedCount: number;
  dataDir: string;
  platform: string;
}

export interface QuarantinedPhoto {
  id: number;
  filename: string;
  path: string;
  size_bytes: number;
  taken_at: number;
  year: number;
  month: number;
  day: number;
  trashed_at: number;
}

export type SpecialCleanupMode = 'videos' | 'screenshots' | 'similar' | 'random';

export interface DiagnosticsResponse {
  totalReclaimableBytes: number;
  totalReclaimableCount: number;
  largeVideos: {
    count: number;
    bytes: number;
    largestBytes: number;
    previewIds: number[];
  };
  similarBursts: {
    stackCount: number;
    redundantCount: number;
    bytes: number;
    previewIds: number[];
  };
  screenshots: {
    count: number;
    bytes: number;
    previewIds: number[];
  };
  globalProgress: {
    percent: number;
    cleanedMonths: number;
    totalActiveMonths: number;
    deletedCount: number;
    freedBytes: number;
    totalActivePhotos: number;
  };
}

export interface AnnualReportResponse {
  year: number;
  deletedCount: number;
  freedBytes: number;
  keptCount: number;
  cleanedMonthsCount: number;
  months: Array<{
    month: number;
    cleaned: boolean;
    photoCount: number;
    deletedCount: number;
    freedBytes: number;
  }>;
  highlightPhotoIds: number[];
}
