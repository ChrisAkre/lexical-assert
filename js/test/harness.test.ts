import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';
import { parse as parseYaml } from 'yaml';
import { LexicalAssert, Tokenizer } from '../src/index.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const FIXTURES_DIR = path.resolve(__dirname, '../../test-fixtures');

const FRONTMATTER_PATTERN = /^---\r?\n([\s\S]*?)\r?\n---\r?\n([\s\S]*)$/;

interface ParsedFile {
  name: string;
  description?: string;
  content: string;
}

function parseFixtureFile(
  filePath: string,
  defaultName: string,
  isExpected: boolean,
): ParsedFile {
  const rawContent = fs.readFileSync(filePath, 'utf8');
  const match = FRONTMATTER_PATTERN.exec(rawContent);

  let name = defaultName;
  let description: string | undefined;
  let content = rawContent;

  if (match) {
    const yamlStr = match[1]!;
    content = match[2]!;
    const parsed = parseYaml(yamlStr) as Record<string, unknown> | null;
    if (parsed && typeof parsed === 'object') {
      const nameKey = isExpected ? 'test-name' : 'case-name';
      if (typeof parsed[nameKey] === 'string') {
        name = parsed[nameKey] as string;
      }
      if (typeof parsed.description === 'string') {
        description = parsed.description;
      }
    }
  }

  return { name, description, content };
}

const TOKENIZERS: Record<string, Tokenizer> = {
  java: Tokenizer.JAVA_CODE,
  json: Tokenizer.JSON,
  sql: Tokenizer.SQL,
  sql_with_comments: Tokenizer.SQL_IGNORING_COMMENTS,
  csharp: Tokenizer.CSHARP,
  typescript: Tokenizer.TYPESCRIPT,
  python: Tokenizer.PYTHON,
};

describe('LexicalAssert shared test fixtures', () => {
  for (const [lang, tokenizer] of Object.entries(TOKENIZERS)) {
    const langDir = path.join(FIXTURES_DIR, lang);
    if (!fs.existsSync(langDir)) {
      continue;
    }

    const entries = fs.readdirSync(langDir).sort();
    const expectedFiles = entries.filter((name) => name.includes('.expected.'));

    describe(lang, () => {
      for (const expectedFile of expectedFiles) {
        const expectedIdx = expectedFile.indexOf('.expected.');
        const fileTestName = expectedFile.slice(0, expectedIdx);
        const extension = expectedFile.slice(expectedFile.lastIndexOf('.') + 1);
        const expectedPath = path.join(langDir, expectedFile);
        const parsedExpected = parseFixtureFile(
          expectedPath,
          fileTestName,
          true,
        );

        const failingPrefix = `${fileTestName}.`;
        const failingSuffix = `.failing.${extension}`;
        const matchingSuffix = `.matching.${extension}`;

        const failingFiles = entries.filter(
          (name) =>
            name.startsWith(failingPrefix) && name.endsWith(failingSuffix),
        );
        const matchingFiles = entries.filter(
          (name) =>
            name.startsWith(failingPrefix) && name.endsWith(matchingSuffix),
        );

        describe(parsedExpected.name, () => {
          it(`${parsedExpected.name} [self-match]`, () => {
            const actualReformatted = LexicalAssert.reformatActual(
              tokenizer,
              parsedExpected.content,
              parsedExpected.content,
            );
            expect(actualReformatted).toBe(parsedExpected.content);
          });

          for (const failingFile of failingFiles) {
            const defaultCaseName = failingFile.slice(
              failingPrefix.length,
              failingFile.indexOf('.failing.'),
            );
            const failingPath = path.join(langDir, failingFile);
            const reformattedPath = path.join(
              langDir,
              `${fileTestName}.${defaultCaseName}.reformatted.${extension}`,
            );
            const parsedFailing = parseFixtureFile(
              failingPath,
              defaultCaseName,
              false,
            );
            const expectedReformatted = fs.readFileSync(
              reformattedPath,
              'utf8',
            );

            it(`${parsedExpected.name} [fail: ${parsedFailing.name}]`, () => {
              const actualReformatted = LexicalAssert.reformatActual(
                tokenizer,
                parsedExpected.content,
                parsedFailing.content,
              );
              expect(actualReformatted).toBe(expectedReformatted);
            });
          }

          for (const matchingFile of matchingFiles) {
            const defaultCaseName = matchingFile.slice(
              failingPrefix.length,
              matchingFile.indexOf('.matching.'),
            );
            const matchingPath = path.join(langDir, matchingFile);
            const parsedMatching = parseFixtureFile(
              matchingPath,
              defaultCaseName,
              false,
            );

            it(`${parsedExpected.name} [match: ${parsedMatching.name}]`, () => {
              expect(() =>
                LexicalAssert.assertStructuralEquals(
                  tokenizer,
                  parsedExpected.content,
                  parsedMatching.content,
                ),
              ).not.toThrow();
            });
          }
        });
      }
    });
  }
});
