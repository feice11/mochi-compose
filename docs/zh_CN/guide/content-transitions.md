# 内容变换

Mochi 组件遵循「离散内容变更不瞬切」的统一规范：图标、文字、角标与数字在状态更新时通过原位变形、模糊替换或滚轮过渡完成切换；用户拖拽时逐帧连续变化的读数（如滑块实时数值）则直接更新，以免滞后于手指。相关 API 位于 `ui.feice.mochi.effect.content` 包（弹簧与无障碍辅助位于 `ui.feice.mochi.anim`）。

| 场景 | API | 过渡行为 |
|---|---|---|
| 图标切换 | `MochiMorphIcon` | 原位轮廓配对变形（类 SF Symbols Magic Replace），中段叠加微弱模糊 |
| 图标描绘 | `MochiDrawIcon` | 描边轮廓按顺序逐笔画出或擦除（类 SF Symbols Draw On / Off），填充部分同步淡入淡出 |
| 图标回弹 | `Modifier.mochiBounce` | 触发值变化时先快速下压再带弹性回弹（类 SF Symbols Bounce） |
| 文本替换 | `MochiBlurText` | 旧文本模糊缩小淡出，新文本在原位从模糊中清晰浮现 |
| 显隐切换 | `MochiBlurVisibility` | 从缩小、模糊、透明状态生长出现，隐藏时原路收回并平滑推拉相邻布局 |
| 任意内容替换 | `MochiBlurCrossfade` | 通用原位模糊交叉组件，`MochiBlurText` 与 `MochiBlurVisibility` 基于它构建 |
| 数字增减 | `MochiCounterText` | 发生变化的数位按 `0–9` 弧面滚轮转动，速度越快越模糊，落定带轻微回弹 |
| 流式文本 | `MochiFlyInText` | 追加字符如软纸带从近处飞入并卷平落定，修改或清空的旧字符向远处退开淡出 |
| 逐单元模糊揭示文本 | `MochiBlurRevealText` | 多行文本按字、按词或按行波前模糊揭示与隐退，支持 6 桶共享模糊合批与手势进度驱动 |
| 轴向运动模糊里程表 | `MochiMotionTicker` | 等宽 `0–9` 滚筒数位叠加纯纵向快门模糊，可选按数位垂直拖动拨轮调数 |
| 渐进图片模糊显影 | `MochiProgressiveImage` | 加载期展示一次性预模糊的极小缩略图（API 23+），原图就绪后散焦收敛并在稳态释放模糊层 |
| 双向景深门户 | `MochiBlurPortal` | 沿前后景深轴（远 `0.92f` / 近 `1.06f` + 模糊）切换状态，可选水平右滑跟手回退预览 |
| 滚动联动显隐 | `Modifier.mochiBlurReveal` | 按 `0f..1f` 连续进度实时控制透明度、模糊与位移，无计时器延迟 |
| 轴向各向异性模糊 | `Modifier.mochiAxisBlur` | 绘制阶段独立控制 X/Y 模糊半径，Android 12+ 分轴 `1×` / `2×` / `4×` 降采样，静止态零图层 |

## 图标变形、描绘与回弹

### 原位变形（`MochiMorphIcon`）

```kotlin
MochiMorphIcon(
    icon = if (isDark) moonVector else sunVector,
    tint = MochiTheme.colorScheme.onSurface,
    size = 24.dp,
)
```

`MochiMorphIcon` 将 `ImageVector` 拆解为独立轮廓（合并分组的平移、缩放与旋转变换），每条轮廓均匀采样 `96` 个顶点：

- **同类轮廓配对**：填充轮廓仅与填充轮廓配对，描边轮廓仅与描边轮廓配对，按「中心距离 + 长度差」贪心匹配；闭合轮廓自动旋转起点使对应顶点移动总路程最短，同时保持绕向不变以保留镂空孔洞。
- **增减笔画与中段模糊**：未配对的笔画从自身几何中心生长或收缩消失，描边线宽同步插值；过渡中点叠加正弦曲线模糊（默认峰值 `1.5dp`）柔化中间过渡形态。中途再次切换图标时从当前插值形态连续接力。
- **大跨度图标替代方案**：当两个图标几何结构差异过大、不适合逐笔变形时，改用模糊替换：`MochiBlurCrossfade(iconName) { MochiLucideIcon(it, size = 24.dp) }`。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `icon` | `ImageVector` | 必填 | 目标矢量图标 |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `tint` | `Color` | `LocalContentColor.current` | 图标整体着色 |
| `size` | `Dp` | `24.dp` | 图标边长，内部按 `ImageVector` 自身 `viewport` 等比缩放 |
| `spec` | `AnimationSpec<Float>` | `MochiMorphIconDefaults.Spring` | 变形弹簧，默认 `MochiSprings.snappy(300)` |
| `blur` | `Dp` | `MochiMorphIconDefaults.Blur`（`1.5.dp`） | 变形至一半时的峰值模糊半径（Android 12+） |

