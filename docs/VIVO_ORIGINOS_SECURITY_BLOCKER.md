# vivo OriginOS 7（Android 17）无障碍动态摘除安全阻碍技术报告

[返回首页](../README.md) · [AI Agent 接手指南](../AGENTS.md) · [开发与验证](DEVELOPMENT.md)

本报告记录了原作者决定自 **`0.18.4-preview`** 起停止手机真机测试、暂缓日常维护（后续仅可能不定期维护 Android 模拟器版本）的直接技术根因。全部结论均来自 **2027-01-01** 在真实设备上通过 USB ADB 完成的 **8 组隔离对照实验**，已隐去个人设备序列号与账户信息，仅供后续开发者与 AI Agent 查阅，避免重复走弯路。

---

## 一、故障现象与最终结论

### 观察到的实际现象
1. 在系统「设置 → 无障碍」中手动打开本助手的 `CheckinService` 后，退回服务列表甚至停留在设置页约 **1 秒内**，系统开关即自动变为「关闭」。
2. 在桌面（`com.bbk.launcher2`）开启无障碍服务后，**`11ms–331ms`** 内即被系统自动从 `enabled_accessibility_services` 中摘除。
3. 切回助手首页或切换到任意普通未受保护应用后，经过精确约 **8.0 秒**，系统又会自动将 `CheckinService` 临时写回 `enabled_accessibility_services`。
4. 一旦用户在桌面或设置页状态（即服务处于被摘除期间）**重启手机**，或安全中心状态重置，临时摘除会变为**永久关闭**（重启后回到助手等待超过 14 秒不再恢复）。
5. 同机侧载安装的知名第三方无障碍应用（以 `hello.litiaotiao.app` 为对照组）在上述所有场景中**全程保持开启，从未被摘除**。

### 确定性技术结论
- **直接执行者**：vivo 系统安全中心 **`com.vivo.safecenter`**（版本 `7.5.1.5`，常驻运行 `PaySafeService` 与 `WifiChangeBroadcastService`，持有 `WRITE_SECURE_SETTINGS`、`SET_ACTIVITY_WATCHER`、`REAL_GET_TASKS`、`MANAGE_APP_OPS_MODES` 等系统特权权限）。
- **根因判定**：`com.vivo.safecenter` 在 **OriginOS 7（Android 17 / API 37）** 上对**未进入其内置信任白名单的第三方无障碍服务**实施动态管控——进入受保护前台应用（已实证包含桌面 `com.bbk.launcher2`、系统设置 `com.android.settings` 等）时立即将其写入磁盘摘除，离开受保护界面约 8 秒后再临时恢复。
- **App 侧无法根治**：实验已 100% 证实，即便是一个**仅 6 行空白代码、零权限、无界面、无截屏能力、`targetSdk=33` 且无障碍 XML 与常驻对照组逐项完全一致**的全新应用，在完成安装后短暂异步风控扫描后，切回桌面同样会在 **13ms** 内被 `com.vivo.safecenter` 摘除。因此在 Android 标准权限与合规应用开发边界内，不存在能够根治该问题的代码或清单改动。

---

## 二、实测设备与系统基线

| 项 | 观测值 |
| --- | --- |
| 设备平台 | vivo 手机，Android 17（SDK 37），`OriginOS 7`（`PD2547E_A_17.1.15.5.W10.V000L1`） |
| 参与管控的系统组件 | `com.vivo.safecenter` `7.5.1.5`（经应用商店自系统内置 `7.5.1.0` 更新） |
| 常驻安全服务 | `com.vivo.safecenter/.paysafe.PaySafeService`、`WifiChangeBroadcastService` |
| 相关系统设置观测值 | `com.vivo.safecenter.Settings.paysafe=3`、`next_perm_status_control_switch=1` |
| 本应用状态 | `AppOps`（`BIND_ACCESSIBILITY_SERVICE` / `ACCESS_ACCESSIBILITY` / `ACCESS_RESTRICTED_SETTINGS` / `SYSTEM_ALERT_WINDOW`）全部为 `allow`；`exit-info` 无任何崩溃或异常退出记录 |
| 对照组状态 | 侧载安装的 `hello.litiaotiao.app/hello.litiaotiao.app.LttService`（`capabilities=33`，非应用商店安装，位于 `deviceidle whitelist`）全程稳定存活 |

