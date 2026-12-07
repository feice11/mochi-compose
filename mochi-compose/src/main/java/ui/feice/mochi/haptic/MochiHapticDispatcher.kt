// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.haptic

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.view.View
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport
import kotlin.math.roundToInt
import ui.feice.mochi.utils.MochiHapticProfile

internal data class HapticDispatchRecord(
    val effect: MochiHapticEffect,
    val handled: Boolean,
    val channel: String,
    val dispatchNanoTime: Long,
)

internal class MochiHapticRuntime internal constructor(
    val appContext: Context,
    val xiaomi: BackendXiaomi,
    val richTap: BackendRichTap?,
    val envelope16: BackendAndroid16Envelope,
    val composition: BackendAndroidComposition,
    val capabilities: MochiHapticCapabilities,
    startWorker: Boolean = true,
) {
    val hasRichDynamicBackend: Boolean =
        composition.hasVibratePermission && (
            (richTap?.isAutoRouteEligible == true) ||
                envelope16.supported ||
                composition.canCompose
            )

    private data class PendingDiscrete(
        val effect: MochiHapticEffect,
        val spec: MochiHapticSpec,
        val viewRef: WeakReference<View>,
        val enqueueNanos: Long,
        val isPassiveArrival: Boolean,
    )

    internal data class PendingModulation(val intensity: Float, val sharpness: Float, val spec: MochiHapticSpec, val updateNanos: Long)

    private val stopRequested = AtomicBoolean(false)
    private val stopRichTapLoopRequested = AtomicBoolean(false)
    private val discreteQueue = ConcurrentLinkedQueue<PendingDiscrete>()
    private val queuedCount = AtomicInteger(0)
    private val modulationSlot = AtomicReference<PendingModulation?>(null)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val gateLock = Any()

    private var lastTickUptimeMs: Long = UNSET_UPTIME_MS
    private var lastBoundaryUptimeMs: Long = UNSET_UPTIME_MS
    private var lastDiscreteUptimeMs: Long = UNSET_UPTIME_MS
    private var lastDiscreteKey: Int = 0

    @Volatile
    private var lastAttachedView: WeakReference<View>? = null

    @Volatile
    private var lastAttachedRootView: WeakReference<View>? = null

    @Volatile
    private var lastActiveTouchUptimeMs: Long = UNSET_UPTIME_MS

    @Volatile
    private var lastModulationActiveNanos: Long = 0L

    @Volatile
    private var continuousStreaming: Boolean = false

    @Volatile
    private var richTapLoopStreaming: Boolean = false

    private val workerThread: Thread? = if (startWorker) {
        Thread(::workerLoop, "MochiHapticDispatcher").apply {
            isDaemon = true
            start()
        }
    } else {
        null
    }

    fun markActiveTouchNow() {
        lastActiveTouchUptimeMs = SystemClock.uptimeMillis()
    }

    fun isWithinActiveTouchWindow(windowMillis: Long = 120L): Boolean {
        val last = lastActiveTouchUptimeMs
        if (last == UNSET_UPTIME_MS) return false
        return SystemClock.uptimeMillis() - last in 0L..windowMillis
    }

    internal fun tryAcquireSemanticGate(effect: MochiHapticEffect, nowUptimeMs: Long = SystemClock.uptimeMillis()): Boolean =
        synchronized(gateLock) {
            val key = MochiHapticRecipes.semanticKeyOf(effect)
            when (MochiHapticRecipes.throttleClassOf(effect)) {
                SemanticThrottleClass.TICK -> {
                    if (lastTickUptimeMs != UNSET_UPTIME_MS && nowUptimeMs - lastTickUptimeMs in 0L until TICK_MIN_GAP_MS) {
                        return false
                    }
                    lastTickUptimeMs = nowUptimeMs
                    true
                }

                SemanticThrottleClass.BOUNDARY -> {
                    if (lastBoundaryUptimeMs != UNSET_UPTIME_MS && nowUptimeMs - lastBoundaryUptimeMs in 0L until BOUNDARY_REFRACTORY_MS) {
                        return false
                    }
                    lastBoundaryUptimeMs = nowUptimeMs
                    true
                }

                SemanticThrottleClass.DISCRETE -> {
                    if (lastDiscreteKey == key &&
                        lastDiscreteUptimeMs != UNSET_UPTIME_MS &&
                        nowUptimeMs - lastDiscreteUptimeMs in 0L..SAME_INSTANT_DEDUP_MS
                    ) {
                        return false
                    }
                    lastDiscreteKey = key
                    lastDiscreteUptimeMs = nowUptimeMs
                    true
                }
            }
        }

    internal fun resetGateForTesting() = synchronized(gateLock) {
        lastTickUptimeMs = UNSET_UPTIME_MS
        lastBoundaryUptimeMs = UNSET_UPTIME_MS
        lastDiscreteUptimeMs = UNSET_UPTIME_MS
        lastDiscreteKey = 0
        lastActiveTouchUptimeMs = UNSET_UPTIME_MS
    }

    private fun isPopupWindowView(view: View): Boolean {
        if (view.javaClass.name.endsWith("PopupLayout")) return true
        val root = view.rootView
        return root != null && root !== view && root.javaClass.name.endsWith("PopupLayout")
    }

    internal fun recordAttachedView(view: View?) {
        if (view != null && view.isAttachedToWindow) {
            val isPopup = isPopupWindowView(view)
            if (!isPopup && lastAttachedView?.get() !== view) {
                lastAttachedView = WeakReference(view)
            }
            val root = view.rootView ?: view
            if ((!isPopup || lastAttachedRootView?.get()?.isAttachedToWindow != true) && lastAttachedRootView?.get() !== root) {
                lastAttachedRootView = WeakReference(root)
            }
        }
    }

    internal fun resolveAttachedView(view: View?): View? = when {
        view?.isAttachedToWindow == true -> view
        lastAttachedView?.get()?.isAttachedToWindow == true -> lastAttachedView?.get()
        view?.rootView?.isAttachedToWindow == true -> view.rootView
        else -> lastAttachedRootView?.get()?.takeIf { it.isAttachedToWindow } ?: view
    }

    internal fun resolveHostFallbackView(primary: View?): View? {
        if (primary == null) return null
        val primaryRoot = primary.rootView ?: primary
        val host = lastAttachedView?.get()?.takeIf {
            it.isAttachedToWindow && it !== primary && (it.rootView ?: it) !== primaryRoot
        }
        if (host != null) return host
        return lastAttachedRootView?.get()?.takeIf {
            it.isAttachedToWindow && it !== primary && (it.rootView ?: it) !== primaryRoot
        }
    }

    internal fun hasPendingStopForTesting(): Boolean = stopRequested.get()

    internal fun shutdownForTesting() {
        workerThread?.interrupt()
        workerThread?.let { LockSupport.unpark(it) }
    }

    fun dispatch(
        view: View,
        effect: MochiHapticEffect,
        spec: MochiHapticSpec,
        isPassiveArrival: Boolean = false,
        gateAlreadyAcquired: Boolean = false,
    ) {
        if (view.isInEditMode) return
        recordAttachedView(view)
        val profile = spec.effectiveProfile
        if (profile == MochiHapticProfile.Off) return
        if (effect === MochiHapticEffect.Tap && profile != MochiHapticProfile.Rich) return

        if (effect is MochiHapticEffect.ContinuousTexture) {
            submitContinuousModulation(effect.i, effect.s, spec)
            return
        }

        if (!gateAlreadyAcquired && !tryAcquireSemanticGate(effect)) {
            notifyObservers(effect, handled = false, channel = "Throttled")
            return
        }

        if (stopRequested.getAndSet(false)) {
            continuousStreaming = false
            richTapLoopStreaming = false
        }

        val policy = spec.backendPolicy
        val systemTouchOn = xiaomi.isSystemTouchActive(appContext)
        val canComposeHw = composition.hasVibratePermission && composition.canCompose

        if (policy == MochiHapticBackend.SystemView) {
            dispatchOnMainView(
                view = view,
                effect = effect,
                spec = spec,
                preferXiaomi = systemTouchOn && !isPopupWindowView(view),
                isPassiveArrival = isPassiveArrival,
            )
            return
        }

        // MIUI 视图常量不支持、未校验、弹窗无焦点或返回 false 时立即回退硬件 Composition 原语
        val tryXiaomiFirst = !isPopupWindowView(view) && (
            (policy == MochiHapticBackend.XiaomiCrisp && systemTouchOn && (xiaomi.extVerified || !canComposeHw)) ||
                (
                    policy == MochiHapticBackend.Auto &&
                        xiaomi.shouldPreferDirectCrisp(
                            effect = effect,
                            spec = spec,
                            canComposeHardware = canComposeHw,
                            systemTouchEnabled = systemTouchOn,
                        )
                    )
            )
        val onMainThread = Looper.myLooper() == Looper.getMainLooper()
        if (tryXiaomiFirst && onMainThread) {
            if (performXiaomiWithHostFallback(view, effect)) {
                if (!isPassiveArrival) markActiveTouchNow()
                notifyObservers(effect, handled = true, channel = "XiaomiCrisp")
                return
            }
            if (policy == MochiHapticBackend.XiaomiCrisp && !composition.hasVibratePermission) {
                notifyObservers(effect, handled = false, channel = "XiaomiFailed")
                return
            }
        }

        if (!composition.hasVibratePermission) {
            dispatchOnMainView(
                view = view,
                effect = effect,
                spec = spec,
                preferXiaomi = !(tryXiaomiFirst && onMainThread) && systemTouchOn,
                isPassiveArrival = isPassiveArrival,
            )
            return
        }

        val worker = workerThread
        if (worker == null) {
            if (!isPassiveArrival) markActiveTouchNow()
            val channel = executeBackendChain(effect, spec)
            if (channel != null) {
                notifyObservers(effect, handled = true, channel = channel)
            } else {
                dispatchOnMainView(view, effect, spec, preferXiaomi = systemTouchOn, isPassiveArrival = isPassiveArrival)
            }
            return
        }

        val resolvedView = resolveAttachedView(view) ?: view
        val incoming = PendingDiscrete(
            effect = effect,
            spec = spec,
            viewRef = WeakReference(resolvedView),
            enqueueNanos = System.nanoTime(),
            isPassiveArrival = isPassiveArrival,
        )
        enqueueBounded(incoming)
        if (!isPassiveArrival) markActiveTouchNow()
        LockSupport.unpark(worker)
    }

    private fun enqueueBounded(incoming: PendingDiscrete) {
        while (queuedCount.get() >= MAX_QUEUE_DEPTH) {
            val evicted = discreteQueue.poll() ?: break
            queuedCount.decrementAndGet()
            if (MochiHapticRecipes.rankOf(evicted.effect) > MochiHapticRecipes.rankOf(incoming.effect)) {
                discreteQueue.offer(evicted)
                queuedCount.incrementAndGet()
                return
            }
        }
        discreteQueue.offer(incoming)
        queuedCount.incrementAndGet()
    }

    fun submitContinuousModulation(intensity: Float, sharpness: Float, spec: MochiHapticSpec) {
        if (spec.effectiveProfile == MochiHapticProfile.Off) return
        if (!composition.hasVibratePermission) return
        if (intensity <= 0.02f) {
            stopContinuousModulation()
            return
        }
        modulationSlot.set(
            PendingModulation(
                intensity = intensity.coerceIn(0f, 1f),
                sharpness = sharpness.coerceIn(0f, 1f),
                spec = spec,
                updateNanos = System.nanoTime(),
            ),
        )
        workerThread?.let { LockSupport.unpark(it) }
    }

    fun stopContinuousModulation() {
        modulationSlot.set(null)
        continuousStreaming = false
        if (richTapLoopStreaming) {
            richTapLoopStreaming = false
            stopRichTapLoopRequested.set(true)
            workerThread?.let { LockSupport.unpark(it) }
        }
    }

    fun cancelAll() {
        discreteQueue.clear()
        queuedCount.set(0)
        modulationSlot.set(null)
        stopRequested.set(true)
        workerThread?.let { LockSupport.unpark(it) }
    }

    private fun performXiaomiWithHostFallback(view: View?, effect: MochiHapticEffect): Boolean {
        val target = resolveAttachedView(view) ?: return false
        if (!isPopupWindowView(target) && xiaomi.performOnMainThread(target, effect)) return true
        val fallback = resolveHostFallbackView(target) ?: return false
        return xiaomi.performOnMainThread(fallback, effect)
    }

    internal fun dispatchOnMainView(
        view: View?,
        effect: MochiHapticEffect,
        spec: MochiHapticSpec = MochiHapticSpec.Default,
        preferXiaomi: Boolean = true,
        isPassiveArrival: Boolean = false,
    ) {
        val action = Runnable {
            val targetView = resolveAttachedView(view)
            val viaXiaomi = preferXiaomi && performXiaomiWithHostFallback(targetView, effect)
            val ok = viaXiaomi || composition.performViewFallbackOnMainThread(
                view = targetView,
                effect = effect,
                intensityScale = spec.clampedIntensity,
                fallbackView = resolveHostFallbackView(targetView),
            )
            if (ok && !isPassiveArrival) {
                markActiveTouchNow()
            }
            notifyObservers(effect, handled = ok, channel = if (viaXiaomi) "XiaomiCrisp" else "SystemView")
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run()
        } else {
            mainHandler.post(action)
        }
    }

    private fun workerLoop() {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_DISPLAY) }
        var lastModDispatchNanos = 0L

        while (!Thread.currentThread().isInterrupted) {
            if (stopRequested.getAndSet(false)) {
                continuousStreaming = false
                richTapLoopStreaming = false
                stopRichTapLoopRequested.set(false)
                richTap?.stop()
                composition.cancel()
            } else if (stopRichTapLoopRequested.getAndSet(false)) {
                richTap?.stop()
            }

            while (true) {
                val discrete = discreteQueue.poll() ?: break
                queuedCount.updateAndGet { if (it > 0) it - 1 else 0 }
                processDiscreteOnWorker(discrete, System.nanoTime())
            }

            val mod = modulationSlot.getAndSet(null)
            val nowNanos = System.nanoTime()
            if (mod != null) {
                lastModulationActiveNanos = mod.updateNanos
                val minModGap = minModulationIntervalNanos(mod.spec)
                if (nowNanos - lastModDispatchNanos >= minModGap) {
                    lastModDispatchNanos = nowNanos
                    processModulationOnWorker(mod)
                } else {
                    modulationSlot.compareAndSet(null, mod)
                }
            } else if (continuousStreaming && nowNanos - lastModulationActiveNanos > WATCHDOG_TIMEOUT_NANOS) {
                continuousStreaming = false
                if (richTapLoopStreaming) {
                    richTapLoopStreaming = false
                    richTap?.stop()
                }
            }

            if (!stopRequested.get() && !stopRichTapLoopRequested.get() && !Thread.currentThread().isInterrupted) {
                if (discreteQueue.isNotEmpty()) continue
                val pendingMod = modulationSlot.get()
                if (pendingMod != null) {
                    val minModGap = minModulationIntervalNanos(pendingMod.spec)
                    val waitNanos = (minModGap - (System.nanoTime() - lastModDispatchNanos)).coerceIn(1_000_000L, minModGap)
                    LockSupport.parkNanos(waitNanos)
                } else if (continuousStreaming) {
                    LockSupport.parkNanos(WATCHDOG_POLL_NANOS)
                } else {
                    LockSupport.park()
                }
            }
        }
    }

    private fun minModulationIntervalNanos(spec: MochiHapticSpec): Long {
        val rt = richTap
        val hasLoop = rt != null && rt.supportsRealtimeLoopModulation && (
            spec.backendPolicy == MochiHapticBackend.RichTap ||
                (
                    (spec.backendPolicy == MochiHapticBackend.Auto || spec.backendPolicy == MochiHapticBackend.XiaomiCrisp) &&
                        rt.isAutoRouteEligible
                    )
            )
        return if (hasLoop) MODULATION_MIN_INTERVAL_NANOS else COMPOSITION_GRAIN_MIN_INTERVAL_NANOS
    }

    private fun processDiscreteOnWorker(item: PendingDiscrete, nowNanos: Long) {
        if (MochiHapticRecipes.throttleClassOf(item.effect) == SemanticThrottleClass.TICK &&
            nowNanos - item.enqueueNanos > STALE_TICK_DROP_NANOS
        ) {
            notifyObservers(item.effect, handled = false, channel = "StaleTick")
            return
        }

        val channel = executeBackendChain(item.effect, item.spec)
        if (channel != null) {
            notifyObservers(item.effect, handled = true, channel = channel)
        } else {
            val fallbackView = resolveAttachedView(item.viewRef.get())
            if (fallbackView != null) {
                dispatchOnMainView(
                    view = fallbackView,
                    effect = item.effect,
                    spec = item.spec,
                    preferXiaomi = xiaomi.isSystemTouchActive(appContext),
                    isPassiveArrival = item.isPassiveArrival,
                )
            } else {
                notifyObservers(item.effect, handled = false, channel = "Detached")
            }
        }
    }

    internal fun executeBackendChain(effect: MochiHapticEffect, spec: MochiHapticSpec): String? {
        val policy = spec.backendPolicy

        val canUseRichTap = richTap != null && (
            policy == MochiHapticBackend.RichTap ||
                ((policy == MochiHapticBackend.Auto || policy == MochiHapticBackend.XiaomiCrisp) && richTap.isAutoRouteEligible)
            )
        if (canUseRichTap && effect !is MochiHapticEffect.CustomEnvelope) {
            val payload = MochiHapticRecipes.toHePayload(effect, spec)
            if (payload != null && richTap.playOneShot(payload.heJson, payload.amplitude, payload.freqOffset)) {
                return "RichTap"
            }
        }

        val preferCompositionFirst = (
            policy == MochiHapticBackend.Auto ||
                policy == MochiHapticBackend.XiaomiCrisp ||
                policy == MochiHapticBackend.AndroidComposition
            ) &&
            composition.canCompose &&
            isShortCrispTransient(effect)
        if (preferCompositionFirst && composition.vibrateCompositionOnly(appContext, effect, spec)) {
            return "Composition"
        }

        val allowsEnvelope =
            policy == MochiHapticBackend.Auto ||
                policy == MochiHapticBackend.Android16Envelope ||
                policy == MochiHapticBackend.RichTap ||
                policy == MochiHapticBackend.XiaomiCrisp
        if (allowsEnvelope && envelope16.supported && Build.VERSION.SDK_INT >= 36) {
            val vib = composition.vibrator
            val envEffect = envelope16.buildEffect(effect, spec)
            if (vib != null &&
                envEffect != null &&
                composition.dispatchVibrationEffect(appContext, vib, envEffect, spec.respectSystemSettings)
            ) {
                BackendAndroidComposition.testVibrationEffectObserver?.invoke(effect, "Android16Envelope", envEffect)
                return "Android16Envelope"
            }
        }

        return if (composition.vibrateOnBackground(appContext, effect, spec)) "HardwareFallback" else null
    }

    internal fun processModulationOnWorker(mod: PendingModulation) {
        val spec = mod.spec
        val gain = spec.clampedIntensity
        val bias = spec.clampedSharpnessBias
        val rt = richTap

        val canUseRichTapLoop = rt != null && rt.supportsRealtimeLoopModulation && (
            spec.backendPolicy == MochiHapticBackend.RichTap ||
                (
                    (spec.backendPolicy == MochiHapticBackend.Auto || spec.backendPolicy == MochiHapticBackend.XiaomiCrisp) &&
                        rt.isAutoRouteEligible
                    )
            )
        if (canUseRichTapLoop) {
            val amp = (mod.intensity * 150f * gain).roundToInt().coerceIn(0, 255)
            val freq = ((mod.sharpness + bias - 0.5f) * 52f).roundToInt().coerceIn(-50, 50)
            if (rt.updateOrStartContinuousLoop(MochiHapticRecipes.heContinuousGrainLoop, amp, 0, freq)) {
                val active = amp > 2
                continuousStreaming = active
                richTapLoopStreaming = active
                return
            }
        }

        val texEffect = MochiHapticEffect.ContinuousTexture(mod.intensity, mod.sharpness)
        // 优先走原语微颗粒，避免 BasicEnvelope 每次从 0 起振在连续刷新时被中途打断成静音
        if (composition.canCompose && composition.vibrateCompositionOnly(appContext, texEffect, spec)) {
            continuousStreaming = true
            return
        }

        val vib = composition.vibrator
        if (envelope16.supported && Build.VERSION.SDK_INT >= 36 && vib != null) {
            val env = envelope16.buildEffect(texEffect, spec)
            if (env != null && composition.dispatchVibrationEffect(appContext, vib, env, spec.respectSystemSettings)) {
                continuousStreaming = true
                return
            }
        }

        if (composition.vibrateOnBackground(appContext, texEffect, spec)) {
            continuousStreaming = true
        }
    }

    private fun notifyObservers(effect: MochiHapticEffect, handled: Boolean, channel: String) {
        val ns = System.nanoTime()
        testEffectObserver?.invoke(effect, handled)
        testRecordObserver?.invoke(HapticDispatchRecord(effect, handled, channel, ns))
    }

    companion object {
        private const val UNSET_UPTIME_MS = Long.MIN_VALUE
        internal const val SAME_INSTANT_DEDUP_MS = 1L
        internal const val TICK_MIN_GAP_MS = 10L
        internal const val BOUNDARY_REFRACTORY_MS = 24L
        internal const val STALE_TICK_DROP_NANOS = 36_000_000L
        private const val MAX_QUEUE_DEPTH = 8
        private const val MODULATION_MIN_INTERVAL_NANOS = 10_000_000L
        private const val COMPOSITION_GRAIN_MIN_INTERVAL_NANOS = 26_000_000L
        private const val WATCHDOG_TIMEOUT_NANOS = 500_000_000L
        private const val WATCHDOG_POLL_NANOS = 120_000_000L

        @Volatile
        internal var testEffectObserver: ((MochiHapticEffect, Boolean) -> Unit)? = null

        @Volatile
        internal var testRecordObserver: ((HapticDispatchRecord) -> Unit)? = null

        @Volatile
        private var cachedApp: WeakReference<Context>? = null

        @Volatile
        private var cachedRuntime: MochiHapticRuntime? = null

        internal fun isShortCrispTransient(effect: MochiHapticEffect): Boolean = when (effect) {
            is MochiHapticEffect.SoundPaired,
            MochiHapticEffect.Tap,
            MochiHapticEffect.MicroTick,
            MochiHapticEffect.LightClick,
            MochiHapticEffect.Selection,
            is MochiHapticEffect.Tick,
            MochiHapticEffect.LowTick,
            MochiHapticEffect.Click,
            MochiHapticEffect.HeavyClick,
            is MochiHapticEffect.Boundary,
            MochiHapticEffect.ToggleOn,
            MochiHapticEffect.ToggleOff,
            MochiHapticEffect.ThresholdActivate,
            MochiHapticEffect.ThresholdDeactivate,
            MochiHapticEffect.DetentSnap,
            MochiHapticEffect.DetentPullOut,
            is MochiHapticEffect.LiquidCoalesce,
            is MochiHapticEffect.LiquidPinchOff,
            MochiHapticEffect.LongPressPop,
            MochiHapticEffect.DragPickup,
            MochiHapticEffect.DragDrop,
            MochiHapticEffect.Success,
            MochiHapticEffect.Warning,
            MochiHapticEffect.Error,
            MochiHapticEffect.Destructive,
            -> true

            else -> false
        }

        internal fun computeHasLinearActuator(
            xm: BackendXiaomi,
            rt: BackendRichTap?,
            env16: BackendAndroid16Envelope,
            comp: BackendAndroidComposition,
            sdkInt: Int = Build.VERSION.SDK_INT,
        ): Boolean = !xm.isExplicitRotor && (
            rt?.isAutoRouteEligible == true ||
                env16.supported ||
                xm.hasLinearMotor ||
                comp.canCompose ||
                (sdkInt >= Build.VERSION_CODES.Q && comp.hasAmplitudeControl && comp.supportsPredefinedClickAndTick)
            )

        fun of(context: Context): MochiHapticRuntime {
            val app = context.applicationContext ?: context
            val existing = cachedRuntime
            if (existing != null && cachedApp?.get() === app) return existing
            return synchronized(this) {
                val again = cachedRuntime
                if (again != null && cachedApp?.get() === app) {
                    again
                } else {
                    create(app).also {
                        cachedApp = WeakReference(app)
                        cachedRuntime = it
                    }
                }
            }
        }

        internal fun resetCacheForTesting() {
            synchronized(this) {
                cachedApp = null
                cachedRuntime = null
            }
        }

        private fun create(app: Context): MochiHapticRuntime {
            val hasPerm = runCatching {
                app.checkSelfPermission(Manifest.permission.VIBRATE) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)

            val comp = BackendAndroidComposition.probe(app, hasPerm)
            val env16 = BackendAndroid16Envelope.probe(comp.vibrator)
            val rt = BackendRichTap.probe(app, hasPerm)
            val xm = BackendXiaomi.probe(
                context = app,
                hasHardwarePrimitives = comp.supportedMask != 0 || env16.supported || rt?.isAutoRouteEligible == true,
                hasAmplitudeControl = comp.hasAmplitudeControl,
            )

            val activeBackend = when {
                hasPerm && rt?.isAutoRouteEligible == true -> MochiHapticBackend.RichTap
                xm.isCrispAvailable && xm.extVerified -> MochiHapticBackend.XiaomiCrisp
                hasPerm && comp.canCompose -> MochiHapticBackend.AndroidComposition
                hasPerm && env16.supported -> MochiHapticBackend.Android16Envelope
                xm.isCrispAvailable -> MochiHapticBackend.XiaomiCrisp
                else -> MochiHapticBackend.SystemView
            }

            val hasLinear = computeHasLinearActuator(xm, rt, env16, comp)

            val caps = MochiHapticCapabilities(
                hasVibrator = comp.hasVibrator,
                hasVibratePermission = hasPerm,
                hasLinearActuator = hasLinear,
                hasAmplitudeControl = comp.hasAmplitudeControl,
                activeBackend = activeBackend,
                supportsXiaomiCrisp = xm.isCrispAvailable,
                supportsRichTap = rt?.isAutoRouteEligible == true,
                richTapRealtimeLoop = rt?.isAutoRouteEligible == true && rt.supportsRealtimeLoopModulation,
                supportsAndroid16Envelope = env16.supported,
                supportsResonantSweep = env16.canSweepResonantFrequency,
                supportsComposition = comp.canCompose,
                supportedPrimitivesMask = comp.supportedMask,
                resonantFrequencyHz = env16.resonantFrequencyHz,
                qFactor = env16.qFactor,
                minFrequencyHz = env16.minFrequencyHz,
                maxFrequencyHz = env16.maxFrequencyHz,
                maxAccelerationGs = env16.maxAccelerationGs,
            )

            return MochiHapticRuntime(
                appContext = app,
                xiaomi = xm,
                richTap = rt,
                envelope16 = env16,
                composition = comp,
                capabilities = caps,
            )
        }
    }
}
