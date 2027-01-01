package dev.akre.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interface for breaking text into semantic tokens with offset tracking.
 */
public interface Tokenizer {
    interface TokenFactory {
        Token create(String value, int start, int end);
    }

    List<Token> tokenize(String text);

    static Tokenizer ofRegex(String regex) {
        return ofRegex(Pattern.compile(regex));
    }

    static Tokenizer ofRegex(Pattern regex) {
        return ofRegex(regex, SimpleToken::new);
    }

    static Tokenizer ofRegexUnquotedCaseInsensitive(String regex) {
        return ofRegexUnquotedCaseInsensitive(Pattern.compile(regex));
    }

    static Tokenizer ofRegexUnquotedCaseInsensitive(Pattern regex) {
        return ofRegex(regex, UnquotedCaseInsensitiveToken::new);
    }

    static Tokenizer ofRegex(Pattern regex, TokenFactory factory) {
        return s -> {
            List<Token> tokens = new ArrayList<>();
            Matcher m = regex.matcher(s);
            while (m.find()) {
                tokens.add(factory.create(m.group(), m.start(), m.end()));
            }
            return tokens;
        };
    }

    /**
     * Represents a single semantic token with its position in the source text.
     */
    abstract class Token implements Comparable<Token> {
        private final String text;
        private final int startOffset;
        private final int endOffset;

        public Token(String text, int startOffset, int endOffset) {
            this.text = text;
            this.startOffset = startOffset;
            this.endOffset = endOffset;
        }

        public String text() { return text; }
        public int startOffset() { return startOffset; }
        public int endOffset() { return endOffset; }

        @Override
        public boolean equals(Object other) {
            return this == other || (other instanceof Token && this.compareTo((Token) other) == 0);
        }

        @Override
        public int hashCode() {
            return text.toLowerCase().hashCode();
        }

        @Override
        public String toString() { return text; }
    }

    /**
     * A standard case-sensitive token.
     */
    class SimpleToken extends Token {
        public SimpleToken(String text, int startOffset, int endOffset) {
            super(text, startOffset, endOffset);
        }

        @Override
        public int compareTo(Token other) {
            return this.text().compareTo(other.text());
        }
    }

    /**
     * A token that performs case-insensitive comparison for unquoted text.
     */
    class UnquotedCaseInsensitiveToken extends Token {
        public UnquotedCaseInsensitiveToken(String text, int startOffset, int endOffset) {
            super(text, startOffset, endOffset);
        }

        @Override
        public int compareTo(Token other) {
            if (quoted() || (other instanceof UnquotedCaseInsensitiveToken && ((UnquotedCaseInsensitiveToken) other).quoted())) {
                return this.text().compareTo(other.text());
            }
            return this.text().compareToIgnoreCase(other.text());
        }

        boolean quoted() {
            String t = text();
            return t.startsWith("'") || t.startsWith("\"");
        }
    }

    /**
     * A standard tokenizer for Java-like source code.
     */
    Tokenizer JAVA_CODE = TokenizerSupport.withComments(
            Pattern.compile("(?x)\n" +
            "//[^\\r\\n]*                                                                  # 1. Single-line comments\n" +
            "|                                                                             # OR\n" +
            "/\\*[\\s\\S]*?(?:\\*/|$)                                                      # 2. Multi-line comments\n" +
            "|                                                                             # OR\n" +
            "\"\"\"[\\s\\S]*?\"\"\"                                                        # 3. Text blocks (Java 15+)\n" +
            "|                                                                             # OR\n" +
            "\"(?:\\\\[^\\r\\n]|[^\"\\\\\\r\\n])*\"                                        # 4. Strings (Double quotes)\n" +
            "|                                                                             # OR\n" +
            "'(?:\\\\[^\\r\\n]|[^'\\\\\\r\\n])*'                                           # 5. Characters (Single quotes)\n" +
            "|                                                                             # OR\n" +
            "[0-9]+\\.[0-9]+                                                               # 6. Decimal Numbers\n" +
            "|                                                                             # OR\n" +
            "[a-zA-Z0-9_$]+                                                                # 7. Words (Identifiers, Numbers, Keywords)\n" +
            "|                                                                             # OR\n" +
            ">>>=|<<=|>>=|\\.\\.\\.|->|::|==|!=|<=|>=|&&|\\|\\||\\+\\+|--|<<|\\+=|-=|\\*=|/=|&=|\\|=|\\^=|%=  # 8. Multi-char operators (excluding >> and >>> for nested generics)\n" +
            "|                                                                             # OR\n" +
            "[^a-zA-Z0-9_$\\s]                                                             # 9. Symbols (Everything else except whitespace)"),
            "//",
            SimpleToken::new
    );

