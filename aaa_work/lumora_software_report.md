# Lumora 软件报告

## 1. 项目概述

Lumora 是基于原 Photo Processor 项目升级而来的 Android 本地相册与图片分析软件。升级后的产品从原来的“图片处理工具集合”转向“相册管理 + 专业查看 + 色彩分析”的一体化体验。

软件核心目标：

- 管理手机中的本地图片，并按系统相册分类展示。
- 以相册首页作为主入口，贴近现代 Android 相册软件体验。
- 支持相册内四列缩略图预览。
- 支持大图观看、左右滑动切换照片。
- 支持观看模式下双指捏合缩放和双击放大图片，放大后拖动查看局部细节。
- 在观看模式中集成 RGB 直方图、CIE Lab 色彩采样、色轮定位和采样放大预览。
- 在观看模式中集成 AI 图片分析，支持智谱视觉模型、智能赏析和改进建议。

当前应用名称为 **Lumora**，包名仍为：

```text
com.pp.photoprocessor
```

## 2. 技术栈

项目使用 Kotlin 和 Jetpack Compose 构建，保留了原项目的单 Activity 架构。

主要技术：

- Kotlin
- Jetpack Compose
- Material 3
- Compose Navigation
- ViewModel + StateFlow
- MediaStore 本地图片读取
- Coil 图片缩略图加载
- Android ImageDecoder 图片解码
- Android adaptive icon
- Android 12+ splash screen 主题适配

构建配置：

- `compileSdk`: 34
- `minSdk`: 29
- `targetSdk`: 34
- `versionCode`: 3
- `versionName`: 2.0

## 3. 当前功能

### 3.1 相册首页

启动 App 后进入相册首页，首页读取手机内所有包含图片的相册。

相册项显示：

- 相册封面
- 相册名称
- 图片数量

实现文件：

```text
app/src/main/java/com/pp/photoprocessor/ui/albums/AlbumsScreen.kt
app/src/main/java/com/pp/photoprocessor/ui/albums/AlbumsViewModel.kt
```

### 3.2 相册图片预览

点击相册后进入照片预览页。照片以四列网格展示，适合快速浏览大量图片。

照片预览页支持排序：

- 按时间排序
- 按名称排序
- 升序 / 降序切换

点击排序后的缩略图进入观看模式时，观看页会沿用相同排序，保证左右滑动顺序与预览页一致。

实现文件：

```text
app/src/main/java/com/pp/photoprocessor/ui/albumphotos/AlbumPhotosScreen.kt
app/src/main/java/com/pp/photoprocessor/ui/albumphotos/AlbumPhotosViewModel.kt
```

### 3.3 大图观看模式

点击照片后进入观看模式：

- 黑色背景显示大图。
- 支持左右滑动切换同一相册内照片。
- 支持双指捏合和双击放大图片，放大后可拖动查看局部细节。
- 顶部提供返回、直方图、色彩采样按钮。
- 顶部提供 AI 分析按钮，进入分析模式后上半屏显示图片，下半屏显示 AI 输出内容。

实现文件：

```text
app/src/main/java/com/pp/photoprocessor/ui/viewer/PhotoViewerScreen.kt
app/src/main/java/com/pp/photoprocessor/ui/viewer/PhotoViewerViewModel.kt
```

### 3.4 RGB 直方图

观看模式中点击直方图按钮，可以显示当前图片的 RGB 直方图。

当前直方图特点：

- RGB 三通道曲线显示。
- 曲线内部区域有半透明填充。
- 直方图面板带边框，视觉上更接近专业影像软件。

实现文件：

```text
app/src/main/java/com/pp/photoprocessor/ui/components/RgbHistogramCanvas.kt
```

复用能力：

```text
app/src/main/java/com/pp/photoprocessor/util/ImageUtils.kt
```

其中 `ImageUtils.calculateHistogram()` 用于计算 RGB 与亮度数据。

### 3.5 色彩采样

观看模式中点击色彩采样按钮进入采样模式。用户手指滑动时，软件会显示当前采样点的颜色信息。

采样显示内容：

- CIE Lab 数值
- 色轮，并在色轮上显示采样颜色位置
- 1.2x 放大预览框
- 十字准星表示精确采样位置

采样面板采用反向避让逻辑：

- 手指在屏幕上半区时，采样面板显示在底部。
- 手指在屏幕下半区时，采样面板显示在顶部。

这样可以降低手指和辅助面板遮挡图片的问题。

当前采样信息栏采用一栏横向布局：

- 左侧：色轮
- 中间：CIE Lab 竖排数值
- 右侧：采样放大预览框

其中 `LAB` 标题和下方 `L / a / b` 三行左对齐，整组读数在色轮和预览框之间居中。为了避免小屏和大字体场景下数值换行或裁切，当前不再显示 RGB 数值。

