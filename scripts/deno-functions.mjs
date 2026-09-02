import { spawnSync } from "node:child_process";
import { existsSync, readdirSync } from "node:fs";
import { join, resolve } from "node:path";
import { pathToFileURL } from "node:url";

/** @typedef {{ entry: string, config: string | null }} DenoFunctionEntry */

/**
 * @param {string} root
 * @returns {readonly DenoFunctionEntry[]}
 */
export function discoverDenoFunctions(root) {
  return readdirSync(root, { withFileTypes: true })
    .filter((item) => item.isDirectory())
    .map((item) => join(root, item.name))
    .filter((directory) => existsSync(join(directory, "index.ts")))
    .sort()
    .map((directory) => ({
      entry: join(directory, "index.ts"),
      config: existsSync(join(directory, "deno.json"))
        ? join(directory, "deno.json")
        : null,
    }));
}

/**
 * @param {DenoFunctionEntry} functionEntry
 * @returns {readonly string[]}
 */
export function denoCheckArguments({ entry, config }) {
  return config
    ? ["check", "--config", config, entry]
    : ["check", "--no-config", entry];
}

/**
 * @param {readonly DenoFunctionEntry[]} entries
 * @returns {number}
 */
export function checkDenoFunctions(entries) {
  const denoBinary = process.env.MUSICALLY_DENO_BIN || "deno";
  for (const functionEntry of entries) {
    const result = spawnSync(denoBinary, denoCheckArguments(functionEntry), {
      stdio: "inherit",
    });
    if (result.error) {
      throw result.error;
    }
    if (result.status !== 0) {
      return result.status ?? 1;
    }
  }
  return 0;
}

const invokedPath = process.argv[1]
  ? pathToFileURL(resolve(process.argv[1])).href
  : null;
if (invokedPath === import.meta.url) {
  process.exitCode = checkDenoFunctions(discoverDenoFunctions("supabase/functions"));
}
