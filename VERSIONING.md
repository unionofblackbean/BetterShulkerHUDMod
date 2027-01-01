# Versioning

本文件是 BetterShulkerHUDMod 的版本与命名权威规范。执行由 `scripts/Test-VersionManifest.ps1`
强制保证：`versions.json` 是唯一事实源，与各 `versions/<mc>/gradle.properties`、
`fabric.mod.json`、构建脚本、产物文件名全链一致性不符即构建门禁失败。

## GitHub Releases

统一标题：`[MC <游戏版本或范围>][Mod <实际 Mod 版本>] <更新摘要>`。

- 单版示例：`[MC 26.1.x][Mod 1.8.18] 连续取物时保持背包开启`。
- 多版同号示例：`[MC 26.4 / 26.4.1][Mod 2.4.0-beta.2] JEI 避让与客户端前置检查`。同号不表示共用一个 JAR。
- 多版不同号：标题列出各实际版本；正文按 Minecraft 升序列出「游戏版本 | Mod 版本 | 主 JAR」，注明沿用的旧包。标题内的两列不能按位置互相配对。历史批次如 `v1.8.20` 使用 `[Mod 1.0.x.x]` 汇总十个不同的四段版本号，正文逐包注明。
- `26.1`、`26.1.1` 和 `26.1.2` 是三个不同的精确目标。只有主 JAR 声明整个区间（例如 `>=26.2 <26.3`）才写 `26.2.x`。有限连续区间用 `1.21.6–1.21.8`；不连续目标用 ` / `。声明范围不是实测范围。
- 发布前检查每个主 JAR 的 `fabric.mod.json` 中的 `id`、`version`、`depends.minecraft` 和 SHA-256。新包与 `versions.json` 不一致时阻止发布；历史包以包内声明为准，不用源码目录或标签反推。

## 产物命名

现行（唯一允许，自 2.2.3 / 2.1.3 / 2.0.6 批次生效）：

`BetterShulkerHud-<mod-semver>+mc<minecraft-version-or-range>.jar`

源码包为同名 `-sources.jar`，不能安装。**只包含一个实际 Mod 版本**的发布可使用 `v<Mod版本>`（如 `v2.4.0-beta.2`），即使包含多个游戏版本。多 Mod 版本混合发布使用列车标签 `release-YYYY.MM-rN[-beta.N]`。已有标签、附件和文件哈希不重写。

精确目标写 `+mc26.4`、`+mc26.4.1`；整段兼容写 `+mc26.3.x`；有限区间在文件名里用 ASCII 连字符。历史 `+mc26.3.jar` 按包内 `>=26.3 <26.4` 解释。

### 命名迁移映射（历史 → 现行）

| 时代 | 旧格式（仅存于归档） | 示例 |
|------|---------------------|------|
| 1.8.x 内部构建 | `better-shulker-hud-<mc>-<mod>+mc<mc>.jar` | `better-shulker-hud-1.21.1-1.8.22+mc1.21.1.jar` |
| 2.0.x–2.2.2 过渡发布 | `BetterShulkerHud-<mc>-<mod>.jar` | `BetterShulkerHud-26.2-2.2.2.jar` |
| **现行** | `BetterShulkerHud-<mod>+mc<mc>.jar` | `BetterShulkerHud-2.2.3+mc26.2.jar` |

历史 jar 不重命名、不重发；用户侧按上表对应即可。

## 版本语义

- MC 版本只表达兼容性，不决定 mod 版本。同一功能线可因各 Minecraft 适配成熟度而采用不同的 beta 补丁号；以版本清单和每版 JAR 内元数据为准。
- PATCH = 兼容性 bug 修复；MINOR = 兼容性新功能；MAJOR = 不兼容的工作流/配置变更。
- 新预览版使用 `X.Y.Z-alpha.N`、`X.Y.Z-beta.N` 或 `X.Y.Z-rc.N`，N 为从 1 开始的整数。保留历史 `.ux.3` 等后缀，不能复用同一 MC/Mod 号发布不同内容。

## 功能线（feature lines）

| 线 | 状态 | 说明 |
|----|------|------|
| `2.4.x` | beta（26.4、26.4.1） | 固定物资监视、工程备料、来源策略、跨盒智能合并，见[物资工具](GUIDE-26x-materials.md) |
| `2.2.x` | active（26.1、26.1.1、26.1.2、26.2、26.3 的 ux.3 预览） | 含完整 Storage 网络协议：潜影盒/末影箱/收纳袋服务端校验存取、整组交换回退、Portable Return 追踪、Client GameTest；26.1.2 从旧 2.0.x 经移植和测试后主动升级此线 |
| `2.1.x` | active（1.21.1/1.21.4/1.21.9-1.21.10）、beta（1.21.6-1.21.8） | 2.2.x 的 1.21.x 适配层；1.21.6-1.21.8 已完成 tooltip 遮挡修复，等待 1.21.7 人工验收 |
| `2.0.x` | maintenance（1.21.11） | 仅安全修复，不加新功能；26.1.2 的旧 2.0.x 为历史版本 |
| `1.8.x` | **legacy，已终结** | 经典功能集。最终版 1.8.22；源码仅存于 `legacy/1.8.22/`（无 2.x 继任者的三个 MC 范围）与归档 `-sources.jar`。只接受致命安全问题的定点修复，且修复后以 `1.8.23` 发布 |
| `1.8.22-container-safe` | **已废弃** | HUD 容器保留变体（26.2）。其客户端-服务端容器同步语义已被 2.2.x `StorageActionPayload`/`StorageServerUtil` 协议正式实现并超越（服务端校验、更多存储类型、回归测试）。不再维护，用户迁移至 2.2.x |

## 源码目录规则

- 活跃源码只允许存在于本仓库 `versions/<mc-version>/`，且必须登记进 `versions.json`
  （门禁强制目录与清单一一对应）。
- 禁止用 mod 版本号命名源码目录；禁止仓库外再建完整副本（历史教训：12 个无 git
  追踪的副本导致修复漂移与版本号失控，已于 2026-08-29 全部冻结；盘点和回调决策见
  [`docs/SOURCE_CONVERGENCE.md`](docs/SOURCE_CONVERGENCE.md)）。
- 经典线保育源码位于 `legacy/1.8.22/`，仅覆盖无 2.x 继任者的 MC 范围
  （1.21、1.21.2-1.21.3、1.21.5），不参与 CI（与 legacyRoot 同策略）。

## 发布流程

1. 修改代码于对应 `versions/<mc>/`。
2. 在 `versions.json` 更新受影响版本的 `modVersion`、状态及真实适配矩阵；同功能线的不同 beta 补丁号须在更新记录中说明。
3. `scripts/Build-All.ps1`（或 CI matrix）构建全部维护线。
4. `scripts/Test-VersionManifest.ps1` 必须通过。
5. 单一 Mod 版本每个目标使用相同的标签版本校验，例如进入 26.4、26.4.1 各自目录执行 `./gradlew verifyReleaseVersion build '-PreleaseModVersion=2.4.0-beta.2'`。构建脚本不会用标签覆盖项目版本。
6. 发布列车使用 `scripts/Get-ReleaseMatrix.ps1` 与 `scripts/New-ReleaseBundle.ps1` 对照当次清单核验标题。历史项目保留原始快照，不以旧标题重新发布当前代码。
7. 发布前核对范围、JAR 元数据、源码包与 SHA-256，预览版不替换正式版 Latest。
