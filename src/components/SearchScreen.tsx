import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Clock,
  Disc3,
  ExternalLink,
  ListMusic,
  Play,
  Search,
  Trash2,
  Video,
  Volume2,
  X,
} from 'lucide-react';
import { CURATED_YOUTUBE_DISCOVERY, TRENDING_SEARCHES } from '../data/catalog';
import {
  apiProtection,
  formatFriendlyCooldownMessage,
  normalizeQueryKey,
  type ProviderHealthSnapshot,
} from '../services/apiProtection';
import type {
  AccentColor,
  OnlineVideoResult,
  Playlist,
  SearchFilter,
  SearchHistoryItem,
  Song,
} from '../types/music';
import { formatDuration } from '../utils/musicEngine';
import { getAccentTokens, getGlassStyle } from '../utils/themeTokens';
import { getYouTubeMusicExternalUrl } from '../utils/youtubeMusic';

import {
  fetchYouTubeMusicTracksPage,
  YouTubeDiscoveryError,
  type YouTubeSearchMode,
} from '../services/youtubeDiscovery';

interface SearchScreenProps {
  songs: Song[];
  playlists: Playlist[];
  searchHistory: SearchHistoryItem[];
  currentSongId: string | null;
  accentColor: AccentColor;
  glassIntensity: number;
  onRecordSearch: (query: string) => void;
  onClearSearchHistory: () => void;
  onPlaySong: (song: Song, queue?: Song[]) => void;
  onPlayYouTubeResult: (item: OnlineVideoResult, resultsQueue: OnlineVideoResult[]) => void;
  onOpenPlaylist: (playlist: Playlist) => void;
}

const FILTERS: { id: SearchFilter; label: string }[] = [
  { id: 'all', label: 'All' },
  { id: 'songs', label: 'Songs' },
  { id: 'artists', label: 'Artists' },
  { id: 'albums', label: 'Albums' },
  { id: 'playlists', label: 'Playlists' },
  { id: 'videos', label: 'Music Videos' },
];