    /**
     * A tokenizer for JSON data.
     */
    Tokenizer JSON = Tokenizer.ofRegex(
            Pattern.compile("(?x)\n" +
            "\"(?:\\\\[^\\r\\n]|[^\"\\\\\\r\\n])*\"     # 1. Strings\n" +
            "|                                          # OR\n" +
            "[a-zA-Z0-9_]+                              # 2. Words (Integers, true, false, null)\n" +
            "|                                          # OR\n" +
            "[^a-zA-Z0-9_\\s]                           # 3. Symbols ({}, [], :, ,, ., -)")
    );

    /**
     * A tokenizer for ANSI SQL.
     */
    Tokenizer SQL = TokenizerSupport.withComments(
            Pattern.compile("(?x)\n" +
            "--[^\\r\\n]*                               # 1. Single-line comments\n" +
            "|                                          # OR\n" +
            "/\\*[\\s\\S]*?(?:\\*/|$)                   # 2. Multi-line comments\n" +
            "|                                          # OR\n" +
            "'(?:''|[^'])*'                             # 3. Strings (Single quotes, escaped via '')\n" +
            "|                                          # OR\n" +
            "\"(?:\"\"|[^\"])*\"                        # 4. Quoted Identifiers (Double quotes)\n" +
            "|                                          # OR\n" +
            "[a-zA-Z0-9_]+                              # 5. Words (Identifiers, Numbers, Keywords)\n" +
            "|                                          # OR\n" +
            "<=>|->>|<>|!=|<=|>=|\\|\\||::|->|:=|=>     # 6. Multi-char operators\n" +
            "|                                          # OR\n" +
            "[^a-zA-Z0-9_\\s]                           # 7. Symbols (Operators, Punctuation)"),
            "--",
            UnquotedCaseInsensitiveToken::new
    );

    /**
     * A tokenizer for ANSI SQL that ignores comments.
     */
    Tokenizer SQL_IGNORING_COMMENTS = s -> {
        List<Token> tokens = new ArrayList<>();
        Matcher m = Pattern.compile("(?x)\n" +
                "--[^\\r\\n]*                          # Single-line comment\n" +
                "|                                     # OR\n" +
                "/\\*[\\s\\S]*?(?:\\*/|$)              # Multi-line comment\n" +
                "|                                     # OR\n" +
                "'(?:''|[^'])*'                        # 1. Strings (Single quotes, escaped via '')\n" +
                "|                                     # OR\n" +
                "\"(?:\"\"|[^\"])*\"                   # 2. Quoted Identifiers (Double quotes)\n" +
                "|                                     # OR\n" +
                "[a-zA-Z0-9_]+                         # 3. Words (Identifiers, Numbers, Keywords)\n" +
                "|                                     # OR\n" +
                "<=>|->>|<>|!=|<=|>=|\\|\\||::|->|:=|=>  # 4. Multi-char operators\n" +
                "|                                     # OR\n" +
                "[^a-zA-Z0-9_\\s]                      # 5. Symbols (Operators, Punctuation)").matcher(s);
        while (m.find()) {
            String group = m.group();
            if (group.startsWith("--") || group.startsWith("/*")) {
                continue;
            }
            tokens.add(new UnquotedCaseInsensitiveToken(group, m.start(), m.end()));
        }
        return tokens;
    };

