import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Cast,
  Check,
  ChevronDown,
  ChevronRight,
  ExternalLink,
  Headphones,
  Heart,
  Home,
  Info,
  LayoutTemplate,
  Library,
  ListMusic,
  Maximize2,
  MessageSquareQuote,
  MoreHorizontal,
  Music2,
  Pause,
  Play,
  Plus,
  RefreshCw,
  Repeat,
  Repeat1,
  Search,
  Shuffle,
  SkipBack,
  SkipForward,
  SlidersHorizontal,
  Speaker,
  Trash2,
  Video,
  X,
} from 'lucide-react';
import { fetchLyricsForSong, getCachedLyrics } from '../services/lyricsService';
import type {
  AccentColor,
  NavTab,
  NowPlayingLayout,
  Playlist,
  RepeatMode,
  Song,
} from '../types/music';
import {
  deriveFallbackPalette,
  extractDominantPalette,
  type ArtworkPalette,
} from '../utils/artworkPalette';
import { findActiveLyricIndex, type SongLyrics } from '../utils/lyrics';
import { formatDuration } from '../utils/musicEngine';
import {
  DynamicCinematicBackdrop,
} from './DynamicCinematicBackdrop';
import { ReSicLogo } from './ReSicLogo';

interface NowPlayingModalProps {
  isOpen: boolean;
  activeTab?: NavTab;
  song: Song | null;
  queue: Song[];
  currentIndex: number;
  playlists: Playlist[];
  isPlaying: boolean;
  currentTime: number;
  duration: number;
  shuffle: boolean;
  repeatMode: RepeatMode;
  isFavorite: boolean;
  layout: NowPlayingLayout;
  accentColor: AccentColor;
  dynamicArtworkBg: boolean;
  animationsEnabled: boolean;
  getFrequencyBands?: (barCount: number) => number[] | null;
  onSelectOutputDevice?: (deviceId: string) => Promise<boolean>;
  onNavigateTab?: (tab: NavTab) => void;
  onClose: () => void;
  onTogglePlay: () => void;
  onNext: () => void;
  onPrev: () => void;
  onSeek: (seconds: number) => void;
  onToggleShuffle: () => void;
  onCycleRepeat: () => void;
  onToggleFavorite: (songId: string) => void;
  onApplyLayout: (layout: NowPlayingLayout) => void;
  onSelectQueueIndex: (index: number) => void;
  onRemoveFromQueue: (index: number) => void;
  onAddToPlaylist: (playlistId: string, songId: string) => void;
  onOpenEqualizer: () => void;
  onInspectSong: (song: Song) => void;
  showYouTubeVideo?: boolean;
  onToggleYouTubeVideo?: () => void;
}

interface AudioOutputOption {
  deviceId: string;
  label: string;
  isExternal: boolean;
}

const LAYOUT_OPTIONS: { id: NowPlayingLayout; name: string; description: string }[] = [
  {
    id: 'classic',
    name: 'Classic Immersion',
    description: 'Large album artwork and clean controls',
  },
  {
    id: 'vinyl',
    name: 'Vinyl Play',
    description: 'Album-colored label, grooves & tonearm',
  },
  {
    id: 'fullscreen',
    name: 'Full-Screen Dynamic',
    description: 'Synchronized lyrics and compact artwork',
  },
];