### 3.6 AI 图片分析

观看模式中可以开启 AI 分析。首次使用时，用户需要输入智谱 API Key，并确认允许上传当前图片用于 AI 分析。

AI 分析能力：

- 默认模型为 `glm-4.6v-flash`。
- 支持预设模型：`glm-4.6v-flash`、`glm-4.6v-flashx`、`glm-4.5v`、`glm-4.6v`、`glm-5v-turbo`。
- 支持用户填写自定义智谱视觉模型名。
- 图片长边大于 1080px 时，先等比压缩到 1080px 再上传。
- 智能分析以发现照片闪光点、画面气质和有效表达为主。
- 改进建议集中指出不足并给出具体优化方向。
- 如果模型输出被长度限制截断，界面会显示明确错误提示，而不是显示残缺文本。

实现文件：

```text
app/src/main/java/com/pp/photoprocessor/data/ai/AiSettingsStore.kt
app/src/main/java/com/pp/photoprocessor/data/ai/AiImagePreprocessor.kt
app/src/main/java/com/pp/photoprocessor/data/ai/AiPrompts.kt
app/src/main/java/com/pp/photoprocessor/data/ai/ZhipuAiClient.kt
```

### 3.7 采样坐标修正

采样坐标曾出现不同尺寸图片偏移不同的问题。当前已通过统一的视口模型修复。

关键实现：

```text
app/src/main/java/com/pp/photoprocessor/ui/viewer/ImageViewport.kt
```

`ImageViewport` 负责统一处理：

- 图片容器尺寸
- bitmap 尺寸
- `ContentScale.Fit` 缩放比例
- 图片居中产生的黑边偏移
- 屏幕触点坐标到 bitmap 坐标的转换

此外，观看页当前图片显示和采样使用同一个 `currentBitmap`，避免“显示图像”和“采样图像”由不同解码链路产生坐标不一致。

## 4. 数据层设计

新增 MediaStore 数据层，用于读取系统相册和照片。

实现文件：

```text
app/src/main/java/com/pp/photoprocessor/data/media/MediaStoreDataSource.kt
```

新增模型：

```text
app/src/main/java/com/pp/photoprocessor/domain/model/AlbumItem.kt
app/src/main/java/com/pp/photoprocessor/domain/model/PhotoItem.kt
app/src/main/java/com/pp/photoprocessor/domain/model/PhotoSort.kt
```

`AlbumItem` 表示相册：

- 相册 ID
- 相册名称
- 封面 URI
- 图片数量
- 最近图片时间

`PhotoItem` 表示照片：

- 照片 ID
- 所属相册 ID
- 所属相册名称
- 图片 URI
- 文件名
- 宽高
- 拍摄或添加时间

`PhotoSort` 表示相册照片页和观看页共享的排序条件：

- 排序字段：时间 / 名称
- 排序方向：升序 / 降序

## 5. 导航结构

新的主流程导航为：

```text
AlbumsScreen
  -> AlbumPhotosScreen
    -> PhotoViewerScreen
```

实现文件：

```text
app/src/main/java/com/pp/photoprocessor/ui/navigation/Navigation.kt
```

旧功能模块仍保留在代码中，例如边框、独立直方图、独立取色工具，但当前主入口已经切换为相册流程。

## 6. UI 与视觉设计

### 6.1 主界面主题

当前相册首页和相册预览页采用浅色主题。

主题默认不再跟随系统深色模式，而是强制浅色：

```text
app/src/main/java/com/pp/photoprocessor/ui/theme/Theme.kt
```

照片观看页保留黑色背景。这是为了减少照片边缘干扰，符合专业看图工具的常见设计。

### 6.2 品牌名称

当前应用名称：

```text
Lumora
```

配置文件：

```text
app/src/main/res/values/strings.xml
```

### 6.3 图标设计

图标采用第 4 个候选方案的方向：极简 L 字标 + 光圈 + 影调曲线 + 采样点。

桌面图标资源：

```text
app/src/main/res/drawable/ic_launcher_background.xml
app/src/main/res/drawable/ic_launcher_foreground.xml
app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml
app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml
```

由于 Android adaptive icon 会被不同桌面启动器遮罩裁剪，当前已将前景内容缩进到圆形安全区内。

Android 12+ 启动闪屏单独使用专用图标，避免系统 splash screen 再次裁剪 adaptive icon：

```text
app/src/main/res/drawable/ic_splash_icon.xml
app/src/main/res/values-v31/themes.xml
```

## 7. 权限说明

App 需要读取手机图片。

权限声明：

```text
READ_MEDIA_IMAGES
READ_EXTERNAL_STORAGE
```

Android 13 及以上使用：

```text
Manifest.permission.READ_MEDIA_IMAGES
```

