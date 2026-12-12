---
case-name: Record Property and Threshold Mismatch
description: Changes record property name, decimal separator literal, and comparison operator
---
namespace Demo.Models;

using System.ComponentModel.DataAnnotations;

public record AccountDto([Required] int Id, string? FullName, decimal Balance = 2_500.75m)
{
    public bool IsFunded => Balance < 10.00m;
}
