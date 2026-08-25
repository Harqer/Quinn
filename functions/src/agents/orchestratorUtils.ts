import { lyriaProAgent } from "./lyriaProAgent";
import { lyriaRealTimeAgent } from "./lyriaRealTimeAgent";
import { imageGenAgent } from "./imageGenAgent";
import { omniFlashAgent } from "./omniFlashAgent";
import { concertAgent, triviaAgent } from "./miscAgents";
import { audiobookAgent } from "./audiobookAgent";
import { podcastAgent } from "./podcastAgent";

export const executeToolLogic = async (
  name: string,
  args: any,
  config: { apiKey: string; rapidApiKey: string; listenNotesApiKey: string; uid: string }
) => {
  const { apiKey, rapidApiKey, listenNotesApiKey, uid } = config;

  switch (name) {
    case "generate_full_track":
      return await lyriaProAgent({ prompt: args.prompt }, { context: { apiKey, uid } });
    case "jam_live":
    case "start_realtime_tweak":
    case "tweak_instrumentation":
      return await lyriaRealTimeAgent({
        prompt: args.prompt,
        sourceTrackId: args.sourceTrackId || args.trackId,
        sourcePrompt: args.sourcePrompt,
        bpm: args.bpm,
      }, { context: { apiKey, uid } });
    case "generate_cover_image":
      return await imageGenAgent({ prompt: args.prompt, trackId: args.trackId }, { context: { apiKey, uid } });
    case "generate_music_video":
      return await omniFlashAgent({ prompt: args.prompt, audioUrl: args.audioUrl }, { context: { apiKey, uid } });
    case "search_concerts":
      return await concertAgent({ query: args.query }, { context: { rapidApiKey } });
    case "validate_trivia_guess":
      return await triviaAgent({ guess: args.guess, answer: args.answer });
    case "search_audiobooks":
      return await audiobookAgent({ query: args.query }, { context: { apiKey, uid } });
    case "generate_audiobook":
      return await audiobookAgent({ text: args.text }, { context: { apiKey, uid } });
    case "search_podcasts":
      return await podcastAgent({ query: args.query }, { context: { apiKey, listenNotesApiKey, uid } });
    case "generate_podcast":
      return await podcastAgent({ topic: args.topic }, { context: { apiKey, listenNotesApiKey, uid } });
    default:
      throw new Error(`Unknown tool name: ${name}`);
  }
};