export const SearchScreen: React.FC<SearchScreenProps> = ({
  songs,
  playlists,
  searchHistory,
  currentSongId,
  accentColor,
  glassIntensity,
  onRecordSearch,
  onClearSearchHistory,
  onPlaySong,
  onPlayYouTubeResult,
  onOpenPlaylist,
}) => {
  const accent = getAccentTokens(accentColor);
  const glass = getGlassStyle(glassIntensity);

  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<SearchFilter>('all');
  const [liveVideos, setLiveVideos] = useState<OnlineVideoResult[]>(CURATED_YOUTUBE_DISCOVERY);
  const [isUsingLiveApiResults, setIsUsingLiveApiResults] = useState(false);
  const [isSearchingApi, setIsSearchingApi] = useState(false);
  const [isLoadingMore, setIsLoadingMore] = useState(false);
  const [nextPageToken, setNextPageToken] = useState<string | null>(null);
  const [apiNotice, setApiNotice] = useState<string | null>(null);
  const [lastApiQuery, setLastApiQuery] = useState('');
  const [lastApiMode, setLastApiMode] = useState<YouTubeSearchMode>('all');
  const [ytHealth, setYtHealth] = useState<ProviderHealthSnapshot>(() =>
    apiProtection.getHealth('youtube_music')
  );

  const activeAbortRef = useRef<AbortController | null>(null);
  const debounceTimerRef = useRef<number | null>(null);
  const lastCompletedKeyRef = useRef<string | null>(null);
  const loadedPageTokensRef = useRef<Set<string>>(new Set());

  useEffect(() => {
    return apiProtection.subscribe('youtube_music', setYtHealth);
  }, []);

  useEffect(() => {
    if (ytHealth.cooldownRemainingMs <= 0) return;
    const id = window.setInterval(() => {
      setYtHealth(apiProtection.getHealth('youtube_music'));
    }, 1000);
    return () => window.clearInterval(id);
  }, [ytHealth.blockedUntil, ytHealth.cooldownRemainingMs]);

  useEffect(() => {
    return () => {
      if (debounceTimerRef.current !== null) {
        window.clearTimeout(debounceTimerRef.current);
      }
      activeAbortRef.current?.abort();
    };
  }, []);

  const normalizedQuery = query.trim().toLowerCase();

  const matchingSongs = useMemo(() => {
    if (!normalizedQuery) return songs.slice(0, 6);
    return songs.filter(
      (s) =>
        s.title.toLowerCase().includes(normalizedQuery) ||
        s.artist.toLowerCase().includes(normalizedQuery) ||
        s.album.toLowerCase().includes(normalizedQuery) ||
        s.genre.toLowerCase().includes(normalizedQuery)
    );
  }, [songs, normalizedQuery]);

  const matchingArtists = useMemo(() => {
    const map = new Map<string, Song[]>();
    songs.forEach((s) => {
      if (!normalizedQuery || s.artist.toLowerCase().includes(normalizedQuery)) {
        const list = map.get(s.artist) ?? [];
        list.push(s);
        map.set(s.artist, list);
      }
    });
    return Array.from(map.entries());
  }, [songs, normalizedQuery]);

  const matchingAlbums = useMemo(() => {
    const map = new Map<string, Song[]>();
    songs.forEach((s) => {
      if (
        !normalizedQuery ||
        s.album.toLowerCase().includes(normalizedQuery) ||
        s.artist.toLowerCase().includes(normalizedQuery)
      ) {
        const list = map.get(s.album) ?? [];
        list.push(s);
        map.set(s.album, list);
      }
    });
    return Array.from(map.entries());
  }, [songs, normalizedQuery]);

  const matchingPlaylists = useMemo(() => {
    if (!normalizedQuery) return playlists;
    return playlists.filter(
      (p) =>
        p.name.toLowerCase().includes(normalizedQuery) ||
        p.description.toLowerCase().includes(normalizedQuery)
    );
  }, [playlists, normalizedQuery]);

  const matchingVideos = useMemo(() => {
    if (isUsingLiveApiResults) {
      if (filter === 'songs') {
        const songTracks = liveVideos.filter((v) => v.category === 'Song' || v.isYouTubeMusicTrack);
        return songTracks.length > 0 ? songTracks : liveVideos;
      }
      if (filter === 'videos') {
        const videoTracks = liveVideos.filter((v) => v.category === 'Music Video');
        return videoTracks.length > 0 ? videoTracks : liveVideos;
      }
      if (filter === 'playlists') {
        return liveVideos.filter((v) => v.category === 'Playlist');
      }
      return liveVideos;
    }
    if (!normalizedQuery) return liveVideos;
    return liveVideos.filter(
      (v) =>
        v.title.toLowerCase().includes(normalizedQuery) ||
        v.channelTitle.toLowerCase().includes(normalizedQuery) ||
        v.description.toLowerCase().includes(normalizedQuery)
    );
  }, [liveVideos, normalizedQuery, isUsingLiveApiResults, filter]);

  const filterToMode = useCallback((f: SearchFilter): YouTubeSearchMode => {
    if (f === 'songs') return 'songs';
    if (f === 'videos') return 'videos';
    if (f === 'playlists') return 'playlists';
    return 'all';
  }, []);

  const runSearch = useCallback(
    async (
      rawTerm: string,
      overrideFilter?: SearchFilter,
      options?: { recordHistory?: boolean; forceRefresh?: boolean }
    ) => {
      const term = rawTerm.trim();
      if (!term) return;
      if (debounceTimerRef.current !== null) {
        window.clearTimeout(debounceTimerRef.current);
        debounceTimerRef.current = null;
      }

      const effectiveFilter = overrideFilter ?? filter;
      const mode = filterToMode(effectiveFilter);
      const dedupeKey = `${normalizeQueryKey(term)}|${mode}`;

      if (options?.recordHistory !== false) {
        onRecordSearch(term);
      }

      // Prevent redundant duplicate search if identical query+mode already completed cleanly and not forcing refresh
      if (
        !options?.forceRefresh &&
        lastCompletedKeyRef.current === dedupeKey &&
        isUsingLiveApiResults &&
        liveVideos.length > 0 &&
        apiProtection.getCooldownRemainingMs('youtube_music') === 0
      ) {
        return;
      }

      // Respect global provider cooldown across screens before issuing any request
      const cooldownRemaining = apiProtection.getCooldownRemainingMs('youtube_music');
      if (cooldownRemaining > 0) {
        try {
          const cachedFallback = await fetchYouTubeMusicTracksPage(term, mode, 15);
          if (cachedFallback.items.length > 0) {
            setIsUsingLiveApiResults(true);
            setLiveVideos(cachedFallback.items);
            setNextPageToken(null);
            setApiNotice(cachedFallback.notice);
            return;
          }
        } catch {
          // Fall through to friendly cooldown message
        }
        setApiNotice(formatFriendlyCooldownMessage('youtube_music', cooldownRemaining));
        return;
      }

      activeAbortRef.current?.abort();
      const controller = new AbortController();
      activeAbortRef.current = controller;

      setIsSearchingApi(true);
      setApiNotice(null);
      setLastApiQuery(term);
      setLastApiMode(mode);
      setNextPageToken(null);
      loadedPageTokensRef.current.clear();

      try {
        const page = await fetchYouTubeMusicTracksPage(term, mode, 15, {
          signal: controller.signal,
          forceRefresh: options?.forceRefresh,
        });
        if (controller.signal.aborted) return;

        setIsUsingLiveApiResults(true);
        setLiveVideos(page.items);
        setNextPageToken(page.nextPageToken);
        lastCompletedKeyRef.current = dedupeKey;

        if (page.notice) {
          setApiNotice(page.notice);
        } else if (page.items.length === 0) {
          setApiNotice(
            mode === 'playlists'
              ? `No YouTube Music playlists found for "${term}".`
              : `No YouTube Music results found for "${term}".`
          );
        }
      } catch (err) {
        if (controller.signal.aborted || (err instanceof DOMException && err.name === 'AbortError')) {
          return;
        }
        if (err instanceof YouTubeDiscoveryError && err.code === 'MISSING_KEY') {
          setIsUsingLiveApiResults(false);
          setLiveVideos(CURATED_YOUTUBE_DISCOVERY);
          setApiNotice(
            'Live YouTube Music search is paused because VITE_YOUTUBE_API_KEY is empty in .env. Add your YouTube Data API v3 key and restart the server.'
          );
        } else if (err instanceof YouTubeDiscoveryError && err.code === 'QUOTA_OR_BLOCKED') {
          setApiNotice(err.message);
        } else {
          const msg = err instanceof Error ? err.message : 'Network error';
          setApiNotice(msg);
        }
      } finally {
        if (activeAbortRef.current === controller) {
          setIsSearchingApi(false);
        }
      }
    },
    [filter, filterToMode, isUsingLiveApiResults, liveVideos.length, onRecordSearch]
  );

  // Smart 900ms debounce while typing (for queries >= 3 chars) with clean cancellation
  useEffect(() => {
    const trimmed = query.trim();
    if (!trimmed || trimmed.length < 3) return;
    if (
      filter !== 'all' &&
      filter !== 'songs' &&
      filter !== 'videos' &&
      filter !== 'playlists'
    ) {
      return;
    }
    const mode = filterToMode(filter);
    const key = `${normalizeQueryKey(trimmed)}|${mode}`;
    if (key === lastCompletedKeyRef.current && isUsingLiveApiResults) return;
    if (apiProtection.getCooldownRemainingMs('youtube_music') > 0) return;

    const timer = window.setTimeout(() => {
      void runSearch(trimmed, filter, { recordHistory: false });
    }, 900);
    debounceTimerRef.current = timer;

    return () => {
      window.clearTimeout(timer);
    };
  }, [query, filter, filterToMode, isUsingLiveApiResults, runSearch]);

  const handleLoadMore = async () => {
    if (!nextPageToken || isSearchingApi || isLoadingMore) return;
    const tokenKey = `${normalizeQueryKey(lastApiQuery)}|${lastApiMode}|${nextPageToken}`;
    if (loadedPageTokensRef.current.has(tokenKey)) return;

    const cooldownRemaining = apiProtection.getCooldownRemainingMs('youtube_music');
    if (cooldownRemaining > 0) {
      setApiNotice(formatFriendlyCooldownMessage('youtube_music', cooldownRemaining));
      return;
    }

    loadedPageTokensRef.current.add(tokenKey);
    setIsLoadingMore(true);

    try {
      const page = await fetchYouTubeMusicTracksPage(lastApiQuery, lastApiMode, 15, {
        pageToken: nextPageToken,
      });
      setLiveVideos((prev) => {
        const seen = new Set(prev.map((item) => item.id));
        const added = page.items.filter((item) => !seen.has(item.id));
        return [...prev, ...added];
      });
      setNextPageToken(page.nextPageToken);
      if (page.notice) setApiNotice(page.notice);
    } catch (err) {
      loadedPageTokensRef.current.delete(tokenKey);
      const msg = err instanceof Error ? err.message : 'Unable to load more results right now.';
      setApiNotice(msg);
    } finally {
      setIsLoadingMore(false);
    }
  };

  const handleFilterClick = (nextFilter: SearchFilter) => {
    setFilter(nextFilter);
    const nextMode = filterToMode(nextFilter);
    if (
      normalizedQuery &&
      (nextFilter === 'songs' ||
        nextFilter === 'videos' ||
        nextFilter === 'playlists' ||
        nextFilter === 'all') &&
      (nextMode !== lastApiMode || normalizeQueryKey(query) !== normalizeQueryKey(lastApiQuery))
    ) {
      void runSearch(query, nextFilter, { recordHistory: false });
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    void runSearch(query, filter, { recordHistory: true });
  };

  const showYouTubeSection =
    filter === 'all' || filter === 'songs' || filter === 'videos' || filter === 'playlists';

  const youtubeHeading =
    filter === 'songs'
      ? 'YouTube Music · Songs'
      : filter === 'videos'
      ? 'YouTube Music · Music Videos'
      : filter === 'playlists'
      ? 'YouTube Music · Playlists'
      : 'YouTube Music';

  return (
    <div className="space-y-7 pb-40">
      <header className="pt-2 space-y-1">
        <div className="flex items-center gap-2.5">
          <h1 className="font-display text-2xl sm:text-3xl font-semibold tracking-tight text-white">
            Search & YouTube Music
          </h1>
        </div>
        <p className="text-sm text-zinc-400">
          Search local library tracks and official YouTube Music songs, videos, and playlists
        </p>
      </header>

      {/* Large Search Field */}
      <form onSubmit={handleSubmit} className="relative">
        <Search className="w-5 h-5 text-zinc-400 absolute left-4 top-1/2 -translate-y-1/2 pointer-events-none" />
        <input
          type="search"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          aria-label="Search music, artists, albums, playlists, and videos"
          placeholder="Search songs, artists, albums, or YouTube Music..."
          className="w-full min-h-[52px] pl-12 pr-24 rounded-2xl bg-white/[0.06] border border-white/12 text-base text-white placeholder:text-zinc-500 focus:outline-none focus:border-white/35"
        />
        {query && (
          <button
            type="button"
            onClick={() => {
              setQuery('');
              setIsUsingLiveApiResults(false);
              setLiveVideos(CURATED_YOUTUBE_DISCOVERY);
              setApiNotice(null);
            }}
            aria-label="Clear search query"
            className="absolute right-20 top-1/2 -translate-y-1/2 min-h-[36px] min-w-[36px] flex items-center justify-center rounded-full text-zinc-400 hover:text-white"
          >
            <X className="w-4 h-4" />
          </button>
        )}
        <button
          type="submit"
          className={`absolute right-2 top-1/2 -translate-y-1/2 min-h-[38px] px-4 rounded-xl text-xs font-semibold ${accent.bg}`}
        >
          Search
        </button>
      </form>

      {/* Filter Segmented Control */}
      <div role="tablist" aria-label="Search filters" className="flex items-center gap-1.5 overflow-x-auto pb-1">
        {FILTERS.map((f) => {
          const active = filter === f.id;
          return (
            <button
              key={f.id}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => handleFilterClick(f.id)}
              className={`min-h-[40px] px-4 py-2 rounded-xl text-xs font-medium transition-colors whitespace-nowrap shrink-0 ${
                active
                  ? 'bg-white text-black'
                  : 'bg-white/[0.05] text-zinc-300 hover:bg-white/10 hover:text-white'
              }`}
            >
              {f.label}
            </button>
          );
        })}
      </div>

      {/* Recent Searches & Trending Searches */}
      {!normalizedQuery && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
          <section className="rounded-2xl border border-white/8 p-5 space-y-3" style={glass}>
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-zinc-200">Recent Searches</h2>
              {searchHistory.length > 0 && (
                <button
                  type="button"
                  onClick={onClearSearchHistory}
                  className="text-xs text-zinc-400 hover:text-white inline-flex items-center gap-1"
                >
                  <Trash2 className="w-3.5 h-3.5" />
                  <span>Clear</span>
                </button>
              )}
            </div>
            {searchHistory.length === 0 ? (
              <p className="text-xs text-zinc-500">Your recent searches will appear here.</p>
            ) : (
              <div className="flex flex-wrap gap-2">
                {searchHistory.map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => void runSearch(item.query)}
                    className="min-h-[36px] inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-white/[0.06] hover:bg-white/12 text-xs text-zinc-200"
                  >
                    <Clock className="w-3.5 h-3.5 text-zinc-400" />
                    <span>{item.query}</span>
                  </button>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-2xl border border-white/8 p-5 space-y-3" style={glass}>
            <h2 className="text-sm font-semibold text-zinc-200">Trending Searches</h2>
            <div className="flex flex-wrap gap-2">
              {TRENDING_SEARCHES.map((term) => (
                <button
                  key={term}
                  type="button"
                  onClick={() => void runSearch(term)}
                  className="min-h-[36px] px-3 py-1.5 rounded-xl bg-white/[0.06] hover:bg-white/12 text-xs text-zinc-200"
                >
                  {term}
                </button>
              ))}
            </div>
          </section>
        </div>
      )}

      {(apiNotice || ytHealth.cooldownRemainingMs > 0) && (
        <div
          role="status"
          className="rounded-2xl border border-amber-400/20 bg-amber-500/10 px-4 py-3 text-xs sm:text-sm text-amber-100 flex flex-wrap items-center justify-between gap-3"
          style={glass}
        >
          <span>
            {ytHealth.cooldownRemainingMs > 0
              ? formatFriendlyCooldownMessage('youtube_music', ytHealth.cooldownRemainingMs)
              : apiNotice}
          </span>
          {normalizedQuery && (
            <a
              href={`https://music.youtube.com/search?q=${encodeURIComponent(query.trim())}`}
              target="_blank"
              rel="noopener noreferrer"
              className="text-xs font-semibold text-white underline underline-offset-4 hover:text-zinc-300 shrink-0"
            >
              Search "{query.trim()}" on YouTube Music
            </a>
          )}
        </div>
      )}

      {/* YouTube Music Discovery (Prioritized when online results are active or on Videos/Playlists) */}
      {showYouTubeSection && (
        <section aria-label="YouTube Music" className="space-y-3">
          <div className="flex items-center justify-between gap-2 flex-wrap">
            <div className="flex items-center gap-2.5">
              <div className="w-7 h-7 rounded-full bg-red-500/20 border border-red-400/35 flex items-center justify-center shrink-0">
                <Disc3 className="w-4 h-4 text-red-400" />
              </div>
              <div>
                <h2 className="font-display text-lg font-semibold text-white">{youtubeHeading}</h2>
                <p className="text-xs text-zinc-400">
                  Official YouTube Music tracks &amp; audiovisual player · No stream extraction
                </p>
              </div>
            </div>
            <div className="flex items-center gap-3">
              {isSearchingApi && <span className="text-xs text-zinc-400">Searching YouTube Music...</span>}
              {normalizedQuery && (
                <a
                  href={`https://music.youtube.com/search?q=${encodeURIComponent(query.trim())}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 text-xs font-medium text-zinc-300 hover:text-white"
                >
                  <span>Open in YouTube Music</span>
                  <ExternalLink className="w-3.5 h-3.5" />
                </a>
              )}
            </div>
          </div>

          {matchingVideos.length === 0 ? (
            <p className="text-sm text-zinc-400">No YouTube Music results match "{query}".</p>
          ) : (
            <div className="space-y-3">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
                {matchingVideos.map((video) => {
                  const isActive = currentSongId === video.id;
                  return (
                    <div
                      key={video.id}
                      className={`flex items-center gap-2 p-2.5 rounded-2xl border transition-colors ${
                        isActive
                          ? `${accent.border} bg-white/[0.08]`
                          : 'border-white/8 hover:bg-white/[0.06]'
                      }`}
                      style={glass}
                    >
                      <button
                        type="button"
                        onClick={() => onPlayYouTubeResult(video, matchingVideos)}
                        aria-label={`Play ${video.title} by ${video.channelTitle}`}
                        className="flex items-center gap-3.5 flex-1 min-w-0 text-left group rounded-xl p-0.5"
                      >
                        <div className="relative w-16 h-16 sm:w-18 sm:h-18 rounded-xl overflow-hidden border border-white/10 shrink-0 bg-zinc-900">
                          <img
                            src={video.thumbnail}
                            alt={video.title}
                            referrerPolicy="no-referrer"
                            className="w-full h-full object-cover"
                          />
                          <div className="absolute inset-0 bg-black/35 group-hover:bg-black/50 flex items-center justify-center transition-colors">
                            {isActive ? (
                              <Volume2 className={`w-5 h-5 ${accent.text}`} />
                            ) : video.category === 'Playlist' ? (
                              <ListMusic className="w-5 h-5 text-white" />
                            ) : video.category === 'Song' ? (
                              <Play className="w-5 h-5 text-white fill-current" />
                            ) : (
                              <Video className="w-5 h-5 text-white" />
                            )}
                          </div>
                        </div>
                        <div className="min-w-0 flex-1 space-y-1">
                          <p
                            className={`text-sm font-medium line-clamp-2 ${
                              isActive ? accent.text : 'text-white'
                            }`}
                          >
                            {video.title}
                          </p>
                          <p className="text-xs text-zinc-400 truncate">
                            {video.channelTitle} · {video.category} · {video.durationLabel}
                          </p>
                        </div>
                      </button>
                      <a
                        href={getYouTubeMusicExternalUrl(video)}
                        target="_blank"
                        rel="noopener noreferrer"
                        aria-label={`Open ${video.title} on YouTube Music`}
                        className="min-h-[38px] min-w-[38px] flex items-center justify-center rounded-xl text-zinc-400 hover:text-white hover:bg-white/10 shrink-0"
                      >
                        <ExternalLink className="w-4 h-4" />
                      </a>
                    </div>
                  );
                })}
              </div>
              {isUsingLiveApiResults && nextPageToken && ytHealth.cooldownRemainingMs === 0 && (
                <div className="flex justify-center pt-1">
                  <button
                    type="button"
                    disabled={isLoadingMore || isSearchingApi}
                    onClick={() => void handleLoadMore()}
                    className="min-h-[40px] px-5 rounded-full border border-white/12 bg-white/[0.06] hover:bg-white/12 disabled:opacity-50 text-xs font-medium text-zinc-200 transition-colors"
                  >
                    {isLoadingMore ? 'Loading more...' : 'Load More Results'}
                  </button>
                </div>
              )}
            </div>
          )}
        </section>
      )}

      {/* Local Song Results (shown only once user has imported local tracks) */}
      {songs.length > 0 &&
        (filter === 'all' || filter === 'songs') &&
        (matchingSongs.length > 0 || !isUsingLiveApiResults) && (
          <section className="space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-semibold text-white">Local Library Songs</h2>
              <span className="text-xs font-mono tabular-nums text-zinc-500">
                {matchingSongs.length} results
              </span>
            </div>
            {matchingSongs.length === 0 ? (
              <p className="text-sm text-zinc-400">No local library songs match "{query}".</p>
            ) : (
              <div className="divide-y divide-white/8 rounded-2xl border border-white/8 overflow-hidden" style={glass}>
                {matchingSongs.map((song) => (
                  <button
                    key={song.id}
                    type="button"
                    onClick={() => onPlaySong(song, matchingSongs)}
                    className="w-full flex items-center justify-between gap-3 px-4 py-3 text-left hover:bg-white/[0.04]"
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      <img
                        src={song.artwork}
                        alt={song.album}
                        referrerPolicy="no-referrer"
                        className="w-11 h-11 rounded-lg object-cover border border-white/10 shrink-0"
                      />
                      <div className="min-w-0">
                        <p className="text-sm font-medium text-white truncate">{song.title}</p>
                        <p className="text-xs text-zinc-400 truncate">
                          {song.artist} · {song.album} · {song.format}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center gap-3 shrink-0">
                      <span className="text-xs font-mono tabular-nums text-zinc-500">
                        {formatDuration(song.duration)}
                      </span>
                      <Play className="w-4 h-4 text-zinc-300" />
                    </div>
                  </button>
                ))}
              </div>
            )}
          </section>
        )}

      {/* Artists */}
      {(filter === 'all' || filter === 'artists') && matchingArtists.length > 0 && (
        <section className="space-y-3">
          <h2 className="font-display text-lg font-semibold text-white">Local Artists</h2>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {matchingArtists.map(([artist, tracks]) => (
              <button
                key={artist}
                type="button"
                onClick={() => onPlaySong(tracks[0], tracks)}
                className="flex items-center gap-3 p-3.5 rounded-2xl border border-white/8 text-left hover:bg-white/[0.06]"
                style={glass}
              >
                <img
                  src={tracks[0].artwork}
                  alt={artist}
                  referrerPolicy="no-referrer"
                  className="w-11 h-11 rounded-full object-cover border border-white/15 shrink-0"
                />
                <div className="min-w-0">
                  <p className="text-sm font-medium text-white truncate">{artist}</p>
                  <p className="text-xs text-zinc-400">{tracks.length} songs</p>
                </div>
              </button>
            ))}
          </div>
        </section>
      )}

      {/* Albums */}
      {(filter === 'all' || filter === 'albums') && matchingAlbums.length > 0 && (
        <section className="space-y-3">
          <h2 className="font-display text-lg font-semibold text-white">Local Albums</h2>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
            {matchingAlbums.map(([album, tracks]) => (
              <button
                key={album}
                type="button"
                onClick={() => onPlaySong(tracks[0], tracks)}
                className="p-3 rounded-2xl border border-white/8 text-left hover:bg-white/[0.06]"
                style={glass}
              >
                <img
                  src={tracks[0].artwork}
                  alt={album}
                  referrerPolicy="no-referrer"
                  className="w-full aspect-square rounded-xl object-cover border border-white/10 mb-2.5"
                />
                <p className="text-sm font-medium text-white truncate">{album}</p>
                <p className="text-xs text-zinc-400 truncate">{tracks[0].artist}</p>
              </button>
            ))}
          </div>
        </section>
      )}

      {/* Playlists */}
      {(filter === 'all' || filter === 'playlists') && matchingPlaylists.length > 0 && (
        <section className="space-y-3">
          <h2 className="font-display text-lg font-semibold text-white">Library Playlists</h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {matchingPlaylists.map((pl) => (
              <button
                key={pl.id}
                type="button"
                onClick={() => onOpenPlaylist(pl)}
                className="flex items-center gap-3.5 p-3.5 rounded-2xl border border-white/8 text-left hover:bg-white/[0.06]"
                style={glass}
              >
                {pl.artwork && (
                  <img
                    src={pl.artwork}
                    alt={pl.name}
                    referrerPolicy="no-referrer"
                    className="w-12 h-12 rounded-xl object-cover border border-white/10 shrink-0"
                  />
                )}
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-white truncate">{pl.name}</p>
                  <p className="text-xs text-zinc-400">{pl.songIds.length} tracks</p>
                </div>
              </button>
            ))}
          </div>
        </section>
      )}

    </div>
  );
};
