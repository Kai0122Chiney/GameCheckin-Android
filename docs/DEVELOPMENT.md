# 开发与验证 · 0.18.3-preview

[首页](../README.md) · [更新日志](../CHANGELOG.md) · [Android Manifest](../app/src/main/AndroidManifest.xml)

包名为 com.local.gamecheckin，versionCode 为 65。采用原生 Java 17，minSdk 30，compileSdk / targetSdk 36。下文的类都在 [com.local.gamecheckin](../app/src/main/java/com/local/gamecheckin/) 中。

## 一次任务会经过哪些环节

| 环节 | 主要入口 | 修改时要保留的约束 |
| --- | --- | --- |
| 游戏选择与身份 | MainActivity、Store、RoleChoice、Versions | 首装空选。运行期间冻结游戏和角色，按身份、日期及版本判断缓存是否有效 |
| 调度与返回 | CheckinService、RunOrder、TaskContinuation、FinishReturn | 只重排已选待办。恢复前核对前台，用户确认后才继续中断计划 |
| 社区导航 | GameFlow、MihoyoFlow、MihoyoLane、HomeScroll | 不依赖固定游戏顺序。检查实际页面变化，等待、滑动和重开都有上限 |
| 识别 | Frame、PageObserver、TextControls、PageEvidence、VisualFlow | 优先原生文字和可见结构。截图证据与控件树分离，拒绝歧义和过期目标 |
| 本地文字识别 | SceneOcr、OcrClient、OcrWorkerService、LocalOcr | 推理运行在本地，主引擎使用单独进程，备用引擎保留完整词和可信度门槛 |
| 领取与复核 | UiActions.claim、RewardDay、RewardTarget、ReceiptDate | 复读当前页面并核对唯一目标。领取前保存提交，提交后只查记录。成功弹窗不能替代官方记录 |
| 结果与提醒 | CheckinHistory、TaskFeedback、Reminder、ReminderTime | 历史月历不授权本次领取。提醒区分尚未签到、待发放和待核验 |
| 日志导出 | LogArchive、DiagnosticZip、PrivacyExport、LogsProvider | 仅处理导出副本。隐私模式处理失败时不得回退原始敏感内容 |

## 0.18.3 的关键变化

冬日横幅曾把明日方舟的记录入口推到旧屏高范围之外。现在 GameFlow.recordScope 将候选限定在唯一的区服行与月累计签到行之间，再检查文字或相邻帮助按钮的结构。不会按横幅上活动卡片的序号领取月奖励。

活动奖励和日常奖励可能共用同一天的日期。PageEvidence.AkRows 按标签与日期的行位置区分两者。存在分类时需要同一行的日常证据。只有活动记录或分类矛盾时，保留未确认状态。无分类的旧列表保留日期兼容逻辑。

[冬日页面样本](../tests/fixtures/skland-dec30/)包含最小化控件树，可用于再现横幅高度变化和同日双记录。若新界面不再暴露分类信息，仍需结合实际页面核查。

## 构建路径

1. 使用 [prepare.py](../tools/prepare.py) 获取固定哈希的构建依赖。已有缓存时可用 python tools/prepare.py --from-dir PATH，目录需按仓库相对路径存放相同文件。使用 --check 仅做校验。
2. 使用 Gradle Wrapper 8.13 和 Android Gradle Plugin 8.13.2，或在 Windows 用 [build_debug.py](../tools/build_debug.py) 直接调用 SDK 工具链。Gradle 首次运行还需要下载发行包和插件。Windows 脚本在依赖齐备后可离线运行。
3. 两条路线均会将当前 Java 和 XML 源码写入 APK 的 assets/diagnostics-source.zip，方便对照诊断版本。Windows 脚本会在 .signing 中生成本地调试密钥，仅适合测试，不得用于正式发布。
4. 构建时使用独立项目目录。避免在工作树内保存私人日志、账号配置或截图。更新 OCR 依赖时同步核对许可证、模型字典、ABI 和 16 KB 页兼容性。

## 回归层次

使用 Python 3.10+、JDK 17，从根目录运行 python tools/test.py。测试生成物位于 build/ 下。脚本按顺序运行三个套件，后者会复用前者编译的类。

| 套件 | 0.18.3 验证结果 | 验证范围 |
| --- | --- | --- |
| [流程回放](../tests/test_game_flow.py) | 309 项 | 核心流程、控件树、延迟、错误角色、领取与防重 |
| [页面证据](../tests/test_page_evidence.py) | 39 项 | 截图文字输入、识别策略、超时与恢复 |
| [提醒时间](../tests/test_reminder_time.py) | 9 项及权限检查 | 时区、跨年、夏令时和 Manifest 权限范围 |

控件树中的角色、数字标识和无关信息流已替换或移除。测试使用框架替身，不会调用 ADB、登录账号或领取奖励。回放通过不代表真机 OCR、厂商后台策略与网络行为均已验证。

0.18.3 在 Android 12 和森空岛 2.8.0 上确认了已有的明日方舟日常记录，并从残留弹窗重新核验后返回助手。该次未实际领取新一天的奖励。新一天首次领取路径有回放覆盖，终末地也未在本次版本上做完整实测。

## 新增页面适配时

先保留可复现的最小脱敏样本，再断言旧行为失败和新行为通过。至少覆盖错误角色、不同区服、时间变化、移动按钮、重复文字、遮挡、页面残留和已提交状态。避免用固定坐标或单一颜色推断身份。新增游戏还要检查队列、版本、月历、提醒以及日志脱敏是否按游戏隔离。