    /**
     * A tokenizer for C# source code.
     */
    Tokenizer CSHARP = TokenizerSupport.withComments(
            Pattern.compile("(?x)\n" +
            "//[^\\r\\n]*                                                       # 1. Single-line comments\n" +
            "|                                                                  # OR\n" +
            "/\\*[\\s\\S]*?(?:\\*/|$)                                           # 2. Multi-line comments\n" +
            "|                                                                  # OR\n" +
            "\\$*\"\"\"[\\s\\S]*?\"\"\"                                          # 3. Raw string literals (C# 11+)\n" +
            "|                                                                  # OR\n" +
            "(?:\\$@|@\\$)\"(?:\"\"|[^\"])*\"                                    # 4. Interpolated verbatim strings\n" +
            "|                                                                  # OR\n" +
            "@\"(?:\"\"|[^\"])*\"                                               # 5. Verbatim strings\n" +
            "|                                                                  # OR\n" +
            "\\$\"(?:\\\\[^\\r\\n]|[^\"\\\\\\r\\n])*\"                          # 6. Interpolated regular strings\n" +
            "|                                                                  # OR\n" +
            "\"(?:\\\\[^\\r\\n]|[^\"\\\\\\r\\n])*\"(?:u8|U8)?                   # 7. Regular and UTF-8 strings\n" +
            "|                                                                  # OR\n" +
            "'(?:\\\\[^\\r\\n]|[^'\\\\\\r\\n])*'                                # 8. Character literals\n" +
            "|                                                                  # OR\n" +
            "@[a-zA-Z_][a-zA-Z0-9_]*                                           # 9. Verbatim identifiers\n" +
            "|                                                                  # OR\n" +
            "[0-9][0-9_]*\\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[fFdDmM]?          # 10. Decimal / floating-point literals\n" +
            "|                                                                  # OR\n" +
            "[a-zA-Z0-9_]+                                                      # 11. Words (Identifiers, Numbers, Keywords)\n" +
            "|                                                                  # OR\n" +
            ">>>=|<<=|>>=|\\?\\?=|=>|->|::|\\.\\.|\\?\\.|\\?\\?|==|!=|<=|>=|&&|\\|\\||\\+\\+|--|<<|\\+=|-=|\\*=|/=|%=|&=|\\|=|\\^=  # 12. Multi-char operators\n" +
            "|                                                                  # OR\n" +
            "[^a-zA-Z0-9_\\s]                                                   # 13. Symbols (Operators, Punctuation)"),
            "//",
            SimpleToken::new
    );

    /**
     * A tokenizer for TypeScript and JavaScript source code.
     */
    Tokenizer TYPESCRIPT = TokenizerSupport.typescript();

    /**
     * A tokenizer for Python source code that tracks logical indentation and line breaks.
     */
    Tokenizer PYTHON = TokenizerSupport.python();
}

final class TokenizerSupport {
    private static final Pattern COMMENT_BODY_PATTERN = Pattern.compile("[a-zA-Z0-9_]+|[^a-zA-Z0-9_\\s]");

    private static final Set<String> TS_REGEX_PRECEDING_KEYWORDS = new HashSet<>(Arrays.asList(
            "return", "throw", "case", "typeof", "void", "delete", "await",
            "yield", "in", "of", "instanceof", "new", "else", "do"
    ));

    // Omit >-prefixed operators (>>, >>>, >=, >>=, >>>=) like ts.Scanner so generic
    // declarations such as `type Box<T>=...` and `type Foo<T=Array<U>>=...` match spaced forms.
    private static final String[] TS_MULTI_CHAR_OPS = new String[] {
            "===", "!==", "...", "<<=", "**=", "&&=", "||=", "??=",
            "=>", "==", "!=", "<=", "&&", "||", "??",
            "++", "--", "**", "<<", "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^="
    };

    private static final Pattern TS_NUMBER_PATTERN = Pattern.compile(
            "0[xX][0-9a-fA-F][0-9a-fA-F_]*n?" +
            "|0[bB][01][01_]*n?" +
            "|0[oO][0-7][0-7_]*n?" +
            "|[0-9][0-9_]*\\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?" +
            "|\\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?" +
            "|[0-9][0-9_]*(?:[eE][+-]?[0-9_]+|n)?"
    );

    private TokenizerSupport() {}

    static Tokenizer withComments(
            final Pattern outerRegex,
            final String lineCommentPrefix,
            final Tokenizer.TokenFactory factory) {
        return s -> {
            List<Tokenizer.Token> tokens = new ArrayList<>();
            Matcher m = outerRegex.matcher(s);
            while (m.find()) {
                String group = m.group();
                int start = m.start();
                int end = m.end();
                if (group.startsWith(lineCommentPrefix)) {
                    int prefixLen = lineCommentPrefix.length();
                    tokens.add(factory.create(lineCommentPrefix, start, start + prefixLen));
                    appendCommentBodyTokens(tokens, group.substring(prefixLen), start + prefixLen, factory);
                } else if (group.startsWith("/*")) {
                    tokens.add(factory.create("/*", start, start + 2));
                    if (group.length() >= 4 && group.endsWith("*/")) {
                        appendCommentBodyTokens(tokens, group.substring(2, group.length() - 2), start + 2, factory);
                        tokens.add(factory.create("*/", end - 2, end));
                    } else {
                        appendCommentBodyTokens(tokens, group.substring(2), start + 2, factory);
                    }
                } else {
                    tokens.add(factory.create(group, start, end));
                }
            }
            return tokens;
        };
    }

