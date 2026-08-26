import { onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import * as logger from "firebase-functions/logger";

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");

export const getLiveToken = onCall(
  {
    secrets: [GEMINI_API_KEY],
    enforceAppCheck: true,
    cors: true,
  },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "The function must be called while authenticated.");
    }

    try {
      const { GoogleGenAI } = await import("@google/genai");
      const client = new GoogleGenAI({ apiKey: GEMINI_API_KEY.value() });
      
      const ephemeralToken = await client.authTokens.create({
        config: {
          // @ts-ignore
          uses: 1,
          expireTime: new Date(Date.now() + 15 * 60 * 1000).toISOString(),
          // systemInstruction: "You are a safe, family-friendly AI music assistant. Refuse any requests that involve hate speech, harassment, explicit content, or dangerous topics.",
          // @ts-ignore
          safetySettings: [
            { category: 'HARM_CATEGORY_HATE_SPEECH', threshold: 'BLOCK_MEDIUM_AND_ABOVE' },
            { category: 'HARM_CATEGORY_DANGEROUS_CONTENT', threshold: 'BLOCK_MEDIUM_AND_ABOVE' },
            { category: 'HARM_CATEGORY_SEXUALLY_EXPLICIT', threshold: 'BLOCK_MEDIUM_AND_ABOVE' },
            { category: 'HARM_CATEGORY_HARASSMENT', threshold: 'BLOCK_MEDIUM_AND_ABOVE' }
          ],
          // @ts-ignore
          liveConnectConstraints: {
            model: "gemini-3.5-flash",
          },
        } as any,
      });

      // The ADK Agent URL deployed on Cloud Run (replace with actual deployed URL once billing is enabled)
      const adkBackendUrl = process.env.ADK_BACKEND_URL || "wss://adk-agent-759854762539.us-central1.run.app/ws";

      return { 
        token: (ephemeralToken as any).value || ephemeralToken,
        backendUrl: adkBackendUrl 
      };
    } catch (err: any) {
      throw new HttpsError("internal", `Failed to generate ephemeral token: ${err.message || err}`);
    }
  }
);

export const publishTelemetry = onCall(
  {
    enforceAppCheck: true,
    cors: true,
    timeoutSeconds: 30, // Short timeout, fast queueing
  },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "The function must be called while authenticated.");
    }

    const { sessionId, event, payload } = request.data;
    if (!sessionId || !event) {
      throw new HttpsError("invalid-argument", "Missing required telemetry fields.");
    }

    try {
      const { PubSub } = await import("@google-cloud/pubsub");
      const pubsub = new PubSub();
      const topicName = "live-telemetry-tasks";
      
      const messageData = {
        uid: request.auth.uid,
        sessionId,
        event,
        payload
      };

      const dataBuffer = Buffer.from(JSON.stringify(messageData));
      await pubsub.topic(topicName).publishMessage({ data: dataBuffer });

      return { success: true };
    } catch (err: any) {
      logger.error("Failed to queue live telemetry:", err);
      throw new HttpsError("internal", `Failed to queue live telemetry: ${err.message || err}`);
    }
  }
);
