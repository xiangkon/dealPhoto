# 图片处理 App 升级文档：相册式图片管理与查看

## 1. 背景与目标

当前项目是一个基于 Kotlin + Jetpack Compose 的 Android 图片处理 App，包名为 `com.pp.photoprocessor`。现有首页以功能入口卡片为主，包含添加边框、查看直方图、屏幕色彩采样、图片色彩采样等独立工具模块。新的升级目标是把应用改造成接近现代 Android 手机相册体验的图片管理软件：以手机本地相册为入口，按相册分类浏览图片，在照片观看模式中集成直方图和 CIE Lab 色彩采样能力。

本次升级允许对 UI 和交互进行大幅调整，但应尽量复用现有项目中已经实现且可靠的图片读取、直方图计算、RGB 到 CIE Lab 转换等能力。

## 2. 现有项目审查

### 2.1 技术栈

- 语言：Kotlin
- UI：Jetpack Compose + Material 3
- 架构：Single Activity + Compose Navigation + ViewModel + StateFlow
- 图片加载：现有工具类 `ImageUtils.loadBitmap`
- 本地图片权限：已声明 `READ_MEDIA_IMAGES`、`READ_EXTERNAL_STORAGE`
- 最低 SDK：29
- 目标 SDK：34

### 2.2 现有入口与导航

当前入口文件：

- `app/src/main/java/com/pp/photoprocessor/MainActivity.kt`
- `app/src/main/java/com/pp/photoprocessor/ui/navigation/Navigation.kt`
- `app/src/main/java/com/pp/photoprocessor/ui/home/HomeScreen.kt`

当前 `HomeScreen` 是工具卡片列表，不符合新需求中的“相册首页”。升级后应将首页替换为相册列表或网格，而不是保留原来的功能入口。

### 2.3 可复用能力

以下能力建议保留并复用：

- `ImageUtils.calculateHistogram(bitmap)`：已经能计算 R/G/B/亮度直方图，可直接用于观看模式的直方图浮层。
- `HistogramCanvas(...)` 的绘制思路：可迁移为照片观看页中的浮层组件，但 UI 尺寸和展示方式需要重新设计。
- `ColorUtils.rgbToLab(r, g, b)`：已经实现 RGB 到 CIE Lab 转换，并保留 1 位小数，符合采样需求。
- `ColorUtils.getColorAtPixel(bitmap, x, y)`：可用于照片采样点取色。
- `ImageColorPickerViewModel` 中的采样状态、Lab 状态、局部坐标到 bitmap 坐标的思路可以复用，但目前坐标映射不完整，需要在新观看页中重做。

### 2.4 建议废弃或降级为次要功能

- 原首页的“添加边框 / 查看直方图 / 色彩采样”卡片式入口不再作为主流程。
- `ColorPickerScreen` 和 `FloatingWindowService` 是屏幕悬浮取色逻辑，不是新需求的核心；可暂时隐藏入口，避免与“照片内采样”混淆。
- `BorderScreen` 可保留代码，但不应出现在新相册首页；后续如需可作为照片更多操作中的二级功能。

## 3. 新产品定位

升级后的 App 是一个本地相册浏览与图片分析工具，核心路径为：

1. 打开 App，首页显示手机中的所有相册。
2. 点击某个相册，进入相册图片预览页。
3. 预览页以小图网格显示图片，每行 4 张，可以纵向滚动很多行。
4. 点击某张图片，进入观看模式。
5. 观看模式以大图显示当前照片，可以左右滑动切换同相册中的上一张 / 下一张照片。
6. 观看模式顶部提供功能按钮：
   - 直方图按钮：点击显示当前图片 RGB 直方图，再次点击关闭。
   - 色彩采样按钮：点击进入采样模式，手指在图片上滑动时，顶部显示采样点 CIE Lab 数值，再次点击关闭。

## 4. 信息架构与页面设计

### 4.1 首页：相册列表

页面名称建议：`AlbumsScreen`

首页展示手机内所有包含图片的相册。每个相册卡片或列表项应包含：

- 相册封面：使用该相册最新一张图片或第一张图片。
- 相册名称：例如 Camera、Screenshots、Download、WeChat 等。
- 图片数量：例如 `128 张`。
- 可选信息：最近更新时间。

