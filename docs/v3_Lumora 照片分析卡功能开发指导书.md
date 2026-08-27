# Lumora 照片分析卡功能开发指导书 V3
软件版本升级为V3

## 1. 开发目标

在 Lumora 当前“本地相册 + 专业看图 + 色彩分析 + AI 图片分析”的基础上，新增完整的：

# 照片分析卡 Analysis Card

功能。

用户可以针对任意照片完成：

```text
原图观察
→
色彩采样
→
明度分析
→
用户分析 / AI 辅助分析
→
完整预览
→
生成 JPG 分析卡
```

最终分析卡包含：

1. 原图
2. RGB 直方图
3. 色彩分析图
4. 色卡
5. HSB 数值
6. CIE Lab 数值
7. 明度分析卡
8. 纯灰度图
9. 用户最终分析文字

最终输出：

```text
JPG
```

保存至：

```text
Pictures/Analysis Card/
```

并支持再次打开进行二次编辑。

---

# 2. 核心原则

本功能必须遵守以下原则。

## 2.1 原图严禁裁剪

任何环节均不得因为排版而改变用户照片构图。

包括：

```text
原图
色彩分析图
明度分析图
纯灰度图
```

全部必须：

```text
保持原始宽高比
完整显示
不裁剪
不重新构图
```

允许：

```text
缩放
居中
增加留白
```

禁止：

```text
Crop
CenterCrop
人为截去照片上下左右内容
```

即：

> 宁可增加分析卡高度和留白，也绝不裁剪照片。

---

# 3. 当前 Lumora 能力复用原则

新增功能开始开发之前必须首先检查并尽量复用已有：

```text
PhotoViewerScreen.kt
PhotoViewerViewModel.kt
ImageViewport.kt
ImageUtils.kt
RgbHistogramCanvas.kt

AiSettingsStore.kt
AiImagePreprocessor.kt
AiPrompts.kt
ZhipuAiClient.kt

MediaStoreDataSource.kt
Navigation.kt
```

禁止未经检查重新实现：

```text
图片解码
图片坐标映射
RGB Histogram
Lab 转换
AI API Client
AI 图片压缩
模型设置
```

---

# 4. 功能入口

在：

```text
PhotoViewerScreen
```

顶部工具栏新增：

```text
分析卡
```

按钮。

状态分为：

```text
创建分析卡
```

和：

```text
编辑分析卡
```

如果当前照片已经建立过 Analysis Card Project：

```text
点击 → 编辑分析卡
```

否则：

```text
点击 → 创建分析卡
```

---

# 5. 整体工作流

完整流程调整为：

```text
PhotoViewerScreen
        ↓
创建 / 编辑 Analysis Card
        ↓
自动预处理
        ↓
Step 1 色彩分析
        ↓
Step 2 明度分析
        ↓
Step 3 用户分析
        ├── 手动输入
        └── AI 分析 → 用户修改
        ↓
Step 4 完整预览
        ↓
保存
        ↓
Analysis Card JPG
+
可编辑 Project Data
```

---

# 6. 页面状态

建议：

```kotlin
enum class AnalysisCardStep {
    PREPARING,
    COLOR,
    TONAL,
    ANALYSIS,
    PREVIEW
}
```

其中：

```text
PREPARING
```

负责自动计算。

```text
COLOR
```

负责色彩采样。

```text
TONAL
```

负责 Zone System 明度分析。

```text
ANALYSIS
```

负责用户文字分析以及 AI 辅助分析。

```text
PREVIEW
```

负责最终报告预览。

---

# 7. 自动预处理

用户点击：

```text
创建分析卡
```

以后自动完成：

```text
sourceBitmap
        ↓
        ├── RGB Histogram
        │
        └── Grayscale Bitmap
```

无需用户另外点击按钮。

---

# 8. 原始 Bitmap

尽可能复用 Viewer 当前：

```text
currentBitmap
```

确保：

```text
观看图像
采样图像
分析图像
```

属于同一图像坐标体系。

避免重新建立另一条解码流程。

---

# 9. 灰度图

只生成：

```text
一张 grayscaleBitmap
```

之后：

```text
grayscaleBitmap
       ├── 明度分析编辑器
       └── 分析卡 MONOCHROME 模块
```

共同使用。

禁止：

```text
明度分析单独生成一次灰度图
+
报告灰度模块再生成一次
```

---

# 10. 灰度转换

JPG 默认按照 sRGB 处理。

先：

```text
sRGB
↓
Linear RGB
```

再计算相对亮度：

```text
Y =
0.2126 × R
+
0.7152 × G
+
0.0722 × B
```

其中 R/G/B 为 Linear RGB。

之后：

```text
Y
↓
sRGB Encode
↓
Gray
```

输出：

```text
R = Gray
G = Gray
B = Gray
```

建议：

```text
util/GrayscaleUtils.kt
```

---

# 11. RGB 直方图

自动复用现有：

```text
ImageUtils.calculateHistogram()
```

计算。

不要建立第二套 Histogram 算法。

