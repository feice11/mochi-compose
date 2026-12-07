// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.content.Context
import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.util.concurrent.ConcurrentHashMap

internal class BackendRichTap internal constructor(
    val channel: Channel,
    private val createDynamicEffect: Method?,
    private val playerConstructor: Constructor<*>?,
    private val playerStart4: Method?,
    private val playerStart3: Method?,
    private val playerStart1: Method?,
    private val playerUpdate3: Method?,
    private val playerStop: Method?,
    private val sdkInstance: Any?,
    private val sdkPlay5: Method?,
    private val sdkPlay3: Method?,
    private val sdkSendLoop3: Method?,
    private val sdkSendLoop2: Method?,
    private val sdkStop: Method?,
) {
    enum class Channel {
        SystemHapticPlayer,
        AppRichTapSdk,
    }

    // 非白名单包名调用系统 HapticPlayer 会被 VibratorService 静默丢弃，Auto 仅放行宿主集成的 RichTapUtils
    val isAutoRouteEligible: Boolean = channel == Channel.AppRichTapSdk

    val supportsRealtimeLoopModulation: Boolean = when (channel) {
        Channel.SystemHapticPlayer -> playerUpdate3 != null && (playerStart4 != null || playerStart3 != null)
        Channel.AppRichTapSdk -> (sdkSendLoop3 != null || sdkSendLoop2 != null) && (sdkPlay5 != null || sdkPlay3 != null)
    }

    private val compiledEffects = ConcurrentHashMap<String, Any>(32)

    @Volatile
    private var activeSystemPlayer: Any? = null

    @Volatile
    private var loopRunning: Boolean = false

    fun playOneShot(heJson: String, amplitude: Int = 255, freqOffset: Int = 0): Boolean {
        val amp = amplitude.coerceIn(1, 255)
        val freq = freqOffset.coerceIn(-50, 50)
        return try {
            when (channel) {
                Channel.SystemHapticPlayer -> {
                    val effect = resolveDynamicEffect(heJson) ?: return false
                    if (loopRunning) stopInternal()
                    val player = playerConstructor?.newInstance(effect) ?: return false
                    activeSystemPlayer = player
                    val safeFreq = freq.coerceAtLeast(0)
                    when {
                        playerStart4 != null -> playerStart4.invoke(player, 1, 0, amp, safeFreq)
                        playerStart3 != null -> playerStart3.invoke(player, 1, 0, amp)
                        playerStart1 != null -> playerStart1.invoke(player, 1)
                        else -> return false
                    }
                    true
                }

                Channel.AppRichTapSdk -> {
                    val sdk = sdkInstance ?: return false
                    if (loopRunning) stopInternal()
                    when {
                        sdkPlay5 != null -> sdkPlay5.invoke(sdk, heJson, 1, 0, amp, freq)
                        sdkPlay3 != null -> sdkPlay3.invoke(sdk, heJson, 1, amp)
                        else -> return false
                    }
                    true
                }
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun updateOrStartContinuousLoop(heJson: String, amplitude: Int, intervalMs: Int = 0, freqOffset: Int = 0): Boolean {
        if (!supportsRealtimeLoopModulation) return false
        val amp = amplitude.coerceIn(0, 255)
        if (amp <= 2) {
            if (loopRunning) stop()
            return true
        }
        val interval = intervalMs.coerceAtLeast(0)
        val freq = freqOffset.coerceIn(-50, 50)
        if (loopRunning && updateLoopParameter(amp, interval, freq)) {
            return true
        }
        return startLoop(heJson, interval, amp, freq)
    }

    private fun startLoop(heJson: String, intervalMs: Int, amplitude: Int, freqOffset: Int): Boolean {
        val amp = amplitude.coerceIn(1, 255)
        return try {
            when (channel) {
                Channel.SystemHapticPlayer -> {
                    val effect = resolveDynamicEffect(heJson) ?: return false
                    stopInternal()
                    val player = playerConstructor?.newInstance(effect) ?: return false
                    activeSystemPlayer = player
                    val safeFreq = freqOffset.coerceAtLeast(0)
                    when {
                        playerStart4 != null -> playerStart4.invoke(player, LOOP_COUNT, intervalMs, amp, safeFreq)
                        playerStart3 != null -> playerStart3.invoke(player, LOOP_COUNT, intervalMs, amp)
                        else -> return false
                    }
                    loopRunning = true
                    true
                }

                Channel.AppRichTapSdk -> {
                    val sdk = sdkInstance ?: return false
                    when {
                        sdkPlay5 != null -> sdkPlay5.invoke(sdk, heJson, LOOP_COUNT, intervalMs, amp, freqOffset)
                        sdkPlay3 != null -> sdkPlay3.invoke(sdk, heJson, LOOP_COUNT, amp)
                        else -> return false
                    }
                    loopRunning = true
                    true
                }
            }
        } catch (_: Throwable) {
            loopRunning = false
            false
        }
    }

    private fun updateLoopParameter(amplitude: Int, intervalMs: Int, freqOffset: Int): Boolean = try {
        when (channel) {
            Channel.SystemHapticPlayer -> {
                val player = activeSystemPlayer ?: return false
                // HapticPlayer 参数顺序：(interval, amplitude, freq)
                playerUpdate3?.invoke(player, intervalMs, amplitude, freqOffset.coerceAtLeast(0)) ?: return false
                true
            }

            Channel.AppRichTapSdk -> {
                val sdk = sdkInstance ?: return false
                // RichTapUtils 参数顺序：(amplitude, interval, freq)
                when {
                    sdkSendLoop3 != null -> sdkSendLoop3.invoke(sdk, amplitude, intervalMs, freqOffset)
                    sdkSendLoop2 != null -> sdkSendLoop2.invoke(sdk, amplitude, intervalMs)
                    else -> return false
                }
                true
            }
        }
    } catch (_: Throwable) {
        false
    }

    fun stop() {
        stopInternal()
    }

    private fun stopInternal() {
        loopRunning = false
        try {
            when (channel) {
                Channel.SystemHapticPlayer -> {
                    val cur = activeSystemPlayer
                    activeSystemPlayer = null
                    if (cur != null) playerStop?.invoke(cur)
                }

                Channel.AppRichTapSdk -> {
                    sdkInstance?.let { sdkStop?.invoke(it) }
                }
            }
        } catch (_: Throwable) {
            activeSystemPlayer = null
        }
    }

    private fun resolveDynamicEffect(heJson: String): Any? {
        compiledEffects[heJson]?.let { return it }
        val created = runCatching { createDynamicEffect?.invoke(null, heJson) }.getOrNull() ?: return null
        if (compiledEffects.size < MAX_CACHED_EFFECTS) {
            compiledEffects.putIfAbsent(heJson, created)
        }
        return created
    }

    companion object {
        private const val LOOP_COUNT = 99999
        private const val MAX_CACHED_EFFECTS = 64

        private fun Class<*>.accessibleMethodOrNull(name: String, vararg params: Class<*>): Method? = runCatching {
            getMethod(name, *params).apply { isAccessible = true }
        }.getOrNull()

        fun probe(appContext: Context, hasVibratePermission: Boolean): BackendRichTap? {
            if (!hasVibratePermission) return null
            val intType = Int::class.javaPrimitiveType!!

            runCatching {
                val sdkCls = Class.forName("com.apprichtap.haptic.RichTapUtils")
                val inst = sdkCls.accessibleMethodOrNull("getInstance")?.invoke(null) ?: return@runCatching
                runCatching { sdkCls.accessibleMethodOrNull("init", Context::class.java)?.invoke(inst, appContext) }
                val supported = sdkCls.accessibleMethodOrNull("isSupportedRichTap")?.invoke(inst) as? Boolean ?: false
                if (!supported) return@runCatching
                val p5 = sdkCls.accessibleMethodOrNull("playHaptic", String::class.java, intType, intType, intType, intType)
                val p3 = sdkCls.accessibleMethodOrNull("playHaptic", String::class.java, intType, intType)
                val l3 = sdkCls.accessibleMethodOrNull("sendLoopParameter", intType, intType, intType)
                val l2 = sdkCls.accessibleMethodOrNull("sendLoopParameter", intType, intType)
                val stopM = sdkCls.accessibleMethodOrNull("stop") ?: sdkCls.accessibleMethodOrNull("stopHaptic")
                if ((p5 != null || p3 != null) && stopM != null) {
                    return BackendRichTap(
                        channel = Channel.AppRichTapSdk,
                        createDynamicEffect = null,
                        playerConstructor = null,
                        playerStart4 = null,
                        playerStart3 = null,
                        playerStart1 = null,
                        playerUpdate3 = null,
                        playerStop = null,
                        sdkInstance = inst,
                        sdkPlay5 = p5,
                        sdkPlay3 = p3,
                        sdkSendLoop3 = l3,
                        sdkSendLoop2 = l2,
                        sdkStop = stopM,
                    )
                }
            }

            runCatching {
                val playerCls = Class.forName("android.os.HapticPlayer")
                val effectCls = Class.forName("android.os.DynamicEffect")
                val available = playerCls.accessibleMethodOrNull("isAvailable")?.invoke(null) as? Boolean ?: false
                if (available) {
                    val createM = effectCls.accessibleMethodOrNull("create", String::class.java)
                    val ctor = runCatching { playerCls.getConstructor(effectCls).apply { isAccessible = true } }.getOrNull()
                    val s4 = playerCls.accessibleMethodOrNull("start", intType, intType, intType, intType)
                    val s3 = playerCls.accessibleMethodOrNull("start", intType, intType, intType)
                    val s1 = playerCls.accessibleMethodOrNull("start", intType)
                    val upd = playerCls.accessibleMethodOrNull("updateParameter", intType, intType, intType)
                    val stopM = playerCls.accessibleMethodOrNull("stop")
                    if (createM != null && ctor != null && (s4 != null || s3 != null || s1 != null) && stopM != null) {
                        return BackendRichTap(
                            channel = Channel.SystemHapticPlayer,
                            createDynamicEffect = createM,
                            playerConstructor = ctor,
                            playerStart4 = s4,
                            playerStart3 = s3,
                            playerStart1 = s1,
                            playerUpdate3 = upd,
                            playerStop = stopM,
                            sdkInstance = null,
                            sdkPlay5 = null,
                            sdkPlay3 = null,
                            sdkSendLoop3 = null,
                            sdkSendLoop2 = null,
                            sdkStop = null,
                        )
                    }
                }
            }
            return null
        }
    }
}
