---
case-name: Single-Line Brackets and Explicit Backslash Continuation Match
description: Matches multi-line bracketed code and explicit backslash continuation
---
def build_payload(user_id:int,roles:list[str],)->dict[str,object]:
  total=(user_id+len(roles))
  items=["alpha","beta",]
  return \
      {"total":total,"items":items}
