import assert from "node:assert/strict";
import { existsSync, readdirSync } from "node:fs";
import { join } from "node:path";
import test from "node:test";

import * as denoFunctions from "./deno-functions.mjs";

const { discoverDenoFunctions } = denoFunctions;

test("discovers every Supabase Edge Function entry deterministically", () => {
  const root = "supabase/functions";
  const discovered = discoverDenoFunctions(root);
  const entries = discovered.map(({ entry }) => entry);
  const expected = readdirSync(root, { withFileTypes: true })
    .filter((item) => item.isDirectory())
    .map((item) => join(root, item.name, "index.ts"))
    .filter(existsSync)
    .sort();

  assert.deepEqual(entries, [...entries].sort());
  assert.ok(entries.every((entry) => entry.endsWith("/index.ts")));
  assert.deepEqual(entries, expected);
});

test("selects a local Deno configuration when one exists", () => {
  const discovered = discoverDenoFunctions("supabase/functions");

  for (const { entry, config } of discovered) {
    const directory = entry.slice(0, -"/index.ts".length);
    const expectedConfig = join(directory, "deno.json");
    assert.equal(config, existsSync(expectedConfig) ? expectedConfig : null);
  }
});

test("isolates an unconfigured function from the repository TypeScript config", () => {
  assert.equal(typeof denoFunctions.denoCheckArguments, "function");
  assert.deepEqual(
    denoFunctions.denoCheckArguments({
      entry: "supabase/functions/chat-message/index.ts",
      config: null,
    }),
    ["check", "--no-config", "supabase/functions/chat-message/index.ts"],
  );
});
