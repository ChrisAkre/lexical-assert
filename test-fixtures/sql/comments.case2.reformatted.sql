-- fetch customer's active orders
/* don't touch "Users" table formatting */
SELECT id, status
FROM orders
WHERE status = 'CLOSED'