### 逐笔描绘（`MochiDrawIcon`）

```kotlin
MochiDrawIcon(
    icon = checkVector,
    drawn = isCompleted,
    size = 32.dp,
    initiallyDrawn = false,
)
```

`drawn` 变为 `true` 时，描边轮廓沿路径方向从起点画至终点，相邻笔画按 `stagger`（默认 `0.12f`）依次错开启动；变为 `false` 时原路擦除，填充轮廓同步淡入淡出。设 `initiallyDrawn = false` 可在首次挂载时即播放描绘动画。默认动画曲线为临界阻尼弹簧 `MochiDrawIconDefaults.Spring`（响应时间 `0.7s`，阻尼比 `1f`）。

### 触发回弹（`Modifier.mochiBounce`）

```kotlin
MochiLucideIcon(
    name = "heart",
    modifier = Modifier.mochiBounce(trigger = tapCount.takeIf { it > 0 }, depth = 0.2f),
)
```

每当 `trigger` 变为新的非 `null` 且非 `false` 值时，元素先在 `70ms` 内下压至 `1 - depth`（默认 `0.8f`），随后按 `MochiMotionTokens.Bounce`（响应时间 `0.34s`，阻尼比 `0.55f`）回弹至原尺寸。首次组合不会触发回弹。常用于点按反馈图标或刚切换选中的标签栏图标。

## 模糊替换

`MochiBlurText`、`MochiBlurVisibility` 与通用的 `MochiBlurCrossfade` 在同一位置叠加新旧内容交叉过渡：

```kotlin
// 文本替换（相同字符串不会重复触发）
MochiBlurText(
    text = statusText,
    style = MochiTheme.textStyles.body,
)

// 角标或行内元素显隐（占位尺寸从 0 平滑过渡至目标大小）
MochiBlurVisibility(visible = hasUnread) {
    MochiBadge(text = "New")
}

// 任意状态内容替换
MochiBlurCrossfade(
    targetState = currentStage,
    transition = MochiBlurTransitions.Replace,
    contentAlignment = Alignment.CenterStart,
) { stage ->
    StageSummary(stage)
}
```

透明度按 `smoothstep` 变化，半透明交汇处新旧两层都已充分模糊，不会出现两层清晰文字重影。新旧内容尺寸相同时过渡期间跳过父级重排；尺寸不同时按各层显出程度加权计算占位宽高，平滑推开相邻元素。中途切回旧状态时直接从当前进度反向恢复清晰。

### `MochiBlurTransition` 参数

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `blur` | `Dp` | `8.dp` | 完全隐去时的模糊半径（Android 12+；低版本保留透明度、缩放与位移） |
| `scale` | `Float` | `0.9f` | 新内容入场起始缩放比例（默认也作为旧内容退场目标缩放） |
| `slide` | `Float` | `0f` | 完全隐去时沿 `direction`（`+1` 向上、`-1` 向下、`0` 原位）偏移的内容高度倍数 |
| `enter` | `AnimationSpec<Float>` | `MochiSprings.snappy(300)` | 新内容入场动画曲线（透明度与模糊截断在 `0..1`，微回弹体现在缩放与位移上） |
| `exit` | `AnimationSpec<Float>` | `MochiSprings.snappy(300)` | 旧内容退场动画曲线（不透明度低于 `0.01f` 时提前移除图层以释放离屏缓冲） |
| `overflow` | `Dp` | `0.dp` | 内容超出自身布局边界的绘制边距；包裹液态玻璃时传 `mochiGlassOverflow()` 防止外阴影被裁成直角 |
| `exitScale` | `Float` | `scale` | 旧内容退场缩至的比例；与 `scale` 分离设置可构成前后景深切换 |

### `MochiBlurTransitions` 五种内置预设

