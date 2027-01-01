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

const COMMENT_BODY_PATTERN = /[a-zA-Z0-9_]+|[^a-zA-Z0-9_\s]/g;

function appendCommentBodyTokens(
  tokens: Token[],
  body: string,
  baseOffset: number,
  factory: TokenFactory,
): void {
  const re = new RegExp(
    COMMENT_BODY_PATTERN.source,
    COMMENT_BODY_PATTERN.flags,
  );
  for (const match of body.matchAll(re)) {
    const value = match[0];
    const start = baseOffset + match.index!;
    tokens.push(factory(value, start, start + value.length));
  }
}

function withComments(
  outerRegex: RegExp,
  lineCommentPrefix: string,
  factory: TokenFactory,
): Tokenizer {
  const sourceRegex = ensureGlobalRegExp(outerRegex);
  const prefixLen = lineCommentPrefix.length;
  return {
    tokenize(text: string): Token[] {
      const tokens: Token[] = [];
      const re = new RegExp(sourceRegex.source, sourceRegex.flags);
      for (const match of text.matchAll(re)) {
        const group = match[0];
        if (group.length === 0) {
          continue;
        }
        const start = match.index!;
        const end = start + group.length;
        if (group.startsWith(lineCommentPrefix)) {
          tokens.push(factory(lineCommentPrefix, start, start + prefixLen));
          appendCommentBodyTokens(
            tokens,
            group.slice(prefixLen),
            start + prefixLen,
            factory,
          );
        } else if (group.startsWith('/*')) {
          tokens.push(factory('/*', start, start + 2));
          if (group.length >= 4 && group.endsWith('*/')) {
            appendCommentBodyTokens(
              tokens,
              group.slice(2, -2),
              start + 2,
              factory,
            );
            tokens.push(factory('*/', end - 2, end));
          } else {
            appendCommentBodyTokens(tokens, group.slice(2), start + 2, factory);
          }
        } else {
          tokens.push(factory(group, start, end));
        }
      }
      return tokens;
    },
  };
}

const simpleTokenFactory: TokenFactory = (value, start, end) =>
  new SimpleToken(value, start, end);

const unquotedCaseInsensitiveFactory: TokenFactory = (value, start, end) =>
  new UnquotedCaseInsensitiveToken(value, start, end);

const JAVA_CODE: Tokenizer = withComments(
  /\/\/[^\r\n]*|\/\*[\s\S]*?(?:\*\/|$)|"""[\s\S]*?"""|"(?:\\[^\r\n]|[^"\\\r\n])*"|'(?:\\[^\r\n]|[^'\\\r\n])*'|[0-9]+\.[0-9]+|[a-zA-Z0-9_$]+|>>>=|<<=|>>=|\.\.\.|->|::|==|!=|<=|>=|&&|\|\||\+\+|--|<<|\+=|-=|\*=|\/=|&=|\|=|\^=|%=|[^a-zA-Z0-9_$\s]/g,
  '//',
  simpleTokenFactory,
);

const JSON_TOKENIZER: Tokenizer = ofRegex(
  /"(?:\\[^\r\n]|[^"\\\r\n])*"|[a-zA-Z0-9_]+|[^a-zA-Z0-9_\s]/g,
);

const SQL_COMMENTS_AND_TOKENS =
  /--[^\r\n]*|\/\*[\s\S]*?(?:\*\/|$)|'(?:''|[^'])*'|"(?:""|[^"])*"|[a-zA-Z0-9_]+|<=>|->>|<>|!=|<=|>=|\|\||::|->|:=|=>|[^a-zA-Z0-9_\s]/g;

const SQL: Tokenizer = withComments(
  SQL_COMMENTS_AND_TOKENS,
  '--',
  unquotedCaseInsensitiveFactory,
);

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

const CSHARP: Tokenizer = withComments(
  /\/\/[^\r\n]*|\/\*[\s\S]*?(?:\*\/|$)|\$*"""[\s\S]*?"""|(?:\$@|@\$)"(?:""|[^"])*"|@"(?:""|[^"])*"|\$"(?:\\[^\r\n]|[^"\\\r\n])*"|"(?:\\[^\r\n]|[^"\\\r\n])*"(?:u8|U8)?|'(?:\\[^\r\n]|[^'\\\r\n])*'|@[a-zA-Z_][a-zA-Z0-9_]*|[0-9][0-9_]*\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[fFdDmM]?|[a-zA-Z0-9_]+|>>>=|<<=|>>=|\?\?=|=>|->|::|\.\.|\?\.|\?\?|==|!=|<=|>=|&&|\|\||\+\+|--|<<|\+=|-=|\*=|\/=|%=|&=|\|=|\^=|[^a-zA-Z0-9_\s]/g,
  '//',
  simpleTokenFactory,
);

