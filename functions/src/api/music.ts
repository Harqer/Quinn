import * as logger from "firebase-functions/logger";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { checkFreeQuota, checkGenerationRateLimit } from "../auth";
import { requireText } from "../storage";
import { lyriaRealTimeAgent } from "../agents/lyriaRealTimeAgent";


import { genkit } from "genkit";
import { googleAI } from "@genkit-ai/googleai";
import * as path from "path";

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");

export const generateFullTrack = onCall(
  {
    secrets: [GEMINI_API_KEY],
    enforceAppCheck: true,
    cors: true,
    timeoutSeconds: 30, // Much shorter timeout since it's just queuing
  },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "The function must be called while authenticated.");
    }

    let prompt: string;
    try {
      prompt = requireText(request.data?.prompt, "prompt");
    } catch (error) {
      throw new HttpsError("invalid-argument", "Prompt is required");
    }

    await checkGenerationRateLimit(request.auth.uid, "full_track");
    await checkFreeQuota(request.auth.uid);

    logger.info(`[Background Task] Queuing music generation for prompt: ${prompt}`);

    try {
      const { PubSub } = await import("@google-cloud/pubsub");
      const admin = await import("firebase-admin");
      const { v4: uuidv4 } = await import("uuid");

      // Ensure admin app is initialized (usually done in index.ts)
      if (!admin.apps.length) {
        admin.initializeApp();
      }

      const pubsub = new PubSub();
      const topicName = "music-interaction-tasks";

      const taskId = uuidv4();
      const payload = {
        taskId,
        uid: request.auth.uid,
        prompt,
        type: "music_generation"
      };

      // Set pending state in Firebase Realtime Database
      const db = admin.database();
      await db.ref(`tasks/${taskId}`).set({
        status: "PENDING",
        uid: request.auth.uid,
        type: "music_generation",
        prompt,
        createdAt: admin.database.ServerValue.TIMESTAMP
      });

      // Publish to Pub/Sub
      const dataBuffer = Buffer.from(JSON.stringify(payload));
      await pubsub.topic(topicName).publishMessage({ data: dataBuffer });

      return {
        success: true,
        taskId,
        status: "PENDING"
      };
    } catch (err) {
      logger.error("Failed to queue music generation:", err);
      throw new HttpsError("internal", "Unable to queue music generation.");
    }
  }
);

export const tweakInstrumentation = onCall(
  {
    secrets: [GEMINI_API_KEY],
    enforceAppCheck: true,
    cors: true,
  },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "The function must be called while authenticated.");
    }

    const { trackId, sourcePrompt, tweakPrompt, bpm } = request.data || {};
    if (typeof trackId !== "string" || typeof sourcePrompt !== "string" || typeof tweakPrompt !== "string" || !tweakPrompt.trim()) {
      throw new HttpsError("invalid-argument", "trackId, sourcePrompt, and tweakPrompt are required.");
    }
    await checkGenerationRateLimit(request.auth.uid, "tweak_instrumentation");

    try {
      return await lyriaRealTimeAgent(
        { sourceTrackId: trackId, sourcePrompt, prompt: tweakPrompt, bpm },
        { context: { apiKey: GEMINI_API_KEY.value(), uid: request.auth.uid } },
      );
    } catch {
      throw new HttpsError("failed-precondition", "Lyria RealTime is not configured.");
    }
  }
);

export const generateLyrics = onCall(
  {
    secrets: [GEMINI_API_KEY],
    enforceAppCheck: true,
    cors: true,
    timeoutSeconds: 120
  },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "The function must be called while authenticated.");
    }

    await checkFreeQuota(request.auth.uid);

    const { trackId, audioUrl } = request.data || {};
    if (typeof trackId !== "string" || !trackId.trim()) {
      throw new HttpsError("invalid-argument", "trackId is required.");
    }
    if (audioUrl !== undefined && typeof audioUrl !== "string") {
      throw new HttpsError("invalid-argument", "audioUrl must be a string.");
    }
    await checkGenerationRateLimit(request.auth.uid, "lyrics");
    logger.info(`Generating lyrics for track ${trackId}, audioUrl: ${audioUrl}`);

    const ai = genkit({
      plugins: [googleAI({ apiKey: GEMINI_API_KEY.value() })],
      promptDir: path.join(__dirname, "../../prompts")
    });

    try {
      const lyricPrompt = ai.prompt("lyrics");
      const promptResponse = await lyricPrompt();

      return {
        lyrics: promptResponse.text?.trim() || ""
      };
    } catch (err) {
      logger.error(err);
      throw new HttpsError("internal", "Unable to generate lyrics.");
    }
  }
);
