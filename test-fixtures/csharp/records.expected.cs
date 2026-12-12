---
test-name: C# Records Test
description: Tests file-scoped namespaces, attributes, records, and numeric literals
---
namespace Demo.Models;

using System.ComponentModel.DataAnnotations;

public record AccountDto(
    [Required] int Id,
    string? DisplayName,
    decimal Balance = 1_000.50m)
{
    public bool IsFunded => Balance > 0m;
}