const TS_REGEX_PRECEDING_KEYWORDS = new Set([
  'return',
  'throw',
  'case',
  'typeof',
  'void',
  'delete',
  'await',
  'yield',
  'in',
  'of',
  'instanceof',
  'new',
  'else',
  'do',
]);

// Omit >-prefixed operators (>>, >>>, >=, >>=, >>>=) like ts.Scanner so generic
// declarations such as `type Box<T>=...` and `type Foo<T=Array<U>>=...` match spaced forms.
const TS_MULTI_CHAR_OPS = [
  '===',
  '!==',
  '...',
  '<<=',
  '**=',
  '&&=',
  '||=',
  '??=',
  '=>',
  '==',
  '!=',
  '<=',
  '&&',
  '||',
  '??',
  '++',
  '--',
  '**',
  '<<',
  '+=',
  '-=',
  '*=',
  '/=',
  '%=',
  '&=',
  '|=',
  '^=',
] as const;

const TS_NUMBER_PATTERN =
  /0[xX][0-9a-fA-F][0-9a-fA-F_]*n?|0[bB][01][01_]*n?|0[oO][0-7][0-7_]*n?|[0-9][0-9_]*\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?|\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?|[0-9][0-9_]*(?:[eE][+-]?[0-9_]+|n)?/y;

function isTsWhitespace(ch: string): boolean {
  return (
    ch === ' ' ||
    ch === '\t' ||
    ch === '\n' ||
    ch === '\r' ||
    ch === '\u000B' ||
    ch === '\f'
  );
}

function isAsciiDigit(ch: string): boolean {
  return ch >= '0' && ch <= '9';
}

