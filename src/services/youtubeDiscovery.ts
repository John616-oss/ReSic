import { CURATED_YOUTUBE_DISCOVERY } from '../data/catalog';
import type { OnlineVideoResult, SearchHistoryItem, Song } from '../types/music';
import {
  buildYouTubeMusicQuery,
  decodeHtmlEntities,
  deriveRecommendationSeeds,
  filterRecommendationResults,
  normalizeYouTubeMusicArtist,
  parseIso8601Duration,
  rankYouTubeMusicResults,
} from '../utils/youtubeMusic';

export type YouTubeSearchMode = 'all' | 'songs' | 'videos' | 'playlists';

interface SearchApiItem {
  id?: { videoId?: string; playlistId?: string };
  snippet?: {
    title?: string;
    channelTitle?: string;
    publishedAt?: string;
    description?: string;
    thumbnails?: { high?: { url?: string }; medium?: { url?: string } };
  };
}

interface VideoDetailsItem {
  id?: string;
  snippet?: {
    title?: string;
    channelTitle?: string;
    description?: string;
    publishedAt?: string;
  };
  contentDetails?: {
    duration?: string;
  };
}

export class YouTubeDiscoveryError extends Error {
  code: 'MISSING_KEY' | 'OFFLINE' | 'QUOTA_OR_BLOCKED' | 'API_ERROR';

  constructor(
    code: 'MISSING_KEY' | 'OFFLINE' | 'QUOTA_OR_BLOCKED' | 'API_ERROR',
    message: string
  ) {
    super(message);
    this.code = code;
  }
}

export function getConfiguredYouTubeApiKey(): string {
  return ((import.meta.env.VITE_YOUTUBE_API_KEY as string | undefined) ?? '').trim();
}

