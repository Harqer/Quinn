import { useCallback } from 'react';
import { MaveMessage } from './types';
import { logger } from "../../lib/logger";
import { getFunctions, httpsCallable } from 'firebase/functions';
import { useMaveAuth } from './useMaveAuth';
import { musicService } from '../../services/MusicService';
import { supabase } from '../../lib/supabase';

export function useMaveTools(
  setMessages: React.Dispatch<React.SetStateAction<MaveMessage[]>>,
  setCoverArtUrl: React.Dispatch<React.SetStateAction<string | null>>,
  setVideoMotionUrl: React.Dispatch<React.SetStateAction<string | null>>
) {
  const { getBaseUrl, getAuthToken } = useMaveAuth();

  const handleToolCall = useCallback(async (toolCall: { name: string; args?: any; id?: string }) => {
    logger.info("Tool Call Received", toolCall);
    const functions = getFunctions();
    const baseUrl = getBaseUrl();
    const authToken = await getAuthToken();
    const headers: Record<string, string> = { 'Content-Type': 'application/json' };
    if (authToken) headers['Authorization'] = `Bearer ${authToken}`;

    try {
      switch (toolCall.name) {
        case 'generate_full_track': {
          const responseId = Date.now().toString();
          setMessages(prev => [{ id: responseId, text: 'Generating full track...', sender: 'mave' as const }, ...prev].slice(0, 15));

          const executeTool = httpsCallable(functions, 'executeTool');
          const res = await executeTool({ name: 'generate_full_track', args: { prompt: toolCall.args?.prompt } });
          const data = res.data as any;

          if (data.result === 'success' && data.audioUrl) {
            setMessages(prev => prev.map(m => m.id === responseId ? {
              ...m,
              text: 'Here is your track!\n\n' + (data.lyrics || ''),
              audioUrl: data.audioUrl,
              trackId: data.trackId,
              sourcePrompt: data.sourcePrompt || toolCall.args?.prompt,
              title: toolCall.args?.prompt,
              type: 'track'
            } : m));
            const audio = new Audio(data.audioUrl);
            audio.play().catch(e => logger.error('Autoplay failed', e));
          } else {
            setMessages(prev => prev.map(m => m.id === responseId ? { ...m, text: `Error: Track generation failed` } : m));
          }
          break;
        }

        case 'tweak_instrumentation': {
          const responseId = Date.now().toString();
          setMessages(prev => [{ id: responseId, text: 'Starting realtime Lyria session...', sender: 'mave' as const }, ...prev].slice(0, 15));
          if (!authToken) throw new Error('Authentication required for realtime music');
          if (!toolCall.args?.sourceTrackId || !toolCall.args?.sourcePrompt) {
            throw new Error('The active track context is required before applying a realtime tweak');
          }

          const executeTool = httpsCallable(functions, 'executeTool');
          const result = await executeTool({
            name: 'start_realtime_tweak',
            args: {
              sourceTrackId: toolCall.args.sourceTrackId,
              sourcePrompt: toolCall.args.sourcePrompt,
              prompt: toolCall.args.prompt,
              bpm: toolCall.args.bpm,
            },
          });
          const session = result.data as any;
          const websocketUrl = session.websocketUrl as string;
          const ws = new WebSocket(`${websocketUrl}?token=${encodeURIComponent(authToken)}`);
          const audioContext = new AudioContext();
          let nextAudioTime = audioContext.currentTime;

          await new Promise<void>((resolve, reject) => {
            const stopTimer = window.setTimeout(() => ws.send(JSON.stringify({ type: 'stop' })), 30_000);
            ws.onopen = () => ws.send(JSON.stringify({
              type: 'start',
              sourceTrackId: session.sourceTrackId,
              sourcePrompt: session.sourcePrompt,
              prompt: toolCall.args.prompt,
              bpm: toolCall.args.bpm,
            }));
            ws.onmessage = async event => {
              const message = JSON.parse(event.data);
              if (message.type === 'ready') {
                setMessages(prev => prev.map(m => m.id === responseId ? { ...m, text: 'Streaming realtime variation...' } : m));
              } else if (message.type === 'audio') {
                const raw = atob(message.data);
                const bytes = Uint8Array.from(raw, c => c.charCodeAt(0));
                const pcm = new Int16Array(bytes.buffer, bytes.byteOffset, Math.floor(bytes.byteLength / 2));
                const buffer = audioContext.createBuffer(2, Math.floor(pcm.length / 2), 44_100);
                const left = buffer.getChannelData(0);
                const right = buffer.getChannelData(1);
                for (let i = 0; i < left.length; i++) {
                  left[i] = pcm[i * 2] / 32_768;
                  right[i] = pcm[i * 2 + 1] / 32_768;
                }
                const source = audioContext.createBufferSource();
                source.buffer = buffer;
                source.connect(audioContext.destination);
                nextAudioTime = Math.max(nextAudioTime, audioContext.currentTime);
                source.start(nextAudioTime);
                nextAudioTime += buffer.duration;
              } else if (message.type === 'complete') {
                window.clearTimeout(stopTimer);
                const saved = await musicService.saveGeneratedTrack({ title: 'Realtime Variation', audioUrl: message.audioUrl, prompt: session.sourcePrompt });
                setMessages(prev => prev.map(m => m.id === responseId ? { ...m, text: 'Realtime variation ready.', audioUrl: message.audioUrl, trackId: saved.id, sourcePrompt: session.sourcePrompt, type: 'track' } : m));
                new Audio(message.audioUrl).play().catch(e => logger.error('Autoplay failed', e));
                ws.close();
                audioContext.close().catch(() => undefined);
                resolve();
              } else if (message.type === 'error') {
                window.clearTimeout(stopTimer);
                reject(new Error(message.message || 'Realtime session failed'));
              }
            };
            ws.onerror = () => reject(new Error('Realtime WebSocket connection failed'));
          });
          break;
        }

        case 'generate_cover_art': {
          const generateVisualMedia = httpsCallable(functions, 'generateVisualMedia');
          const res = await generateVisualMedia({
            preset: toolCall.args?.prompt,
            intent: 'cover_art',
          });
          const data = res.data as any;
          if (data.url) {
            setCoverArtUrl(data.url);
            setMessages(prev => [{ id: Date.now().toString(), text: 'Cover art updated!', sender: 'mave' as const, coverUrl: data.url, type: 'cover_art' }, ...prev].slice(0, 15));
          } else {
            throw new Error('Cover art generation failed');
          }
          break;
        }

        case 'generate_video': {
          const responseId = Date.now().toString();
          setMessages(prev => [{ id: responseId, text: 'Generating your music video...', sender: 'mave' as const }, ...prev].slice(0, 15));
          const { data, error } = await supabase.functions.invoke('generate-video', {
            body: { prompt: toolCall.args?.prompt },
            headers: authToken ? { Authorization: `Bearer ${authToken}` } : undefined
          });
          
          if (error || !data?.url) {
            throw new Error(data?.error || error?.message || 'Video generation failed');
          }
          
          setVideoMotionUrl(data.url);
          setMessages(prev => prev.map(m => m.id === responseId ? { ...m, text: 'Your music video is ready!', videoUrl: data.url, type: 'video' } : m));
          break;
        }

        default:
          logger.warn('Unknown tool call', toolCall.name);
      }
    } catch (err: any) {
      logger.error('Failed to execute tool', err);
      setMessages(prev => [{ id: Date.now().toString(), text: `Error: Tool execution failed: ${err?.message || 'Unknown error'}`, sender: 'mave' as const }, ...prev].slice(0, 15));
    }
  }, [setMessages, setCoverArtUrl, setVideoMotionUrl]);

  return { handleToolCall };
}
