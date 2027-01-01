<div align="center">

# 二游签到助手

**勾选要玩的游戏，轻点一次，回来看今天领到了什么。**

![版本](https://img.shields.io/badge/preview-0.18.4-6155D9)
![维护状态](https://img.shields.io/badge/%E7%BB%B4%E6%8A%A4%E7%8A%B6%E6%80%81-%E6%9A%82%E7%BC%93%E6%9B%B4%E6%96%B0%20%C2%B7%20%E5%81%9C%E6%AD%A2%E7%9C%9F%E6%9C%BA%E6%B5%8B%E8%AF%95-B45309)
![Android](https://img.shields.io/badge/Android-11%2B-277A62)
![Java](https://img.shields.io/badge/Java-17-364766)

[维护说明与安全阻碍](docs/VIVO_ORIGINOS_SECURITY_BLOCKER.md) · [AI Agent 接手指南](AGENTS.md) · [从源码构建](#从源码构建) · [常见问题](docs/FAQ.md) · [更新日志](CHANGELOG.md)

</div>

> [!IMPORTANT]
> **项目维护状态说明（2027-01-02）**
>
> **本项目当前处于暂缓更新状态，原作者不再进行真机测试，也不再承诺手机真机兼容性；后续仍可能不定期仅面向 Android 模拟器环境继续维护并迭代版本号。**
>
> - **暂停真机维护的原因**：作者个人主力机（vivo）升级至 **OriginOS 7（Android 17）** 及 **`com.vivo.safecenter 7.5.1.5`** 后，系统安全中心对非内置白名单应用的无障碍服务实施动态摘除策略——返回桌面或进入系统设置后在 `11ms–1s` 内强制关闭无障碍开关，离开受保护界面约 `8s` 后才临时写回，且在被摘除状态下重启设备会永久关闭。经 8 组 USB 实机隔离对照实验证实，该限制属于系统级非白名单策略，与本应用代码、权限或无障碍配置无关，在合规 Android 应用侧无法根治。完整实证过程与排查结论见 **[vivo OriginOS 7 安全阻碍技术报告](docs/VIVO_ORIGINOS_SECURITY_BLOCKER.md)**。
> - **源码公开与后续协作**：`0.18.4-preview` 已完成已知问题修复、星夜主题自适应图标重绘、死代码清理与 Android 12 模拟器回归验证。全部源码、离线回归测试、构建脚本、稳定性设计约束与实机排查记录均完整公开，欢迎在**其他品牌设备、未受该策略影响的 ROM 或模拟器环境**上有需求的用户自由 Fork、自行构建或接手开发。
> - **给 AI Agent 接手开发者**：如果你使用 AI 编程助手（Codex、Claude Code、Gemini、Antigravity、Cursor 等）阅读并接手本仓库，请先阅读根目录的 **[AGENTS.md](AGENTS.md)** 与 **[开发与验证](docs/DEVELOPMENT.md)**，可直接在无设备环境下运行全部 358 项离线回归并快速理解架构与安全红线。

---

二游签到助手通过 Android 无障碍服务操作已登录的官方社区 App，领取发往游戏内的每日奖励。角色选择、页面识别和签到记录都在手机上处理，无需复制 Cookie 或令牌，也不依赖电脑常开。

<p align="center">
  <img src="docs/images/today.jpg" width="30%" alt="今日页，勾选游戏并启动签到">
  <img src="docs/images/calendar.jpg" width="30%" alt="月历，查看当天每款游戏的领取状态">
  <img src="docs/images/settings.jpg" width="30%" alt="设置，每日提醒和任务中断提醒">
</p>
<p align="center"><sub>今日 · 签到记录 · 提醒设置　｜　0.18 系列界面，使用演示数据</sub></p>

## 支持哪些游戏

| 官方社区 | 游戏内奖励签到 | 0.18.4 开发基准 |
| --- | --- | --- |
| 米游社 | 原神、绝区零 | 2.117.0 |
| 库街区 | 鸣潮、战双帕弥什 | 4.0.0 |
| 森空岛 | 明日方舟、明日方舟：终末地 | 2.8.0 |

社区首页可以自定义游戏排序。助手优先处理当前页面中已勾选、尚待处理的游戏，再寻找下一款。社区积分、付费补签和限时活动奖励不在自动领取范围内。

## 快速上手

1. 在 Android 11 或更高版本的手机上，安装需要的官方社区 App，登录并确认能看到自己的游戏角色。
2. 安装[自行构建的助手](#从源码构建)。在「设置 → 运行权限」开启无障碍服务和悬浮窗，等服务显示已就绪。
3. 在「今日」勾选游戏，点击「绑定」。助手会打开对应社区读取角色，返回后请核对角色和区服。
4. 点击「一键签到」。运行期间保持屏幕解锁，尽量不要切换应用。可随时通过悬浮窗停止。
5. 返回后查看结果。想复查未确认项目，可在「记录」点击「核验今日记录」，该操作不会领取奖励。

> **每日提醒只发送通知。** 需要用户主动开始签到，运行时社区会切换到前台。遇到登录、验证码、协议或陌生授权窗口，请自行处理。

## 怎么判断是否完成

助手先核对角色和官方当日记录，只有确认尚未领取且目标明确时才会尝试领取。已提交但未查到回执时会保留提交状态，降低重复操作风险。游戏签到日按北京时间计算。

| 月历 | 含义 | 建议 |
| --- | --- | --- |
| 🟢 已确认 | 已有官方当日领取记录 | 无需重复运行。到账时间以游戏邮件为准 |
| 🟡 发放或待核验 | 官方正在发放，或已提交尚未确认 | 稍后核验。库街区可在后续查询时同步历史发放状态 |
| 🔴 执行失败 | 本轮未能完成操作或核验 | 查看具体原因，检查网络、版本和弹窗 |
| ⚪ 未签到 | 当天没有确认记录 | 可在当天补跑尚未完成的游戏 |

同一天可能出现多种颜色。点日期可查看当时参与的游戏。更换账号或官方应用版本后，助手会按新环境重新核验。

## 从源码构建

需要 JDK 17、Python 3.10+、Android SDK Platform 36 和 Build Tools 36.0.0。请配置 `JAVA_HOME`、`ANDROID_HOME` 并将 JDK 的 `bin` 加入 `PATH`。项目自带 Gradle 8.13 Wrapper。

~~~sh
git clone https://github.com/Kai0122Chiney/GameCheckin-Android.git
cd GameCheckin-Android
python tools/prepare.py
python tools/prepare.py --check
~~~

首次准备会从上游获取 OCR 模型和 Android 依赖并检查 SHA-256。之后可在 Android Studio 打开仓库根目录，或执行以下命令。

| 平台 | 构建命令 | 调试 APK |
| --- | --- | --- |
| Windows | <code>.\gradlew.bat :app:assembleDebug</code> | <code>app/build/outputs/apk/debug/app-debug.apk</code> |
| Linux / macOS | <code>./gradlew :app:assembleDebug</code> | 同上 |
| Windows 本地工具链 | <code>python tools/build_debug.py</code> | <code>build/preview/game-checkin-debug.apk</code> |

两种构建方式使用各自的调试密钥。升级现有安装时需要同签名，源码包不含原预览版签名。[构建细节与离线验证](docs/DEVELOPMENT.md)

## 隐私与使用边界

- 助手未声明 `INTERNET` 权限，官方社区仍需联网。无障碍服务可读取页面、截屏和模拟点击，悬浮窗用于显示进度和停止操作。请只安装来自可信来源的构建。
- 每日提醒和任务中断通知均可关闭。普通提醒可能受省电策略影响，精确提醒需要系统的「闹钟和提醒」授权。
- **默认导出的日志可能包含角色名、UID 和截图。** 公开反馈请优先使用文字。若需分享，先勾选「去除隐私信息」，逐项检查导出内容，勿在公开 Issue 中上传原始诊断包。
- 这是个人开发的非官方工具。页面和活动会随时变化，版本基准不保证后续兼容。请遵守相关社区与游戏的使用规则。

## 开发与接手

无需手机即可运行核心离线回归测试（共 358 项）。

~~~sh
python tools/test.py
~~~

[AI Agent 接手指南](AGENTS.md) · [vivo OriginOS 7 安全阻碍报告](docs/VIVO_ORIGINOS_SECURITY_BLOCKER.md) · [源码导览与验证记录](docs/DEVELOPMENT.md) · [权限与排障](docs/FAQ.md) · [第三方依赖](THIRD_PARTY.md) · [更新日志](CHANGELOG.md)

作者 · B 站「非安态酥梨糖」
