import React, { useState } from 'react';
import {
  ChevronDown,
  ExternalLink,
  Heart,
  Info,
  LayoutTemplate,
  ListMusic,
  MoreHorizontal,
  Pause,
  Play,
  Plus,
  Repeat,
  Repeat1,
  Shuffle,
  SkipBack,
  SkipForward,
  SlidersHorizontal,
  Trash2,
  Video,
  X,
} from 'lucide-react';
import type {
  AccentColor,
  NowPlayingLayout,
  Playlist,
  RepeatMode,
  Song,
} from '../types/music';
import { formatDuration } from '../utils/musicEngine';
import { getAccentTokens } from '../utils/themeTokens';

interface NowPlayingModalProps {
  isOpen: boolean;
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

const LAYOUT_OPTIONS: { id: NowPlayingLayout; name: string; description: string }[] = [
  { id: 'default', name: 'Default', description: 'Crisp studio artwork & full transport' },
  { id: 'vinyl', name: 'Vinyl', description: 'Rotating analog platter with center art' },
  { id: 'poster', name: 'Poster', description: 'Edge-to-edge full-screen artwork' },
];

export const NowPlayingModal: React.FC<NowPlayingModalProps> = ({
  isOpen,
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
  const accent = getAccentTokens(accentColor);

  const [showQueue, setShowQueue] = useState(false);
  const [showMore, setShowMore] = useState(false);
  const [showLayoutPicker, setShowLayoutPicker] = useState(false);
  const [pendingLayout, setPendingLayout] = useState<NowPlayingLayout>(layout);

  if (!isOpen || !song) return null;

  const progressPct = duration > 0 ? Math.min(100, Math.max(0, (currentTime / duration) * 100)) : 0;

  const openLayoutPicker = () => {
    setPendingLayout(layout);
    setShowLayoutPicker(true);
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label={`Now Playing: ${song.title}`}
      className="fixed inset-0 z-50 bg-black text-white flex flex-col overflow-hidden"
    >
      {/* Dynamic blurred artwork backdrop */}
      {layout === 'poster' ? (
        <>
          <img
            src={song.artwork}
            alt=""
            referrerPolicy="no-referrer"
            className="absolute inset-0 w-full h-full object-cover"
          />
          <div className="absolute inset-0 bg-gradient-to-t from-black via-black/55 to-black/45" />
        </>
      ) : (
        dynamicArtworkBg && (
          <>
            <img
              src={song.artwork}
              alt=""
              referrerPolicy="no-referrer"
              className="absolute inset-0 w-full h-full object-cover opacity-30 blur-3xl scale-110 pointer-events-none"
            />
            <div className="absolute inset-0 bg-gradient-to-b from-black/75 via-black/80 to-black" />
          </>
        )
      )}

      {/* Top Chrome */}
      <header className="relative z-10 flex items-center justify-between px-5 sm:px-8 pt-5 pb-3 max-w-4xl w-full mx-auto">
        <button
          type="button"
          onClick={onClose}
          aria-label="Minimize Now Playing"
          className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full bg-white/10 hover:bg-white/15 backdrop-blur-md transition-colors"
        >
          <ChevronDown className="w-5 h-5" />
        </button>

        <div className="text-center min-w-0 px-3">
          <p className="text-[11px] font-medium text-zinc-400">Now Playing</p>
          <p className="text-xs font-medium text-zinc-200 truncate">{song.album}</p>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={openLayoutPicker}
            aria-label="Choose Now Playing Layout"
            className="min-h-[44px] px-3.5 rounded-full bg-white/10 hover:bg-white/15 backdrop-blur-md text-xs font-medium inline-flex items-center gap-1.5"
          >
            <LayoutTemplate className="w-4 h-4" />
            <span className="hidden sm:inline">Layout</span>
          </button>
          <button
            type="button"
            onClick={() => setShowMore((v) => !v)}
            aria-label="More playback options"
            className="min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full bg-white/10 hover:bg-white/15 backdrop-blur-md"
          >
            <MoreHorizontal className="w-5 h-5" />
          </button>
        </div>
      </header>

      {/* Main Stage */}
      <main className="relative z-10 flex-1 flex flex-col justify-between px-6 sm:px-10 pb-8 pt-2 max-w-2xl w-full mx-auto overflow-y-auto">
        {/* Artwork / Vinyl Region (or space for optional Video Stage when toggled ON) */}
        {song.sourceKind === 'youtube-music' && showYouTubeVideo ? (
          <div className="flex-1 min-h-[220px]" />
        ) : (
          <>
            {layout === 'default' && (
              <div className="flex-1 flex items-center justify-center py-4">
                <div className="w-full max-w-[340px] sm:max-w-[380px] aspect-square rounded-3xl overflow-hidden border border-white/15 shadow-[0_24px_70px_rgba(0,0,0,0.85)]">
                  <img
                    src={song.artwork}
                    alt={`${song.album} cover`}
                    referrerPolicy="no-referrer"
                    className="w-full h-full object-cover"
                  />
                </div>
              </div>
            )}

            {layout === 'vinyl' && (
              <div className="flex-1 flex items-center justify-center py-4">
                <div className="relative w-[290px] h-[290px] sm:w-[360px] sm:h-[360px] flex items-center justify-center">
                  {/* Tonearm subtle accent */}
                  <div
                    aria-hidden="true"
                    className={`hidden sm:block absolute -top-2 right-4 z-20 w-2 h-28 rounded-full bg-gradient-to-b from-zinc-300 to-zinc-600 origin-top transition-transform duration-500 ${
                      isPlaying ? 'rotate-[22deg]' : 'rotate-[6deg]'
                    }`}
                  />
                  {/* Rotating Vinyl Disc */}
                  <div
                    data-testid="vinyl-disc"
                    data-playing={isPlaying ? 'true' : 'false'}
                    className={`relative w-full h-full rounded-full border border-white/15 shadow-[0_24px_70px_rgba(0,0,0,0.9)] flex items-center justify-center ${
                      animationsEnabled ? 'vinyl-disc' : ''
                    } ${isPlaying ? 'vinyl-disc-playing' : 'vinyl-disc-paused'}`}
                    style={{
                      background:
                        'repeating-radial-gradient(circle at center, #09090b 0px, #09090b 3px, #16161b 4px, #09090b 6px)',
                    }}
                  >
                    {/* Vinyl Light Sheen */}
                    <div
                      aria-hidden="true"
                      className="absolute inset-0 rounded-full opacity-35 pointer-events-none"
                      style={{
                        background:
                          'conic-gradient(from 45deg, transparent 0deg, rgba(255,255,255,0.22) 35deg, transparent 75deg, transparent 180deg, rgba(255,255,255,0.18) 215deg, transparent 255deg)',
                      }}
                    />
                    {/* Center Artwork Label */}
                    <div className="relative w-[42%] h-[42%] rounded-full overflow-hidden border-4 border-zinc-900 shadow-lg">
                      <img
                        src={song.artwork}
                        alt={`${song.album} vinyl center`}
                        referrerPolicy="no-referrer"
                        className="w-full h-full object-cover"
                      />
                      <div className="absolute inset-0 m-auto w-3.5 h-3.5 rounded-full bg-black border border-white/30" />
                    </div>
                  </div>
                </div>
              </div>
            )}

            {layout === 'poster' && <div className="flex-1 min-h-[140px]" />}
          </>
        )}

        {/* Song Info + Progress + Controls */}
        <div className="space-y-6 pt-3">
          <div className="flex items-start justify-between gap-4">
            <div className="min-w-0">
              <h2 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-white truncate">
                {song.title}
              </h2>
              <p className="text-sm sm:text-base text-zinc-300 truncate mt-0.5">
                {song.artist} · {song.format}
              </p>
            </div>

            <button
              type="button"
              onClick={() => onToggleFavorite(song.id)}
              aria-label={isFavorite ? `Remove ${song.title} from Favorites` : `Favorite ${song.title}`}
              className={`min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full transition-colors ${
                isFavorite ? 'text-rose-400 bg-rose-500/15' : 'text-zinc-300 hover:bg-white/10'
              }`}
            >
              <Heart className={`w-5 h-5 ${isFavorite ? 'fill-current' : ''}`} />
            </button>
          </div>

          {/* Seek Slider */}
          <div className="space-y-1.5">
            <input
              type="range"
              min={0}
              max={Math.max(1, Math.floor(duration))}
              value={Math.min(duration, Math.floor(currentTime))}
              onChange={(e) => onSeek(Number(e.target.value))}
              aria-label="Seek playback position"
              className="w-full accent-white cursor-pointer h-1.5 bg-white/20 rounded-full"
              style={{
                background: `linear-gradient(to right, #ffffff ${progressPct}%, rgba(255,255,255,0.18) ${progressPct}%)`,
              }}
            />
            <div className="flex items-center justify-between text-xs font-mono tabular-nums text-zinc-400">
              <span>{formatDuration(currentTime)}</span>
              <span>{formatDuration(duration)}</span>
            </div>
          </div>

          {/* Primary Transport */}
          <div className="flex items-center justify-between gap-2">
            {layout !== 'poster' ? (
              <button
                type="button"
                onClick={onToggleShuffle}
                aria-label={shuffle ? 'Disable Shuffle' : 'Enable Shuffle'}
                aria-pressed={shuffle}
                className={`min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full transition-colors ${
                  shuffle ? accent.text + ' bg-white/10' : 'text-zinc-400 hover:text-white'
                }`}
              >
                <Shuffle className="w-5 h-5" />
              </button>
            ) : (
              <div className="w-[44px]" />
            )}

            <div className="flex items-center gap-4 sm:gap-6">
              <button
                type="button"
                onClick={onPrev}
                aria-label="Previous track"
                className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white hover:bg-white/10 transition-colors"
              >
                <SkipBack className="w-6 h-6 fill-current" />
              </button>

              <button
                type="button"
                onClick={onTogglePlay}
                aria-label={isPlaying ? 'Pause playback' : 'Start playback'}
                className="w-16 h-16 flex items-center justify-center rounded-full bg-white text-black hover:bg-zinc-200 transition-transform active:scale-95 shadow-xl"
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
                className="min-h-[48px] min-w-[48px] flex items-center justify-center rounded-full text-white hover:bg-white/10 transition-colors"
              >
                <SkipForward className="w-6 h-6 fill-current" />
              </button>
            </div>

            {layout !== 'poster' ? (
              <button
                type="button"
                onClick={onCycleRepeat}
                aria-label={`Repeat mode: ${repeatMode}`}
                className={`min-h-[44px] min-w-[44px] flex items-center justify-center rounded-full transition-colors ${
                  repeatMode !== 'off' ? accent.text + ' bg-white/10' : 'text-zinc-400 hover:text-white'
                }`}
              >
                {repeatMode === 'one' ? (
                  <Repeat1 className="w-5 h-5" />
                ) : (
                  <Repeat className="w-5 h-5" />
                )}
              </button>
            ) : (
              <div className="w-[44px]" />
            )}
          </div>

          {/* Bottom Utility Row */}
          <div className="flex items-center justify-between pt-2 border-t border-white/10">
            <button
              type="button"
              onClick={onOpenEqualizer}
              className="min-h-[40px] inline-flex items-center gap-2 px-3 rounded-xl text-xs font-medium text-zinc-300 hover:text-white hover:bg-white/10"
            >
              <SlidersHorizontal className="w-4 h-4" />
              <span>Equalizer</span>
            </button>

            {song.sourceKind === 'youtube-music' && onToggleYouTubeVideo && (
              <button
                type="button"
                onClick={onToggleYouTubeVideo}
                aria-pressed={showYouTubeVideo}
                aria-label={showYouTubeVideo ? 'Hide music video' : 'Show music video'}
                className={`min-h-[40px] inline-flex items-center gap-2 px-3.5 rounded-xl text-xs font-medium transition-colors ${
                  showYouTubeVideo
                    ? `${accent.text} bg-white/12`
                    : 'text-zinc-300 hover:text-white hover:bg-white/10'
                }`}
              >
                <Video className="w-4 h-4" />
                <span>Video</span>
              </button>
            )}

            <button
              type="button"
              onClick={() => setShowQueue(true)}
              className="min-h-[40px] inline-flex items-center gap-2 px-3 rounded-xl text-xs font-medium text-zinc-300 hover:text-white hover:bg-white/10"
            >
              <ListMusic className="w-4 h-4" />
              <span>Queue ({queue.length})</span>
            </button>
          </div>
        </div>
      </main>

      {/* More Options Popover */}
      {showMore && (
        <div
          role="dialog"
          aria-label="Track options"
          className="fixed inset-0 z-50 bg-black/70 backdrop-blur-md flex items-end sm:items-center justify-center p-4"
        >
          <div className="w-full max-w-md rounded-3xl border border-white/15 bg-zinc-950 p-5 space-y-3">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold text-white">Track Options</h3>
              <button
                type="button"
                onClick={() => setShowMore(false)}
                aria-label="Close track options"
                className="min-h-[36px] min-w-[36px] flex items-center justify-center rounded-full hover:bg-white/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <button
              type="button"
              onClick={() => {
                setShowMore(false);
                onInspectSong(song);
              }}
              className="w-full min-h-[44px] flex items-center gap-3 px-3.5 rounded-xl bg-white/[0.05] hover:bg-white/10 text-sm text-white"
            >
              <Info className="w-4 h-4 text-zinc-400" />
              <span>Audio File Information</span>
            </button>

            {song.sourceKind === 'youtube-music' && (song.youtubeVideoId || song.youtubePlaylistId) && (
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
                <ExternalLink className="w-4 h-4 text-zinc-400" />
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
                  className="w-full min-h-[40px] flex items-center gap-2.5 px-3.5 rounded-xl hover:bg-white/10 text-sm text-zinc-200"
                >
                  <Plus className="w-4 h-4 text-zinc-400" />
                  <span className="truncate">{pl.name}</span>
                </button>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* Layout Selector Modal with Previews & Apply Button */}
      {showLayoutPicker && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Now Playing Layout Selector"
          className="fixed inset-0 z-50 bg-black/80 backdrop-blur-xl flex items-center justify-center p-4"
        >
          <div className="w-full max-w-xl rounded-3xl border border-white/15 bg-zinc-950 p-6 space-y-5">
            <div className="flex items-center justify-between">
              <div>
                <h3 className="font-display text-lg font-semibold text-white">
                  Now Playing Layout
                </h3>
                <p className="text-xs text-zinc-400 mt-0.5">
                  Choose your preferred player presentation and tap Apply
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowLayoutPicker(false)}
                aria-label="Close layout selector"
                className="min-h-[40px] min-w-[40px] flex items-center justify-center rounded-full hover:bg-white/10"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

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
                        ? `${accent.border} bg-white/10`
                        : 'border-white/10 bg-white/[0.03] hover:bg-white/[0.06]'
                    }`}
                  >
                    {/* Miniature Visual Preview */}
                    <div className="h-28 rounded-xl bg-black border border-white/10 mb-3 flex flex-col items-center justify-center p-2 overflow-hidden relative">
                      {opt.id === 'default' && (
                        <>
                          <div className="w-12 h-12 rounded-lg bg-zinc-700/80 mb-2 overflow-hidden">
                            <img src={song.artwork} alt="" className="w-full h-full object-cover" />
                          </div>
                          <div className="w-14 h-1.5 rounded bg-white/70 mb-1" />
                          <div className="w-10 h-1 rounded bg-white/30" />
                        </>
                      )}
                      {opt.id === 'vinyl' && (
                        <>
                          <div className="w-14 h-14 rounded-full bg-zinc-900 border-2 border-zinc-600 flex items-center justify-center mb-1.5">
                            <img src={song.artwork} alt="" className="w-6 h-6 rounded-full object-cover" />
                          </div>
                          <div className="w-12 h-1 rounded bg-white/60" />
                        </>
                      )}
                      {opt.id === 'poster' && (
                        <>
                          <img src={song.artwork} alt="" className="absolute inset-0 w-full h-full object-cover opacity-70" />
                          <div className="absolute inset-0 bg-gradient-to-t from-black via-black/30 to-transparent" />
                          <div className="relative z-10 mt-auto w-full text-left">
                            <div className="w-14 h-1.5 rounded bg-white mb-1" />
                            <div className="w-9 h-1 rounded bg-white/60" />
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

            <div className="flex items-center justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowLayoutPicker(false)}
                className="min-h-[42px] px-4 rounded-xl text-sm text-zinc-300 hover:bg-white/10"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onApplyLayout(pendingLayout);
                  setShowLayoutPicker(false);
                }}
                className={`min-h-[42px] px-5 rounded-xl text-sm font-semibold ${accent.bg}`}
              >
                Apply
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Queue Drawer */}
      {showQueue && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label="Playback Queue"
          className="fixed inset-0 z-50 bg-black/80 backdrop-blur-xl flex items-end sm:items-center justify-center p-4"
        >
          <div className="w-full max-w-lg max-h-[80vh] rounded-3xl border border-white/15 bg-zinc-950 flex flex-col overflow-hidden">
            <div className="flex items-center justify-between px-5 py-4 border-b border-white/10">
              <h3 className="font-display text-base font-semibold text-white">
                Up Next · {queue.length} songs
              </h3>
              <button
                type="button"
                onClick={() => setShowQueue(false)}
                aria-label="Close Queue"
                className="min-h-[38px] min-w-[38px] flex items-center justify-center rounded-full hover:bg-white/10"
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
                    className={`flex items-center gap-3 px-5 py-3 ${active ? 'bg-white/[0.07]' : 'hover:bg-white/[0.04]'}`}
                  >
                    <button
                      type="button"
                      onClick={() => onSelectQueueIndex(idx)}
                      className="flex items-center gap-3 flex-1 min-w-0 text-left"
                    >
                      <img
                        src={qSong.artwork}
                        alt={qSong.album}
                        referrerPolicy="no-referrer"
                        className="w-10 h-10 rounded-lg object-cover border border-white/10 shrink-0"
                      />
                      <div className="min-w-0">
                        <p className={`text-sm font-medium truncate ${active ? accent.text : 'text-white'}`}>
                          {qSong.title}
                        </p>
                        <p className="text-xs text-zinc-400 truncate">{qSong.artist}</p>
                      </div>
                    </button>
                    <button
                      type="button"
                      onClick={() => onRemoveFromQueue(idx)}
                      aria-label={`Remove ${qSong.title} from queue`}
                      className="min-h-[36px] min-w-[36px] flex items-center justify-center rounded-lg text-zinc-400 hover:text-rose-400 hover:bg-white/10"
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
