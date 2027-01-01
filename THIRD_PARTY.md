# 第三方组件和资源

[项目首页](README.md) · [应用内许可证目录](app/src/main/assets/licenses/)

| 组件 | 用途 | 来源和声明 |
| --- | --- | --- |
| Tesseract4Android 4.9.0 和 chi_sim | 离线中文文字识别备用路径 | [依赖清单](third_party/ocr/dependencies.json) · [组件许可及声明](app/src/main/assets/licenses/OCR-NOTICE.txt) |
| PaddleOCR PP-OCRv6 tiny | 检测和识别截图文字，字典与模型一同校验 | [模型信息与哈希](third_party/scene-ocr/dependencies.json) · [Apache 2.0](app/src/main/assets/licenses/PaddleOCR-LICENSE.txt) |
| ONNX Runtime Android 1.25.1 | 本地模型推理 | [MIT](app/src/main/assets/licenses/ONNX-Runtime-LICENSE.txt) · [第三方声明](app/src/main/assets/licenses/ONNX-Runtime-ThirdPartyNotices.txt) |
| Gradle Wrapper 8.13 | 下载和运行指定 Gradle 发行版 | [Gradle 许可证](https://github.com/gradle/gradle/blob/v8.13.0/LICENSE) |

模型及 AAR 通过构建准备脚本从上游获取。应用运行时不从远端下载模型。依赖清单中的下载来源、SHA-256 和仓库内许可证用于复核对应版本。

本项目与所列官方社区及游戏厂商没有隶属或授权关系。游戏及社区名称、图标和界面元素归相应权利人所有，模板仅用于识别相应入口和界面状态。各第三方组件许可仅适用于对应组件。本仓库未为项目自有代码另行指定开源许可证。
