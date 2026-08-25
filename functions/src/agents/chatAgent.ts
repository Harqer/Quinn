import { onCall, HttpsError } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions";
import { GoogleGenerativeAI, FunctionDeclaration, SchemaType } from "@google/generative-ai";
import { executeToolLogic } from "./orchestratorUtils";

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");
const RAPID_API_KEY = defineSecret("RAPID_API_KEY");
const LISTEN_NOTES_API_KEY = defineSecret("LISTEN_NOTES_API_KEY");

const generateAudiobookTool: FunctionDeclaration = {
  name: "generate_audiobook",
  description: "Generate an audiobook from a given text prompt using VibeVoice.",
  parameters: {
    type: SchemaType.OBJECT,
    properties: {
      text: { type: SchemaType.STRING, description: "The text content for the audiobook." },
    },
    required: ["text"],
  },
};

const searchAudiobooksTool: FunctionDeclaration = {
  name: "search_audiobooks",
  description: "Search for existing audiobooks using Google Books API.",
  parameters: {
    type: SchemaType.OBJECT,
    properties: {
      query: { type: SchemaType.STRING, description: "The search query (e.g., author, title, topic)." },
    },
    required: ["query"],
  },
};

const generatePodcastTool: FunctionDeclaration = {
  name: "generate_podcast",
  description: "Generate a podcast script and audio on a specific topic.",
  parameters: {
    type: SchemaType.OBJECT,
    properties: {
      topic: { type: SchemaType.STRING, description: "The topic of the podcast." },
    },
    required: ["topic"],
  },
};

const searchPodcastsTool: FunctionDeclaration = {
  name: "search_podcasts",
  description: "Search for existing podcasts using Listen Notes API.",
  parameters: {
    type: SchemaType.OBJECT,
    properties: {
      query: { type: SchemaType.STRING, description: "The search query." },
    },
    required: ["query"],
  },
};

const generateMusicTool: FunctionDeclaration = {
  name: "generate_full_track",
  description: "Generate a full music track from a prompt.",
  parameters: {
    type: SchemaType.OBJECT,
    properties: {
      prompt: { type: SchemaType.STRING, description: "The prompt describing the music to generate." },
    },
    required: ["prompt"],
  },
};

const startRealtimeTweakTool: FunctionDeclaration = {
  name: "start_realtime_tweak",
  description: "Start a true streaming Lyria RealTime session for a small musical modification to an existing Lyria 3 song.",
  parameters: {
    type: SchemaType.OBJECT,
    properties: {
      sourceTrackId: { type: SchemaType.STRING, description: "The existing full-song track ID." },
      sourcePrompt: { type: SchemaType.STRING, description: "The original full-song generation prompt." },
      prompt: { type: SchemaType.STRING, description: "The requested musical modification." },
      bpm: { type: SchemaType.NUMBER, description: "Optional target BPM between 40 and 240." },
    },
    required: ["sourceTrackId", "sourcePrompt", "prompt"],
  },
};

export const chatAgent = onCall(
  {
    secrets: [GEMINI_API_KEY, RAPID_API_KEY, LISTEN_NOTES_API_KEY],
    cors: true,
    enforceAppCheck: true,
    timeoutSeconds: 540,
  },
  async (request) => {
    try {
      if (!request.auth) throw new HttpsError("unauthenticated", "User must be logged in");
      const { prompt } = request.data as { prompt: string };
      if (!prompt) throw new HttpsError("invalid-argument", "Prompt is required");

      const uid = request.auth.uid;
      const apiKey = GEMINI_API_KEY.value();
      const rapidApiKey = RAPID_API_KEY.value();
      const listenNotesApiKey = LISTEN_NOTES_API_KEY.value();

      const genAI = new GoogleGenerativeAI(apiKey);
      const model = genAI.getGenerativeModel({
        model: "gemini-1.5-pro",
        tools: [{
          functionDeclarations: [
            generateAudiobookTool, searchAudiobooksTool, generatePodcastTool, searchPodcastsTool, generateMusicTool, startRealtimeTweakTool
          ],
        }],
      });

      const chat = model.startChat();
      const result = await chat.sendMessage(prompt);
      const call = result.response.functionCalls()?.[0];

      if (call) {
        // The model decided to call a tool
        const toolName = call.name;
        const toolArgs = call.args;
        logger.info(`Gemini requested tool call: ${toolName} with args:`, toolArgs);

        // Execute the tool logic
        const toolResult = await executeToolLogic(toolName, toolArgs, { apiKey, rapidApiKey, listenNotesApiKey, uid });

        // Return both the tool execution result and a natural language response
        const secondResult = await chat.sendMessage([{
            functionResponse: {
                name: toolName,
                response: toolResult
            }
        }]);

        return {
          type: "tool_call",
          tool: toolName,
          result: toolResult,
          message: secondResult.response.text(),
        };
      } else {
        // No tool called, just conversational response
        return {
          type: "text",
          message: result.response.text(),
        };
      }
    } catch (error) {
      logger.error("[chatAgent] Execution failed:", error);
      throw new HttpsError("internal", String(error));
    }
  }
);
