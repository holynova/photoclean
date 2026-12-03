export const MONTH_NAMES_ZH = [
  '',
  '一月',
  '二月',
  '三月',
  '四月',
  '五月',
  '六月',
  '七月',
  '八月',
  '九月',
  '十月',
  '十一月',
  '十二月',
];

export const MONTH_NAMES_EN = [
  '',
  'JAN',
  'FEB',
  'MAR',
  'APR',
  'MAY',
  'JUN',
  'JUL',
  'AUG',
  'SEP',
  'OCT',
  'NOV',
  'DEC',
];

export function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return '0.0 MB';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  let idx = 0;
  let val = bytes;
  while (val >= 1024 && idx < units.length - 1) {
    val /= 1024;
    idx++;
  }
  if (idx === 0) return `${Math.round(val)} B`;
  if (idx === 1) return `${val.toFixed(0)} KB`;
  return `${val >= 100 ? val.toFixed(0) : val.toFixed(val >= 10 ? 1 : 2)} ${units[idx]}`;
}

export function equivalentPhotosCount(freedBytes: number): number {
  const avgPhotoBytes = 2.8 * 1024 * 1024;
  return Math.max(0, Math.round(freedBytes / avgPhotoBytes));
}

export function formatTime(epochMs: number): string {
  const d = new Date(epochMs);
  const hh = String(d.getHours()).padStart(2, '0');
  const mm = String(d.getMinutes()).padStart(2, '0');
  return `${hh}:${mm}`;
}

export function formatDateTime(epochMs: number): string {
  const d = new Date(epochMs);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day} ${formatTime(epochMs)}`;
}

/**
 * Monday-first calendar cells (一 二 三 四 五 六 日), matching FlipYear's calendar spreads.
 */
export function getMonthCalendarCells(year: number, month: number): Array<number | null> {
  const jsDow = new Date(year, month - 1, 1).getDay(); // 0=Sun..6=Sat
  const monFirstOffset = (jsDow + 6) % 7; // 0=Mon..6=Sun
  const daysInMonth = new Date(year, month, 0).getDate();
  const cells: Array<number | null> = [];
  for (let i = 0; i < monFirstOffset; i++) cells.push(null);
  for (let d = 1; d <= daysInMonth; d++) cells.push(d);
  while (cells.length % 7 !== 0) cells.push(null);
  return cells;
}
