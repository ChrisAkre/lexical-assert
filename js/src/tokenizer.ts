/**
 * Represents a single semantic token with its position in the source text.
 */
export abstract class Token {
  readonly text: string;
  readonly startOffset: number;
  readonly endOffset: number;

  constructor(text: string, startOffset: number, endOffset: number) {
    this.text = text;
    this.startOffset = startOffset;
    this.endOffset = endOffset;
  }

  abstract compareTo(other: Token): number;

  equals(other: Token): boolean {
    return this === other || this.compareTo(other) === 0;
  }

  toString(): string {
    return this.text;
  }
}

function compareCodeUnits(a: string, b: string): number {
  if (a === b) {
    return 0;
  }
  return a < b ? -1 : 1;
}

/**
 * A standard case-sensitive token.
 */
export class SimpleToken extends Token {
  constructor(text: string, startOffset: number, endOffset: number) {
    super(text, startOffset, endOffset);
  }

  compareTo(other: Token): number {
    return compareCodeUnits(this.text, other.text);
  }
}

/**
 * A token that performs case-insensitive comparison for unquoted text.
 */
export class UnquotedCaseInsensitiveToken extends Token {
  constructor(text: string, startOffset: number, endOffset: number) {
    super(text, startOffset, endOffset);
  }

  compareTo(other: Token): number {
    if (
      this.quoted() ||
      (other instanceof UnquotedCaseInsensitiveToken && other.quoted())
    ) {
      return compareCodeUnits(this.text, other.text);
    }
    return compareCodeUnits(this.text.toLowerCase(), other.text.toLowerCase());
  }

  quoted(): boolean {
    return this.text.startsWith("'") || this.text.startsWith('"');
  }
}

export type TokenFactory = (value: string, start: number, end: number) => Token;

/**
 * Interface for breaking text into semantic tokens with offset tracking.
 */
export interface Tokenizer {
  tokenize(text: string): Token[];
}

function ensureGlobalRegExp(regex: string | RegExp): RegExp {
  if (typeof regex === 'string') {
    return new RegExp(regex, 'g');
  }
  const flags = regex.flags.includes('g') ? regex.flags : `${regex.flags}g`;
  return new RegExp(regex.source, flags);
}

function ofRegex(
  regex: string | RegExp,
  factory: TokenFactory = (value, start, end) =>
    new SimpleToken(value, start, end),
): Tokenizer {
  const sourceRegex = ensureGlobalRegExp(regex);
  return {
    tokenize(text: string): Token[] {
      const tokens: Token[] = [];
      const re = new RegExp(sourceRegex.source, sourceRegex.flags);
      for (const match of text.matchAll(re)) {
        const value = match[0];
        if (value.length === 0) {
          continue;
        }
        const start = match.index!;
        tokens.push(factory(value, start, start + value.length));
      }
      return tokens;
    },
  };
}

function ofRegexUnquotedCaseInsensitive(regex: string | RegExp): Tokenizer {
  return ofRegex(
    regex,
    (value, start, end) => new UnquotedCaseInsensitiveToken(value, start, end),
  );
}

const JAVA_CODE: Tokenizer = ofRegex(
  /"(?:\\[\s\S]|[^"\\])*"|'(?:\\[\s\S]|[^'\\])*'|[0-9]+\.[0-9]+|[a-zA-Z0-9_$]+|>>>=|<<=|>>=|\.\.\.|->|::|==|!=|<=|>=|&&|\|\||\+\+|--|<<|\+=|-=|\*=|\/=|&=|\|=|\^=|%=|[^a-zA-Z0-9_$\s]/g,
);

const JSON_TOKENIZER: Tokenizer = ofRegex(
  /"(?:\\[\s\S]|[^"\\])*"|[a-zA-Z0-9_]+|[^a-zA-Z0-9_\s]/g,
);

const SQL: Tokenizer = ofRegexUnquotedCaseInsensitive(
  /'(?:''|[^'])*'|"(?:""|[^"])*"|[a-zA-Z0-9_]+|<=>|->>|<>|!=|<=|>=|\|\||::|->|:=|=>|[^a-zA-Z0-9_\s]/g,
);

const SQL_COMMENTS_AND_TOKENS =
  /--[^\n]*|\/\*[\s\S]*?\*\/|'(?:''|[^'])*'|"(?:""|[^"])*"|[a-zA-Z0-9_]+|<=>|->>|<>|!=|<=|>=|\|\||::|->|:=|=>|[^a-zA-Z0-9_\s]/g;

const SQL_IGNORING_COMMENTS: Tokenizer = {
  tokenize(text: string): Token[] {
    const tokens: Token[] = [];
    const re = new RegExp(
      SQL_COMMENTS_AND_TOKENS.source,
      SQL_COMMENTS_AND_TOKENS.flags,
    );
    for (const match of text.matchAll(re)) {
      const group = match[0];
      if (group.startsWith('--') || group.startsWith('/*')) {
        continue;
      }
      const start = match.index!;
      tokens.push(
        new UnquotedCaseInsensitiveToken(group, start, start + group.length),
      );
    }
    return tokens;
  },
};

const CSHARP: Tokenizer = ofRegex(
  /\$*"""[\s\S]*?"""|(?:\$@|@\$)"(?:""|[^"])*"|@"(?:""|[^"])*"|\$"(?:\\[\s\S]|[^"\\])*"|"(?:\\[\s\S]|[^"\\])*"(?:u8|U8)?|'(?:\\[\s\S]|[^'\\])*'|@[a-zA-Z_][a-zA-Z0-9_]*|[0-9][0-9_]*\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[fFdDmM]?|[a-zA-Z0-9_]+|>>>=|<<=|>>=|\?\?=|=>|->|::|\.\.|\?\.|\?\?|==|!=|<=|>=|&&|\|\||\+\+|--|<<|\+=|-=|\*=|\/=|%=|&=|\|=|\^=|[^a-zA-Z0-9_\s]/g,
);

/**
 * Built-in tokenizers and factories for custom regex-based tokenizers.
 */
export const Tokenizer = {
  ofRegex,
  ofRegexUnquotedCaseInsensitive,
  JAVA_CODE,
  JSON: JSON_TOKENIZER,
  SQL,
  SQL_IGNORING_COMMENTS,
  CSHARP,
} as const;
