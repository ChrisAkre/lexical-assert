package dev.akre.test;

import java.util.ArrayList;
import java.util.List;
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
}

final class TokenizerSupport {
    private static final Pattern COMMENT_BODY_PATTERN = Pattern.compile("[a-zA-Z0-9_]+|[^a-zA-Z0-9_\\s]");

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
}
