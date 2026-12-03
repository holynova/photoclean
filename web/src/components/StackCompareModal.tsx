import { useState } from 'react';
import { Check, ChevronLeft, Star } from 'lucide-react';
import { photoImageUrl } from '../api/client';
import type { PhotoMeta } from '../types';
import { formatBytes } from '../utils/format';

interface StackCompareModalProps {
  photos: PhotoMeta[];
  bestPhotoId: number;
  initialPendingTrashIds: Set<number>;
  onClose: () => void;
  onApplyDecision: (keepIds: number[], trashIds: number[]) => void;
  onToggleFavorite: (photo: PhotoMeta) => void;
}

export function StackCompareModal({
  photos,
  bestPhotoId,
  initialPendingTrashIds,
  onClose,
  onApplyDecision,
}: StackCompareModalProps) {
  const [keepSet, setKeepSet] = useState<Set<number>>(() => {
    const hasAnyMarked = photos.some((p) => initialPendingTrashIds.has(p.id));
    if (hasAnyMarked) {
      return new Set(photos.filter((p) => !initialPendingTrashIds.has(p.id)).map((p) => p.id));
    }
    return new Set([bestPhotoId]);
  });

  const toggleKeep = (id: number) => {
    setKeepSet((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const discardPhotos = photos.filter((p) => !keepSet.has(p.id));

  return (
    <div className="fixed inset-0 z-50 flex flex-col bg-black/95 backdrop-blur-xl">
      {/* Top Bar: (<) left, centered count, (✓) right */}
      <div className="mx-auto flex w-full max-w-4xl items-center justify-between px-6 pt-6 pb-4">
        <button
          onClick={onClose}
          className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
        >
          <ChevronLeft className="h-5 w-5" />
        </button>

        <div className="text-base font-semibold text-white">{photos.length} 张相似</div>

        <button
          onClick={() =>
            onApplyDecision(
              Array.from(keepSet),
              discardPhotos.map((p) => p.id)
            )
          }
          className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
        >
          <Check className="h-5 w-5" />
        </button>
      </div>

      {/* Photo Comparison Grid */}
      <div className="mx-auto grid w-full max-w-4xl flex-1 grid-cols-2 gap-4 overflow-y-auto px-6 py-4 sm:grid-cols-3">
        {photos.map((photo) => {
          const isBest = photo.id === bestPhotoId;
          const kept = keepSet.has(photo.id);
          return (
            <button
              key={photo.id}
              onClick={() => toggleKeep(photo.id)}
              className="relative aspect-[3/4] overflow-hidden rounded-[20px] bg-[#141416] transition-all cursor-pointer"
              style={{
                opacity: kept ? 1 : 0.42,
                boxShadow: kept ? '0 0 0 2px rgba(255,255,255,0.85)' : 'none',
              }}
            >
              <img
                src={photoImageUrl(photo.id, 'preview')}
                alt=""
                className="h-full w-full object-cover"
              />

              {isBest && (
                <div className="absolute top-2.5 left-2.5 flex h-7 w-7 items-center justify-center rounded-full bg-black/45 backdrop-blur-xs">
                  <Star className="h-4 w-4 fill-[#FFD60A] text-[#FFD60A]" />
                </div>
              )}

              <div
                className="absolute top-2.5 right-2.5 flex h-6 w-6 items-center justify-center rounded-full border-2"
                style={{
                  backgroundColor: kept ? '#0A84FF' : 'rgba(0,0,0,0.3)',
                  borderColor: kept ? '#FFFFFF' : 'rgba(255,255,255,0.75)',
                }}
              >
                {kept && <Check className="h-3.5 w-3.5 stroke-[3] text-white" />}
              </div>

              <span className="absolute right-2.5 bottom-2.5 rounded-full bg-black/55 px-2 py-0.5 text-[11px] text-white/90 backdrop-blur-xs">
                {formatBytes(photo.size_bytes)}
              </span>
            </button>
          );
        })}
      </div>

      {/* Minimal Bottom Confirm Pill */}
      <div className="flex justify-center pb-7 pt-3">
        <button
          onClick={() =>
            onApplyDecision(
              Array.from(keepSet),
              discardPhotos.map((p) => p.id)
            )
          }
          className="rounded-full bg-white px-8 py-3 text-sm font-semibold text-black transition-opacity hover:opacity-90 cursor-pointer"
        >
          保留 {keepSet.size} 张 · 删除 {discardPhotos.length} 张
        </button>
      </div>
    </div>
  );
}
