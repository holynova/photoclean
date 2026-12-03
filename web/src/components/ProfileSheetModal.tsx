import { useEffect, useState } from 'react';
import {
  ArrowUp,
  Award,
  CalendarHeart,
  Folder,
  FolderPlus,
  Library,
  Loader2,
  RefreshCw,
  RotateCcw,
  Sparkles,
  Trash2,
  Volume2,
  VolumeX,
  X,
} from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type { BrowseResult, FolderInfo, QuarantinedPhoto, ScanProgress, StatsResponse } from '../types';
import { formatBytes } from '../utils/format';

interface ProfileSheetModalProps {
  open: boolean;
  onClose: () => void;
  folders: FolderInfo[];
  scan: ScanProgress | null;
  trashMode: 'system' | 'quarantine';
  soundEnabled: boolean;
  onToggleSound: () => void;
  onChangeTrashMode: (mode: 'system' | 'quarantine') => Promise<void>;
  onOpenOnThisDay: () => void;
  onOpenCustomBooks: () => void;
  onOpenAnnualReport: () => void;
  onRefresh: () => Promise<void>;
}

export function ProfileSheetModal({
  open,
  onClose,
  folders,
  scan,
  trashMode,
  soundEnabled,
  onToggleSound,
  onChangeTrashMode,
  onOpenOnThisDay,
  onOpenCustomBooks,
  onOpenAnnualReport,
  onRefresh,
}: ProfileSheetModalProps) {
  const [tab, setTab] = useState<'folders' | 'history'>('folders');
  const [browse, setBrowse] = useState<BrowseResult | null>(null);
  const [manualPath, setManualPath] = useState('');
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [stats, setStats] = useState<StatsResponse | null>(null);
  const [quarantine, setQuarantine] = useState<QuarantinedPhoto[]>([]);

  const loadBrowse = async (dir?: string) => {
    setError(null);
    try {
      const res = await api.browseFs(dir);
      setBrowse(res);
      if (res.currentPath !== '__DRIVES__') setManualPath(res.currentPath);
    } catch (err) {
      setError((err as Error).message);
    }
  };

  const loadHistory = async () => {
    const [s, q] = await Promise.all([api.getStats(), api.getQuarantine()]);
    setStats(s);
    setQuarantine(q.photos);
  };

  useEffect(() => {
    if (!open) return;
    void loadBrowse();
    void loadHistory();
  }, [open]);

  if (!open) return null;

  const handleAdd = async (p: string) => {
    if (!p.trim()) return;
    setBusy('add');
    setError(null);
    try {
      await api.addFolder(p.trim());
      await onRefresh();
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setBusy(null);
    }
  };

  const handlePickNative = async () => {
    setBusy('pick');
    try {
      const { path } = await api.pickNativeFolder();
      if (path) {
        await api.addFolder(path);
        await onRefresh();
      }
    } finally {
      setBusy(null);
    }
  };

  const handleDemo = async () => {
    setBusy('demo');
    try {
      await api.generateDemo();
      await onRefresh();
      onClose();
    } finally {
      setBusy(null);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-md"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[86vh] w-full max-w-2xl flex-col overflow-hidden rounded-[28px] border border-white/12 bg-[#141417] text-white shadow-2xl"
      >
        {/* Top Row */}
        <div className="flex items-center justify-between border-b border-white/10 px-5 py-4">
          <div className="flex items-center gap-2">
            <button
              onClick={() => setTab('folders')}
              className="rounded-full px-3.5 py-1.5 text-xs font-semibold cursor-pointer"
              style={{
                backgroundColor: tab === 'folders' ? '#FFFFFF' : 'rgba(255,255,255,0.08)',
                color: tab === 'folders' ? '#000000' : '#FFFFFF',
              }}
            >
              本地相册
            </button>
            <button
              onClick={() => setTab('history')}
              className="rounded-full px-3.5 py-1.5 text-xs font-semibold cursor-pointer"
              style={{
                backgroundColor: tab === 'history' ? '#FFFFFF' : 'rgba(255,255,255,0.08)',
                color: tab === 'history' ? '#000000' : '#FFFFFF',
              }}
            >
              设置与记录
            </button>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={() => {
                onClose();
                onOpenOnThisDay();
              }}
              className="glass-btn flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs cursor-pointer"
            >
              <CalendarHeart className="h-3.5 w-3.5" />
              那年今日
            </button>
            <button
              onClick={() => {
                onClose();
                onOpenCustomBooks();
              }}
              className="glass-btn flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs cursor-pointer"
            >
              <Library className="h-3.5 w-3.5" />
              翻页书
            </button>
            <button
              onClick={() => {
                onClose();
                onOpenAnnualReport();
              }}
              className="glass-btn flex items-center gap-1.5 rounded-full px-3 py-1.5 text-xs text-[#D8CCFF] cursor-pointer"
            >
              <Award className="h-3.5 w-3.5" />
              年度战报
            </button>
            <button
              onClick={onClose}
              className="glass-btn flex h-8 w-8 items-center justify-center rounded-full cursor-pointer"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Body */}
        <div className="flex-1 space-y-4 overflow-y-auto p-5">
          {tab === 'folders' ? (
            <>
              {/* Active folders */}
              {folders.length > 0 && (
                <div className="space-y-2">
                  {folders.map((f) => (
                    <div
                      key={f.id}
                      className="flex items-center justify-between rounded-2xl border border-white/10 bg-white/5 px-4 py-3 text-xs"
                    >
                      <div className="min-w-0">
                        <div className="truncate font-semibold text-white">{f.name}</div>
                        <div className="truncate text-[11px] text-white/45">{f.path}</div>
                      </div>
                      <div className="ml-3 flex shrink-0 items-center gap-2">
                        <span className="text-white/55">{f.photo_count} 张</span>
                        <button
                          onClick={async () => {
                            await api.triggerScan(f.id);
                            await onRefresh();
                          }}
                          className="rounded-full p-1.5 hover:bg-white/10 cursor-pointer"
                        >
                          <RefreshCw className={`h-3.5 w-3.5 ${scan?.scanning ? 'animate-spin' : ''}`} />
                        </button>
                        <button
                          onClick={async () => {
                            await api.removeFolder(f.id);
                            await onRefresh();
                          }}
                          className="rounded-full p-1.5 text-white/60 hover:text-[#FF453A] cursor-pointer"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}

              {/* Quick action buttons */}
              <div className="flex flex-wrap gap-2">
                <button
                  onClick={() => void handlePickNative()}
                  disabled={busy === 'pick'}
                  className="flex items-center gap-1.5 rounded-full bg-white px-4 py-2 text-xs font-semibold text-black cursor-pointer"
                >
                  {busy === 'pick' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <FolderPlus className="h-3.5 w-3.5" />}
                  选择系统文件夹
                </button>
                <button
                  onClick={() => void handleDemo()}
                  disabled={busy === 'demo'}
                  className="glass-btn flex items-center gap-1.5 rounded-full px-4 py-2 text-xs font-medium cursor-pointer"
                >
                  {busy === 'demo' ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <Sparkles className="h-3.5 w-3.5" />}
                  体验相册
                </button>
              </div>

              {error && <div className="text-xs text-[#FF453A]">{error}</div>}

              {/* Path input */}
              <div className="flex gap-2">
                <input
                  value={manualPath}
                  onChange={(e) => setManualPath(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') void loadBrowse(manualPath);
                  }}
                  placeholder="/Users/.../Pictures 或 D:\Photos"
                  className="flex-1 rounded-full border border-white/15 bg-white/5 px-4 py-2 text-xs text-white outline-none"
                />
                <button
                  onClick={() => void handleAdd(manualPath)}
                  disabled={busy === 'add'}
                  className="glass-btn rounded-full px-4 py-2 text-xs font-semibold cursor-pointer"
                >
                  添加
                </button>
              </div>

              {/* Directory Browser */}
              {browse && (
                <div className="overflow-hidden rounded-2xl border border-white/10 bg-white/[0.03]">
                  <div className="flex items-center justify-between border-b border-white/10 px-3.5 py-2 text-[11px] text-white/55">
                    <span className="truncate font-mono">{browse.currentPath}</span>
                    {browse.parentPath && (
                      <button
                        onClick={() => void loadBrowse(browse.parentPath!)}
                        className="ml-2 flex shrink-0 items-center gap-1 text-white/80 hover:text-white cursor-pointer"
                      >
                        <ArrowUp className="h-3 w-3" />
                        上级
                      </button>
                    )}
                  </div>
                  <div className="max-h-48 divide-y divide-white/5 overflow-y-auto">
                    {browse.entries.map((entry) => (
                      <div
                        key={entry.path}
                        className="flex items-center justify-between px-3.5 py-2 text-xs hover:bg-white/5"
                      >
                        <button
                          onClick={() => void loadBrowse(entry.path)}
                          className="flex min-w-0 flex-1 items-center gap-2 text-left cursor-pointer"
                        >
                          <Folder className="h-3.5 w-3.5 shrink-0 text-white/50" />
                          <span className="truncate">{entry.name}</span>
                        </button>
                        <button
                          onClick={() => void handleAdd(entry.path)}
                          className="rounded-full bg-white/10 px-2.5 py-1 text-[11px] hover:bg-white/20 cursor-pointer"
                        >
                          添加
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </>
          ) : (
            <div className="space-y-4">
              {stats && (
                <div className="grid grid-cols-3 gap-2.5 text-center">
                  <div className="rounded-2xl border border-white/10 bg-white/5 p-3">
                    <div className="font-serif-num text-xl font-bold text-white">
                      {formatBytes(stats.cleanupTotals.total_freed_bytes)}
                    </div>
                    <div className="mt-0.5 text-[11px] text-white/45">已释放</div>
                  </div>
                  <div className="rounded-2xl border border-white/10 bg-white/5 p-3">
                    <div className="font-serif-num text-xl font-bold text-white">
                      {stats.cleanedMonths.length}
                    </div>
                    <div className="mt-0.5 text-[11px] text-white/45">已清理月份</div>
                  </div>
                  <div className="rounded-2xl border border-white/10 bg-white/5 p-3">
                    <div className="font-serif-num text-xl font-bold text-white">
                      {stats.overview.total_photos}
                    </div>
                    <div className="mt-0.5 text-[11px] text-white/45">照片总数</div>
                  </div>
                </div>
              )}

              {/* Settings rows */}
              <div className="space-y-2">
                <div className="flex items-center justify-between rounded-2xl border border-white/10 bg-white/5 px-4 py-3 text-xs">
                  <span>删除去向</span>
                  <div className="flex gap-1.5">
                    <button
                      onClick={() => void onChangeTrashMode('system')}
                      className="rounded-full px-3 py-1 font-medium cursor-pointer"
                      style={{
                        backgroundColor: trashMode === 'system' ? '#FFFFFF' : 'rgba(255,255,255,0.1)',
                        color: trashMode === 'system' ? '#000' : '#FFF',
                      }}
                    >
                      系统回收站
                    </button>
                    <button
                      onClick={() => void onChangeTrashMode('quarantine')}
                      className="rounded-full px-3 py-1 font-medium cursor-pointer"
                      style={{
                        backgroundColor: trashMode === 'quarantine' ? '#FFFFFF' : 'rgba(255,255,255,0.1)',
                        color: trashMode === 'quarantine' ? '#000' : '#FFF',
                      }}
                    >
                      隔离区
                    </button>
                  </div>
                </div>

                <div className="flex items-center justify-between rounded-2xl border border-white/10 bg-white/5 px-4 py-3 text-xs">
                  <span>翻页与盖章音效</span>
                  <button
                    onClick={onToggleSound}
                    className="glass-btn flex items-center gap-1.5 rounded-full px-3 py-1 cursor-pointer"
                  >
                    {soundEnabled ? <Volume2 className="h-3.5 w-3.5" /> : <VolumeX className="h-3.5 w-3.5" />}
                    {soundEnabled ? '开启' : '静音'}
                  </button>
                </div>
              </div>

              {/* Quarantine restore list */}
              {quarantine.length > 0 && (
                <div>
                  <div className="mb-2 text-xs text-white/55">隔离区 ({quarantine.length})</div>
                  <div className="grid grid-cols-4 gap-2">
                    {quarantine.map((p) => (
                      <div
                        key={p.id}
                        className="relative aspect-square overflow-hidden rounded-xl bg-black"
                      >
                        <img
                          src={photoImageUrl(p.id, 'thumb')}
                          alt=""
                          className="h-full w-full object-cover"
                        />
                        <button
                          onClick={async () => {
                            await api.restoreQuarantined(p.id);
                            await loadHistory();
                            await onRefresh();
                          }}
                          className="absolute inset-x-1 bottom-1 flex items-center justify-center gap-1 rounded-full bg-black/75 py-1 text-[10px] text-white cursor-pointer"
                        >
                          <RotateCcw className="h-2.5 w-2.5" />
                          还原
                        </button>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