报告中的直方图应由 Histogram 数据重新绘制。

禁止直接截图：

```text
PhotoViewerScreen
```

中的直方图 UI。

---

# 12. Step 1：色彩分析

页面：

```text
色彩分析
步骤 1 / 4
```

主要区域：

```text
完整原图

色彩采样点

色块

HSB

Lab
```

原图使用：

```text
ContentScale.Fit
```

不得裁剪。

---

# 13. 色彩采样数量

允许：

```text
1～5 个
```

取色点。

最多：

```text
5
```

不强制必须达到 5 个。

---

# 14. 色彩采样点操作

支持：

### 添加

点击空白区域：

```text
新增采样点
```

### 拖动

按住已有点：

```text
移动采样位置
```

并实时更新颜色参数。

### 删除

点击已有点：

```text
选择
→
删除
```

删除以后编号重新排列。

例如：

```text
1 2 3 4 5
```

删除 3 后：

```text
1 2 3 4
```

---

# 15. 色彩采样坐标

Project 中禁止保存屏幕坐标。

必须保存：

```text
xNormalized
yNormalized
```

范围：

```text
0.0 ～ 1.0
```

例如：

```json
{
  "x": 0.4732,
  "y": 0.6285
}
```

对应 Bitmap：

```text
bitmapX = normalizedX × bitmapWidth

bitmapY = normalizedY × bitmapHeight
```

编辑器中的：

```text
屏幕坐标
↓
Bitmap 坐标
```

必须继续复用：

```text
ImageViewport
```

---

# 16. 颜色标记

颜色点编号：

```text
① ② ③ ④ ⑤
```

实际 Canvas 中建议使用：

```text
圆环
+
数字 Text
```

采用：

```text
黑白双描边
```

确保任何照片背景都能看清。

避免大型实心标记遮挡照片。

---

# 17. HSB

采用：

```text
HSV / HSB
```

输出：

```text
H：0°～360°
S：0～100%
B：0～100%
```

例如：

```text
H 184°
S 31%
B 78%
```

---

# 18. CIE Lab

采用：

```text
CIE L*a*b*
D65
```

例如：

```text
L* 70.4
a* -8.2
b*  4.5
```

推荐保留：

```text
1 位小数
```

---

# 19. 色彩科学工具

建议统一建立：

```text
ColorScienceUtils.kt
```

集中提供：

```kotlin
rgbToHsb()

rgbToLab()

sampleColor()
```

禁止：

```text
UI
ViewModel
Renderer
```

分别维护不同颜色算法。

---

# 20. 色卡

每个取样点对应：

```text
编号
+
色块
+
HSB
+
Lab
```

例如：

```text
①

██████

H 184°
S 31%
B 78%

L* 70.4
a* -8.2
b* 4.5
```

不足 5 个时：

```text
根据实际数量居中排列
```

不要显示空色块。

---

# 21. Step 2：明度分析

页面：

```text
明度分析
步骤 2 / 4
```

页面主体必须显示：

```text
完整 grayscaleBitmap
```

而不是彩色原图。

---

# 22. 明度分析卡定义

必须明确：

```text
明度分析卡
=
完整灰度图
+
用户取点
+
Zone System 标记
```

而：

```text
MONOCHROME
=
完整纯灰度图
```

两者共用同一个：

```text
grayscaleBitmap
```

---

# 23. 明度采样点

最多：

```text
5
```

支持：

```text
添加
移动
删除
```

色彩点和明度点：

```text
完全独立
```

例如：

```text
Color Points = 5

Tonal Points = 3
```

合法。

---

# 24. Adams Zone System

显示：

```text
Zone 0
Zone I
Zone II
Zone III
Zone IV
Zone V
Zone VI
Zone VII
Zone VIII
Zone IX
Zone X
```

照片内部推荐仅标记：

```text
III
V
VII
IX
```

等罗马数字。

---

# 25. Zone 不能简单等分

禁止：

```text
gray / 255 × 10
```

直接把数字灰度等分。

Zone System 应建立在曝光级关系上。

---

# 26. 数字照片 Zone 近似

由于 JPG 已经经历：

```text
曝光
Tone Curve
Gamma
相机 ISP
软件处理
```

因此无法根据 JPG 精确恢复拍摄现场 Zone。

Lumora V1 定义为：

# Digital Tonal Zone Approximation

即：

```text
数字照片当前显示明度对应的 Zone 近似
```

而不是：

```text
拍摄现场真实曝光 Zone
```

---

# 27. Zone 计算

先：

```text
sRGB
↓
Linear RGB
```

计算：

```text
Y =
0.2126R
+
0.7152G
+
0.0722B
```

然后：

```text
zoneFloat =
5 + log2(Y / 0.18)
```

其中：

```text
0.18
```

作为 Zone V 中灰参考。

然后：

```text
zone =
round(zoneFloat)
```

最终 Clamp：

```text
0 ～ 10
```

---

# 28. 明度局部平均

明度采样不要只读取一个像素。

