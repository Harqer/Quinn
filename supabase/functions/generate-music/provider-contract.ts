export const HUGGING_FACE_MUSIC_MODEL = "MiniMaxAI/MiniMax-Music3";

export type MusicProvider = "lyria" | "huggingface";

export type MusicProviderCredentials = {
  lyria: boolean;
  huggingface: boolean;
};

export function selectMusicProviders(credentials: MusicProviderCredentials): MusicProvider[] {
  return [
    credentials.lyria ? "lyria" : null,
    credentials.huggingface ? "huggingface" : null,
  ].filter((provider): provider is MusicProvider => provider !== null);
}

export function requireMusicProvider(credentials: MusicProviderCredentials): MusicProvider {
  const provider = selectMusicProviders(credentials)[0];
  if (!provider) throw new Error("No music generation provider is configured");
  return provider;
}

export function requireSupportedHuggingFaceMusicModel(model: string): string {
  if (model !== HUGGING_FACE_MUSIC_MODEL) {
    throw new Error(`Hugging Face model ${model} does not support this music provider contract`);
  }
  return model;
}
