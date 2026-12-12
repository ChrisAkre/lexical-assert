---
test-name: C# Generics and LINQ Test
description: Tests nested generics, nullable operators, async methods, and lambdas
---
public class OrderService
{
    public async Task<Dictionary<string, List<int>>> GroupActiveAsync(
        IReadOnlyList<OrderDto> orders)
    {
        return orders
            .Where(x => x.IsActive && x.Total >= 25.00m)
            .GroupBy(x => x.Region ?? "default")
            .ToDictionary(g => g.Key, g => g.Select(o => o.Id).ToList());
    }
}
