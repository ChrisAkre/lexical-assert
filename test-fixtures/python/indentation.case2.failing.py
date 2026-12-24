---
case-name: Dedented Statement and Renamed Variable Mismatch
description: Splices dedent and renamed variable cleanly into expected skeleton
---
def process(cond, item):
  if cond:
    do_a(item)
  do_b(item)
  return item
