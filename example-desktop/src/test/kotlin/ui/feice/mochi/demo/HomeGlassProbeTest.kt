package ui.feice.mochi.demo

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import java.io.File
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Test
import ui.feice.mochi.icons.MochiLucide

class HomeGlassProbeTest {
    @Test
    fun home() {
        DemoLanguage.initialize("zh-CN")
        runBlocking { MochiLucide.preload() }
        val type = Class.forName("ui.feice.mochi.utils.OffscreenSurfaces")
        val instance = type.getField("INSTANCE").get(null)
        for (probe in 0..3) for (size in listOf(1206 to 2622)) {
            val baked = false
            System.setProperty("mochi.probe", "$probe")
            println("PROBE ==== $probe")
            type.getMethod("setEnabled", Boolean::class.javaPrimitiveType).invoke(instance, baked)
            val scene = ImageComposeScene(width = size.first, height = size.second, density = Density(3f)) {
                val appearance = rememberDemoAppearance()
                appearance.onboarding = false
                appearance.glass = true
                DemoTheme(appearance) { DemoApp(controller = appearance.controller, initialRoute = "home", shortcutsEnabled = false) }
            }
            var now = 0L
            repeat(90) {
                Snapshot.sendApplyNotifications()
                now += 16_000_000L
                scene.render(now).close()
            }
            scene.render(now).use { image ->
                File("build/live-glass").apply { mkdirs() }.resolve("home-${size.second}-p$probe.png")
                    .writeBytes(checkNotNull(image.encodeToData(EncodedImageFormat.PNG)).bytes)
            }
            scene.close()
        }
    }
}
