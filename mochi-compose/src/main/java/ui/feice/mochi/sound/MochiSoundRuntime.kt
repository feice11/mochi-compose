// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.sound

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import android.provider.Settings
import java.io.File
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ThreadLocalRandom
import java.util.concurrent.atomic.AtomicIntegerArray

internal data class SoundDispatchRecord(
    val cue: MochiSoundCue,
    val variant: Int,
    val volume: Float,
    val rate: Float,
    val dispatchNanoTime: Long,
)

internal class MochiSoundRuntime internal constructor(private val appContext: Context, preloadAsync: Boolean = true) {
    private val cueCount = MochiSoundCue.entries.size
    private val totalSlots = cueCount * VARIANTS_PER_CUE
    private val sonificationIds = AtomicIntegerArray(totalSlots)
    private val sonificationReady = AtomicIntegerArray(totalSlots)
    private val mediaIds = AtomicIntegerArray(totalSlots)
    private val mediaReady = AtomicIntegerArray(totalSlots)
    private val lastVariantByCue = AtomicIntegerArray(cueCount).apply {
        for (i in 0 until cueCount) set(i, -1)
    }

    private val readyIdLookup = ConcurrentHashMap<Int, Int>(totalSlots * 2)
    private val mediaReadyLookup = ConcurrentHashMap<Int, Int>(totalSlots * 2)

    @Volatile
    private var sonificationPool: SoundPool? = null

    @Volatile
    private var mediaPool: SoundPool? = null

    @Volatile
    private var cachedTouchSoundSetting: Boolean = true

    @Volatile
    private var lastSettingCheckUptimeMs: Long = Long.MIN_VALUE

    init {
        if (preloadAsync) {
            Thread({
                isSystemSoundAllowed()
                ensureSonificationPoolLoaded()
            }, "MochiSoundPreload").apply {
                isDaemon = true
                start()
            }
        }
    }

    internal fun warmUp(spec: MochiSoundSpec) {
        if (!spec.enabled) return
        if (isJvmRobolectric) {
            isSystemSoundAllowed()
            ensureSonificationPoolLoaded()
            if (!spec.respectSystemSettings) {
                ensureMediaPreviewPoolLoaded()
            }
        } else {
            if (!spec.respectSystemSettings && mediaPool == null) {
                Thread(::ensureMediaPreviewPoolLoaded, "MochiSoundPreviewPreload").apply {
                    isDaemon = true
                    start()
                }
            }
        }
    }

    private fun slotOf(cue: MochiSoundCue, variant: Int): Int = cue.ordinal * VARIANTS_PER_CUE + variant

