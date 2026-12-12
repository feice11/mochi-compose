# 使用 Mochi 开发应用：接入规范

本指南面向使用 Mochi 构建 Android 应用的开发者。组件与机制仅在应用存在对应业务场景时按需选用，切勿为了覆盖更多组件而堆砌页面元素；产品需求与清晰的视觉层级始终优先。写界面前请结合 [设计规范](design-principles.md) 阅读；若需修改组件库本身，请参考 [新增组件](adding-components.md)。新建应用或改版界面而还没有设计时，可先按 [草稿模式](draft-mode.md) 出线框草稿，确认后再写代码。

## 1. 页面构图、按钮选型与核心基线

### 构图与留白

- **一屏围绕单一视觉重心**：每个页面确立一处最先吸引视线的核心元素（例如媒体封面与中心播放键、核心大字号读数、实时交互舞台或当前主任务），其余辅助信息退居 `subhead` / `footnote` 字阶与 `onSurfaceVariant` 次要色，避免整屏铺满权重相同的卡片与按钮。
- **拉开主次尺寸梯度**：利用字阶跨度（`displaySmall` / `headlineMedium` → `titleMedium` → `body` → `footnote`）与控件尺寸对比（`64dp / 72dp` `MochiHeroIconButton` 或 `56dp` `MochiFloatingActionButton` → `48dp` 常规按钮 → `36dp` `IconSizeSmall` 紧凑辅助控件）建立清晰主次，而不是把所有控件压成同一高度。
- **用大间距分隔区块，鼓励无卡片版面**：区块之间优先使用 `MochiDefaults.SectionSpacing`（`28.dp`）或 `MochiDefaults.StageSpacing`（`36.dp`）的留白，直接在 `MochiDefaults.groupedBackground()` 画布上对齐 `MochiDefaults.PageHorizontalPadding`（`16.dp`）左右边距自然呼吸。头图、核心数据读数、主操作控制区、空状态、媒体播放、遥控面板、计时/拨号等沉浸式或工具型区块，直接用 `Column`、`Row`、`Box` 排布在页面背景上更通透；仅在归拢设置选项、键值属性或同构条目列表时使用 `MochiListSection` / `MochiListCard`。
- **正文卡片最多一层**：卡片内部通过留白、`0.5dp` 细分隔线（`mochiListDivider`）与字阶区分层次，不在卡片内再套子卡片、圆角底框或成串胶囊底板。
- **信息密度宁低勿高**：列表行默认保持干净的单行 `title`（简短状态或数量放入行尾 `value`），仅在标题本身无法传达关键限制或动态上下文时才传入 `subtitle`；`MochiListRow` 的 `leadingStyle` 默认即为单色 `MochiListLeadingStyle.Symbol`，仅系统级顶层目录显式搭配 `MochiListIconTile` 与 `MochiListLeadingStyle.Tile`。

### 按钮选型

- **单一主操作用大圆纯图标按钮**：当页面围绕单个高频核心动作展开（如播放/暂停、开始录音、快门拍照、投屏/连接开关）时，优先使用 `MochiHeroIconButton`（默认 `64.dp` `IconSizeLarge`、实心 `Filled`，全屏舞台可传 `IconSizeHero` `72.dp`，配 `IconGlyphLarge` / `IconGlyphHero` 与 `contentDescription`）作为视觉重心；浮在滚动内容右下角的主操作使用 `MochiFloatingActionButton`（默认 `56.dp`，置于 `MochiToolbarScaffold` 中实时折射背景），两侧辅助动作可配 `48.dp` / `36.dp` `MochiIconButton` 形成主次梯度。
- **通用图形语义直接用纯图标**：播放、暂停、上/下一曲、关闭、添加、发送、分享、刷新、收藏、删除等图标含义明确时，直接使用纯图标按钮（正文 `MochiIconButton`、顶栏 `MochiBarIconButton`），无需写成「图标 + 文字」。
- **文字按钮保持纯文字**：需要靠文字表达具体动作（如「保存音轨」「导出日志」「重试」）时，使用纯文字 `MochiButton`，默认不叠放前缀图标。
- **主按钮不必总是通栏**：正文与空状态中的单个动作按钮默认包裹内容自然宽度（居中或起始对齐）；`Modifier.fillMaxWidth()` 留给底部固定提交区或与上方通栏输入框等宽对齐的表单提交按钮。
- **仅在语义成对时使用按钮组**：`MochiButtonGroup` 用于调节同一对象的成对或同组关联操作（如步进减/加、撤回/重做、字形样式），按下时通过融球连接并按语义设置 `MochiButtonDefaults.behavior(fuseGroup = ...)`。独立的单个按钮单独摆放；主次异构的两个操作按各自自然尺寸排布，不必拼成「左 `Tonal` + 右 `Filled` 各占 `weight(1f)`」的等宽双胶囊。顶栏同一侧相邻的两个及以上图标操作放入 `MochiBarGroup`（弹出菜单项用 `MochiBarGroupDropdownItem`），单个操作直接使用 `MochiBarIconButton` 或 `MochiBarIconDropdown`。

### 核心工程基线

