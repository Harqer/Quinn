export type VideoProvider = "luma" | "higgsfield";

export type ProviderCredentials = {
  luma: boolean;
  higgsfield: boolean;
};

export function selectVideoProviders(credentials: ProviderCredentials): VideoProvider[] {
  return [
    credentials.luma ? "luma" : null,
    credentials.higgsfield ? "higgsfield" : null,
  ].filter((provider): provider is VideoProvider => provider !== null);
}

export function requireVideoProviders(credentials: ProviderCredentials): VideoProvider[] {
  const providers = selectVideoProviders(credentials);
  if (providers.length === 0) {
    throw new Error("No video generation provider is configured");
  }
  return providers;
}