| 预设 | `blur` | `scale` / `exitScale` | `slide` | 入场 / 退场时序 | 适用场景 |
|---|---|---|---|---|---|
| `Replace` | `8.dp` | `0.9f` / `0.9f` | `0f` | `snappy(300)` / `snappy(300)` | 常规按钮文案、行尾状态值、图标原位替换（`MochiBlurText` 与 `MochiBlurCrossfade` 默认值） |
| `Appear` | `10.dp` | `0.8f` / `0.8f` | `0f` | `snappy(300)` / `snappy(300)` | 角标、提示说明、状态胶囊的出现与消失（`MochiBlurVisibility` 默认值） |
| `Subtle` | `3.dp` | `0.97f` / `0.97f` | `0f` | `snappy(220)` / `snappy(160)` | 同屏多处文本随输入高频刷新（输入法候选词、搜索联想、实时筛选结果），缩短模糊图层驻留时间 |
| `Depth` | `0.dp` | `1.03f` / `0.96f` | `0f` | 延迟 `60ms` 弹簧 / `140ms` 淡出 | 前后景深面板切换（如键盘按键区与面板切换）或高频无模糊替换；需微模糊时可对主焦点用 `Depth.copy(blur = 4.dp)` |
| `Counter` | `5.dp` | `1.0f` / `1.0f` | `0.55f` | `spring(0.58f, 380f)` / `snappy(300)` | 纵向滑动带落定回弹的数位与符号过渡（`MochiCounterText` 默认值） |

## 数字计数器

`MochiCounterText` 按数位拆分展示动态数值，适用于数量、金额、计时器与百分比：

```kotlin
// 数值自动判断滚动方向（绝对值增大向上滚，减小向下滚）
MochiCounterText(value = count.toLong())

// 自定义货币或千分位格式化
MochiCounterText(
    value = cents,
    format = { "¥" + NumberFormat.getInstance().format(it / 100) },
)

// 自行格式化字符串并显式指定方向（+1 向前、-1 向后、0 取最短路径）
MochiCounterText(
    text = "%02d:%02d".format(minutes, seconds),
    direction = 1,
)
```

- **右对齐逐位滚轮**：字符串从右向左逐位比对，仅发生变化的数位转动。每位数字对应一个 `0–9` 循环弧面滚轮（例如 `6` 变 `1` 依次滚过 `5、4、3、2`），滚动速度越快字形略微缩小、变淡并叠加连续半径模糊（`mochiBlur`），停稳后完全清晰。
- **恒定过冲与连按接力**：滚轮弹簧根据剩余格数与当前速度实时求解，滚 `1` 格与滚 `9` 格保持一致的轻微落定回弹（约 `0.09` 格）；连续点击时继承当前动量，中途反向时锁定运动模糊量避免半途闪清。
- **位数增减与排版对齐**：多出的高位从下方升起且宽度由 `0` 平滑展开，少掉的高位向下沉落收回，相邻字符随之平滑移动；非数字字符（货币符号、千分位逗号、单位）变化时执行 `transition` 模糊替换。内部自动启用等宽数字特性（`tnum`）防止数值变化时横向抖动，并为无障碍读屏暴露完整合并字符串。

## 流式文字（`MochiFlyInText`）

`MochiFlyInText` 为逐段增长的单行流式文本（实时语音转写、逐词流式回复、拼音组词）提供纸带飞入动画；整段替换为另一句文案时请使用 `MochiBlurText`。

```kotlin
MochiFlyInText(text = partialTranscript)

MochiFlyInText(
    text = composingPinyin,
    style = MochiTheme.textStyles.body,
    leadingGap = 8.dp,
    motionBlur = false,
)
```

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 当前流式文本（按 Unicode 码点切分，不会截断双字符序列） |
| `modifier` | `Modifier` | `Modifier` | 修饰符 |
| `color` | `Color` | `Color.Unspecified` | 文本颜色；未指定时依次取 `style.color` 与 `LocalContentColor.current` |
| `style` | `TextStyle` | `LocalTextStyle.current` | 单行文本排版样式 |
| `leadingGap` | `Dp` | `0.dp` | 文本非空时的左侧间距；文本为空时整体宽度归零 |
| `motionBlur` | `Boolean` | `true` | 高速飞行期间是否混合动态模糊纹理；短文本高频改动（如拼音组词）可设为 `false` |

