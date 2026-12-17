---
test-name: SQL Comments With Quotes Test
description: Tests apostrophes and double quotes inside preserved SQL comments
---
-- fetch user's active orders
/* don't touch "Users" table formatting */
SELECT id, status
FROM orders
WHERE status = 'OPEN'
