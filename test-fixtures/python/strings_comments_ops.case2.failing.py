---
case-name: Python Operator and Fallback String Mismatch
description: Detects operator, numeric literal, and fallback string changes
---
@dataclass
class Config:
  """Service config.
    Preserves internal spacing.
    """
  pattern: str = r"C:\temp\data"
  # don't split walrus or floor division
  def compute(self, count: int) -> str:
    if (scaled := count // 4) > 0:
      power = scaled ** 3
      ratio = 2_000.5
      return f"{self.pattern}:{power}:{ratio}"
    return "none"