V1 推荐：

```text
5 × 5 pixels
```

区域。

计算：

```text
Mean Y
```

再进行 Zone 映射。

图像边缘自动缩小采样窗口。

---

# 29. Zone 标记颜色

局部较暗：

```text
#FFFFFF
纯白
```

局部较亮：

```text
#000000
纯黑
```

判断使用：

```text
采样区域平均 luminance
```

而不是中心单像素。

---

# 30. Zone 标记

使用：

```text
细圆环
+
Roman Numeral
```

例如：

```text
○
V
```

避免使用大面积实心图形。

---

# 31. Step 3：用户分析

原来的：

```text
用户评价
```

阶段升级为：

# 用户分析

用户有两种方式：

```text
手动分析
```

或者：

```text
AI 分析
```

---

# 32. 用户分析界面

页面：

```text
用户分析
步骤 3 / 4
```

主要包含：

```text
原图小预览

[ AI 分析 ]

多行文字编辑器

字符数量

上一步
下一步
```

其中：

```text
文字编辑器始终存在
```

AI 只是帮助用户生成初始内容。

不是独立的只读结果页面。

---

# 33. 手动分析

用户可以直接点击文本区域：

```text
自行输入
```

例如：

```text
这张照片的主体通过浅景深与背景进行了明显分离……
```

不需要调用 AI。

---

# 34. AI 分析

页面新增：

```text
AI 分析
```

按钮。

点击后：

```text
当前 sourceImage
        ↓
AiImagePreprocessor
        ↓
ZhipuAiClient
        ↓
AI Analysis Prompt
        ↓
模型
        ↓
生成分析文字
        ↓
写入同一个 TextField
```

---

# 35. AI 分析必须复用现有 AI 系统

禁止重新建立：

```text
AnalysisCardAiClient
```

这种独立 API Client。

应复用：

```text
AiSettingsStore
AiImagePreprocessor
AiPrompts
ZhipuAiClient
```

及当前已有：

```text
API Key
模型选择
自定义模型名
图片压缩
上传授权
错误处理
```

能力。

---

# 36. AI 上传图片规则

继续使用现有规则：

```text
图片长边 > 1080 px
```

时：

```text
等比缩小至 1080 px
```

再发送给视觉模型。

不要为了分析卡功能再设置另一套压缩规则。

---

# 37. AI 分析生成后的核心要求

AI 输出完成以后：

```text
必须放入普通可编辑 TextField
```

而不是只读组件。

也就是说：

```text
AI 输出
↓
用户删除
↓
用户修改
↓
用户补充
↓
最终文字
```

全部允许。

---

# 38. AI 只负责生成初稿

设计原则：

```text
AI = 分析助手
用户 = 最终编辑者
```

最终保存的数据不是：

```text
AI 原始 Response
```

而是：

```text
用户最终确认后的 analysisText
```

---

# 39. AI 分析结果示例流程

```text
用户点击 AI 分析

        ↓

生成：

“这张照片采用暖色逆光……”

        ↓

自动填入编辑框

        ↓

用户修改：

“我更喜欢这张照片中的背景色彩……”

        ↓

保存最终用户版本
```

---

# 40. AI 分析再次生成

AI 分析完成以后，按钮变为：

```text
重新生成
```

如果用户从未修改 AI 输出：

```text
点击即可重新生成
```

如果用户已经修改文字：

点击：

```text
重新生成
```

必须先弹出确认：

```text
重新生成会覆盖当前编辑内容，是否继续？
```

按钮：

```text
取消
重新生成
```

避免误删用户文字。

---

# 41. AI 分析失败

如果：

```text
网络失败
API 错误
Token 错误
模型错误
输出截断
```

则：

```text
保留当前分析文字
```

禁止将用户已有内容清空。

只显示错误状态。

---

# 42. AI 分析过程

调用期间：

```text
AI 分析按钮
```

显示：

```text
正在分析…
```

并禁止重复调用。

文字编辑框可以：

```text
保持当前文字
```

AI 成功之后再替换内容。

---

# 43. 用户分析字符限制

建议：

```text
最大 800 字符
```

支持：

```text
中文
英文
数字
标点
换行
```

显示：

```text
426 / 800
```

如果 AI 返回超过限制：

```text
不得粗暴截断生成结果而无提示
```

优先通过提示词要求模型生成合理长度。

若仍超出：

```text
显示提示
+
允许用户编辑压缩
```

---

# 44. 最终分析卡不区分文字来源

最终分析卡默认只显示：

```text
用户最终确认的文字
```

不需要强制标：

```text
AI 生成
```

因为 AI 内容可能已经经过用户大量修改。

最终模块：

```text
ANALYSIS
用户分析
```

或继续采用：

```text
COMMENT
个人评价
```

V1 推荐统一改为：

```text
ANALYSIS
照片分析
```

因为现在它既可以：

```text
手动输入
```

也可以：

```text
AI 辅助生成
```

---

# 45. 首页新增 AI 提示词设置入口

当前首页：

