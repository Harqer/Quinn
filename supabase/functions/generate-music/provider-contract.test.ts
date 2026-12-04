import { describe, expect, it } from "vitest";
import {
  HUGGING_FACE_MUSIC_MODEL,
  requireMusicProvider,
  requireSupportedHuggingFaceMusicModel,
  selectMusicProviders,
} from "./provider-contract.ts";

describe("music provider contract", () => {
  it("prefers Lyria and retains Hugging Face as a configured fallback", () => {
    expect(selectMusicProviders({ lyria: true, huggingface: true })).toEqual(["lyria", "huggingface"]);
  });

  it("fails explicitly when no provider credentials are available", () => {
    expect(() => requireMusicProvider({ lyria: false, huggingface: false })).toThrow(
      "No music generation provider is configured",
    );
  });

  it("accepts only the verified MiniMax Music 3 model", () => {
    expect(requireSupportedHuggingFaceMusicModel(HUGGING_FACE_MUSIC_MODEL)).toBe(HUGGING_FACE_MUSIC_MODEL);
    expect(() => requireSupportedHuggingFaceMusicModel("MiniMaxAI/MiniMax-H3")).toThrow(
      "does not support this music provider contract",
    );
  });
});
