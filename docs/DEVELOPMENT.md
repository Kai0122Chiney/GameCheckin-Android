# 开发与验证 · 0.18.4-preview

[首页](../README.md) · [AI Agent 接手指南](../AGENTS.md) · [vivo 安全阻碍报告](VIVO_ORIGINOS_SECURITY_BLOCKER.md) · [更新日志](../CHANGELOG.md) · [Android Manifest](../app/src/main/AndroidManifest.xml)

包名为 `com.local.gamecheckin`，`versionCode` 为 `66`，`versionName` 为 `0.18.4-preview`。采用原生 Java 17，`minSdk 30`，`compileSdk / targetSdk 36`。下文的类都在 [com.local.gamecheckin](../app/src/main/java/com/local/gamecheckin/) 中。

> **维护状态说明**：受作者个人 vivo 手机升级 OriginOS 7 安全策略影响（详见 [vivo OriginOS 7 安全阻碍报告](VIVO_ORIGINOS_SECURITY_BLOCKER.md)），本项目当前暂缓更新并停止真机测试；未来仍可能不定期继续维护面向 Android 模拟器的后续版本，源码与测试保持公开供社区接手。

## 一次任务会经过哪些环节

| 环节 | 主要入口 | 修改时要保留的约束 |
| --- | --- | --- |
| 游戏选择与身份 | MainActivity、Store、RoleChoice、Versions | 首装空选。运行期间冻结游戏和角色，按身份、日期及版本判断缓存是否有效 |
| 调度与返回 | CheckinService、RunOrder、TaskContinuation、FinishReturn | 只重排已选待办。恢复前核对前台，用户确认后才继续中断计划 |
| 社区导航 | GameFlow、MihoyoFlow、MihoyoLane、CommunityPage、HomeScroll | 不依赖固定游戏顺序。检查实际页面变化，等待、滑动和重开都有上限 |
| 识别 | Frame、PageObserver、TextControls、PageEvidence、VisualFlow | 优先原生文字和可见结构。截图证据与控件树分离，拒绝歧义和过期目标 |
| 本地文字识别 | SceneOcr、OcrClient、OcrWorkerService、LocalOcr | 推理运行在本地，主引擎使用单独 `:ocr` 进程（ONNX Runtime 1.25.1），备用引擎保留完整词和可信度门槛 |
| 领取与复核 | UiActions.claim、RewardDay、RewardTarget、ReceiptDate | 复读当前页面并核对唯一目标。领取前保存提交，提交后只查记录。成功弹窗不能替代官方记录 |
| 结果与提醒 | CheckinHistory、TaskFeedback、Reminder、ReminderTime | 历史月历不授权本次领取。提醒区分尚未签到、待发放和待核验 |
| 日志导出 | LogArchive、DiagnosticZip、PrivacyExport、LogsProvider | 仅处理导出副本。隐私模式处理失败时不得回退原始敏感内容 |

## 0.18.4 的关键变化

1. **同步森空岛新版明日方舟版区动态优先识别**：`CommunityPage` 新增同行顶部工具检测 `row(f, a, b)`，补充森空岛 2.6+/2.8+ 明日方舟版区「卫戍战绩／卫戍攻略」识别，与 `GameFlow.arknightsBoard` 保持一致；补充了正反例与终末地冲突歧义回归断言，拒绝信息流文本或错位节点误判。
2. **补齐去隐私导出阶段文件名白名单**：`PrivacyExport` 将 0.14.6–0.18.3 新增的合法诊断阶段（`manual-wait`、`update-closed`、`web-controls`、`record-locate`、`record-stable`、`claim-stable`、`visual-target`、`visual-check`、`visual-reminder-closed`、`visual-update-closed`）及 `home-scroll-check` 补入 `PHASE` / `tag` / `entryName` 白名单，未知或私密文件名仍保持匿名为 `hidden-file-N`。
3. **清理冗余代码与无效开销**：
   - `GameFlow`：移除未使用的 `adSkips` 字段、已被 `PageObserver.emptyWeb` 取代的死方法 `emptyKuroWeb`（原测试改为直接验证生产 `PageObserver.emptyWeb`），并化简 `recordRegion()` 中不可达分支。
   - `MainActivity`：移除 `updateFeedback()` 中每次刷新重复读取日志却从未使用的 `latestLog` / `diagnosticLog` 局部变量，以及无调用方的二参 `start(boolean, boolean)` 重载。
   - `TemplateMatcher`：移除无调用方的 `atScale(...)`。
   - `MihoyoFlow`：移除无调用方的 `ROLE_SERVER` 常量与 `genshinBoard(Frame)` 方法。
   - `ActivityLaunch`：移除未使用的 `android.os.Bundle` 导入。
