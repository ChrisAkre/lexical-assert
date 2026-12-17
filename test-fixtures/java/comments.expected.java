---
test-name: Java Comments With Quotes Test
description: Tests apostrophes and quotes inside single-line and multi-line comments
---
public class Comments {
    // new defect just dropp'd
    /*
     * Multi-line "quote" isn't open
     */
    public char marker() {
        String url = "https://example.com // not a comment";
        return 'x';
    }
}
