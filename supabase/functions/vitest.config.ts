import { defineConfig } from 'vitest/config';
import { fileURLToPath } from 'node:url';

export default defineConfig({
  root: fileURLToPath(new URL('.', import.meta.url)),
  test: {
    environment: 'node',
    globals: true,
    include: ['_shared/**/*.test.ts', 'generate-narrative/**/*.test.ts', 'generate-music/**/*.test.ts', 'generate-video/**/*.test.ts'],
  },
});