```text
AlbumsScreen
```

新增 AI 提示词设置入口。

推荐放置于：

```text
首页顶部 App Bar 右侧
```

增加：

```text
设置
```

图标。

点击后进入：

```text
AI 设置
```

其中包含：

```text
模型设置
AI 提示词
```

如果不准备扩展完整设置页，也可以直接：

```text
首页右上角
→
AI 提示词
```

进入提示词设置页面。

核心要求是：

> 用户必须能够从首页进入提示词修改功能。

不允许把入口隐藏到分析卡内部。

---

# 46. AI Prompt 设置页面

建议新增：

```text
AiPromptSettingsScreen
```

页面包含两个独立区域：

```text
AI 分析提示词
```

和：

```text
修改建议提示词
```

---

# 47. AI 分析提示词

对应当前 Lumora：

```text
智能分析
```

功能。

用户可以修改完整 Prompt。

UI：

```text
AI 分析提示词

┌────────────────────────┐
│                        │
│ 当前 Prompt             │
│                        │
└────────────────────────┘

恢复默认
保存
```

---

# 48. 修改建议提示词

对应当前：

```text
改进建议
```

功能。

UI：

```text
修改建议提示词

┌────────────────────────┐
│                        │
│ 当前 Prompt             │
│                        │
└────────────────────────┘

恢复默认
保存
```

---

# 49. 默认 Prompt

现有：

```text
AiPrompts.kt
```

中的 Prompt 应保留作为：

```text
DEFAULT_ANALYSIS_PROMPT

DEFAULT_IMPROVEMENT_PROMPT
```

用户从未修改时：

```text
使用默认 Prompt
```

用户修改以后：

```text
使用保存的自定义 Prompt
```

---

# 50. Prompt 统一原则

修改后的：

```text
AI Analysis Prompt
```

必须同时作用于：

### 当前照片观看模式 AI 智能分析

以及：

### Analysis Card 中的 AI 分析

即：

```text
一份配置
两处复用
```

禁止出现：

```text
Viewer AI Prompt
```

和：

```text
Analysis Card AI Prompt
```

两个不同配置。

---

# 51. 修改建议 Prompt

用户修改的：

```text
Improvement Prompt
```

继续作用于当前 Viewer 中的：

```text
改进建议
```

功能。

Analysis Card V1：

```text
暂不增加单独“AI 修改建议”按钮
```

分析卡目前只提供：

```text
AI 分析
```

避免分析流程过于复杂。

以后如果加入：

```text
分析
+
改进建议
```

双区域，可以继续直接使用同一个 Improvement Prompt。

---

# 52. Prompt 持久化

建议扩展当前：

```text
AiSettingsStore.kt
```

加入：

```text
analysisPrompt
improvementPrompt
```

如果当前 Store 已经过于复杂，也可以建立：

```text
AiPromptSettingsStore.kt
```

但两者必须统一属于 AI Settings 数据体系。

推荐：

```text
DataStore
```

或继续沿用当前 `AiSettingsStore` 使用的持久化方式。

---

# 53. Prompt 数据模型

可定义：

```kotlin
data class AiPromptSettings(
    val analysisPrompt: String,
    val improvementPrompt: String
)
```

默认：

```kotlin
analysisPrompt =
    AiPrompts.DEFAULT_ANALYSIS_PROMPT

improvementPrompt =
    AiPrompts.DEFAULT_IMPROVEMENT_PROMPT
```

---

# 54. Prompt 保存行为

用户点击：

```text
保存
```

以后立即持久化。

提示：

```text
AI 提示词已保存
```

以后所有 AI 调用：

```text
自动读取最新 Prompt
```

无需重新启动 App。

---

# 55. 恢复默认 Prompt

每个 Prompt 都提供：

```text
恢复默认
```

建议支持：

```text
恢复 AI 分析默认提示词
```

和：

```text
恢复修改建议默认提示词
```

也可以额外提供：

```text
全部恢复默认
```

恢复以后仍需：

```text
用户确认 / 保存
```

避免误操作。

---

# 56. Prompt 空值处理

禁止保存：

```text
完全空白 Prompt
```

如果用户删除全部内容：

```text
提示：
提示词不能为空
```

不覆盖当前保存值。

---

# 57. Prompt 长度

建议允许：

```text
最多 8000 字符
```

足够用户自定义详细规则。

页面显示：

```text
2314 / 8000
```

---

# 58. Prompt 编辑注意事项

Prompt 设置页应明确告诉用户：

```text
修改提示词会改变 AI 对照片的分析方式。
```

以及：

```text
AI 分析提示词
```

影响：

```text
照片观看页智能分析
Analysis Card AI 分析
```

而：

```text
修改建议提示词
```

影响：

```text
照片观看页改进建议
```

---

# 59. API Key 与隐私

继续保留当前逻辑：

首次 AI 使用：

```text
输入 API Key
+
确认允许上传当前照片
```

Analysis Card 的 AI 分析不能绕过已有授权流程。

---

