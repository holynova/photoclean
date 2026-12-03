import { useEffect, useMemo, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import { ChevronLeft, Image as ImageIcon, MoreHorizontal, Sparkles, Star } from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type { MonthSummary, PhotoMeta, YearbookDetail } from '../types';
import { getMonthCalendarCells, MONTH_NAMES_ZH } from '../utils/format';
import { MONTH_THEMES } from '../utils/monthTheme';
import { playPaperFlip } from '../utils/sound';
import { exportMonthShareCardPng } from '../utils/shareCard';
import { CoverPickerModal } from './CoverPickerModal';

interface FlipBookViewProps {
  detail: YearbookDetail;
  onBack: () => void;
  onStartCleanup: (year: number, month: number) => void;
  onOpenAnnualReport: (year: number) => void;
  onOpenLightbox: (photos: PhotoMeta[], index: number) => void;
  onRefreshYearbook: () => Promise<void>;
}

const WEEK_LABELS = ['一', '二', '三', '四', '五', '六', '日'];

export function FlipBookView({
  detail,
  onBack,
  onStartCleanup,
  onOpenAnnualReport,
  onOpenLightbox,
  onRefreshYearbook,
}: FlipBookViewProps) {
  const initialMonthIdx = useMemo(() => {
    const lastWithPhotos = [...detail.months].reverse().find((m) => m.photoCount > 0);
    return lastWithPhotos ? lastWithPhotos.month - 1 : 0;
  }, [detail.yearbook.year]);

  const [monthIdx, setMonthIdx] = useState(initialMonthIdx);
  const [direction, setDirection] = useState<1 | -1>(1);
  const [editingTitle, setEditingTitle] = useState(false);
  const [titleDraft, setTitleDraft] = useState(detail.yearbook.title);
  const [coverPickerOpen, setCoverPickerOpen] = useState(false);
  const [moreMenuOpen, setMoreMenuOpen] = useState(false);

  useEffect(() => {
    setMonthIdx(initialMonthIdx);
    setTitleDraft(detail.yearbook.title);
  }, [detail.yearbook.year, detail.yearbook.title, initialMonthIdx]);

  const goMonth = (next: number) => {
    if (next < 0 || next > 11 || next === monthIdx) return;
    setDirection(next > monthIdx ? 1 : -1);
    setMonthIdx(next);
    setMoreMenuOpen(false);
    playPaperFlip();
  };

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (editingTitle || coverPickerOpen || document.querySelector('.fixed.inset-0.z-50')) return;
      if (e.key === 'ArrowRight') goMonth(monthIdx + 1);
      else if (e.key === 'ArrowLeft') goMonth(monthIdx - 1);
      else if (e.key === 'Escape') onBack();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [monthIdx, editingTitle, coverPickerOpen]);

  const activeMonth: MonthSummary = detail.months[monthIdx];
  const theme = MONTH_THEMES[activeMonth.month] || MONTH_THEMES[8];

  const cells = useMemo(
    () => getMonthCalendarCells(detail.yearbook.year, activeMonth.month),
    [detail.yearbook.year, activeMonth.month]
  );
  const dayMap = useMemo(
    () => new Map(activeMonth.days.map((d) => [d.day, d])),
    [activeMonth.days]
  );
  const clearedSet = useMemo(
    () => new Set(activeMonth.cleanup?.clearedDays || []),
    [activeMonth.cleanup]
  );

  const handleOpenDay = (dayNum: number) => {
    const monthPhotos = detail.photos.filter((p) => p.month === activeMonth.month);
    const idx = monthPhotos.findIndex((p) => p.day === dayNum);
    if (monthPhotos.length > 0) {
      onOpenLightbox(monthPhotos, Math.max(0, idx));
    }
  };

  const commitTitle = async () => {
    setEditingTitle(false);
    const trimmed = titleDraft.trim();
    if (!trimmed || trimmed === detail.yearbook.title) {
      setTitleDraft(detail.yearbook.title);
      return;
    }
    await api.updateYearbook(detail.yearbook.year, { title: trimmed });
    await onRefreshYearbook();
  };

  const handleExportCard = async () => {
    setMoreMenuOpen(false);
    const mPhotos = detail.photos
      .filter((p) => p.month === activeMonth.month)
      .map((p) => ({ id: p.id, day: p.day }));
    await exportMonthShareCardPng({
      year: detail.yearbook.year,
      month: activeMonth.month,
      deletedCount: activeMonth.cleanup?.deletedCount ?? 0,
      freedBytes: activeMonth.cleanup?.freedBytes ?? 0,
      keptCount: mPhotos.length,
      keptPhotos: mPhotos,
      clearedDays: activeMonth.cleanup?.clearedDays ?? [],
    });
  };

  // Peeking pages on left (up to 3 previous months) and right (up to 3 next months)
  const leftPeeks = [monthIdx - 3, monthIdx - 2, monthIdx - 1].filter((i) => i >= 0);
  const rightPeeks = [monthIdx + 1, monthIdx + 2, monthIdx + 3].filter((i) => i <= 11);

  return (
    <div
      className="relative flex h-screen w-screen select-none flex-col items-center justify-between overflow-hidden px-4 py-6"
      style={{ background: theme.backdrop }}
      onWheel={(e) => {
        if (Math.abs(e.deltaX) > 22) {
          goMonth(e.deltaX > 0 ? monthIdx + 1 : monthIdx - 1);
        }
      }}
    >
      {/* Top Bar: ONLY (<) left, (🖼️) right */}
      <div className="z-30 flex w-full max-w-5xl items-center justify-between">
        <button
          onClick={onBack}
          aria-label="返回"
          className="glass-btn flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
        >
          <ChevronLeft className="h-5 w-5" />
        </button>

        <button
          onClick={() => setCoverPickerOpen(true)}
          aria-label="选择封面"
          className="glass-btn flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
        >
          <ImageIcon className="h-5 w-5" />
        </button>
      </div>

      {/* Centered Book Title ("我的 2025") + 3D Fanned White Calendar Flipbook */}
      <div className="flex w-full flex-1 flex-col items-center justify-center gap-6">
        {editingTitle ? (
          <input
            autoFocus
            value={titleDraft}
            onChange={(e) => setTitleDraft(e.target.value)}
            onBlur={() => void commitTitle()}
            onKeyDown={(e) => {
              if (e.key === 'Enter') void commitTitle();
              if (e.key === 'Escape') {
                setTitleDraft(detail.yearbook.title);
                setEditingTitle(false);
              }
            }}
            className="bg-transparent text-center text-2xl font-bold text-white outline-none border-b border-white/40 pb-1"
          />
        ) : (
          <button
            onClick={() => setEditingTitle(true)}
            className="text-2xl font-bold tracking-wide text-white/95 transition-opacity hover:opacity-80 cursor-pointer"
          >
            {detail.yearbook.title}
          </button>
        )}

        {/* 3D Fanned Pages Stage */}
        <div
          className="relative flex w-full max-w-[920px] items-center justify-center"
          style={{ perspective: '2200px' }}
        >
          {/* Left Peeking Month Pages */}
          {leftPeeks.map((pIdx) => {
            const depth = monthIdx - pIdx; // 1, 2, 3
            const pMonth = detail.months[pIdx];
            const pTheme = MONTH_THEMES[pMonth.month];
            return (
              <button
                key={`lp-${pIdx}`}
                onClick={() => goMonth(pIdx)}
                style={{
                  transform: `translateX(${-depth * 42}px) scale(${1 - depth * 0.04})`,
                  zIndex: 10 - depth,
                  opacity: Math.max(0.65, 1 - depth * 0.1),
                }}
                className="absolute left-4 hidden h-[440px] w-[140px] flex-col items-start rounded-l-[28px] bg-[#F7F7F7] p-5 shadow-xl transition-transform hover:translate-x-[-6px] md:flex cursor-pointer"
              >
                <span
                  className="text-2xl font-bold"
                  style={{ color: pTheme.accent }}
                >
                  {MONTH_NAMES_ZH[pMonth.month].slice(0, 1)}
                </span>
              </button>
            );
          })}

          {/* Right Peeking Month Pages */}
          {rightPeeks.map((pIdx) => {
            const depth = pIdx - monthIdx; // 1, 2, 3
            const pMonth = detail.months[pIdx];
            const pTheme = MONTH_THEMES[pMonth.month];
            return (
              <button
                key={`rp-${pIdx}`}
                onClick={() => goMonth(pIdx)}
                style={{
                  transform: `translateX(${depth * 42}px) scale(${1 - depth * 0.04})`,
                  zIndex: 10 - depth,
                  opacity: Math.max(0.65, 1 - depth * 0.1),
                }}
                className="absolute right-4 hidden h-[440px] w-[140px] flex-col items-end rounded-r-[28px] bg-[#F7F7F7] p-5 shadow-xl transition-transform hover:translate-x-[6px] md:flex cursor-pointer"
              >
                <span
                  className="font-serif-num text-2xl font-bold"
                  style={{ color: pTheme.accent }}
                >
                  {String(pMonth.month).padStart(2, '0')}
                </span>
              </button>
            );
          })}

          {/* Active Open Folded Double-Page White Calendar Spread */}
          <AnimatePresence mode="wait" initial={false}>
            <motion.div
              key={activeMonth.month}
              initial={{
                opacity: 0.4,
                rotateY: direction > 0 ? 18 : -18,
                scale: 0.97,
              }}
              animate={{ opacity: 1, rotateY: 0, scale: 1 }}
              exit={{
                opacity: 0.3,
                rotateY: direction > 0 ? -18 : 18,
                scale: 0.97,
              }}
              transition={{ duration: 0.28, ease: [0.22, 1, 0.36, 1] }}
              className="relative z-20 w-full max-w-[740px] overflow-hidden rounded-[28px] bg-white px-6 py-5 text-black shadow-[0_32px_70px_-14px_rgba(0,0,0,0.8)] sm:px-8 sm:py-6"
            >
              {/* Subtle Center V-Fold Crease */}
              <div className="book-fold-crease pointer-events-none absolute inset-y-0 left-1/2 z-10 w-10 -translate-x-1/2" />

              {/* Month Header Strip (Exact FlipYear layout) */}
              <div className="mb-3 flex items-baseline justify-between gap-2">
                <div className="flex items-baseline gap-2">
                  <span
                    className="text-3xl font-bold tracking-tight sm:text-4xl"
                    style={{ color: theme.accent }}
                  >
                    {MONTH_NAMES_ZH[activeMonth.month]}
                  </span>
                  <span className="font-serif-num text-sm text-neutral-400">
                    {detail.yearbook.year}
                  </span>
                </div>

                {/* Tiny 12-month inline strip */}
                <div className="hidden items-center gap-1.5 text-[10px] sm:flex">
                  {detail.months.map((m, idx) => (
                    <button
                      key={m.month}
                      onClick={() => goMonth(idx)}
                      style={{
                        color:
                          m.month === activeMonth.month
                            ? theme.accent
                            : m.photoCount > 0
                              ? '#8E8E93'
                              : '#D1D1D6',
                        fontWeight: m.month === activeMonth.month ? 700 : 400,
                      }}
                      className="transition-colors hover:text-black cursor-pointer"
                    >
                      {MONTH_NAMES_ZH[m.month]}
                    </button>
                  ))}
                </div>

                <span
                  className="font-serif-num text-3xl font-bold sm:text-4xl"
                  style={{ color: theme.accent }}
                >
                  {String(activeMonth.month).padStart(2, '0')}
                </span>
              </div>

              {/* Pastel Weekday Header Pills (Mon-Sun) */}
              <div className="mb-2 grid grid-cols-7 gap-1.5">
                {WEEK_LABELS.map((wd) => (
                  <div
                    key={wd}
                    className="rounded-full py-1 text-center text-xs font-semibold"
                    style={{
                      backgroundColor: theme.pillBg,
                      color: theme.accent,
                    }}
                  >
                    {wd}
                  </div>
                ))}
              </div>

              {/* Tight Edge-to-Edge 7-Column Photo Calendar Grid */}
              <div className="relative grid grid-cols-7 overflow-hidden rounded-xl border border-neutral-100">
                {cells.map((day, idx) => {
                  const col = idx % 7;
                  if (!day) {
                    return (
                      <div
                        key={`empty-${idx}`}
                        className="aspect-[1.12/1] border-r border-b border-neutral-100 bg-white"
                      />
                    );
                  }
                  const entry = dayMap.get(day);
                  const isClearedStar = !entry && clearedSet.has(day);

                  if (entry) {
                    return (
                      <button
                        key={day}
                        onClick={() => handleOpenDay(day)}
                        className="group relative aspect-[1.12/1] overflow-hidden border-r border-b border-white/20 bg-neutral-100 cursor-pointer"
                      >
                        <img
                          src={photoImageUrl(entry.coverPhotoId, 'thumb')}
                          alt={String(day)}
                          loading="lazy"
                          className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-105"
                        />
                        <span className="absolute top-1 right-1.5 text-[11px] font-bold text-white drop-shadow-[0_1px_3px_rgba(0,0,0,0.85)]">
                          {day}
                        </span>
                      </button>
                    );
                  }

                  return (
                    <div
                      key={day}
                      className="relative flex aspect-[1.12/1] items-center justify-center border-r border-b border-neutral-100 bg-white"
                    >
                      <span
                        className="absolute top-1 right-1.5 text-[11px] font-medium"
                        style={{ color: col >= 5 ? '#D4605A' : '#8E8E93' }}
                      >
                        {day}
                      </span>
                      {isClearedStar && (
                        <Star
                          className="h-4 w-4 fill-current opacity-85"
                          style={{ color: theme.accent }}
                        />
                      )}
                    </div>
                  );
                })}

                {/* Translucent Circular "已清理" Stamp over bottom-right */}
                {activeMonth.cleanup && (
                  <div
                    className="pointer-events-none absolute right-5 bottom-4 z-20 flex h-24 w-24 flex-col items-center justify-center rounded-full border-2 bg-white/75 backdrop-blur-[1px]"
                    style={{
                      borderColor: theme.accent,
                      color: theme.accent,
                      transform: 'rotate(-12deg)',
                      boxShadow: `inset 0 0 0 3px rgba(255,255,255,0.8), inset 0 0 0 4.5px ${theme.accent}`,
                    }}
                  >
                    <span className="text-sm font-extrabold leading-tight">
                      {MONTH_NAMES_ZH[activeMonth.month]}
                    </span>
                    <span className="text-xs font-bold leading-tight">已清理</span>
                  </div>
                )}
              </div>
            </motion.div>
          </AnimatePresence>
        </div>
      </div>

      {/* Bottom-Center Controls: ONLY ( ••• ) and ( ✨ 清理X月 ) */}
      <div className="relative z-30 flex items-center gap-3 pb-2">
        <div className="relative">
          <button
            onClick={() => setMoreMenuOpen((v) => !v)}
            aria-label="更多"
            className="glass-btn flex h-12 w-16 items-center justify-center rounded-full cursor-pointer"
          >
            <MoreHorizontal className="h-5 w-5" />
          </button>

          {moreMenuOpen && (
            <div className="glass-btn absolute bottom-14 left-0 w-40 overflow-hidden rounded-2xl p-1.5 text-sm shadow-2xl">
              <button
                onClick={() => {
                  setMoreMenuOpen(false);
                  setCoverPickerOpen(true);
                }}
                className="flex w-full items-center rounded-xl px-3 py-2 text-left hover:bg-white/10 cursor-pointer"
              >
                选择封面
              </button>
              <button
                onClick={() => {
                  setMoreMenuOpen(false);
                  setEditingTitle(true);
                }}
                className="flex w-full items-center rounded-xl px-3 py-2 text-left hover:bg-white/10 cursor-pointer"
              >
                重命名
              </button>
              <button
                onClick={() => void handleExportCard()}
                className="flex w-full items-center rounded-xl px-3 py-2 text-left hover:bg-white/10 cursor-pointer"
              >
                保存月历卡片
              </button>
              <button
                onClick={() => {
                  setMoreMenuOpen(false);
                  onOpenAnnualReport(detail.yearbook.year);
                }}
                className="flex w-full items-center rounded-xl px-3 py-2 text-left text-[#D8CCFF] hover:bg-white/10 cursor-pointer"
              >
                年度清理战报卡
              </button>
            </div>
          )}
        </div>

        <button
          onClick={() => {
            playPaperFlip();
            onStartCleanup(detail.yearbook.year, activeMonth.month);
          }}
          disabled={activeMonth.photoCount === 0}
          className="glass-btn flex h-12 items-center gap-2 rounded-full px-7 text-[15px] font-medium disabled:opacity-35 cursor-pointer"
        >
          <Sparkles className="h-4 w-4" />
          清理{MONTH_NAMES_ZH[activeMonth.month]}
        </button>
      </div>

      {/* Exact FlipYear Cover Picker Modal */}
      {coverPickerOpen && (
        <CoverPickerModal
          year={detail.yearbook.year}
          currentCoverId={detail.yearbook.cover_photo_id}
          photos={detail.photos}
          onClose={() => setCoverPickerOpen(false)}
          onSaved={async () => {
            setCoverPickerOpen(false);
            await onRefreshYearbook();
          }}
        />
      )}
    </div>
  );
}