| 场景 | 推荐接法与核心 API | 常见偏差 |
|---|---|---|
| 应用根部与系统栏 | 在 `Activity.onCreate` 的 `super.onCreate` 之前调用 `mochiEnableEdgeToEdge()`；根部集中挂载一次 `MochiTheme`（配置配色、`LocalMochiControlPalette`、`LocalMochiLiquidThumbs`、`MochiMaterials`、`hapticSpec` 与 `soundSpec`；最外层 `MochiTheme` 自动托管状态栏与导航栏图标深浅，并在 Android 8.0+ 广色域屏幕上请求广色域窗口）、`ProvideMochiOverscroll` 与 `rememberMochiNavigator` + `MochiNavHost` | 在每个页面重复设置 `isAppearanceLightStatusBars`；把导航宿主放在 `MochiTheme` 之外；在骨架外叠加重复的安全区内边距 |
| 顶栏标题形态选择 | 正文含「配色」「通用」等卡片外分组小标题时，使用 `MochiCompactTitleScaffold` / `MochiLazyCompactTitleScaffold`（已有滚动容器时配合 `MochiTitleBar`），保留分组小标题，省略独立正文大标题；无此类分组小标题的目录页或主舞台页可使用 `MochiLargeTitleScaffold` / `MochiLazyLargeTitleScaffold`（初始展开，上滑折叠进顶栏，回顶重新展开；卡片内部标题不影响判断） | 在紧凑顶栏页顶部额外留空白占位；把说明段落或卡片有无当成判断条件；在外层再套一层竖向滚动容器 |
| 底部多标签导航 | 根路由使用 `MochiTabScaffold`：自动保留各标签状态与滚动位置、再次点击当前标签平滑回顶、通过 `LocalMochiBottomBarInset` 让正文避开底栏、推入子页时自动收起；代码切页调用 `rememberMochiTabScaffoldState().select(index)`。自定义外壳才直接使用 `MochiTabBar` + `mochiHideWhenCovered()` | 手写 `when (tab)` 切换子树丢失滚动位置；在列表末尾硬编码 `Spacer(112.dp)` |
| 长页面（超出一屏） | 使用 `MochiLazyLargeTitleScaffold` / `MochiLazyCompactTitleScaffold` 或 `LazyColumn` + `MochiTitleBar`；每个普通区块或分组作为一项，行数较多的分组用 `mochiListSection(key, header, footer)`（每行独立回收，外观仍是一张连续圆角卡片）；项内可修改状态用 `rememberSaveable`；页内局部滚动区域挂 `mochiContainedScroll`，自定义滚动容器传 `MochiScrollDefaults.flingBehavior()` | 长页面用 `Column` + `verticalScroll` 引发主线程掉帧；每行单套一张 `MochiListCard`；把分组小标题拆成独立列表项导致间距变成 `38dp` |
| 侧推与来源卡片展开 | 层级进入调用 `nav.push(route)` 并为前后两页顶栏控件配置稳定的语义 `navId`；从卡片展开整页时在整张卡片挂 `mochiNavSource(key, cornerRadius, color)`（`color` 取卡片底色如 `MochiDefaults.groupedContainer()`）并调用 `nav.push(route, from = key)`，卡片配 `mochiPressDeform()` + `mochiPressGlow()` + `clickable(..., indication = null)`；返回按钮用 `MochiBackButton` | 所有路由都传 `from`；传入高饱和度封面色闪出整屏色块；使用默认 `clickable` 露出灰色水波纹；调用已废弃的 `mochiSharedElement` |
| 多页底部面板 | 创建独立 `MochiNavigator` 同时传给 `MochiSheet` 与内部 `MochiNavHost`（先退面板子页再关面板）；内部 `MochiNavHost` 省略 `corners` 参数以自动继承面板转场圆角（全屏高度时顶部圆角、底部直角），顶栏配合 `MochiSheetHeader` | 传 `MochiScreenCorners.None` 丢失侧推圆角；在内部 `MochiNavHost` 外追加底部安全区内边距截短转场图层 |
| 内容变换与单动画归属 | 文字替换用 `MochiBlurText`，图标切换用 `MochiMorphIcon` 或 `MochiBlurCrossfade`，显隐切换用 `MochiBlurVisibility`，离散计数变化用 `MochiCounterText`；`MochiListCard` / `MochiListSection` 默认内置 `mochiAnimateHeight`，子项已有逐帧高度动画（如 `MochiBlurVisibility`）时传 `animateHeight = false` | 对滑块拖动等逐帧实时读数套用计数器追赶动画；叠加两层高度动画导致外框滞后 |
| 无障碍、触感与降级 | 使用 `MochiTheme.textStyles`、保持至少 `44dp` 点击热区、为纯图标控件补充 `contentDescription`、传入真实的 `enabled = false`；复用组件内置感官反馈（自定义手势读 `MochiTheme.feedback` / `MochiTheme.haptic`，并在 `AndroidManifest.xml` 声明 `VIBRATE` 权限）；保留系统减弱动画与低版本 API 视觉自动回退 | 仅把颜色调灰而未禁用点击；因低版本玻璃回退为纯色而隐藏业务功能 |

### 主题接入：在根部接一次，页面里不写主题分支

在 Android 8.0（API 26）及以上的广色域屏幕上，最外层 `MochiTheme` 默认将窗口色彩模式设为广色域（`COLOR_MODE_WIDE_COLOR_GAMUT`），完整保留 Display P3 色彩内容，同时不影响既有 sRGB 颜色外观。若需在首帧绘制前即声明广色域，可在 `AndroidManifest.xml` 的对应 `<activity>` 上配置 `android:colorMode="wideColorGamut"`。全局触觉与合成界面音效规格同样在根部通过 `MochiTheme(hapticSpec = ..., soundSpec = ...)` 配置，并通过 `MochiTheme.feedback`（`MochiFeedback`）同帧派发（详见 [触感反馈](haptics.md)）；在 `AndroidManifest.xml` 中声明 `android.permission.VIBRATE` 权限即可解锁后台线性马达硬件通道。

