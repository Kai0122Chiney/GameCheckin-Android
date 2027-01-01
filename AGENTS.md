# AGENTS.md · 接手开发指南（面向 AI Agent 与人类开发者）

本文件为读取本仓库的 AI Agent（Codex、Claude Code、Gemini、Antigravity、Cursor 等）与后续维护者提供最短路径的上下文、命令、架构地图、稳定性红线与已知阻塞说明。

## 1. 项目状态与维护背景

- **当前版本**：`0.18.4-preview`（`versionCode 66`，包名 `com.local.gamecheckin`，Java 17，`minSdk 30`，`compileSdk / targetSdk 36`）。
- **维护状态（暂缓更新 · 停止真机测试）**：由于作者个人主力机（vivo）升级至 **OriginOS 7（Android 17）** 及 **`com.vivo.safecenter 7.5.1.5`** 后，系统安全中心对非内置白名单应用的无障碍服务实施动态摘除策略，原作者不再继续进行手机真机测试或保证真机兼容；项目目前暂缓维护，未来原作者仍可能不定期仅面向 Android 模拟器环境继续迭代后续版本，同时全部代码公开供社区自由接手。
- **接手前必读**：如果你计划排查或修复 vivo / OriginOS 上的无障碍自动关闭问题，**务必先完整阅读 [docs/VIVO_ORIGINOS_SECURITY_BLOCKER.md](docs/VIVO_ORIGINOS_SECURITY_BLOCKER.md)**。已通过 8 组 USB 实机隔离探针排除全部 App 侧代码、清单、权限、截屏标志与电池白名单因素，避免重复投入无效尝试。
- **适合继续开发的场景**：非 vivo 机型、未引入同类非白名单摘除策略的 Android 11–16 ROM、Android 模拟器环境，或后续 Fork 自行适配官方社区新版本页面与新游戏。

## 2. 接手后的第一步（零设备离线验证）

在修改任何代码前，先确认本机环境与离线回归基线（要求 Python 3.10+、JDK 17 且 `java`/`javac` 在 `PATH` 中）：

```sh
# 1. 运行全部 358 项无设备 JVM 回归测试（流程 310 + 页面证据 39 + 提醒时间 9 + 清单权限边界）
python tools/test.py

# 2. 获取并校验全部 6 份固定 SHA-256 的离线 OCR 依赖与模型（已有本地缓存可加 --from-dir PATH）
python tools/prepare.py
python tools/prepare.py --check

# 3. 构建调试 APK（任选其一）
./gradlew :app:assembleDebug          # Linux / macOS
.\gradlew.bat :app:assembleDebug      # Windows（Gradle 8.13 Wrapper）
python tools/build_debug.py           # Windows 直调 SDK（需 JAVA_HOME 与 ANDROID_HOME 含 API 36 / 36.0.0）
```

> **注意**：`tools/prepare.py` 下载的 `.aar`、`.onnx`、`.traineddata` 以及构建生成的 `.signing/`、`*.apk`、`build/` 均已列入 `.gitignore`，切勿提交进 Git。两条构建路线都会把 `app/src/main` 下全部 Java/XML 源码打包进 APK 的 `assets/diagnostics-source.zip` 供诊断核对。

## 3. 代码库架构地图

全部生产源码位于 `app/src/main/java/com/local/gamecheckin/`（共 62 个 Java 类，零第三方 UI 框架，纯原生 Android SDK）：

