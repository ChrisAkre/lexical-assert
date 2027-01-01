# Lexical Assert

A structural, offset-aware code comparison utility for Java and JavaScript/TypeScript, powered by the Myers diff algorithm.

`LexicalAssert` solves the classic problem of unit testing code generators and complex multi-line strings: **How do you verify the structure and content of generated code without making your tests brittle to whitespace, indentation, or visual formatting?**

Standard string equality (`assertEquals` / `expect(...).toBe(...)`) fails if the indentation changes by a single space. Stripping all whitespace makes the test pass, but completely destroys the readability of the failure output when things actually go wrong.

`LexicalAssert` gives you the best of both worlds:
1. **Structural Comparison**: It tokenizes your code (ignoring formatting whitespace) to perform a robust semantic comparison. `a.b` equals `a  .  b`.
2. **Beautiful Diffs**: When a mismatch occurs, it uses Myers diffing to surgically splice the *actual* differing tokens into the *expected* string's character offsets. Your test failure output preserves all of your expected visual spacing, indentation, and line breaks, making it effortless to read in your IDE or test runner's diff viewer.

## Installation

### Java (Maven)

Add the dependency to your `pom.xml` (usually in the `test` scope):

```xml
<dependency>
    <groupId>dev.akre.test</groupId>
    <artifactId>lexical-assert</artifactId>
    <version>0.1.4</version>
    <scope>test</scope>
</dependency>
```

### JavaScript / TypeScript (npm)

```bash
npm install --save-dev lexical-assert
```

## Usage

### Basic Assertion

#### Java

```java
import dev.akre.test.LexicalAssert;
import dev.akre.test.Tokenizer;
import org.junit.jupiter.api.Test;

public class CodeGenTest {
    @Test
    public void testGeneratedCode() {
        // You can format your expected string however you want for readability
        String expected = """
            public class Foo {
                public void bar() {}
            }""";

        String generatedCode = "public class Foo {public void bar(){}}";

        // This passes! The tokens match, ignoring the whitespace differences.
        LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, generatedCode);
    }
}
```

#### JavaScript / TypeScript

```ts
import { LexicalAssert, Tokenizer } from 'lexical-assert';

const expected = `
public class Foo {
    public void bar() {}
}`;

const generatedCode = 'public class Foo {public void bar(){}}';

// Passes! Tokens match while ignoring whitespace differences.
LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, generatedCode);

// Fluent AssertJ-style API
LexicalAssert.assertThatStructurally(generatedCode)
  .usingTokenizer(Tokenizer.JAVA_CODE)
  .isEqualTo(expected);
```

#### Vitest / Jest Matcher

```ts
import { expect } from 'vitest'; // or @jest/globals
import { Tokenizer, toEqualStructurally } from 'lexical-assert';

expect.extend({ toEqualStructurally });

expect('select id,name from users').toEqualStructurally(
  `SELECT
     id,
     name
   FROM users`,
  Tokenizer.SQL,
);
```

### The "Smart Diff" in Action

When a test fails, `LexicalAssert` throws an `AssertionFailedError` in Java (from `opentest4j`, integrating with IntelliJ, Eclipse, and VSCode diff viewers) or a `StructuralAssertionError` (with `expected`, `actual`, and `showDiff: true`) in JavaScript/TypeScript.

```java
String expected = """
    public class Foo {
        public void bar() {}
    }""";

String actual = "public class Bar {public void baz(){}}";

LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, actual);
```

**The resulting diff viewer will show:**
```diff
- public class Foo {
-     public void bar() {}
+ public class Bar {
+     public void baz() {}
  }
```
*Notice how the actual tokens (`Bar`, `baz`) are spliced into the expected formatting!*

## Built-in Tokenizers

The library comes with several pre-configured tokenizers out of the box:

*   **`Tokenizer.JAVA_CODE`**: Handles strings, characters, decimal numbers, standard identifiers, and symbols.
*   **`Tokenizer.JSON`**: Tailored for JSON payloads. Treats `-` and `.` as distinct punctuation to maintain strict structural bounds.
*   **`Tokenizer.SQL`**: Tailored for ANSI SQL. Handles `'...'` strings (with `''` escapes), `""` quoted identifiers, and standard symbols. Unquoted identifiers are compared case-insensitively.
*   **`Tokenizer.SQL_IGNORING_COMMENTS`**: Same as `Tokenizer.SQL`, while ignoring `-- ...` and `/* ... */` SQL comments.
*   **`Tokenizer.CSHARP`**: Tailored for C# source code. Handles regular, verbatim (`@"..."`), interpolated (`$"..."`, `$@"..."`), UTF-8 (`"..."u8`), and raw (`"""..."""`) string literals, verbatim identifiers (`@class`), numeric literals with `_` separators and suffixes (`1_000.50m`), and standard symbols.
*   **`Tokenizer.TYPESCRIPT`**: Tailored for TypeScript and JavaScript source code. Handles single- and double-quoted strings, nested interpolated template literals (`` `...${expr}...` ``), context-sensitive RegExp literals (`/pattern/flags`), comments, private identifiers (`#field`), numeric literals (`1_000.5`, `.5`, `0xffn`), and multi-character TS/JS operators (`===`, `=>`, `?.`, `??=`, `...`, etc.).
*   **`Tokenizer.PYTHON`**: Tailored for Python source code. Tracks logical block indentation and line breaks outside brackets (normalizing indent width, e.g., 2-space vs. 4-space), ignores formatting whitespace inside `(...)`, `[...]`, `{...}` and `\` continuations, sub-tokenizes `#` comments safely, preserves string whitespace (including triple-quoted and `r`/`f`/`b`/`u` prefixed strings), and groups Python multi-character operators (`:=`, `//`, `**`, `->`, `...`, etc.).

### Custom Tokenizers

You can easily create your own tokenizer using regex. The tokenizer must capture semantic tokens (words, symbols, strings) and ignore the whitespace between them.

**Java:**
```java
Tokenizer customTokenizer = Tokenizer.ofRegex(
    "(?x) [a-zA-Z0-9]+ | [^a-zA-Z0-9\\s]"
);
```

**JavaScript / TypeScript:**
```ts
const customTokenizer = Tokenizer.ofRegex(/[a-zA-Z0-9]+|[^a-zA-Z0-9\s]/g);
```

## License
Apache License 2.0