Android 12 及以下使用：

```text
Manifest.permission.READ_EXTERNAL_STORAGE
```

权限处理在相册首页中完成。

## 8. 已解决的重要问题

### 8.1 采样点偏移

问题：不同尺寸和比例的图片中，采样点不是用户手指触控点。

原因：

- 图片显示使用 `ContentScale.Fit`，实际图像会按比例缩放并居中。
- 屏幕触点坐标需要扣除图片黑边偏移并除以缩放比例。
- 早期逻辑没有完整统一这套转换。

解决：

- 新增 `ImageViewport`。
- 观看页显示和采样使用同一个 bitmap。
- 采样坐标统一通过 `screenToBitmap()` 转换。

### 8.2 采样面板遮挡图片

问题：采样时色轮和放大预览框遮挡图片。

解决：

- 采用触点反向避让策略。
- 面板根据手指位置在顶部和底部之间切换。

### 8.3 采样放大倍率过大

问题：1.5x 放大过强，局部信息过少。

解决：

- 将采样预览框放大倍率调整为 1.2x。

实现位置：

```text
PhotoViewerViewModel.createMagnifierBitmap()
```

### 8.4 图标显示异常

问题：

- 桌面图标和启动界面图标曾出现只显示中心部分。

原因：

- Android adaptive icon 和 Android 12+ splash screen 都存在系统遮罩和安全区规则。

解决：

- 桌面图标前景缩进安全区。
- 启动闪屏使用单独的 `ic_splash_icon.xml`。

## 9. 构建与验证

最近一次构建命令：

```bash
./gradlew assembleDebug
```

构建结果：

```text
BUILD SUCCESSFUL
```

输出 APK：

```text
app/build/outputs/apk/debug/app-debug.apk
```

当前编译仍有两个旧代码警告：

```text
BorderScreen.kt: Variable 'saveQuality' is never used
ImageUtils.kt: Variable 'scaledH' initializer is redundant
```

这两个警告来自旧边框模块，不影响当前相册主流程。

## 10. 当前文件变更概览

新增核心模块：

```text
data/media/MediaStoreDataSource.kt
data/ai/*
domain/model/AlbumItem.kt
domain/model/PhotoItem.kt
domain/model/PhotoSort.kt
ui/albums/*
ui/albumphotos/*
ui/viewer/*
ui/components/RgbHistogramCanvas.kt
```

重点修改模块：

```text
ui/navigation/Navigation.kt
ui/theme/Theme.kt
util/ImageUtils.kt
AndroidManifest.xml
res/drawable/ic_launcher_background.xml
res/drawable/ic_launcher_foreground.xml
res/drawable/ic_splash_icon.xml
res/values-v31/themes.xml
res/values/strings.xml
```

文档与设计稿：

```text
aaa_work/album_app_upgrade_design.md
aaa_work/lumora_icon_concepts/
```

## 11. 已知限制

- 当前只读取系统 MediaStore 中的图片，不包含云端相册或私有应用目录中不可访问的图片。
- 观看页只针对当前图片解码 bitmap，用于采样和直方图；超大图片可能存在内存压力。
- 旧的边框、悬浮取色、独立直方图模块仍保留，但没有整合到新主流程中。
- 桌面启动器可能缓存旧图标，测试图标修改时建议卸载旧版本后重新安装。

## 12. 后续优化建议

建议后续优先级：

1. 在观看模式中增加图片基础信息面板，例如尺寸、文件名、拍摄时间、EXIF。
2. 对直方图增加亮度/R/G/B 单通道切换，以及曝光警示或高光阴影提示。
3. 对采样工具增加固定采样点、历史采样记录、Lab 数值复制和颜色样本导出。
4. 对 AI 分析增加结果缓存，避免同一张图片重复消耗模型调用。
5. 对 AI 输出增加流式显示，提高等待过程中的反馈感。
6. 增加 AI 分析报告导出功能，例如复制文本或保存为图片报告。
7. 对超大图片加入降采样解码策略，降低内存压力。
8. 将旧边框模块重新设计为照片更多操作中的二级功能。
9. 增加正式 release 构建配置、应用签名流程和隐私政策/用户协议。
10. 发布前清理旧悬浮窗、录屏相关权限，降低应用商店审核风险。

## 13. 总结

Lumora 当前已经完成从图片处理工具集合到本地相册与图片分析软件的核心转型。主流程已经具备完整可用性：相册读取、相册预览、排序浏览、大图浏览、双指缩放、双击放大、RGB 直方图、CIE Lab 色彩采样、色轮定位、放大预览和 AI 图片分析。

项目后续可以继续围绕“专业相册 + 影像分析”方向扩展，将 Lumora 打造成面向摄影、设计和色彩检查场景的轻量专业工具。