- **软纸带飞入与中途纠错**：与上一帧字符串从头比对，未变前缀保持静止；新追加字符自左向右每隔 `45ms` 依次起飞，从近处偏下位置沿透视网格（`drawBitmapMesh`）向上卷平，落定时以阻尼比 `0.45` 的弹簧产生约 `20%` 过冲微压扁后回弹。若识别结果修改了前文，已落定的旧片段向远处上方模糊淡出，尚在飞行中的被替换字符把当前飞行进度交接给新字符并在 `140ms` 内淡出，飞行轨迹不被打断。
- **单行溢出与裁切边界**：文本超出可用宽度时自动靠右展示最新字符，左侧生成 `28dp` 平滑渐隐并通过弹簧滚动让位；清空字符串时旧字退开淡出且宽度收回 `0`。飞行中的字符会超出单行上下与左侧边界，父容器不要裁切其上、下、左边。
- **全版本兼容**：模糊基于每字符预光栅化的清晰与半分辨率模糊位图按速度混合（LRU 缓存最近 `96` 个字形），落定后合并为常规单次文本绘制，无需 Android 12+。

## 逐单元模糊揭示文本（`MochiBlurRevealText`）

`MochiBlurRevealText` 支持多行自动排版段落按字（`Character`）、按词（`Word`）或按行（`Line`）逐单元模糊揭示与隐退，支持波前中途打断反转、点击重播与 `0f..1f` 连续手势进度驱动：

```kotlin
MochiBlurRevealText(
    text = quote,
    visible = visible,
    trigger = replaySeed,
    unit = MochiBlurRevealUnit.Word,
    style = MochiTheme.textStyles.titleMedium,
)
```

- **已落定区间零离屏层与 6 桶波前合批**：已收敛清晰的文本切片直接在主画布裁剪绘制（全部落定后合并为单次整段 `drawText`），不占用任何离屏图层。在 Android 12+ 下，处于过渡波前的切片按模糊半径归入最多 `6` 个共享 `GraphicsLayer` 模糊桶合批渲染，无需逐字创建离屏层；Android 12 以下保留逐切片上浮与透明度淡入。
- **总错峰上限与中途反转**：整段文本的总起飞错峰时长自动限制在 `0.56s` 以内，长段落不会拖沓。播放途中翻转 `visible` 会从当前波前平滑反向隐退；可见态下变更 `trigger` 会先快速模糊隐退已有字形再开启新一轮揭示；传入非空 `progress` 回调时改由外部手势或滚动位置确定性驱动每个切片。

`MochiBlurRevealUnit` 枚举值：

| 名称 | 值 | 说明 |
|---|---|---|
| `Character` | 按字符 | 逐个切分非空白 Unicode 码点 |
| `Word` | 按词 / 中日韩单字 | 同行连续非空白拉丁字母与数字归为一词，中日韩表意文字按单字切分 |
| `Line` | 按排版行 | 按 `TextLayoutResult` 折行后的每一行作为单个揭示切片 |

`MochiBlurRevealText` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | `String` | 必填 | 待测量与揭示的多行文本（无障碍语义直接暴露完整 `AnnotatedString`） |
| `modifier` | `Modifier` | `Modifier` | 作用于文本布局节点的修饰符 |
| `visible` | `Boolean` | `true` | 自动波前模式下的目标可见态；设为 `false` 时从当前进度模糊下沉隐退 |
| `trigger` | `Any` | `Unit` | 重播触发键；`visible` 为 `true` 时变更为新值会触发一次重播 |
| `progress` | `(() -> Float)?` | `null` | 可选的外部归一化进度（`0f..1f`）；非空时接管自动波前时序 |
| `unit` | `MochiBlurRevealUnit` | `MochiBlurRevealUnit.Character` | 切分粒度（`Character`、`Word` 或 `Line`） |
| `maxBlur` | `Dp` | `MochiBlurRevealDefaults.MaxBlur` | Android 12+ 下完全隐去态的最大模糊半径 |
| `slideOffset` | `Dp` | `MochiBlurRevealDefaults.SlideOffset` | 完全隐去态向下的偏移距离 |
| `staggerMillis` | `Int` | `75`（`Line`）/ `28`（`Character`、`Word`） | 相邻切片起飞间隔（毫秒，整段总错峰上限 `560ms`） |
| `color` | `Color` | `Color.Unspecified` | 文本颜色；未指定时依次取 `style.color` 与 `LocalContentColor.current` |
| `style` | `TextStyle` | `LocalTextStyle.current` | 段落测量与绘制使用的文本样式 |
| `maxLines` | `Int` | `Int.MAX_VALUE` | 最大折行行数 |

`MochiBlurRevealDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxBlur` | `10.dp` | 切片揭示起点的默认峰值模糊半径 |
| `SlideOffset` | `8.dp` | 切片揭示起点的默认向下偏移量 |

## 轴向运动模糊里程表（`MochiMotionTicker`）

`MochiMotionTicker` 渲染 `Long` 整数滚筒里程表，数字高速翻滚时通过 `Modifier.mochiAxisBlur` 施加纯纵向快门动态模糊，并支持按触点所在数位垂直拖动拨轮调数：

```kotlin
MochiMotionTicker(
    value = count,
    onValueChange = { count = it },
    range = 0L..999_999L,
    style = MochiTheme.textStyles.displayMedium,
    format = { "%,d".format(java.util.Locale.US, it) },
)
```

- **纯纵向快门模糊与跨度自适应阻尼**：翻滚中的数位仅在垂直方向施加模糊（`radiusX = 0.dp`，`radiusY` 最高 `maxBlur`），并在峰值角速度下伴随最高 `10%` 纵向微拉伸与 `30%` 透明度柔化，停稳后释放全部离屏图层。大跨度跳变时弹簧阻尼比从 `0.84` 自动收紧至 `0.92`，防止回弹露出邻位数字。内部强制启用等宽数字（`tnum`），非数字符号（千分位逗号、货币符号）通过 `MochiBlurTransitions.Subtle` 过渡。
- **按数位垂直拖动拨轮**：传入非空 `onValueChange` 后，在组件上垂直拖动每满 `18.dp` 步进一格（每格触发 `MochiTheme.feedback.tick(...)`，松手惯性步进触发 `MochiSoundCue.Settle`），步进倍率按触点自右向左所在的数位列自动确定（个位 `×1`、十位 `×10`、百位 `×100`、千位 `×1_000`，最高 `×10_000`），并严格限制在 `range` 范围内。

`MochiMotionTicker` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `value` | `Long` | 必填 | 当前整数数值 |
| `modifier` | `Modifier` | `Modifier` | 作用于里程表外层行的修饰符 |
| `onValueChange` | `((Long) -> Unit)?` | `null` | 非空时启用垂直拖动与快甩拨轮调数 |
| `range` | `LongRange` | `0L..999_999L` | 手势拨轮调数允许的数值上下界 |
| `maxBlur` | `Dp` | `MochiMotionTickerDefaults.MaxBlur` | 高速翻滚时的峰值纵向运动模糊半径（Android 12+） |
| `color` | `Color` | `Color.Unspecified` | 数字与符号颜色；未指定时依次取 `style.color` 与 `LocalContentColor.current` |
| `style` | `TextStyle` | `LocalTextStyle.current` | 排版样式（内部自动合并 `fontFeatureSettings = "tnum"`） |
| `format` | `(Long) -> String` | `{ it.toString() }` | 将 `value` 格式化为展示字符串的函数 |

`MochiMotionTickerDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxBlur` | `8.dp` | 数字高速翻滚时的默认峰值纵向快门模糊半径 |

## 渐进式图片模糊显影（`MochiProgressiveImage`）

`MochiProgressiveImage` 在原图加载期间展示一次性 CPU 预模糊的极小缩略图，待完整位图就绪后从散焦微放大平滑收敛至清晰画面：

```kotlin
val tinyThumb = remember(previewBitmap) {
    previewBitmap?.createMochiBlurThumbnail(maxDimension = 36)
}

MochiProgressiveImage(
    image = loadedBitmap,
    thumbnail = tinyThumb,
    shape = MochiRoundedRectangle(20.dp),
    modifier = Modifier
        .fillMaxWidth()
        .height(188.dp),
)
```

- **API 23+ 预烘焙散景缩略图**：`ImageBitmap.createMochiBlurThumbnail(maxDimension = 36)` 将源图长边缩小至不超过 `maxDimension` 像素，并在 CPU 上执行三遍对称盒式模糊（总像素 `< 1300`），在 Android 6.0+（API 23+）全版本生成一致的柔和彩色散景占位图，等待加载期间零逐帧 GPU 模糊开销。
- **散焦落定与稳态零离屏层**：当 `image` 从 `null`（或前一张位图）切换为就绪位图时，在 `420ms`（`MochiProgressiveImageDefaults.DurationMillis`）内从 `1.035×` 缩放与 `maxBlur`（`18.dp`）收敛至 `1.0×` 与 `0.dp`，落定后自动释放全部离屏模糊图层。首次挂载时若 `image` 已非空且 `skipIfCached = true`（或开启 `LocalMochiReduceMotion`），直接呈现清晰原图。