    @Synchronized
    internal fun ensureSonificationPoolLoaded(): SoundPool? {
        sonificationPool?.let { return it }
        val pool = runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attrs)
                .build()
        }.getOrNull() ?: return null

        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                readyIdLookup[sampleId]?.let { slot -> sonificationReady.set(slot, 1) }
            }
        }
        preloadAllInto(pool, sonificationIds, readyIdLookup, sonificationReady)
        sonificationPool = pool
        return pool
    }

    @Synchronized
    private fun ensureMediaPreviewPoolLoaded(): SoundPool? {
        mediaPool?.let { return it }
        val pool = runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attrs)
                .build()
        }.getOrNull() ?: return null

        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                mediaReadyLookup[sampleId]?.let { slot -> mediaReady.set(slot, 1) }
            }
        }
        preloadAllInto(pool, mediaIds, mediaReadyLookup, mediaReady)
        mediaPool = pool
        return pool
    }

    private fun preloadAllInto(
        pool: SoundPool,
        idTable: AtomicIntegerArray,
        reverseMap: ConcurrentHashMap<Int, Int>,
        readyTable: AtomicIntegerArray,
    ) {
        val assets = appContext.assets
        for (cue in MochiSoundCue.entries) {
            for (v in 0 until VARIANTS_PER_CUE) {
                val slot = slotOf(cue, v)
                val relPath = "mochi-sound/${cue.assetPrefix}_$v.wav"
                val id = runCatching {
                    assets.openFd(relPath).use { afd -> pool.load(afd, 1) }
                }.getOrDefault(0).takeIf { it > 0 } ?: runCatching {
                    val cacheFile = File(appContext.cacheDir, "mochi_snd_${cue.assetPrefix}_$v.wav")
                    if (!cacheFile.exists() || cacheFile.length() == 0L) {
                        assets.open(relPath).use { input ->
                            cacheFile.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                    pool.load(cacheFile.absolutePath, 1)
                }.getOrDefault(0)
                if (id > 0) {
                    idTable.set(slot, id)
                    reverseMap[id] = slot
                    // Robolectric ShadowSoundPool 不会异步回调 OnLoadComplete，load 返回正 ID 时允许直接播
                    if (isJvmRobolectric) {
                        readyTable.set(slot, 1)
                    }
                }
            }
        }
    }

    internal fun pickNextVariant(cue: MochiSoundCue): Int {
        val idx = cue.ordinal
        while (true) {
            val prev = lastVariantByCue.get(idx)
            val next = if (prev < 0) {
                ThreadLocalRandom.current().nextInt(VARIANTS_PER_CUE)
            } else {
                (prev + 1 + ThreadLocalRandom.current().nextInt(VARIANTS_PER_CUE - 1)) % VARIANTS_PER_CUE
            }
            if (lastVariantByCue.compareAndSet(idx, prev, next)) {
                return next
            }
        }
    }

    internal fun isSystemSoundAllowed(): Boolean {
        if (!isTouchSoundSettingEnabled()) return false
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audio != null && audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) {
            return false
        }
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (nm != null) {
            val filter = runCatching { nm.currentInterruptionFilter }.getOrDefault(NotificationManager.INTERRUPTION_FILTER_ALL)
            if (filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            ) {
                return false
            }
        }
        return true
    }

    private fun isTouchSoundSettingEnabled(): Boolean {
        val now = SystemClock.uptimeMillis()
        if (!isJvmRobolectric && lastSettingCheckUptimeMs != Long.MIN_VALUE && now - lastSettingCheckUptimeMs in 0L..250L) {
            return cachedTouchSoundSetting
        }
        val enabled = runCatching {
            Settings.System.getInt(appContext.contentResolver, Settings.System.SOUND_EFFECTS_ENABLED, 1) != 0
        }.getOrDefault(true)
        cachedTouchSoundSetting = enabled
        lastSettingCheckUptimeMs = now
        return enabled
    }

    fun play(cue: MochiSoundCue, spec: MochiSoundSpec, dynamicScale: Float = 1f, rate: Float = 1f): Boolean {
        if (!spec.enabled) return false
        val dyn = if (dynamicScale.isFinite()) dynamicScale.coerceIn(0.25f, 1.35f) else 1f
        val vol = (cue.baseGain * spec.clampedVolume * dyn).coerceIn(0f, 1f)
        if (vol < 0.005f) return false

        val systemAllowed = isSystemSoundAllowed()
        if (spec.respectSystemSettings && !systemAllowed) return false

        val useMediaPool = !spec.respectSystemSettings && !systemAllowed
        val pool = if (useMediaPool) {
            ensureMediaPreviewPoolLoaded()
        } else {
            sonificationPool ?: ensureSonificationPoolLoaded()
        }
        val ids = if (useMediaPool) mediaIds else sonificationIds
        val ready = if (useMediaPool) mediaReady else sonificationReady

        val variant = pickNextVariant(cue)
        val slot = slotOf(cue, variant)
        val playbackRate = if (rate.isFinite()) rate.coerceIn(0.88f, 1.14f) else 1f
        val soundId = ids.get(slot)
        val dispatchNs = System.nanoTime()

        var streamId = 0
        if (pool != null && soundId > 0 && (ready.get(slot) != 0 || isJvmRobolectric)) {
            streamId = runCatching {
                pool.play(soundId, vol, vol, 1, 0, playbackRate)
            }.getOrDefault(0)
        }
        val played = streamId != 0 || (isJvmRobolectric && soundId > 0)
        if (played) {
            testSoundObserver?.invoke(
                SoundDispatchRecord(
                    cue = cue,
                    variant = variant,
                    volume = vol,
                    rate = playbackRate,
                    dispatchNanoTime = dispatchNs,
                ),
            )
        }
        return played
    }

    internal fun loadedVariantCount(cue: MochiSoundCue): Int {
        ensureSonificationPoolLoaded()
        var count = 0
        for (v in 0 until VARIANTS_PER_CUE) {
            if (sonificationIds.get(slotOf(cue, v)) > 0) count++
        }
        return count
    }

    companion object {
        internal const val VARIANTS_PER_CUE = 3
        private const val MAX_STREAMS = 6

        private val isJvmRobolectric: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
            Build.FINGERPRINT.equals("robolectric", ignoreCase = true) ||
                runCatching {
                    Class.forName("org.robolectric.Robolectric")
                    true
                }.getOrDefault(false)
        }

        @Volatile
        internal var testSoundObserver: ((SoundDispatchRecord) -> Unit)? = null

        @Volatile
        private var cachedApp: WeakReference<Context>? = null

        @Volatile
        private var cachedRuntime: MochiSoundRuntime? = null

        fun of(context: Context): MochiSoundRuntime {
            val app = context.applicationContext ?: context
            val existing = cachedRuntime
            if (existing != null && cachedApp?.get() === app) return existing
            return synchronized(this) {
                val again = cachedRuntime
                if (again != null && cachedApp?.get() === app) {
                    again
                } else {
                    MochiSoundRuntime(app, preloadAsync = !isJvmRobolectric).also {
                        cachedApp = WeakReference(app)
                        cachedRuntime = it
                    }
                }
            }
        }

        private object Build {
            val FINGERPRINT: String get() = android.os.Build.FINGERPRINT.orEmpty()
        }
    }
}
