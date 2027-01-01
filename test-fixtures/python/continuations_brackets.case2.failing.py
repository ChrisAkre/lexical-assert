---
case-name: Multi-Line List Item and Return Type Mismatch
description: Splices mismatched return annotation and list item inside multi-line formatting
---
def build_payload(user_id: int, roles: list[str],) -> dict[str, int]:
  total = (user_id + len(roles))
  items = ["alpha", "gamma",]
  return {"total": total, "items": items}
