import { onMessagePublished } from "firebase-functions/v2/pubsub";
import * as admin from "firebase-admin";
import * as logger from "firebase-functions/logger";
import { defineSecret } from "firebase-functions/params";

import { executeMutation } from "./dataconnect";
import { lyriaProAgent } from "./agents/lyriaProAgent";

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");

export const handleLiveTelemetry = onMessagePublished(
  "live-telemetry-tasks",
  async (event) => {
    const message = event.data.message;
    if (!message || !message.json) {
      logger.error("Missing json payload in message");
      return;
    }

    const { sessionId, event: telemetryEvent, payload, uid } = message.json;
    if (!sessionId || !telemetryEvent || !uid) {
      logger.error("Missing required fields in live telemetry message");
      return;
    }

    try {
      const db = admin.database();
      
      // We persist transient live telemetry in RTDB under the session ID for UI optimistic updates
      const telemetryRef = db.ref(`liveSessions/${sessionId}/telemetry/${telemetryEvent}`);
      await telemetryRef.set({
        ...payload,
        uid,
        timestamp: admin.database.ServerValue.TIMESTAMP
      });

      // Execute Data Connect mutation for persistent storage
      await executeMutation("InsertLiveTelemetry", {
        sessionId,
        event: telemetryEvent,
        payload: JSON.stringify(payload),
        uid
      });

      logger.info(`Live telemetry updated for session ${sessionId}, event ${telemetryEvent}`);
    } catch (err) {
      logger.error("Failed to process live telemetry:", err);
      throw err;
    }
  }
);

export const handleAudioGeneration = onMessagePublished(
  { topic: "music-interaction-tasks", secrets: [GEMINI_API_KEY], retry: true },
  async (event) => {
    const message = event.data.message;
    if (!message || !message.json) {
      logger.error("Missing json payload in message");
      return;
    }

    const { taskId, prompt, uid, type } = message.json;
    if (!uid) {
      logger.error("Missing required uid in music interaction message");
      return;
    }

    if (type === "music_generation") {
      if (!taskId || !prompt) {
        logger.error("Missing required fields for music_generation");
        return;
      }
      
      try {
      const db = admin.database();
      const taskRef = db.ref(`tasks/${taskId}`);
      const existingTask = await taskRef.once("value");
      const existingData = existingTask.val();
      if (existingData?.status === "COMPLETED") {
        logger.info(`Skipping already completed audio task ${taskId}`);
        return;
      }
      
      // Update status to processing
      await taskRef.update({
        status: "PROCESSING",
        updatedAt: admin.database.ServerValue.TIMESTAMP
      });

      const result = await lyriaProAgent(
        { prompt },
        { context: { apiKey: GEMINI_API_KEY.value(), uid } },
      );

      if (!result.audioUrl) {
        throw new Error("Lyria returned no playable audio URL");
      }

      await taskRef.update({
        status: "COMPLETED",
        resultUrl: result.audioUrl,
        trackId: result.trackId,
        updatedAt: admin.database.ServerValue.TIMESTAMP
      });

      logger.info(`Audio generation completed for task ${taskId}`);
      } catch (err) {
        logger.error("Failed to process audio generation:", err);
        const db = admin.database();
        await db.ref(`tasks/${message.json?.taskId}`).update({
        status: "FAILED",
        error: "Audio generation failed. Please try again.",
          updatedAt: admin.database.ServerValue.TIMESTAMP
        });
        throw err;
      }
    } else if (type === "interaction") {
      const { trackId, action } = message.json;
      if (!trackId || !action) {
        logger.error("Missing required fields for interaction");
        return;
      }
      
      try {
        await executeMutation("InsertInteraction", {
          trackId,
          action,
          uid,
        });
        logger.info(`Interaction ${action} recorded for track ${trackId}`);
      } catch (err) {
        logger.error("Failed to process interaction:", err);
        throw err;
      }
    } else {
      logger.warn(`Unknown task type: ${type}`);
    }
  }
);
