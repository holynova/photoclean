import { useEffect, useState } from 'react';
import { motion } from 'framer-motion';
import { Download, RotateCcw, Star, X } from 'lucide-react';
import { photoImageUrl } from '../api/client';
import {
  equivalentPhotosCount,
  formatBytes,
  getMonthCalendarCells,
  MONTH_NAMES_ZH,
} from '../utils/format';
import { MONTH_THEMES } from '../utils/monthTheme';
import { playStampThud } from '../utils/sound';
import { exportMonthShareCardPng } from '../utils/shareCard';

interface MonthCompleteModalProps {
  year: number;
  month: number;
  deletedCount: number;
  freedBytes: number;
  keptCount: number;
  keptPhotos: Array<{ id: number; day: number }>;
  clearedDays: number[];
  onContinueCleanup: () => void;
  onClose: () => void;
}

const WEEK_LABELS = ['一', '二', '三', '四', '五', '六', '日'];

export function MonthCompleteModal({
  year,
  month,
  deletedCount,
  freedBytes,
  keptCount,
  keptPhotos,
  clearedDays,
  onContinueCleanup,
  onClose,
}: MonthCompleteModalProps) {
  const [exporting, setExporting] = useState(false);
  const theme = MONTH_THEMES[month] || MONTH_THEMES[11];

  useEffect(() => {
    const timer = setTimeout(() => playStampThud(), 480);
    return () => clearTimeout(timer);
  }, []);

  const cells = getMonthCalendarCells(year, month);
  const dayPhotoMap = new Map<number, number>();
  for (const p of keptPhotos) {
    if (!dayPhotoMap.has(p.day)) dayPhotoMap.set(p.day, p.id);
  }
  const clearedSet = new Set(clearedDays);
  const eqPhotos = equivalentPhotosCount(freedBytes) || deletedCount;
  const fanPhotos = keptPhotos.slice(0, 5);

  const handleExport = async () => {
    setExporting(true);
    try {
      await exportMonthShareCardPng({
        year,
        month,
        deletedCount,
        freedBytes,
        keptCount,
        keptPhotos,
        clearedDays,
      });
    } finally {
      setExporting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex flex-col items-center justify-between overflow-y-auto bg-black px-4 py-6">
      {/* Top-Right Close Button: ONLY (×) — Exact end_04.png */}
      <button
        onClick={onClose}
        aria-label="关闭"
        className="glass-btn fixed top-6 right-6 z-30 flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
      >
        <X className="h-5 w-5" />
      </button>

      {/* Main Dark Glass Share Card (Exact end_04.png!) */}
      <motion.div
        initial={{ opacity: 0, scale: 0.94, y: 18 }}
        animate={{ opacity: 1, scale: 1, y: 0 }}
        transition={{ duration: 0.32 }}
        className="relative my-auto flex w-full max-w-[420px] flex-col items-center"
      >
        <div
          className="relative w-full overflow-hidden rounded-[28px] border border-white/10 px-5 pt-4 pb-6 shadow-2xl"
          style={{
            background:
              'linear-gradient(155deg, #2D2D31 0%, #151518 38%, #0A0A0C 100%)',
          }}
        >
          {/* Top Brand Stamp inside card */}
          <div className="mb-3 flex items-center gap-2">
            <div className="font-serif-num flex h-6 w-6 flex-col items-center justify-center rounded-md border border-white/20 bg-black text-[7px] font-bold leading-none text-white">
              <span>{String(year).slice(0, 2)}</span>
              <span>{String(year).slice(2)}</span>
            </div>
            <span className="font-serif-num text-sm font-bold text-white/75">PhotoClean</span>
          </div>

          {/* Mini White Calendar Spread with Settling Photos + Circular Stamp */}
          <div className="relative overflow-hidden rounded-[20px] bg-white px-3.5 py-3 text-black shadow-xl">
            <div className="book-fold-crease pointer-events-none absolute inset-y-0 left-1/2 z-10 w-6 -translate-x-1/2" />

            <div className="mb-1.5 flex items-baseline justify-between">
              <div className="flex items-baseline gap-1.5">
                <span className="text-lg font-bold" style={{ color: theme.accent }}>
                  {MONTH_NAMES_ZH[month]}
                </span>
                <span className="font-serif-num text-[10px] text-neutral-400">{year}</span>
              </div>
              <span className="font-serif-num text-lg font-bold" style={{ color: theme.accent }}>
                {String(month).padStart(2, '0')}
              </span>
            </div>

            <div className="mb-1 grid grid-cols-7 gap-1">
              {WEEK_LABELS.map((w) => (
                <div
                  key={w}
                  className="rounded-full py-0.5 text-center text-[9px] font-semibold"
                  style={{ backgroundColor: theme.pillBg, color: theme.accent }}
                >
                  {w}
                </div>
              ))}
            </div>

            <div className="relative grid grid-cols-7 border border-neutral-100">
              {cells.map((day, idx) => {
                if (!day) {
                  return <div key={`e-${idx}`} className="aspect-[1.12/1] border-r border-b border-neutral-100" />;
                }
                const pid = dayPhotoMap.get(day);
                const isStar = !pid && clearedSet.has(day);
                if (pid) {
                  return (
                    <motion.div
                      key={day}
                      initial={{ scale: 0.4, opacity: 0, y: -14 }}
                      animate={{ scale: 1, opacity: 1, y: 0 }}
                      transition={{ delay: Math.min(0.4, idx * 0.015), type: 'spring' }}
                      className="relative aspect-[1.12/1] overflow-hidden border-r border-b border-white/20"
                    >
                      <img
                        src={photoImageUrl(pid, 'thumb')}
                        alt=""
                        className="h-full w-full object-cover"
                      />
                      <span className="absolute top-0.5 right-1 text-[8px] font-bold text-white drop-shadow">
                        {day}
                      </span>
                    </motion.div>
                  );
                }
                return (
                  <div
                    key={day}
                    className="relative flex aspect-[1.12/1] items-center justify-center border-r border-b border-neutral-100"
                  >
                    <span className="absolute top-0.5 right-1 text-[8px] text-neutral-400">
                      {day}
                    </span>
                    {isStar && (
                      <Star className="h-2.5 w-2.5 fill-current" style={{ color: theme.accent }} />
                    )}
                  </div>
                );
              })}

              {/* Slam-down Translucent Circular Stamp over bottom-right */}
              <motion.div
                initial={{ scale: 2.3, opacity: 0, rotate: -26 }}
                animate={{ scale: 1, opacity: 1, rotate: -12 }}
                transition={{ delay: 0.42, type: 'spring', stiffness: 300, damping: 18 }}
                className="pointer-events-none absolute right-2 bottom-1.5 z-20 flex h-20 w-20 flex-col items-center justify-center rounded-full border-2 bg-white/75 backdrop-blur-[1px]"
                style={{
                  borderColor: theme.accent,
                  color: theme.accent,
                  boxShadow: `inset 0 0 0 2.5px rgba(255,255,255,0.8), inset 0 0 0 4px ${theme.accent}`,
                }}
              >
                <span className="text-xs font-extrabold leading-tight">
                  {MONTH_NAMES_ZH[month]}
                </span>
                <span className="text-[11px] font-bold leading-tight">已清理</span>
              </motion.div>
            </div>
          </div>

          {/* Center Stats (Exact end_04.png hierarchy) */}
          <div className="mt-5 text-center">
            <div className="text-lg font-bold text-white">{MONTH_NAMES_ZH[month]}已清理</div>
            <div className="font-serif-num stat-gradient mt-1 text-5xl font-bold tracking-tight">
              {formatBytes(freedBytes)}
            </div>
            <div className="mt-1.5 text-xs text-white/45">
              相当于又能多拍 {eqPhotos} 张照片
            </div>
          </div>

          {/* 5 Fanned Kept Photos along bottom of card */}
          {fanPhotos.length > 0 && (
            <div className="mt-5 flex h-24 items-end justify-center">
              {fanPhotos.map((fp, i) => {
                const offset = i - (fanPhotos.length - 1) / 2;
                return (
                  <div
                    key={fp.id}
                    style={{
                      transform: `translateY(${Math.abs(offset) * 5}px) rotate(${offset * 5}deg)`,
                      marginLeft: i === 0 ? 0 : -14,
                      zIndex: 10 + i,
                    }}
                    className="h-22 w-18 overflow-hidden rounded-xl border border-white/15 bg-neutral-900 shadow-lg"
                  >
                    <img
                      src={photoImageUrl(fp.id, 'thumb')}
                      alt=""
                      className="h-full w-full object-cover"
                    />
                  </div>
                );
              })}
            </div>
          )}
        </div>

        {/* Continue Cleanup Pill */}
        <button
          onClick={onContinueCleanup}
          className="glass-btn mt-4 flex items-center gap-2 rounded-full px-6 py-2.5 text-sm font-medium cursor-pointer"
        >
          <RotateCcw className="h-3.5 w-3.5" />
          继续清理
        </button>

        {/* Subtle Trash Note */}
        <div className="mt-4 text-[11px] text-white/40">
          清空「回收站」后才会释放空间 ›
        </div>

        {/* Bottom Action Row: Circle Download + Wide White "分享" Button */}
        <div className="mt-3 flex w-full items-center gap-3">
          <button
            onClick={() => void handleExport()}
            disabled={exporting}
            aria-label="保存图片"
            className="glass-btn flex h-12 w-12 shrink-0 items-center justify-center rounded-full cursor-pointer"
          >
            <Download className="h-5 w-5" />
          </button>

          <button
            onClick={() => void handleExport()}
            disabled={exporting}
            className="h-12 flex-1 rounded-full bg-white text-[15px] font-semibold text-black transition-opacity hover:opacity-90 disabled:opacity-60 cursor-pointer"
          >
            {exporting ? '生成中…' : '分享'}
          </button>
        </div>
      </motion.div>
    </div>
  );
}