4. **重绘星夜主题自适应应用图标**：将旧版静态 `ic_checkin.xml` 升级为与首页 `Twilight` 卡片视觉统一的 Android 自适应矢量图标（`ic_checkin.xml` + `ic_checkin_bg.xml` + `ic_checkin_fg.xml` + `ic_checkin_mono.xml`），保留紫蓝星夜渐变、层叠山影、暖月四芒星与圆角对勾，并兼容 Android 13+ Material You 单色主题图标。
5. **文档与接手资料完善**：新增根目录 [AGENTS.md](../AGENTS.md) 与 [vivo OriginOS 7 安全阻碍报告](VIVO_ORIGINOS_SECURITY_BLOCKER.md)，同步更新使用说明、排障问答与版本日志。

## 0.18.3 保留的关键适配说明

冬日横幅曾把明日方舟的记录入口推到旧屏高范围之外。现在 `GameFlow.recordScope` 将候选限定在唯一的区服行与月累计签到行之间，再检查文字或相邻帮助按钮的结构。不会按横幅上活动卡片的序号领取月奖励。

活动奖励和日常奖励可能共用同一天的日期。`PageEvidence.AkRows` 按标签与日期的行位置区分两者。存在分类时需要同一行的日常证据。只有活动记录或分类矛盾时，保留未确认状态。无分类的旧列表保留日期兼容逻辑。[冬日页面样本](../tests/fixtures/skland-dec30/) 包含最小化控件树，可用于再现横幅高度变化和同日双记录。

## 构建路径

1. 使用 [prepare.py](../tools/prepare.py) 获取固定哈希的构建依赖。已有缓存时可用 `python tools/prepare.py --from-dir PATH`，目录需按仓库相对路径存放相同文件。使用 `--check` 仅做校验。
2. 使用 Gradle Wrapper 8.13 和 Android Gradle Plugin 8.13.2，或在 Windows 用 [build_debug.py](../tools/build_debug.py) 直接调用 SDK 工具链。Gradle 首次运行还需要下载发行包和插件。Windows 脚本在依赖齐备后可离线运行。
3. 两条路线均会将当前 Java 和 XML 源码写入 APK 的 `assets/diagnostics-source.zip`，方便对照诊断版本。Windows 脚本会在 `.signing` 中生成本地调试密钥，仅适合测试，不得用于正式发布。
4. 构建时使用独立项目目录。避免在工作树内保存私人日志、账号配置或截图。更新 OCR 依赖时同步核对许可证、模型字典、ABI 和 16 KB 页兼容性。

## 回归层次

使用 Python 3.10+、JDK 17，从根目录运行 `python tools/test.py`。测试生成物位于 `build/` 下。脚本按顺序运行三个套件，后者会复用前者编译的类。

| 套件 | 0.18.4 验证结果 | 验证范围 |
| --- | --- | --- |
| [流程回放](../tests/test_game_flow.py) | 310 项 | 核心流程、控件树、延迟、错误角色、森空岛新版版区识别、领取与防重 |
| [页面证据](../tests/test_page_evidence.py) | 39 项 | 截图文字输入、识别策略、超时与恢复 |
| [提醒时间](../tests/test_reminder_time.py) | 9 项及权限检查 | 时区、跨年、夏令时和 Manifest 权限范围 |

控件树中的角色、数字标识和无关信息流已替换或移除。测试使用框架替身，不会调用 ADB、登录账号或领取奖励。回放通过不代表真机 OCR、厂商后台策略与网络行为均已验证。

### Android 12 模拟器成品验证边界（0.18.4-preview）

- `0.18.4-preview`（`versionCode 66`）已完成离线构建（内嵌 70 份 Java/XML 源码逐字节一致，`javac -Xlint:all,-serial,-processing` 零逻辑/未检查警告）以及专用 Android 12 模拟器成品检验，覆盖安装启动、无障碍服务绑定、星夜自适应图标与主界面渲染，以及多套原生 Android 仪器测试（状态、任务隔离、主线程派发、隐私导出、页面证据与外观、月历、提醒、`:ocr` 独立进程 ONNX Runtime 1.25.1 + LocalOcr 备用接续）。
- `0.18.4-preview` **未在 vivo 真机安装或执行新一天真实首领**（vivo OriginOS 7 阻塞原因已另见专门技术报告），公开源码的跨机型实跑与社区后续改版适配由社区接手者按需自行验证。

## 新增页面适配时

先保留可复现的最小脱敏样本，再断言旧行为失败和新行为通过。至少覆盖错误角色、不同区服、时间变化、移动按钮、重复文字、遮挡、页面残留和已提交状态。避免用固定坐标或单一颜色推断身份。新增游戏还要检查队列、版本、月历、提醒以及日志脱敏是否按游戏隔离。完整约束清单见 [AGENTS.md](../AGENTS.md)。