    private static void appendCommentBodyTokens(
            List<Tokenizer.Token> tokens,
            String body,
            int baseOffset,
            Tokenizer.TokenFactory factory) {
        Matcher bodyMatcher = COMMENT_BODY_PATTERN.matcher(body);
        while (bodyMatcher.find()) {
            tokens.add(factory.create(
                    bodyMatcher.group(),
                    baseOffset + bodyMatcher.start(),
                    baseOffset + bodyMatcher.end()));
        }
    }

    static Tokenizer typescript() {
        return text -> {
            List<Tokenizer.Token> tokens = new ArrayList<>();
            List<Integer> templateBraceDepths = new ArrayList<>();
            int len = text.length();
            int i = 0;
            boolean canStartRegex = true;
            boolean prevIsOperand = false;
            Matcher numMatcher = TS_NUMBER_PATTERN.matcher(text);

            while (i < len) {
                char c = text.charAt(i);

                if (isTsWhitespace(c)) {
                    i++;
                    continue;
                }

                // 1. Single-line comment
                if (c == '/' && i + 1 < len && text.charAt(i + 1) == '/') {
                    int end = i + 2;
                    while (end < len && text.charAt(end) != '\r' && text.charAt(end) != '\n') {
                        end++;
                    }
                    tokens.add(new Tokenizer.SimpleToken("//", i, i + 2));
                    appendCommentBodyTokens(tokens, text.substring(i + 2, end), i + 2, Tokenizer.SimpleToken::new);
                    i = end;
                    continue;
                }

                // 2. Multi-line comment
                if (c == '/' && i + 1 < len && text.charAt(i + 1) == '*') {
                    int closeIdx = text.indexOf("*/", i + 2);
                    tokens.add(new Tokenizer.SimpleToken("/*", i, i + 2));
                    if (closeIdx != -1) {
                        int end = closeIdx + 2;
                        appendCommentBodyTokens(tokens, text.substring(i + 2, closeIdx), i + 2, Tokenizer.SimpleToken::new);
                        tokens.add(new Tokenizer.SimpleToken("*/", closeIdx, end));
                        i = end;
                    } else {
                        appendCommentBodyTokens(tokens, text.substring(i + 2), i + 2, Tokenizer.SimpleToken::new);
                        i = len;
                    }
                    continue;
                }

                // 3. Template literal start
                if (c == '`') {
                    int[] chunk = scanTemplateChunk(text, i);
                    int chunkEnd = chunk[0];
                    boolean hasSub = chunk[1] == 1;
                    tokens.add(new Tokenizer.SimpleToken(text.substring(i, chunkEnd), i, chunkEnd));
                    if (hasSub) {
                        templateBraceDepths.add(0);
                        canStartRegex = true;
                        prevIsOperand = false;
                    } else {
                        canStartRegex = false;
                        prevIsOperand = true;
                    }
                    i = chunkEnd;
                    continue;
                }

                // 4. Braces (tracking template interpolation depth)
                if (c == '{') {
                    if (!templateBraceDepths.isEmpty()) {
                        int topIdx = templateBraceDepths.size() - 1;
                        templateBraceDepths.set(topIdx, templateBraceDepths.get(topIdx) + 1);
                    }
                    tokens.add(new Tokenizer.SimpleToken("{", i, i + 1));
                    canStartRegex = true;
                    prevIsOperand = false;
                    i++;
                    continue;
                }

                if (c == '}') {
                    if (!templateBraceDepths.isEmpty()
                            && templateBraceDepths.get(templateBraceDepths.size() - 1) == 0) {
                        int[] chunk = scanTemplateChunk(text, i);
                        int chunkEnd = chunk[0];
                        boolean hasSub = chunk[1] == 1;
                        tokens.add(new Tokenizer.SimpleToken(text.substring(i, chunkEnd), i, chunkEnd));
                        if (hasSub) {
                            canStartRegex = true;
                            prevIsOperand = false;
                        } else {
                            templateBraceDepths.remove(templateBraceDepths.size() - 1);
                            canStartRegex = false;
                            prevIsOperand = true;
                        }
                        i = chunkEnd;
                        continue;
                    }
                    if (!templateBraceDepths.isEmpty()) {
                        int topIdx = templateBraceDepths.size() - 1;
                        templateBraceDepths.set(topIdx, templateBraceDepths.get(topIdx) - 1);
                    }
                    tokens.add(new Tokenizer.SimpleToken("}", i, i + 1));
                    canStartRegex = false;
                    prevIsOperand = false;
                    i++;
                    continue;
                }

                // 5. Double-quoted and single-quoted string literals
                if (c == '"' || c == '\'') {
                    int end = scanQuotedString(text, i, c);
                    tokens.add(new Tokenizer.SimpleToken(text.substring(i, end), i, end));
                    canStartRegex = false;
                    prevIsOperand = true;
                    i = end;
                    continue;
                }

                // 6. RegExp literal (when allowed by lexical context)
                if (c == '/' && canStartRegex) {
                    int regexEnd = tryScanRegexLiteral(text, i);
                    if (regexEnd != -1) {
                        tokens.add(new Tokenizer.SimpleToken(text.substring(i, regexEnd), i, regexEnd));
                        canStartRegex = false;
                        prevIsOperand = true;
                        i = regexEnd;
                        continue;
                    }
                }

                // 7. Numeric literals (including leading-dot decimals, hex/bin/oct, separators, BigInt)
                if (isAsciiDigit(c) || (c == '.' && i + 1 < len && isAsciiDigit(text.charAt(i + 1)))) {
                    numMatcher.region(i, len);
                    if (numMatcher.lookingAt()) {
                        int end = numMatcher.end();
                        tokens.add(new Tokenizer.SimpleToken(text.substring(i, end), i, end));
                        canStartRegex = false;
                        prevIsOperand = true;
                        i = end;
                        continue;
                    }
                }

                // 8. Private identifiers (#field)
                if (c == '#' && i + 1 < len && isTsIdentStart(text.charAt(i + 1))) {
                    int end = i + 2;
                    while (end < len && isTsIdentPart(text.charAt(end))) {
                        end++;
                    }
                    tokens.add(new Tokenizer.SimpleToken(text.substring(i, end), i, end));
                    canStartRegex = false;
                    prevIsOperand = true;
                    i = end;
                    continue;
                }

                // 9. Identifiers and keywords
                if (isTsIdentStart(c)) {
                    int end = i + 1;
                    while (end < len && isTsIdentPart(text.charAt(end))) {
                        end++;
                    }
                    String ident = text.substring(i, end);
                    tokens.add(new Tokenizer.SimpleToken(ident, i, end));
                    boolean kwPrecedesRegex = TS_REGEX_PRECEDING_KEYWORDS.contains(ident);
                    canStartRegex = kwPrecedesRegex;
                    prevIsOperand = !kwPrecedesRegex;
                    i = end;
                    continue;
                }

                // 10. Optional chaining ?.[lookahead != DecimalDigit]
                if (c == '?' && i + 1 < len && text.charAt(i + 1) == '.'
                        && (i + 2 >= len || !isAsciiDigit(text.charAt(i + 2)))) {
                    tokens.add(new Tokenizer.SimpleToken("?.", i, i + 2));
                    canStartRegex = false;
                    prevIsOperand = false;
                    i += 2;
                    continue;
                }

                // 11. Multi-character operators (excluding >> and >>> for nested generics)
                String matchedOp = null;
                for (String op : TS_MULTI_CHAR_OPS) {
                    if (text.startsWith(op, i)) {
                        matchedOp = op;
                        break;
                    }
                }

                String sym = matchedOp != null ? matchedOp : String.valueOf(c);
                int end = i + sym.length();
                tokens.add(new Tokenizer.SimpleToken(sym, i, end));

                if (")".equals(sym) || "]".equals(sym) || "++".equals(sym) || "--".equals(sym)) {
                    canStartRegex = false;
                    prevIsOperand = true;
                } else if ("!".equals(sym)) {
                    if (prevIsOperand) {
                        canStartRegex = false;
                        prevIsOperand = true;
                    } else {
                        canStartRegex = true;
                        prevIsOperand = false;
                    }
                } else if ("<".equals(sym) || ">".equals(sym)) {
                    canStartRegex = false;
                    prevIsOperand = false;
                } else {
                    canStartRegex = true;
                    prevIsOperand = false;
                }

                i = end;
            }

            return tokens;
        };
    }

