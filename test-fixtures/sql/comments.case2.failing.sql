---
case-name: SQL Comment and String Literal Mismatch
description: Detects comment word change and case-sensitive string literal mismatch after comment apostrophes
---
-- fetch customer's active orders
/* don't touch "Users" table formatting */
SELECT id, status FROM orders WHERE status = 'CLOSED'
