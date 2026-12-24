---
test-name: Python Strings Comments and Operators Test
description: Tests docstrings, raw/f-strings, comments with apostrophes, decorators, walrus, floor division, and power
---
@dataclass
class Config:
    """Service config.
    Preserves internal spacing.
    """
    pattern: str = r"C:\temp\data"

    # don't split walrus or floor division
    def compute(self, count: int) -> str:
        if (scaled := count // 2) > 0:
            power = scaled ** 2
            ratio = 1_000.5
            return f"{self.pattern}:{power}:{ratio}"
        return "empty"
