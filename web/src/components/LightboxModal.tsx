import { useEffect } from 'react';
import { ChevronLeft, ChevronRight, Heart, Trash2, X } from 'lucide-react';
import { photoImageUrl } from '../api/client';
import type { PhotoMeta } from '../types';

interface LightboxModalProps {
  photos: PhotoMeta[];
  index: number;
  onChangeIndex: (next: number) => void;
  onClose: () => void;
  onToggleFavorite: (photo: PhotoMeta) => void;
  onTrashSingle?: (photo: PhotoMeta) => void;
}

export function LightboxModal({
  photos,
  index,
  onChangeIndex,
  onClose,
  onToggleFavorite,
  onTrashSingle,
}: LightboxModalProps) {
  const photo = photos[index];

  useEffect(() => {
    if (!photo) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
      if (e.key === 'ArrowRight' && index < photos.length - 1) onChangeIndex(index + 1);
      if (e.key === 'ArrowLeft' && index > 0) onChangeIndex(index - 1);
      if (e.key.toLowerCase() === 'f') onToggleFavorite(photo);
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [photo, index, photos.length]);

  if (!photo) return null;

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col bg-black"
      onClick={onClose}
    >
      {/* Minimal Glass Controls */}
      <div
        className="flex items-center justify-between px-6 py-5"
        onClick={(e) => e.stopPropagation()}
      >
        <button
          onClick={onClose}
          className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
        >
          <X className="h-5 w-5" />
        </button>

        <div className="font-serif-num text-sm font-medium text-white/80">
          {photo.year}.{photo.month}.{photo.day}
        </div>

        <div className="flex items-center gap-2">
          <button
            onClick={() => onToggleFavorite(photo)}
            className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
          >
            <Heart
              className={`h-4 w-4 ${photo.is_favorite ? 'fill-[#FF453A] text-[#FF453A]' : ''}`}
            />
          </button>

          {onTrashSingle && (
            <button
              onClick={() => onTrashSingle(photo)}
              className="glass-btn flex h-11 w-11 items-center justify-center rounded-full text-[#FF453A] cursor-pointer"
            >
              <Trash2 className="h-4 w-4" />
            </button>
          )}
        </div>
      </div>

      {/* Photo Stage */}
      <div className="relative flex flex-1 items-center justify-center overflow-hidden px-14 pb-8">
        {index > 0 && (
          <button
            onClick={(e) => {
              e.stopPropagation();
              onChangeIndex(index - 1);
            }}
            className="glass-btn absolute left-5 flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
          >
            <ChevronLeft className="h-5 w-5" />
          </button>
        )}

        <img
          src={photoImageUrl(photo.id, 'preview')}
          alt=""
          onClick={(e) => e.stopPropagation()}
          className="max-h-full max-w-full rounded-2xl object-contain"
        />

        {index < photos.length - 1 && (
          <button
            onClick={(e) => {
              e.stopPropagation();
              onChangeIndex(index + 1);
            }}
            className="glass-btn absolute right-5 flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
          >
            <ChevronRight className="h-5 w-5" />
          </button>
        )}
      </div>
    </div>
  );
}