`MochiProgressiveImage` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `image` | `ImageBitmap?` | 必填 | 目标高清位图；加载等待期间传 `null` |
| `modifier` | `Modifier` | `Modifier` | 作用于裁剪图片容器的修饰符 |
| `thumbnail` | `ImageBitmap?` | `null` | 极小尺寸缩略图，在 CPU 上一次性烘焙为加载态模糊底图 |
| `contentDescription` | `String?` | `null` | 无障碍内容描述 |
| `contentScale` | `ContentScale` | `ContentScale.Crop` | 同时应用于 `thumbnail` 与 `image` 的缩放裁剪策略 |
| `shape` | `Shape` | `MochiRoundedRectangle(20.dp)` | 容器裁剪与占位底色形状 |
| `maxBlur` | `Dp` | `MochiProgressiveImageDefaults.MaxBlur` | 原图开始显影时的初始高斯模糊半径（Android 12+） |
| `skipIfCached` | `Boolean` | `true` | 首次挂载时若 `image` 已非空，是否跳过显影动画直接显示清晰原图 |
| `placeholderColor` | `Color` | `MochiTheme.colorScheme.surfaceContainerHighest` | `thumbnail` 为 `null` 时显示的兜底占位底色 |
| `revealOverride` | `(() -> Float)?` | `null` | 可选的外部显影进度覆盖回调（`0f..1f`），用于手势检视或帧采样测试 |

`ImageBitmap.createMochiBlurThumbnail` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `maxDimension` | `Int` | `36` | 预模糊缩略图的长边最大像素尺寸（内部下限 `8`） |

`MochiProgressiveImageDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxBlur` | `18.dp` | 原图刚到达时的默认最大初始高斯模糊半径 |
| `DurationMillis` | `420` | 默认显影过渡时长（毫秒） |

## 双向景深门户（`MochiBlurPortal`）

`MochiBlurPortal` 沿前后光学景深轴切换任意状态，支持连续模糊缩放与水平右滑跟手回退预览：

```kotlin
MochiBlurPortal(
    targetState = step,
    forward = forward,
    containerColor = MochiTheme.colorScheme.surfaceContainerLow,
    swipeBackEnabled = step > 0,
    previousState = (step - 1).takeIf { it >= 0 },
    onSwipeBack = {
        forward = false
        step -= 1
    },
) { currentStep ->
    StepCard(currentStep)
}
```

- **双向景深轨迹**：`forward = true` 时，旧内容向远处缩小至 `FarScale`（`0.92f`）并模糊至 `maxBlur`（`14.dp`）淡出，新内容从近处 `NearScale`（`1.06f`）与 `maxBlur` 收束至 `1.0f` 清晰画面；`forward = false` 时镜像演进（旧层向 `NearScale` 散焦退场、新层自 `FarScale` 浮现）。多层交叉重叠期间自动铺绘 `containerColor` 防止半透明叠帧透底，停稳后移除临时图层。
- **右滑跟手回退预览**：当 `swipeBackEnabled = true` 且提供了非空 `previousState` 与 `onSwipeBack` 时，向右水平拖动按容器宽度 1:1 同步驱动当前层退向 `NearScale`、上一状态层自 `FarScale` 清晰浮现；松手位移超过 `42%` 宽度或横向释放速度超过 `1.1×` 宽度/秒时触发 `onSwipeBack()`，否则通过 `MochiMotionTokens.Control` 弹回当前层。

`MochiBlurPortal` 参数：

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `targetState` | `T` | 必填 | 门户当前展示的目标状态 |
| `modifier` | `Modifier` | `Modifier` | 作用于门户容器的修饰符 |
| `forward` | `Boolean` | `true` | 景深演进方向（`true` 为向前深入，`false` 为向后返回） |
| `maxBlur` | `Dp` | `MochiBlurPortalDefaults.MaxBlur` | 完全隐去端的峰值高斯模糊半径（Android 12+） |
| `containerColor` | `Color` | `MochiDefaults.groupedBackground()` | 多状态交叉过渡期间绘制的不透明衬底色 |
| `spec` | `FiniteAnimationSpec<Float>` | `MochiMotionTokens.Page` | 驱动缩放、模糊与不透明度进度的弹簧规格 |
| `swipeBackEnabled` | `Boolean` | `false` | 是否允许水平右滑跟手预览并回退至 `previousState` |
| `previousState` | `T?` | `null` | 右滑回退手势期间预览的上一状态 |
| `onSwipeBack` | `(() -> Unit)?` | `null` | 右滑松手达到回退阈值时执行的回调 |
| `contentAlignment` | `Alignment` | `Alignment.Center` | 子状态层在门户容器内的对齐方式 |
| `content` | `@Composable (T) -> Unit` | 必填 | 给定状态的内容渲染插槽 |

