import { useCallback, useEffect, useState } from 'react';
import { Loader2 } from 'lucide-react';
import { api } from './api/client';
import type {
  DiagnosticsResponse,
  FolderInfo,
  PhotoMeta,
  RecommendedCleanup,
  ScanProgress,
  SpecialCleanupMode,
  YearbookDetail,
  YearbookSummary,
} from './types';
import { setSoundEnabled } from './utils/sound';
import { YearbookShelf } from './components/YearbookShelf';
import { FlipBookView } from './components/FlipBookView';
import { ArcCleanupView } from './components/ArcCleanupView';
import { OnThisDayView } from './components/OnThisDayView';
import { CustomBooksView } from './components/CustomBooksView';
import { ProfileSheetModal } from './components/ProfileSheetModal';
import { LightboxModal } from './components/LightboxModal';
import { DiagnosticsModal } from './components/DiagnosticsModal';
import { AnnualReportModal } from './components/AnnualReportModal';

type ActiveView =
  | { kind: 'shelf' }
  | { kind: 'yearbook'; year: number }
  | { kind: 'cleanup'; year: number; month: number; specialMode?: SpecialCleanupMode; returnToYear?: number }
  | { kind: 'on-this-day' }
  | { kind: 'custom-books' };

export default function App() {
  const [view, setView] = useState<ActiveView>({ kind: 'shelf' });
  const [folders, setFolders] = useState<FolderInfo[]>([]);
  const [scan, setScan] = useState<ScanProgress | null>(null);
  const [yearbooks, setYearbooks] = useState<YearbookSummary[]>([]);
  const [recommendedCleanup, setRecommendedCleanup] = useState<RecommendedCleanup | null>(null);
  const [diagnostics, setDiagnostics] = useState<DiagnosticsResponse | null>(null);
  const [yearbookDetail, setYearbookDetail] = useState<YearbookDetail | null>(null);

  const [profileOpen, setProfileOpen] = useState(false);
  const [diagnosticsOpen, setDiagnosticsOpen] = useState(false);
  const [annualReportYear, setAnnualReportYear] = useState<number | null>(null);
  const [loadingInit, setLoadingInit] = useState(true);
  const [loadingBook, setLoadingBook] = useState(false);

  const [soundOn, setSoundOn] = useState(true);
  const [trashMode, setTrashMode] = useState<'system' | 'quarantine'>('system');
  const [lightbox, setLightbox] = useState<{ photos: PhotoMeta[]; index: number } | null>(null);

  const refreshLibrary = useCallback(async () => {
    const [folderRes, ybRes, diagRes] = await Promise.all([
      api.getFolders(),
      api.getYearbooks(),
      api.getDiagnostics().catch(() => null),
    ]);
    setFolders(folderRes.folders);
    setScan(folderRes.scan);
    setYearbooks(ybRes.yearbooks);
    setRecommendedCleanup(ybRes.recommendedCleanup);
    if (diagRes) setDiagnostics(diagRes);
  }, []);

  useEffect(() => {
    Promise.all([refreshLibrary(), api.getSettings()])
      .then(([, settingsRes]) => {
        const s = settingsRes.settings;
        const snd = s.sound_enabled !== 'false';
        setSoundOn(snd);
        setSoundEnabled(snd);
        setTrashMode(s.trash_mode === 'quarantine' ? 'quarantine' : 'system');
      })
      .finally(() => setLoadingInit(false));
  }, [refreshLibrary]);

  useEffect(() => {
    if (!scan?.scanning) return;
    const timer = setInterval(async () => {
      const { scan: next } = await api.getScanStatus();
      setScan(next);
      if (!next.scanning) {
        await refreshLibrary();
      }
    }, 650);
    return () => clearInterval(timer);
  }, [scan?.scanning, refreshLibrary]);

  const openYearbook = useCallback(async (year: number) => {
    setView({ kind: 'yearbook', year });
    setLoadingBook(true);
    try {
      const detail = await api.getYearbookDetail(year);
      setYearbookDetail(detail);
    } finally {
      setLoadingBook(false);
    }
  }, []);

  const refreshCurrentYearbook = useCallback(async () => {
    await refreshLibrary();
    if (view.kind === 'yearbook') {
      const detail = await api.getYearbookDetail(view.year);
      setYearbookDetail(detail);
    }
  }, [refreshLibrary, view]);

  const startCleanup = useCallback((year: number, month: number, returnToYear?: number) => {
    setView({ kind: 'cleanup', year, month, returnToYear });
  }, []);

  const startSpecialCleanup = useCallback((specialMode: SpecialCleanupMode) => {
    setView({ kind: 'cleanup', year: 0, month: 0, specialMode });
  }, []);

  const toggleSound = async () => {
    const next = !soundOn;
    setSoundOn(next);
    setSoundEnabled(next);
    await api.updateSettings({ sound_enabled: next ? 'true' : 'false' }).catch(() => {});
  };

  const handleChangeTrashMode = async (mode: 'system' | 'quarantine') => {
    setTrashMode(mode);
    await api.updateSettings({ trash_mode: mode });
  };

  const handleToggleFavoriteLightbox = async (photo: PhotoMeta) => {
    const res = await api.toggleFavorite(photo.id);
    setLightbox((prev) =>
      prev
        ? {
            ...prev,
            photos: prev.photos.map((p) =>
              p.id === photo.id ? { ...p, is_favorite: res.is_favorite ? 1 : 0 } : p
            ),
          }
        : null
    );
    if (view.kind === 'yearbook') {
      const detail = await api.getYearbookDetail(view.year);
      setYearbookDetail(detail);
    }
  };

  const handleTrashSingleFromLightbox = async (photo: PhotoMeta) => {
    await api.commitCleanup({
      year: photo.year,
      month: photo.month,
      photoIds: [photo.id],
      markMonthComplete: false,
      trashMode,
    });
    setLightbox((prev) => {
      if (!prev) return null;
      const nextPhotos = prev.photos.filter((p) => p.id !== photo.id);
      if (nextPhotos.length === 0) return null;
      return { photos: nextPhotos, index: Math.min(prev.index, nextPhotos.length - 1) };
    });
    await refreshCurrentYearbook();
  };

  return (
    <div className="h-screen w-screen overflow-hidden bg-black text-white">
      {loadingInit ? (
        <div className="flex h-full w-full items-center justify-center bg-black">
          <Loader2 className="h-7 w-7 animate-spin text-white/40" />
        </div>
      ) : view.kind === 'cleanup' ? (
        <ArcCleanupView
          year={view.year}
          month={view.month}
          specialMode={view.specialMode}
          trashMode={trashMode}
          onExit={() => {
            if (view.returnToYear) {
              void openYearbook(view.returnToYear);
            } else {
              setView({ kind: 'shelf' });
            }
          }}
          onFinishedRefresh={refreshLibrary}
        />
      ) : view.kind === 'yearbook' ? (
        loadingBook || !yearbookDetail ? (
          <div className="flex h-full w-full items-center justify-center bg-black">
            <Loader2 className="h-7 w-7 animate-spin text-white/40" />
          </div>
        ) : (
          <FlipBookView
            detail={yearbookDetail}
            onBack={() => {
              setView({ kind: 'shelf' });
              void refreshLibrary();
            }}
            onStartCleanup={(y, m) => startCleanup(y, m, view.year)}
            onOpenAnnualReport={(y) => setAnnualReportYear(y)}
            onOpenLightbox={(photos, index) => setLightbox({ photos, index })}
            onRefreshYearbook={refreshCurrentYearbook}
          />
        )
      ) : view.kind === 'on-this-day' ? (
        <OnThisDayView
          onBack={() => setView({ kind: 'shelf' })}
          onOpenLightbox={(photos, index) => setLightbox({ photos, index })}
        />
      ) : view.kind === 'custom-books' ? (
        <CustomBooksView
          onBack={() => setView({ kind: 'shelf' })}
          onOpenLightbox={(photos, index) => setLightbox({ photos, index })}
        />
      ) : (
        <YearbookShelf
          yearbooks={yearbooks}
          recommendedCleanup={recommendedCleanup}
          diagnostics={diagnostics}
          onOpenYearbook={(y) => void openYearbook(y)}
          onStartCleanup={(y, m) => startCleanup(y, m)}
          onOpenDiagnostics={() => setDiagnosticsOpen(true)}
          onStartRandomBlindBox={() => startSpecialCleanup('random')}
          onOpenProfile={() => setProfileOpen(true)}
          onQuickGenerateDemo={async () => {
            await api.generateDemo();
            await refreshLibrary();
          }}
        />
      )}

      <ProfileSheetModal
        open={profileOpen}
        onClose={() => setProfileOpen(false)}
        folders={folders}
        scan={scan}
        trashMode={trashMode}
        soundEnabled={soundOn}
        onToggleSound={() => void toggleSound()}
        onChangeTrashMode={handleChangeTrashMode}
        onOpenOnThisDay={() => setView({ kind: 'on-this-day' })}
        onOpenCustomBooks={() => setView({ kind: 'custom-books' })}
        onOpenAnnualReport={() => {
          const defaultYear = yearbooks[0]?.year || new Date().getFullYear();
          setAnnualReportYear(defaultYear);
        }}
        onRefresh={refreshLibrary}
      />

      <DiagnosticsModal
        open={diagnosticsOpen}
        onClose={() => setDiagnosticsOpen(false)}
        onStartSpecialCleanup={startSpecialCleanup}
      />

      <AnnualReportModal
        year={annualReportYear}
        availableYears={yearbooks.map((y) => y.year)}
        onChangeYear={(y) => setAnnualReportYear(y)}
        onClose={() => setAnnualReportYear(null)}
      />

      {lightbox && (
        <LightboxModal
          photos={lightbox.photos}
          index={lightbox.index}
          onChangeIndex={(next) => setLightbox((prev) => (prev ? { ...prev, index: next } : null))}
          onClose={() => setLightbox(null)}
          onToggleFavorite={(photo) => void handleToggleFavoriteLightbox(photo)}
          onTrashSingle={(photo) => void handleTrashSingleFromLightbox(photo)}
        />
      )}
    </div>
  );
}
