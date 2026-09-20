# Lumora

Lumora 是一款面向摄影观察与复盘的 Android 本地相册工具。它将照片浏览、直方图、色彩采样、明度 Zone 分析、AI 辅助分析与可编辑的 JPG 分析卡整合在同一工作流中。

当前版本：`3.1`

## 主要功能

- 本地相册浏览、缩放查看与照片排序。
- RGB / 明度直方图。
- 单点色彩采样，支持 RGB、CIE Lab 与放大十字取点框。
- AI 图片分析与改进建议，支持自定义智谱 API Key、视觉模型和提示词。
- 照片分析卡：色彩采样、明度采样、用户分析、完整预览与 JPG 导出。
- 最多 8 个色彩点和 5 个明度点，支持添加、选择、拖动和删除。
- HSB、D65 CIE Lab、线性 sRGB 灰度图与 Digital Tonal Zone Approximation。
- Zone 0–X 曝光近似、占比前三自动显示、多选彩色蒙版、透明度调节和明度点标记；直方图保持普通 0–255 明度曲线。
- 分析卡按色彩分析、直方图、明度分析、原图、照片分析排列；明度分析内部同时提供干净灰度图和 Zone 标注图。
- 分析卡工程数据保存于应用内部，可从原照片再次进入编辑；最终 JPG 保存到 `Pictures/Analysis Card/`。
- 相框、Logo、EXIF 信息与屏幕取色等既有工具。

## 分析卡工作流

```text
打开照片
  → 分析卡
  → 色彩分析
  → 明度分析
  → 照片分析（手写或 AI 初稿）
  → 完整预览
  → 保存 JPG 与可编辑工程数据
```

分析卡中的所有图片均按原始宽高比绘制，不裁剪原图。预览与导出 JPG 使用同一套渲染器，输出宽度为 1080 px，JPEG 质量为 95。

## AI 设置

从首页右上角进入“AI 设置”，可统一配置：

- 智谱 API Key。
- 是否允许上传当前照片进行 AI 分析。
- GLM 视觉模型或自定义模型 ID。
- AI 分析提示词。
- 改进建议提示词。

API Key 与配置仅保存在本机。图片长边超过 1080 px 时，上传前会等比缩小。

## 开发环境

- Android Studio Hedgehog 或更高版本。
- JDK 17。
- Android SDK：`compileSdk 34`。
- 最低支持 Android 10（API 29）。
- Kotlin、Jetpack Compose、Navigation Compose、Coil、Coroutines。

## 构建与测试

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

调试 APK 输出位置：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 目录说明

```text
app/src/main/java/com/pp/photoprocessor/
├── data/          # MediaStore、AI、工程数据与本地存储
├── domain/model/  # 相册、照片、分析卡领域模型
├── ui/            # Compose 页面、组件、导航与 ViewModel
└── util/          # 图片、灰度、色彩科学、Zone 与分析卡渲染工具

docs/              # 产品设计与开发指导文档
```

## 相关文档

- [照片分析卡开发指导书](docs/v3_Lumora%20照片分析卡功能开发指导书.md)
- [原始项目规格](SPEC.md)

## 隐私说明

相册、分析卡工程数据和 API 配置默认保留在本机。只有在用户启用图片上传并主动发起 AI 分析时，当前照片才会被发送至所配置的 AI 服务。
