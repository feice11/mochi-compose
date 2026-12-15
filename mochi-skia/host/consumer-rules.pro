# The two copies of the Kotlin singleton are paired by binary name.
-keepnames interface ui.feice.mochi.skia.MochiContent
-keepnames class * implements ui.feice.mochi.skia.MochiContent
-keep interface ui.feice.mochi.skia.shaded.ui.feice.mochi.skia.MochiContent
-keep class * implements ui.feice.mochi.skia.shaded.ui.feice.mochi.skia.MochiContent {
    public static *** INSTANCE;
}
-keep class ui.feice.mochi.skia.shaded.ui.feice.mochi.skia.SkiaEntryKt {
    public static void installSkiaContent(...);
}