export async function fetchYouTubeMusicTracks(
  rawTerm: string,
  mode: YouTubeSearchMode = 'all',
  maxResults = 15
): Promise<OnlineVideoResult[]> {
  const apiKey = getConfiguredYouTubeApiKey();
  if (!apiKey) {
    throw new YouTubeDiscoveryError(
      'MISSING_KEY',
      'Live YouTube Music search is paused because VITE_YOUTUBE_API_KEY is empty in .env.'
    );
  }

  if (typeof navigator !== 'undefined' && navigator.onLine === false) {
    throw new YouTubeDiscoveryError(
      'OFFLINE',
      'You appear to be offline — connect to load fresh online picks.'
    );
  }

  const term = rawTerm.trim();
  const searchUrl = new URL('https://www.googleapis.com/youtube/v3/search');
  searchUrl.searchParams.set('part', 'snippet');
  searchUrl.searchParams.set('maxResults', String(maxResults));
  searchUrl.searchParams.set('q', buildYouTubeMusicQuery(term, mode));
  searchUrl.searchParams.set('key', apiKey);

  if (mode === 'playlists') {
    searchUrl.searchParams.set('type', 'playlist');
  } else {
    searchUrl.searchParams.set('type', 'video');
    searchUrl.searchParams.set('videoCategoryId', '10');
  }

  let res: Response;
  try {
    res = await fetch(searchUrl.toString());
  } catch {
    throw new YouTubeDiscoveryError(
      'OFFLINE',
      'Unable to reach YouTube Music — check your connection and retry.'
    );
  }

  if (!res.ok) {
    let detail = `HTTP ${res.status}`;
    try {
      const errJson = (await res.json()) as { error?: { message?: string } };
      if (errJson.error?.message) {
        detail = errJson.error.message;
      }
    } catch {
      // ignore parse errors
    }
    const isQuota = res.status === 403 || res.status === 429 || /quota/i.test(detail);
    throw new YouTubeDiscoveryError(
      isQuota ? 'QUOTA_OR_BLOCKED' : 'API_ERROR',
      isQuota ? 'YouTube Data API quota reached — showing cached picks if available.' : detail
    );
  }

  const data = (await res.json()) as { items?: SearchApiItem[] };
  const rawItems = data.items ?? [];

  if (mode === 'playlists') {
    return rawItems
      .filter((it) => Boolean(it.id?.playlistId))
      .map((it) => {
        const pid = it.id!.playlistId!;
        const { artist } = normalizeYouTubeMusicArtist(
          it.snippet?.channelTitle ?? 'YouTube Music'
        );
        return {
          id: `yt-pl-${pid}`,
          videoId: pid,
          playlistId: pid,
          title: decodeHtmlEntities(it.snippet?.title ?? 'YouTube Music Playlist'),
          channelTitle: artist,
          thumbnail:
            it.snippet?.thumbnails?.high?.url ??
            it.snippet?.thumbnails?.medium?.url ??
            CURATED_YOUTUBE_DISCOVERY[1].thumbnail,
          publishedAt: it.snippet?.publishedAt?.slice(0, 10) ?? 'YouTube Music',
          durationLabel: 'Playlist',
          category: 'Playlist' as const,
          isYouTubeMusicTrack: true,
          description: decodeHtmlEntities(it.snippet?.description ?? ''),
        };
      });
  }

  const videoItems = rawItems.filter((it) => Boolean(it.id?.videoId));
  const videoIds = videoItems.map((it) => it.id!.videoId!);

  const detailsMap = new Map<string, VideoDetailsItem>();
  if (videoIds.length > 0) {
    try {
      const detailsUrl = new URL('https://www.googleapis.com/youtube/v3/videos');
      detailsUrl.searchParams.set('part', 'contentDetails,snippet');
      detailsUrl.searchParams.set('id', videoIds.join(','));
      detailsUrl.searchParams.set('key', apiKey);
      const detailsRes = await fetch(detailsUrl.toString());
      if (detailsRes.ok) {
        const detailsJson = (await detailsRes.json()) as { items?: VideoDetailsItem[] };
        for (const d of detailsJson.items ?? []) {
          if (d.id) detailsMap.set(d.id, d);
        }
      }
    } catch {
      // Graceful fallback to search snippet metadata
    }
  }

  const mapped: OnlineVideoResult[] = videoItems.map((it) => {
    const vid = it.id!.videoId!;
    const detail = detailsMap.get(vid);
    const rawChannel =
      detail?.snippet?.channelTitle ?? it.snippet?.channelTitle ?? 'YouTube Music';
    const { artist, isTopicTrack } = normalizeYouTubeMusicArtist(rawChannel);
    const title = decodeHtmlEntities(
      detail?.snippet?.title ?? it.snippet?.title ?? 'Untitled Track'
    );
    const description = decodeHtmlEntities(
      detail?.snippet?.description ?? it.snippet?.description ?? ''
    );
    const durationFormatted = parseIso8601Duration(detail?.contentDetails?.duration);
    const lowerDesc = description.toLowerCase();
    const lowerTitle = title.toLowerCase();
    const looksLikeSong =
      isTopicTrack ||
      lowerDesc.includes('provided to youtube by') ||
      lowerDesc.includes('auto-generated by youtube') ||
      lowerTitle.includes('official audio') ||
      lowerTitle.includes('lyric');

    return {
      id: `yt-api-${vid}`,
      videoId: vid,
      title,
      channelTitle: artist,
      thumbnail:
        it.snippet?.thumbnails?.high?.url ??
        it.snippet?.thumbnails?.medium?.url ??
        CURATED_YOUTUBE_DISCOVERY[0].thumbnail,
      publishedAt: it.snippet?.publishedAt?.slice(0, 10) ?? 'YouTube Music',
      durationLabel: durationFormatted ?? (looksLikeSong ? 'Track' : 'Music Video'),
      category: looksLikeSong ? 'Song' : 'Music Video',
      isYouTubeMusicTrack: looksLikeSong,
      description,
    };
  });

  return rankYouTubeMusicResults(mapped, term);
}

export async function fetchPersonalizedOnlineRecommendations(params: {
  recentSongs: Song[];
  searchHistory: SearchHistoryItem[];
  limit?: number;
}): Promise<{ items: OnlineVideoResult[]; seedKey: string; seedLabel: string }> {
  const { recentSongs, searchHistory, limit = 6 } = params;
  const plan = deriveRecommendationSeeds(recentSongs, searchHistory);

  // Fetch seed queries concurrently (at most 2 queries to preserve YouTube API quota)
  const batches = await Promise.all(
    plan.queries.slice(0, 2).map((q) => fetchYouTubeMusicTracks(q, 'songs', 8))
  );

  // Interleave batches so both seeds appear cleanly near top
  const combined: OnlineVideoResult[] = [];
  const maxLen = Math.max(...batches.map((b) => b.length), 0);
  for (let i = 0; i < maxLen; i += 1) {
    for (const batch of batches) {
      if (batch[i]) combined.push(batch[i]);
    }
  }

  const playedVideoIds = new Set(
    recentSongs
      .map((s) => s.youtubeVideoId)
      .filter((vid): vid is string => Boolean(vid))
  );

  return {
    items: filterRecommendationResults(combined, playedVideoIds, limit),
    seedKey: plan.seedKey,
    seedLabel: plan.label,
  };
}
