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
}