export const NowPlayingModal: React.FC<NowPlayingModalProps> = ({
  isOpen,
  activeTab = 'home',
  song,
  queue,
  currentIndex,
  playlists,
  isPlaying,
  currentTime,
  duration,
  shuffle,
  repeatMode,
  isFavorite,
  layout,
  accentColor,
  dynamicArtworkBg,
  animationsEnabled,
  onSelectOutputDevice,
  onNavigateTab,
  onClose,
  onTogglePlay,
  onNext,
  onPrev,
  onSeek,
  onToggleShuffle,
  onCycleRepeat,
  onToggleFavorite,
  onApplyLayout,
  onSelectQueueIndex,
  onRemoveFromQueue,
  onAddToPlaylist,
  onOpenEqualizer,
  onInspectSong,
  showYouTubeVideo = false,
  onToggleYouTubeVideo,
}) => {
  const [showQueue, setShowQueue] = useState(false);
  const [showMore, setShowMore] = useState(false);
  const [showLayoutPicker, setShowLayoutPicker] = useState(false);
  const [showLyricsSheet, setShowLyricsSheet] = useState(false);
  const [showOutputSheet, setShowOutputSheet] = useState(false);
  const [pendingLayout, setPendingLayout] = useState<NowPlayingLayout>(layout);

  const fallbackPalette = useMemo(
    () => deriveFallbackPalette(song ? `${song.title} ${song.artist}` : 'resic'),
    [song?.title, song?.artist]
  );
  const [palette, setPalette] = useState<ArtworkPalette>(fallbackPalette);
  const [lyrics, setLyrics] = useState<SongLyrics | null>(null);
  const [lyricsLoading, setLyricsLoading] = useState(false);
  const [lyricsReloadNonce, setLyricsReloadNonce] = useState(0);

  const [outputDevices, setOutputDevices] = useState<AudioOutputOption[]>([
    { deviceId: '', label: 'This Device', isExternal: false },
  ]);
  const [activeDeviceId, setActiveDeviceId] = useState<string>('');
  const [activeDeviceLabel, setActiveDeviceLabel] = useState<string>('This Device');

  const sheetLineRefs = useRef<Map<number, HTMLButtonElement>>(new Map());

  // Extract dominant artwork palette dynamically per song
  useEffect(() => {
    if (!song) return;
    let cancelled = false;
    setPalette(fallbackPalette);
    void extractDominantPalette(
      song.artwork,
      `${song.title} ${song.artist}`,
    ).then((next) => {
      if (!cancelled) setPalette(next);
    });
    return () => {
      cancelled = true;
    };
  }, [song?.id, song?.artwork, song?.title, song?.artist, fallbackPalette]);

  // Fetch synced lyrics automatically for every active song
  useEffect(() => {
    if (!isOpen || !song) return;

    const forceRefresh = lyricsReloadNonce > 0;
    const cached = !forceRefresh ? getCachedLyrics(song.id) : null;
    if (cached) {
      setLyrics(cached);
      setLyricsLoading(false);
      return;
    }

    const controller = new AbortController();
    setLyricsLoading(true);
    fetchLyricsForSong(song, { forceRefresh, signal: controller.signal })
      .then((res) => {
        if (!controller.signal.aborted) {
          setLyrics(res);
        }
      })
      .catch(() => {
        // ignore aborts
      })
      .finally(() => {
        if (!controller.signal.aborted) {
          setLyricsLoading(false);
        }
      });

    return () => controller.abort();
  }, [isOpen, song?.id, lyricsReloadNonce]);

  useEffect(() => {
    setLyricsReloadNonce(0);
  }, [song?.id]);

  // Discover real available audio output devices
  useEffect(() => {
    if (!isOpen) return;
    if (typeof navigator === 'undefined' || !navigator.mediaDevices?.enumerateDevices) {
      return;
    }

    let cancelled = false;
    const refreshDevices = async () => {
      try {
        const list = await navigator.mediaDevices.enumerateDevices();
        if (cancelled) return;
        const rawOutputs = list.filter((d) => d.kind === 'audiooutput');
        if (rawOutputs.length > 0) {
          const mapped: AudioOutputOption[] = rawOutputs.map((d, idx) => {
            const clean = d.label?.trim();
            const isDefault = d.deviceId === 'default' || d.deviceId === '' || idx === 0;
            const label = clean || (isDefault ? 'This Device' : `Audio Output ${idx + 1}`);
            return {
              deviceId: d.deviceId,
              label,
              isExternal:
                !isDefault &&
                !/speaker|built-in|default/i.test(label),
            };
          });
          setOutputDevices(mapped);
          const current = mapped.find((o) => o.deviceId === activeDeviceId) ?? mapped[0];
          const display =
            !current.label || /^default$/i.test(current.label) ? 'This Device' : current.label;
          setActiveDeviceLabel(display);
        }
      } catch {
        // ignore permission-restricted browsers
      }
    };

    void refreshDevices();
    navigator.mediaDevices.addEventListener?.('devicechange', refreshDevices);
    return () => {
      cancelled = true;
      navigator.mediaDevices.removeEventListener?.('devicechange', refreshDevices);
    };
  }, [isOpen, activeDeviceId]);

  const activeLyricIndex = useMemo(() => {
    if (!lyrics?.syncedLines.length) return -1;
    return findActiveLyricIndex(lyrics.syncedLines, currentTime);
  }, [lyrics, currentTime]);

  useEffect(() => {
    if (!isOpen || activeLyricIndex < 0) return;
    const behavior = animationsEnabled ? 'smooth' : 'auto';
    if (showLyricsSheet) {
      sheetLineRefs.current
        .get(activeLyricIndex)
        ?.scrollIntoView({ behavior, block: 'center' });
    }
  }, [activeLyricIndex, isOpen, showLyricsSheet, animationsEnabled]);

  const inlineLyricPreview = useMemo(() => {
    if (lyricsLoading) return 'Syncing lyrics...';
    if (!lyrics) return 'Tap to open lyrics';
    if (lyrics.syncedLines.length > 0) {
      return lyrics.syncedLines[activeLyricIndex]?.text ?? lyrics.syncedLines[0].text;
    }
    if (lyrics.instrumental) return 'Instrumental track';
    if (lyrics.plainLyrics) {
      const firstLine = lyrics.plainLyrics
        .split(/\r?\n/)
        .map((l) => l.trim())
        .find(Boolean);
      return firstLine ?? 'View synchronized lyrics';
    }
    return 'Lyrics unavailable for this track';
  }, [lyricsLoading, lyrics, activeLyricIndex]);

  if (!isOpen || !song) return null;

  const progressPct =
    duration > 0 ? Math.min(100, Math.max(0, (currentTime / duration) * 100)) : 0;
  const showVideoStage = song.sourceKind === 'youtube-music' && showYouTubeVideo;
  const showInlineLyricStrip = layout === 'classic' && !showVideoStage;
  const backdropPalette = dynamicArtworkBg ? palette : fallbackPalette;
  const fullscreenLines = lyrics?.syncedLines ?? [];
  const spotlightIndex = Math.min(
    Math.max(0, activeLyricIndex),
    Math.max(0, fullscreenLines.length - 1),
  );
  const spotlightLine = fullscreenLines[spotlightIndex];
  const previousSpotlightLine = fullscreenLines[spotlightIndex - 1];
  const nextSpotlightLine = fullscreenLines[spotlightIndex + 1];

  const sourceIndicator =
    song.sourceKind === 'youtube-music'
      ? 'YouTube Music · Streaming'
      : `Local Audio · ${(song.format || 'AUDIO').toUpperCase()}`;

  const outputButtonText =
    !activeDeviceLabel ||
    activeDeviceLabel === 'This Device' ||
    /system default|default/i.test(activeDeviceLabel)
      ? 'Playing on This Device'
      : `Playing on ${activeDeviceLabel}`;

  const hasExternalOutput = outputDevices.some((d) => d.isExternal);

  const openLayoutPicker = () => {
    setPendingLayout(layout);
    setShowLayoutPicker(true);
  };

  const handleRetryLyrics = () => setLyricsReloadNonce((n) => n + 1);

  const handleChooseOutput = async (option: AudioOutputOption) => {
    if (onSelectOutputDevice) {
      await onSelectOutputDevice(option.deviceId);
    }
    setActiveDeviceId(option.deviceId);
    setActiveDeviceLabel(option.label);
    setShowOutputSheet(false);
  };

  const navigateOrClose = (tab: NavTab) => {
    if (onNavigateTab) {
      onNavigateTab(tab);
    } else {
      onClose();
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={`Now Playing: ${song.title}`}
      className="fixed inset-0 z-50 bg-[#05020A] text-white flex flex-col overflow-hidden"
    >
      {/* Dynamic Artwork + Atmospheric Moon/Cityscape/Sakura Backdrop */}
      <DynamicCinematicBackdrop
        palette={palette}
        fallbackPalette={fallbackPalette}
        dynamicArtworkBg={dynamicArtworkBg}
        animationsEnabled={animationsEnabled}
      />

      {/* Transparent Floating Header with ReSic Logo & Brand Name */}
      <header className="relative z-10 flex items-center justify-between px-4 sm:px-8 pt-4 pb-2 max-w-4xl w-full mx-auto shrink-0">
        <div className="flex items-center gap-2.5 min-w-0">
          <button
            type="button"
            onClick={onClose}
            aria-label="Minimize Now Playing"
            className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white/85 hover:bg-white/10 transition-colors active:scale-95"
          >
            <ChevronDown className="w-5 h-5" />
          </button>
          <ReSicLogo size={32} accent={accentColor} showWordmark />
        </div>

        <div className="flex items-center gap-2 shrink-0">
          <button
            type="button"
            onClick={openLayoutPicker}
            aria-label="Choose Appearance Mode"
            className="min-h-[48px] px-3.5 rounded-full text-sm font-medium inline-flex items-center gap-2 hover:bg-white/10 transition-colors active:scale-95"
          >
            <LayoutTemplate className="w-4 h-4 text-white/80" />
            <span>
              {layout === 'classic'
                ? 'Classic'
                : layout === 'vinyl'
                  ? 'Vinyl'
                  : 'Fullscreen'}
            </span>
          </button>
          <button
            type="button"
            onClick={() => setShowMore(true)}
            aria-label="More options"
            className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white/85 hover:bg-white/10 transition-colors active:scale-95"
          >
            <MoreHorizontal className="w-5 h-5" />
          </button>
        </div>
      </header>

      {/* Main Content */}
      <main className="relative z-10 flex-1 flex flex-col justify-between px-4 sm:px-10 pb-2 pt-1 max-w-3xl w-full mx-auto overflow-hidden">
        {/* Stage Section */}
        {song.sourceKind === 'youtube-music' && showYouTubeVideo ? (
          <div className="flex-1 min-h-[190px]" />
        ) : (
          <div className="flex-1 flex flex-col justify-center min-h-0 py-1">
            {/* MODE 01 – CLASSIC IMMERSION */}
            {layout === 'classic' && (
              <div className="w-full h-full flex items-center justify-center min-h-0">
                <img
                  key={song.id}
                  src={song.artwork}
                  alt={`${song.album} cover`}
                  referrerPolicy="no-referrer"
                  className="w-[min(330px,88vw,40vh)] aspect-square rounded-[20px] object-cover shadow-[0_20px_40px_rgba(0,0,0,0.28)]"
                />
              </div>
            )}

            {/* MODE 02 – VINYL PLAY (Centered Audiophile Turntable Plinth) */}
            {layout === 'vinyl' && (
              <div className="w-full h-full flex flex-col items-center justify-center gap-1 min-h-0">
                <div className="flex items-center justify-center gap-2 min-w-0 shrink-0">
                  <div className="min-w-0 text-center">
                    <p className="text-2xl font-bold text-white truncate">{song.title}</p>
                    <p className="text-sm text-white/75 truncate">{song.artist}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onToggleFavorite(song.id)}
                    aria-label={
                      isFavorite
                        ? `Remove ${song.title} from Favorites`
                        : `Favorite ${song.title}`
                    }
                    className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white/85 hover:bg-white/10"
                  >
                    <Heart className={`w-5 h-5 ${isFavorite ? 'fill-current' : ''}`} />
                  </button>
                </div>
                <VinylTurntable
                  key={song.id}
                  isPlaying={isPlaying}
                  animationsEnabled={animationsEnabled}
                  labelColor={backdropPalette.accent}
                />
                <button
                  type="button"
                  onClick={() => setShowLyricsSheet(true)}
                  aria-label="Open synchronized lyrics"
                  className="min-h-[44px] max-w-full px-3 inline-flex items-center gap-2 text-sm text-white/75 hover:text-white"
                >
                  <span className="truncate">{inlineLyricPreview}</span>
                  <ChevronRight className="w-4 h-4 shrink-0" />
                </button>
              </div>
            )}

            {layout === 'fullscreen' && (
              <div className="w-full h-full flex flex-col min-h-0">
                <div className="flex items-center gap-2 py-1 shrink-0">
                  <img
                    src={song.artwork}
                    alt={`${song.album} cover`}
                    referrerPolicy="no-referrer"
                    className="w-11 h-11 rounded-xl object-cover shrink-0"
                  />
                  <div className="min-w-0 flex-1">
                    <p className="text-base font-semibold text-white truncate">{song.title}</p>
                    <p className="text-sm text-white/75 truncate">{song.artist}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onToggleFavorite(song.id)}
                    aria-label={
                      isFavorite
                        ? `Remove ${song.title} from Favorites`
                        : `Favorite ${song.title}`
                    }
                    className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white/85 hover:bg-white/10 shrink-0"
                  >
                    <Heart className={`w-5 h-5 ${isFavorite ? 'fill-current' : ''}`} />
                  </button>
                  <button
                    type="button"
                    onClick={handleRetryLyrics}
                    aria-label="Refresh lyrics"
                    className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white/75 hover:text-white shrink-0"
                  >
                    <RefreshCw
                      className={`w-4 h-4 ${
                        lyricsLoading && animationsEnabled ? 'animate-spin' : ''
                      }`}
                    />
                  </button>
                  <button
                    type="button"
                    onClick={() => setShowLyricsSheet(true)}
                    aria-label="Expand full lyrics"
                    className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white/75 hover:text-white shrink-0"
                  >
                    <Maximize2 className="w-4 h-4" />
                  </button>
                </div>

                <div className="flex-1 min-h-0 flex flex-col justify-center gap-2 text-center px-1">
                  {lyricsLoading ? (
                    <p className="text-base text-white/75">Searching synchronized lyrics...</p>
                  ) : fullscreenLines.length > 0 ? (
                    <>
                      {previousSpotlightLine && (
                        <button
                          type="button"
                          onClick={() => onSeek(previousSpotlightLine.timeMs / 1000)}
                          className="w-full text-2xl leading-8 text-white/50 line-clamp-2"
                        >
                          {previousSpotlightLine.text}
                        </button>
                      )}
                      {spotlightLine && (
                        <button
                          key={`${spotlightLine.timeMs}-${spotlightIndex}`}
                          type="button"
                          onClick={() => onSeek(spotlightLine.timeMs / 1000)}
                          className={`w-full text-[34px] leading-10 font-bold text-white line-clamp-2 ${
                            animationsEnabled ? 'lyric-line-enter' : ''
                          }`}
                        >
                          {spotlightLine.text}
                        </button>
                      )}
                      {nextSpotlightLine && (
                        <button
                          type="button"
                          onClick={() => onSeek(nextSpotlightLine.timeMs / 1000)}
                          className="w-full text-2xl leading-8 text-white/70 line-clamp-2"
                        >
                          {nextSpotlightLine.text}
                        </button>
                      )}
                    </>
                  ) : lyrics?.plainLyrics ? (
                    <p className="text-xl leading-8 text-white whitespace-pre-line line-clamp-5">
                      {lyrics.plainLyrics}
                    </p>
                  ) : (
                    <p className="text-lg text-white/75">
                      {lyrics?.instrumental ? 'Instrumental track' : 'Lyrics unavailable'}
                    </p>
                  )}
                </div>
              </div>
            )}
          </div>
        )}

        <div className="space-y-1.5 pt-1 shrink-0">
          {layout === 'classic' && (
            <div className="flex items-center justify-between gap-3">
              <div className="min-w-0 flex-1">
                <h2 className="text-2xl font-bold tracking-tight text-white truncate">
                  {song.title}
                </h2>
                <p className="text-sm text-white/75 truncate mt-0.5">
                  {song.artist}
                </p>
                <p className="text-xs text-white/70 truncate mt-0.5">
                  {sourceIndicator} · {song.album}
                </p>
              </div>
              <div className="flex items-center shrink-0">
                <button
                  type="button"
                  onClick={() => onToggleFavorite(song.id)}
                  aria-label={
                    isFavorite
                      ? `Remove ${song.title} from Favorites`
                      : `Favorite ${song.title}`
                  }
                  className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white/85 hover:bg-white/10"
                >
                  <Heart className={`w-5 h-5 ${isFavorite ? 'fill-current' : ''}`} />
                </button>
              </div>
            </div>
          )}

          {showInlineLyricStrip && (
            <button
              type="button"
              onClick={() => setShowLyricsSheet(true)}
              aria-label="Open synchronized lyrics"
              className="w-full min-h-[44px] flex items-center justify-between gap-3 text-left text-white/75 hover:text-white transition-colors"
            >
              <div className="flex items-center gap-2.5 min-w-0">
                <MessageSquareQuote className="w-4 h-4 shrink-0" />
                <span className="text-sm truncate">{inlineLyricPreview}</span>
              </div>
              <ChevronRight className="w-4 h-4 shrink-0" />
            </button>
          )}

          <div className="space-y-0.5">
            <div className="relative flex h-10 items-center">
              <div className="h-1 w-full overflow-hidden rounded-full bg-white/30">
                <div
                  className="h-full rounded-full bg-white"
                  style={{ width: `${progressPct}%` }}
                />
              </div>
              <input
                type="range"
                min={0}
                max={Math.max(1, Math.floor(duration))}
                value={Math.min(duration, Math.floor(currentTime))}
                onChange={(e) => onSeek(Number(e.target.value))}
                aria-label="Seek playback position"
                className="absolute inset-0 h-full w-full cursor-pointer opacity-0"
              />
            </div>
            <div className="flex items-center justify-between text-xs font-mono tabular-nums text-white/75">
              <span>{formatDuration(currentTime)}</span>
              <span>{formatDuration(duration)}</span>
            </div>
          </div>

          <div className="flex items-center justify-between gap-1">
              <button
                type="button"
                onClick={onToggleShuffle}
                aria-label={shuffle ? 'Disable Shuffle' : 'Enable Shuffle'}
                aria-pressed={shuffle}
                className={`min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full transition-colors active:scale-95 ${
                  shuffle
                    ? 'text-white'
                    : 'text-white/75 hover:text-white'
                }`}
              >
                <Shuffle className="w-4 h-4" />
              </button>

              <button
                type="button"
                onClick={onPrev}
                aria-label="Previous track"
                className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white hover:bg-white/10 transition-transform active:scale-95"
              >
                <SkipBack className="w-5 h-5 fill-current" />
              </button>

              <button
                type="button"
                onClick={onTogglePlay}
                aria-label={isPlaying ? 'Pause playback' : 'Start playback'}
                className="w-[72px] h-[72px] flex items-center justify-center rounded-full bg-white text-[#1C1424] transition-transform active:scale-95"
              >
                {isPlaying ? (
                  <Pause className="w-7 h-7 fill-current" />
                ) : (
                  <Play className="w-7 h-7 fill-current ml-0.5" />
                )}
              </button>

              <button
                type="button"
                onClick={onNext}
                aria-label="Next track"
                className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white hover:bg-white/10 transition-transform active:scale-95"
              >
                <SkipForward className="w-5 h-5 fill-current" />
              </button>

              <button
                type="button"
                onClick={onCycleRepeat}
                aria-label={`Repeat mode: ${repeatMode}`}
                className={`min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full transition-colors active:scale-95 ${
                  repeatMode !== 'off'
                    ? 'text-white'
                    : 'text-white/75 hover:text-white'
                }`}
              >
                {repeatMode === 'one' ? (
                  <Repeat1 className="w-4 h-4" />
                ) : (
                  <Repeat className="w-4 h-4" />
                )}
              </button>
          </div>

          {/* Compact Centered Audio Output Button (Bottom volume slider removed) */}
          <div className="flex justify-center">
            <button
              type="button"
              onClick={() => setShowOutputSheet(true)}
              aria-label="Audio output and device routing"
              className="min-h-[48px] px-4 rounded-full inline-flex items-center gap-2 text-sm font-medium text-white/75 hover:text-white transition-colors active:scale-95"
            >
              {hasExternalOutput ? (
                <Headphones className="w-4 h-4" />
              ) : (
                <Speaker className="w-4 h-4" />
              )}
              <span className="truncate max-w-[240px]">{outputButtonText}</span>
            </button>
          </div>

          <nav
            aria-label="Player navigation"
            className="grid grid-cols-4 gap-1 border-t border-white/25 pt-1"
          >
            <button
              type="button"
              onClick={() => navigateOrClose('home')}
              className={`min-h-[48px] flex flex-col items-center justify-center gap-0.5 text-[10px] font-medium transition-colors ${
                activeTab === 'home'
                  ? 'text-white'
                  : 'text-white/70 hover:text-white'
              }`}
            >
              <Home className="w-4 h-4" />
              <span>Home</span>
            </button>

            <button
              type="button"
              onClick={() => navigateOrClose('library')}
              className={`min-h-[48px] flex flex-col items-center justify-center gap-0.5 text-[10px] font-medium transition-colors ${
                activeTab === 'library'
                  ? 'text-white'
                  : 'text-white/70 hover:text-white'
              }`}
            >
              <ListMusic className="w-4 h-4" />
              <span>Playlists</span>
            </button>

            <button
              type="button"
              onClick={() => navigateOrClose('local')}
              className={`min-h-[48px] flex flex-col items-center justify-center gap-0.5 text-[10px] font-medium transition-colors ${
                activeTab === 'local'
                  ? 'text-white'
                  : 'text-white/70 hover:text-white'
              }`}
            >
              <Library className="w-4 h-4" />
              <span>Library</span>
            </button>

            <button
              type="button"
              onClick={() => navigateOrClose('search')}
              className={`min-h-[48px] flex flex-col items-center justify-center gap-0.5 text-[10px] font-medium transition-colors ${
                activeTab === 'search'
                  ? 'text-white'
                  : 'text-white/70 hover:text-white'
              }`}
            >
              <Search className="w-4 h-4" />
              <span>Search</span>
            </button>
          </nav>
        </div>
      </main>

      {/* Dedicated Full Synchronized Lyrics Modal */}
      {showLyricsSheet && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={`Lyrics for ${song.title}`}
          className="fixed inset-0 z-50 bg-black/85 backdrop-blur-2xl flex items-end sm:items-center justify-center p-3 sm:p-6"
        >
          <div className="w-full max-w-2xl h-[82vh] rounded-3xl border border-white/15 bg-[#0C0514]/95 flex flex-col overflow-hidden shadow-2xl">
            <div className="flex items-center justify-between gap-3 px-5 py-4 border-b border-white/10">
              <div className="flex items-center gap-3 min-w-0">
                <img
                  src={song.artwork}
                  alt={song.album}
                  referrerPolicy="no-referrer"
                  className="w-11 h-11 rounded-xl object-cover border border-white/15 shrink-0"
                />
                <div className="min-w-0">
                  <h3 className="font-display text-base font-semibold text-white truncate">
                    {song.title}
                  </h3>
                  <p className="text-xs text-[#FF6EC7] truncate">
                    {song.artist}
                    {lyrics?.syncedLines.length
                      ? ' · Tap any line to seek'
                      : lyrics?.plainLyrics
                        ? ' · Lyrics'
                        : ''}
                  </p>
                </div>
              </div>
              <div className="flex items-center gap-1.5 shrink-0">
                <button
                  type="button"
                  onClick={handleRetryLyrics}
                  aria-label="Reload lyrics"
                  className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full text-zinc-300 hover:text-white hover:bg-white/10"
                >
                  <RefreshCw className={`w-4 h-4 ${lyricsLoading ? 'animate-spin' : ''}`} />
                </button>
                <button
                  type="button"
                  onClick={() => setShowLyricsSheet(false)}
                  aria-label="Close Lyrics"
                  className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full text-zinc-300 hover:text-white hover:bg-white/10"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>
            </div>

            <div className="flex-1 overflow-y-auto px-6 py-6">
              {lyricsLoading ? (
                <div className="h-full flex flex-col items-center justify-center text-center gap-3 text-zinc-400">
                  <RefreshCw className="w-6 h-6 animate-spin text-[#FF6EC7]" />
                  <p className="text-sm">Searching synchronized lyrics...</p>
                </div>
              ) : lyrics?.syncedLines.length ? (
                <div className="space-y-3 py-2">
                  {lyrics.syncedLines.map((line, idx) => {
                    const isActive = idx === activeLyricIndex;
                    const isPast = activeLyricIndex >= 0 && idx < activeLyricIndex;
                    return (
                      <button
                        key={`${line.timeMs}-${idx}`}
                        ref={(el) => {
                          if (el) sheetLineRefs.current.set(idx, el);
                          else sheetLineRefs.current.delete(idx);
                        }}
                        type="button"
                        onClick={() => onSeek(line.timeMs / 1000)}
                        className={`w-full text-left py-1.5 rounded-xl transition-all duration-300 ${
                          isActive
                            ? 'text-xl sm:text-2xl font-display font-bold text-[#FF6EC7] scale-[1.01] origin-left'
                            : isPast
                              ? 'text-base sm:text-lg font-medium text-zinc-500 hover:text-zinc-300'
                              : 'text-base sm:text-lg font-medium text-zinc-400 hover:text-zinc-200'
                        }`}
                      >
                        {line.text}
                      </button>
                    );
                  })}
                </div>
              ) : lyrics?.plainLyrics ? (
                <div className="space-y-3 py-2 text-base sm:text-lg leading-relaxed text-zinc-200 whitespace-pre-line">
                  {lyrics.plainLyrics}
                </div>
              ) : lyrics?.instrumental ? (
                <div className="h-full flex flex-col items-center justify-center text-center gap-2 text-zinc-300">
                  <Music2 className="w-8 h-8 text-[#FF6EC7]" />
                  <p className="text-base font-medium">Instrumental Recording</p>
                  <p className="text-xs text-zinc-400">No vocals detected for this track.</p>
                </div>
              ) : (
                <div className="h-full flex flex-col items-center justify-center text-center gap-3">
                  <MessageSquareQuote className="w-8 h-8 text-zinc-500" />
                  <div>
                    <p className="text-sm font-medium text-zinc-200">Lyrics unavailable</p>
                    <p className="text-xs text-zinc-400 mt-1">
                      Tap retry once connected or enjoy another track.
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={handleRetryLyrics}
                    className="min-h-[44px] px-4 rounded-full bg-[#FF2E93]/20 hover:bg-[#FF2E93]/30 border border-[#FF5CB8]/40 text-xs font-semibold text-[#FF6EC7] inline-flex items-center gap-2"
                  >
                    <RefreshCw className="w-3.5 h-3.5" />
                    <span>Retry Lyrics</span>
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Audio Output & Equalizer Sheet */}
      {showOutputSheet && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Audio Output and Devices"
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-md flex items-end sm:items-center justify-center p-4"
        >
          <div className="w-full max-w-md max-h-[85vh] overflow-y-auto rounded-3xl border border-white/15 bg-[#0C0514] p-5 space-y-4">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <Cast className="w-5 h-5 text-[#FF6EC7]" />
                <h3 className="font-display text-base font-semibold text-white">Audio Output</h3>
              </div>
              <button
                type="button"
                onClick={() => setShowOutputSheet(false)}
                aria-label="Close audio output options"
                className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-white/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="space-y-2">
              {outputDevices.map((dev) => {
                const selected = dev.deviceId === activeDeviceId;
                return (
                  <button
                    key={dev.deviceId || 'default'}
                    type="button"
                    onClick={() => void handleChooseOutput(dev)}
                    className={`w-full min-h-[48px] flex items-center justify-between gap-3 px-4 rounded-2xl border text-left transition-colors ${
                      selected
                        ? 'bg-[#FF2E93]/18 border-[#FF5CB8]/45 text-white'
                        : 'bg-white/[0.04] border-white/10 text-zinc-300 hover:bg-white/[0.08]'
                    }`}
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      {dev.isExternal ? (
                        <Headphones className={`w-4 h-4 shrink-0 ${selected ? 'text-[#FF6EC7]' : 'text-zinc-400'}`} />
                      ) : (
                        <Speaker className={`w-4 h-4 shrink-0 ${selected ? 'text-[#FF6EC7]' : 'text-zinc-400'}`} />
                      )}
                      <span className="text-sm font-medium truncate">{dev.label}</span>
                    </div>
                    {selected && <Check className="w-4 h-4 text-[#FF6EC7] shrink-0" />}
                  </button>
                );
              })}
            </div>

            <div className="pt-2 border-t border-white/10 space-y-2">
              <button
                type="button"
                onClick={() => {
                  setShowOutputSheet(false);
                  onOpenEqualizer();
                }}
                className="w-full min-h-[44px] flex items-center justify-between px-4 rounded-2xl bg-white/[0.06] hover:bg-white/[0.10] text-sm font-medium text-white"
              >
                <span className="inline-flex items-center gap-2.5">
                  <SlidersHorizontal className="w-4 h-4 text-[#FF6EC7]" />
                  <span>Open 5-Band Equalizer</span>
                </span>
                <ChevronRight className="w-4 h-4 text-zinc-400" />
              </button>

              {song.sourceKind === 'youtube-music' && onToggleYouTubeVideo && (
                <button
                  type="button"
                  onClick={() => {
                    onToggleYouTubeVideo();
                    setShowOutputSheet(false);
                  }}
                  className="w-full min-h-[44px] flex items-center justify-between px-4 rounded-2xl bg-white/[0.06] hover:bg-white/[0.10] text-sm font-medium text-white"
                >
                  <span className="inline-flex items-center gap-2.5">
                    <Video className="w-4 h-4 text-[#FF6EC7]" />
                    <span>{showYouTubeVideo ? 'Switch to Audio Cover' : 'Show Music Video'}</span>
                  </span>
                  <ChevronRight className="w-4 h-4 text-zinc-400" />
                </button>
              )}
            </div>
          </div>
        </div>
      )}

      {/* More Options Modal (Queue, Appearance, Search, Audio Info, Equalizer, Playlists) */}
      {showMore && (
        <div
          role="dialog"
          aria-label="More options"
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-md flex items-end sm:items-center justify-center p-4"
        >
          <div className="w-full max-w-md rounded-3xl border border-white/15 bg-[#0C0514] p-5 space-y-2.5 max-h-[85vh] overflow-y-auto">
            <div className="flex items-center justify-between pb-1">
              <h3 className="font-display text-base font-semibold text-white">More Options</h3>
              <button
                type="button"
                onClick={() => setShowMore(false)}
                aria-label="Close options"
                className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-white/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <button
              type="button"
              onClick={() => {
                setShowMore(false);
                setShowQueue(true);
              }}
              className="w-full min-h-[44px] flex items-center gap-3 px-3.5 rounded-xl bg-white/[0.05] hover:bg-white/10 text-sm text-white"
            >
              <ListMusic className="w-4 h-4 text-[#FF6EC7]" />
              <span>Up Next Queue ({queue.length})</span>
            </button>

            <button
              type="button"
              onClick={() => {
                setShowMore(false);
                onInspectSong(song);
              }}
              className="w-full min-h-[44px] flex items-center gap-3 px-3.5 rounded-xl bg-white/[0.05] hover:bg-white/10 text-sm text-white"
            >
              <Info className="w-4 h-4 text-[#FF6EC7]" />
              <span>Audio File Information</span>
            </button>

            <button
              type="button"
              onClick={() => {
                setShowMore(false);
                onOpenEqualizer();
              }}
              className="w-full min-h-[44px] flex items-center gap-3 px-3.5 rounded-xl bg-white/[0.05] hover:bg-white/10 text-sm text-white"
            >
              <SlidersHorizontal className="w-4 h-4 text-[#FF6EC7]" />
              <span>Equalizer & Audio DSP</span>
            </button>

            {song.sourceKind === 'youtube-music' &&
              (song.youtubeVideoId || song.youtubePlaylistId) && (
                <a
                  href={
                    song.youtubePlaylistId
                      ? `https://music.youtube.com/playlist?list=${encodeURIComponent(song.youtubePlaylistId)}`
                      : `https://music.youtube.com/watch?v=${encodeURIComponent(song.youtubeVideoId ?? '')}`
                  }
                  target="_blank"
                  rel="noopener noreferrer"
                  className="w-full min-h-[44px] flex items-center gap-3 px-3.5 rounded-xl bg-white/[0.05] hover:bg-white/10 text-sm text-white"
                >
                  <ExternalLink className="w-4 h-4 text-[#FF6EC7]" />
                  <span>Open in YouTube Music</span>
                </a>
              )}

            <div className="space-y-1.5 pt-2 border-t border-white/10">
              <p className="text-xs font-medium text-zinc-400 px-1">Add to Playlist</p>
              {playlists.map((pl) => (
                <button
                  key={pl.id}
                  type="button"
                  onClick={() => {
                    onAddToPlaylist(pl.id, song.id);
                    setShowMore(false);
                  }}
                  className="w-full min-h-[44px] flex items-center gap-2.5 px-3.5 rounded-xl hover:bg-white/10 text-sm text-zinc-200"
                >
                  <Plus className="w-4 h-4 text-[#FF6EC7]" />
                  <span className="truncate">{pl.name}</span>
                </button>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* 3-Mode Appearance Selector Modal */}
      {showLayoutPicker && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Player Appearance Selector"
          className="fixed inset-0 z-50 bg-black/80 backdrop-blur-xl flex items-center justify-center p-4"
        >
          <div className="w-full max-w-2xl max-h-[88vh] rounded-3xl border border-white/15 bg-[#0C0514] flex flex-col overflow-hidden shadow-2xl">
            <div className="flex items-center justify-between gap-3 px-5 py-4 border-b border-white/10 shrink-0">
              <div className="min-w-0">
                <h3 className="font-display text-lg font-semibold text-white">
                  Player Appearance
                </h3>
                <p className="text-xs text-zinc-400 mt-0.5">
                  Switch seamlessly between Classic Immersion, Vinyl Play, and Full-Screen Dynamic
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowLayoutPicker(false)}
                aria-label="Close appearance selector"
                className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-white/10 shrink-0"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto px-5 py-4">
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              {LAYOUT_OPTIONS.map((opt) => {
                const selected = pendingLayout === opt.id;
                return (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => setPendingLayout(opt.id)}
                    aria-pressed={selected}
                    className={`p-3.5 rounded-2xl border text-left transition-all ${
                      selected
                        ? 'border-[#FF5CB8]/65 bg-[#FF2E93]/14'
                        : 'border-white/10 bg-white/[0.03] hover:bg-white/[0.06]'
                    }`}
                  >
                    <div className="h-28 rounded-xl bg-[#05020A] border border-white/10 mb-3 flex items-center justify-center p-2.5 overflow-hidden relative">
                      {opt.id === 'classic' && (
                        <div className="w-full flex items-center justify-between gap-2">
                          <div className="flex-1 flex flex-col items-center gap-1.5">
                            <img
                              src={song.artwork}
                              alt=""
                              className="w-12 h-12 rounded-lg object-cover"
                            />
                            <div className="w-14 h-1 rounded bg-[#FF6EC7]/70" />
                          </div>
                          <div className="flex flex-col gap-1">
                            <span className="w-2.5 h-2.5 rounded-full bg-white/25" />
                            <span className="w-2.5 h-2.5 rounded-full bg-[#FF2E93]" />
                            <span className="w-2.5 h-2.5 rounded-full bg-white/25" />
                          </div>
                        </div>
                      )}
                      {opt.id === 'vinyl' && (
                        <div className="w-full h-full flex flex-col items-center justify-center gap-1.5">
                          <div className="relative w-16 h-14 rounded-xl bg-gradient-to-br from-[#191124] to-[#08040d] border border-white/15 flex items-center justify-center shadow-inner">
                            <div className="w-11 h-11 rounded-full bg-zinc-950 border border-white/20 flex items-center justify-center mr-1">
                              <img
                                src={song.artwork}
                                alt=""
                                className="w-5 h-5 rounded-full object-cover"
                              />
                            </div>
                            <span className="absolute top-2 right-2 w-1.5 h-1.5 rounded-full bg-zinc-300" />
                            <span className="absolute top-2.5 right-2.5 w-0.5 h-6 bg-zinc-400 rotate-[18deg] origin-top rounded-full" />
                          </div>
                          <div className="flex items-center gap-1.5">
                            <span className="w-1.5 h-1.5 rounded-full bg-white/40" />
                            <span className="w-2.5 h-2.5 rounded-full bg-[#FF2E93]" />
                            <span className="w-1.5 h-1.5 rounded-full bg-white/40" />
                          </div>
                        </div>
                      )}
                      {opt.id === 'fullscreen' && (
                        <>
                          <div className="absolute inset-0 bg-gradient-to-b from-[#421048] via-[#170624] to-[#05020A]" />
                          <div className="relative z-10 flex flex-col items-center gap-2 w-full px-2">
                            <div className="w-full h-11 rounded-lg bg-white/10 border border-[#FF5CB8]/40 flex flex-col justify-center px-2 gap-1">
                              <span className="w-3/4 h-1 rounded bg-[#FF6EC7]" />
                              <span className="w-1/2 h-1 rounded bg-white/40" />
                            </div>
                            <div className="flex items-center gap-1.5">
                              <span className="w-2 h-2 rounded-full bg-white/70" />
                              <span className="w-4 h-4 rounded-full bg-[#FF2E93] shadow-[0_0_8px_#FF2E93]" />
                              <span className="w-2 h-2 rounded-full bg-white/70" />
                            </div>
                          </div>
                        </>
                      )}
                    </div>
                    <p className="text-sm font-semibold text-white">{opt.name}</p>
                    <p className="text-xs text-zinc-400 mt-0.5">{opt.description}</p>
                  </button>
                );
              })}
              </div>
            </div>

            <div className="flex items-center justify-end gap-2 px-5 py-3.5 border-t border-white/10 bg-[#0C0514] shrink-0">
              <button
                type="button"
                onClick={() => setShowLayoutPicker(false)}
                className="min-h-[44px] px-4 rounded-xl text-sm text-zinc-300 hover:bg-white/10"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onApplyLayout(pendingLayout);
                  setShowLayoutPicker(false);
                }}
                className="min-h-[44px] px-5 rounded-xl text-sm font-semibold bg-[#FF2E93] text-white hover:bg-[#FF5CB8]"
              >
                Apply
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Queue Modal */}
      {showQueue && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Playback Queue"
          className="fixed inset-0 z-50 bg-black/80 backdrop-blur-xl flex items-end sm:items-center justify-center p-4"
        >
          <div className="w-full max-w-lg max-h-[80vh] rounded-3xl border border-white/15 bg-[#0C0514] flex flex-col overflow-hidden">
            <div className="flex items-center justify-between px-5 py-4 border-b border-white/10">
              <h3 className="font-display text-base font-semibold text-white">
                Up Next · {queue.length} songs
              </h3>
              <button
                type="button"
                onClick={() => setShowQueue(false)}
                aria-label="Close Queue"
                className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full hover:bg-white/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <div className="overflow-y-auto divide-y divide-white/8">
              {queue.map((qSong, idx) => {
                const active = idx === currentIndex;
                return (
                  <div
                    key={`${qSong.id}-${idx}`}
                    className={`flex items-center gap-3 px-5 py-3 ${
                      active ? 'bg-[#FF2E93]/14' : 'hover:bg-white/[0.04]'
                    }`}
                  >
                    <button
                      type="button"
                      onClick={() => onSelectQueueIndex(idx)}
                      className="flex items-center gap-3 flex-1 min-w-0 text-left min-h-[44px]"
                    >
                      <img
                        src={qSong.artwork}
                        alt={qSong.album}
                        referrerPolicy="no-referrer"
                        className="w-10 h-10 rounded-lg object-cover border border-white/10 shrink-0"
                      />
                      <div className="min-w-0">
                        <p
                          className={`text-sm font-medium truncate ${
                            active ? 'text-[#FF6EC7]' : 'text-white'
                          }`}
                        >
                          {qSong.title}
                        </p>
                        <p className="text-xs text-zinc-400 truncate">{qSong.artist}</p>
                      </div>
                    </button>
                    <button
                      type="button"
                      onClick={() => onRemoveFromQueue(idx)}
                      aria-label={`Remove ${qSong.title} from queue`}
                      className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-lg text-zinc-400 hover:text-rose-400 hover:bg-white/10"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

interface VinylTurntableProps {
  isPlaying: boolean;
  animationsEnabled: boolean;
  labelColor: string;
}

const VinylTurntable: React.FC<VinylTurntableProps> = ({
  isPlaying,
  animationsEnabled,
  labelColor,
}) => (
  <div
    className="relative mx-auto flex items-center justify-center select-none"
    style={{ width: 'min(86vw, 40vh, 340px)', aspectRatio: '1 / 1' }}
  >
    <div className="relative w-full h-full">
      <div
        aria-hidden="true"
        className="absolute inset-0 rounded-full bg-[#16121C]"
        style={{
          boxShadow: '0 16px 40px rgba(0,0,0,0.22)',
        }}
      />

      <div
        className="absolute inset-0 rounded-full flex items-center justify-center"
        style={{
          background:
            'radial-gradient(circle, #16121C 0%, #16121C 99%, transparent 100%)',
        }}
      >
        <div
          aria-hidden="true"
          className="absolute inset-0 rounded-full opacity-60 pointer-events-none"
          style={{
            background:
              'repeating-radial-gradient(circle, transparent 0 3px, rgba(255,255,255,0.055) 3.5px 4px)',
          }}
        />

        <div
          data-testid="vinyl-disc"
          data-playing={isPlaying ? 'true' : 'false'}
          className={`relative w-[96%] h-[96%] rounded-full flex items-center justify-center ${
            animationsEnabled ? 'vinyl-disc' : ''
          } ${isPlaying ? 'vinyl-disc-playing' : 'vinyl-disc-paused'}`}
          style={{
            background:
              'repeating-radial-gradient(circle at center, #16121C 0px, #16121C 3px, #211d27 3.5px, #16121C 4px)',
          }}
        >
          <div
            aria-hidden="true"
            className="absolute inset-[14%] rounded-full border border-white/[0.06] pointer-events-none"
          />
          <div
            aria-hidden="true"
            className="absolute inset-[25%] rounded-full border border-white/[0.06] pointer-events-none"
          />

          <div
            className="relative w-[40%] h-[40%] rounded-full"
            style={{ backgroundColor: labelColor }}
          >
            <div
              aria-hidden="true"
              className="absolute inset-0 m-auto w-3 h-3 rounded-full bg-[#1C1424]"
            />
          </div>
        </div>
      </div>

      <svg
        aria-hidden="true"
        viewBox="0 0 106 100"
        className="absolute inset-0 w-full h-full pointer-events-none z-20"
      >
        <defs>
          <linearGradient id="tonearmMetal" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#d4d4d8" />
            <stop offset="45%" stopColor="#fafafa" />
            <stop offset="100%" stopColor="#71717a" />
          </linearGradient>
          <linearGradient id="counterWeightGrad" x1="0%" y1="0%" x2="100%" y2="0%">
            <stop offset="0%" stopColor="#52525b" />
            <stop offset="50%" stopColor="#e4e4e7" />
            <stop offset="100%" stopColor="#3f3f46" />
          </linearGradient>
        </defs>

        {/* Knurled Gimbal Turret Base */}
        <circle cx="89" cy="17" r="8.2" fill="#14111a" stroke="rgba(255,255,255,0.25)" strokeWidth="0.9" />
        <circle cx="89" cy="17" r="5.4" fill="#272230" stroke="rgba(255,255,255,0.16)" strokeWidth="0.6" />

        {/* Rotating Arm Group around Gimbal Pivot (89, 17) */}
        <g
          style={{
            transformOrigin: '89px 17px',
            transformBox: 'view-box',
            transform: isPlaying ? 'rotate(22deg)' : 'rotate(-4deg)',
            transition: animationsEnabled
              ? 'transform 560ms cubic-bezier(0.22, 1, 0.36, 1)'
              : 'none',
          }}
        >
          {/* Rear Brass/Titanium Counterweight */}
          <rect
            x="85.8"
            y="6.2"
            width="6.4"
            height="7.4"
            rx="1.6"
            fill="url(#counterWeightGrad)"
            stroke="rgba(255,255,255,0.28)"
            strokeWidth="0.5"
          />
          <line x1="86" y1="8.5" x2="92" y2="8.5" stroke="#d4d4d8" strokeWidth="0.6" opacity="0.7" />

          {/* S-Curved Metallic Tonearm Tube */}
          <path
            d="M 89 13.5 L 89 27 C 89 34 92 38 91.2 44.5 C 90.6 49.5 89.2 52 89 55"
            fill="none"
            stroke="rgba(0,0,0,0.65)"
            strokeWidth="3.2"
            strokeLinecap="round"
          />
          <path
            d="M 89 13.5 L 89 27 C 89 34 92 38 91.2 44.5 C 90.6 49.5 89.2 52 89 55"
            fill="none"
            stroke="url(#tonearmMetal)"
            strokeWidth="2.1"
            strokeLinecap="round"
          />

          {/* Pivot Bearing Cap */}
          <circle cx="89" cy="17" r="2.7" fill="#e4e4e7" stroke="#18181b" strokeWidth="0.7" />

          {/* Angled Carbon Headshell & Finger Lift */}
          <g transform="translate(89, 55) rotate(12)">
            <line x1="1.8" y1="1.5" x2="5.2" y2="0.2" stroke="#d4d4d8" strokeWidth="0.9" strokeLinecap="round" />
            <rect
              x="-2.5"
              y="-0.5"
              width="5"
              height="8.6"
              rx="1.3"
              fill="#18141f"
              stroke="rgba(255,255,255,0.32)"
              strokeWidth="0.6"
            />
            <circle
              cx="0"
              cy="6"
              r="1.35"
              fill={isPlaying ? '#f4f4f5' : '#71717a'}
            />
          </g>
        </g>
      </svg>
    </div>
  </div>
);
