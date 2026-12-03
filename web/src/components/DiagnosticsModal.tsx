import { useEffect, useState } from 'react';
import {
  ChevronRight,
  Copy,
  Dices,
  Film,
  Loader2,
  Smartphone,
  Sparkles,
  X,
} from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type { DiagnosticsResponse, SpecialCleanupMode } from '../types';
import { formatBytes } from '../utils/format';

interface DiagnosticsModalProps {
  open: boolean;
  onClose: () => void;
  onStartSpecialCleanup: (mode: SpecialCleanupMode) => void;
}

export function DiagnosticsModal({
  open,
  onClose,
  onStartSpecialCleanup,
}: DiagnosticsModalProps) {
  const [data, setData] = useState<DiagnosticsResponse | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!open) return;
    setLoading(true);
    api
      .getDiagnostics()
      .then(setData)
      .finally(() => setLoading(false));
  }, [open]);

  if (!open) return null;

  const totalReclaim = data?.totalReclaimableBytes || 0;
  const vidPct = totalReclaim > 0 ? Math.round(((data?.largeVideos.bytes || 0) / totalReclaim) * 100) : 0;
  const simPct = totalReclaim > 0 ? Math.round(((data?.similarBursts.bytes || 0) / totalReclaim) * 100) : 0;
  const scrPct = totalReclaim > 0 ? Math.max(0, 100 - vidPct - simPct) : 0;

  const progress = data?.globalProgress.percent || 0;
  const circumference = 2 * Math.PI * 38;
  const dashOffset = circumference * (1 - progress / 100);

  const launch = (mode: SpecialCleanupMode) => {
    onClose();
    onStartSpecialCleanup(mode);
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4 backdrop-blur-md"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="flex max-h-[88vh] w-full max-w-3xl flex-col overflow-hidden rounded-[28px] border border-white/12 bg-[#0D0D10] text-white shadow-2xl"
      >
        <div className="flex items-center justify-between border-b border-white/10 px-6 py-4">
          <div className="flex items-center gap-2.5">
            <Sparkles className="h-4 w-4 text-[#C8AFFC]" />
            <span className="text-base font-bold">空间诊断中心 · 盲盒清理</span>
            <span className="rounded-full bg-emerald-500/15 px-2.5 py-0.5 text-[11px] font-semibold text-emerald-300">
              100% 本地扫描
            </span>
          </div>
          <button
            onClick={onClose}
            className="glass-btn flex h-9 w-9 items-center justify-center rounded-full cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-6">
          {loading || !data ? (
            <div className="flex h-64 items-center justify-center">
              <Loader2 className="h-7 w-7 animate-spin text-white/45" />
            </div>
          ) : (
            <div className="grid gap-5 md:grid-cols-2">
              {/* Left Column: Storage Reclaimable Diagnostics Card */}
              <div className="flex flex-col gap-4">
                <div
                  className="rounded-[24px] border border-white/10 p-5"
                  style={{
                    background: 'linear-gradient(155deg, #242429 0%, #141418 52%, #0B0B0E 100%)',
                  }}
                >
                  <div className="text-xs font-medium text-white/55">预计可释放空间</div>
                  <div className="font-serif-num stat-gradient mt-1 text-5xl font-extrabold tracking-tight">
                    {formatBytes(data.totalReclaimableBytes)}
                  </div>
                  <div className="mt-1.5 text-xs text-white/50">
                    共发现 {data.totalReclaimableCount} 项高占空冗余文件
                  </div>

                  {/* Segmented Reclaimable Bar */}
                  <div className="mt-4 flex h-2 overflow-hidden rounded-full bg-white/10">
                    {vidPct > 0 && <div style={{ width: `${vidPct}%` }} className="bg-[#FF5E57]" />}
                    {simPct > 0 && <div style={{ width: `${simPct}%` }} className="bg-[#A78BFA]" />}
                    {scrPct > 0 && <div style={{ width: `${scrPct}%` }} className="bg-[#38BDF8]" />}
                  </div>
                  <div className="mt-2 flex justify-between text-[11px] text-white/55">
                    <span>● 大视频 {vidPct}%</span>
                    <span>● 连拍 {simPct}%</span>
                    <span>● 截图 {scrPct}%</span>
                  </div>
                </div>

                {/* 3 Special Category Launchers */}
                <button
                  onClick={() => launch('videos')}
                  disabled={data.largeVideos.count === 0}
                  className="flex items-center justify-between rounded-2xl border border-white/10 bg-white/[0.045] px-4 py-3.5 text-left transition-colors hover:bg-white/[0.08] disabled:opacity-40 cursor-pointer"
                >
                  <div className="flex items-center gap-3">
                    <div className="flex h-11 w-11 items-center justify-center rounded-xl border border-[#FF5E57]/40 bg-[#FF5E57]/15 text-[#FF7B73]">
                      <Film className="h-5 w-5" />
                    </div>
                    <div>
                      <div className="text-sm font-bold text-white">大视频体积排行</div>
                      <div className="text-xs text-white/50">
                        {data.largeVideos.count > 0
                          ? `${data.largeVideos.count} 个视频 · 最大 ${formatBytes(data.largeVideos.largestBytes)}`
                          : '当前文件夹暂无视频'}
                      </div>
                    </div>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <span className="font-serif-num text-sm font-bold text-[#FF7B73]">
                      {formatBytes(data.largeVideos.bytes)}
                    </span>
                    <ChevronRight className="h-4 w-4 text-white/40" />
                  </div>
                </button>

                <button
                  onClick={() => launch('similar')}
                  disabled={data.similarBursts.stackCount === 0}
                  className="flex items-center justify-between rounded-2xl border border-white/10 bg-white/[0.045] px-4 py-3.5 text-left transition-colors hover:bg-white/[0.08] disabled:opacity-40 cursor-pointer"
                >
                  <div className="flex items-center gap-3">
                    <div className="flex h-11 w-11 items-center justify-center overflow-hidden rounded-xl border border-[#A78BFA]/40 bg-[#A78BFA]/15 text-[#C8AFFC]">
                      {data.similarBursts.previewIds[0] ? (
                        <img
                          src={photoImageUrl(data.similarBursts.previewIds[0], 'thumb')}
                          alt=""
                          className="h-full w-full object-cover"
                        />
                      ) : (
                        <Copy className="h-5 w-5" />
                      )}
                    </div>
                    <div>
                      <div className="text-sm font-bold text-white">相似连拍择优</div>
                      <div className="text-xs text-white/50">
                        {data.similarBursts.stackCount} 组连拍 · 可清理 {data.similarBursts.redundantCount} 张冗余
                      </div>
                    </div>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <span className="font-serif-num text-sm font-bold text-[#C8AFFC]">
                      {formatBytes(data.similarBursts.bytes)}
                    </span>
                    <ChevronRight className="h-4 w-4 text-white/40" />
                  </div>
                </button>

                <button
                  onClick={() => launch('screenshots')}
                  disabled={data.screenshots.count === 0}
                  className="flex items-center justify-between rounded-2xl border border-white/10 bg-white/[0.045] px-4 py-3.5 text-left transition-colors hover:bg-white/[0.08] disabled:opacity-40 cursor-pointer"
                >
                  <div className="flex items-center gap-3">
                    <div className="flex h-11 w-11 items-center justify-center overflow-hidden rounded-xl border border-[#38BDF8]/40 bg-[#38BDF8]/15 text-[#7DD3FC]">
                      {data.screenshots.previewIds[0] ? (
                        <img
                          src={photoImageUrl(data.screenshots.previewIds[0], 'thumb')}
                          alt=""
                          className="h-full w-full object-cover"
                        />
                      ) : (
                        <Smartphone className="h-5 w-5" />
                      )}
                    </div>
                    <div>
                      <div className="text-sm font-bold text-white">屏幕截图专项</div>
                      <div className="text-xs text-white/50">
                        {data.screenshots.count} 张截屏与临时信息图
                      </div>
                    </div>
                  </div>
                  <div className="flex items-center gap-1.5">
                    <span className="font-serif-num text-sm font-bold text-[#7DD3FC]">
                      {formatBytes(data.screenshots.bytes)}
                    </span>
                    <ChevronRight className="h-4 w-4 text-white/40" />
                  </div>
                </button>
              </div>

              {/* Right Column: Global Progress Ring + Random Blind Box 20 */}
              <div className="flex flex-col gap-4">
                <div
                  className="flex items-center gap-5 rounded-[24px] border border-white/10 p-5"
                  style={{
                    background: 'linear-gradient(155deg, #212128 0%, #131317 55%, #0B0B0E 100%)',
                  }}
                >
                  <svg width="96" height="96" viewBox="0 0 96 96" className="shrink-0">
                    <defs>
                      <linearGradient id="pcRingGrad" x1="0%" y1="0%" x2="100%" y2="100%">
                        <stop offset="0%" stopColor="#F3B5F8" />
                        <stop offset="55%" stopColor="#C8AFFC" />
                        <stop offset="100%" stopColor="#8CA8FF" />
                      </linearGradient>
                    </defs>
                    <circle cx="48" cy="48" r="38" fill="none" stroke="rgba(255,255,255,0.1)" strokeWidth="8" />
                    <circle
                      cx="48"
                      cy="48"
                      r="38"
                      fill="none"
                      stroke="url(#pcRingGrad)"
                      strokeWidth="8"
                      strokeLinecap="round"
                      strokeDasharray={circumference}
                      strokeDashoffset={dashOffset}
                      transform="rotate(-90 48 48)"
                    />
                    <text
                      x="48"
                      y="54"
                      textAnchor="middle"
                      fill="#FFFFFF"
                      fontSize="21"
                      fontWeight="800"
                      fontFamily="Georgia, serif"
                    >
                      {progress}%
                    </text>
                  </svg>
                  <div>
                    <div className="text-base font-bold text-white">全局相册整理进度</div>
                    <div className="mt-1 text-xs leading-relaxed text-white/55">
                      已完成 {data.globalProgress.cleanedMonths} / {data.globalProgress.totalActiveMonths} 个活跃月份
                      <br />
                      累计腾出{' '}
                      <span className="font-semibold text-[#E9D5FF]">
                        {formatBytes(data.globalProgress.freedBytes)}
                      </span>{' '}
                      · 清理 {data.globalProgress.deletedCount} 项
                    </div>
                  </div>
                </div>

                {/* Random Blind Box 20 Card */}
                <div
                  className="flex flex-1 flex-col items-center justify-between rounded-[24px] border border-white/10 p-6 text-center"
                  style={{
                    background: 'linear-gradient(155deg, #25222C 0%, #141319 52%, #0B0B0E 100%)',
                  }}
                >
                  <div>
                    <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-400/15 px-3 py-1 text-[11px] font-bold text-amber-300">
                      <Dices className="h-3.5 w-3.5" />
                      零负担碎片清理
                    </span>
                    <div className="mt-3 text-xl font-extrabold text-white">
                      随机盲盒 · 随手清 20 张
                    </div>
                    <p className="mt-1.5 text-xs leading-relaxed text-white/50">
                      不用面对几万张照片，随机抽取 20 项跨年回忆，3 分钟轻松滑完一整轮。
                    </p>
                  </div>

                  <button
                    onClick={() => launch('random')}
                    disabled={data.globalProgress.totalActivePhotos === 0}
                    className="mt-6 flex h-12 w-full items-center justify-center gap-2 rounded-full bg-white text-sm font-bold text-black transition-transform hover:scale-[1.01] disabled:opacity-40 cursor-pointer"
                  >
                    <Dices className="h-4 w-4" />
                    开启本轮 20 张盲盒
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
