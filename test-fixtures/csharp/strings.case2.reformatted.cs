public static class Templates
{
    public static string GetPath(string @class) => @"D:\data\" + @class;

    public static string Format(string @event) => $@"Audit: ""{@event}"" in D:\logs\";

    public static string Payload() => """
        { "kind": "demo" }
        """;

    public static ReadOnlySpan<byte> Header() => "X-Prod"u8;
}
