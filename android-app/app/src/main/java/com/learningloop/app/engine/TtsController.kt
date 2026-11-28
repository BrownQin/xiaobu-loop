package com.learningloop.app.engine

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.learningloop.app.data.VoiceSettings
import java.util.Locale

/**
 * 系统 TTS 封装。
 *
 * 几个容易踩的坑，这里都做了规避：
 * 1) TextToSpeech 的初始化回调可能早于构造函数返回，此时成员 engine 还是 null，
 *    所以回调里只记状态，真正配置放到朗读前 / 回调后的主线程消息里；
 * 2) 部分引擎「设置音色」会把语速重置回默认，所以顺序必须是先音色、后语速；
 * 3) 音色选择优先「离线」中文音色，很多设备只有联网音色或根本没有中文语音，
 *    这时会通过 [onUnavailable] 通知界面去系统设置安装，而不是静默无声。
 *
 * 每次朗读都重新从 SharedPreferences 读取语速与音色，避免任何缓存导致「调了没用」。
 */
class TtsController(context: Context, private val settings: VoiceSettings) {

    enum class State {
        /** 引擎尚未初始化完成 */
        INITIALIZING,

        /** 有可用的中文语音 */
        READY,

        /** 引擎可用，但设备没有安装中文语音 */
        NO_CHINESE_VOICE,

        /** TTS 引擎初始化失败或被禁用 */
        UNAVAILABLE
    }

    private var engine: TextToSpeech? = null
    private var initialized = false
    private var state = State.INITIALIZING
    private val handler = Handler(Looper.getMainLooper())

    private var pendingText: String? = null
    private var pendingVoice: String? = null
    private var retryCount = 0

    /** 设备缺少中文语音 / 引擎不可用时回调，界面据此提示家长去系统设置 */
    var onUnavailable: (() -> Unit)? = null

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            initialized = status == TextToSpeech.SUCCESS
            handler.post {
                retryCount = 0
                state = when {
                    !initialized -> State.UNAVAILABLE
                    engine?.let { hasChineseVoice(it) } == true -> State.READY
                    else -> State.NO_CHINESE_VOICE
                }
                flushPending()
            }
        }
    }

    fun state(): State = state

    fun isReady(): Boolean = state == State.READY

    /** 设备上所有中文音色；部分引擎不暴露音色列表，此时返回空 */
    fun chineseVoices(): List<Voice> {
        val e = engine ?: return emptyList()
        if (!initialized) return emptyList()
        return runCatching { e.voices }.getOrNull()
            ?.filter { it.locale.language == Locale.CHINESE.language }
            ?.sortedBy { it.name }
            ?: emptyList()
    }

    /** 判断设备是否具备中文语音：优先看音色列表，退化到语言可用性查询 */
    private fun hasChineseVoice(e: TextToSpeech): Boolean {
        val voices = runCatching { e.voices }.getOrNull()
        if (!voices.isNullOrEmpty()) {
            return voices.any { it.locale.language == Locale.CHINESE.language }
        }
        val result = runCatching { e.isLanguageAvailable(Locale.SIMPLIFIED_CHINESE) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return result >= TextToSpeech.LANG_AVAILABLE
    }

    /** 优先离线中文音色，同优先级再按质量排序：联网音色在没有网络时同样会无声 */
    private fun bestVoice(e: TextToSpeech): Voice? =
        runCatching { e.voices }.getOrNull()
            ?.filter { it.locale.language == Locale.CHINESE.language }
            ?.sortedWith(
                compareByDescending<Voice> { !it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )
            ?.firstOrNull()

    /** 先音色、再语速、最后音调 */
    private fun configure(e: TextToSpeech, voiceOverride: String?) {
        val wanted = voiceOverride ?: settings.voiceName
        val voices = runCatching { e.voices }.getOrNull()
        val target = wanted?.let { name -> voices?.firstOrNull { it.name == name } }
            ?: bestVoice(e)
        if (target != null) {
            runCatching { e.voice = target }
        } else {
            runCatching { e.language = Locale.SIMPLIFIED_CHINESE }
        }
        runCatching { e.setSpeechRate(settings.rate) }
        runCatching { e.setPitch(1.0f) }
    }

    fun speak(text: String): Boolean = speakWith(null, text)

    /**
     * voiceOverride 为空时使用家长保存的音色。
     *
     * @return true 表示已交给引擎（或已排队等待初始化）；false 表示设备无可用的中文语音。
     */
    fun speakWith(voiceOverride: String?, text: String): Boolean {
        if (text.isBlank()) return false
        if (!initialized || engine == null) {
            pendingText = text
            pendingVoice = voiceOverride
            scheduleRetry()
            return true
        }
        if (state != State.READY) {
            onUnavailable?.invoke()
            return false
        }
        val e = engine ?: return false
        configure(e, voiceOverride)
        val result = e.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reading")
        if (result != TextToSpeech.SUCCESS) {
            onUnavailable?.invoke()
            return false
        }
        return true
    }

    private fun scheduleRetry() {
        if (retryCount >= 15) return
        retryCount++
        handler.postDelayed({
            if (initialized) flushPending() else scheduleRetry()
        }, 250)
    }

    private fun flushPending() {
        val text = pendingText ?: return
        if (!initialized) {
            scheduleRetry()
            return
        }
        pendingText = null
        speakWith(pendingVoice, text)
    }

    fun applyVoice() {
        val e = engine ?: return
        if (initialized) configure(e, null)
    }

    fun stop() {
        engine?.stop()
    }

    fun shutdown() {
        handler.removeCallbacksAndMessages(null)
        pendingText = null
        engine?.stop()
        engine?.shutdown()
        engine = null
        initialized = false
        state = State.INITIALIZING
    }
}
