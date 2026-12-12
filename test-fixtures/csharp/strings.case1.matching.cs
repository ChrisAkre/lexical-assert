public static class Templates{public static string GetPath(string @class)=>@"C:\temp\"+@class;public static string Format(string @event)=>$@"Event: ""{@event}"" in C:\logs\";public static string Payload()=>"""
        { "kind": "demo" }
        """;public static ReadOnlySpan<byte>Header()=>"X-Test"u8;}