# 60. Analysis Card 用户分析数据

Project 中建议保存：

```kotlin
val analysisText: String
```

另外可以保存：

```kotlin
val analysisSource: AnalysisSource
```

例如：

```kotlin
enum class AnalysisSource {
    MANUAL,
    AI_ASSISTED
}
```

此字段主要供程序内部使用。

最终 JPG 不强制显示。

---

# 61. AI 后编辑状态

建议内部记录：

```text
analysisSource = AI_ASSISTED
```

即使用户后来修改文本也保持：

```text
AI_ASSISTED
```

它表示：

```text
这段文字最初使用过 AI 辅助
```

而不是表示内容完全由 AI 编写。

---

# 62. Step 4：完整预览

用户完成分析以后：

```text
进入 Preview
```

而不是立即保存。

Preview：

```text
完整显示最终 Analysis Card
```

支持纵向滚动。

---

# 63. Preview 编辑入口

提供：

```text
修改色彩
修改明度
修改分析
保存分析卡
```

---

# 64. 最终报告排列

推荐：

```text
1. Header
2. Original Photo
3. RGB Histogram
4. Color Analysis
5. Tonal Analysis
6. Monochrome
7. Analysis
8. Footer
```

即：

```text
原图
↓
直方图
↓
色彩
↓
明度
↓
灰度
↓
用户最终分析
```

---

# 65. Header

建议：

```text
PHOTO ANALYSIS
Lumora · 照片分析卡
```

可显示生成日期。

不要抢夺照片视觉主体。

---

# 66. Original Photo

必须：

```text
完整原图
```

禁止：

```text
Crop
```

按照图片比例计算实际显示宽高。

---

# 67. Color Analysis

显示：

```text
完整原图
+
最多五个采样点
```

下面：

```text
色块
+
HSB
+
Lab
```

---

# 68. Tonal Analysis

显示：

```text
完整灰度图
+
最多五个 Zone 标记
```

不得裁剪。

---

# 69. Monochrome

显示：

```text
完整纯灰度图
```

无：

```text
Zone
采样点
参数
```

---

# 70. Analysis

显示：

```text
ANALYSIS
照片分析
```

下面：

```text
analysisText
```

高度：

```text
根据文字内容动态计算
```

---

# 71. 横竖图适配

所有图片：

```text
保持 aspectRatio
```

---

## 横图

例如：

```text
16:9
3:2
4:3
```

可以使用接近：

```text
100% content width
```

---

## 方图

例如：

```text
1:1
```

建议：

```text
85% content width
```

居中。

---

## 普通竖图

例如：

```text
3:4
2:3
```

建议：

```text
70%～80% content width
```

居中。

---

## 长竖图

例如：

```text
9:16
```

建议：

```text
60%～70% content width
```

居中。

---

# 72. 禁止为了统一版面裁图

再次强调：

最终报告中：

```text
Image Height
```

由：

```text
Image Width
÷
Original Aspect Ratio
```

动态计算。

不是：

```text
固定高度 + 裁剪
```

---

# 73. 最终 JPG 尺寸

推荐：

```text
Width = 1080 px
```

高度：

```text
动态
```

由：

```text
所有模块高度
+
Spacing
+
Margins
```

计算。

---

# 74. 输出质量

使用：

```text
Bitmap.Config.ARGB_8888
```

保存：

```text
JPEG
Quality 95
```

---

# 75. Renderer

建议独立：

```text
AnalysisCardRenderer.kt
```

输入：

```text
AnalysisCardProject
sourceBitmap
grayscaleBitmap
histogram
```

输出：

```text
Analysis Card Bitmap
```

---

# 76. 不使用 Compose 截图生成报告

禁止：

```text
直接截取 Screen
```

生成最终 JPG。

Renderer 应通过：

```text
Bitmap
Canvas
Paint
```

或者适合项目架构的绘制方式独立生成。

原因：

```text
分辨率稳定
布局稳定
Preview 和输出一致
不受设备屏幕尺寸影响
```

---

# 77. Preview 与保存必须使用同一 Renderer

原则：

```text
Preview
=
Final JPG
```

布局算法相同。

避免：

```text
Preview 用 Compose
Final JPG 用另一套布局
```

产生差异。

---

# 78. Analysis Card Project

建议：

```kotlin
data class AnalysisCardProject(
    val version: Int = 1,

    val id: String,

    val sourceImageUri: String,
    val renderedImageUri: String?,

    val sourceWidth: Int,
    val sourceHeight: Int,

    val colorPoints: List<ColorSamplePoint>,

    val tonalPoints: List<TonalSamplePoint>,

    val analysisText: String,

    val analysisSource: AnalysisSource,

    val createdAt: Long,
    val updatedAt: Long
)
```

---

# 79. ColorSamplePoint

建议：

```kotlin
data class ColorSamplePoint(
    val id: String,

    val xNormalized: Float,
    val yNormalized: Float,

    val colorArgb: Int,

    val h: Float,
    val s: Float,
    val brightness: Float,

    val labL: Double,
    val labA: Double,
    val labB: Double
)
```

