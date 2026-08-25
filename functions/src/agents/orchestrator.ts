import { onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions";
import { executeToolLogic } from "./orchestratorUtils";
import { checkGenerationRateLimit } from "../auth";

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");
const RAPID_API_KEY = defineSecret("RAPID_API_KEY");
const LISTEN_NOTES_API_KEY = defineSecret("LISTEN_NOTES_API_KEY");

export type OrchestratorTool =
  | "generate_full_track"
  | "jam_live"
  | "start_realtime_tweak"
  | "tweak_instrumentation"
  | "generate_cover_image"
  | "generate_music_video"
  | "search_concerts"
  | "validate_trivia_guess"
  | "search_audiobooks"
  | "generate_audiobook"
  | "search_podcasts"
  | "generate_podcast";

export const executeTool = onCall(
  {
    secrets: [GEMINI_API_KEY, RAPID_API_KEY, LISTEN_NOTES_API_KEY],
    cors: true,
    enforceAppCheck: true,
    timeoutSeconds: 300,
  },
  async (request) => {
    try {
      if (!request.auth) {
        throw new HttpsError("unauthenticated", "User must be logged in");
      }

      const { name, args } = request.data as { name: OrchestratorTool; args?: Record<string, any> };
      const allowedTools: OrchestratorTool[] = ["generate_full_track", "jam_live", "start_realtime_tweak", "tweak_instrumentation", "generate_cover_image", "generate_music_video", "search_concerts", "validate_trivia_guess", "search_audiobooks", "generate_audiobook", "search_podcasts", "generate_podcast"];
      if (!allowedTools.includes(name)) {
        throw new HttpsError("invalid-argument", "Unknown tool.");
      }
      const uid = request.auth.uid;
      if (["generate_full_track", "jam_live", "start_realtime_tweak", "tweak_instrumentation", "generate_cover_image", "generate_music_video"].includes(name)) {
        await checkGenerationRateLimit(uid, name);
      }
      const apiKey = GEMINI_API_KEY.value();
      const rapidApiKey = RAPID_API_KEY.value();
      const listenNotesApiKey = LISTEN_NOTES_API_KEY.value();

      return await executeToolLogic(name, args || {}, { apiKey, rapidApiKey, listenNotesApiKey, uid });
    } catch (error) {
      logger.error("[Orchestrator] Execution failed:", error);
      if (error instanceof HttpsError) throw error;
      throw new HttpsError("internal", "Tool execution failed.");
    }
  }
);