布局建议：

- 使用 2 列网格展示相册，接近 Android 相册的常见视觉。
- 顶部标题使用“相册”或 App 名称。
- 空状态：当没有图片或没有权限时显示授权说明和授权按钮。
- 下拉刷新可以后续扩展，首版可不做。

### 4.2 相册预览页：图片网格

页面名称建议：`AlbumPhotosScreen`

进入相册后显示该相册中的所有图片：

- 顶部显示相册名称和返回按钮。
- 图片使用 4 列网格。
- 图片间距建议 1dp 到 2dp，突出相册密集浏览体验。
- 图片裁剪为正方形缩略图，使用 `ContentScale.Crop`。
- 点击任意图片进入观看模式，并传入：
  - 当前相册 ID
  - 当前图片 index
  - 当前相册图片列表

性能要求：

- 使用 `LazyVerticalGrid(GridCells.Fixed(4))`。
- 缩略图使用 Coil 加载 uri，避免手动解码所有大图。
- 只在进入观看模式后再解码当前大图用于直方图和采样。

### 4.3 观看模式：大图浏览

页面名称建议：`PhotoViewerScreen`

核心交互：

- 黑色背景，全屏沉浸式大图查看。
- 顶部工具栏半透明覆盖在图片上。
- 图片支持左右滑动切换。
- 可使用 `HorizontalPager` 实现照片翻页。
- 每页图片 `ContentScale.Fit`，完整显示照片。
- 点击返回按钮回到相册预览页，并保留相册滚动位置可作为后续优化。

顶部按钮：

- 返回按钮
- 直方图按钮
- 色彩采样按钮
- 可选：图片信息按钮或更多按钮，首版不必实现。

按钮状态：

- 直方图开启时，按钮应有选中态。
- 色彩采样开启时，按钮应有选中态。
- 直方图和色彩采样可以同时开启，但首版建议互斥，降低遮挡和状态复杂度：开启采样时关闭直方图，开启直方图时关闭采样。

## 5. 功能设计

### 5.1 本地相册读取

新增数据层建议：

- `data/media/MediaStoreDataSource.kt`
- `domain/model/AlbumItem.kt`
- `domain/model/PhotoItem.kt`

`AlbumItem` 建议字段：

```kotlin
data class AlbumItem(
    val id: String,
    val name: String,
    val coverUri: Uri,
    val photoCount: Int,
    val latestDateTaken: Long
)
```

`PhotoItem` 建议字段：

```kotlin
data class PhotoItem(
    val id: Long,
    val albumId: String,
    val albumName: String,
    val uri: Uri,
    val displayName: String,
    val width: Int,
    val height: Int,
    val dateTaken: Long
)
```

MediaStore 查询建议字段：

- `MediaStore.Images.Media._ID`
- `MediaStore.Images.Media.BUCKET_ID`
- `MediaStore.Images.Media.BUCKET_DISPLAY_NAME`
- `MediaStore.Images.Media.DISPLAY_NAME`
- `MediaStore.Images.Media.WIDTH`
- `MediaStore.Images.Media.HEIGHT`
- `MediaStore.Images.Media.DATE_TAKEN`
- `MediaStore.Images.Media.DATE_ADDED`

排序建议：

- 相册内图片按 `DATE_TAKEN DESC` 或 `DATE_ADDED DESC`。
- 首页相册按最新图片时间倒序。

权限策略：

- Android 13 及以上：请求 `READ_MEDIA_IMAGES`。
- Android 10 到 Android 12：请求 `READ_EXTERNAL_STORAGE`。
- 已授权后直接加载相册。
- 未授权时首页显示权限引导。

### 5.2 直方图浮层

触发方式：

- 在观看模式点击顶部“直方图”按钮。
- 当前图片解码为 bitmap 后调用 `ImageUtils.calculateHistogram(bitmap)`。
- 再次点击按钮关闭直方图。

展示方式：

- 建议在顶部工具栏下方显示半透明黑色浮层。
- 显示 RGB 三通道叠加直方图。
- 可保留现有单通道模式作为后续扩展，首版需求只要求 RGB 直方图。

复用点：

