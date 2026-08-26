import * as logger from "firebase-functions/logger";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { checkFreeQuota, checkGenerationRateLimit } from "../auth";
import { saveGeneratedMedia, requireText } from "../storage";
import { genkit } from "genkit";
import { googleAI } from "@genkit-ai/googleai";

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");

export const generateVisualMedia = onCall(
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

    const { preset, intent } = request.data || {};
    let prompt: string;
    if (typeof intent !== "string" || !["cover_art", "video_motion"].includes(intent)) {
      throw new HttpsError("invalid-argument", "intent must be cover_art or video_motion.");
    }
    try {
      prompt = requireText(preset || "album cover art", "preset", 1000);
    } catch {
      throw new HttpsError("invalid-argument", "preset must be a valid string.");
    }
    await checkGenerationRateLimit(request.auth.uid, "visual_media");
    await checkFreeQuota(request.auth.uid);
    
    const ai = genkit({
      plugins: [googleAI({ apiKey: GEMINI_API_KEY.value() })]
    });
    
    try {
      const detailedPrompt = await import("../agents/imageGenAgent").then(m => m.buildExpertArtPrompt(GEMINI_API_KEY.value(), prompt, undefined));
      logger.info("Generated visual-media prompt", { intent });

      const response = await ai.generate({
        model: "googleai/imagen-3.0-generate-001",
        prompt: detailedPrompt,
        config: {
          outputMimeType: "image/jpeg",
          aspectRatio: intent === "video_motion" ? "16:9" : "1:1",
        } as any
      });
      
      let base64Image = "";
      const mediaUrl = response.media?.url;
      if (mediaUrl && mediaUrl.startsWith("data:")) {
        const matches = mediaUrl.match(/^data:image\/jpeg;base64,(.+)$/);
        if (matches) {
          base64Image = matches[1];
        }
      }

      if (!base64Image) {
        throw new Error("No image generated or unrecognized format");
      }

      const { url } = await saveGeneratedMedia(request.auth.uid, "cover", "jpg", "image/jpeg", Buffer.from(base64Image, "base64"));

      return {
        url,
        prompt_used: detailedPrompt
      };
    } catch (err) {
      logger.error(err);
      throw new HttpsError("internal", "Unable to generate visual media.");
    }
  }
);
