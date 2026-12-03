import type {
  AnnualReportResponse,
  BrowseResult,
  CleanupDeckResponse,
  CommitCleanupResponse,
  CustomBookSummary,
  DiagnosticsResponse,
  FolderInfo,
  OnThisDayResponse,
  PhotoMeta,
  QuarantinedPhoto,
  RecommendedCleanup,
  ScanProgress,
  SpecialCleanupMode,
  StatsResponse,
  YearbookDetail,
  YearbookSummary,
} from '../types';

async function request<T>(url: string, options?: RequestInit): Promise<T> {
  const res = await fetch(url, {
    ...options,
    headers: {
      ...(options?.body ? { 'Content-Type': 'application/json' } : {}),
      ...(options?.headers || {}),
    },
  });
  if (!res.ok) {
    const errBody = await res.json().catch(() => ({ error: `HTTP ${res.status}` }));
    throw new Error(errBody.error || `请求失败 (${res.status})`);
  }
  return res.json() as Promise<T>;
}

export function photoImageUrl(id: number, size: 'thumb' | 'preview' | 'original' = 'thumb'): string {
  return `/api/photos/${id}/image?size=${size}`;
}

export const api = {
  getFolders: () => request<{ folders: FolderInfo[]; scan: ScanProgress }>('/api/folders'),
  browseFs: (dirPath?: string) =>
    request<BrowseResult>(
      `/api/fs/browse${dirPath ? `?path=${encodeURIComponent(dirPath)}` : ''}`
    ),
  pickNativeFolder: () => request<{ path: string | null }>('/api/fs/pick', { method: 'POST' }),
  addFolder: (dirPath: string, name?: string) =>
    request<{ folder: FolderInfo; scan: ScanProgress }>('/api/folders', {
      method: 'POST',
      body: JSON.stringify({ path: dirPath, name }),
    }),
  removeFolder: (id: number) =>
    request<{ ok: boolean }>(`/api/folders/${id}`, { method: 'DELETE' }),
  triggerScan: (folderId?: number) =>
    request<{ scan: ScanProgress }>('/api/scan', {
      method: 'POST',
      body: JSON.stringify(folderId ? { folderId } : {}),
    }),
  getScanStatus: () => request<{ scan: ScanProgress }>('/api/scan/status'),
  generateDemo: () =>
    request<{ dir: string; generatedCount: number; folderId: number; scan: ScanProgress }>(
      '/api/demo/generate',
      { method: 'POST' }
    ),

  getYearbooks: () =>
    request<{ yearbooks: YearbookSummary[]; recommendedCleanup: RecommendedCleanup | null }>(
      '/api/yearbooks'
    ),
  getYearbookDetail: (year: number) => request<YearbookDetail>(`/api/yearbooks/${year}`),
  updateYearbook: (
    year: number,
    patch: { title?: string; cover_photo_id?: number | null; accent_color?: string }
  ) =>
    request(`/api/yearbooks/${year}`, {
      method: 'PATCH',
      body: JSON.stringify(patch),
    }),

  getPhotos: (params?: { year?: number; month?: number; favorites?: boolean; limit?: number }) => {
    const sp = new URLSearchParams();
    if (params?.year) sp.set('year', String(params.year));
    if (params?.month) sp.set('month', String(params.month));
    if (params?.favorites) sp.set('favorites', '1');
    if (params?.limit) sp.set('limit', String(params.limit));
    const q = sp.toString();
    return request<{ photos: PhotoMeta[] }>(`/api/photos${q ? `?${q}` : ''}`);
  },
  toggleFavorite: (id: number, is_favorite?: boolean) =>
    request<{ id: number; is_favorite: boolean }>(`/api/photos/${id}/favorite`, {
      method: 'PATCH',
      body: JSON.stringify(is_favorite === undefined ? {} : { is_favorite }),
    }),

  getCleanupDeck: (year: number, month: number, sort: 'date' | 'size' | 'suggested' = 'date') =>
    request<CleanupDeckResponse>(`/api/cleanup/${year}/${month}?sort=${sort}`),

  getDiagnostics: () => request<DiagnosticsResponse>('/api/diagnostics'),

  getSpecialCleanupDeck: (mode: SpecialCleanupMode, limit = 20) =>
    request<CleanupDeckResponse>(`/api/cleanup/special?mode=${mode}&limit=${limit}`),

  addPhotoToCustomBook: (bookId: number, photoId: number) =>
    request<{ ok: boolean; bookId: number; photoId: number }>(`/api/custom-books/${bookId}/photos`, {
      method: 'POST',
      body: JSON.stringify({ photoId }),
    }),

  getAnnualReport: (year: number) => request<AnnualReportResponse>(`/api/annual-report/${year}`),

  commitCleanup: (payload: {
    year: number;
    month: number;
    photoIds: number[];
    markMonthComplete?: boolean;
    trashMode?: 'system' | 'quarantine';
  }) =>
    request<CommitCleanupResponse>('/api/cleanup/commit', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),

  getOnThisDay: (month?: number, day?: number) => {
    const sp = new URLSearchParams();
    if (month) sp.set('month', String(month));
    if (day) sp.set('day', String(day));
    const q = sp.toString();
    return request<OnThisDayResponse>(`/api/on-this-day${q ? `?${q}` : ''}`);
  },

  getCustomBooks: () => request<{ books: CustomBookSummary[] }>('/api/custom-books'),
  getCustomBookDetail: (id: number) =>
    request<{ book: CustomBookSummary; photos: PhotoMeta[] }>(`/api/custom-books/${id}`),
  createCustomBook: (payload: {
    title: string;
    subtitle?: string;
    accent_color?: string;
    photoIds: number[];
  }) =>
    request<{ id: number; ok: boolean }>('/api/custom-books', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  deleteCustomBook: (id: number) =>
    request<{ ok: boolean }>(`/api/custom-books/${id}`, { method: 'DELETE' }),

  getStats: () => request<StatsResponse>('/api/stats'),
  getSettings: () =>
    request<{ settings: Record<string, string>; platform: string; dataDir: string }>(
      '/api/settings'
    ),
  updateSettings: (patch: Record<string, string | number | boolean>) =>
    request<{ settings: Record<string, string> }>('/api/settings', {
      method: 'PATCH',
      body: JSON.stringify(patch),
    }),
  clearCache: () =>
    request<{ clearedFiles: number; freedBytes: number }>('/api/cache/clear', {
      method: 'POST',
    }),
  getQuarantine: () => request<{ photos: QuarantinedPhoto[] }>('/api/quarantine'),
  restoreQuarantined: (id: number) =>
    request<{ ok: boolean }>(`/api/quarantine/${id}/restore`, { method: 'POST' }),
};
