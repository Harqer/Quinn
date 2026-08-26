import { logger } from "firebase-functions";
import fetch from "node-fetch";
import { GoogleGenerativeAI } from "@google/generative-ai";
import { executeMutation } from "../dataconnect";

interface PodcastAgentParams {
  query?: string;
  topic?: string;
}

export const podcastAgent = async (
  params: PodcastAgentParams,
  config: { context: { apiKey: string; listenNotesApiKey: string; uid: string } }
) => {
  if (params.query) {
    // Search podcasts using Listen Notes API
    try {
      const response = await fetch(`https://listen-api.listennotes.com/api/v2/search?q=${encodeURIComponent(params.query)}&type=episode`, {
        headers: {
          'X-ListenAPI-Key': config.context.listenNotesApiKey
        }
      });
      const data = await response.json() as any;
      const results = data.results || [];
      const mappedResults = [];

      for (const item of results) {
        const title = item.title_original || "Unknown Title";
        const description = item.description_original || "";
        const coverUrl = item.image || item.thumbnail || null;
        const publisher = item.podcast?.publisher_original || "Unknown Publisher";
        const audioUrl = item.audio || null;
        const durationMs = item.audio_length_sec ? item.audio_length_sec * 1000 : 0;
        
        // Seed Podcast Show
        const showResult = await executeMutation("CreatePodcast", {
           title: item.podcast?.title_original || title,
           publisher: publisher,
           coverUrl: coverUrl,
           description: item.podcast?.description_original || description,
           storyContext: ""
        });
        
        const showId = showResult?.data?.show_insert || `show_${item.id}`;
        
        // Seed Episode
        await executeMutation("SeedEpisode", {
           showId: showId,
           title: title,
           description: description,
           audioUrl: audioUrl,
           durationMs: durationMs,
           publishDate: new Date(item.pub_date_ms || Date.now()).toISOString()
        });

        mappedResults.push({ title, publisher, coverUrl, description, audioUrl });
      }

      return { success: true, result: mappedResults };
    } catch (err) {
      logger.error("[podcastAgent] Listen Notes API error", err);
      return { success: false, error: String(err) };
    }
  } else if (params.topic) {
    // Generate podcast script using Gemini, then use VibeVoice to synthesize
    try {
      const genAI = new GoogleGenerativeAI(config.context.apiKey);
      const model = genAI.getGenerativeModel({ model: "gemini-1.5-pro" });
      
      const prompt = `Write a short 2-minute podcast script about ${params.topic}. Make it engaging and conversational. Return only the dialogue text.`;
      const result = await model.generateContent(prompt);
      const scriptText = result.response.text();
      
      // Use VibeVoice Cloud Run for audio synthesis
      const cloudRunUrl = process.env.VIBEVOICE_SERVICE_URL || "https://vibevoice-service-xxx.a.run.app/synthesize";
      const response = await fetch(cloudRunUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ text: scriptText, speaker: "default" })
      });
      
      if (!response.ok) {
         throw new Error(`VibeVoice API returned ${response.status}`);
      }
      
      const data = await response.json() as any;
      if (!data.success || !data.output_url) {
         throw new Error("VibeVoice API did not return a valid output_url");
      }
      
      return {
        success: true,
        script: scriptText,
        output_url: data.output_url
      };
    } catch (err) {
      logger.error("[podcastAgent] Gemini/VibeVoice generation error", err);
      return { success: false, error: String(err) };
    }
  }

  return { success: false, error: "Missing query or topic parameter" };
};