`MochiBlurPortalDefaults` 常量：

| 名称 | 值 | 说明 |
|---|---|---|
| `MaxBlur` | `14.dp` | 隐去端的默认峰值高斯模糊半径 |
| `FarScale` | `0.92f` | 远景退后缩放比例 |
| `NearScale` | `1.06f` | 近景散焦缩放比例 |

## 滚动联动显隐（`mochiBlurReveal`）

折叠大标题与顶栏小标题等与滚动位移绑定的元素使用 `mochiBlurReveal` 按连续进度 `0f..1f` 驱动透明度、模糊和纵向偏移，手势停在半途时画面同步停在对应进度：

```kotlin
// 推荐：Modifier 版本在内部缓存模糊纹理，滚动平移时不重复计算模糊
Text(
    text = title,
    modifier = Modifier.mochiBlurReveal(
        visible = { collapseProgress() },
        blur = 4.dp,
        rise = 6.dp,
    ),
)

// 需叠加缩放等额外变换时，将变换放在外层 graphicsLayer
Box(
    Modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .mochiBlurReveal(visible = { progress }),
)
```

`visible` 在摆放与绘制阶段读取，不会触发重组。另提供 `GraphicsLayerScope.mochiBlurReveal(visible, blur = 4.dp, rise = 0.dp)` 重载供合并写入已有 `graphicsLayer` 块，但该重载直接将 `RenderEffect` 挂在当前层上，图层每帧平移或缩放时会重新计算模糊；常规场景优先使用 `Modifier.mochiBlurReveal`。

## 字体交叉替换与减弱动态效果

### 局部字体交叉替换（`LocalMochiFontCrossfade`）

```kotlin
CompositionLocalProvider(LocalMochiFontCrossfade provides true) {
    OnboardingPreviewCard()
}
```