注意：

避免属性：

```text
b
```

同时表示：

```text
HSB Brightness
```

和：

```text
Lab b*
```

建议明确命名。

---

# 80. TonalSamplePoint

建议：

```kotlin
data class TonalSamplePoint(
    val id: String,

    val xNormalized: Float,
    val yNormalized: Float,

    val luminance: Double,

    val zone: Int
)
```

---

# 81. AnalysisSource

```kotlin
enum class AnalysisSource {
    MANUAL,
    AI_ASSISTED
}
```

---

# 82. Project 存储

最终 JPG：

```text
Pictures/Analysis Card/
```

工程数据：

```text
App Internal Storage
```

例如：

```text
filesDir/
└── analysis_cards/
    └── <cardId>.json
```

用户系统相册只看到：

```text
JPG
```

---

# 83. JPG 与 Project 区别

必须明确：

```text
JPG
=
最终渲染结果
```

```text
Project JSON
=
二次编辑数据
```

不能只保存 JPG。

否则无法恢复：

```text
采样点
Zone 点
原图 URI
分析文字
```

---

# 84. 保存目录

通过：

```text
MediaStore
```

写入：

```text
RELATIVE_PATH =
Pictures/Analysis Card
```

MIME：

```text
image/jpeg
```

---

# 85. 文件名

建议：

```text
Lumora_Analysis_<SourceName>_<Date>.jpg
```

例如：

```text
Lumora_Analysis_DSC1842_20260827_130530.jpg
```

---

# 86. 二次编辑

再次编辑时：

```text
读取 Project
↓
恢复原图
↓
恢复 Color Points
↓
恢复 Tonal Points
↓
恢复 analysisText
↓
恢复分析来源
```

用户可以：

```text
重新取色
重新取 Zone
修改文字
再次 AI 分析
```

---

# 87. 再编辑 AI 分析

已有项目再次打开：

如果已经有：

```text
analysisText
```

则正常显示。

点击：

```text
AI 分析
```

时：

如果已有内容：

```text
先确认是否覆盖
```

避免误删除之前分析。

---

# 88. 保存修改

V1 默认：

```text
更新当前 Analysis Card
```

即：

```text
同一个 Project ID
+
更新 JPG
+
更新 JSON
```

暂不实现：

```text
另存为
```

---

# 89. 原始照片被删除

如果：

```text
sourceImageUri
```

无效：

提示：

```text
原始照片已不存在，无法继续编辑此分析卡。
```

JPG 本身仍然可以查看。

---

# 90. 建议新增文件

```text
data/
└── analysis/
    └── AnalysisCardRepository.kt
```

```text
domain/model/
├── AnalysisCardProject.kt
├── ColorSamplePoint.kt
├── TonalSamplePoint.kt
└── AnalysisSource.kt
```

```text
ui/analysiscard/
├── AnalysisCardEditorScreen.kt
├── AnalysisCardViewModel.kt
├── AnalysisCardUiState.kt
└── components/
    ├── ColorSampleEditor.kt
    ├── TonalSampleEditor.kt
    ├── AnalysisTextEditor.kt
    ├── AnalysisCardPreview.kt
    └── SampleMarker.kt
```

```text
ui/settings/
└── AiPromptSettingsScreen.kt
```

```text
util/
├── ColorScienceUtils.kt
├── GrayscaleUtils.kt
├── ZoneSystemUtils.kt
└── AnalysisCardRenderer.kt
```

根据实际仓库结构可以调整命名。

---

# 91. AiSettingsStore 修改

检查现有：

```text
AiSettingsStore.kt
```

以后优先扩展现有配置。

加入：

```text
analysisPrompt
improvementPrompt
```

禁止单独建立第二套互不关联的 Prompt 配置。

---

# 92. AiPrompts 修改

将现有 Prompt 重构为：

```text
默认值
```

例如：

```kotlin
object AiPrompts {

    const val DEFAULT_ANALYSIS_PROMPT = """
        ...
    """

    const val DEFAULT_IMPROVEMENT_PROMPT = """
        ...
    """
}
```

实际请求时：

```text
优先使用 AiSettingsStore 中用户保存值
```

如果没有：

```text
Fallback 到 DEFAULT
```

---

# 93. AI Prompt 获取统一入口

建议提供：

```kotlin
getAnalysisPrompt()

getImprovementPrompt()
```

避免调用处自己决定：

```text
Default / Custom
```

规则。

---

# 94. AnalysisCardUiState

建议包含：

```kotlin
data class AnalysisCardUiState(
    val step: AnalysisCardStep,

    val sourceBitmap: Bitmap?,
    val grayscaleBitmap: Bitmap?,

    val histogram: HistogramData?,

    val colorPoints: List<ColorSamplePoint>,
    val tonalPoints: List<TonalSamplePoint>,

    val analysisText: String,
    val analysisSource: AnalysisSource,

    val isAiAnalyzing: Boolean,

    val previewBitmap: Bitmap?,

    val isLoading: Boolean,
    val isSaving: Boolean,

    val error: String?
)
```