    private static boolean isTsWhitespace(char ch) {
        return ch == ' ' || ch == '\t' || ch == '\n' || ch == '\r' || ch == '\u000B' || ch == '\f';
    }

    private static boolean isAsciiDigit(char ch) {
        return ch >= '0' && ch <= '9';
    }

    private static boolean isAsciiLetter(char ch) {
        return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z');
    }

    private static boolean isTsIdentStart(char ch) {
        return isAsciiLetter(ch) || ch == '_' || ch == '$';
    }

    private static boolean isTsIdentPart(char ch) {
        return isTsIdentStart(ch) || isAsciiDigit(ch);
    }

    private static int scanQuotedString(String text, int start, char quote) {
        int len = text.length();
        int pos = start + 1;
        while (pos < len) {
            char ch = text.charAt(pos);
            if (ch == '\\') {
                if (pos + 1 < len) {
                    if (text.charAt(pos + 1) == '\r' && pos + 2 < len && text.charAt(pos + 2) == '\n') {
                        pos += 3;
                    } else {
                        pos += 2;
                    }
                } else {
                    pos++;
                }
            } else if (ch == quote) {
                return pos + 1;
            } else if (ch == '\r' || ch == '\n') {
                return pos;
            } else {
                pos++;
            }
        }
        return pos;
    }

