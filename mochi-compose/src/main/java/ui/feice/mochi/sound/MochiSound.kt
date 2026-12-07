// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.sound

import android.content.Context
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import java.lang.ref.WeakReference

@Stable
public class MochiSound internal constructor(internal val context: Context?, public val spec: MochiSoundSpec) {
    private val runtime: MochiSoundRuntime? = context?.let {
        MochiSoundRuntime.of(it).also { rt -> rt.warmUp(spec) }
    }

    public fun play(cue: MochiSoundCue, dynamicScale: Float = 1f, rate: Float = 1f): Boolean {
        val rt = runtime ?: return false
        if (!spec.enabled) return false
        return rt.play(cue = cue, spec = spec, dynamicScale = dynamicScale, rate = rate)
    }

    public companion object {
        public val NoOp: MochiSound = MochiSound(context = null, spec = MochiSoundSpec.Off)

        private const val CACHE_SLOTS = 4
        private val cachedContexts = arrayOfNulls<WeakReference<Context>>(CACHE_SLOTS)
        private val cachedSpecs = arrayOfNulls<MochiSoundSpec>(CACHE_SLOTS)
        private val cachedInstances = arrayOfNulls<MochiSound>(CACHE_SLOTS)
        private var nextSlot = 0

        internal fun resolve(view: View, spec: MochiSoundSpec): MochiSound {
            if (!spec.enabled || view.isInEditMode) return NoOp
            val app = view.context.applicationContext ?: view.context
            synchronized(this) {
                for (i in 0 until CACHE_SLOTS) {
                    if (cachedContexts[i]?.get() === app && cachedSpecs[i] == spec) {
                        cachedInstances[i]?.let { return it }
                    }
                }
                val created = MochiSound(app, spec)
                val slot = nextSlot
                nextSlot = (slot + 1) and (CACHE_SLOTS - 1)
                cachedContexts[slot] = WeakReference(app)
                cachedSpecs[slot] = spec
                cachedInstances[slot] = created
                return created
            }
        }
    }
}

public val LocalMochiSoundSpec: ProvidableCompositionLocal<MochiSoundSpec> =
    staticCompositionLocalOf { MochiSoundSpec.Default }

@Composable
public fun MochiSoundScope(spec: MochiSoundSpec, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMochiSoundSpec provides spec, content = content)
}

@Composable
public fun rememberMochiSound(spec: MochiSoundSpec = LocalMochiSoundSpec.current): MochiSound {
    val view = LocalView.current
    return remember(view, spec) { MochiSound.resolve(view, spec) }
}

@Composable
@ReadOnlyComposable
internal fun currentMochiSound(): MochiSound = MochiSound.resolve(LocalView.current, LocalMochiSoundSpec.current)
