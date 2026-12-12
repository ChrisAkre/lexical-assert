import { StructuralAssertionError } from './error.js';
import { reformatActual } from './lexicalAssert.js';
import { Tokenizer } from './tokenizer.js';

/**
 * Fluent AssertJ-style assertions for structural string comparison.
 */
export class StructuralStringAssert {
  private readonly actual: string;
  private tokenizer: Tokenizer = Tokenizer.JAVA_CODE;

  protected constructor(actual: string) {
    this.actual = actual;
  }

  /**
   * Entry point for structural assertions.
   */
  static assertThatStructurally(actual: string): StructuralStringAssert {
    return new StructuralStringAssert(actual);
  }

  /**
   * Sets the tokenizer to use for this assertion.
   */
  usingTokenizer(tokenizer: Tokenizer): this {
    this.tokenizer = tokenizer;
    return this;
  }

  /**
   * Asserts that the actual string is structurally equal to the expected string.
   * Uses a "smart diff" to preserve expected formatting in case of failure.
   */
  isEqualTo(expected: string): this {
    const reformatted = reformatActual(this.tokenizer, expected, this.actual);
    if (expected !== reformatted) {
      throw new StructuralAssertionError(
        'Structural mismatch found',
        expected,
        reformatted,
      );
    }
    return this;
  }
}
