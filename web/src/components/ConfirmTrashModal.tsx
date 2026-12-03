import { X } from 'lucide-react';
import { photoImageUrl } from '../api/client';
import type { PhotoMeta } from '../types';
import { formatBytes } from '../utils/format';

interface ConfirmTrashModalProps {
  open: boolean;
  photos: PhotoMeta[];
  trashMode: 'system' | 'quarantine';
  busy: boolean;
  onRemoveFromPending: (photoId: number) => void;
  onCancel: () => void;
  onConfirm: () => void;
}

export function ConfirmTrashModal({
  open,
  photos,
  busy,
  onRemoveFromPending,
  onCancel,
  onConfirm,
}: ConfirmTrashModalProps) {
  if (!open) return null;
  const totalBytes = photos.reduce((s, p) => s + p.size_bytes, 0);

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-md"
      onClick={onCancel}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-md overflow-hidden rounded-[28px] border border-white/12 bg-[#1A1A1E] p-5 text-white shadow-2xl"
      >
        <div className="mb-4 flex items-center justify-between">
          <div className="text-base font-semibold">
            删除 {photos.length} 张照片 ({formatBytes(totalBytes)})
          </div>
          <button
            onClick={onCancel}
            className="glass-btn flex h-8 w-8 items-center justify-center rounded-full cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="grid max-h-60 grid-cols-4 gap-2 overflow-y-auto">
          {photos.map((p) => (
            <button
              key={p.id}
              onClick={() => onRemoveFromPending(p.id)}
              title="点击移出待删"
              className="group relative aspect-square overflow-hidden rounded-xl bg-black cursor-pointer"
            >
              <img
                src={photoImageUrl(p.id, 'thumb')}
                alt=""
                className="h-full w-full object-cover transition-opacity group-hover:opacity-60"
              />
              <span className="absolute top-1 right-1 flex h-5 w-5 items-center justify-center rounded-full bg-black/70 text-white opacity-0 group-hover:opacity-100">
                <X className="h-3 w-3" />
              </span>
            </button>
          ))}
        </div>

        <div className="mt-5 flex flex-col gap-2">
          <button
            onClick={onConfirm}
            disabled={busy}
            className="h-12 w-full rounded-full bg-[#FF453A] text-sm font-semibold text-white transition-opacity hover:opacity-90 disabled:opacity-50 cursor-pointer"
          >
            {busy ? '清理中…' : `删除 ${photos.length} 张`}
          </button>
          <button
            onClick={onCancel}
            disabled={busy}
            className="glass-btn h-11 w-full rounded-full text-sm font-medium cursor-pointer"
          >
            取消
          </button>
        </div>
      </div>
    </div>
  );
}