    private static int[] scanTemplateChunk(String text, int start) {
        int len = text.length();
        int pos = start + 1;
        while (pos < len) {
            char ch = text.charAt(pos);
            if (ch == '\\') {
                pos += (pos + 1 < len) ? 2 : 1;
            } else if (ch == '`') {
                return new int[] { pos + 1, 0 };
            } else if (ch == '$' && pos + 1 < len && text.charAt(pos + 1) == '{') {
                return new int[] { pos + 2, 1 };
            } else {
                pos++;
            }
        }
        return new int[] { len, 0 };
    }

    private static int tryScanRegexLiteral(String text, int start) {
        int len = text.length();
        int pos = start + 1;
        boolean inCharClass = false;
        while (pos < len) {
            char ch = text.charAt(pos);
            if (ch == '\r' || ch == '\n') {
                return -1;
            }
            if (ch == '\\') {
                if (pos + 1 >= len) {
                    return -1;
                }
                char next = text.charAt(pos + 1);
                if (next == '\r' || next == '\n') {
                    return -1;
                }
                pos += 2;
                continue;
            }
            if (ch == '[') {
                inCharClass = true;
                pos++;
                continue;
            }
            if (ch == ']' && inCharClass) {
                inCharClass = false;
                pos++;
                continue;
            }
            if (ch == '/' && !inCharClass) {
                pos++;
                while (pos < len && isAsciiLetter(text.charAt(pos))) {
                    pos++;
                }
                return pos;
            }
            pos++;
        }
        return -1;
    }

    private static final String[] PY_MULTI_CHAR_OPS = new String[] {
            "...", "**=", "//=", "<<=", ">>=",
            "->", ":=", "**", "//", "<<", ">>",
            "==", "!=", "<=", ">=",
            "+=", "-=", "*=", "/=", "%=", "@=", "&=", "|=", "^="
    };

    private static final Pattern PY_NUMBER_PATTERN = Pattern.compile(
            "0[xX][0-9a-fA-F][0-9a-fA-F_]*" +
            "|0[bB][01][01_]*" +
            "|0[oO][0-7][0-7_]*" +
            "|[0-9][0-9_]*\\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[jJ]?" +
            "|\\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[jJ]?" +
            "|[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[jJ]?"
    );

    static final class PythonIndentToken extends Tokenizer.Token {
        private final int level;
        private final boolean invalid;

        PythonIndentToken(String text, int level, boolean invalid, int startOffset, int endOffset) {
            super(text, startOffset, endOffset);
            this.level = level;
            this.invalid = invalid;
        }

        @Override
        public int compareTo(Tokenizer.Token other) {
            if (!(other instanceof PythonIndentToken)) {
                return 1;
            }
            PythonIndentToken o = (PythonIndentToken) other;
            if (this.invalid || o.invalid) {
                if (this.invalid && o.invalid) {
                    return this.text().compareTo(o.text());
                }
                return this.invalid ? 1 : -1;
            }
            return Integer.compare(this.level, o.level);
        }

        @Override
        public int hashCode() {
            return invalid ? text().hashCode() : Integer.hashCode(level);
        }
    }

    static final class PythonNewlineToken extends Tokenizer.Token {
        PythonNewlineToken(String text, int startOffset, int endOffset) {
            super(text, startOffset, endOffset);
        }

        @Override
        public int compareTo(Tokenizer.Token other) {
            return other instanceof PythonNewlineToken ? 0 : -1;
        }

        @Override
        public int hashCode() {
            return "\n".hashCode();
        }
    }

