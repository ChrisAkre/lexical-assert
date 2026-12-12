/**
 * Assertion error carrying expected and reformatted actual strings for rich IDE/test-runner diffs.
 */
export class StructuralAssertionError extends Error {
  readonly expected: string;
  readonly actual: string;
  readonly showDiff = true;
  readonly operator = 'assertStructuralEquals';

  constructor(message: string, expected: string, actual: string) {
    super(message);
    this.name = 'StructuralAssertionError';
    this.expected = expected;
    this.actual = actual;
    Object.setPrototypeOf(this, new.target.prototype);
  }
}
