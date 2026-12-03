import { useEffect, useState } from 'react';
import { Download, Loader2, X } from 'lucide-react';
import { api, photoImageUrl } from '../api/client';
import type { AnnualReportResponse } from '../types';
import { equivalentPhotosCount, formatBytes } from '../utils/format';
import { MONTH_THEMES } from '../utils/monthTheme';
import { exportAnnualReportPng } from '../utils/shareCard';

interface AnnualReportModalProps {
  year: number | null;
  availableYears: number[];
  onChangeYear: (year: number) => void;
  onClose: () => void;
}

export function AnnualReportModal({
  year,
  availableYears,
  onChangeYear,
  onClose,
}: AnnualReportModalProps) {
  const [report, setReport] = useState<AnnualReportResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [exporting, setExporting] = useState(false);

  useEffect(() => {
    if (!year) return;
    setLoading(true);
    api
      .getAnnualReport(year)
      .then(setReport)
      .finally(() => setLoading(false));
  }, [year]);

  if (!year) return null;

  const handleExport = async () => {
    if (!report || exporting) return;
    setExporting(true);
    try {
      await exportAnnualReportPng({
        year: report.year,
        deletedCount: report.deletedCount,
        freedBytes: report.freedBytes,
        keptCount: report.keptCount,
        cleanedMonthsCount: report.cleanedMonthsCount,
        months: report.months,
        highlightPhotoIds: report.highlightPhotoIds,
      });
    } finally {
      setExporting(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex flex-col items-center justify-center overflow-y-auto bg-black/90 p-4 backdrop-blur-md"
      onClick={onClose}
    >
      <button
        onClick={onClose}
        aria-label="关闭"
        className="glass-btn fixed top-6 right-6 z-30 flex h-11 w-11 items-center justify-center rounded-full cursor-pointer"
      >
        <X className="h-5 w-5" />
      </button>

      <div
        onClick={(e) => e.stopPropagation()}
        className="flex w-full max-w-[430px] flex-col items-center gap-4"
      >
        {availableYears.length > 1 && (
          <div className="flex flex-wrap justify-center gap-1.5">
            {availableYears.map((y) => (
              <button
                key={y}
                onClick={() => onChangeYear(y)}
                className="font-serif-num rounded-full px-3.5 py-1 text-xs font-bold cursor-pointer"
                style={{
                  backgroundColor: y === year ? '#FFFFFF' : 'rgba(255,255,255,0.1)',
                  color: y === year ? '#000000' : 'rgba(255,255,255,0.75)',
                }}
              >
                {y}
              </button>
            ))}
          </div>
        )}

        {loading || !report ? (
          <div className="flex h-[520px] w-full items-center justify-center rounded-[28px] border border-white/10 bg-[#141418]">
            <Loader2 className="h-7 w-7 animate-spin text-white/45" />
          </div>
        ) : (
          <div
            className="w-full overflow-hidden rounded-[28px] border border-white/12 p-5 shadow-2xl"
            style={{
              background: 'linear-gradient(155deg, #28282E 0%, #141418 42%, #09090C 100%)',
            }}
          >
            {/* Brand Header */}
            <div className="mb-4 flex items-center justify-between">
              <div className="flex items-center gap-2">
                <div className="font-serif-num flex h-6 w-6 items-center justify-center rounded-md border border-white/25 bg-black text-[9px] font-bold">
                  {String(report.year).slice(-2)}
                </div>
                <span className="font-serif-num text-sm font-bold text-white/80">PhotoClean</span>
              </div>
              <span className="text-[11px] font-medium text-white/45">3:4 年度战报</span>
            </div>

            {/* Hero Stats */}
            <div className="text-center">
              <div className="text-sm font-semibold text-white/70">{report.year} 年度相册清理战报</div>
              <div className="font-serif-num stat-gradient mt-1 text-5xl font-extrabold tracking-tight">
                {formatBytes(report.freedBytes)}
              </div>
              <div className="mt-1.5 text-xs text-white/50">
                清理 {report.deletedCount} 项 · 相当于又能多拍{' '}
                {equivalentPhotosCount(report.freedBytes) || report.deletedCount} 张照片
              </div>
            </div>

            {/* 12-Month Stamp Wall */}
            <div className="mt-4 rounded-2xl border border-white/10 bg-white/[0.04] p-3">
              <div className="mb-2 flex items-center justify-between text-[11px]">
                <span className="text-white/55">年度 12 月盖章墙</span>
                <span className="font-bold text-[#E9D5FF]">已点亮 {report.cleanedMonthsCount} / 12 月</span>
              </div>
              <div className="grid grid-cols-6 gap-1.5">
                {report.months.map((m) => {
                  const theme = MONTH_THEMES[m.month] || MONTH_THEMES[11];
                  return (
                    <div
                      key={m.month}
                      className="flex h-7 items-center justify-center rounded-full text-[10px] font-bold"
                      style={
                        m.cleaned
                          ? {
                              backgroundColor: `${theme.accent}3D`,
                              border: `1px solid ${theme.accent}`,
                              color: '#FFFFFF',
                            }
                          : {
                              backgroundColor: 'rgba(255,255,255,0.04)',
                              border: '1px dashed rgba(255,255,255,0.16)',
                              color: 'rgba(255,255,255,0.34)',
                            }
                      }
                    >
                      {m.cleaned ? `${m.month}月✓` : `${m.month}月`}
                    </div>
                  );
                })}
              </div>
            </div>

            {/* 6 Highlight Moments Grid */}
            <div className="mt-4">
              <div className="mb-2 text-[11px] text-white/50">
                年度保留的高光瞬间 · 共 {report.keptCount} 项
              </div>
              <div className="grid grid-cols-3 gap-2">
                {Array.from({ length: 6 }).map((_, idx) => {
                  const pid = report.highlightPhotoIds[idx];
                  return (
                    <div
                      key={idx}
                      className="aspect-[4/3] overflow-hidden rounded-xl border border-white/10 bg-white/[0.05]"
                    >
                      {pid && (
                        <img
                          src={photoImageUrl(pid, 'thumb')}
                          alt=""
                          className="h-full w-full object-cover"
                        />
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        )}

        {/* Export Action Row */}
        <button
          onClick={() => void handleExport()}
          disabled={loading || exporting || !report}
          className="flex h-12 w-full items-center justify-center gap-2 rounded-full bg-white text-sm font-bold text-black transition-opacity hover:opacity-90 disabled:opacity-50 cursor-pointer"
        >
          <Download className="h-4 w-4" />
          {exporting ? '正在生成 3:4 高清海报…' : '导出 3:4 小红书年度战报 PNG'}
        </button>
      </div>
    </div>
  );
}
