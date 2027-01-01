def build_payload(
    user_id: int,
    roles: list[str],
) -> dict[str, int]:
    total = (
        user_id
        + len(roles)
    )
    items = [
        "alpha",
        "gamma",
    ]
    return {"total": total, "items": items}
