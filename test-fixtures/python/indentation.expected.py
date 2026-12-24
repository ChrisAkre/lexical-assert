---
test-name: Python Indentation Test
description: Normalizes 2-space vs 4-space indentation while detecting wrong block dedent
---
def process(cond, value):
    if cond:
        do_a(value)
        do_b(value)
    return value