---

# 95. ViewModel 事件

建议至少支持：

```text
prepareAnalysis()

addColorPoint()
moveColorPoint()
removeColorPoint()

addTonalPoint()
moveTonalPoint()
removeTonalPoint()

updateAnalysisText()

requestAiAnalysis()
confirmAiRegeneration()

goNext()
goPrevious()

renderPreview()

saveAnalysisCard()

loadAnalysisCard()
updateAnalysisCard()
```

---

# 96. AI 文本状态

用户手工键入：

```text
analysisSource = MANUAL
```

如果：

```text
AI 首次生成
```

则：

```text
analysisSource = AI_ASSISTED
```

用户随后继续编辑：

```text
仍保持 AI_ASSISTED
```

---

# 97. 内存

分析过程中尽量只保留：

```text
sourceBitmap
grayscaleBitmap
previewBitmap
```

避免产生：

```text
Color Bitmap
Tonal Bitmap
Monochrome Bitmap
```

多个大型永久副本。

Color 和 Tonal 标记：

```text
Renderer 绘制 Overlay
```

即可。

---

# 98. 超大图片

由于最终报告：

```text
1080 px wide
```

Renderer 应按照最终所需尺寸：

```text
缩放绘制
```

不要为了最终输出复制：

```text
6000 × 4000
```

这种原尺寸 Bitmap。

---

# 99. 首页调整

当前：

```text
AlbumsScreen
```

需要加入 AI 设置入口。

推荐界面：

```text
Lumora                 ⚙

相册……
```

点击：

```text
⚙
```

进入设置。

V1 设置页面至少包括：

```text
AI 模型设置
AI 提示词
```

如果目前已有其他 AI 设置入口，应尽量整合，而不是创建重复设置入口。

---

# 100. 导航新增

需要新增：

```text
analysisCard/{photoId}
```

以及：

```text
aiPromptSettings
```

具体 Route 根据当前：

```text
Navigation.kt
```

结构调整。

不要通过 Navigation 直接传 Bitmap。

---

# 101. 分析卡验收——图片

- [ ] 原图完整显示。
- [ ] 原图没有任何裁剪。
- [ ] 色彩分析图没有裁剪。
- [ ] 明度图没有裁剪。
- [ ] 灰度图没有裁剪。
- [ ] 横图布局正常。
- [ ] 竖图布局正常。
- [ ] 长竖图布局正常。
- [ ] 方图布局正常。

---

# 102. 色彩分析验收

- [ ] 支持 1～5 点。
- [ ] 第 6 点不能添加。
- [ ] 支持拖动。
- [ ] 支持删除。
- [ ] 编号连续。
- [ ] HSB 实时刷新。
- [ ] Lab 实时刷新。
- [ ] 采样坐标准确。
- [ ] Preview 位置准确。
- [ ] 二次编辑位置准确。

---

# 103. 明度分析验收

- [ ] 基于灰度图。
- [ ] 支持 1～5 点。
- [ ] 支持拖动。
- [ ] 支持删除。
- [ ] 使用相对亮度。
- [ ] 使用 Zone 曝光级映射。
- [ ] 暗部白字。
- [ ] 亮部黑字。
- [ ] 明度采用局部平均。
- [ ] 明度分析与纯灰度图共用同一基础 Bitmap。

---

# 104. 用户分析验收

- [ ] 可以完全手工输入。
- [ ] 存在 AI 分析按钮。
- [ ] AI 能生成分析文字。
- [ ] AI 输出进入普通编辑框。
- [ ] AI 输出可以删除。
- [ ] AI 输出可以修改。
- [ ] AI 输出可以补充。
- [ ] AI 失败不会删除现有文字。
- [ ] 用户修改后再次 AI 生成会确认覆盖。
- [ ] 二次编辑能够恢复最终文字。

---

# 105. AI Prompt 验收

- [ ] 首页存在 Prompt 设置入口。
- [ ] 可以修改 AI 分析 Prompt。
- [ ] 可以修改改进建议 Prompt。
- [ ] Prompt 可以持久化。
- [ ] 重启 App 后仍然保留。
- [ ] 可以恢复默认 AI 分析 Prompt。
- [ ] 可以恢复默认修改建议 Prompt。
- [ ] 空 Prompt 无法保存。
- [ ] 当前 Viewer AI 分析使用用户 Prompt。
- [ ] Analysis Card AI 分析使用同一个用户 Prompt。
- [ ] Viewer 修改建议使用用户 Improvement Prompt。

---

# 106. AI 回归测试

必须确认原有：

```text
Viewer 智能分析
```

仍然正常。

以及：

```text
Viewer 改进建议
```

仍然正常。

模型选择：

```text
glm-4.6v-flash
glm-4.6v-flashx
glm-4.5v
glm-4.6v
glm-5v-turbo
自定义模型
```

原有能力不能因为 Prompt 设置改造而失效。

