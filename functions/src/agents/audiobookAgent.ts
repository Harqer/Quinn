import { logger } from "firebase-functions";
import fetch from "node-fetch";
import { executeMutation } from "../dataconnect";

interface AudiobookAgentParams {
  query?: string;
  topic?: string;
  text?: string;
}

export const audiobookAgent = async (
  params: AudiobookAgentParams,
  config: { context: { apiKey: string; uid: string } }
) => {
  if (params.query) {
    // Search audiobooks using Google Books API
    try {
      const apiKeyParam = config.context.apiKey ? `&key=${config.context.apiKey}` : '';
      const response = await fetch(`https://www.googleapis.com/books/v1/volumes?q=${encodeURIComponent(params.query)}&filter=full&filter=free_ebooks${apiKeyParam}`);
      const data = await response.json() as any;
      const items = data.items || [];
      
      const results = [];
      for (const item of items) {
        const volumeInfo = item.volumeInfo || {};
        const title = volumeInfo.title || "Unknown Title";
        const authors = volumeInfo.authors || ["Unknown Author"];
        const authorName = authors[0];
        const description = volumeInfo.description || "";
        const coverUrl = volumeInfo.imageLinks?.thumbnail || null;
        
        const authorId = `author_${authorName.replace(/\\s+/g, '_').toLowerCase()}`;
        
        // Ensure Author exists
        await executeMutation("SeedAuthor", {
           id: authorId,
           name: authorName,
           bio: ""
        });
        
        // Create Audiobook entry in DataConnect
        await executeMutation("CreateAudiobook", {
           title: title,
           authorId: authorId,
           narrator: authorName,
           coverUrl: coverUrl,
           storyContext: description
        });
        
        results.push({ title, authorName, coverUrl, description });
      }
      return { success: true, result: results };
    } catch (err) {
      logger.error("[audiobookAgent] Google Books API error", err);
      return { success: false, error: String(err) };
    }
  } else if (params.text) {
    // Generate audiobook using VibeVoice Cloud Run service
    try {
      const cloudRunUrl = process.env.VIBEVOICE_SERVICE_URL || "https://vibevoice-service-xxx.a.run.app/synthesize";
      
      const response = await fetch(cloudRunUrl, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ text: params.text, speaker: "default" })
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
        output_url: data.output_url
      };
    } catch (err) {
      logger.error("[audiobookAgent] VibeVoice generation error", err);
      return { success: false, error: String(err) };
    }
  }

  return { success: false, error: "Missing query or text parameter" };
};
