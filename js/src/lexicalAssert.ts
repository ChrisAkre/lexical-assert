import { StructuralAssertionError } from './error.js';
import { myersDiff } from './myersDiff.js';
import { StructuralStringAssert } from './structuralStringAssert.js';
import { Tokenizer } from './tokenizer.js';

/**
 * Reconstructs a "hybrid" version of the actual string by splicing the actual tokens
 * into the character offsets of the expected string.
 */
export function reformatActual(
  tokenizer: Tokenizer,
  expected: string,
  actual: string,
): string {
  const expectedTokens = tokenizer.tokenize(expected);
  const actualTokens = tokenizer.tokenize(actual);

  const patch = myersDiff(expectedTokens, actualTokens, (a, b) => a.equals(b));
  if (patch.deltas.length === 0) {
    return expected;
  }

  let hybrid = expected;
  const deltas = [...patch.deltas];
  // Sort in reverse order of source position to maintain offset validity during reconstruction
  deltas.sort((a, b) => b.source.position - a.source.position);

  for (const delta of deltas) {
    const { source, target } = delta;
    let sourceStartOffset: number;
    let sourceEndOffset: number;
    let replacement = '';

    if (source.lines.length === 0) {
      // INSERT operation
      sourceStartOffset =
        source.position > 0
          ? expectedTokens[source.position - 1]!.endOffset
          : 0;
      sourceEndOffset =
        source.position < expectedTokens.length
          ? expectedTokens[source.position]!.startOffset
          : expected.length;

      const targetStartOffset =
        target.position > 0
          ? actualTokens[target.position - 1]!.endOffset
          : 0;
      const nextTargetPos = target.position + target.lines.length;
      const targetEndOffset =
        nextTargetPos < actualTokens.length
          ? actualTokens[nextTargetPos]!.startOffset
          : actual.length;

      replacement = actual.slice(targetStartOffset, targetEndOffset);

      // Smart newline preservation
      const expectedGap = expected.slice(sourceStartOffset, sourceEndOffset);
      if (expectedGap.includes('\n') && !replacement.includes('\n')) {
        replacement = replacement.replace(/[ \t]+$/, '') + expectedGap;
      }
    } else {
      // DELETE or CHANGE operation
      // Strictly use token boundaries to preserve the expected string's formatting
      sourceStartOffset = expectedTokens[source.position]!.startOffset;
      sourceEndOffset =
        expectedTokens[source.position + source.lines.length - 1]!.endOffset;

      if (target.lines.length > 0) {
        const targetStartOffset = actualTokens[target.position]!.startOffset;
        const targetEndOffset =
          actualTokens[target.position + target.lines.length - 1]!.endOffset;
        replacement = actual.slice(targetStartOffset, targetEndOffset);
      }
    }

    hybrid =
      hybrid.slice(0, sourceStartOffset) +
      replacement +
      hybrid.slice(sourceEndOffset);
  }

  return hybrid;
}

/**
 * Asserts that two strings are structurally equal based on a given tokenizer.
 * If they differ, a {@link StructuralAssertionError} is thrown with a "smart" diff that
 * preserves the formatting of the expected string.
 */
export function assertStructuralEquals(
  tokenizer: Tokenizer,
  expected: string,
  actual: string,
): void {
  const reformatted = reformatActual(tokenizer, expected, actual);
  if (expected !== reformatted) {
    throw new StructuralAssertionError(
      'Expected strings to be structurally equal',
      expected,
      reformatted,
    );
  }
}

/**
 * Fluent AssertJ-style entry point for structural assertions.
 */
export function assertThatStructurally(actual: string): StructuralStringAssert {
  return StructuralStringAssert.assertThatStructurally(actual);
}

export interface StructuralMatcherResult {
  pass: boolean;
  actual: string;
  expected: string;
  message: () => string;
}

/**
 * Custom matcher for Vitest and Jest (`expect.extend({ toEqualStructurally })`).
 */
export function toEqualStructurally(
  this:
    | {
        isNot?: boolean;
        utils?: { diff?: (a: unknown, b: unknown) => string | undefined };
      }
    | undefined,
  received: string,
  expected: string,
  tokenizer: Tokenizer = Tokenizer.JAVA_CODE,
): StructuralMatcherResult {
  const reformatted = reformatActual(tokenizer, expected, received);
  const pass = expected === reformatted;

  return {
    pass,
    actual: reformatted,
    expected,
    message: () => {
      if (pass) {
        return `Expected strings not to be structurally equal, but both matched:\n${expected}`;
      }
      const diffStr = this?.utils?.diff?.(expected, reformatted);
      return diffStr
        ? `Expected strings to be structurally equal:\n\n${diffStr}`
        : `Expected strings to be structurally equal.\n\nExpected:\n${expected}\n\nActual (reformatted):\n${reformatted}`;
    },
  };
}

/**
 * Structural assertion utility that provides human-readable diffs for code generation tests.
 */
export const LexicalAssert = {
  assertStructuralEquals,
  assertThatStructurally,
  reformatActual,
} as const;