---

## 三、8 组控制变量实验与证伪过程

每次对照实验均通过 ADB 实时监听 `dumpsys settings` 中 `enabled_accessibility_services` 的写入事件（记录确切写入包名 `pkg:com.vivo.safecenter` 与 `_id` 变化）以及 `dumpsys accessibility` 绑定状态；所有临时探针 APK 均在单组实验完成后立刻卸载并复原手机状态。

| 组别 | 实验设计 / 变量控制 | 观测结果 | 排除 / 证实的结论 |
| --- | --- | --- | --- |
| **1. 只读基线** | 采集系统属性、`dumpsys accessibility` / `settings` / `appops` / `exit-info` / `com.vivo.safecenter` | 确认 `AppOps` 全部放行、进程无崩溃；`enabled_accessibility_services` 修改来源确认为 `com.vivo.safecenter` | **排除**应用崩溃、`AppOps` 拒绝与权限未授 |
| **2. 前台包名对照** | 桌面开启 → 切助手首页 → 回桌面 → 助手首页等恢复后**直切计算器**（`com.android.bbkcalculator`，不在本应用 `accessibility.xml` 的 `packageNames` 内）→ 直切系统设置（`com.android.settings`） | 桌面 **331ms / 11ms** 内摘除；助手首页 **8.008s** 写回；直切计算器停留 5s **全程存活**；直切系统设置 **1s 内摘除** | **证伪假说：`packageNames` 作用域触发摘除**；锁定为针对特定受保护前台应用（桌面、设置等）动态摘除 |
| **3. 脱离助手恢复 + 电池白名单对照** | (a) 桌面被摘除状态下直接启动计算器（不打开本助手）；(b) 临时把 `com.local.gamecheckin` 加入 `deviceidle whitelist`（`standby_bucket=5`，与对照组一致） | (a) 进计算器第 **8s** 自动写回，回桌面立即再摘除；(b) 加入电池白名单后回桌面 **1s 内仍被摘除** | **证伪假说：电池优化白名单 / Doze / 冻结机制**；证实安全中心在离开受保护前台 8s 后统一尝试临时恢复 |
| **4. 极简克隆探针（短时 16s）** | 构建全新自签隔离探针 `V3_LTTCLONE`（无白名单、`targetSdk=33`、无 `canTakeScreenshot`、无 `packageNames`、无悬浮窗、`capabilities=33`、`feedbackSpoken`），安装后 16s 内切桌面/设置 | 短时窗口（0–16s）内存活 | 初步呈现“可能与能力/清单差异有关”的**阶段性现象**（后在实验 7–8 揭示为异步扫描延迟造成的假阴性） |
| **5. 截屏与 `accessibility.xml` + 悬浮窗撤权对照** | (a) `V1_CONTROL` 探针完整复用本助手 `accessibility.xml`（含 `canTakeScreenshot="true"`、`packageNames`、`targetSdk=36`），无 Activity/额外权限（测 11s）；(b) 运行时撤销本助手 `SYSTEM_ALERT_WINDOW` | (a) 11s 内未触发；(b) 撤销本助手运行时悬浮窗权限后，回桌面 **1s 内仍被摘除** | **证伪假说：运行时悬浮窗权限触发** |
| **6. 全清单空代码探针 `V4_FULLMANIFEST`** | 仅 20 行空代码、无原生库、无 OCR、全新包名与全新签名，包含完整清单声明与空 `MainActivity` | Phase A（安装后前 4s）存活；Phase B（约第 10s 启动主页并回桌面）**1s 内被 `com.vivo.safecenter` 摘除** | **彻底排除：包名黑名单、旧签名、原生库/OCR、全部业务代码** |
| **7. 精简权限探针 `V5_GROUPA`（长时追踪）** | 移除全部悬浮窗、自启动、闹钟、通知权限与 `<queries>`，仅保留最小服务与界面，延长观察时间 | 安装后 0–18s（桌面/主页/设置）**全程存活**；距安装约 **28s** 后从计算器回桌面，**1s 内被摘除** | **关键发现：安全中心存在安装后约 10–28s 的异步风险扫描/策略刷新延迟**！短于 20s 的探针测试必然产生假阴性 |
| **8. 终极证伪：`V3_LTTCLONE` 长时实验** | 复测实验 4 的极简探针：**仅 6 行空白 `AccessibilityService`、零权限、无 `MainActivity`/桌面图标、无 `canTakeScreenshot`、无 `packageNames`、`targetSdk=33`、`capabilities=33`、`feedbackSpoken`**（无障碍 XML 与常驻不掉的对照组逐项完全一致），安装后在计算器停留 10s 再回桌面 | 安装后 `7.6s` 时 `com.vivo.safecenter:ui` 解冻，进计算器精确 **`8.012s`** 触发安全中心事件；`12.9s` 时返回桌面 `com.bbk.launcher2`，仅 **`13ms`** 后即被 `com.vivo.safecenter` 摘除；同屏 `hello.litiaotiao.app` 全程未受影响 | **100% 最终定论：与任何 App 代码、清单、权限、SDK 版本或无障碍 XML 配置均无关，纯属系统安全中心内部非白名单应用的动态摘除策略** |

