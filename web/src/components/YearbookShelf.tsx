import { useEffect, useState } from 'react';
import { Dices, FolderPlus, Gauge, Sparkles, User } from 'lucide-react';
import { photoImageUrl } from '../api/client';
import type { DiagnosticsResponse, RecommendedCleanup, YearbookSummary } from '../types';
import { formatBytes } from '../utils/format';
import { getYearBandColor } from '../utils/monthTheme';
import { playPaperFlip } from '../utils/sound';

interface YearbookShelfProps {
  yearbooks: YearbookSummary[];
  recommendedCleanup: RecommendedCleanup | null;
  diagnostics: DiagnosticsResponse | null;
  onOpenYearbook: (year: number) => void;
  onStartCleanup: (year: number, month: number) => void;
  onOpenDiagnostics: () => void;
  onStartRandomBlindBox: () => void;
  onOpenProfile: () => void;
  onQuickGenerateDemo: () => Promise<void>;
}

export function YearbookShelf({
  yearbooks,
  recommendedCleanup,
  diagnostics,
  onOpenYearbook,
  onStartCleanup,
  onOpenDiagnostics,
  onStartRandomBlindBox,
  onOpenProfile,
  onQuickGenerateDemo,
}: YearbookShelfProps) {
  // Ordered oldest -> newest vertically like FlipYear (2023 top, 2024 middle, 2025, 2026 bottom)
  const ordered = [...yearbooks].sort((a, b) => a.year - b.year);
  const [activeIdx, setActiveIdx] = useState(Math.max(0, ordered.length - 1));
  const [generatingDemo, setGeneratingDemo] = useState(false);

  useEffect(() => {
    if (ordered.length > 0 && activeIdx >= ordered.length) {
      setActiveIdx(ordered.length - 1);
    }
  }, [ordered.length, activeIdx]);

  // Keyboard up/down + mouse wheel navigation on the year arc
  useEffect(() => {
    if (ordered.length === 0) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'ArrowDown' || e.key === 'ArrowRight') {
        setActiveIdx((i) => Math.min(ordered.length - 1, i + 1));
      } else if (e.key === 'ArrowUp' || e.key === 'ArrowLeft') {
        setActiveIdx((i) => Math.max(0, i - 1));
      } else if (e.key === 'Enter') {
        const target = ordered[activeIdx];
        if (target) {
          playPaperFlip();
          onOpenYearbook(target.year);
        }
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [ordered, activeIdx, onOpenYearbook]);

  const handleWheel = (e: React.WheelEvent) => {
    if (ordered.length <= 1) return;
    if (Math.abs(e.deltaY) < 12) return;
    if (e.deltaY > 0) {
      setActiveIdx((i) => Math.min(ordered.length - 1, i + 1));
    } else {
      setActiveIdx((i) => Math.max(0, i - 1));
    }
  };

  if (ordered.length === 0) {
    return (
      <div className="relative flex h-screen w-screen flex-col items-center justify-center bg-black px-6">
        <button
          onClick={onOpenProfile}
          className="glass-btn fixed top-6 right-6 z-20 flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
        >
          <User className="h-5 w-5" />
        </button>

        <div className="flex flex-col items-center gap-4">
          <button
            onClick={onOpenProfile}
            className="flex items-center gap-2 rounded-full bg-white px-7 py-3.5 text-sm font-semibold text-black transition-transform hover:scale-105 cursor-pointer"
          >
            <FolderPlus className="h-4 w-4" />
            添加本地相册
          </button>
          <button
            onClick={async () => {
              setGeneratingDemo(true);
              try {
                await onQuickGenerateDemo();
              } finally {
                setGeneratingDemo(false);
              }
            }}
            disabled={generatingDemo}
            className="glass-btn flex items-center gap-2 rounded-full px-6 py-3 text-sm font-medium cursor-pointer"
          >
            <Sparkles className="h-4 w-4" />
            {generatingDemo ? '准备中…' : '体验相册'}
          </button>
        </div>
      </div>
    );
  }

  return (
    <div
      onWheel={handleWheel}
      className="relative flex h-screen w-screen select-none items-center justify-center overflow-hidden bg-black"
    >
      {/* Top-right Profile/Folders Circle Button (Exact FlipYear position) */}
      <button
        onClick={onOpenProfile}
        aria-label="相册与设置"
        className="glass-btn fixed top-6 right-6 z-30 flex h-12 w-12 items-center justify-center rounded-full cursor-pointer"
      >
        <User className="h-5 w-5 stroke-[1.75]" />
      </button>

      {/* Bottom-left Compact Diagnostics + Progress Ring & Random Blind-Box 20 Pills */}
      <div className="fixed bottom-7 left-7 z-30 flex items-center gap-2.5">
        <button
          onClick={onOpenDiagnostics}
          className="glass-btn flex items-center gap-2 rounded-full px-4 py-2.5 text-xs font-semibold cursor-pointer"
        >
          <span className="font-serif-num text-[#C8AFFC]">
            {diagnostics?.globalProgress.percent ?? 0}%
          </span>
          <Gauge className="h-3.5 w-3.5 text-white/75" />
          <span>
            {diagnostics && diagnostics.totalReclaimableBytes > 0
              ? `可释 ${formatBytes(diagnostics.totalReclaimableBytes)}`
              : '空间诊断'}
          </span>
        </button>

        <button
          onClick={() => {
            playPaperFlip();
            onStartRandomBlindBox();
          }}
          className="glass-btn flex items-center gap-1.5 rounded-full px-4 py-2.5 text-xs font-semibold cursor-pointer"
        >
          <Dices className="h-3.5 w-3.5 text-amber-300" />
          盲盒 20 张
        </button>
      </div>

      {/* Bottom-right Clean Up Glass Pill (Exact FlipYear position) */}
      {recommendedCleanup && (
        <button
          onClick={() => {
            playPaperFlip();
            onStartCleanup(recommendedCleanup.year, recommendedCleanup.month);
          }}
          className="glass-btn fixed right-7 bottom-7 z-30 flex items-center gap-2 rounded-full px-5 py-3 text-[15px] font-medium cursor-pointer"
        >
          <Sparkles className="h-4 w-4" />
          清理
        </button>
      )}

      {/* Centered Curved Yearbook Arc (Exact FlipYear spatial wheel) */}
      <div className="relative h-full w-full max-w-[780px]">
        {ordered.map((yb, idx) => {
          const rel = idx - activeIdx; // 0 = center active
          if (Math.abs(rel) > 3) return null;

          const isActive = rel === 0;
          // Arc math matching zh_01.png: vertical wheel curving outward toward the right at center
          const yOffset = rel * 286;
          const xCurve = -Math.abs(rel) * Math.abs(rel) * 38;
          const angle = rel * 15;
          const scale = isActive ? 1 : Math.max(0.82, 1 - Math.abs(rel) * 0.07);
          const opacity = isActive ? 1 : Math.max(0.32, 1 - Math.abs(rel) * 0.25);

          const labelY = rel * 155;
          const labelX = -Math.abs(rel) * Math.abs(rel) * 26;
          const labelRot = rel * 14;
          const bandColor = getYearBandColor(yb.year, yb.accent_color);

          return (
            <div key={yb.year}>
              {/* Left Curved Serif Year Label */}
              <button
                onClick={() => setActiveIdx(idx)}
                style={{
                  transform: `translate(-50%, -50%) translate(${labelX}px, ${labelY}px) rotate(${labelRot}deg)`,
                  opacity: isActive ? 1 : Math.max(0.28, 0.72 - Math.abs(rel) * 0.18),
                }}
                className="font-serif-num absolute top-1/2 left-[24%] z-20 flex items-center gap-3 transition-all duration-300 ease-out cursor-pointer"
              >
                {isActive && (
                  <span
                    className="inline-block h-0 w-0"
                    style={{
                      borderTop: '7px solid transparent',
                      borderBottom: '7px solid transparent',
                      borderLeft: '11px solid #ffffff',
                    }}
                  />
                )}
                <span
                  className="font-bold tracking-tight text-white"
                  style={{ fontSize: isActive ? '36px' : '26px' }}
                >
                  {yb.year}
                </span>
              </button>

              {/* Right Curved 3D Flipbook Cover (straight left spine, rounded right corners, color band + white pages) */}
              <button
                onClick={() => {
                  if (isActive) {
                    playPaperFlip();
                    onOpenYearbook(yb.year);
                  } else {
                    setActiveIdx(idx);
                  }
                }}
                style={{
                  transform: `translate(-50%, -50%) translate(${xCurve}px, ${yOffset}px) rotate(${angle}deg) scale(${scale})`,
                  opacity,
                  zIndex: 20 - Math.abs(rel),
                }}
                className="group absolute top-1/2 left-[63%] transition-all duration-350 ease-out cursor-pointer"
              >
                <div className="relative h-[226px] w-[198px] sm:h-[248px] sm:w-[216px]">
                  {/* White Page Block protruding furthest right */}
                  <div
                    className="absolute inset-y-[3px] right-[-24px] left-[16px] bg-white shadow-xl"
                    style={{ borderRadius: '6px 26px 26px 6px' }}
                  />

                  {/* Vivid Colored Spine Band protruding right */}
                  <div
                    className="absolute inset-y-[2px] right-[-13px] left-[8px] shadow-md"
                    style={{
                      backgroundColor: bandColor,
                      borderRadius: '6px 24px 24px 6px',
                    }}
                  />

                  {/* Front Photo Cover */}
                  <div
                    className="relative h-full w-full overflow-hidden bg-[#1A1A1E] shadow-2xl"
                    style={{ borderRadius: '4px 22px 22px 4px' }}
                  >
                    {yb.cover_photo_id && (
                      <img
                        src={photoImageUrl(yb.cover_photo_id, 'preview')}
                        alt={String(yb.year)}
                        draggable={false}
                        className="h-full w-full object-cover transition-transform duration-500 group-hover:scale-[1.03]"
                      />
                    )}
                    {/* Subtle top scrim for year legibility */}
                    <div className="pointer-events-none absolute inset-x-0 top-0 h-20 bg-gradient-to-b from-black/35 to-transparent" />
                    {/* Giant Bold Serif Year Overlay across top of cover */}
                    <div
                      className="font-serif-num pointer-events-none absolute inset-x-0 top-2.5 text-center font-bold tracking-tight text-white/95 drop-shadow-[0_2px_10px_rgba(0,0,0,0.4)]"
                      style={{ fontSize: '46px', lineHeight: 1 }}
                    >
                      {yb.year}
                    </div>
                  </div>
                </div>
              </button>
            </div>
          );
        })}
      </div>
    </div>
  );
}
