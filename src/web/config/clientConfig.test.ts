import { describe, expect, it } from "vitest";

import { readClientConfig } from "./clientConfig";

describe("readClientConfig", () => {
  it("requires an App Check site key in production", () => {
    expect(() => readClientConfig({}, false)).toThrow(
      "VITE_RECAPTCHA_ENTERPRISE_SITE_KEY is required",
    );
  });

  it("allows App Check to be absent only in local development", () => {
    expect(readClientConfig({}, true)).toEqual({ appCheckSiteKey: null });
  });

  it("returns the configured production key", () => {
    expect(
      readClientConfig(
        { VITE_RECAPTCHA_ENTERPRISE_SITE_KEY: "site-key" },
        false,
      ),
    ).toEqual({ appCheckSiteKey: "site-key" });
  });
});