- 复用 `ImageUtils.HistogramData`。
- 从 `HistogramScreen.kt` 中抽出可复用组件，例如：
  - `ui/components/HistogramOverlay.kt`
  - `ui/components/RgbHistogramCanvas.kt`

注意事项：

- 直方图计算应放在 `Dispatchers.Default` 或 `Dispatchers.IO`，避免阻塞 UI。
- 大图建议先按合理尺寸降采样再计算直方图，首版可直接用当前显示 bitmap，但需要关注超大照片内存。

### 5.3 色彩采样模式

触发方式：

- 在观看模式点击顶部“色彩采样”按钮。
- 开启后，用户手指在图片显示区域滑动。
- 顶部显示当前采样点的 CIE Lab 数值。
- 再次点击按钮关闭采样模式，并清空或隐藏 Lab 数值。

显示内容：

```text
L: 53.4   a: 18.2   b: -24.7
```

可选增强：

- 同时显示 RGB 值。
- 在触点位置显示十字准星。
- 显示采样颜色小色块。

坐标映射要求：

观看模式中图片通常使用 `ContentScale.Fit`，屏幕触点坐标不能直接当作 bitmap 坐标。需要计算：

- 图片原始宽高。
- 容器宽高。
- Fit 缩放比例：`scale = min(containerWidth / imageWidth, containerHeight / imageHeight)`。
- 实际显示宽高。
- 图片在容器内的水平 / 垂直偏移。
- 触点坐标减去偏移后再除以缩放比例，得到 bitmap 坐标。

越界处理：

- 如果触点落在图片黑边区域，应不更新采样值，或显示 `--`。
- 如果触点接近边缘，坐标需要 clamp 到 bitmap 范围内。

复用点：

- 复用 `ColorUtils.rgbToLab`。
- 可参考 `ImageColorPickerViewModel.sampleColorAtPoint`，但要修正 `setImageDisplayInfo` 当前没有在 UI 中正确调用的问题。

## 6. 推荐代码结构

建议新增或重构为以下结构：

```text
app/src/main/java/com/pp/photoprocessor/
  data/media/
    MediaStoreDataSource.kt
  domain/model/
    AlbumItem.kt
    PhotoItem.kt
  ui/albums/
    AlbumsScreen.kt
    AlbumsViewModel.kt
  ui/albumphotos/
    AlbumPhotosScreen.kt
    AlbumPhotosViewModel.kt
  ui/viewer/
    PhotoViewerScreen.kt
    PhotoViewerViewModel.kt
  ui/components/
    RgbHistogramCanvas.kt
    HistogramOverlay.kt
    SamplingInfoBar.kt
  util/
    ImageUtils.kt
    ColorUtils.kt
```

导航建议替换为：

```kotlin
sealed class Screen(val route: String) {
    data object Albums : Screen("albums")
    data object AlbumPhotos : Screen("album_photos/{albumId}")
    data object PhotoViewer : Screen("photo_viewer/{albumId}/{startIndex}")
}
```

如果传递完整图片列表不方便，可在 `PhotoViewerViewModel` 中根据 `albumId` 重新查询相册图片，并用 `startIndex` 定位。

## 7. 开发拆分

### 阶段 1：相册数据层

- 新增 `AlbumItem`、`PhotoItem`。
- 新增 `MediaStoreDataSource`。
- 实现读取全部相册。
- 实现按相册 ID 读取图片列表。
- 处理 Android 版本差异权限。

验收：

- 授权后能列出手机内所有有图片的相册。
- 相册名称、封面、数量正确。

### 阶段 2：首页改造

- 将 `PPNavHost` 起始页改为 `AlbumsScreen`。
- 用相册网格替换原工具入口首页。
- 处理无权限、空相册、加载中状态。

验收：

- App 打开后直接显示相册首页。
- 点击相册能进入对应图片预览页。

### 阶段 3：相册图片预览

- 新增 `AlbumPhotosScreen`。
- 使用 4 列 `LazyVerticalGrid` 展示图片。
- 点击图片进入观看模式。

验收：

- 每行固定 4 张缩略图。
- 图片数量较多时滚动流畅。
- 点击某张图后观看模式打开的是同一张图。

### 阶段 4：观看模式

