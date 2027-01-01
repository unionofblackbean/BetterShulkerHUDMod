# Better Shulker HUD · Minecraft 26.4.1 / Mod 2.4.0-beta.2

仅适用于 **Minecraft 26.4.1 Fabric**。从旧版升级时先移出旧 JAR，再把 `BetterShulkerHud-2.4.0-beta.2+mc26.4.1.jar` 放入 mods。不要安装 `-sources.jar`。

本版修复 JEI 与配方书同开时 HUD 右侧被遮挡的问题。客户端未装兼容的 MaLiLib（`>=0.31.2 <0.32.0`）时提示并停用 HUD；独立服务端不需要 MaLiLib。

客户端构建基线：Java 25、Fabric Loader 0.20.1、Fabric API 0.170.1+26.4.1、MaLiLib 0.31.2。QuickShulker、Item Scroller、Litematica、JEI 和 REI 为可选联动。

按 E，点击 HUD 漏斗旁的书本进入物资工具。Shift + 中键固定监视物品。工程备料与智能合并需已有 QuickShulker 通道，未接入时可预览；不自动合成，不更改投影放置判定。详见[操作指南](../../GUIDE-26x-materials.md)。

在完整仓库内构建：从本目录执行 `./gradlew build compileGametestJava`（Windows 用 `.\gradlew.bat`）。需要仓库的 `shared-core`、`shared-client` 以及 `versions/26.4/libs`。该命令只编译游戏测试，不启动图形客户端。

[GitHub 预览版与校验值](https://github.com/unionofblackbean/BetterShulkerHUDMod/releases/tag/v2.4.0-beta.2)。已在 OpenGL 隔离单人世界验证 JEI、REI、HUD 折叠及常用取放，未完成 Vulkan 或外部联服验收。反馈请附游戏版本、Mod 版本、复现步骤与脱敏的 latest.log，QQ 群 1093770867。
