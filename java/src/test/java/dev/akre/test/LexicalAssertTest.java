package dev.akre.test;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

public class LexicalAssertTest {

    @Test
    public void testDecimal() {
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "2.5", "2 . 5"));

    }

    @Test
    public void testSuccessfulComparison() {
        String expected = "public   class  Foo  { }";
        String actual = "public class Foo {}";
        
        // Should not throw
        LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, actual);
    }

    @Test
    public void testFailingComparisonPreservesFormatting() {
        String expected = "public   class  Foo  { }";
        String actual = "public class Bar {}";

        AssertionFailedError error = assertThrows(AssertionFailedError.class, () -> {
            LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, actual);
        });

        // The actual value in the error should have preserved the expected string's visual spacing
        // but swapped 'Foo' for 'Bar'
        assertEquals("public   class  Bar  { }", error.getActual().getValue());
        assertEquals(expected, error.getExpected().getValue());
    }

    @Test
    public void testReformatActual() {
        String expected = "a.b (  c  )";
        String actual = "a . b(c)";
        
        String reformatted = LexicalAssert.reformatActual(Tokenizer.JAVA_CODE, expected, actual);
        
        // Should match exactly because they are structurally identical
        assertEquals(expected, reformatted);
    }

    @Test
    public void testInsertion() {
        String expected = "[a c d]";
        String actual = "[a b c d]";
        String reformatted = LexicalAssert.reformatActual(Tokenizer.JAVA_CODE, expected, actual);

        assertEquals(actual, reformatted);
    }

    @Test
    public void testMultilineInsertion() {
        String expected = "SELECT id, phone\nFROM users";
        String actual = "SELECT id,phone, email FROM users";
        String reformatted = LexicalAssert.reformatActual(Tokenizer.JAVA_CODE, expected, actual);

        assertEquals("SELECT id, phone, email\nFROM users", reformatted);
    }


    @Test
    public void testAssertJFluentApi() {
        String actual = "select first,last from users";
        String expected = "SELECT\n" +
                          "  first,\n" +
                          "  last\n" +
                          "FROM\n" +
                          "  users";

        LexicalAssert.assertThatStructurally(actual)
                .usingTokenizer(Tokenizer.SQL)
                .isEqualTo(expected);
    }

    @Test
    public void testCSharpNumericLiteralAndVerbatimIdentifier() {
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "1_000.50m", "1_000 . 50m"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "string @class", "string @ class"));
    }

    @Test
    public void testCSharpVerbatimStringWithTrailingBackslashAndGenerics() {
        String expected = "Dictionary<string, List<int>> map = new() { [\"root\"] = @\"C:\\temp\\\" };";
        String actual = "Dictionary<string, List<int> > map = new ( ) { [ \"root\" ] = @\"C:\\temp\\\" } ;";
        LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, expected, actual);
    }

    @Test
    public void testJavaMultiCharOperators() {
        // Maximal munch: a+++b is lexed as (a++) + b
        LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "a++ + b", "a+++b");
        LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "a-- - b", "a---b");
        // Diamond and nested generics still ignore internal whitespace
        LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "List<List<String>> x = new ArrayList<>();", "List<List<String> > x = new ArrayList< >();");

        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "a++ + b", "a + ++b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "a-- - b", "a - --b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "x -> x += 1", "x - > x + = 1"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "Foo::bar", "Foo : : bar"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "void f(String... args)", "void f(String . . . args)"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, "x >>>= 1", "x >> >= 1"));
    }

    @Test
    public void testCSharpMultiCharOperators() {
        LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "a++ + b", "a+++b");

        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "a++ + b", "a + ++b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "x ??= y", "x ? ?= y"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "user?.Name", "user ? . Name"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "arr[0..5]", "arr[0 . . 5]"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, "obj.Prop != v", "obj.Prop! = v"));
    }

    @Test
    public void testSqlMultiCharOperators() {
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.SQL, "SELECT * FROM t WHERE a <> b", "SELECT * FROM t WHERE a < > b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.SQL, "SELECT * FROM t WHERE a != b", "SELECT * FROM t WHERE a ! = b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.SQL, "SELECT * FROM t WHERE a >= b", "SELECT * FROM t WHERE a > = b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.SQL, "SELECT a || b, c::int, j->>'k'", "SELECT a | | b, c : : int, j -> > 'k'"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.SQL_IGNORING_COMMENTS, "SELECT * FROM t WHERE a <= b", "SELECT * FROM t WHERE a < = b"));
    }

    @Test
    public void testCommentsWithApostrophesAndQuotes() {
        String expected = "// new defect just dropp'd\n" +
                          "int a = 1 + 2;\n" +
                          "// it's still tokenizing code between comments\n" +
                          "char c = 'x';";
        String actualFormatted = "//   new   defect   just   dropp'd\n" +
                                 "int a=1+2;\n" +
                                 "// it's still tokenizing code between comments\n" +
                                 "char c='x';";
        LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, actualFormatted);
        LexicalAssert.assertStructuralEquals(Tokenizer.CSHARP, expected, actualFormatted);

        // Changing code between two apostrophe-containing comments must fail
        String actualCodeMismatch = "// new defect just dropp'd\n" +
                                    "int a = 1 + 3;\n" +
                                    "// it's still tokenizing code between comments\n" +
                                    "char c = 'x';";
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, actualCodeMismatch));

        // Changing comment text must also still fail
        String actualCommentMismatch = "// old defect just dropp'd\n" +
                                       "int a = 1 + 2;\n" +
                                       "// it's still tokenizing code between comments\n" +
                                       "char c = 'x';";
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expected, actualCommentMismatch));
    }

    @Test
    public void testEscapedQuotesAndJavaTextBlocks() {
        LexicalAssert.assertStructuralEquals(
                Tokenizer.JAVA_CODE,
                "String s = \"hello \\\"world\\\" // not a comment\";",
                "String s=\"hello \\\"world\\\" // not a comment\";");
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(
                        Tokenizer.JAVA_CODE,
                        "String s = \"hello \\\"world\\\"\";",
                        "String s = \"hello \\\"there\\\"\";"));

        LexicalAssert.assertStructuralEquals(
                Tokenizer.JSON,
                "{ \"msg\": \"say \\\"hi\\\"\" }",
                "{\"msg\":\"say \\\"hi\\\"\"}");

        String expectedTextBlock = "String q = \"\"\"\n    // don't tokenize inside text block\n    \"\"\";";
        String actualTextBlock = "String q=\"\"\"\n    // don't tokenize inside text block\n    \"\"\";";
        LexicalAssert.assertStructuralEquals(Tokenizer.JAVA_CODE, expectedTextBlock, actualTextBlock);
    }

    @Test
    public void testTypeScriptTokenizer() {
        // Nested generics, optional chaining, ternary leading-dot float, and maximal munch
        LexicalAssert.assertStructuralEquals(
                Tokenizer.TYPESCRIPT,
                "type Box<T> = Promise<Record<string, Array<T>>>;",
                "type Box<T>=Promise<Record<string,Array<T> > >;");
        LexicalAssert.assertStructuralEquals(
                Tokenizer.TYPESCRIPT,
                "const w = flag ? .5 : a++ + b;",
                "const w=flag?.5:a+++b;");

        // Nested template literals ignore whitespace inside ${...} while preserving static template text
        LexicalAssert.assertStructuralEquals(
                Tokenizer.TYPESCRIPT,
                "const msg = `Hello, ${user.name ?? `guest_${id}`}!`;",
                "const msg=`Hello, ${ user.name ?? `guest_${ id }` }!`;");
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(
                        Tokenizer.TYPESCRIPT,
                        "const msg = `Hello, ${name}!`;",
                        "const msg = `Hello,   ${name}!`;"));

        // RegExp literals containing quotes/apostrophes vs division after non-null assertion
        LexicalAssert.assertStructuralEquals(
                Tokenizer.TYPESCRIPT,
                "const ok = !/don't|[\"']/gi.test(s); const r = total! / 2; const tag = '<a/>';",
                "const ok=!/don't|[\"']/gi.test(s);const r=total!/2;const tag='<a/>';");

        // Private identifiers, numeric literals, strict equality, and increment regrouping mismatches
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.TYPESCRIPT, "this.#count", "this.# count"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.TYPESCRIPT, "1_000.5", "1_000 . 5"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.TYPESCRIPT, "a === b", "a == = b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.TYPESCRIPT, "user?.name", "user ? . name"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.TYPESCRIPT, "a++ + b", "a + ++b"));
    }

    @Test
    public void testPythonTokenizer() {
        // 2-space vs 4-space indentation and tabs vs spaces normalize to the same logical levels
        LexicalAssert.assertStructuralEquals(
                Tokenizer.PYTHON,
                "if cond:\n    do_a()\n    do_b()\n",
                "if cond:\n  do_a()\n  do_b()");
        LexicalAssert.assertStructuralEquals(
                Tokenizer.PYTHON,
                "if cond:\n    do_a()\n    do_b()",
                "if cond:\n\tdo_a()\n\tdo_b()\n");

        // Wrong dedent fails and reformats cleanly
        String indentedExpected = "if cond:\n    do_a()\n    do_b()";
        String dedentedActual = "if cond:\n    do_a()\ndo_b()";
        AssertionFailedError dedentErr = assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, indentedExpected, dedentedActual));
        assertEquals(dedentedActual, dedentErr.getActual().getValue());

        // Wrong over-indent fails and reformats cleanly
        AssertionFailedError overIndentErr = assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, dedentedActual, indentedExpected));
        assertEquals(indentedExpected, overIndentErr.getActual().getValue());

        // Inconsistent dedent (2 spaces inside a 4-space block) fails
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(
                        Tokenizer.PYTHON,
                        "if a:\n    if b:\n        x = 1\n    y = 2",
                        "if a:\n    if b:\n        x = 1\n  y = 2"));

        // Split logical line fails, while explicit and parenthesized continuations match
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, "return x", "return\nx"));
        LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, "return x", "return \\\n    x");
        LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, "total = (a + b)", "total = (\n    a\n    + b\n)");

        // Comments with apostrophes, blank lines, trailing newline at EOF, and triple-quoted strings
        LexicalAssert.assertStructuralEquals(
                Tokenizer.PYTHON,
                "# new defect just dropp'd\ndef f():\n    s = \"\"\"a   b\"\"\"\n    return s\n",
                "#   new   defect   just   dropp'd\n\ndef f():\n  s = \"\"\"a   b\"\"\"\n  return s");
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(
                        Tokenizer.PYTHON,
                        "s = \"\"\"a b\"\"\"",
                        "s = \"\"\"a   b\"\"\""));

        // Multi-character operators must stay atomic
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, "a := b", "a : = b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, "a // b", "a / / b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, "a ** b", "a * * b"));
        assertThrows(AssertionFailedError.class,
                () -> LexicalAssert.assertStructuralEquals(Tokenizer.PYTHON, "a >> b", "a > > b"));
    }
}
