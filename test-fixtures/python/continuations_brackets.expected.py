---
test-name: Python Continuations and Brackets Test
description: Ignores formatting newlines inside (), [], {} and explicit backslash continuations
---
def build_payload(
    user_id: int,
    roles: list[str],
) -> dict[str, object]:
    total = (
        user_id
        + len(roles)
    )
    items = [
        "alpha",
        "beta",
    ]
    return {"total": total, "items": items}
