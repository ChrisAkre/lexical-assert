public class OrderService
{
    public async Task<Dictionary<string, HashSet<long>>> GroupActiveAsync(
        IReadOnlyList<OrderDto> orders)
    {
        return orders
            .Where(x => x.IsActive && x.Total >= 50.00m)
            .GroupBy(x => x.Region ?? "unknown")
            .ToDictionary(g => g.Key, g => g.Select(o => o.Id).ToList());
    }
}
