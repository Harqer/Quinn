// Auth is handled by the Supabase client session — no Firebase auth import needed here
import { getUserTracks, getCategories, getPlaylists, getAlbums, getPodcasts, getAudiobooks, addTrackToPlaylist, createTrack, createPlaylist, getPlaylistTracks, getCategoryTracks, searchTracks, getAlbumTracks } from "../../lib/dataconnect/esm/index.esm.js";
import { supabase } from '../lib/supabase';

export interface Track {
  id: string;
  title: string;
  artist?: string;
  albumArtUrl?: string;
  audioUrl?: string;
  videoUrl?: string;
  prompt?: string;
  createdAt?: string;
  duration?: number;
}

export interface Category {
  id: string;
  title: string;
  imageUrl?: string;
  type: string;
}

export interface Album {
  id: string;
  title: string;
  artist: string;
  imageUrl?: string;
  releaseYear?: number;
}

export interface Playlist {
  id: string;
  name: string;
  creator: string;
  coverUrl?: string;
}

class MusicService {
  async getDiscoverTracks(): Promise<Track[]> {
    const { data, error } = await supabase
      .from('Track')
      .select('id,title,audioUrl,coverUrl,createdAt')
      .eq('visibility', 'public')
      .order('createdAt', { ascending: false })
      .limit(50);

    if (error) {
      throw new Error(`Failed to load public tracks from Supabase: ${error.message}`);
    }

    return (data ?? []).map((t: any) => ({
      id: t.id,
      title: t.title,
      albumArtUrl: t.coverUrl || undefined,
      audioUrl: t.audioUrl || undefined,
      createdAt: t.createdAt
    }));
  }

  async getLibraryTracks(): Promise<Track[]> {
    const res = await getUserTracks();
    return res.data.tracks.map((t: any) => ({
      id: t.id,
      title: t.title,
      artist: t.album?.primaryArtist?.name || 'Mave',
      albumArtUrl: t.coverUrl || undefined,
      audioUrl: t.audioUrl || undefined,
      videoUrl: t.videoUrl || undefined,
      createdAt: t.createdAt
    }));
  }

  async saveGeneratedTrack(input: { title: string; audioUrl: string; prompt?: string; coverUrl?: string; durationMs?: number }): Promise<Track> {
    if (!input.audioUrl) throw new Error('A playable audio URL is required to save a track');
    const result = await createTrack({
      title: input.title || 'Untitled Track',
      audioUrl: input.audioUrl,
      coverUrl: input.coverUrl || null,
      durationMs: input.durationMs || null,
      prompt: input.prompt || null,
      albumId: null,
      isCommunity: false,
    });
    return {
      id: result.data.track_insert.id,
      title: input.title || 'Untitled Track',
      artist: 'Mave',
      audioUrl: input.audioUrl,
      albumArtUrl: input.coverUrl,
      prompt: input.prompt,
    };
  }

  async search(query: string): Promise<Track[]> {
    const response = await searchTracks({ query: query });
    return response.data.tracks.map((t: any) => ({
      id: t.id,
      title: t.title,
      artist: t.album.primaryArtist.name,
      albumArtUrl: t.coverUrl || undefined,
      audioUrl: t.audioUrl,
      createdAt: t.createdAt
    }));
  }

  async getCategories(): Promise<Category[]> {
    const res = await getCategories();
    return res.data.categories.map((c: any) => ({
      id: c.id,
      title: c.name,
      imageUrl: c.imageUrl || undefined,
      type: c.type
    }));
  }

  async getAlbumTracks(albumId: string, albumName: string): Promise<Track[]> {
    const response = await getAlbumTracks({ albumId: albumId });
    return response.data.tracks.map((t: any) => ({
      id: t.id,
      title: t.title,
      artist: t.album.primaryArtist.name,
      albumArtUrl: t.coverUrl || undefined,
      audioUrl: t.audioUrl,
      createdAt: t.createdAt
    }));
  }

  async getPlaylists(): Promise<Playlist[]> {
    const res = await getPlaylists();
    return res.data.playlists.map((p: any) => ({
      id: p.id,
      name: p.name,
      creator: p.creatorName || 'Mave Studio',
      coverUrl: p.imageUrl || undefined
    }));
  }

  /**
   * Fetch tracks belonging to a playlist.
   */
  async getPlaylistTracks(playlistId: string): Promise<Track[]> {
    const response = await getPlaylistTracks({ playlistId });
    return response.data.playlistEntries.map((entry: any) => ({
      id: entry.track.id,
      title: entry.track.title,
      artist: entry.track.album.primaryArtist.name,
      albumArtUrl: entry.track.coverUrl || '',
      audioUrl: entry.track.audioUrl,
    }));
  }

  async getCategoryTracks(categoryId: string): Promise<Track[]> {
    const response = await getCategoryTracks({ categoryId });
    return response.data.musicCategories.map((entry: any) => ({
      id: entry.track.id,
      title: entry.track.title,
      artist: entry.track.album.primaryArtist.name,
      albumArtUrl: entry.track.coverUrl || '',
      audioUrl: entry.track.audioUrl,
    }));
  }

  async getLikedTracks(): Promise<Track[]> {
    const { data: { user } } = await supabase.auth.getUser();
    if (!user) return [];

    const { data, error } = await supabase
      .from('LikedTrack')
      .select(`
        id,
        Track (
          id, title, coverUrl, audioUrl, createdAt
        )
      `)
      .eq('user_id', user.id)
      .order('createdAt', { ascending: false })
      .limit(100);

    if (error) {
      throw new Error(`Failed to fetch liked tracks: ${error.message}`);
    }

    return (data ?? []).map((row: any) => ({
      id: row.Track?.id ?? row.id,
      title: row.Track?.title ?? 'Unknown',
      albumArtUrl: row.Track?.coverUrl || undefined,
      audioUrl: row.Track?.audioUrl || undefined,
      createdAt: row.Track?.createdAt,
    }));
  }

  /**
   * Save (like) a track or podcast to the user's library via Supabase.
   * Uses upsert so duplicate likes are idempotent.
   */
  async likeItem(id: string, type: 'track' | 'album' | 'podcast' = 'track'): Promise<void> {
    const { data: { user } } = await supabase.auth.getUser();
    if (!user) throw new Error('Must be signed in to like items');

    const table = type === 'podcast' ? 'BookmarkedTrack' : 'LikedTrack';
    const { error } = await supabase
      .from(table)
      .upsert(
        { user_id: user.id, track_id: id, createdAt: new Date().toISOString() },
        { onConflict: 'user_id,track_id', ignoreDuplicates: true }
      );

    if (error) {
      throw new Error(`Failed to like item: ${error.message}`);
    }
  }
}

export const musicService = new MusicService();
