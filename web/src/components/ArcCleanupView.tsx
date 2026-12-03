import { useCallback, useEffect, useMemo, useState } from 'react';
import { motion, type PanInfo } from 'framer-motion';
import {
  ArrowUpDown,
  ChevronLeft,
  Copy,
  Film,
  FolderPlus,
  Loader2,
  Plus,
  RotateCcw,
  Star,
  Trash2,
} from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type {
  CleanupDeckItem,
  CleanupDeckResponse,
  CommitCleanupResponse,
  CustomBookSummary,
  PhotoMeta,
  SpecialCleanupMode,
} from '../types';
import { formatBytes } from '../utils/format';
import { playSwipeDiscard, playUndo } from '../utils/sound';
import { StackCompareModal } from './StackCompareModal';
import { ConfirmTrashModal } from './ConfirmTrashModal';
import { MonthCompleteModal } from './MonthCompleteModal';

interface ArcCleanupViewProps {
  year: number;
  month: number;
  specialMode?: SpecialCleanupMode;
  trashMode: 'system' | 'quarantine';
  onExit: () => void;
  onFinishedRefresh: () => Promise<void>;
}

const SPECIAL_MODE_TITLES: Record<SpecialCleanupMode, string> = {
  videos: '大视频排行',
  screenshots: '截图专项',
  similar: '相似连拍',
  random: '盲盒 20 张',
};

