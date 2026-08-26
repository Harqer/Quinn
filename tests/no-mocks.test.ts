import { describe, it, expect } from 'vitest';
import * as fs from 'fs';
import * as path from 'path';

function getFiles(dir: string, fileList: string[] = []): string[] {
  const files = fs.readdirSync(dir);
  for (const file of files) {
    const filePath = path.join(dir, file);
    if (fs.statSync(filePath).isDirectory()) {
      getFiles(filePath, fileList);
    } else {
      if (filePath.endsWith('.ts') && !filePath.endsWith('.d.ts')) {
        fileList.push(filePath);
      }
    }
  }
  return fileList;
}

describe('No Mocks Audit', () => {
  it('should not contain forbidden mock strings in components', () => {
    const componentFiles = getFiles(path.join(__dirname, '../components'));
    const forbiddenPatterns = [
      /@property\(\)\s*dispatchError\s*:\s*any\s*;/g,
      /\.search-mock-/g,
      /auth-placeholder-avatar/g,
      /playlist-avatar-placeholder/g,
      /track-avatar-placeholder/g,
      /Placeholder circle instead of mock unsplash image/g
    ];

    let foundMocks = false;

    for (const file of componentFiles) {
      const content = fs.readFileSync(file, 'utf8');
      for (const pattern of forbiddenPatterns) {
        if (pattern.test(content)) {
          console.error(`Mock string found matching ${pattern} in file: ${file}`);
          foundMocks = true;
        }
      }
    }

    expect(foundMocks).toBe(false);
  });
});
