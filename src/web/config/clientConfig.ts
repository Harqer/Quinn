export interface ClientConfig {
  readonly appCheckSiteKey: string | null;
}

export function readClientConfig(
  env: Record<string, unknown>,
  isDevelopment: boolean,
): ClientConfig {
  const raw = env.VITE_RECAPTCHA_ENTERPRISE_SITE_KEY;
  const appCheckSiteKey = typeof raw === "string" ? raw.trim() : "";

  if (!appCheckSiteKey && !isDevelopment) {
    throw new Error("VITE_RECAPTCHA_ENTERPRISE_SITE_KEY is required");
  }

  return { appCheckSiteKey: appCheckSiteKey || null };
}
