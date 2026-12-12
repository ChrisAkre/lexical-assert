---
case-name: Compact Formatting Match
description: Matches despite collapsed whitespace and different line breaks
---
namespace Demo . Models;using System.ComponentModel.DataAnnotations;public record AccountDto([Required]int Id,string?DisplayName,decimal Balance=1_000.50m){public bool IsFunded=>Balance>0m;}