将 `ui.feice.mochi.basic.LocalMochiFontCrossfade` 设为 `true` 后，子树内的 Mochi `Text` 在字族、字重、字号等排版属性（不含颜色）变化时自动在原位执行模糊替换，而颜色变化仍走常规配色插值。该开关默认为 `false`，避免整页大量文本同时创建离屏模糊图层；仅包含少量预览文本的区域（如引导页切换主题字体）适合局部开启，整屏换装请使用 [`MochiThemeRevealState.crossfade`](effects.md#主题揭开)。

### 减弱动态效果（`LocalMochiReduceMotion`）

`LocalMochiReduceMotion`（`Boolean?`，默认为 `null`）默认跟随系统动画开关（`ANIMATOR_DURATION_SCALE == 0f`）；也可在应用根部提供 `CompositionLocalProvider(LocalMochiReduceMotion provides true)` 显式开启。启用后，所有内容变换组件以及下拉菜单、弹出层的弹性动画都会跳过过渡直接展示目标态。自定义动画可通过 `ui.feice.mochi.anim.mochiReduceMotion()` 读取当前状态。

## 模糊性能与弹簧预设

### 缓存与降采样模糊（`mochiBlur`）

库内内容变换统一通过 `Modifier.mochiBlur` 执行模糊（Android 12+ 生效，更低系统自动跳过模糊仅保留透明度、缩放与位移；模糊半径为 `0` 时不分配任何离屏图层）：

```kotlin
val overflow = mochiGlassOverflow()

Box(
    Modifier
        .graphicsLayer {
            mochiBlurAlpha(alpha = currentAlpha, blur = currentRadius)
            scaleX = currentScale
            scaleY = currentScale
        }
        .mochiBlur(overflow = overflow) { currentRadius },
)
```

- **自适应降采样**：大半径模糊自动将内容缩小至 `1/2`、`1/4` 或 `1/8` 分辨率，扣除双线性放大带来的插值柔化后以等效小半径执行高斯模糊再放大回原尺寸（整体误差小于 `5%`，像素填充量减少 `4–64` 倍）；接近清晰的小半径恢复全分辨率以保证收尾锐利。
- **分档纹理缓存与连续模式**：默认 `continuous = false` 将半径按 `1.5×` 比例分档，一次完整过渡每层仅重算约 `8` 次模糊；在自适应降采样倍数 `k > 1` 的较大半径区间，模糊结果会存入带 `3σ` 外溢边距的 `outer`（`CompositingStrategy.Offscreen`）离屏缓存层，使档位不变时的平移、缩放与淡化仅合成缓存纹理，而在接近清晰的小半径区间（`k == 1`）则直接跳过分配 `outer` 缓存层以省去一次离屏渲染目标切换。整页推入推出等大面积模糊可传 `continuous = true` 逐帧连续改变半径并同样省去 `outer` 缓存层。`MochiTheme` 启动时会在后台线程预热各档模糊着色器，避免首次过渡编译掉帧。
- **零额外离屏透明度（`mochiBlurAlpha`）**：在外层 `graphicsLayer` 中调用 `mochiBlurAlpha(alpha, blur, continuous)`，模糊激活期间自动切换为 `CompositingStrategy.ModulateAlpha`，将不透明度直接乘在已缓存的单张模糊纹理上，省去手机 GPU 上高昂的整层透明度离屏开销。
- **外溢边距与裁切顺序**：包裹带外投影的液态玻璃时传入 `overflow = mochiGlassOverflow()`（或在 `MochiBlurTransition` 中设置 `overflow = mochiGlassOverflow()`），使离屏层额外录制外部阴影范围而不将其裁成直角。需要将模糊软边一并裁掉时把 `clip` 放在 `mochiBlur` 外侧；需要保留模糊软边时放在内侧。

### 轴向各向异性模糊（`mochiAxisBlur`）

当水平与垂直方向的模糊半径需要独立变化（例如 `mochiVelocityBlur` 的单轴滚动运动模糊或 `MochiMotionTicker` 的滚筒纵向快门模糊）时，使用 `Modifier.mochiAxisBlur`：

```kotlin
Box(
    Modifier.mochiAxisBlur(
        overflow = 0.dp,
        radiusX = { horizontalBlurDp },
        radiusY = { verticalBlurDp },
    ),
)
```

- **分轴独立降采样**：在 Android 12+（`API 31+`）且开启 `MochiGraphics.blur` 时，水平与垂直轴各自独立按高斯 sigma 选择 `1×`、`2×`（`sigma >= 3.0`）或 `4×`（`sigma >= 6.5`）降采样并扣除该轴双线性放大柔化量，量化半径不变时跨帧复用同一个 `BlurEffect`（`TileMode.Decal`）。
- **静止态零离屏层**：当两个轴的缩放后模糊半径均低于 `0.75px`（或运行于 Android 12 以下 / 关闭 `MochiGraphics.blur`）时，`mochiAxisBlur` 立即释放 `GraphicsLayer` 并直接绘制原内容。

| 参数 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `overflow` | `Dp` | `0.dp` | 模糊前在布局边界四周额外录制的外溢留白 |
| `radiusX` | `() -> Dp` | `{ 0.dp }` | 绘制阶段读取的水平方向高斯模糊半径 |
| `radiusY` | `() -> Dp` | `{ 0.dp }` | 绘制阶段读取的垂直方向高斯模糊半径 |

### `MochiSprings` 弹簧预设

`ui.feice.mochi.anim.MochiSprings` 与 `mochiSpring(durationMillis, bounce, visibilityThreshold)` 采用「周期时长 + 回弹量」定义弹簧（刚度 $k = (2\pi / \text{duration})^2$；当 $\text{bounce} \ge 0$ 时阻尼比 $\zeta = 1 - \text{bounce}$，当 $\text{bounce} < 0$ 时 $\zeta = 1 / (1 + \text{bounce})$）：

| 预设函数 | 基础回弹量（`bounce`） | 默认时长（`durationMillis`） | 特性说明 |
|---|---|---|---|
| `MochiSprings.smooth` | `0.0` | `500` | 临界阻尼，平滑落定无过冲 |
| `MochiSprings.crisp` | `0.1` | `300` | 短促收敛，带极轻微回弹 |
| `MochiSprings.snappy` | `0.15` | `500` | 干脆利落；内容变换（模糊替换、计数器退场、图标变形）统一使用 `MochiSprings.snappy(300)` |
| `MochiSprings.bouncy` | `0.3` | `500` | 明显弹性过冲（可通过 `extraBounce` 参数进一步增减回弹量） |
