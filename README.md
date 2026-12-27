# FTB Quests Legacy · Nova 重制版

[![CI](https://github.com/mcyudream/ftb-quests-legacy/actions/workflows/ci.yml/badge.svg)](https://github.com/mcyudream/ftb-quests-legacy/actions/workflows/ci.yml)

Minecraft **1.12.2** · **Cleanroom 0.4.0 正式版（无 alpha）** · **Java 25**

基于 NovaEngineering 的 FTB Quests、FTB Library 与 FTB Utilities，由 **yudream** 维护。保留旧任务格式、整数任务／团队 ID、未知扩展字段、进度与领奖数据；整合现代任务编辑、Markdown 正文、媒体入口、可选 Ponder、ZenScript、动画及中文／拼音搜索。

**[下载正式版](https://github.com/mcyudream/ftb-quests-legacy/releases/latest)** · [完整功能和使用说明](ftb-quests/README.md) · [来源与版权说明](NOTICE.md) · [问题反馈](https://github.com/mcyudream/ftb-quests-legacy/issues)

## 安装

客户端和服务端同时安装以下文件，替换旧版同 Mod ID 的 JAR：

| 文件 | 版本 |
| --- | --- |
| FTB Quests | `FTBQuests-1202.10.0-modern.25.jar` |
| FTB Library | `FTB-Library-NovaEng-5.5.4-modern.9.jar` |
| FTB Utilities（原整合包使用时安装） | `FTB-Utilities-NovaEng-5.5.1-modern.3.jar` |
| ItemFilters（必装，另从原发布页下载） | `1.0.4.2` |

客户端和服务端同时更新 Quests。整合包继续使用 Library modern.9，已安装 FTB Utilities 的整合包使用 modern.3。

只有 `-sources.jar` 后缀的文件为源码，不放进 mods。此仓库的 `media-api` / `mcp-server` 项目是编译接口，不能装进游戏。

正式 CR 0.4.0 专用服务器若未安装 Ponder 或同等 Kirino 客户端隔离修复，请额外安装 Release 中的 `Cleanroom-0.4.0-Server-Compatibility-1.0.0.jar`。这是本次专服验收实际使用的加载器补丁；只在版本精确为 0.4.0 的专服启用。客户端无需安装。源码与说明见 [server-compat](server-compat/README.md)。

Ponder、CraftTweaker／ZenScript、Media API 与 Minecraft MCP Server 保持可选，分别安装对应运行 Mod；[Ponder Legacy](https://github.com/mcyudream/ponder-legacy/releases) 无需随任务系统重复捆绑。公开发行的三个 FTB JAR 不内嵌媒体运行库，已有 Media API 的视频接入继续保留。

## 本版要点

**Quests modern.25** 新增四套任务书主题、整合包默认主题与锁定、子章节折叠导航和自定义主题。可在任务书的调色板入口切换主题。[更新说明](docs/releases/1202.10.0-modern.25.md) · [主题配置指南](ftb-quests/docs/THEMES.md)

**Quests modern.24 / Library modern.9** 修复流体选择器的拼音搜索。在简体中文下输入 `shui` 可以找到「水」。[更新说明](docs/releases/1202.10.0-modern.24.md)

**Quests modern.23** 修复旧版正文的空行显示，连续删除任务时先更新界面，再合并保存。任务书自动备份默认保留最新 10 份，可在 `config/ftbquests/server.cfg` 调整。[更新说明](docs/releases/1202.10.0-modern.23.md)

**Quests modern.22**：隐藏正文思索按钮悬停提示中自动附加的物品／教程 ID，保留“查看思索演示”或自定义提示。见 [修复说明](docs/releases/1202.10.0-modern.22.md)。

**Quests modern.21**：修复章节浮层关闭时停止 tick，导致侧栏悬停无法显示章节名称的问题。父章节、子章节及点击选择恢复，编辑模式和关闭动画时同样生效。Library 仍为 modern.8，见 [修复说明](docs/releases/1202.10.0-modern.21.md) 和 [本版验收](verification/modern21/README.md)。

**Quests modern.20 / Library modern.8**：修复大量物品下搜索反复转拼音的问题，物品索引持有检索键，中文名称／注册名无需等待拼音预热；连续输入取消旧查询并保留列表至新结果就绪。保留 modern.19 的 Windows 输入法激活与章节右键修复。详见 [modern.20 验收](verification/modern20/README.md)。

- **modern.17 Windows 保存热修复**：保持任务根目录不动，完整备份与事务回滚后逐文件原子提交；I/O 失败保留脏状态并间隔 5 秒重试。兼容旧事务记录和任务数据。详见 [发行说明](docs/releases/1202.10.0-modern.17.md)。

- **在原输入框直接编辑中文**：移除“中”按钮、F4 及独立系统编辑窗口；标题、搜索和多行正文接收游戏的 Unicode 字符事件，补充汉字作为完整字符插入与撤销。物品／思索拼音检索保持可用。
- 物品和思索选择器支持中文、英文、注册名／教程 ID、全拼和首字母；`tieding`／`td` 可查询铁锭。索引使用 Cleanroom 自带 ICU，在后台生成与缓存。
- 详情淡入淡出、轻微缩放；侧栏、悬停、画布缩放和开箱过渡更柔和；编辑模式仍即时响应。
- 保留原任务格式；复用原服务端校验与同步。可选思索的搜索链接返回准确场景 ID。

[中文输入与搜索](ftb-quests/docs/INPUT-AND-SEARCH.md) · [动画配置](ftb-quests/docs/ANIMATIONS.md) · [依赖环与编辑性能](ftb-quests/docs/LOADING-AND-EDITING.md)

## Referred Quests 功能

modern.25 包含预览 3 引入的任务进阶规则、奖励分组和可重复任务冷却。字段和使用说明见 [Referred Quests 合并记录](docs/referred-quests-integration.md)。

## 独立构建与 CI

```bash
python3 tools/bootstrap.py
./gradlew --no-daemon :build --console=plain
python3 tools/prepare_release.py
```

使用 Java 25 和 Python 3.11+。依赖按锁文件下载并校验 SHA-256，缓存位于 `.build-deps/`；不依赖维护者的同级工作目录。Cleanroom 编译 SDK 与最低运行基线分别声明；较新的 SDK 不提高最低加载器版本。

CI 在 main、PR、手动运行时构建三个 FTB 模块及独立专服补丁、执行 Quests／Library／补丁单元测试、重混淆、检查产物并保存 JAR／源码包／测试报告。推送与 `release.json` 一致的 `v*` 标签后，在 Linux 构建、Windows 原生文件锁和 IME 上下文检查均通过后自动发布 **非预览** GitHub Release。`SHA256SUMS` 校验下载文件，`BUILD-INFO.json` 记录提交与内容摘要。

## 验证范围

modern.22 的主分支与正式标签 CI 构建、Windows 文件锁与 Windows IME 检查通过，共 106 项单元测试。下载 CI 安装 JAR 后，在正式 CR 0.4.0 上复验有／无 Ponder 的客户端和专服四组合，全部通过；生产归档相对 modern.21 只改变版本信息与思索按钮所在的匿名 class。非预览 Latest 的 11 个发布资产已全部下载校验，四个生产 JAR 与运行验收文件一致。详见 [modern.22 验收](verification/modern22/README.md) 和 [发布文件校验](verification/modern22/published.json)。

modern.21 的有／无 Ponder 客户端和专服四组合使用下载的 CI 安装 JAR 在正式 CR 0.4.0 上复验通过。106 项 Quests／Library／专服补丁单元测试通过；主分支与标签 CI 的构建、Windows 文件锁、Windows IME 检查均通过。正式版 11 个资产已全部下载校验，生产包与运行验收的 CI 文件一致。详见 [modern.21 验收](verification/modern21/README.md) 和 [发布文件校验](verification/modern21/published.json)。

modern.20 在 40919 个物品变体的正式 CR 0.4.0 客户端完成中文、拼音、注册名、模组过滤及快速改词回归；准备后搜索显示时间约 98–101 毫秒（本机受控用例）。背包选取保留数量及 NBT，modern.19 的输入法／章节回归和专服保存重读也通过；单元测试共 106 项。11 个正式版资产已全部下载校验，生产 JAR 与实际游戏验收文件一致。详见 [modern.20 验收与对比](verification/modern20/README.md) 和 [发布文件校验](verification/modern20/published.json)。

modern.19 已在正式 Cleanroom 0.4.0（非 userdev）客户端／专服通过章节右键编辑、平台输入法焦点通知、中文保存与未知字段保留回归。Quests 89 项、Library 13 项、专服补丁 2 项单元测试通过。Windows CI 使用真实 Win32 窗口与正式 CR 0.4.0 处理器检查 IME 上下文关联／解除／重新启用。正式版的 11 个下载资产已全部校验，生产 JAR 与实际验收文件一致；详见 [modern.19 验收](verification/modern19/README.md) 和 [发布文件校验](verification/modern19/published.json)。[modern.18 输入回归](verification/modern18/README.md) 与 [modern.17 发行记录](verification/modern17/README.md) 保留供查阅。

modern.16 历史记录保留在 [原本地版报告](verification/local-modern16/REPORT.md) 和 [原公开构建验收](verification/release/README.md)。

独立系统编辑窗口已移除，中文按游戏键盘字符队列送入原输入框并验证保存；**系统输入法引擎的真实候选词按键流程未自动化实测**。Linux x86_64 游戏回归和 Windows 原生文件锁／IME 上下文检查已验证；Windows/macOS 完整游戏输入法及完整整合包未实测。拼音采用当前显示名及 ICU 的读音，未枚举所有多音字别名。详见使用说明。
