---
case-name: C# Comment and Code Mismatch
description: Reformats diff in both comment and expression after apostrophe
---
/// <summary>Don't swallow code after contractions</summary>
public class CommentedService{// old defect just dropped
public char NextMarker()=>'b';}