Mochi 组件通过 `MochiTheme` 读取颜色、字阶、形状、控件配色、材质、触觉规格与音效规格。在应用根部集中配置一次主题即可让全部页面自动适配不同外观与材质开关，业务页面中无需编写 `if (nothing)`、`if (ios)` 或 `if (glass)` 等条件分支：

```kotlin
@Composable
fun AppTheme(
    controller: ThemeController,
    style: AppStyle,
    dark: Boolean,
    glass: Boolean,
    barStyle: MochiTopBarStyle,
    highContrast: Boolean = false,
    hapticSpec: MochiHapticSpec = if (style == AppStyle.Nothing) nothingHapticSpec() else MochiHapticSpec.Default,
    soundSpec: MochiSoundSpec = MochiSoundSpec.Default,
    content: @Composable () -> Unit,
) {
    // 1. 配色与字阶：每套外观各对应一份配置；运行时在同一个调用点切换参数，不替换界面树
    val colors = when (style) {
        AppStyle.Mochi -> controller.colorScheme(dark)
        AppStyle.Ios -> iosColorScheme(dark, highContrast)
        AppStyle.Nothing -> nothingColorScheme(dark)
    }
    // 2. 控件配色：开关圆钮、列表箭头、Nothing 标签栏红色选中态等外观差异集中在此
    val palette = when (style) {
        AppStyle.Mochi -> null
        AppStyle.Ios -> iosControlPalette(dark, highContrast)
        AppStyle.Nothing -> nothingControlPalette(dark)
    }
    // 3. 材质：液态玻璃与顶栏滚动边缘样式彼此独立，与配色解耦，任何外观都可开启
    val edge = MochiScrollEdge.of(barStyle)
    val materials = if (glass) {
        mochiGlassMaterials(MochiGlass(), scrollEdge = edge)
    } else {
        MochiMaterials(scrollEdge = edge)
    }
    CompositionLocalProvider(
        LocalMochiControlPalette provides palette,
        LocalMochiLiquidThumbs provides (style == AppStyle.Ios && !highContrast),
    ) {
        MochiTheme(
            colors = animateMochiColorScheme(colors),
            textStyles = defaultTextStyles(),
            materials = materials,
            hapticSpec = hapticSpec,
            soundSpec = soundSpec,
            content = content,
        )
    }
}
```

