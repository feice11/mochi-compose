// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import ui.feice.mochi.sound.MochiSoundCue

internal class BackendXiaomi internal constructor(
    val isXiaomiDevice: Boolean,
    val hasLinearMotor: Boolean,
    val supportsInfiniteLevel: Boolean,
    val supportsDynamicEffect: Boolean,
    private val tapNormal: Int,
    private val tapLight: Int,
    private val flick: Int,
    private val flickLight: Int,
    private val switchToggle: Int,
    private val meshHeavy: Int,
    private val meshNormal: Int,
    private val meshLight: Int,
    val longPress: Int,
    private val popupNormal: Int,
    private val popupLight: Int,
    private val pickUp: Int,
    private val scrollEdge: Int,
    private val triggerDrawer: Int,
    private val virtualRelease: Int,
    private val hold: Int,
    private val boundarySpatial: Int,
    val isExplicitRotor: Boolean = false,
    val v2Verified: Boolean = true,
    val extVerified: Boolean = true,
) {
    val isCrispAvailable: Boolean =
        isXiaomiDevice && hasLinearMotor && (tapLight != UNSUPPORTED || meshLight != UNSUPPORTED || switchToggle != UNSUPPORTED)

    @Volatile
    private var cachedSystemTouchOn: Boolean = true

    @Volatile
    private var lastTouchCheckUptimeMs: Long = Long.MIN_VALUE

    fun isSystemTouchActive(context: Context): Boolean {
        if (!isCrispAvailable) return false
        val now = SystemClock.uptimeMillis()
        if (lastTouchCheckUptimeMs != Long.MIN_VALUE && now - lastTouchCheckUptimeMs in 0L..250L) {
            return cachedSystemTouchOn
        }
        val active = isXiaomiSystemTouchActive(context)
        cachedSystemTouchOn = active
        lastTouchCheckUptimeMs = now
        return active
    }

    private fun v2(constant: Int): Int = if (v2Verified) constant else UNSUPPORTED

    // 未经 HapticFeedbackUtil 逐项校验或系统触感关闭时返回 false，交由 Composition 原语执行，杜绝 MIUI 静默丢震动
    fun shouldPreferDirectCrisp(
        effect: MochiHapticEffect,
        spec: MochiHapticSpec,
        canComposeHardware: Boolean = false,
        systemTouchEnabled: Boolean = true,
    ): Boolean {
        if (!isCrispAvailable || !systemTouchEnabled) return false
        if (!extVerified && canComposeHardware) return false
        if (spec.backendPolicy == MochiHapticBackend.Auto && spec.clampedIntensity !in 0.85f..1.15f) {
            return false
        }
        return resolveFallbackConstant(effect) != UNSUPPORTED
    }

    fun performOnMainThread(view: View?, effect: MochiHapticEffect): Boolean {
        if (view == null || !isCrispAvailable || !view.isAttachedToWindow) return false
        val constant = resolveFallbackConstant(effect)
        if (constant == UNSUPPORTED) return false
        val ok = runCatching {
            @Suppress("DEPRECATION")
            view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
        }.getOrDefault(false)
        if (ok) {
            testXiaomiObserver?.invoke(effect, constant)
        }
        return ok
    }

    // 多脉冲档位（Toggle/Rise/Pickup/Settle/PinchOff/Success/Warning/Error/Destructive）一律返回 UNSUPPORTED，交由 Composition 保留节奏
    internal fun resolveFallbackConstant(effect: MochiHapticEffect): Int = when (effect) {
        MochiHapticEffect.Tap -> firstSupported(tapLight, meshLight)

        MochiHapticEffect.MicroTick -> firstSupported(meshLight, tapLight)

        MochiHapticEffect.LightClick -> firstSupported(tapLight, flickLight)

        MochiHapticEffect.Selection -> firstSupported(meshLight, tapLight, flickLight)

        is MochiHapticEffect.Tick -> if (effect.v < 0.55f) {
            firstSupported(meshLight, tapLight)
        } else {
            firstSupported(flickLight, meshLight, tapLight)
        }

        MochiHapticEffect.LowTick -> firstSupported(flickLight, meshLight, tapLight)

        MochiHapticEffect.Click -> firstSupported(flick, tapLight, tapNormal)

        MochiHapticEffect.HeavyClick -> UNSUPPORTED

        is MochiHapticEffect.Boundary -> if (effect.v >= 0.60f) {
            firstSupported(v2(boundarySpatial), v2(scrollEdge), meshNormal)
        } else {
            firstSupported(v2(scrollEdge), meshLight, tapLight)
        }

        MochiHapticEffect.ToggleOn -> UNSUPPORTED

        MochiHapticEffect.ToggleOff -> UNSUPPORTED

        MochiHapticEffect.ThresholdActivate -> UNSUPPORTED

        MochiHapticEffect.ThresholdDeactivate -> firstSupported(v2(virtualRelease), popupLight, tapLight)

        MochiHapticEffect.DetentSnap -> firstSupported(meshNormal, flick, tapLight)

        MochiHapticEffect.DetentPullOut -> firstSupported(meshLight, flickLight, tapLight)

        is MochiHapticEffect.LiquidCoalesce -> firstSupported(popupLight, flickLight, tapLight)

        is MochiHapticEffect.LiquidPinchOff -> UNSUPPORTED

        is MochiHapticEffect.LongPressCharge -> UNSUPPORTED

        MochiHapticEffect.LongPressPop -> UNSUPPORTED

        MochiHapticEffect.DragPickup -> UNSUPPORTED

        MochiHapticEffect.DragDrop -> UNSUPPORTED

        is MochiHapticEffect.OverscrollBounce -> if (effect.v >= 0.30f) {
            firstSupported(v2(scrollEdge), meshLight, tapLight)
        } else {
            UNSUPPORTED
        }

        MochiHapticEffect.Success,
        MochiHapticEffect.Warning,
        MochiHapticEffect.Error,
        MochiHapticEffect.Destructive,
        MochiHapticEffect.Heartbeat,
        is MochiHapticEffect.ContinuousTexture,
        is MochiHapticEffect.CustomHe,
        is MochiHapticEffect.CustomEnvelope,
        -> UNSUPPORTED

        is MochiHapticEffect.SoundPaired -> if (effect.s !in 0.85f..1.15f) {
            UNSUPPORTED
        } else {
            when (effect.cue) {
                MochiSoundCue.Tap -> firstSupported(tapLight, meshLight)
                MochiSoundCue.Selection -> firstSupported(meshLight, tapLight, flickLight)
                MochiSoundCue.Tick -> firstSupported(meshLight, tapLight)
                MochiSoundCue.SoftTick -> firstSupported(flickLight, meshLight)
                MochiSoundCue.Snap -> firstSupported(meshNormal, flick)
                MochiSoundCue.PullOut -> firstSupported(meshLight, flickLight)
                MochiSoundCue.ThresholdDeactivate -> firstSupported(v2(virtualRelease), popupLight)
                MochiSoundCue.Boundary -> firstSupported(v2(scrollEdge), meshNormal)
                MochiSoundCue.LiquidCoalesce -> firstSupported(popupLight, flickLight)
                else -> UNSUPPORTED
            }
        }
    }

    companion object {
        internal const val UNSUPPORTED = -1
        private const val MIUI_HAPTIC_MASK = 0x10000000

        @Volatile
        internal var testXiaomiObserver: ((MochiHapticEffect, Int) -> Unit)? = null

        private fun firstSupported(vararg candidates: Int): Int {
            for (c in candidates) {
                if (c != UNSUPPORTED) return c
            }
            return UNSUPPORTED
        }

        internal fun classifyMotorProperty(motorProp: String): Pair<Boolean, Boolean> {
            val linear = motorProp.contains("linear", ignoreCase = true)
            val rotor = !linear && (
                motorProp.equals("rotor", ignoreCase = true) ||
                    motorProp.equals("normal", ignoreCase = true)
                )
            return linear to rotor
        }

        internal fun isXiaomiSystemTouchActive(context: Context): Boolean = runCatching {
            val cr = context.contentResolver ?: return@runCatching true

            @Suppress("DEPRECATION")
            val touchOn = Settings.System.getInt(cr, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
            if (!touchOn) return@runCatching false
            val infIntensity = Settings.System.getFloat(cr, "haptic_feedback_infinite_intensity", 1f)
            infIntensity > 0f
        }.getOrDefault(true)

        fun probe(context: Context, hasHardwarePrimitives: Boolean, hasAmplitudeControl: Boolean): BackendXiaomi {
            val mfg = Build.MANUFACTURER.orEmpty()
            val brand = Build.BRAND.orEmpty()
            val isXiaomi = mfg.equals("Xiaomi", ignoreCase = true) ||
                brand.equals("Xiaomi", ignoreCase = true) ||
                brand.equals("Redmi", ignoreCase = true) ||
                brand.equals("POCO", ignoreCase = true) ||
                brand.equals("blackshark", ignoreCase = true)

            val motorProp = readSystemProperty("sys.haptic.motor")
            val infiniteProp = readSystemProperty("sys.haptic.infinitelevel")
            val dynamicProp = readSystemProperty("sys.haptic.dynamiceffect")
            val (linearByProp, rotorByProp) = classifyMotorProperty(motorProp)

            val linearByUtil = if (isXiaomi && !linearByProp && !rotorByProp) {
                runCatching {
                    val utilCls = Class.forName("miui.util.HapticFeedbackUtil")
                    utilCls.getMethod("isSupportLinearMotorVibrate").invoke(null) as? Boolean ?: false
                }.getOrDefault(false)
            } else {
                false
            }

            val hasLinear = isXiaomi && !rotorByProp && (
                linearByProp ||
                    linearByUtil ||
                    hasHardwarePrimitives ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && hasAmplitudeControl)
                )

            val cls = if (isXiaomi) {
                runCatching { Class.forName("miui.view.MiuiHapticFeedbackConstants") }.getOrNull()
            } else {
                null
            }

            fun fieldInt(vararg names: String): Int {
                val target = cls ?: return UNSUPPORTED
                for (name in names) {
                    val v = runCatching { target.getField(name).getInt(null) }.getOrNull()
                    if (v != null) return v
                }
                return UNSUPPORTED
            }

            var tapNormal = fieldInt("FLAG_MIUI_HAPTIC_TAP_NORMAL")
            var tapLight = fieldInt("FLAG_MIUI_HAPTIC_TAP_LIGHT")
            var flick = fieldInt("FLAG_MIUI_HAPTIC_FLICK")
            var flickLight = fieldInt("FLAG_MIUI_HAPTIC_FLICK_LIGHT")
            var switchToggle = fieldInt("FLAG_MIUI_HAPTIC_SWITCH")
            var meshHeavy = fieldInt("FLAG_MIUI_HAPTIC_MESH_HEAVY")
            var meshNormal = fieldInt("FLAG_MIUI_HAPTIC_MESH_NORMAL")
            var meshLight = fieldInt("FLAG_MIUI_HAPTIC_MESH_LIGHT")
            var longPress = fieldInt("FLAG_MIUI_HAPTIC_LONG_PRESS")
            var popupNormal = fieldInt("FLAG_MIUI_HAPTIC_POPUP_NORMAL")
            var popupLight = fieldInt("FLAG_MIUI_HAPTIC_POPUP_LIGHT")

            var rawPickUp = fieldInt("FLAG_MIUI_HAPTIC_PICK_UP")
            var rawScrollEdge = fieldInt("FLAG_MIUI_HAPTIC_SCROLL_EDGE")
            var rawTriggerDrawer = fieldInt("FLAG_MIUI_HAPTIC_TRIGGER_DRAWER")
            var rawVirtualRelease = fieldInt("FLAG_MIUI_HAPTIC_VIRTUAL_RELEASE", "VIRTUAL_RELEASED")
            var rawHold = fieldInt("FLAG_MIUI_HAPTIC_HOLD")
            var rawBoundarySpatial = fieldInt("FLAG_MIUI_HAPTIC_BOUNDARY_SPATIAL")

            var v2Verified = false
            var extVerified = false
            if (isXiaomi && hasLinear && tapNormal != UNSUPPORTED) {
                runCatching {
                    val boolType = Boolean::class.javaPrimitiveType!!
                    val intType = Int::class.javaPrimitiveType!!
                    val utilCls = Class.forName("miui.util.HapticFeedbackUtil")
                    val util = utilCls.getConstructor(Context::class.java, boolType).newInstance(context, false)
                    try {
                        val isSupportExt = utilCls.getMethod("isSupportExtHapticFeedback", intType)
                        val directOk = runCatching { isSupportExt.invoke(util, tapNormal) as? Boolean == true }.getOrDefault(false)
                        val indexedOk = !directOk && (tapNormal and MIUI_HAPTIC_MASK) != 0 && runCatching {
                            isSupportExt.invoke(util, tapNormal - MIUI_HAPTIC_MASK) as? Boolean == true
                        }.getOrDefault(false)

                        if (directOk || indexedOk) {
                            v2Verified = true
                            extVerified = true
                            fun filterExt(flag: Int): Int {
                                if (flag == UNSUPPORTED) return UNSUPPORTED
                                val arg = if (directOk) flag else flag - MIUI_HAPTIC_MASK
                                val ok = runCatching { isSupportExt.invoke(util, arg) as? Boolean == true }.getOrDefault(false)
                                return if (ok) flag else UNSUPPORTED
                            }
                            tapNormal = filterExt(tapNormal)
                            tapLight = filterExt(tapLight)
                            flick = filterExt(flick)
                            flickLight = filterExt(flickLight)
                            switchToggle = filterExt(switchToggle)
                            meshHeavy = filterExt(meshHeavy)
                            meshNormal = filterExt(meshNormal)
                            meshLight = filterExt(meshLight)
                            longPress = filterExt(longPress)
                            popupNormal = filterExt(popupNormal)
                            popupLight = filterExt(popupLight)
                            rawPickUp = filterExt(rawPickUp)
                            rawScrollEdge = filterExt(rawScrollEdge)
                            rawTriggerDrawer = filterExt(rawTriggerDrawer)
                            rawVirtualRelease = filterExt(rawVirtualRelease)
                            rawHold = filterExt(rawHold)
                            rawBoundarySpatial = filterExt(rawBoundarySpatial)
                        }
                    } finally {
                        runCatching { utilCls.getMethod("release").invoke(util) }
                    }
                }
            }

            return BackendXiaomi(
                isXiaomiDevice = isXiaomi,
                hasLinearMotor = hasLinear,
                supportsInfiniteLevel = infiniteProp.equals("true", ignoreCase = true),
                supportsDynamicEffect = dynamicProp.equals("true", ignoreCase = true),
                tapNormal = tapNormal,
                tapLight = tapLight,
                flick = flick,
                flickLight = flickLight,
                switchToggle = switchToggle,
                meshHeavy = meshHeavy,
                meshNormal = meshNormal,
                meshLight = meshLight,
                longPress = longPress,
                popupNormal = popupNormal,
                popupLight = popupLight,
                pickUp = rawPickUp,
                scrollEdge = rawScrollEdge,
                triggerDrawer = rawTriggerDrawer,
                virtualRelease = rawVirtualRelease,
                hold = rawHold,
                boundarySpatial = rawBoundarySpatial,
                isExplicitRotor = rotorByProp,
                v2Verified = v2Verified,
                extVerified = extVerified,
            )
        }

        private fun readSystemProperty(key: String): String = runCatching {
            val sp = Class.forName("android.os.SystemProperties")
            sp.getMethod("get", String::class.java, String::class.java).invoke(null, key, "") as? String ?: ""
        }.getOrDefault("")
    }
}
