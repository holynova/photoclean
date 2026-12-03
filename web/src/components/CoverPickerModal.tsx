import { useState } from 'react';
import { Check, ChevronLeft, RotateCcw } from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type { PhotoMeta } from '../types';

interface CoverPickerModalProps {
  year: number;
  currentCoverId: number | null;
  photos: PhotoMeta[];
  onClose: () => void;
  onSaved: () => Promise<void>;
}

export function CoverPickerModal({
  year,
  currentCoverId,
  photos,
  onClose,
  onSaved,
}: CoverPickerModalProps) {
  const [selectedId, setSelectedId] = useState<number | null>(currentCoverId);
  const [saving, setSaving] = useState(false);

  const handleSave = async () => {
    setSaving(true);
    try {
      await api.updateYearbook(year, { cover_photo_id: selectedId });
      await onSaved();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col overflow-hidden"
      style={{
        background:
          'radial-gradient(circle at 20% 10%, #2B1F38 0%, #111014 55%, #070709 100%)',
      }}
    >
      {/* Top Bar: (<) left, (↻) and (✓) right — Exact 07.webp layout */}
      <div className="mx-auto flex w-full max-w-3xl items-center justify-between px-6 pt-6 pb-3">
        <button
          onClick={onClose}
          className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
        >
          <ChevronLeft className="h-5 w-5" />
        </button>

        <div className="flex items-center gap-2.5">
          <button
            onClick={() => setSelectedId(null)}
            aria-label="重置默认封面"
            className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
          >
            <RotateCcw className="h-4 w-4" />
          </button>
          <button
            onClick={() => void handleSave()}
            disabled={saving}
            aria-label="确认"
            className="glass-btn flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
          >
            <Check className="h-5 w-5" />
          </button>
        </div>
      </div>

      {/* Centered Title */}
      <h2 className="py-2 text-center text-xl font-bold text-white">选择封面</h2>

      {/* Cover Grid */}
      <div className="mx-auto grid w-full max-w-3xl flex-1 grid-cols-2 gap-4 overflow-y-auto px-6 py-4 sm:grid-cols-3 md:grid-cols-4">
        {photos.slice(0, 60).map((p) => {
          const isSelected = selectedId === p.id;
          return (
            <button
              key={p.id}
              onClick={() => setSelectedId(p.id)}
              className="group relative aspect-[3/4] overflow-hidden bg-neutral-900 shadow-lg transition-transform hover:scale-[1.02] cursor-pointer"
              style={{ borderRadius: '4px 18px 18px 4px' }}
            >
              <img
                src={photoImageUrl(p.id, 'thumb')}
                alt=""
                loading="lazy"
                className="h-full w-full object-cover"
              />
              {/* Giant serif year overlaid at top */}
              <div className="font-serif-num pointer-events-none absolute inset-x-0 top-2 text-center text-4xl font-bold text-white/95 drop-shadow-[0_2px_8px_rgba(0,0,0,0.45)]">
                {year}
              </div>

              {/* Top-right selection circle */}
              <div
                className="absolute top-2.5 right-2.5 flex h-6 w-6 items-center justify-center rounded-full border-2 transition-colors"
                style={{
                  backgroundColor: isSelected ? '#0A84FF' : 'rgba(0,0,0,0.2)',
                  borderColor: isSelected ? '#FFFFFF' : 'rgba(255,255,255,0.85)',
                }}
              >
                {isSelected && <Check className="h-3.5 w-3.5 stroke-[3] text-white" />}
              </div>
            </button>
          );
        })}
      </div>
    </div>
  );
}
