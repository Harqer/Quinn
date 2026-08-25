import { z } from "genkit";
import { ai } from "./genkit";
import { requireText } from "../storage";
import { defineString } from "firebase-functions/params";

const LYRIA_REALTIME_WS_URL = defineString("LYRIA_REALTIME_WS_URL");

/**
 * Starts a Lyria RealTime WebSocket session. Lyria RealTime steers a live
 * session from musical prompts; it does not accept a completed Lyria 3 WAV
 * as audio-to-audio input. The source prompt is required for musical context.
 */
export const lyriaRealTimeAgent = ai.defineTool(
  {
    name: "start_realtime_tweak",
    description: "Start a true streaming Lyria RealTime session to create a live variant of an existing full song, then apply a musical tweak over WebSocket.",
    inputSchema: z.object({
      sourceTrackId: z.string().describe("The existing full-song track ID."),
      sourcePrompt: z.string().describe("The original Lyria 3 prompt/arrangement context."),
      prompt: z.string().describe("The musical change to steer in real time."),
      bpm: z.number().int().min(40).max(240).optional().describe("Optional target BPM."),
    }),
    outputSchema: z.object({
      result: z.string(),
      websocketUrl: z.string(),
      sourceTrackId: z.string(),
      sourcePrompt: z.string(),
    }),
  },
  async (input) => {
    const sourceTrackId = requireText(input.sourceTrackId, "sourceTrackId", 256);
    const sourcePrompt = requireText(input.sourcePrompt, "sourcePrompt");
    requireText(input.prompt, "prompt");
    const websocketUrl = LYRIA_REALTIME_WS_URL.value();
    if (!websocketUrl) throw new Error("Lyria RealTime service is not configured");

    return { result: "ready", websocketUrl, sourceTrackId, sourcePrompt };
  },
);
