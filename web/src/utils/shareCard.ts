import { photoImageUrl } from '../api/client';
import {
  equivalentPhotosCount,
  formatBytes,
  getMonthCalendarCells,
  MONTH_NAMES_ZH,
} from './format';
import { MONTH_THEMES } from './monthTheme';

interface ShareCardInput {
  year: number;
  month: number;
  deletedCount: number;
  freedBytes: number;
  keptCount: number;
  keptPhotos: Array<{ id: number; day: number }>;
  clearedDays: number[];
}

function loadImg(url: string): Promise<HTMLImageElement | null> {
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = url;
  });
}

function drawRoundedRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.lineTo(x + w - r, y);
  ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  ctx.lineTo(x + w, y + h - r);
  ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
  ctx.lineTo(x + r, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - r);
  ctx.lineTo(x, y + r);
  ctx.quadraticCurveTo(x, y, x + r, y);
  ctx.closePath();
}

export async function exportMonthShareCardPng(input: ShareCardInput): Promise<void> {
  const { year, month, deletedCount, freedBytes, keptPhotos, clearedDays } = input;
  const theme = MONTH_THEMES[month] || MONTH_THEMES[11];

  const W = 1080;
  const H = 1520;
  const canvas = document.createElement('canvas');
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext('2d');
  if (!ctx) return;

  // Dark metallic glass card background matching FlipYear completion card
  const bgGrad = ctx.createLinearGradient(0, 0, W, H);
  bgGrad.addColorStop(0, '#2B2B2F');
  bgGrad.addColorStop(0.35, '#141416');
  bgGrad.addColorStop(1, '#08080A');
  ctx.fillStyle = bgGrad;
  ctx.fillRect(0, 0, W, H);

  // Subtle top brand mark
  drawRoundedRect(ctx, 72, 64, 54, 54, 14);
  ctx.fillStyle = '#0D0D0F';
  ctx.fill();
  ctx.strokeStyle = 'rgba(255,255,255,0.22)';
  ctx.lineWidth = 2;
  ctx.stroke();
  ctx.fillStyle = '#FFFFFF';
  ctx.font = '700 18px Georgia, serif';
  ctx.textAlign = 'center';
  ctx.fillText(String(year).slice(0, 2), 99, 88);
  ctx.fillText(String(year).slice(2), 99, 108);

  ctx.textAlign = 'left';
  ctx.fillStyle = 'rgba(255,255,255,0.75)';
  ctx.font = '700 32px Georgia, serif';
  ctx.fillText('PhotoClean', 142, 103);

  // White Rounded Calendar Card
  const cardX = 68;
  const cardY = 158;
  const cardW = W - 136;
  const cardH = 650;
  drawRoundedRect(ctx, cardX, cardY, cardW, cardH, 42);
  ctx.fillStyle = '#FFFFFF';
  ctx.fill();

  // Month title left & number right
  ctx.fillStyle = theme.accent;
  ctx.font = '700 58px "PingFang SC", sans-serif';
  ctx.textAlign = 'left';
  ctx.fillText(MONTH_NAMES_ZH[month], cardX + 48, cardY + 86);

  const monthTitleW = ctx.measureText(MONTH_NAMES_ZH[month]).width;
  ctx.fillStyle = '#B4B4BC';
  ctx.font = '500 28px Georgia, serif';
  ctx.fillText(String(year), cardX + 64 + monthTitleW, cardY + 84);

  ctx.fillStyle = theme.accent;
  ctx.font = '700 54px Georgia, serif';
  ctx.textAlign = 'right';
  ctx.fillText(String(month).padStart(2, '0'), cardX + cardW - 48, cardY + 86);

  // Weekday pills (Mon-Sun)
  const gridX = cardX + 44;
  const gridW = cardW - 88;
  const colW = gridW / 7;
  const weekLabels = ['一', '二', '三', '四', '五', '六', '日'];
  const pillY = cardY + 114;

  for (let c = 0; c < 7; c++) {
    drawRoundedRect(ctx, gridX + c * colW + 4, pillY, colW - 8, 36, 18);
    ctx.fillStyle = theme.pillBg;
    ctx.fill();
    ctx.fillStyle = theme.accent;
    ctx.font = '600 20px "PingFang SC", sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText(weekLabels[c], gridX + c * colW + colW / 2, pillY + 25);
  }

  // Tight calendar photo grid
  const cells = getMonthCalendarCells(year, month);
  const rows = Math.ceil(cells.length / 7);
  const gridTop = pillY + 48;
  const cellH = Math.floor((cardH - 200) / rows);

  const dayPhotoMap = new Map<number, number>();
  for (const p of keptPhotos) {
    if (!dayPhotoMap.has(p.day)) dayPhotoMap.set(p.day, p.id);
  }
  const clearedSet = new Set(clearedDays);

  const imgCache = new Map<number, HTMLImageElement>();
  const uniqueIds = Array.from(new Set(keptPhotos.map((p) => p.id))).slice(0, 35);
  await Promise.all(
    uniqueIds.map(async (pid) => {
      const img = await loadImg(photoImageUrl(pid, 'thumb'));
      if (img) imgCache.set(pid, img);
    })
  );

  cells.forEach((day, idx) => {
    const col = idx % 7;
    const row = Math.floor(idx / 7);
    const x = gridX + col * colW;
    const y = gridTop + row * cellH;

    ctx.strokeStyle = '#EFEFEF';
    ctx.lineWidth = 1.5;
    ctx.strokeRect(x, y, colW, cellH);

    if (!day) return;

    const pid = dayPhotoMap.get(day);
    const img = pid ? imgCache.get(pid) : null;
    if (img) {
      ctx.save();
      ctx.beginPath();
      ctx.rect(x, y, colW, cellH);
      ctx.clip();
      const s = Math.max(colW / img.width, cellH / img.height);
      ctx.drawImage(img, x + (colW - img.width * s) / 2, y + (cellH - img.height * s) / 2, img.width * s, img.height * s);
      ctx.restore();

      ctx.fillStyle = '#FFFFFF';
      ctx.font = '700 22px -apple-system, sans-serif';
      ctx.textAlign = 'right';
      ctx.shadowColor = 'rgba(0,0,0,0.65)';
      ctx.shadowBlur = 4;
      ctx.fillText(String(day), x + colW - 8, y + 26);
      ctx.shadowBlur = 0;
    } else if (clearedSet.has(day)) {
      ctx.fillStyle = theme.accent;
      ctx.font = '600 26px sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText('★', x + colW / 2, y + cellH / 2 + 10);
    } else {
      ctx.fillStyle = col >= 5 ? '#D4605A' : '#55555C';
      ctx.font = '500 20px -apple-system, sans-serif';
      ctx.textAlign = 'right';
      ctx.fillText(String(day), x + colW - 8, y + 26);
    }
  });

  // Center fold subtle crease line
  const foldGrad = ctx.createLinearGradient(W / 2 - 24, 0, W / 2 + 24, 0);
  foldGrad.addColorStop(0, 'rgba(0,0,0,0)');
  foldGrad.addColorStop(0.5, 'rgba(0,0,0,0.09)');
  foldGrad.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = foldGrad;
  ctx.fillRect(W / 2 - 24, cardY, 48, cardH);

  // Translucent circular stamp on bottom-right of calendar
  const stampX = cardX + cardW - 155;
  const stampY = cardY + cardH - 120;
  ctx.save();
  ctx.translate(stampX, stampY);
  ctx.rotate((-12 * Math.PI) / 180);
  ctx.beginPath();
  ctx.arc(0, 0, 108, 0, Math.PI * 2);
  ctx.fillStyle = 'rgba(255, 255, 255, 0.72)';
  ctx.fill();
  ctx.strokeStyle = theme.accent;
  ctx.lineWidth = 4;
  ctx.stroke();
  ctx.beginPath();
  ctx.arc(0, 0, 96, 0, Math.PI * 2);
  ctx.lineWidth = 1.5;
  ctx.stroke();
  ctx.fillStyle = theme.accent;
  ctx.textAlign = 'center';
  ctx.font = '800 36px "PingFang SC", sans-serif';
  ctx.fillText(MONTH_NAMES_ZH[month], 0, -6);
  ctx.font = '700 32px "PingFang SC", sans-serif';
  ctx.fillText('已清理', 0, 38);
  ctx.restore();

  // Completion Headline + Giant Gradient Freed Stat
  ctx.textAlign = 'center';
  ctx.fillStyle = '#FFFFFF';
  ctx.font = '700 48px "PingFang SC", sans-serif';
  ctx.fillText(`${MONTH_NAMES_ZH[month]}已清理`, W / 2, 915);

  const statGrad = ctx.createLinearGradient(W / 2 - 220, 0, W / 2 + 220, 0);
  statGrad.addColorStop(0, '#F3B5F8');
  statGrad.addColorStop(0.5, '#C8AFFC');
  statGrad.addColorStop(1, '#8CA8FF');
  ctx.fillStyle = statGrad;
  ctx.font = '800 124px Georgia, serif';
  ctx.fillText(formatBytes(freedBytes), W / 2, 1060);

  const eq = equivalentPhotosCount(freedBytes) || deletedCount;
  ctx.fillStyle = 'rgba(255,255,255,0.48)';
  ctx.font = '500 30px "PingFang SC", sans-serif';
  ctx.fillText(`相当于又能多拍 ${eq} 张照片`, W / 2, 1130);

  // 5 Fanned Kept Photos along the bottom
  const fanPhotos = keptPhotos.slice(0, 5);
  const fanY = 1315;
  const fanW = 190;
  const fanH = 240;
  fanPhotos.forEach((fp, i) => {
    const img = imgCache.get(fp.id);
    if (!img) return;
    const offset = i - (fanPhotos.length - 1) / 2;
    const fx = W / 2 + offset * 170;
    const fy = fanY + Math.abs(offset) * 14;
    const rot = (offset * 5 * Math.PI) / 180;
    ctx.save();
    ctx.translate(fx, fy);
    ctx.rotate(rot);
    drawRoundedRect(ctx, -fanW / 2, -fanH / 2, fanW, fanH, 22);
    ctx.clip();
    const s = Math.max(fanW / img.width, fanH / img.height);
    ctx.drawImage(img, (-img.width * s) / 2, (-img.height * s) / 2, img.width * s, img.height * s);
    ctx.restore();
  });

  const link = document.createElement('a');
  link.download = `PhotoClean-${year}-${String(month).padStart(2, '0')}.png`;
  link.href = canvas.toDataURL('image/png');
  link.click();
}

