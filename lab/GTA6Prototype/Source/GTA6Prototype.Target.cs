using UnrealBuildTool;
using System.Collections.Generic;
public class GTA6PrototypeTarget : TargetRules
{
    public GTA6PrototypeTarget(TargetInfo Target) : base(Target)
    {
        Type = TargetType.Game;
        DefaultBuildSettings = BuildSettingsVersion.V5;
        IncludeOrderVersion = EngineIncludeOrderVersion.Unreal5_6;
        ExtraModuleNames.Add("GTA6Prototype");
    }
}
