import { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import { ChevronLeft, ChevronRight, Loader2 } from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type { OnThisDayResponse, PhotoMeta } from '../types';
import { playPaperFlip } from '../utils/sound';

interface OnThisDayViewProps {
  onBack: () => void;
  onOpenLightbox: (photos: PhotoMeta[], index: number) => void;
}

export function OnThisDayView({ onBack, onOpenLightbox }: OnThisDayViewProps) {
  const now = new Date();
  const [dateRef, setDateRef] = useState(
    () => new Date(now.getFullYear(), now.getMonth(), now.getDate())
  );
  const [data, setData] = useState<OnThisDayResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [pageIdx, setPageIdx] = useState(0);
  const [dir, setDir] = useState<1 | -1>(1);

  const month = dateRef.getMonth() + 1;
  const day = dateRef.getDate();

  useEffect(() => {
    let active = true;
    setLoading(true);
    api
      .getOnThisDay(month, day)
      .then((res) => {
        if (active) {
          setData(res);
          setPageIdx(0);
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [month, day]);

  const flatPhotos: PhotoMeta[] = data ? data.groups.flatMap((g) => g.photos) : [];
  const activePhoto = flatPhotos[pageIdx];

  const goPage = (next: number) => {
    if (next < 0 || next >= flatPhotos.length || next === pageIdx) return;
    setDir(next > pageIdx ? 1 : -1);
    setPageIdx(next);
    playPaperFlip();
  };

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'ArrowRight') goPage(pageIdx + 1);
      else if (e.key === 'ArrowLeft') goPage(pageIdx - 1);
      else if (e.key === 'Escape') onBack();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [pageIdx, flatPhotos.length, onBack]);

  const shiftDay = (delta: number) => {
    setDateRef((prev) => {
      const next = new Date(prev);
      next.setDate(next.getDate() + delta);
      return next;
    });
  };

  const leftPeeks = [pageIdx - 3, pageIdx - 2, pageIdx - 1].filter((i) => i >= 0);
  const rightPeeks = [pageIdx + 1, pageIdx + 2, pageIdx + 3].filter((i) => i < flatPhotos.length);

  return (
    <div
      className="relative flex h-screen w-screen select-none flex-col items-center justify-between overflow-hidden px-6 py-6"
      style={{
        background: 'radial-gradient(circle at 30% 15%, #1D2534 0%, #0C0D12 58%, #050507 100%)',
      }}
    >
      {/* Top Bar: (<) left, date stepper right */}
      <div className="z-30 flex w-full max-w-5xl items-center justify-between">
        <button
          onClick={onBack}
          className="glass-btn flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
        >
          <ChevronLeft className="h-5 w-5" />
        </button>

        <div className="flex items-center gap-2">
          <button
            onClick={() => shiftDay(-1)}
            className="glass-btn flex h-10 w-10 items-center justify-center rounded-full cursor-pointer"
          >
            <ChevronLeft className="h-4 w-4" />
          </button>
          <button
            onClick={() => shiftDay(1)}
            className="glass-btn flex h-10 w-10 items-center justify-center rounded-full cursor-pointer"
          >
            <ChevronRight className="h-4 w-4" />
          </button>
        </div>
      </div>

      {/* Exact zh/duo-07.webp Center 3D Photo Flipbook */}
      <div className="flex w-full flex-1 flex-col items-center justify-center gap-5">
        <div className="text-xl font-bold tracking-wide text-white">
          {month}月{day}日
        </div>

        {loading ? (
          <Loader2 className="h-7 w-7 animate-spin text-white/50" />
        ) : !activePhoto ? (
          <div className="text-sm text-white/45">暂无照片</div>
        ) : (
          <div
            className="relative flex w-full max-w-[820px] items-center justify-center"
            style={{ perspective: '2200px' }}
          >
            {/* Left stacked peeking photo edges */}
            {leftPeeks.map((i) => {
              const depth = pageIdx - i;
              const p = flatPhotos[i];
              return (
                <button
                  key={`otd-l-${p.id}`}
                  onClick={() => goPage(i)}
                  style={{
                    transform: `translateX(${-depth * 36}px) scale(${1 - depth * 0.04})`,
                    zIndex: 10 - depth,
                  }}
                  className="absolute left-6 hidden h-[410px] w-[140px] overflow-hidden rounded-l-[28px] bg-neutral-800 shadow-xl md:block cursor-pointer"
                >
                  <img
                    src={photoImageUrl(p.id, 'thumb')}
                    alt=""
                    className="h-full w-full object-cover opacity-80"
                  />
                  <span className="font-serif-num absolute top-4 left-3 text-2xl font-bold text-white drop-shadow">
                    {p.year}
                  </span>
                </button>
              );
            })}

            {/* Right stacked peeking photo edges */}
            {rightPeeks.map((i) => {
              const depth = i - pageIdx;
              const p = flatPhotos[i];
              return (
                <button
                  key={`otd-r-${p.id}`}
                  onClick={() => goPage(i)}
                  style={{
                    transform: `translateX(${depth * 36}px) scale(${1 - depth * 0.04})`,
                    zIndex: 10 - depth,
                  }}
                  className="absolute right-6 hidden h-[410px] w-[140px] overflow-hidden rounded-r-[28px] bg-neutral-800 shadow-xl md:block cursor-pointer"
                >
                  <img
                    src={photoImageUrl(p.id, 'thumb')}
                    alt=""
                    className="h-full w-full object-cover opacity-80"
                  />
                </button>
              );
            })}

            {/* Center Full-Bleed Folded Photo Spread */}
            <AnimatePresence mode="wait" initial={false}>
              <motion.button
                key={activePhoto.id}
                onClick={() => onOpenLightbox(flatPhotos, pageIdx)}
                initial={{ opacity: 0.4, rotateY: dir > 0 ? 18 : -18 }}
                animate={{ opacity: 1, rotateY: 0 }}
                exit={{ opacity: 0.3, rotateY: dir > 0 ? -18 : 18 }}
                transition={{ duration: 0.28 }}
                className="relative z-20 aspect-[16/10] w-full max-w-[660px] overflow-hidden rounded-[28px] bg-[#141416] shadow-[0_32px_70px_rgba(0,0,0,0.8)] cursor-pointer"
              >
                <img
                  src={photoImageUrl(activePhoto.id, 'preview')}
                  alt=""
                  className="h-full w-full object-cover"
                />
                <div className="book-fold-crease pointer-events-none absolute inset-y-0 left-1/2 w-10 -translate-x-1/2" />
                <div className="font-serif-num absolute top-4 left-5 text-4xl font-bold text-white drop-shadow-[0_2px_10px_rgba(0,0,0,0.55)]">
                  {activePhoto.year}
                </div>
                <span className="absolute right-4 bottom-3 text-xs font-medium text-white/80 drop-shadow">
                  {pageIdx + 1} / {flatPhotos.length}
                </span>
              </motion.button>
            </AnimatePresence>
          </div>
        )}
      </div>

      <div className="h-6" />
    </div>
  );
}
