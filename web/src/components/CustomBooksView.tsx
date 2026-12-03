import { useEffect, useState } from 'react';
import { AnimatePresence, motion } from 'framer-motion';
import { Check, ChevronLeft, Plus, SquarePen, Trash2, X } from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type { CustomBookSummary, PhotoMeta } from '../types';
import { YEAR_BAND_COLORS } from '../utils/monthTheme';
import { playPaperFlip } from '../utils/sound';

interface CustomBooksViewProps {
  onBack: () => void;
  onOpenLightbox: (photos: PhotoMeta[], index: number) => void;
}

export function CustomBooksView({ onBack, onOpenLightbox }: CustomBooksViewProps) {
  const [books, setBooks] = useState<CustomBookSummary[]>([]);
  const [creating, setCreating] = useState(false);
  const [allPhotos, setAllPhotos] = useState<PhotoMeta[]>([]);
  const [title, setTitle] = useState('');
  const [accent, setAccent] = useState(YEAR_BAND_COLORS[0]);
  const [selectedIds, setSelectedIds] = useState<Set<number>>(new Set());
  const [saving, setSaving] = useState(false);

  const [activeBook, setActiveBook] = useState<{
    book: CustomBookSummary;
    photos: PhotoMeta[];
  } | null>(null);
  const [pageIdx, setPageIdx] = useState(0);
  const [dir, setDir] = useState<1 | -1>(1);

  const loadBooks = async () => {
    const res = await api.getCustomBooks();
    setBooks(res.books);
  };

  useEffect(() => {
    void loadBooks();
  }, []);

  const openCreate = async () => {
    setCreating(true);
    setTitle('');
    setSelectedIds(new Set());
    const { photos } = await api.getPhotos({ limit: 120 });
    setAllPhotos(photos);
  };

  const handleCreate = async () => {
    if (!title.trim() || selectedIds.size === 0) return;
    setSaving(true);
    try {
      await api.createCustomBook({
        title: title.trim(),
        accent_color: accent,
        photoIds: Array.from(selectedIds),
      });
      await loadBooks();
      setCreating(false);
    } finally {
      setSaving(false);
    }
  };

  const openReader = async (id: number) => {
    playPaperFlip();
    const res = await api.getCustomBookDetail(id);
    setActiveBook(res);
    setPageIdx(0);
  };

  // Full-Bleed 3D Photo Flipbook Reader (Exact 05-06.webp!)
  if (activeBook) {
    const photos = activeBook.photos;
    const current = photos[pageIdx];
    const go = (next: number) => {
      if (next < 0 || next >= photos.length || next === pageIdx) return;
      setDir(next > pageIdx ? 1 : -1);
      setPageIdx(next);
      playPaperFlip();
    };
    const leftPeeks = [pageIdx - 3, pageIdx - 2, pageIdx - 1].filter((i) => i >= 0);
    const rightPeeks = [pageIdx + 1, pageIdx + 2, pageIdx + 3].filter((i) => i < photos.length);

    return (
      <div className="relative flex h-screen w-screen select-none flex-col items-center justify-between overflow-hidden bg-[#0E0E10] px-6 py-6">
        <div className="z-30 flex w-full max-w-5xl items-center justify-between">
          <button
            onClick={() => setActiveBook(null)}
            className="glass-btn flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
          >
            <ChevronLeft className="h-5 w-5" />
          </button>

          <button
            onClick={async () => {
              await api.deleteCustomBook(activeBook.book.id);
              setActiveBook(null);
              await loadBooks();
            }}
            aria-label="删除主题书"
            className="glass-btn flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
          >
            <Trash2 className="h-4 w-4" />
          </button>
        </div>

        <div className="flex w-full flex-1 flex-col items-center justify-center gap-5">
          <div className="text-xl font-bold text-white">{activeBook.book.title}</div>

          {current && (
            <div
              className="relative flex w-full max-w-[840px] items-center justify-center"
              style={{ perspective: '2200px' }}
            >
              {leftPeeks.map((i) => {
                const d = pageIdx - i;
                return (
                  <button
                    key={`cl-${i}`}
                    onClick={() => go(i)}
                    style={{
                      transform: `translateX(${-d * 34}px) scale(${1 - d * 0.04})`,
                      zIndex: 10 - d,
                    }}
                    className="absolute left-6 hidden h-[400px] w-[130px] overflow-hidden rounded-l-[28px] bg-neutral-800 shadow-xl md:block cursor-pointer"
                  >
                    <img
                      src={photoImageUrl(photos[i].id, 'thumb')}
                      alt=""
                      className="h-full w-full object-cover opacity-80"
                    />
                    <span className="absolute bottom-3 left-3 text-xs text-white/75">
                      {i * 2 + 1}
                    </span>
                  </button>
                );
              })}

              {rightPeeks.map((i) => {
                const d = i - pageIdx;
                return (
                  <button
                    key={`cr-${i}`}
                    onClick={() => go(i)}
                    style={{
                      transform: `translateX(${d * 34}px) scale(${1 - d * 0.04})`,
                      zIndex: 10 - d,
                    }}
                    className="absolute right-6 hidden h-[400px] w-[130px] overflow-hidden rounded-r-[28px] bg-neutral-800 shadow-xl md:block cursor-pointer"
                  >
                    <img
                      src={photoImageUrl(photos[i].id, 'thumb')}
                      alt=""
                      className="h-full w-full object-cover opacity-80"
                    />
                    <span className="absolute right-3 bottom-3 text-xs text-white/75">
                      {i * 2 + 2}
                    </span>
                  </button>
                );
              })}

              <AnimatePresence mode="wait" initial={false}>
                <motion.button
                  key={current.id}
                  onClick={() => onOpenLightbox(photos, pageIdx)}
                  initial={{ opacity: 0.4, rotateY: dir > 0 ? 18 : -18 }}
                  animate={{ opacity: 1, rotateY: 0 }}
                  exit={{ opacity: 0.3, rotateY: dir > 0 ? -18 : 18 }}
                  transition={{ duration: 0.28 }}
                  className="relative z-20 aspect-[16/10] w-full max-w-[660px] overflow-hidden rounded-[28px] bg-[#141416] shadow-[0_32px_70px_rgba(0,0,0,0.8)] cursor-pointer"
                >
                  <img
                    src={photoImageUrl(current.id, 'preview')}
                    alt=""
                    className="h-full w-full object-cover"
                  />
                  <div className="book-fold-crease pointer-events-none absolute inset-y-0 left-1/2 w-10 -translate-x-1/2" />
                  <span className="absolute bottom-3 left-4 text-xs text-white/75">
                    {pageIdx * 2 + 1}
                  </span>
                  <span className="absolute right-4 bottom-3 text-xs text-white/75">
                    {pageIdx * 2 + 2}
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

  return (
    <div className="relative flex h-screen w-screen flex-col overflow-hidden bg-black px-6 py-6">
      <div className="mx-auto flex w-full max-w-5xl items-center justify-between">
        <button
          onClick={onBack}
          className="glass-btn flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
        >
          <ChevronLeft className="h-5 w-5" />
        </button>

        <span className="text-lg font-bold text-white">翻页书</span>

        <button
          onClick={() => void openCreate()}
          className="glass-btn flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
        >
          <SquarePen className="h-5 w-5" />
        </button>
      </div>

      <div className="mx-auto flex w-full max-w-5xl flex-1 items-center justify-center">
        {books.length === 0 ? (
          <button
            onClick={() => void openCreate()}
            className="glass-btn flex items-center gap-2 rounded-full px-6 py-3 text-sm font-medium cursor-pointer"
          >
            <Plus className="h-4 w-4" />
            新建翻页书
          </button>
        ) : (
          <div className="flex flex-wrap items-center justify-center gap-12">
            {books.map((book) => (
              <button
                key={book.id}
                onClick={() => void openReader(book.id)}
                className="group relative h-[240px] w-[205px] transition-transform hover:-translate-y-2 cursor-pointer"
              >
                <div
                  className="absolute inset-y-[3px] right-[-22px] left-[16px] bg-white"
                  style={{ borderRadius: '6px 24px 24px 6px' }}
                />
                <div
                  className="absolute inset-y-[2px] right-[-12px] left-[8px]"
                  style={{
                    backgroundColor: book.accent_color || YEAR_BAND_COLORS[0],
                    borderRadius: '6px 22px 22px 6px',
                  }}
                />
                <div
                  className="relative h-full w-full overflow-hidden bg-[#16161A] shadow-2xl"
                  style={{ borderRadius: '4px 20px 20px 4px' }}
                >
                  {book.cover_photo_id && (
                    <img
                      src={photoImageUrl(book.cover_photo_id, 'preview')}
                      alt=""
                      className="h-full w-full object-cover"
                    />
                  )}
                  <div className="absolute inset-x-0 bottom-0 bg-gradient-to-t from-black/75 to-transparent px-4 py-3 text-left">
                    <div className="text-base font-bold text-white">{book.title}</div>
                  </div>
                </div>
              </button>
            ))}
          </div>
        )}
      </div>

      {creating && (
        <div className="fixed inset-0 z-50 flex flex-col bg-black/95 px-6 py-6 backdrop-blur-xl">
          <div className="mx-auto flex w-full max-w-3xl items-center justify-between">
            <button
              onClick={() => setCreating(false)}
              className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
            >
              <X className="h-5 w-5" />
            </button>
            <span className="text-base font-bold text-white">选择照片 ({selectedIds.size})</span>
            <button
              onClick={() => void handleCreate()}
              disabled={saving || !title.trim() || selectedIds.size === 0}
              className="glass-btn flex h-11 w-11 items-center justify-center rounded-full disabled:opacity-35 cursor-pointer"
            >
              <Check className="h-5 w-5" />
            </button>
          </div>

          <div className="mx-auto mt-4 flex w-full max-w-3xl items-center gap-3">
            <input
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="输入书名"
              className="flex-1 rounded-full border border-white/15 bg-white/8 px-4 py-2.5 text-sm text-white outline-none placeholder:text-white/35"
            />
            <div className="flex gap-1.5">
              {YEAR_BAND_COLORS.slice(0, 5).map((c) => (
                <button
                  key={c}
                  onClick={() => setAccent(c)}
                  className="h-7 w-7 rounded-full cursor-pointer"
                  style={{
                    backgroundColor: c,
                    boxShadow: accent === c ? '0 0 0 2px #000, 0 0 0 4px #fff' : 'none',
                  }}
                />
              ))}
            </div>
          </div>

          <div className="mx-auto mt-4 grid w-full max-w-3xl flex-1 grid-cols-3 gap-2.5 overflow-y-auto sm:grid-cols-5">
            {allPhotos.map((p) => {
              const sel = selectedIds.has(p.id);
              return (
                <button
                  key={p.id}
                  onClick={() =>
                    setSelectedIds((prev) => {
                      const next = new Set(prev);
                      if (next.has(p.id)) next.delete(p.id);
                      else next.add(p.id);
                      return next;
                    })
                  }
                  className="relative aspect-square overflow-hidden rounded-xl cursor-pointer"
                >
                  <img
                    src={photoImageUrl(p.id, 'thumb')}
                    alt=""
                    className="h-full w-full object-cover"
                  />
                  <div
                    className="absolute top-2 right-2 flex h-5 w-5 items-center justify-center rounded-full border-2"
                    style={{
                      backgroundColor: sel ? '#0A84FF' : 'rgba(0,0,0,0.25)',
                      borderColor: '#FFFFFF',
                    }}
                  >
                    {sel && <Check className="h-3 w-3 stroke-[3] text-white" />}
                  </div>
                </button>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