function formatDurationMs(ms?: number): string {
  if (!ms || ms <= 0) return 'VIDEO';
  const totalSec = Math.max(1, Math.round(ms / 1000));
  const m = Math.floor(totalSec / 60);
  const s = totalSec % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

interface ActionHistoryEntry {
  itemIndex: number;
  addedTrashIds: number[];
  removedTrashIds: number[];
  hiddenKey?: string;
}

export function ArcCleanupView({
  year,
  month,
  specialMode,
  trashMode,
  onExit,
  onFinishedRefresh,
}: ArcCleanupViewProps) {
  const [sort, setSort] = useState<'date' | 'size' | 'suggested'>('date');
  const [sortMenuOpen, setSortMenuOpen] = useState(false);
  const [deck, setDeck] = useState<CleanupDeckResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [activeIndex, setActiveIndex] = useState(0);
  const [dragX, setDragX] = useState(0);
  const [draggingActive, setDraggingActive] = useState(false);

  const [pendingTrashIds, setPendingTrashIds] = useState<Set<number>>(new Set());
  const [dismissedKeys, setDismissedKeys] = useState<Set<string>>(new Set());
  const [history, setHistory] = useState<ActionHistoryEntry[]>([]);

  const [comparingItem, setComparingItem] = useState<CleanupDeckItem | null>(null);
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [committing, setCommitting] = useState(false);
  const [completeData, setCompleteData] = useState<CommitCleanupResponse | null>(null);

  // Slidebox-style one-tap archive custom books bar
  const [customBooks, setCustomBooks] = useState<CustomBookSummary[]>([]);
  const [archiveToast, setArchiveToast] = useState<string | null>(null);

  useEffect(() => {
    api.getCustomBooks().then((r) => setCustomBooks(r.books)).catch(() => {});
  }, []);

  const loadDeck = useCallback(
    async (nextSort: 'date' | 'size' | 'suggested') => {
      setLoading(true);
      try {
        const res = specialMode
          ? await api.getSpecialCleanupDeck(specialMode, 20)
          : await api.getCleanupDeck(year, month, nextSort);
        setDeck(res);
        setActiveIndex(0);
        setPendingTrashIds(new Set());
        setDismissedKeys(new Set());
        setHistory([]);
      } finally {
        setLoading(false);
      }
    },
    [year, month, specialMode]
  );

  useEffect(() => {
    void loadDeck(sort);
  }, [loadDeck, sort]);

  const allItems = deck?.items || [];
  // Remaining items along the arc (items swiped right disappear cleanly like FlipYear)
  const visibleItems = useMemo(
    () => allItems.filter((it) => !dismissedKeys.has(it.key)),
    [allItems, dismissedKeys]
  );

  const clampedIndex = Math.min(activeIndex, Math.max(0, visibleItems.length - 1));
  const activeItem = visibleItems[clampedIndex] || null;

  const photoMap = useMemo(() => {
    const map = new Map<number, PhotoMeta>();
    for (const item of allItems) {
      for (const p of item.photos) map.set(p.id, p);
    }
    return map;
  }, [allItems]);

  const pendingPhotos = useMemo(
    () =>
      Array.from(pendingTrashIds)
        .map((id) => photoMap.get(id))
        .filter((p): p is PhotoMeta => Boolean(p)),
    [pendingTrashIds, photoMap]
  );

  const pendingBytes = useMemo(
    () => pendingPhotos.reduce((s, p) => s + p.size_bytes, 0),
    [pendingPhotos]
  );

  // Preload adjacent preview images
  useEffect(() => {
    for (
      let i = Math.max(0, clampedIndex - 2);
      i <= Math.min(visibleItems.length - 1, clampedIndex + 3);
      i++
    ) {
      const img = new Image();
      img.src = photoImageUrl(visibleItems[i].bestPhoto.id, 'preview');
    }
  }, [clampedIndex, visibleItems]);

  const discardActive = useCallback(() => {
    if (!activeItem) return;
    playSwipeDiscard();
    setDragX(0);
    setDraggingActive(false);

    // If burst stack: keeps top best photo, discards remaining N-1; if single: discards photo & removes from arc
    const toTrash = activeItem.isStack
      ? activeItem.photos.filter((p) => p.id !== activeItem.bestPhoto.id).map((p) => p.id)
      : [activeItem.bestPhoto.id];

    setPendingTrashIds((prev) => {
      const next = new Set(prev);
      for (const id of toTrash) next.add(id);
      return next;
    });

    if (!activeItem.isStack) {
      setDismissedKeys((prev) => new Set(prev).add(activeItem.key));
    } else {
      // Collapse stack down to just its kept best photo by advancing smoothly
      setActiveIndex((i) => Math.min(visibleItems.length - 1, i + 1));
    }

    setHistory((h) => [
      ...h,
      {
        itemIndex: clampedIndex,
        addedTrashIds: toTrash,
        removedTrashIds: [],
        hiddenKey: activeItem.isStack ? undefined : activeItem.key,
      },
    ]);
  }, [activeItem, clampedIndex, visibleItems.length]);

  const handleUndo = useCallback(() => {
    setHistory((prev) => {
      if (prev.length === 0) return prev;
      const last = prev[prev.length - 1];
      playUndo();
      setPendingTrashIds((setPrev) => {
        const next = new Set(setPrev);
        for (const id of last.addedTrashIds) next.delete(id);
        for (const id of last.removedTrashIds) next.add(id);
        return next;
      });
      if (last.hiddenKey) {
        setDismissedKeys((setPrev) => {
          const next = new Set(setPrev);
          next.delete(last.hiddenKey!);
          return next;
        });
      }
      setActiveIndex(last.itemIndex);
      return prev.slice(0, -1);
    });
  }, []);

  const handleToggleFavorite = useCallback(async (photo: PhotoMeta) => {
    const res = await api.toggleFavorite(photo.id);
    setDeck((prev) => {
      if (!prev) return prev;
      return {
        ...prev,
        items: prev.items.map((it) => ({
          ...it,
          bestPhoto:
            it.bestPhoto.id === photo.id
              ? { ...it.bestPhoto, is_favorite: res.is_favorite ? 1 : 0 }
              : it.bestPhoto,
          photos: it.photos.map((p) =>
            p.id === photo.id ? { ...p, is_favorite: res.is_favorite ? 1 : 0 } : p
          ),
        })),
      };
    });
  }, []);

  // Keyboard navigation & shortcuts
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (comparingItem || confirmOpen || completeData) return;
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'z') {
        e.preventDefault();
        handleUndo();
        return;
      }
      if (e.key === 'ArrowDown' || e.key === 'j') {
        e.preventDefault();
        setActiveIndex((i) => Math.min(visibleItems.length - 1, i + 1));
      } else if (e.key === 'ArrowUp' || e.key === 'k') {
        e.preventDefault();
        setActiveIndex((i) => Math.max(0, i - 1));
      } else if (e.key === 'ArrowRight' || e.key === 'Delete' || e.key === 'Backspace') {
        e.preventDefault();
        discardActive();
      } else if (e.key.toLowerCase() === 'z') {
        e.preventDefault();
        handleUndo();
      } else if (e.key === ' ' && activeItem?.isStack) {
        e.preventDefault();
        setComparingItem(activeItem);
      } else if (e.key === 'Escape') {
        onExit();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [comparingItem, confirmOpen, completeData, visibleItems.length, activeItem, discardActive, handleUndo, onExit]);

  const handleWheel = (e: React.WheelEvent) => {
    if (comparingItem || confirmOpen || completeData) return;
    if (Math.abs(e.deltaY) < 12) return;
    if (e.deltaY > 0) {
      setActiveIndex((i) => Math.min(visibleItems.length - 1, i + 1));
    } else {
      setActiveIndex((i) => Math.max(0, i - 1));
    }
  };

  const handleDragEnd = (_: MouseEvent | TouchEvent | PointerEvent, info: PanInfo) => {
    setDraggingActive(false);
    if (info.offset.x > 95 || info.velocity.x > 420) {
      discardActive();
    } else {
      setDragX(0);
    }
  };

  const handleArchiveActiveToBook = async (bookId: number, bookTitle: string) => {
    if (!activeItem) return;
    await api.addPhotoToCustomBook(bookId, activeItem.bestPhoto.id);
    setArchiveToast(`已归档至「${bookTitle}」`);
    setTimeout(() => setArchiveToast(null), 1600);
    setActiveIndex((i) => Math.min(visibleItems.length - 1, i + 1));
  };

  const handleQuickCreateBookAndArchive = async () => {
    if (!activeItem) return;
    const title = window.prompt('输入新相册名称（如：旅行、美食、证件）：');
    if (!title?.trim()) return;
    const created = await api.createCustomBook({
      title: title.trim(),
      photoIds: [activeItem.bestPhoto.id],
    });
    if (created.ok) {
      const refreshed = await api.getCustomBooks();
      setCustomBooks(refreshed.books);
      setArchiveToast(`已新建并归档至「${title.trim()}」`);
      setTimeout(() => setArchiveToast(null), 1800);
      setActiveIndex((i) => Math.min(visibleItems.length - 1, i + 1));
    }
  };

  const handleCommitCleanup = async () => {
    setCommitting(true);
    try {
      const res = await api.commitCleanup({
        year: specialMode ? 0 : year,
        month: specialMode ? 0 : month,
        photoIds: Array.from(pendingTrashIds),
        markMonthComplete: !specialMode,
        trashMode,
      });
      setConfirmOpen(false);
      await onFinishedRefresh();
      if (specialMode) {
        setArchiveToast(`已安全清理 ${res.deletedIds.length} 项 · 释放 ${formatBytes(res.freedBytes)}`);
        setTimeout(() => {
          setArchiveToast(null);
          onExit();
        }, 1400);
      } else {
        setCompleteData(res);
      }
    } finally {
      setCommitting(false);
    }
  };

  const redGlowIntensity = Math.min(1, Math.max(0, dragX / 150));

  return (
    <div
      onWheel={handleWheel}
      className="relative flex h-screen w-screen select-none items-center justify-center overflow-hidden bg-black"
    >
      {/* Right-Edge Crimson Delete Glow (Exact zh_07.png & zh/04.webp!) */}
      <div
        className="pointer-events-none fixed inset-y-0 right-0 z-10 w-[34%] transition-opacity duration-150"
        style={{
          opacity: draggingActive ? Math.max(0.28, redGlowIntensity) : 0,
          background:
            'linear-gradient(90deg, rgba(0,0,0,0) 0%, rgba(165,24,24,0.38) 58%, rgba(195,28,28,0.72) 100%)',
        }}
      />

      {/* White Trash Icon emerging on right edge during drag (Exact zh_07.png!) */}
      <div
        className="pointer-events-none fixed top-1/2 right-8 z-20 -translate-y-1/2 text-white transition-all duration-150"
        style={{
          opacity: draggingActive && dragX > 25 ? Math.min(1, redGlowIntensity + 0.25) : 0,
          transform: `translateY(-50%) scale(${0.85 + redGlowIntensity * 0.25})`,
        }}
      >
        <Trash2 className="h-9 w-9 stroke-[1.6]" />
      </div>

      {/* Top-Left Pill Back Button: (< 2026) or (< 专项模式) */}
      <button
        onClick={onExit}
        className="glass-btn fixed top-6 left-6 z-30 flex h-11 items-center gap-1.5 rounded-full px-4 text-[15px] font-medium cursor-pointer"
      >
        <ChevronLeft className="h-4 w-4" />
        {specialMode ? SPECIAL_MODE_TITLES[specialMode] : year}
      </button>

      {archiveToast && (
        <div className="fixed top-6 left-1/2 z-40 -translate-x-1/2 rounded-full border border-white/20 bg-black/85 px-4 py-2 text-xs font-semibold text-white shadow-xl backdrop-blur-md">
          {archiveToast}
        </div>
      )}

      {/* Top-Right Sort Circle Button: (↑↓) — Exact zh_05.png */}
      <div className="fixed top-6 right-6 z-30">
        <button
          onClick={() => setSortMenuOpen((v) => !v)}
          aria-label="排序"
          className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
        >
          <ArrowUpDown className="h-4 w-4" />
        </button>

        {sortMenuOpen && (
          <div className="glass-btn absolute top-13 right-0 w-32 overflow-hidden rounded-2xl p-1.5 text-sm shadow-2xl">
            {(
              [
                { id: 'date', label: '按日期' },
                { id: 'size', label: '按大小' },
                { id: 'suggested', label: '智能推荐' },
              ] as const
            ).map((opt) => (
              <button
                key={opt.id}
                onClick={() => {
                  setSort(opt.id);
                  setSortMenuOpen(false);
                }}
                className="flex w-full items-center justify-between rounded-xl px-3 py-2 text-left hover:bg-white/10 cursor-pointer"
                style={{ color: sort === opt.id ? '#FFFFFF' : 'rgba(255,255,255,0.6)' }}
              >
                <span>{opt.label}</span>
                {sort === opt.id && <span className="h-1.5 w-1.5 rounded-full bg-white" />}
              </button>
            ))}
          </div>
        )}
      </div>

      {/* Main Curved Vertical Arc Wheel (Exact zh_04.png / zh_05.png / zh_07.png!) */}
      {loading ? (
        <Loader2 className="h-7 w-7 animate-spin text-white/50" />
      ) : visibleItems.length === 0 ? (
        <div className="flex flex-col items-center gap-5">
          {pendingPhotos.length > 0 ? (
            <button
              onClick={() => setConfirmOpen(true)}
              className="glass-btn flex flex-col items-center rounded-full px-8 py-3.5 cursor-pointer"
            >
              <span className="text-base font-semibold text-[#FF453A]">
                删除 {pendingPhotos.length} 张
              </span>
              <span className="text-xs text-white/55">{formatBytes(pendingBytes)}</span>
            </button>
          ) : (
            <button
              onClick={() => void handleCommitCleanup()}
              className="glass-btn rounded-full px-7 py-3 text-sm font-medium cursor-pointer"
            >
              完成
            </button>
          )}
        </div>
      ) : (
        <div className="relative h-full w-full max-w-[780px]">
          {visibleItems.map((item, idx) => {
            const rel = idx - clampedIndex;
            if (Math.abs(rel) > 3) return null;

            const isActive = rel === 0;
            const remainingStackCount = item.photos.filter(
              (p) => !pendingTrashIds.has(p.id)
            ).length;
            const showAsStack = item.isStack && remainingStackCount > 1;

            // Arc geometry matching zh_05.png
            const cardY = rel * 325;
            const cardX = -Math.abs(rel) * Math.abs(rel) * 38;
            const cardRot = rel * 16;
            const cardScale = isActive ? 1 : Math.max(0.84, 1 - Math.abs(rel) * 0.06);
            const cardOpacity = isActive ? 1 : Math.max(0.28, 1 - Math.abs(rel) * 0.24);

            const labelY = rel * 168;
            const labelX = -Math.abs(rel) * Math.abs(rel) * 28;
            const labelRot = rel * 14;

            return (
              <div key={item.key}>
                {/* Left Curved Date + Size/Similar Count */}
                <button
                  onClick={() => setActiveIndex(idx)}
                  style={{
                    transform: `translate(-50%, -50%) translate(${labelX}px, ${labelY}px) rotate(${labelRot}deg)`,
                    opacity: isActive ? 1 : Math.max(0.22, 0.65 - Math.abs(rel) * 0.16),
                  }}
                  className="absolute top-1/2 left-[23%] z-20 flex items-center gap-3 text-left transition-all duration-300 ease-out cursor-pointer"
                >
                  {isActive && (
                    <span
                      className="inline-block h-0 w-0 shrink-0"
                      style={{
                        borderTop: '7px solid transparent',
                        borderBottom: '7px solid transparent',
                        borderLeft: '11px solid #ffffff',
                      }}
                    />
                  )}
                  <div>
                    <div
                      className="font-serif-num font-bold leading-none text-white"
                      style={{ fontSize: isActive ? '36px' : '25px' }}
                    >
                      {specialMode ? `${item.bestPhoto.month}.${item.day}` : `${month}.${item.day}`}
                    </div>
                    <div
                      className="mt-1 text-xs"
                      style={{
                        color: item.bestPhoto.media_type === 'video' ? '#FF8B85' : 'rgba(255,255,255,0.55)',
                      }}
                    >
                      {showAsStack
                        ? `${remainingStackCount} 张相似`
                        : item.bestPhoto.media_type === 'video'
                          ? `${formatBytes(item.bestPhoto.size_bytes)} 视频`
                          : formatBytes(item.bestPhoto.size_bytes)}
                    </div>
                  </div>
                </button>

                {/* Right Borderless Rounded Photo / Similar Stack */}
                <div
                  style={{
                    transform: `translate(-50%, -50%) translate(${cardX}px, ${cardY}px) rotate(${cardRot}deg) scale(${cardScale})`,
                    opacity: cardOpacity,
                    zIndex: isActive ? 25 : 20 - Math.abs(rel),
                  }}
                  className="absolute top-1/2 left-[63%] transition-all duration-300 ease-out"
                >
                  <motion.div
                    drag={isActive ? 'x' : false}
                    dragConstraints={{ left: 0, right: 0 }}
                    dragElastic={{ left: 0.15, right: 0.9 }}
                    onDragStart={() => {
                      if (isActive) setDraggingActive(true);
                    }}
                    onDrag={(_, info) => {
                      if (isActive) setDragX(info.offset.x);
                    }}
                    onDragEnd={isActive ? handleDragEnd : undefined}
                    animate={{ x: 0, rotate: isActive && draggingActive ? dragX * 0.03 : 0 }}
                    onClick={() => {
                      if (!isActive) {
                        setActiveIndex(idx);
                      } else if (showAsStack) {
                        setComparingItem(item);
                      }
                    }}
                    className={`relative h-[250px] w-[220px] sm:h-[296px] sm:w-[258px] ${
                      isActive ? 'cursor-grab active:cursor-grabbing' : 'cursor-pointer'
                    }`}
                  >
                    {/* Tilted Backing Stack Cards (Exact zh_05.png!) */}
                    {showAsStack && (
                      <>
                        <div
                          className="pointer-events-none absolute inset-0 rounded-[20px] bg-white/15"
                          style={{ transform: 'rotate(5deg) translate(9px, -4px)' }}
                        />
                        <div
                          className="pointer-events-none absolute inset-0 rounded-[20px] bg-white/10"
                          style={{ transform: 'rotate(-4deg) translate(-8px, 6px)' }}
                        />
                      </>
                    )}

                    {/* Main Full-Bleed Rounded Photo */}
                    <div className="relative h-full w-full overflow-hidden rounded-[20px] bg-[#141416] shadow-[0_24px_48px_rgba(0,0,0,0.75)]">
                      <img
                        src={photoImageUrl(item.bestPhoto.id, 'preview')}
                        alt=""
                        draggable={false}
                        className="h-full w-full object-cover"
                      />

                      {/* Video Duration & Size Badges */}
                      {item.bestPhoto.media_type === 'video' && (
                        <>
                          <div className="absolute top-2.5 left-2.5 flex items-center gap-1 rounded-full bg-black/65 px-2.5 py-1 text-[11px] font-semibold text-white backdrop-blur-md">
                            <Film className="h-3 w-3" />
                            {formatDurationMs(item.bestPhoto.duration_ms)}
                          </div>
                          <div className="absolute bottom-2.5 left-2.5 rounded-full bg-[#EF4444]/85 px-2.5 py-0.5 text-[11px] font-bold text-white">
                            {formatBytes(item.bestPhoto.size_bytes)}
                          </div>
                        </>
                      )}

                      {/* Yellow Star Badge Top-Left for Best Shot / Favorite (Exact zh_05.png!) */}
                      {item.bestPhoto.media_type !== 'video' && (showAsStack || item.bestPhoto.is_favorite === 1) && (
                        <div className="absolute top-2.5 left-2.5 flex h-6 w-6 items-center justify-center rounded-full bg-black/35 backdrop-blur-xs">
                          <Star className="h-3.5 w-3.5 fill-[#FFD60A] text-[#FFD60A]" />
                        </div>
                      )}

                      {/* Stack Count Pill Bottom-Left (Exact zh_05.png!) */}
                      {showAsStack && (
                        <button
                          onClick={(e) => {
                            e.stopPropagation();
                            setComparingItem(item);
                          }}
                          className="absolute bottom-2.5 left-2.5 flex items-center gap-1 rounded-full bg-black/55 px-2.5 py-1 text-xs font-medium text-white backdrop-blur-md cursor-pointer"
                        >
                          <Copy className="h-3 w-3" />
                          {remainingStackCount}
                        </button>
                      )}
                    </div>
                  </motion.div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Bottom-Left Slidebox-Style Inline One-Tap Archive Capsule Rail (P1) */}
      {activeItem && (
        <div className="fixed bottom-7 left-7 z-30 flex max-w-[62vw] flex-col gap-1.5">
          <div className="pl-1 text-[10px] text-white/45">一键归档到相册（自动切下一张）</div>
          <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
            <button
              onClick={() => void handleToggleFavorite(activeItem.bestPhoto)}
              className="glass-btn flex shrink-0 items-center gap-1.5 rounded-full px-3.5 py-2 text-xs font-semibold cursor-pointer"
              style={{
                borderColor: activeItem.bestPhoto.is_favorite ? 'rgba(255,214,10,0.55)' : undefined,
                color: activeItem.bestPhoto.is_favorite ? '#FFD60A' : '#FFFFFF',
              }}
            >
              <Star className={`h-3.5 w-3.5 ${activeItem.bestPhoto.is_favorite ? 'fill-[#FFD60A]' : ''}`} />
              精选
            </button>
            {customBooks.slice(0, 5).map((book) => (
              <button
                key={book.id}
                onClick={() => void handleArchiveActiveToBook(book.id, book.title)}
                className="glass-btn flex shrink-0 items-center gap-1.5 rounded-full px-3.5 py-2 text-xs font-medium cursor-pointer hover:bg-white/15"
              >
                <FolderPlus className="h-3.5 w-3.5 text-white/70" />
                {book.title}
              </button>
            ))}
            <button
              onClick={() => void handleQuickCreateBookAndArchive()}
              className="glass-btn flex shrink-0 items-center gap-1 rounded-full px-3 py-2 text-xs font-medium text-white/80 cursor-pointer hover:text-white"
            >
              <Plus className="h-3.5 w-3.5" />
              新建
            </button>
          </div>
        </div>
      )}

      {/* Bottom-Right Floating Undo + Delete Pill (Exact zh_05.png / zh_07.png!) */}
      <div className="fixed right-7 bottom-7 z-30 flex flex-col items-end gap-2.5">
        {history.length > 0 && (
          <button
            onClick={handleUndo}
            className="flex items-center gap-1.5 text-xs text-white/80 transition-opacity hover:text-white cursor-pointer"
          >
            <RotateCcw className="h-3.5 w-3.5" />
            撤销
          </button>
        )}

        {pendingPhotos.length > 0 ? (
          <button
            onClick={() => setConfirmOpen(true)}
            className="glass-btn flex min-w-[118px] flex-col items-center rounded-full px-5 py-2.5 cursor-pointer"
          >
            <span className="text-[15px] font-semibold leading-tight text-[#FF453A]">
              删除 {pendingPhotos.length} 张
            </span>
            <span className="mt-0.5 text-[11px] leading-tight text-white/55">
              {formatBytes(pendingBytes)}
            </span>
          </button>
        ) : (
          clampedIndex >= Math.max(0, visibleItems.length - 1) &&
          visibleItems.length > 0 && (
            <button
              onClick={() => void handleCommitCleanup()}
              disabled={committing}
              className="glass-btn rounded-full px-5 py-2.5 text-sm font-medium cursor-pointer"
            >
              完成本月
            </button>
          )
        )}
      </div>

      {/* Similar Stack Compare Overlay */}
      {comparingItem && (
        <StackCompareModal
          photos={comparingItem.photos}
          bestPhotoId={comparingItem.bestPhoto.id}
          initialPendingTrashIds={pendingTrashIds}
          onClose={() => setComparingItem(null)}
          onToggleFavorite={handleToggleFavorite}
          onApplyDecision={(keepIds, trashIds) => {
            const added: number[] = [];
            const removed: number[] = [];
            setPendingTrashIds((prev) => {
              const next = new Set(prev);
              for (const id of trashIds) {
                if (!next.has(id)) added.push(id);
                next.add(id);
              }
              for (const id of keepIds) {
                if (next.has(id)) removed.push(id);
                next.delete(id);
              }
              return next;
            });
            setHistory((h) => [
              ...h,
              { itemIndex: clampedIndex, addedTrashIds: added, removedTrashIds: removed },
            ]);
            setComparingItem(null);
          }}
        />
      )}

      {/* Pending Trash Confirmation */}
      <ConfirmTrashModal
        open={confirmOpen}
        photos={pendingPhotos}
        trashMode={trashMode}
        busy={committing}
        onRemoveFromPending={(id) => {
          setPendingTrashIds((prev) => {
            const next = new Set(prev);
            next.delete(id);
            return next;
          });
        }}
        onCancel={() => setConfirmOpen(false)}
        onConfirm={() => void handleCommitCleanup()}
      />

      {/* Celebratory Stamp Completion Card */}
      {completeData && (
        <MonthCompleteModal
          year={year}
          month={month}
          deletedCount={completeData.deletedIds.length}
          freedBytes={completeData.freedBytes}
          keptCount={completeData.keptCount}
          keptPhotos={completeData.keptPhotos}
          clearedDays={completeData.clearedDays}
          onContinueCleanup={() => {
            setCompleteData(null);
            void loadDeck(sort);
          }}
          onClose={onExit}
        />
      )}
    </div>
  );
}