- 应用只使用一种外观时，直接调用 `MochiTheme(controller = ...)`、`MochiNothingTheme(materials = ...)` 或 `MochiIosTheme(glass = ..., blur = ...)`（`mochi-ios` 也提供 `iosMaterials(glass, blur)` 供任意主题传入 `materials`）。外观差异收敛到 `MochiControlPalette`，无需向 `MochiTabBar`、`MochiSwitch` 或列表组件逐个手传 `colors`。
- `MochiMaterials` 作用于浮在内容上方的栏、下拉菜单、底部面板、对话框及栏内控件（`MochiGlass` 光学参数随控件尺寸自动调整，无需逐项调参：`MochiGlassStyle.Regular` 用于栏、面板与栏内控件，`mochiGlassMaterials` 默认将菜单与对话框设为更厚实的 `MochiGlassStyle.Thick`，也可选 `Frosted` 或设置 `tint`；会融合或长出收回的自定义玻璃组合放入 `MochiGlassGroup`）。正文卡片始终保持实色；正文按钮要玻璃时指定 `MochiButtonStyle.ProminentGlass` / `Glass`（未启用控件玻璃时自动回退为 `Filled` / `Tonal`），要纯色时使用 `Filled` / `Tonal` / `Outlined` / `Text`。局部子树需关闭玻璃时包裹 `MochiMaterialsScope(MochiMaterials()) { ... }`。
- 实时液态玻璃会增加 GPU 与电量开销，建议作为用户主动开启的选项，开启前通过带警示图标的 `MochiDialog` 说明功耗影响，关闭时立即生效。切换外观、深浅模式或材质时可配合 [主题揭开](effects.md#主题揭开)（`MochiThemeRevealHost`，揭开期间向 `animateMochiColorScheme` 传 `animate = !revealState.isRevealing`）平滑过渡。

### 主题与几何

颜色、字阶与形状取自 `MochiTheme.colorScheme`、`MochiTheme.textStyles`、`MochiTheme.shapes` 与 `MochiDefaults`。圆角使用 G2 连续曲率圆角（`MochiRoundedRectangle`）与胶囊（`MochiCapsule`）；正圆可使用 `CircleShape`。外层容器与内嵌元素的圆角半径通过 `MochiConcentric`（或 `MochiConcentricContainer`）保持同心。不要将示例应用用于展示组件的网格目录照搬为业务应用首页。

- 字阶从 `MochiTheme.textStyles`（`largeTitle`、`displaySmall`、`headlineMedium`、`headlineSmall`、`titleLarge`、`navTitle`、`body`、`subhead`、`footnote`、`labelSmall` 等）配合 `.emphasized()` 或 `.prominent()` 取用，避免零散调用 `.copy(fontSize = ..., lineHeight = ...)` 破坏字阶比例与行内居中（等宽数字可追加 `fontFeatureSettings = "tnum"`）。
- 页面正文、分隔线与通栏横向 `LazyRow` 的 `contentPadding` 对齐 `16.dp` 页面基准线（`MochiListDefaults.RowPadding`，与顶栏按钮外边距 `MochiButtonDefaults.BarHorizontalPadding` 共线），不在同一页面混用多套左右边距。

### 场景 → 组件对照（基线与专项分层）

遇到已有标准交互语义的控件（如开关行、选择芯片、密码框、弹出菜单）时，直接选用下表中的现成组件以保留完整的按压形变、拖出取消与无障碍行为；而页面的整体构图、头图、大号读数与主操作舞台，鼓励用 `Column`、`Row`、`Box` 在页面画布上自由留白编排。

#### 第一层：常规界面高频组件（基线）

| 业务需求 | 推荐组件与接法 | 常见偏差 |
|---|---|---|
| 界面图标 | 引入 `io.github.feice11:mochi-icons`，调用 `MochiLucideIcon("name")`（完整 Lucide 图标集，含 `Outline` / `Filled` / `Sharp`） | 引入 Material Icons、手写零散 `Path`、使用 emoji 或文字符号（`✓` `✕` `›`）当图标 |
| 设置项与键值列表分组 | `MochiListSection(header, footer)` 或懒加载 `mochiListSection(key, header, footer)`，配合 `MochiListRow`；卡片外独立说明用 `MochiListSectionFooter` | 把一切非列表内容也塞进 `MochiListCard`；在通用卡片里手写裸 `Row` 充当设置行 |
| 行内展开、单选与状态标记 | 原地展开用 `MochiListDisclosure`；多选一用 `MochiListPickerRow`；二元开关用行尾 `MochiSwitch`；未读点放 `titleTrailing`，只读具名状态用 `status` 插槽的 `MochiListStatusChip` | 点击带右箭头的行原地切换开关；把状态标签当成可点击按钮 |
| 横向选项与筛选条件 | 2～5 个短选项用 `MochiSegmentedControl`；筛选标签或多选用 `MochiChipGroup` + `MochiChip`（多选传 `showCheck = true`）；可点击移除的条件用 `MochiRemovableChip` | 改小 `MochiButton` 高度冒充芯片；在按钮文案末尾手写「×」 |
| 下拉菜单、弹出提示与确认 | 菜单用 `MochiDropdown` / `MochiIconDropdown`（顶栏单个「⋯」用 `44dp` 正圆 `MochiBarIconDropdown`）；提示条在跨路由层级持有 `rememberMochiToastState()` + `MochiToastHost`；不可逆操作先经 `MochiDialog` 或 `MochiConfirmationDialog` 确认 | 用只含一项的 `MochiBarGroup`（会画成椭圆）；每次弹提示重建 Host；单次点击直接执行破坏性删除 |
| 文本与密钥输入 | `MochiTextField`（密码与 API Key 传 `secure = true` 内置显隐切换）与 `MochiSearchBar` | 在密码框外另摆一颗「显示 / 隐藏」按钮 |
| 空状态与加载占位 | 空列表用 `MochiEmptyState`（可直接排在页面背景上）；转场期间重负载延后至 `rememberMochiNavSettled()`，用 `MochiSkeleton` 占位 | 用一行塞在卡片里的普通文字代替空状态 |
| 同一分组内的多条参数滑块 | `MochiListSliderRow(value, onValueChange, title = ..., valueText = ..., supportingText = ...)` | 用 `Column` 手拼「标题 + 滑块 + 说明」破坏分隔线与留白 |
| 横向滚动渐隐与图标圆角 | 通栏 `LazyRow` / `horizontalScroll` 挂 `Modifier.mochiScrollFadeMask(state, extent = 16.dp, vertical = false)` 并设 `16.dp` 水平 `contentPadding`；应用图标裁切用 `clip(MochiRoundedRectangle(size * 0.2237f))`（Adaptive Icon 前景放大约 `1.4x` 裁去外圈安全留白） | 横向滚动两端硬裁切；在同一 `clip(MochiRoundedRectangle)` 节点上直接叠 `mochiBorder` |

#### 第二层：专项领域组件（仅在业务确有对应功能时按需选用）

以下组件服务于特定垂直场景。应用不包含该功能时直接忽略，不要为了用上组件而增添无关交互：

| 专项场景 | 按需选用的组件 | 注意事项 |
|---|---|---|
| 应用内打开网页或含 `WebView` 页面 | 优先用 `MochiBrowserSheet` + `ProvideMochiBrowserUriHandler`（已自动将 `WebView` 隔离在玻璃取样源之外，记得声明 `INTERNET` 权限）；自定义 `WebView` 页面须将 `WebView` 置于 `mochiBackdropSource` 之外并设 `MochiNavHost(windowGlass = false)` | 切勿将裸 `WebView` 放进玻璃取样源，否则会在部分 Vulkan 设备上触发渲染线程崩溃 |
| 数字 PIN 密码与电话拨号盘 | 锁屏/PIN 验证用 `MochiPasscodePad`（配合 `rememberMochiPasscodeState`，错误调 `reject()`）；纯拨号键盘用 `MochiKeypad` | 直接排布在页面或面板画布上即可，无需外套卡片 |
| 聊天/评论输入坞与系统分享面板 | 多行输入与附件条用 `MochiComposerBar` + `MochiComposerReplyBanner`；分享与活动流用 `MochiShareSheet` | 普通表单输入用 `MochiTextField` 即可，不必接入输入坞 |
| 长按上下文预览、气泡编辑条 | 长按富预览菜单用 `MochiContextMenu`（可选配 `MochiReactionBar`、`MochiWebPreviewCard`）；文本选区与气泡横向动作条用 `ProvideMochiTextToolbar` / `Modifier.mochiEditMenu` | 简单操作菜单优先用轻量的 `MochiDropdown` |
| 数据图表与波浪进度 | 统计图表用 `ui.feice.mochi.chart` 的 `MochiBarChart`、`MochiLineChart`、`MochiSectorChart`；富表现力任务活跃进度用 `MochiWavyProgressBar` / `MochiWavyProgressRing` | 常规加载优先用标准 `MochiProgressBar` / `MochiProgressRing` / `MochiActivityIndicator` |
| 折叠通知堆叠、景深卡组、顶部横幅与胶囊 HUD | 通知折叠堆叠与三维滑卡组用 `MochiCardStack`、`MochiDepthStack`（[卡片堆叠](../components/card-stack.md)）；跨页面毛玻璃顶部横幅与灵动胶囊状态条用 `MochiNotificationHost`、`MochiCapsuleHudHost`（[提示条与 HUD](../components/toast.md)） | 普通轻量反馈优先用 `MochiToastHost` |
| 通讯录字母索引、外观缩略图选择 | 右侧 A–Z 快速定位用 `MochiIndexBar`（贴齐 `Alignment.CenterEnd`，正文右侧预留 `MochiIndexBarDefaults.Width`）；主题外观预览框用 `MochiSelectFrame` + `MochiMiniature` + `MochiSelectionCheck` | 常规列表无需添加字母索引条 |
| 弹性视差头图、快速拖动滚动条、速度模糊与符号动效 | 详情页顶部下拉放大封面用 `MochiStretchyHeader`，超长列表快速定位滚动条用 `mochiScrollIndicator`，视口边缘过渡与高速滚动运动模糊用 `mochiScrollTransition`、`mochiVelocityBlur`（[滚动效果](../components/scroll-effects.md)）；离散图标状态反馈用 `Modifier.mochiSymbolEffect`（[符号效果](../components/symbol-effects.md)） | 不对未激活状态的普通装饰图标常驻播放呼吸或旋转循环动效 |
| 聚光检视、图片灯箱与焦点镜头 | `MochiSpotlightStage`、`MochiLightbox` 与 `MochiFocusLens`（[聚光检视、图片灯箱与焦点镜头](../components/spotlight.md)） | 仅用于主体对象抽离检视、双指缩放看图或局部焦点透镜放大 |
| 毛玻璃背景面板与全屏搜索浮层 | `MochiBlurSheet`（[底部面板](../components/sheet.md)）；`MochiSearchOverlay`（[导航栏](../components/navbar.md)） | 常规面板与页内搜索优先使用 `MochiSheet` 与 `MochiSearchBar` |
| 表现力多边形、变形容器与高阶内容变换 | `MochiExpressiveShapes`、`MochiMorphBox` 与 `MochiMorphIndicator`（[表现力形状](../components/shapes.md)）；`MochiMotionTicker`、`MochiBlurRevealText`、`MochiProgressiveImage`、`MochiBlurPortal` 与 `Modifier.mochiAxisBlur`（[内容变换](content-transitions.md)） | 用于多边形徽章与变形加载器、分位滚轮读数、渐进清晰图片与方向模糊传送门；日常文本与计数继续用 `MochiBlurText` 与 `MochiCounterText` |

## 2. 侧推页面的共享顶栏接入

共享顶栏变形是 Mochi 侧推转场的标准行为。顶栏控件的 `navId = null` 默认值供非导航场景使用；多页侧推流程中请为参与转场的顶栏控件指定稳定的 `navId`。

共享顶栏在同一个 `MochiNavHost` 管理的侧推转场链中生效。若应用外层使用第三方导航框架（如 AndroidX Navigation `NavHost`）切换顶层图，Mochi 顶栏不会跨外部框架自动配对变形；请将需要共享顶栏的侧推流程放在同一个 `MochiNavHost` 内，并在架构说明中明确外部主导航的能力边界。

| 机制 | 登记与配对规则 |
|---|---|
| `MochiBackButton` | 自动以保留标识 `"mochi.back"` 登记到当前导航宿主；其他控件不使用 `"mochi.back"` |
| 顶栏控件与 `MochiBarGroup` | 为参与共享的 `MochiBarButton`、`MochiBarIconButton`、`MochiBarIconDropdown` 与 `MochiBarGroup` 传入 `navId`；组内每个参与转场的 `MochiBarGroupItem` 或 `MochiBarGroupDropdownItem` 也各自设置 `navId` |
| 语义化 `navId` | 跨页面语义相同的操作复用同一个 `navId`，同一页面内不同操作保持 `navId` 唯一；不使用随机字符串、界面展示文案或带路由前缀的名称（如 `"list.primary"` 与 `"detail.primary"`）。`MochiBarGroup` 的形状 `navId` 可与组内主操作的内容 `navId` 同名（分属独立命名空间） |
| 图标 `contentKey` | 为图标类顶栏控件传入值稳定的 `contentKey`（如枚举常量或图标名字符串）。同 `navId` 控件的 `contentKey` 相等时原样平移，不同或为 `null` 时模糊交叉淡化 |
| `MochiBarButton` | 无 `contentKey` 参数，内部直接使用 `text` 文案作为内容标识，文案变化时（如「编辑」变为「完成」）自动模糊替换 |
| 几何形状与内容配对 | 容器的几何形状按顶栏左 / 右侧及排列顺序配对变形；按钮内部的内容按 `navId` 配对过渡 |

完整接法可参考 [MochiAppStarter.kt](../../../example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt)：列表页的 `MochiBarGroup` 与详情页的完成按钮（图标按钮或文字胶囊）共用主操作标识 `"starter.primary"`，组内第二个刷新操作使用 `"starter.secondary"`。

### 适用边界与例外场景

- 来源卡片转场（`push(route, from = sourceKey)`）会将整张卡片连同目标页顶栏一起放大展开，期间不把顶栏单独钉在屏幕上方；若该目标页后续还会继续向下一级侧推，其顶栏控件照常配置 `navId`。
- 单页应用或不发生侧推转场的独立顶栏无需虚构多余路由与 `navId`。
- 下拉菜单、提示条、对话框等独立浮层不属于所在页面的共享顶栏；`MochiSheet` 内部的多页导航顶栏归属于面板自身的 `MochiNavHost`。
- 共享顶栏登记（`navId`）与来源容器变形（`mochiNavSource`）分管两类转场，互不替代。`mochiSharedElement` 已废弃且无效果，请使用 `mochiNavSource`（来源转场中同源封面跨页飞行使用 `mochiNavSharedElement`）。

## 3. 复制完整应用骨架

新项目可直接将 [MochiAppStarter.kt](../../../example/src/main/java/ui/feice/mochi/starter/MochiAppStarter.kt) 复制到应用源码中；既可保留包名 `ui.feice.mochi.starter`，也可同步修改包名与 `AndroidManifest.xml` 中的 `Activity` 类名。该文件仅依赖公开的 Mochi API、AndroidX 与标准 Kotlin 协程，不引用 `demo.common` 演示辅助组件。

骨架在一个自包含文件中同时示范了**无卡片留白主舞台**、**克制的分组列表页**与**零卡片详情页**三种页面形态，包含完整的根主题、系统栏同步、三页导航栈（`home`、`list`、`detail`）、`MochiLucideIcon` 图标与状态过渡：

| 场景 | 骨架中的实际接法 |
|---|---|
| 首页：无卡片主操作舞台 + 来源卡片 | 上半部分直接排布在 `groupedBackground` 上：大字号计时读数（单一视觉重心）搭配 `64.dp` 大圆纯图标主按钮 `MochiHeroIconButton`（播放/暂停原位切换）；充足留白下方放置挂载 `mochiNavSource` 的单行入口卡片，点击执行 `nav.push("list", from = "starter.list-card")` 整页展开 |
| 列表页 → 详情页侧推 | 调用不带来源的 `nav.push("detail")` 触发侧推；两页的 `MochiBackButton(history = ::starterTitle)` 与右侧主操作均登记共享顶栏，列表使用简洁的无图标单行 `MochiListRow` |
| 顶栏按钮组 → 单个按钮 | 列表页提供开关切换详情页右上角使用 `MochiBarButton`（文字胶囊）或 `MochiBarIconButton`（圆形图标），与列表页 `MochiBarGroup` 的 `"starter.primary"` 配对变形 |
| 详情页：完全无卡片排版 | 整页不使用任何卡片容器，直接在页面背景上展示大字号访问计数、自然宽度的纯文字 `MochiButton` 以及由 `MochiBlurVisibility` 驱动高度过渡的补充说明 |
| 跨页提示条 | `rememberMochiToastState()` 与 `MochiToastHost` 置于 `MochiNavHost` 外层，详情页点击保存执行 `nav.pop()` 后提示依然完整显示 |

### 依赖与 Activity 配置

按 [README 安装说明](../../../README.zh-CN.md#安装) 配置 Maven Central 仓库与依赖，将 `<版本>` 替换为最新发布版本号。组件库基于 `compileSdk = 36`、`minSdk = 23`、Kotlin `2.3.0`（启用 Compose Compiler Gradle 插件）与 Java `17` 构建。

```kotlin
dependencies {
    implementation("io.github.feice11:mochi-compose:<版本>")
    implementation("io.github.feice11:mochi-icons:<版本>") // 与 mochi-compose 保持相同版本
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
}
```

在 `AndroidManifest.xml` 中注册 `MochiAppStarterActivity`（接入已有项目时请替换原有启动入口，保持单一 `LAUNCHER` `Activity`）：

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application
        android:label="Mochi Starter"
        android:theme="@android:style/Theme.Material.Light.NoActionBar"
        android:enableOnBackInvokedCallback="true">
        <activity
            android:name="ui.feice.mochi.starter.MochiAppStarterActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

在 `Activity.onCreate` 中，在 `super.onCreate(savedInstanceState)` 之前调用 `mochiEnableEdgeToEdge()`（替代默认的 `enableEdgeToEdge()`）：它会将状态栏与导航栏设为完全透明，并在 Android 10+ 关闭系统强制对比度遮罩，避免导航栏或软键盘背后出现半透明灰条。Mochi 的各类 Scaffold 已自行处理状态栏、导航栏与软键盘安全区，无需在页面外层重复添加安全区内边距。若在已有 `Activity` 的 `setContent` 中直接调用 `MochiAppStarter()`，整棵界面树只保留最外层一套 `MochiTheme`。

## 4. 新页面的实现顺序

1. **先定视觉重心与版面呼吸感**：明确每一页唯一的视觉焦点（大圆主操作、核心读数、媒体舞台或任务列表），区分直接排在 `groupedBackground` 上的无卡片区块与单层分组卡片，并确定转场关系（来源卡片变形 `mochiNavSource`、同级标签 `MochiTabScaffold`、层级侧推 `push`、模态浮层 `MochiSheet` / `MochiDialog`）。
2. **接通根部主题与共享顶栏**：在根部接好 `MochiTheme`、`ProvideMochiOverscroll` 与 `MochiNavHost`，为侧推链配置语义 `navId` 与图标 `contentKey`，先跑通返回手势与顶栏变形。
3. **按语义选用按钮与控件**：主操作与通用图标动作优先选用合适尺寸的 `MochiIconButton`，需要文字表意的操作选用纯文字 `MochiButton`，设置与键值集合选用单行 `MochiListRow`，确保每项文字、数值与高度变化只有一个动画所有者。
4. **补齐异步状态与恢复动作**：配合 `rememberMochiNavSettled()` 延后重负载解码，按需接入空状态（`MochiEmptyState`）、具体错误说明与重试按钮，并用 `rememberSaveable` 保持配置变更后的状态。
5. **真机核对**：检查浅色 / 深色模式、大字号、预测性返回手势与减弱动画设置；编译通过不等同于转场连贯度与交互手感验收通过。

## 5. 文案与视觉：不要用模板式的默认写法

界面显得同质化或充满模板感，往往源于未经推敲的默认习惯：到处用中点「·」拼接异质信息、给每一行硬凑副标题、给所有文字按钮塞图标、用卡片套卡片填满屏幕。编排文案与视觉层级时请参考以下准则：

### 标点与格式

| 避免 | 推荐做法 |
|---|---|
| 用「·」把不同性质的信息硬拼在一行：标题拼数量（`检测记录 · 3`）、状态拼原因（`采集失败 · 上次报价`、`勿扰 · 已开启`）、多组统计拼接（`12 个渠道 · 48 条报价`） | 让每类信息回到对应槽位：数量放入行尾 `value`，补充说明按需放入 `subtitle`；写在同一句时用自然语句，如「12 个渠道，48 条报价」「采集失败，当前显示上次的报价」。中点「·」仅用于同一对象的两三项并列元数据，如「歌手 · 03:20」「12 KB · 今天 09:41」 |
| 用破折号串接解释，或「X —— Y」式标题 | 用逗号或句号自然断句 |
| 每条副标题都写成「标签：值」（`状态：已完成`、`来源：手动`） | 值本身语义明确时直接写值：「已完成」「手动添加」；标题已清楚时直接省略副标题 |
| 用 emoji 充当图标或装饰（标题、列表行、按钮前的 🚀 ✨ ⚡） | 界面图标使用 `MochiLucideIcon`；除用户输入内容外，正文、按钮与通知中不放 emoji（文字按钮本身无需为了替换 emoji 而硬塞图标） |
| 满屏加粗、彩色高亮词，或「名词与名词」式抽象标题 | 一屏只保留一处最先阅读的视觉重点 |
| 中英文标点与多套引号混排 | 中文界面使用全角中文标点，全应用统一使用「……」引号 |

### 措辞

- 去掉口号式副标题：不写「你的 AI 价格雷达」「让触感随音乐律动」「开启全新体验」，直接陈述当前页面的具体用途（如「比较各渠道的模型 API 报价」）；标题已足够清楚时省略副标题。
- 删掉无事实支撑的形容词：删去「沉浸式」「极致」「丝滑」「优雅」「强大」「智能」「一站式」「全方位」「无缝」「赋能」「专业级」「全新」等空泛修饰词，替换为可核验的客观事实（如「延迟低于 30ms」「支持 OpenAI 与 Anthropic 协议」），没有事实可写就直接删去。
- 不用对比修辞套话：不写「不是 X，而是 Y」「不仅……更……」，也不先预设一个没人产生过的误解再加以纠正，直接陈述事实。
- 不凑三连排比：不写「更快、更稳、更省心」或强行凑满三条特性说明，实际有几项就写几项。
- 删掉结尾套话：删去「归根结底」「开启你的……之旅」「祝你使用愉快」等客套语。
- 将免责声明放在决策点：不在列表副标题里重复堆砌免责声明，仅在确认对话框或提交按钮正下方的页脚简明提示一次。
- 不解释界面操作本身：删去「点击下方按钮即可开始」「在这里你可以……」，让控件本身直接表达动作。
- 文字按钮写明「动词 + 宾语」：需要文字按钮时避免笼统的「确定」「提交」「立即体验」，写出具体动作（如「保存音轨」「删除 3 条记录」），且默认保持纯文字不加图标；播放、暂停、关闭、添加等通用动作直接使用纯图标 `MochiIconButton`。
- 全应用固定同一术语：同一概念始终使用同一个词，不在「来源」「渠道」「站点」之间来回切换。
- 写清当前加载步骤：避免「正在努力加载中，请稍候……」，直接说明正在执行的操作（如「正在解码音频」），能获取进度时优先展示进度指示器。
- 给出可操作的错误反馈：避免只写「出错了」或直接展示原始异常栈；写明故障原因与当前状态，并提供恢复动作（如「网络已断开，当前显示上次的报价」配合「重试」按钮）。

### 视觉

- 页面保持干净的实色画布与主题色彩（`MochiTheme.colorScheme`，强调色用 `primary`），不使用渐变页面背景、紫蓝渐变卡片或渐变字。
- 区分无卡片舞台与单层分组卡片：头图、核心读数、媒体/播放控制与空状态直接排布在 `groupedBackground` 上留白呼吸；分组卡片仅用于设置项与键值列表，正文最多一层卡片，不在卡片内嵌套子卡片、圆角框或成堆胶囊，也不在正文堆叠玻璃与重阴影（液态玻璃仅用于浮在内容上方的栏与浮层）。
- 应用内设置页（参考 iOS 应用内设置与示例应用的 `ThemeTab`）默认使用纯文字 `MochiListRow` / `MochiListPickerRow`（或单色 `Symbol` 图标），依靠分组小标题与行尾值建立层级；彩色圆角图标块（`Tile`）留给系统级顶层大目录，且同类功能保持同一色调、多数条目使用中性色。
- 软件或工具类界面不拿无关风景壁纸或抽象概念图充当封面，展示真实界面缩略图、业务数据本体或直接关联的素材。
- 根页面直接呈现核心业务内容或高频主操作舞台，不做「大标题 + 口号 + 三张功能宣传卡」式的着陆页，也不把同一张「指示器 + 标题 + 说明 + 通栏按钮」模板卡在多处重复套用。
- 不加逐块上浮淡入的进场动画、不让静态统计数字每次打开都从 0 滚动递增、不加常驻呼吸灯或扫光特效；动效仅用于响应用户交互与真实状态变化。
- 智能或自动化功能按具体任务选用表意明确的图标（如 `file-text`、`chart-line`、`message-circle`），不默认放置闪光图标；删去无交互作用的 `01 / 02 / 03` 装饰编号、仿桌面窗口三色圆点及常驻的「NEW」「BETA」角标。

### 写完自查

1. 看一眼整屏构图：第一眼的视觉重心在哪里？主次控件是否有明显的尺寸梯度？是否把本可以不放卡片的区块也塞进了卡片，甚至出现了卡片套卡片？
2. 检查每一颗按钮：通用动作是否用了纯图标（主操作是否可用 `56～72dp` 大圆纯图标钮）？文字按钮是否混入了多余的前缀图标或无故拉满整行？
3. 通读每一句文案与副标题：删掉它之后，用户是否会少得知一项必要信息？若不会，直接删除；检索源码中的 `·`、`—`、emoji 与空洞形容词，逐处清理。

## 6. 上线检查与交付说明

发布或交付代码时，按应用实际涉及的场景核对以下要点。**交付汇报时只需简明列出本次实际接入的 Mochi 机制与对应代码位置，并将编译检查、自动化测试与真机验收分开说明；无需逐条罗列未使用的组件或填写「不适用 + 原因」。**

- [ ] 页面具备清晰的单一视觉重心、主次尺寸梯度与充足留白（区块间距 `≥ 28dp`）；无卡片套卡片，列表副标题与按钮图标克制得当。
- [ ] `MochiTheme`（含配色、`LocalMochiControlPalette`、`LocalMochiLiquidThumbs`、`MochiMaterials`、`hapticSpec`、`soundSpec`）仅在应用根部配置一次；业务页面无外观或玻璃开关条件分支，未按外观向组件逐个手传颜色。
- [ ] 已在 `super.onCreate` 之前调用 `mochiEnableEdgeToEdge()`，系统栏图标对比度由主题托管，安全区内边距无遗漏也无重复叠加，连续圆角与内嵌元素满足同心关系。
- [ ] 正文含卡片外分组小标题的页面使用紧凑顶栏并保留分组小标题；无此类小标题的目录页或主舞台页按需保留可折叠大标题。
- [ ] `MochiNavHost` 准确区分来源卡片转场（`from = key`）与侧推转场，已开启预测性返回回调；参与侧推的顶栏控件、按钮组及子项均配置了稳定的语义 `navId` 与值稳定的图标 `contentKey`。
- [ ] 底部标签栏在推入子页时自动收起，多页底部面板使用独立导航器保证先退内部子页再关闭面板（按业务适用）。
- [ ] 列表与自定义区块对齐 `16.dp` 页面基准线，文字、数值与卡片高度变化各自只有一个动画所有者；长页面使用懒加载容器，滚动具备越界回弹与 `MochiScrollDefaults.flingBehavior()`。
- [ ] 点击热区不小于 `44dp`，纯图标控件具备 `contentDescription` 无障碍语义，禁用态、拖出取消、大字号、减弱动画与低版本系统回退表现正常。
- [ ] 液态玻璃具备合理采用场景与功耗提示；含 `WebView` 的场景已隔离在玻璃取样源之外；未使用已废弃的 `mochiSharedElement`。
- [ ] 已对照第 5 节完成文案与视觉自查，无中点「·」乱拼异质信息、口号式副标题、空洞形容词、emoji 图标或渐变背景。
