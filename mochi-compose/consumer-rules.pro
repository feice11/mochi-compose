# Compose 和 Capsule 自带 consumer rules。
# 按压反馈要知道自己是否在滚动容器里（在里面时延迟按下、滚动接手时收回），
# 按名字读取 foundation 滚动容器节点的 TraverseKey（见 gesture/MochiPressRhythm.kt），混淆时保留它，
# 并禁止 R8 横向类合并将其空伴生类与其他 TraverseKey 合并（traverseAncestors 同时比较 javaClass）。
-keepnames class androidx.compose.foundation.gestures.ScrollableContainerNode
-keepclassmembers class androidx.compose.foundation.gestures.ScrollableContainerNode {
    public static ** TraverseKey;
}
-keep,allowobfuscation,allowshrinking class androidx.compose.foundation.gestures.ScrollableContainerNode$TraverseKey
# 禁止 R8 横向类合并将 TraversableNode 实现类与无关节点或 Lambda 合并，保证 traverseAncestors / traverseDescendants 类型隔离安全
-keep,allowobfuscation,allowshrinking class * implements androidx.compose.ui.node.TraversableNode
# 可选 RichTap SDK 与系统动态触感反射桥接：若宿主集成了 RichTap AAR，保留其入口签名并对缺失类静默告警
-dontwarn com.apprichtap.haptic.**
-keep class com.apprichtap.haptic.** { *; }
-dontwarn miui.view.**
-dontwarn miui.util.**

# AGP 9.0.1 的 R8 9.0.32 优化此方法后，ART 会因 if-eqz/if-nez 读取 Long 寄存器而拒绝加载菜单类。
# 仅保留该方法的实现和参数，仍允许移除未使用的代码和混淆名称。通配符匹配 Kotlin 值类生成的后缀。
-keepclassmembers,allowshrinking,allowobfuscation class ui.feice.mochi.basic.menu.DropdownOverlayKt {
    public static void MochiOverlay*(...);
}
