---
case-name: Reindented Comments and Compact Code Match
description: Matches despite collapsed code spacing and reindented comments containing apostrophes and quotes
---
public class Comments{//   new   defect   just   dropp'd
  /*
   * Multi-line "quote" isn't open
   */
public char marker(){String url="https://example.com // not a comment";return 'x';}}
