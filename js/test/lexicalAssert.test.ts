import { describe, expect, it } from 'vitest';
import {
  LexicalAssert,
  StructuralAssertionError,
  Tokenizer,
  toEqualStructurally,
} from '../src/index.js';

expect.extend({ toEqualStructurally });

declare module 'vitest' {
  interface Assertion<R extends void | Promise<void> = void, T = unknown> {
    toEqualStructurally(expected: string, tokenizer?: Tokenizer): R;
  }
  interface AsymmetricMatchersContaining {
    toEqualStructurally(expected: string, tokenizer?: Tokenizer): any;
  }
}

describe('LexicalAssert', () => {
  it('detects decimal number spacing mismatch', () => {
    expect(() =>
      LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, '2.5', '2 . 5'),
    ).toThrow(StructuralAssertionError);
  });

  it('passes when tokens match despite whitespace differences', () => {
    const expected = 'public   class  Foo  { }';
    const actual = 'public class Foo {}';

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        expected,
        actual,
      ),
    ).not.toThrow();
  });

  it('preserves expected formatting on failing comparison', () => {
    const expected = 'public   class  Foo  { }';
    const actual = 'public class Bar {}';

    let caught: unknown;
    try {
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        expected,
        actual,
      );
    } catch (err) {
      caught = err;
    }

    expect(caught).toBeInstanceOf(StructuralAssertionError);
    const error = caught as StructuralAssertionError;
    expect(error.actual).toBe('public   class  Bar  { }');
    expect(error.expected).toBe(expected);
    expect(error.showDiff).toBe(true);
  });

  it('reformats structurally identical actual string to expected string', () => {
    const expected = 'a.b (  c  )';
    const actual = 'a . b(c)';

    const reformatted = LexicalAssert.reformatActual(
      Tokenizer.JAVA_CODE,
      expected,
      actual,
    );

    expect(reformatted).toBe(expected);
  });

  it('handles inline insertion', () => {
    const expected = '[a c d]';
    const actual = '[a b c d]';

    const reformatted = LexicalAssert.reformatActual(
      Tokenizer.JAVA_CODE,
      expected,
      actual,
    );

    expect(reformatted).toBe(actual);
  });

  it('preserves multiline newline on single-line insertion', () => {
    const expected = 'SELECT id, phone\nFROM users';
    const actual = 'SELECT id,phone, email FROM users';

    const reformatted = LexicalAssert.reformatActual(
      Tokenizer.JAVA_CODE,
      expected,
      actual,
    );

    expect(reformatted).toBe('SELECT id, phone, email\nFROM users');
  });

  it('supports fluent assertThatStructurally API', () => {
    const actual = 'select first,last from users';
    const expected = [
      'SELECT',
      '  first,',
      '  last',
      'FROM',
      '  users',
    ].join('\n');

    expect(() =>
      LexicalAssert.assertThatStructurally(actual)
        .usingTokenizer(Tokenizer.SQL)
        .isEqualTo(expected),
    ).not.toThrow();
  });

  it('supports custom regex tokenizers from string and RegExp with or without g flag', () => {
    const fromString = Tokenizer.ofRegex('[a-zA-Z0-9]+|[^a-zA-Z0-9\\s]');
    const fromNonGlobalRegExp = Tokenizer.ofRegex(/[a-zA-Z0-9]+|[^a-zA-Z0-9\s]/);
    const fromGlobalRegExp = Tokenizer.ofRegex(/[a-zA-Z0-9]+|[^a-zA-Z0-9\s]/g);

    const expected = 'foo(bar, baz)';
    const actual = 'foo ( bar , baz )';

    for (const tokenizer of [
      fromString,
      fromNonGlobalRegExp,
      fromGlobalRegExp,
    ]) {
      // Call twice to verify stateful RegExp lastIndex does not leak across calls
      expect(() =>
        LexicalAssert.assertStructuralEquals(tokenizer, expected, actual),
      ).not.toThrow();
      expect(() =>
        LexicalAssert.assertStructuralEquals(tokenizer, expected, actual),
      ).not.toThrow();
    }
  });

  it('supports expect.extend({ toEqualStructurally }) matcher', () => {
    expect('public class Foo{public void bar(){}}').toEqualStructurally(
      'public class Foo {\n    public void bar() {}\n}',
    );

    expect('select a,b from tbl').toEqualStructurally(
      'SELECT\n  a,\n  b\nFROM tbl',
      Tokenizer.SQL,
    );

    expect('public class Bar {}').not.toEqualStructurally(
      'public class Foo {}',
    );

    const failureResult = toEqualStructurally.call(
      undefined,
      'public class Bar {}',
      'public   class  Foo  { }',
    );
    expect(failureResult.pass).toBe(false);
    expect(failureResult.expected).toBe('public   class  Foo  { }');
    expect(failureResult.actual).toBe('public   class  Bar  { }');
    expect(failureResult.message()).toContain('Expected strings to be structurally equal');
  });

  it('supports C# numeric literals, verbatim identifiers, verbatim strings, and nested generics', () => {
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.CSHARP,
        '1_000.50m',
        '1_000 . 50m',
      ),
    ).toThrow(StructuralAssertionError);

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.CSHARP,
        'string @class',
        'string @ class',
      ),
    ).toThrow(StructuralAssertionError);

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.CSHARP,
        'Dictionary<string, List<int>> map = new() { ["root"] = @"C:\\temp\\" };',
        'Dictionary<string, List<int> > map = new ( ) { [ "root" ] = @"C:\\temp\\" } ;',
      ),
    ).not.toThrow();
  });

  it('distinguishes multi-character operators in JAVA_CODE while preserving generic spacing', () => {
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        'a++ + b',
        'a+++b',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        'a-- - b',
        'a---b',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        'List<List<String>> x = new ArrayList<>();',
        'List<List<String> > x = new ArrayList< >();',
      ),
    ).not.toThrow();

    for (const [expected, actual] of [
      ['a++ + b', 'a + ++b'],
      ['a-- - b', 'a - --b'],
      ['x -> x += 1', 'x - > x + = 1'],
      ['Foo::bar', 'Foo : : bar'],
      ['void f(String... args)', 'void f(String . . . args)'],
      ['x >>>= 1', 'x >> >= 1'],
    ] as const) {
      expect(() =>
        LexicalAssert.assertStructuralEquals(
          Tokenizer.JAVA_CODE,
          expected,
          actual,
        ),
      ).toThrow(StructuralAssertionError);
    }
  });

  it('distinguishes multi-character operators in CSHARP and SQL', () => {
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.CSHARP,
        'a++ + b',
        'a+++b',
      ),
    ).not.toThrow();

    for (const [expected, actual] of [
      ['a++ + b', 'a + ++b'],
      ['x ??= y', 'x ? ?= y'],
      ['user?.Name', 'user ? . Name'],
      ['arr[0..5]', 'arr[0 . . 5]'],
      ['obj.Prop != v', 'obj.Prop! = v'],
    ] as const) {
      expect(() =>
        LexicalAssert.assertStructuralEquals(
          Tokenizer.CSHARP,
          expected,
          actual,
        ),
      ).toThrow(StructuralAssertionError);
    }

    for (const [expected, actual] of [
      ['SELECT * FROM t WHERE a <> b', 'SELECT * FROM t WHERE a < > b'],
      ['SELECT * FROM t WHERE a != b', 'SELECT * FROM t WHERE a ! = b'],
      ['SELECT * FROM t WHERE a >= b', 'SELECT * FROM t WHERE a > = b'],
      [
        "SELECT a || b, c::int, j->>'k'",
        "SELECT a | | b, c : : int, j -> > 'k'",
      ],
    ] as const) {
      expect(() =>
        LexicalAssert.assertStructuralEquals(Tokenizer.SQL, expected, actual),
      ).toThrow(StructuralAssertionError);
    }

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.SQL_IGNORING_COMMENTS,
        'SELECT * FROM t WHERE a <= b',
        'SELECT * FROM t WHERE a < = b',
      ),
    ).toThrow(StructuralAssertionError);
  });

  it('handles apostrophes and quotes inside comments without swallowing subsequent code', () => {
    const expected = [
      "// new defect just dropp'd",
      'int a = 1 + 2;',
      "// it's still tokenizing code between comments",
      "char c = 'x';",
    ].join('\n');

    const actualFormatted = [
      "//   new   defect   just   dropp'd",
      'int a=1+2;',
      "// it's still tokenizing code between comments",
      "char c='x';",
    ].join('\n');

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        expected,
        actualFormatted,
      ),
    ).not.toThrow();
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.CSHARP,
        expected,
        actualFormatted,
      ),
    ).not.toThrow();

    const actualCodeMismatch = [
      "// new defect just dropp'd",
      'int a = 1 + 3;',
      "// it's still tokenizing code between comments",
      "char c = 'x';",
    ].join('\n');
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        expected,
        actualCodeMismatch,
      ),
    ).toThrow(StructuralAssertionError);

    const actualCommentMismatch = [
      "// old defect just dropp'd",
      'int a = 1 + 2;',
      "// it's still tokenizing code between comments",
      "char c = 'x';",
    ].join('\n');
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        expected,
        actualCommentMismatch,
      ),
    ).toThrow(StructuralAssertionError);
  });

  it('handles escaped quotes, comment markers inside strings, and Java text blocks', () => {
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        'String s = "hello \\"world\\" // not a comment";',
        'String s="hello \\"world\\" // not a comment";',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        'String s = "hello \\"world\\"";',
        'String s = "hello \\"there\\"";',
      ),
    ).toThrow(StructuralAssertionError);

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JSON,
        '{ "msg": "say \\"hi\\"" }',
        '{"msg":"say \\"hi\\""}',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.JAVA_CODE,
        'String q = """\n    // don\'t tokenize inside text block\n    """;',
        'String q="""\n    // don\'t tokenize inside text block\n    """;',
      ),
    ).not.toThrow();
  });

  it('supports TypeScript generics, template literals, RegExp literals, private fields, and operators', () => {
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.TYPESCRIPT,
        'type Box<T> = Promise<Record<string, Array<T>>>;',
        'type Box<T>=Promise<Record<string,Array<T> > >;',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.TYPESCRIPT,
        'const w = flag ? .5 : a++ + b;',
        'const w=flag?.5:a+++b;',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.TYPESCRIPT,
        'const msg = `Hello, ${user.name ?? `guest_${id}`}!`;',
        'const msg=`Hello, ${ user.name ?? `guest_${ id }` }!`;',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.TYPESCRIPT,
        'const msg = `Hello, ${name}!`;',
        'const msg = `Hello,   ${name}!`;',
      ),
    ).toThrow(StructuralAssertionError);

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.TYPESCRIPT,
        'const ok = !/don\'t|["\']/gi.test(s); const r = total! / 2; const tag = \'<a/>\';',
        'const ok=!/don\'t|["\']/gi.test(s);const r=total!/2;const tag=\'<a/>\';',
      ),
    ).not.toThrow();

    for (const [expected, actual] of [
      ['this.#count', 'this.# count'],
      ['1_000.5', '1_000 . 5'],
      ['a === b', 'a == = b'],
      ['user?.name', 'user ? . name'],
      ['a++ + b', 'a + ++b'],
    ] as const) {
      expect(() =>
        LexicalAssert.assertStructuralEquals(
          Tokenizer.TYPESCRIPT,
          expected,
          actual,
        ),
      ).toThrow(StructuralAssertionError);
    }
  });

  it('tracks Python logical indentation, continuations, comments, triple-quoted strings, and operators', () => {
    // 2-space vs 4-space indentation and tabs vs spaces normalize to the same logical levels
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        'if cond:\n    do_a()\n    do_b()\n',
        'if cond:\n  do_a()\n  do_b()',
      ),
    ).not.toThrow();

    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        'if cond:\n    do_a()\n    do_b()',
        'if cond:\n\tdo_a()\n\tdo_b()\n',
      ),
    ).not.toThrow();

    // Wrong dedent fails and reformats cleanly
    const indentedExpected = 'if cond:\n    do_a()\n    do_b()';
    const dedentedActual = 'if cond:\n    do_a()\ndo_b()';
    let dedentErr: unknown;
    try {
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        indentedExpected,
        dedentedActual,
      );
    } catch (err) {
      dedentErr = err;
    }
    expect(dedentErr).toBeInstanceOf(StructuralAssertionError);
    expect((dedentErr as StructuralAssertionError).actual).toBe(dedentedActual);

    // Wrong over-indent fails and reformats cleanly
    let overIndentErr: unknown;
    try {
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        dedentedActual,
        indentedExpected,
      );
    } catch (err) {
      overIndentErr = err;
    }
    expect(overIndentErr).toBeInstanceOf(StructuralAssertionError);
    expect((overIndentErr as StructuralAssertionError).actual).toBe(
      indentedExpected,
    );

    // Inconsistent dedent (2 spaces inside a 4-space block) fails
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        'if a:\n    if b:\n        x = 1\n    y = 2',
        'if a:\n    if b:\n        x = 1\n  y = 2',
      ),
    ).toThrow(StructuralAssertionError);

    // Split logical line fails, while explicit and parenthesized continuations match
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        'return x',
        'return\nx',
      ),
    ).toThrow(StructuralAssertionError);
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        'return x',
        'return \\\n    x',
      ),
    ).not.toThrow();
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        'total = (a + b)',
        'total = (\n    a\n    + b\n)',
      ),
    ).not.toThrow();

    // Comments with apostrophes, blank lines, trailing newline at EOF, and triple-quoted strings
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        '# new defect just dropp\'d\ndef f():\n    s = """a   b"""\n    return s\n',
        '#   new   defect   just   dropp\'d\n\ndef f():\n  s = """a   b"""\n  return s',
      ),
    ).not.toThrow();
    expect(() =>
      LexicalAssert.assertStructuralEquals(
        Tokenizer.PYTHON,
        's = """a b"""',
        's = """a   b"""',
      ),
    ).toThrow(StructuralAssertionError);

    // Multi-character operators must stay atomic
    for (const [expected, actual] of [
      ['a := b', 'a : = b'],
      ['a // b', 'a / / b'],
      ['a ** b', 'a * * b'],
      ['a >> b', 'a > > b'],
    ] as const) {
      expect(() =>
        LexicalAssert.assertStructuralEquals(
          Tokenizer.PYTHON,
          expected,
          actual,
        ),
      ).toThrow(StructuralAssertionError);
    }
  });
});