---

# 107. JPG 验收

- [ ] 格式 JPG。
- [ ] Width 1080。
- [ ] 高度动态。
- [ ] JPEG Quality 95。
- [ ] 保存到 Analysis Card。
- [ ] 系统相册能看到。
- [ ] Lumora 能看到。
- [ ] Preview 与 JPG 排版一致。
- [ ] 中文文字清晰。
- [ ] Histogram 清晰。
- [ ] 色块颜色正确。
- [ ] Zone 标记清晰。

---

# 108. 二次编辑验收

- [ ] Project 能保存。
- [ ] 原图 URI 能恢复。
- [ ] Color Point 能恢复。
- [ ] Tonal Point 能恢复。
- [ ] 用户分析文字能恢复。
- [ ] AI 辅助状态能恢复。
- [ ] 修改后能重新输出 JPG。
- [ ] 采样位置没有漂移。
- [ ] 原图丢失时不会崩溃。

---

# 109. 必测图片比例

至少测试：

```text
16:9
3:2
4:3
1:1
3:4
2:3
9:16
```

全部验证：

```text
不裁图
```

---

# 110. 必测图片类型

至少包括：

```text
高调人像
低调人像
风景
夜景
逆光
高饱和
低饱和
大面积天空
大面积暗部
大面积白色
```

重点测试：

```text
Zone
标记颜色
Histogram
色块
AI 分析
```

---

# 111. Codex 推荐开发顺序

## Phase 1

检查现有仓库。

重点：

```text
PhotoViewerScreen
PhotoViewerViewModel
ImageViewport
ImageUtils
RgbHistogramCanvas

AiSettingsStore
AiPrompts
AiImagePreprocessor
ZhipuAiClient

AlbumsScreen
Navigation
```

---

## Phase 2

先完成：

```text
ColorScienceUtils
GrayscaleUtils
ZoneSystemUtils

AnalysisCardProject
ColorSamplePoint
TonalSamplePoint
AnalysisSource
```

并进行单元测试。

---

## Phase 3

实现：

```text
AnalysisCardEditor
Color Editor
Tonal Editor
Analysis Text Editor
```

先保证：

```text
取点
坐标
文本
```

正确。

---

## Phase 4

改造 AI Prompt。

实现：

```text
用户 Prompt 持久化
首页入口
Prompt 编辑界面
恢复默认
```

同时完成：

```text
Viewer AI
```

回归测试。

---

## Phase 5

接入 Analysis Card AI 分析。

确认：

```text
同一 Prompt
同一 AI Client
同一 Image Preprocessor
```

---

## Phase 6

实现：

```text
AnalysisCardRenderer
```

完成：

```text
Original
Histogram
Color
Tonal
Monochrome
Analysis
```

布局。

---

## Phase 7

完成 Preview。

重点验证：

```text
所有照片不裁剪
```

---

## Phase 8

完成：

```text
MediaStore JPG Save
Project JSON
二次编辑
```

---

## Phase 9

进行完整回归测试。

确保新增功能没有破坏：

```text
相册
照片浏览
缩放
色彩采样
Histogram
AI 分析
AI 改进建议
```

---

# 112. 本次明确不做

V1 不增加：

```text
AI 自动选色点
AI 自动选 Zone 点
AI 自动改写用户文字
AI 自动接受修改
构图识别
主体检测
EXIF 报告
PDF
PNG
模板市场
多种分析卡模板
云同步
```

AI 在 Analysis Card 中只承担：

```text
生成照片分析初稿
```

最终内容始终允许：

```text
用户人工修改
```

---

# 113. 最终用户体验

用户打开一张照片：

```text
照片
 ↓
分析卡
 ↓
选择代表性色彩
 ↓
在灰度图上选择关键明暗区域
 ↓
进入“照片分析”
 ↓
 ├── 自己写
 │
 └── AI 分析
       ↓
    自动生成初稿
       ↓
    用户自由修改
 ↓
完整预览
 ↓
保存
```

与此同时，用户随时可以在：

```text
Lumora 首页
↓
AI 设置
↓
AI 提示词
```

修改：

```text
AI 分析提示词
```

和：

```text
修改建议提示词
```

从而决定 Lumora AI：

```text
关注什么
如何评价
采用什么表达风格
给出怎样的修改建议
```

---

# 114. 最终产品逻辑

完成 V1.1 后，Lumora 的图片分析逻辑应形成：

```text
观察照片
      ↓
客观数据分析
├── Histogram
├── HSB
├── Lab
└── Zone System
      ↓
主观分析
├── 用户手写
└── AI 辅助
      ↓
用户修改与确认
      ↓
Analysis Card
      ↓
长期保存与复盘
```

核心原则：

> AI 负责辅助观察与生成初稿，而最终分析内容始终由用户决定。

Analysis Card 的目标也不是单纯生成一张漂亮长图，而是建立 Lumora 中：

```text
观察
→
分析
→
思考
→
记录
→
复盘
```

的完整摄影学习流程。