    static Tokenizer python() {
        return text -> {
            List<Tokenizer.Token> tokens = new ArrayList<>();
            List<Integer> indentStack = new ArrayList<>();
            indentStack.add(0);
            int bracketDepth = 0;
            boolean atLineStart = true;
            boolean hasCodeOnLine = false;
            int len = text.length();
            int i = 0;
            Matcher numMatcher = PY_NUMBER_PATTERN.matcher(text);

            while (i < len) {
                // 1. Handle logical line start indentation when outside brackets
                if (atLineStart && bracketDepth == 0) {
                    int lineStart = i;
                    int pos = i;
                    int col = 0;
                    while (pos < len) {
                        char ws = text.charAt(pos);
                        if (ws == ' ') {
                            col++;
                            pos++;
                        } else if (ws == '\t') {
                            col = ((col / 8) + 1) * 8;
                            pos++;
                        } else if (ws == '\f') {
                            pos++;
                        } else {
                            break;
                        }
                    }

                    if (pos == len) {
                        i = pos;
                        break;
                    }

                    char first = text.charAt(pos);
                    if (first == '\r' || first == '\n') {
                        // Blank line: ignore without mutating indent stack or emitting tokens
                        i = skipLineBreak(text, pos);
                        continue;
                    }

                    if (first == '#') {
                        // Comment-only line: sub-tokenize without mutating indent stack
                        int end = pos + 1;
                        while (end < len && text.charAt(end) != '\r' && text.charAt(end) != '\n') {
                            end++;
                        }
                        tokens.add(new Tokenizer.SimpleToken("#", pos, pos + 1));
                        appendCommentBodyTokens(tokens, text.substring(pos + 1, end), pos + 1, Tokenizer.SimpleToken::new);
                        i = end < len ? skipLineBreak(text, end) : end;
                        continue;
                    }

                    int top = indentStack.get(indentStack.size() - 1);
                    int level;
                    boolean invalid = false;
                    if (col > top) {
                        indentStack.add(col);
                        level = indentStack.size() - 1;
                    } else if (col == top) {
                        level = indentStack.size() - 1;
                    } else {
                        while (indentStack.size() > 1 && indentStack.get(indentStack.size() - 1) > col) {
                            indentStack.remove(indentStack.size() - 1);
                        }
                        if (indentStack.get(indentStack.size() - 1) == col) {
                            level = indentStack.size() - 1;
                        } else {
                            level = -1;
                            invalid = true;
                        }
                    }

                    tokens.add(new PythonIndentToken(text.substring(lineStart, pos), level, invalid, lineStart, pos));
                    i = pos;
                    atLineStart = false;
                    hasCodeOnLine = false;
                    continue;
                }

                char c = text.charAt(i);

                // 2. Explicit line continuation
                if (c == '\\' && i + 1 < len && (text.charAt(i + 1) == '\n' || text.charAt(i + 1) == '\r')) {
                    i = skipLineBreak(text, i + 1);
                    continue;
                }

                // 3. Horizontal whitespace
                if (c == ' ' || c == '\t' || c == '\f' || c == '\u000B') {
                    i++;
                    continue;
                }

                // 4. Line breaks
                if (c == '\r' || c == '\n') {
                    int nlStart = i;
                    int nlEnd = skipLineBreak(text, i);
                    if (bracketDepth == 0) {
                        if (hasCodeOnLine) {
                            tokens.add(new PythonNewlineToken(text.substring(nlStart, nlEnd), nlStart, nlEnd));
                        }
                        atLineStart = true;
                        hasCodeOnLine = false;
                    } else {
                        atLineStart = false;
                    }
                    i = nlEnd;
                    continue;
                }

                // 5. Inline comment
                if (c == '#') {
                    int end = i + 1;
                    while (end < len && text.charAt(end) != '\r' && text.charAt(end) != '\n') {
                        end++;
                    }
                    tokens.add(new Tokenizer.SimpleToken("#", i, i + 1));
                    appendCommentBodyTokens(tokens, text.substring(i + 1, end), i + 1, Tokenizer.SimpleToken::new);
                    i = end;
                    continue;
                }

                // 6. String literals (with optional r/u/b/f/rb/br/rf/fr prefix)
                int pyQuotePos = findPythonStringQuotePos(text, i);
                if (pyQuotePos != -1) {
                    int end = scanPythonString(text, pyQuotePos);
                    tokens.add(new Tokenizer.SimpleToken(text.substring(i, end), i, end));
                    hasCodeOnLine = true;
                    i = end;
                    continue;
                }

                // 7. Numeric literals
                if (isAsciiDigit(c) || (c == '.' && i + 1 < len && isAsciiDigit(text.charAt(i + 1)))) {
                    numMatcher.region(i, len);
                    if (numMatcher.lookingAt()) {
                        int end = numMatcher.end();
                        tokens.add(new Tokenizer.SimpleToken(text.substring(i, end), i, end));
                        hasCodeOnLine = true;
                        i = end;
                        continue;
                    }
                }

                // 8. Identifiers and keywords
                if (isPyIdentStart(c)) {
                    int end = i + 1;
                    while (end < len && isPyIdentPart(text.charAt(end))) {
                        end++;
                    }
                    tokens.add(new Tokenizer.SimpleToken(text.substring(i, end), i, end));
                    hasCodeOnLine = true;
                    i = end;
                    continue;
                }

                // 9. Multi-character operators and single-character symbols
                String matchedOp = null;
                for (String op : PY_MULTI_CHAR_OPS) {
                    if (text.startsWith(op, i)) {
                        matchedOp = op;
                        break;
                    }
                }

                if (matchedOp != null) {
                    int end = i + matchedOp.length();
                    tokens.add(new Tokenizer.SimpleToken(matchedOp, i, end));
                    hasCodeOnLine = true;
                    i = end;
                    continue;
                }

                tokens.add(new Tokenizer.SimpleToken(String.valueOf(c), i, i + 1));
                if (c == '(' || c == '[' || c == '{') {
                    bracketDepth++;
                } else if (c == ')' || c == ']' || c == '}') {
                    bracketDepth = Math.max(0, bracketDepth - 1);
                }
                hasCodeOnLine = true;
                i++;
            }

            while (!tokens.isEmpty() && tokens.get(tokens.size() - 1) instanceof PythonNewlineToken) {
                tokens.remove(tokens.size() - 1);
            }

            return tokens;
        };
    }

