---
case-name: Case-Insensitive SQL Comments With Apostrophes Match
description: Matches SQL comments case-insensitively without apostrophes leaking into string literals
---
--   FETCH   USER'S   ACTIVE   ORDERS
/*  DON'T  TOUCH  "users"  TABLE  FORMATTING  */
select id,status from orders where status='OPEN'