function isAsciiLetter(ch: string): boolean {
  return (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z');
}

function isTsIdentStart(ch: string): boolean {
  return isAsciiLetter(ch) || ch === '_' || ch === '$';
}

function isTsIdentPart(ch: string): boolean {
  return isTsIdentStart(ch) || isAsciiDigit(ch);
}

function scanQuotedString(text: string, start: number, quote: string): number {
  const len = text.length;
  let pos = start + 1;
  while (pos < len) {
    const ch = text[pos]!;
    if (ch === '\\') {
      if (pos + 1 < len) {
        if (text[pos + 1] === '\r' && pos + 2 < len && text[pos + 2] === '\n') {
          pos += 3;
        } else {
          pos += 2;
        }
      } else {
        pos++;
      }
    } else if (ch === quote) {
      return pos + 1;
    } else if (ch === '\r' || ch === '\n') {
      return pos;
    } else {
      pos++;
    }
  }
  return pos;
}

function scanTemplateChunk(
  text: string,
  start: number,
): { end: number; hasSubstitution: boolean } {
  const len = text.length;
  let pos = start + 1;
  while (pos < len) {
    const ch = text[pos]!;
    if (ch === '\\') {
      pos += pos + 1 < len ? 2 : 1;
    } else if (ch === '`') {
      return { end: pos + 1, hasSubstitution: false };
    } else if (ch === '$' && pos + 1 < len && text[pos + 1] === '{') {
      return { end: pos + 2, hasSubstitution: true };
    } else {
      pos++;
    }
  }
  return { end: len, hasSubstitution: false };
}

function tryScanRegexLiteral(text: string, start: number): number {
  const len = text.length;
  let pos = start + 1;
  let inCharClass = false;
  while (pos < len) {
    const ch = text[pos]!;
    if (ch === '\r' || ch === '\n') {
      return -1;
    }
    if (ch === '\\') {
      if (pos + 1 >= len) {
        return -1;
      }
      const next = text[pos + 1]!;
      if (next === '\r' || next === '\n') {
        return -1;
      }
      pos += 2;
      continue;
    }
    if (ch === '[') {
      inCharClass = true;
      pos++;
      continue;
    }
    if (ch === ']' && inCharClass) {
      inCharClass = false;
      pos++;
      continue;
    }
    if (ch === '/' && !inCharClass) {
      pos++;
      while (pos < len && isAsciiLetter(text[pos]!)) {
        pos++;
      }
      return pos;
    }
    pos++;
  }
  return -1;
}

const TYPESCRIPT: Tokenizer = {
  tokenize(text: string): Token[] {
    const tokens: Token[] = [];
    const templateBraceDepths: number[] = [];
    const len = text.length;
    let i = 0;
    let canStartRegex = true;
    let prevIsOperand = false;

    while (i < len) {
      const c = text[i]!;

      if (isTsWhitespace(c)) {
        i++;
        continue;
      }

      // 1. Single-line comment
      if (c === '/' && i + 1 < len && text[i + 1] === '/') {
        let end = i + 2;
        while (end < len && text[end] !== '\r' && text[end] !== '\n') {
          end++;
        }
        tokens.push(new SimpleToken('//', i, i + 2));
        appendCommentBodyTokens(
          tokens,
          text.slice(i + 2, end),
          i + 2,
          simpleTokenFactory,
        );
        i = end;
        continue;
      }

      // 2. Multi-line comment
      if (c === '/' && i + 1 < len && text[i + 1] === '*') {
        const closeIdx = text.indexOf('*/', i + 2);
        tokens.push(new SimpleToken('/*', i, i + 2));
        if (closeIdx !== -1) {
          const end = closeIdx + 2;
          appendCommentBodyTokens(
            tokens,
            text.slice(i + 2, closeIdx),
            i + 2,
            simpleTokenFactory,
          );
          tokens.push(new SimpleToken('*/', closeIdx, end));
          i = end;
        } else {
          appendCommentBodyTokens(
            tokens,
            text.slice(i + 2),
            i + 2,
            simpleTokenFactory,
          );
          i = len;
        }
        continue;
      }

      // 3. Template literal start
      if (c === '`') {
        const chunk = scanTemplateChunk(text, i);
        tokens.push(new SimpleToken(text.slice(i, chunk.end), i, chunk.end));
        if (chunk.hasSubstitution) {
          templateBraceDepths.push(0);
          canStartRegex = true;
          prevIsOperand = false;
        } else {
          canStartRegex = false;
          prevIsOperand = true;
        }
        i = chunk.end;
        continue;
      }

      // 4. Braces (tracking template interpolation depth)
      if (c === '{') {
        if (templateBraceDepths.length > 0) {
          templateBraceDepths[templateBraceDepths.length - 1]!++;
        }
        tokens.push(new SimpleToken('{', i, i + 1));
        canStartRegex = true;
        prevIsOperand = false;
        i++;
        continue;
      }

      if (c === '}') {
        if (
          templateBraceDepths.length > 0 &&
          templateBraceDepths[templateBraceDepths.length - 1] === 0
        ) {
          const chunk = scanTemplateChunk(text, i);
          tokens.push(new SimpleToken(text.slice(i, chunk.end), i, chunk.end));
          if (chunk.hasSubstitution) {
            canStartRegex = true;
            prevIsOperand = false;
          } else {
            templateBraceDepths.pop();
            canStartRegex = false;
            prevIsOperand = true;
          }
          i = chunk.end;
          continue;
        }
        if (templateBraceDepths.length > 0) {
          templateBraceDepths[templateBraceDepths.length - 1]!--;
        }
        tokens.push(new SimpleToken('}', i, i + 1));
        canStartRegex = false;
        prevIsOperand = false;
        i++;
        continue;
      }

      // 5. Double-quoted and single-quoted string literals
      if (c === '"' || c === "'") {
        const end = scanQuotedString(text, i, c);
        tokens.push(new SimpleToken(text.slice(i, end), i, end));
        canStartRegex = false;
        prevIsOperand = true;
        i = end;
        continue;
      }

      // 6. RegExp literal (when allowed by lexical context)
      if (c === '/' && canStartRegex) {
        const regexEnd = tryScanRegexLiteral(text, i);
        if (regexEnd !== -1) {
          tokens.push(new SimpleToken(text.slice(i, regexEnd), i, regexEnd));
          canStartRegex = false;
          prevIsOperand = true;
          i = regexEnd;
          continue;
        }
      }

      // 7. Numeric literals (including leading-dot decimals, hex/bin/oct, separators, BigInt)
      if (
        isAsciiDigit(c) ||
        (c === '.' && i + 1 < len && isAsciiDigit(text[i + 1]!))
      ) {
        const numRe = new RegExp(
          TS_NUMBER_PATTERN.source,
          TS_NUMBER_PATTERN.flags,
        );
        numRe.lastIndex = i;
        const numMatch = numRe.exec(text);
        if (numMatch) {
          const raw = numMatch[0];
          const end = i + raw.length;
          tokens.push(new SimpleToken(raw, i, end));
          canStartRegex = false;
          prevIsOperand = true;
          i = end;
          continue;
        }
      }

      // 8. Private identifiers (#field)
      if (c === '#' && i + 1 < len && isTsIdentStart(text[i + 1]!)) {
        let end = i + 2;
        while (end < len && isTsIdentPart(text[end]!)) {
          end++;
        }
        tokens.push(new SimpleToken(text.slice(i, end), i, end));
        canStartRegex = false;
        prevIsOperand = true;
        i = end;
        continue;
      }

      // 9. Identifiers and keywords
      if (isTsIdentStart(c)) {
        let end = i + 1;
        while (end < len && isTsIdentPart(text[end]!)) {
          end++;
        }
        const ident = text.slice(i, end);
        tokens.push(new SimpleToken(ident, i, end));
        const kwPrecedesRegex = TS_REGEX_PRECEDING_KEYWORDS.has(ident);
        canStartRegex = kwPrecedesRegex;
        prevIsOperand = !kwPrecedesRegex;
        i = end;
        continue;
      }

      // 10. Optional chaining ?.[lookahead != DecimalDigit]
      if (
        c === '?' &&
        i + 1 < len &&
        text[i + 1] === '.' &&
        (i + 2 >= len || !isAsciiDigit(text[i + 2]!))
      ) {
        tokens.push(new SimpleToken('?.', i, i + 2));
        canStartRegex = false;
        prevIsOperand = false;
        i += 2;
        continue;
      }

      // 11. Multi-character operators (excluding >> and >>> for nested generics)
      let matchedOp: string | null = null;
      for (const op of TS_MULTI_CHAR_OPS) {
        if (text.startsWith(op, i)) {
          matchedOp = op;
          break;
        }
      }

      const sym = matchedOp ?? c;
      const end = i + sym.length;
      tokens.push(new SimpleToken(sym, i, end));

      if (sym === ')' || sym === ']' || sym === '++' || sym === '--') {
        canStartRegex = false;
        prevIsOperand = true;
      } else if (sym === '!') {
        if (prevIsOperand) {
          // Postfix non-null assertion (e.g. value! / 2)
          canStartRegex = false;
          prevIsOperand = true;
        } else {
          // Prefix logical NOT (e.g. !/re/.test(s))
          canStartRegex = true;
          prevIsOperand = false;
        }
      } else if (sym === '<' || sym === '>') {
        canStartRegex = false;
        prevIsOperand = false;
      } else {
        canStartRegex = true;
        prevIsOperand = false;
      }

      i = end;
    }

    return tokens;
  },
};

const PY_MULTI_CHAR_OPS = [
  '...',
  '**=',
  '//=',
  '<<=',
  '>>=',
  '->',
  ':=',
  '**',
  '//',
  '<<',
  '>>',
  '==',
  '!=',
  '<=',
  '>=',
  '+=',
  '-=',
  '*=',
  '/=',
  '%=',
  '@=',
  '&=',
  '|=',
  '^=',
] as const;

const PY_NUMBER_PATTERN =
  /0[xX][0-9a-fA-F][0-9a-fA-F_]*|0[bB][01][01_]*|0[oO][0-7][0-7_]*|[0-9][0-9_]*\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[jJ]?|\.[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[jJ]?|[0-9][0-9_]*(?:[eE][+-]?[0-9_]+)?[jJ]?/y;

class PythonIndentToken extends Token {
  readonly level: number;
  readonly invalid: boolean;

  constructor(
    text: string,
    level: number,
    invalid: boolean,
    startOffset: number,
    endOffset: number,
  ) {
    super(text, startOffset, endOffset);
    this.level = level;
    this.invalid = invalid;
  }

  compareTo(other: Token): number {
    if (!(other instanceof PythonIndentToken)) {
      return 1;
    }
    if (this.invalid || other.invalid) {
      if (this.invalid && other.invalid) {
        return compareCodeUnits(this.text, other.text);
      }
      return this.invalid ? 1 : -1;
    }
    return this.level - other.level;
  }
}

class PythonNewlineToken extends Token {
  compareTo(other: Token): number {
    return other instanceof PythonNewlineToken ? 0 : -1;
  }
}

function skipLineBreak(text: string, pos: number): number {
  if (pos < text.length && text[pos] === '\r') {
    return pos + 1 < text.length && text[pos + 1] === '\n' ? pos + 2 : pos + 1;
  }
  return pos < text.length && text[pos] === '\n' ? pos + 1 : pos;
}

function isPyIdentStart(ch: string): boolean {
  return isAsciiLetter(ch) || ch === '_';
}

function isPyIdentPart(ch: string): boolean {
  return isPyIdentStart(ch) || isAsciiDigit(ch);
}

function isPySinglePrefix(ch: string): boolean {
  const lower = ch.toLowerCase();
  return lower === 'r' || lower === 'u' || lower === 'b' || lower === 'f';
}

function isPyDoublePrefix(c1: string, c2: string): boolean {
  const a = c1.toLowerCase();
  const b = c2.toLowerCase();
  return (a === 'r' && (b === 'b' || b === 'f')) || ((a === 'b' || a === 'f') && b === 'r');
}

function findPythonStringQuotePos(text: string, i: number): number {
  const len = text.length;
  const c = text[i]!;
  if (c === "'" || c === '"') {
    return i;
  }
  if (i + 1 < len && isPySinglePrefix(c)) {
    const next = text[i + 1]!;
    if (next === "'" || next === '"') {
      return i + 1;
    }
    if (i + 2 < len && isPyDoublePrefix(c, next)) {
      const third = text[i + 2]!;
      if (third === "'" || third === '"') {
        return i + 2;
      }
    }
  }
  return -1;
}

function scanPythonString(text: string, quotePos: number): number {
  const len = text.length;
  const quote = text[quotePos]!;
  if (
    quotePos + 2 < len &&
    text[quotePos + 1] === quote &&
    text[quotePos + 2] === quote
  ) {
    let pos = quotePos + 3;
    while (pos < len) {
      const ch = text[pos]!;
      if (ch === '\\') {
        if (
          pos + 1 < len &&
          text[pos + 1] === '\r' &&
          pos + 2 < len &&
          text[pos + 2] === '\n'
        ) {
          pos += 3;
        } else {
          pos += pos + 1 < len ? 2 : 1;
        }
      } else if (
        ch === quote &&
        pos + 2 < len &&
        text[pos + 1] === quote &&
        text[pos + 2] === quote
      ) {
        return pos + 3;
      } else {
        pos++;
      }
    }
    return len;
  }
  return scanQuotedString(text, quotePos, quote);
}

const PYTHON: Tokenizer = {
  tokenize(text: string): Token[] {
    const tokens: Token[] = [];
    const indentStack: number[] = [0];
    let bracketDepth = 0;
    let atLineStart = true;
    let hasCodeOnLine = false;
    const len = text.length;
    let i = 0;

    while (i < len) {
      // 1. Handle logical line start indentation when outside brackets
      if (atLineStart && bracketDepth === 0) {
        const lineStart = i;
        let pos = i;
        let col = 0;
        while (pos < len) {
          const ws = text[pos]!;
          if (ws === ' ') {
            col++;
            pos++;
          } else if (ws === '\t') {
            col = (Math.floor(col / 8) + 1) * 8;
            pos++;
          } else if (ws === '\f') {
            pos++;
          } else {
            break;
          }
        }

        if (pos === len) {
          i = pos;
          break;
        }

        const first = text[pos]!;
        if (first === '\r' || first === '\n') {
          // Blank line: ignore without mutating indent stack or emitting tokens
          i = skipLineBreak(text, pos);
          continue;
        }

        if (first === '#') {
          // Comment-only line: sub-tokenize without mutating indent stack
          let end = pos + 1;
          while (end < len && text[end] !== '\r' && text[end] !== '\n') {
            end++;
          }
          tokens.push(new SimpleToken('#', pos, pos + 1));
          appendCommentBodyTokens(
            tokens,
            text.slice(pos + 1, end),
            pos + 1,
            simpleTokenFactory,
          );
          i = end < len ? skipLineBreak(text, end) : end;
          continue;
        }

        const top = indentStack[indentStack.length - 1]!;
        let level: number;
        let invalid = false;
        if (col > top) {
          indentStack.push(col);
          level = indentStack.length - 1;
        } else if (col === top) {
          level = indentStack.length - 1;
        } else {
          while (
            indentStack.length > 1 &&
            indentStack[indentStack.length - 1]! > col
          ) {
            indentStack.pop();
          }
          if (indentStack[indentStack.length - 1] === col) {
            level = indentStack.length - 1;
          } else {
            level = -1;
            invalid = true;
          }
        }

        tokens.push(
          new PythonIndentToken(
            text.slice(lineStart, pos),
            level,
            invalid,
            lineStart,
            pos,
          ),
        );
        i = pos;
        atLineStart = false;
        hasCodeOnLine = false;
        continue;
      }

      const c = text[i]!;

      // 2. Explicit line continuation
      if (
        c === '\\' &&
        i + 1 < len &&
        (text[i + 1] === '\n' || text[i + 1] === '\r')
      ) {
        i = skipLineBreak(text, i + 1);
        continue;
      }

      // 3. Horizontal whitespace
      if (c === ' ' || c === '\t' || c === '\f' || c === '\u000B') {
        i++;
        continue;
      }

      // 4. Line breaks
      if (c === '\r' || c === '\n') {
        const nlStart = i;
        const nlEnd = skipLineBreak(text, i);
        if (bracketDepth === 0) {
          if (hasCodeOnLine) {
            tokens.push(
              new PythonNewlineToken(
                text.slice(nlStart, nlEnd),
                nlStart,
                nlEnd,
              ),
            );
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
      if (c === '#') {
        let end = i + 1;
        while (end < len && text[end] !== '\r' && text[end] !== '\n') {
          end++;
        }
        tokens.push(new SimpleToken('#', i, i + 1));
        appendCommentBodyTokens(
          tokens,
          text.slice(i + 1, end),
          i + 1,
          simpleTokenFactory,
        );
        i = end;
        continue;
      }

      // 6. String literals (with optional r/u/b/f/rb/br/rf/fr prefix)
      const pyQuotePos = findPythonStringQuotePos(text, i);
      if (pyQuotePos !== -1) {
        const end = scanPythonString(text, pyQuotePos);
        tokens.push(new SimpleToken(text.slice(i, end), i, end));
        hasCodeOnLine = true;
        i = end;
        continue;
      }

      // 7. Numeric literals
      if (
        isAsciiDigit(c) ||
        (c === '.' && i + 1 < len && isAsciiDigit(text[i + 1]!))
      ) {
        const numRe = new RegExp(
          PY_NUMBER_PATTERN.source,
          PY_NUMBER_PATTERN.flags,
        );
        numRe.lastIndex = i;
        const numMatch = numRe.exec(text);
        if (numMatch) {
          const raw = numMatch[0];
          const end = i + raw.length;
          tokens.push(new SimpleToken(raw, i, end));
          hasCodeOnLine = true;
          i = end;
          continue;
        }
      }

      // 8. Identifiers and keywords
      if (isPyIdentStart(c)) {
        let end = i + 1;
        while (end < len && isPyIdentPart(text[end]!)) {
          end++;
        }
        tokens.push(new SimpleToken(text.slice(i, end), i, end));
        hasCodeOnLine = true;
        i = end;
        continue;
      }

      // 9. Multi-character operators and single-character symbols
      let matchedOp: string | null = null;
      for (const op of PY_MULTI_CHAR_OPS) {
        if (text.startsWith(op, i)) {
          matchedOp = op;
          break;
        }
      }

      if (matchedOp !== null) {
        const end = i + matchedOp.length;
        tokens.push(new SimpleToken(matchedOp, i, end));
        hasCodeOnLine = true;
        i = end;
        continue;
      }

      tokens.push(new SimpleToken(c, i, i + 1));
      if (c === '(' || c === '[' || c === '{') {
        bracketDepth++;
      } else if (c === ')' || c === ']' || c === '}') {
        bracketDepth = Math.max(0, bracketDepth - 1);
      }
      hasCodeOnLine = true;
      i++;
    }

    while (
      tokens.length > 0 &&
      tokens[tokens.length - 1] instanceof PythonNewlineToken
    ) {
      tokens.pop();
    }

    return tokens;
  },
};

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
  TYPESCRIPT,
  PYTHON,
} as const;