    private static int skipLineBreak(String text, int pos) {
        if (pos < text.length() && text.charAt(pos) == '\r') {
            return (pos + 1 < text.length() && text.charAt(pos + 1) == '\n') ? pos + 2 : pos + 1;
        }
        return (pos < text.length() && text.charAt(pos) == '\n') ? pos + 1 : pos;
    }

    private static boolean isPyIdentStart(char ch) {
        return isAsciiLetter(ch) || ch == '_';
    }

    private static boolean isPyIdentPart(char ch) {
        return isPyIdentStart(ch) || isAsciiDigit(ch);
    }

    private static boolean isPySinglePrefix(char ch) {
        char lower = Character.toLowerCase(ch);
        return lower == 'r' || lower == 'u' || lower == 'b' || lower == 'f';
    }

    private static boolean isPyDoublePrefix(char c1, char c2) {
        char a = Character.toLowerCase(c1);
        char b = Character.toLowerCase(c2);
        return (a == 'r' && (b == 'b' || b == 'f'))
                || ((a == 'b' || a == 'f') && b == 'r');
    }

    private static int findPythonStringQuotePos(String text, int i) {
        int len = text.length();
        char c = text.charAt(i);
        if (c == '\'' || c == '"') {
            return i;
        }
        if (i + 1 < len && isPySinglePrefix(c)) {
            char next = text.charAt(i + 1);
            if (next == '\'' || next == '"') {
                return i + 1;
            }
            if (i + 2 < len && isPyDoublePrefix(c, next)) {
                char third = text.charAt(i + 2);
                if (third == '\'' || third == '"') {
                    return i + 2;
                }
            }
        }
        return -1;
    }

    private static int scanPythonString(String text, int quotePos) {
        int len = text.length();
        char quote = text.charAt(quotePos);
        if (quotePos + 2 < len && text.charAt(quotePos + 1) == quote && text.charAt(quotePos + 2) == quote) {
            int pos = quotePos + 3;
            while (pos < len) {
                char ch = text.charAt(pos);
                if (ch == '\\') {
                    if (pos + 1 < len && text.charAt(pos + 1) == '\r' && pos + 2 < len && text.charAt(pos + 2) == '\n') {
                        pos += 3;
                    } else {
                        pos += (pos + 1 < len) ? 2 : 1;
                    }
                } else if (ch == quote && pos + 2 < len
                        && text.charAt(pos + 1) == quote && text.charAt(pos + 2) == quote) {
                    return pos + 3;
                } else {
                    pos++;
                }
            }
            return len;
        }
        return scanQuotedString(text, quotePos, quote);
    }
}
