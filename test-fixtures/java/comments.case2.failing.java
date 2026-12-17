---
case-name: Comment Text and Return Char Mismatch
description: Detects diffs both inside comment words and in subsequent code after apostrophes
---
public class Comments{// old defect just dropped
/* * Multi-line "quote" isn't open */
public char marker(){String url="https://example.com // not a comment";return 'y';}}