export interface AnnualReportCardInput {
  year: number;
  deletedCount: number;
  freedBytes: number;
  keptCount: number;
  cleanedMonthsCount: number;
  months: Array<{ month: number; cleaned: boolean }>;
  highlightPhotoIds: number[];
}

/**
 * Exports a crisp 1080x1440 (3:4 Xiaohongshu portrait ratio) Annual Cleanup Report PNG.
 */
export async function exportAnnualReportPng(input: AnnualReportCardInput): Promise<void> {
  const { year, deletedCount, freedBytes, keptCount, cleanedMonthsCount, months, highlightPhotoIds } = input;
  const W = 1080;
  const H = 1440;
  const canvas = document.createElement('canvas');
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext('2d');
  if (!ctx) return;

  // OLED Pure Dark outer frame + metallic dark card
  ctx.fillStyle = '#000000';
  ctx.fillRect(0, 0, W, H);

  drawRoundedRect(ctx, 48, 52, W - 96, H - 104, 56);
  const bgGrad = ctx.createLinearGradient(48, 52, W - 48, H - 52);
  bgGrad.addColorStop(0, '#28282E');
  bgGrad.addColorStop(0.42, '#141418');
  bgGrad.addColorStop(1, '#09090C');
  ctx.fillStyle = bgGrad;
  ctx.fill();
  ctx.strokeStyle = 'rgba(255,255,255,0.14)';
  ctx.lineWidth = 2.5;
  ctx.stroke();

  // Brand top row
  drawRoundedRect(ctx, 96, 102, 52, 52, 14);
  ctx.fillStyle = '#000000';
  ctx.fill();
  ctx.strokeStyle = 'rgba(255,255,255,0.25)';
  ctx.lineWidth = 2;
  ctx.stroke();
  ctx.fillStyle = '#FFFFFF';
  ctx.font = '800 22px Georgia, serif';
  ctx.textAlign = 'center';
  ctx.fillText(String(year).slice(-2), 122, 136);

  ctx.textAlign = 'left';
  ctx.fillStyle = 'rgba(255,255,255,0.82)';
  ctx.font = '700 32px Georgia, serif';
  ctx.fillText('PhotoClean', 166, 139);

  ctx.textAlign = 'right';
  ctx.fillStyle = 'rgba(255,255,255,0.45)';
  ctx.font = '600 24px "PingFang SC", sans-serif';
  ctx.fillText('3:4 年度战报', W - 96, 138);

  // Hero stats
  ctx.textAlign = 'center';
  ctx.fillStyle = 'rgba(255,255,255,0.72)';
  ctx.font = '600 36px "PingFang SC", sans-serif';
  ctx.fillText(`${year} 年度相册清理战报`, W / 2, 232);

  const statGrad = ctx.createLinearGradient(W / 2 - 240, 0, W / 2 + 240, 0);
  statGrad.addColorStop(0, '#F3B5F8');
  statGrad.addColorStop(0.52, '#C8AFFC');
  statGrad.addColorStop(1, '#8CA8FF');
  ctx.fillStyle = statGrad;
  ctx.font = '800 128px Georgia, serif';
  ctx.fillText(formatBytes(freedBytes), W / 2, 368);

  const eq = equivalentPhotosCount(freedBytes) || deletedCount;
  ctx.fillStyle = 'rgba(255,255,255,0.52)';
  ctx.font = '500 28px "PingFang SC", sans-serif';
  ctx.fillText(`累计清理 ${deletedCount} 项 · 相当于又能多拍 ${eq} 张照片`, W / 2, 428);

  // 12-Month Stamp Wall panel
  const wallX = 96;
  const wallY = 482;
  const wallW = W - 192;
  const wallH = 278;
  drawRoundedRect(ctx, wallX, wallY, wallW, wallH, 32);
  ctx.fillStyle = 'rgba(255,255,255,0.045)';
  ctx.fill();
  ctx.strokeStyle = 'rgba(255,255,255,0.09)';
  ctx.lineWidth = 1.5;
  ctx.stroke();

  ctx.textAlign = 'left';
  ctx.fillStyle = 'rgba(255,255,255,0.55)';
  ctx.font = '600 24px "PingFang SC", sans-serif';
  ctx.fillText('年度 12 月盖章墙', wallX + 32, wallY + 48);
  ctx.textAlign = 'right';
  ctx.fillStyle = '#E9D5FF';
  ctx.font = '700 24px "PingFang SC", sans-serif';
  ctx.fillText(`已点亮 ${cleanedMonthsCount} / 12 月`, wallX + wallW - 32, wallY + 48);

  const cols = 6;
  const gapX = 16;
  const gapY = 18;
  const pillW = (wallW - 64 - gapX * (cols - 1)) / cols;
  const pillH = 74;

  months.forEach((m, idx) => {
    const col = idx % cols;
    const row = Math.floor(idx / cols);
    const px = wallX + 32 + col * (pillW + gapX);
    const py = wallY + 82 + row * (pillH + gapY);
    const theme = MONTH_THEMES[m.month] || MONTH_THEMES[11];

    drawRoundedRect(ctx, px, py, pillW, pillH, 37);
    if (m.cleaned) {
      ctx.fillStyle = `${theme.accent}42`;
      ctx.fill();
      ctx.strokeStyle = theme.accent;
      ctx.lineWidth = 2.5;
      ctx.stroke();
      ctx.fillStyle = '#FFFFFF';
    } else {
      ctx.fillStyle = 'rgba(255,255,255,0.04)';
      ctx.fill();
      ctx.strokeStyle = 'rgba(255,255,255,0.16)';
      ctx.lineWidth = 1.5;
      ctx.stroke();
      ctx.fillStyle = 'rgba(255,255,255,0.34)';
    }
    ctx.textAlign = 'center';
    ctx.font = '700 24px "PingFang SC", sans-serif';
    ctx.fillText(m.cleaned ? `${m.month}月✓` : `${m.month}月`, px + pillW / 2, py + 46);
  });

  // 6 Highlight Moments 3x2 Grid
  const gridY = 816;
  ctx.textAlign = 'left';
  ctx.fillStyle = 'rgba(255,255,255,0.52)';
  ctx.font = '600 24px "PingFang SC", sans-serif';
  ctx.fillText(`年度保留的高光瞬间 · 共 ${keptCount} 项`, 96, gridY);

  const imgs = await Promise.all(
    highlightPhotoIds.slice(0, 6).map((id) => loadImg(photoImageUrl(id, 'thumb')))
  );
  const cellGap = 18;
  const cellW = (W - 192 - cellGap * 2) / 3;
  const cellH = 226;

  for (let i = 0; i < 6; i++) {
    const col = i % 3;
    const row = Math.floor(i / 3);
    const cx = 96 + col * (cellW + cellGap);
    const cy = gridY + 26 + row * (cellH + cellGap);
    drawRoundedRect(ctx, cx, cy, cellW, cellH, 24);
    ctx.save();
    ctx.clip();
    const img = imgs[i];
    if (img) {
      const s = Math.max(cellW / img.width, cellH / img.height);
      ctx.drawImage(img, cx + (cellW - img.width * s) / 2, cy + (cellH - img.height * s) / 2, img.width * s, img.height * s);
    } else {
      ctx.fillStyle = 'rgba(255,255,255,0.06)';
      ctx.fillRect(cx, cy, cellW, cellH);
    }
    ctx.restore();
    drawRoundedRect(ctx, cx, cy, cellW, cellH, 24);
    ctx.strokeStyle = 'rgba(255,255,255,0.12)';
    ctx.lineWidth = 1.5;
    ctx.stroke();
  }

  // Footer signature
  ctx.textAlign = 'center';
  ctx.fillStyle = 'rgba(255,255,255,0.36)';
  ctx.font = '500 22px "PingFang SC", sans-serif';
  ctx.fillText('100% 本地离线整理 · PhotoClean 3D 翻页书', W / 2, H - 84);

  const link = document.createElement('a');
  link.download = `PhotoClean-${year}-年度清理战报.png`;
  link.href = canvas.toDataURL('image/png');
  link.click();
}
