export type NavTab = 'home' | 'library' | 'local' | 'search';

export type NowPlayingLayout = 'classic' | 'vinyl' | 'fullscreen';

export type RepeatMode = 'off' | 'all' | 'one';

export type SortField = 'title' | 'artist' | 'album' | 'addedAt';

export type AccentColor = 'violet' | 'blue' | 'silver';

export type SearchFilter = 'all' | 'songs' | 'artists' | 'albums' | 'playlists' | 'videos';

export type AudioSourceKind =
  | 'local-file'
  | 'synthesized-studio'
  | 'licensed-stream'
  | 'youtube-music';

export interface Song {
  id: string;
  title: string;
  artist: string;
  album: string;
  genre: string;
  duration: number; // seconds
  artwork: string;
  sourceKind: AudioSourceKind;
  audioUrl?: string;
  youtubeVideoId?: string;
  youtubePlaylistId?: string;
  synthSeed?: {
    rootHz: number;
    scale: number[];
    tempoBpm: number;
    timbre: 'warm-pad' | 'analog-keys' | 'sub-pulse' | 'glass-arp';
  };
  format: string;
  bitrate?: string;
  sampleRate?: string;
  fileSizeBytes?: number;
  folderPath?: string;
  addedAt: number;
  isLocal: boolean;
}

export interface Playlist {
  id: string;
  name: string;
  description: string;
  songIds: string[];
  artwork?: string;
  createdAt: number;
}

export interface PlaybackHistoryEntry {
  id: string;
  songId: string;
  playedAt: number;
  durationListenedSec: number;
}

export interface SearchHistoryItem {
  id: string;
  query: string;
  searchedAt: number;
}

export interface OnlineVideoResult {
  id: string;
  videoId: string;
  playlistId?: string;
  title: string;
  channelTitle: string;
  thumbnail: string;
  publishedAt: string;
  durationLabel: string;
  category: 'Song' | 'Music Video' | 'Artist' | 'Playlist';
  isYouTubeMusicTrack?: boolean;
  description: string;
}

export interface EqualizerSettings {
  enabled: boolean;
  preset: string;
  bands: [number, number, number, number, number]; // 60Hz, 230Hz, 910Hz, 3.6kHz, 14kHz in dB (-12 to +12)
  bassBoost: number; // 0 to 100
  virtualizer: number; // 0 to 100
  playbackSpeed: number; // 0.5 to 2.0
  balance: number; // -1.0 (L) to +1.0 (R)
}

export interface AppSettings {
  // Playback
  autoPlay: boolean;
  resumeLastPlayed: boolean;
  gaplessPlayback: boolean;
  crossfadeSec: number; // 0 to 12
  defaultShuffle: boolean;
  defaultRepeat: RepeatMode;
  // Appearance
  pureBlackAmoled: boolean;
  glassIntensity: number; // 20 to 100
  accentColor: AccentColor;
  dynamicArtworkBackground: boolean;
  animationsEnabled: boolean;
  nowPlayingLayout: NowPlayingLayout;
  // Local Music
  excludedFolders: string[];
  includedFolders: string[];
  // Audio
  equalizer: EqualizerSettings;
}

export interface ListeningStats {
  totalMinutes: number;
  totalSongsPlayed: number;
  uniqueArtistsCount: number;
  topGenre: string;
  topArtist: string;
}