| 模块 | 核心类 | 职责与关注点 |
| --- | --- | --- |
| **状态与版本基准** | `Store`, `Versions`, `AppVersion`, `ReleaseNotes` | 六款游戏与三社区包名映射、角色/勾选/结果/提交防重持久化；**`Versions.java` 是官方社区支持基准的唯一权威定义** |
| **主界面与日历** | `MainActivity`, `CalendarPanel`, `Twilight`, `SettingsSwitch`, `Appearance`, `TaskFeedback` | 今日/记录/设置三页、星夜自定义绘制、近 12 个月月历（仅展示，不参与领取授权）、深浅主题与结果汇总 |
| **任务调度与中断恢复** | `CheckinService`, `RunOrder`, `RunPolicy`, `RunRecovery`, `SystemPause`, `TaskContinuation`, `FinishReturn`, `ActivityLaunch`, `LaunchWait`, `InterruptionNotice`, `AccessHealth` | 无障碍服务生命周期、同社区当前页面优先排序、失败范围隔离（单游戏/单社区/整轮）、SystemUI/消息误触有限恢复、人工处理后的确认续跑、退出优先直接返回助手 |
| **设备层与派发守卫** | `PhoneDevice`, `ActiveRoot`, `Frame`, `UiActions`, `Waiter`, `Unavailable`, `OverlayText` | 控件树采集（深度与节点数上限拒绝截断）、安全页/协议页检测、截图窗口遮罩、主线程动作派发前实时复核与稳定点击 |
| **三社区流程适配** | `GameFlow`, `MihoyoFlow`, `MihoyoGame`, `MihoyoLane`, `CommunityPage`, `HomeScroll` | 库街区（鸣潮/战双）、森空岛（明日方舟/终末地）、米游社（原神/绝区零）页面导航、自定义游戏排序查找、收起首页有限回顶 |
| **页面观察与视觉后备** | `PageObserver`, `TextControls`, `PageEvidence`, `VisualFlow`, `TemplateMatcher` | 原生控件优先、局部空白控件文字 OCR 与独立截图证据；视觉证据绝不伪造成原生节点 |
| **离线双引擎 OCR** | `SceneOcr`, `OcrClient`, `OcrWorkerService`, `LocalOcr`, `CommandText`, `ProcessDiagnostics` | 主引擎 PP-OCRv6 tiny + ONNX Runtime Android **1.25.1** 运行在非导出 `:ocr` 独立子进程，限时失败后自动回退 Tesseract 4.9.0 局部备用 |
| **身份与奖励校验** | `RoleChoice`, `RewardDay`, `RewardTarget`, `ReceiptDate`, `CheckinHistory` | 角色/区服/UID 核对、北京时间日期校验、唯一“累计+1”月奖励定位、官方当日回执解析（含森空岛日常/活动分类行与库街区发放中回填） |
| **本地提醒** | `Reminder`, `ReminderTime`, `ReminderReceiver`, `ReminderRescheduleReceiver` | 按首页勾选与可选“待发放也提醒”分流；`reminder_prefer_exact` 与系统授权解耦，支持精确/普通闹钟切换 |
| **诊断与去隐私导出** | `LogArchive`, `DiagnosticZip`, `PrivacyExport`, `EvidencePng`, `LogsProvider` | 私有目录证据归档（上限 64 MiB、优先保留故障帧）、可选去隐私导出（角色/UID 匿名化 + XML 重绘结构图，绝不读取原图像素） |

### 支持的官方社区基准（见 `Versions.java`）

| 社区 | 包名 | 0.18.4 开发基准 | 包含游戏 |
| --- | --- | --- | --- |
| 米游社 | `com.mihoyo.hyperion` | `2.117.0` (`2117000`) | 原神 (`genshin`)、绝区零 (`zenless`) |
| 库街区 | `com.kurogame.kjq` | `4.0.0` (`40000`) | 鸣潮 (`wuthering`)、战双帕弥什 (`punishing`) |
| 森空岛 | `com.hypergryph.skland` | `2.8.0` (`200800074`) | 明日方舟 (`arknights`)、明日方舟：终末地 (`endfield`) |

## 4. 不可破坏的核心红线（修改代码前必核对）

以下规则来自 66 个版本的真实故障复盘，修改任何逻辑时**不得**为了“省时间”或“绕过测试”而破坏：