---

## 四、给后续研究者与 AI Agent 的重要提示

### 1. 排查同类问题时谨防「异步扫描假阴性陷阱」
实验 4、5、7、8 共同证明了一个极易误导调试者的系统行为：**新安装的探针 APK 在安装后的前 10–28 秒内往往不会被 `com.vivo.safecenter` 立即摘除**，直到安全中心完成后台异步扫描/策略同步并触发一次前台切换后才会生效。如果测试脚本在安装后十余秒内就结束并卸载探针，会得出“删掉某项权限/属性就修好了”的错误结论。任何复测必须观察超过 30 秒并覆盖「普通应用停留 ≥10s → 切回桌面/设置」完整周期。

### 2. 已排除的无效优化方向（勿重复尝试）
以下方向已在实机上证明**无法**解决 OriginOS 7 上的 `com.vivo.safecenter` 摘除问题：
- 修改 `accessibility.xml` 的 `packageNames`、`canTakeScreenshot`、`accessibilityFlags`、`eventTypes` 或 `feedbackType`
- 降低 `targetSdk`（如降至 33）
- 移除 `SYSTEM_ALERT_WINDOW`、`POST_NOTIFICATIONS`、`SCHEDULE_EXACT_ALARM`、`RECEIVE_BOOT_COMPLETED` 或 `<queries>`
- 更换包名、重新签名、移除 OCR 原生库或精简业务代码
- 加入电池优化白名单（`deviceidle whitelist` / `standby_bucket=5`）或前台加锁

### 3. 本次未触碰的系统边界
- 实验全程严格保持系统全局安全策略不变，**未尝试关闭系统全局支付安全开关**（如 `com.vivo.safecenter.Settings.paysafe` 或全局安全防护），也不建议任何工具诱导用户关闭手机支付防护来换取自动签到。
- 用户已在手机系统设置与 i 管家侧核对，当前系统界面未提供针对个人自研无障碍应用的单独豁免开关。

### 4. 后续可行的替代技术路线（供 Fork / 社区参考）
如果你希望继续使用或演进本项目，可以考虑以下方向：
1. **继续在非受限设备维护本 Android 仓库**：在未实施同类非白名单摘除策略的其他品牌机型、旧版系统或 Android 模拟器上，本项目的 `0.18.4-preview` 架构与离线 OCR 识别链依然完整可用。
2. **转向 PC + Android 模拟器纯 ADB 路线**：如果设备长期在电脑侧可用，直接由电脑通过 `adb exec-out screencap` + `uiautomator dump` + 本地 OCR 驱动模拟器内官方社区，可完全脱离手机端 `AccessibilityService` 权限管控与部分模拟器无障碍截屏黑屏问题。
3. **高级用户授权通道（仅限有明确风险认知的个人 Fork）**：在持有 ADB / Shizuku 权限的个人设备上监控与重绑服务属于非标准普通应用路径，本仓库出于最小权限与安全边界原则不予内置。