- 新增 `PhotoViewerScreen`。
- 实现全屏大图显示。
- 实现左右滑动切换照片。
- 顶部放置返回、直方图、采样按钮。

验收：

- 当前图片可完整显示。
- 左右滑动能切换同相册照片。
- 顶部按钮不遮挡主要观看区域过多。

### 阶段 5：直方图集成

- 抽取或重写 RGB 直方图 Canvas 组件。
- 在观看模式中点击按钮显示 / 隐藏直方图浮层。
- 切换照片时自动更新直方图。

验收：

- 点击直方图按钮显示当前照片 RGB 直方图。
- 再次点击关闭。
- 切换照片后直方图对应新照片。

### 阶段 6：色彩采样集成

- 实现观看模式触摸采样。
- 正确将屏幕坐标映射到 bitmap 坐标。
- 顶部显示 CIE Lab 数值。
- 关闭采样模式后恢复普通滑动浏览。

验收：

- 点击色彩采样按钮进入采样模式。
- 手指滑动时顶部 Lab 数值实时变化。
- 再次点击按钮关闭采样。
- 采样模式不会误触发翻页，普通观看模式仍可左右滑动切换照片。

## 8. 关键技术风险

### 8.1 Android 图片权限变化

Android 13 使用 `READ_MEDIA_IMAGES`，旧版本使用 `READ_EXTERNAL_STORAGE`。需要在运行时按系统版本请求权限，否则首页无法读取图片。

### 8.2 大图内存压力

直方图和采样都需要 bitmap。超大照片直接解码可能导致内存压力。建议：

- 缩略图使用 Coil。
- 观看页只解码当前页及必要的相邻页。
- 直方图可使用降采样 bitmap。
- 采样需要足够准确，可优先使用当前查看图片的 bitmap；若后续要求像素级精度，再优化原图区域解码。

### 8.3 采样坐标准确性

因为大图使用 `ContentScale.Fit`，图片周围可能存在黑边。采样逻辑必须处理图片实际显示区域，否则 Lab 值会偏移。

### 8.4 采样与翻页手势冲突

观看模式默认左右滑动翻页，采样模式也需要手指滑动。建议采样模式开启时暂时禁用 pager 翻页，只处理采样手势；关闭采样后恢复翻页。

## 9. UI 风格建议

整体风格应接近系统相册，而不是工具集合页：

- 首页和相册页使用浅色或跟随系统主题均可；如果沿用项目暗色摄影主题，也应保持相册密集浏览体验。
- 观看模式使用黑色背景。
- 顶部按钮使用图标按钮，避免大面积文字按钮。
- 直方图和 Lab 信息使用半透明浮层，内容紧凑。
- 缩略图间距要小，图片本身是主视觉。

## 10. 最终验收清单

- App 首页显示手机所有相册。
- 相册以图片所属相册分类。
- 点击相册后显示该相册所有照片。
- 相册图片预览页每行 4 张图。
- 点击照片进入大图观看模式。
- 观看模式可以左右滑动切换照片。
- 观看模式顶部有直方图按钮。
- 点击直方图按钮显示当前图片 RGB 直方图，再点关闭。
- 观看模式顶部有色彩采样按钮。
- 点击色彩采样按钮进入采样模式。
- 采样模式下手指滑动时顶部显示采样点 CIE Lab 数值。
- 再次点击色彩采样按钮关闭采样模式。
- 原有直方图计算和 RGB 到 Lab 转换能力被复用或等价迁移。

## 11. 建议优先保留的旧文件

- `util/ImageUtils.kt`
- `util/ColorUtils.kt`
- `ui/theme/*`
- `MainActivity.kt`
- `ui/navigation/Navigation.kt`

## 12. 建议重点修改的旧文件

- `ui/home/HomeScreen.kt`：从工具入口页改为相册首页，或直接废弃并新增 `AlbumsScreen`。
- `ui/navigation/Navigation.kt`：替换导航结构。
- `ui/histogram/HistogramScreen.kt`：不再作为独立主入口，抽取 Canvas 组件。
- `ui/imagecolorpicker/ImageColorPickerScreen.kt`：不再作为独立主入口，迁移采样逻辑到观看模式。