1. **权限最小化与零联网**：`AndroidManifest.xml` 仅允许 `SYSTEM_ALERT_WINDOW`、`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`、`SCHEDULE_EXACT_ALARM` 四项权限，**严禁新增 `INTERNET`、外部存储、通讯录、电话或通知读取权限**（`tests/test_reminder_time.py` 已强制断言）。
2. **先落盘 `submitted` 再点击领取，中断后只核验不重领**：所有领奖点击统一走 `UiActions.claim`。派发前必须在主线程重新定位并校验唯一目标，同步写入 `submitted` 后才发送一次点击；若点击后断网、弹窗异常、空根或服务断连，下次只查官方当日记录，绝不盲目重试领取。
3. **官方当日记录是唯一成功依据**：成功弹窗、累计天数变化或本地月历均不能替代官方当日「领取记录」。库街区「发放中」保持 `pending`；森空岛存在「活动／日常」分类列时，必须匹配同日期同行唯一「日常」标签，仅有活动记录或分类冲突时不得标为成功也不得再次领取。
4. **绝不越过人工安全边界**：遇到登录、密码、滑块/图形验证码、官方用户/隐私协议、库街区付费补签弹窗、系统授权弹窗或陌生前台应用，必须停止自动操作，不得代点「同意」「允许」或绕过锁屏/跨日守卫。
5. **不依赖固定坐标、固定标签顺序或单一配色**：社区首页支持用户自定义排序；入口与按钮定位遵循 `官方包与游戏上下文 → 稳定文字/控件 ID → 局部结构 → 限定区域本地 OCR/模板` 的顺序；所有等待、滑动、重开均有明确次数与时间上限。
6. **严禁降级 ONNX Runtime 版本**：必须保持 `onnxruntime-android-1.25.1.aar`（旧版 `1.23.2` 在部分骁龙 SM8850 设备因误用 SME2 指令会触发 `SIGILL` 崩溃），且主 OCR 引擎必须保持隔离在 `:ocr` 非导出子进程中，不得放宽 `LocalOcr` 备用路径的完整词与置信度门槛。更换原生库时必须校验 64 位 ABI 的 16 KB ELF 页对齐。
7. **去隐私导出必须 Fail-Closed**：`PrivacyExport` 仅处理导出副本、绝不改写本地记录、绝不读取原始 PNG 像素；任何文件脱敏失败必须省略并在 `archive-notes.txt` 记录，禁止回退输出原文。**若在代码中新增 `snapshot`/`observe`/`frame` 阶段标签，务必同步更新 `PrivacyExport.PHASE` 与 `entryName` 白名单。**
8. **版本基准仅由开发维护**：单次签到成功绝不能自动提升 `Versions.java` 的支持基准或消除版本差异红色感叹号。
9. **新安装默认不勾选游戏**：新增游戏也必须默认不选中，且角色、结果、提交防重、月历、提醒与导出按游戏严格隔离。
10. **绝不把真实个人资料写入代码或仓库**：不要提交真实昵称、UID、手机序列号、原始截图、原始诊断包或 `.signing` 正式签名密钥。

## 5. 常见维护任务的操作范式

### A. 适配官方社区 UI 改版（最常见任务）
1. 采集最小化的脱敏控件树 XML（剔除帖子、昵称、UID 等隐私字段），放入 `tests/fixtures/` 对应子目录。
2. 先在 `tests/test_game_flow.py`（或 `tests/PageEvidenceTests.java`）新增回归用例，**确认旧代码在该用例上必然失败**（同时补充错误角色、不同区服、重复候选、遮挡、已提交等负例）。
3. 按最小改动原则修改 `CommunityPage.java`、`GameFlow.java`、`MihoyoFlow.java`、`PageObserver.java` 或 `PageEvidence.java`；如实测确认新版社区完全兼容，再更新 `Versions.java` 基准与 `ReleaseNotes.java`、`app/build.gradle`。
4. 运行 `python tools/test.py` 确认全部离线回归通过，再按需在测试设备验证。

### B. 扩展新游戏
逐项检查并保持完全隔离：`Store`（游戏常量、社区与包名映射、默认不选）→ 流程适配器（`GameFlow` / `MihoyoFlow` / 新社区适配器）→ `CommunityPage` → `RunOrder` → `PageEvidence` / `VisualFlow` → `Versions` → `PrivacyExport.GAME` → `CheckinHistory` → `Reminder` → `MainActivity` 展示与测试覆盖。

### C. 真机 / 模拟器调试注意事项
- **严禁并发运行 `uiautomator` / `UiAutomation` 与真实无障碍任务**：这会直接中断正在绑定的 `CheckinService`。
- **Android 模拟器截图已知差异**：在部分模拟器（例如 MuMu Android 12）中，`AccessibilityService.takeScreenshot()` 可能间歇返回黑屏帧（而 `adb exec-out screencap` 正常）；本应用保留黑屏拒绝点击保护，不能因此关闭黑屏检查。
- **验证报告必须分层诚实陈述**：严格区分「离线 JVM 回放（`tools/test.py`）」「模拟器 / ADB 原生仪器测试」「真机无障碍已有记录核验」与「真机新一天首次领奖」，不能把回放或模拟器结果宣称为真机首领已通过。

## 6. 相关文档索引

- [README.md](README.md)：项目总览、维护状态说明、构建与使用说明
- [docs/VIVO_ORIGINOS_SECURITY_BLOCKER.md](docs/VIVO_ORIGINOS_SECURITY_BLOCKER.md)：vivo OriginOS 7 / Android 17 安全阻碍完整 8 组实验实证报告
- [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md)：0.18.4 变更详情、构建路线与回归测试说明
- [docs/FAQ.md](docs/FAQ.md)：常见使用与排障问答
- [CHANGELOG.md](CHANGELOG.md)：全版本历史更新日志（0.1 至 0.18.4）
- [THIRD_PARTY.md](THIRD_PARTY.md)：离线 OCR 组件、模型哈希与许可证清单
