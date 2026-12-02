package com.learningloop.app.engine

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.learningloop.app.data.VoiceSettings
import java.util.Locale

/**
 * 系统 TTS 封装。
 *
 * 除了初始化时机、音色/语速顺序，还处理三类「点了没声音」：
 * 1) 设备没有中文语音或引擎不可用；
 * 2) 引擎存在但只有联网音色 / 数据缺失；
 * 3) 已调用 speak，但 4 秒内没有真正开始播报。
 *
 * 所有失败都会通过 [onIssue] 通知界面，给出明确原因和处理入口。
 */
class TtsController(context: Context, private val settings: VoiceSettings) {

    private val appContext: Context = context.applicationContext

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

    enum class Issue {
        ENGINE_UNAVAILABLE,
        NO_CHINESE_VOICE,
        SPEAK_FAILED
    }

    private var engine: TextToSpeech? = null
    private var initialized = false
    private var state = State.INITIALIZING
    private val handler = Handler(Looper.getMainLooper())

    private var pendingText: String? = null
    private var pendingVoice: String? = null
    private var retryCount = 0

    private var currentUtterance: String? = null
    private var utteranceStarted = false

    /** 正在播报的 utterance；用于判断 stop() 之后声音是否真的停了 */
    private var speakingUtterance: String? = null

    /** 每次 stop / speak 自增，用于识别「延迟补停」是否已被新的播报取代 */
    private var stopToken = 0

    /** 设备缺少中文语音 / 引擎不可用 / 播报没开始时的回调 */
    var onIssue: ((Issue) -> Unit)? = null

    /** 兼容旧调用：任何失败都会触发 */
    var onUnavailable: (() -> Unit)? = null

    init {
        createEngine()
    }

    /**
     * 创建（或重建）引擎。
     *
     * 重建是 stop() 的兜底：个别第三方引擎对 stop() 无响应，
     * 只有断开客户端连接（shutdown）才会真正静音。
     */
    private fun createEngine() {
        engine = TextToSpeech(appContext) { status ->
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
        engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId == currentUtterance) {
                    utteranceStarted = true
                    speakingUtterance = utteranceId
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId == speakingUtterance) speakingUtterance = null
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == speakingUtterance) speakingUtterance = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == speakingUtterance) speakingUtterance = null
                if (utteranceId == currentUtterance) report(Issue.SPEAK_FAILED)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId == speakingUtterance) speakingUtterance = null
                if (utteranceId == currentUtterance) report(Issue.SPEAK_FAILED)
            }
        })
    }

    /** 硬复位：断掉当前连接并重建，用于 stop() 无效的设备 */
    private fun hardReset() {
        handler.removeCallbacksAndMessages(null)
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        engine = null
        initialized = false
        speakingUtterance = null
        currentUtterance = null
        utteranceStarted = false
        state = State.INITIALIZING
        retryCount = 0
        createEngine()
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

    /**
     * 先语言、再音色、最后语速与音调。
     *
     * 有些引擎必须先把语言切到中文，再设音色；顺序反了会静默失败。
     * 返回 false 表示这台设备当前配置不出中文播报。
     */
    private fun configure(e: TextToSpeech, voiceOverride: String?): Boolean {
        val langResult = runCatching { e.setLanguage(Locale.SIMPLIFIED_CHINESE) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)

        val wanted = voiceOverride ?: settings.voiceName
        val voices = runCatching { e.voices }.getOrNull()
        val target = wanted?.let { name -> voices?.firstOrNull { it.name == name } }
            ?: bestVoice(e)
        val voiceSet = target != null &&
            runCatching { e.voice = target; true }.getOrDefault(false)

        runCatching { e.setSpeechRate(settings.rate) }
        runCatching { e.setPitch(1.0f) }
        runCatching {
            e.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .build()
            )
        }

        val currentLang = runCatching { e.voice?.locale?.language ?: e.language?.language }
            .getOrNull()
        return voiceSet || langResult >= TextToSpeech.LANG_AVAILABLE ||
            currentLang == Locale.CHINESE.language
    }

    fun speak(text: String): Boolean = speakWith(null, text)

    /**
     * voiceOverride 为空时使用家长保存的音色。
     *
     * @return true 表示已交给引擎（或已排队等待初始化）；false 表示当前无法播报。
     */
    fun speakWith(voiceOverride: String?, text: String): Boolean {
        if (text.isBlank()) return false
        // 新播报开始：作废此前 stop() 排的延迟补停，避免刚开口就被补停掐掉
        stopToken++
        if (!initialized || engine == null) {
            pendingText = text
            pendingVoice = voiceOverride
            scheduleRetry()
            return true
        }
        if (state == State.UNAVAILABLE || state == State.NO_CHINESE_VOICE) {
            report(
                if (state == State.UNAVAILABLE) Issue.ENGINE_UNAVAILABLE
                else Issue.NO_CHINESE_VOICE
            )
            return false
        }
        val e = engine ?: return false
        if (!configure(e, voiceOverride)) {
            state = State.NO_CHINESE_VOICE
            report(Issue.NO_CHINESE_VOICE)
            return false
        }

        val utterance = "reading-${System.currentTimeMillis()}"
        currentUtterance = utterance
        utteranceStarted = false
        speakingUtterance = utterance
        val result = e.speak(text, TextToSpeech.QUEUE_FLUSH, null, utterance)
        if (result != TextToSpeech.SUCCESS) {
            report(Issue.SPEAK_FAILED)
            return false
        }
        // 已调用 speak 但迟迟没有开始播报：多半是引擎数据缺失或被系统静音
        handler.postDelayed({
            if (currentUtterance == utterance && !utteranceStarted) {
                report(Issue.SPEAK_FAILED)
            }
        }, 4000)
        return true
    }

    private fun report(issue: Issue) {
        handler.post {
            onIssue?.invoke(issue)
            onUnavailable?.invoke()
        }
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

    /**
     * 立刻停止当前播报，并清掉排队 / 监控状态。
     *
     * 切题、离开页面时调用：仅靠 speak(QUEUE_FLUSH) 在部分引擎上不会立即中断，
     * 而且初始化期间攒下的 pendingText 在引擎就绪后还会被补播，造成「声音停留在上一题」。
     */
    fun stop() {
        stopToken++
        val token = stopToken
        pendingText = null
        pendingVoice = null
        currentUtterance = null
        utteranceStarted = false
        val e = engine
        if (e == null) {
            speakingUtterance = null
            return
        }
        val wasSpeaking = speakingUtterance
        runCatching { e.stop() }
        // 400ms 后确认：个别引擎对 stop() 无响应，只有断开连接才会静音（对应「杀进程才停」）；
        // 若期间已发起新的播报（token 变化）则不处理。
        handler.postDelayed({
            if (stopToken != token) return@postDelayed
            if (wasSpeaking != null && speakingUtterance == wasSpeaking) {
                hardReset()
            } else {
                runCatching { e.stop() }
            }
        }, 400)
    }

    fun shutdown() {
        stopToken++
        handler.removeCallbacksAndMessages(null)
        pendingText = null
        speakingUtterance = null
        engine?.stop()
        engine?.shutdown()
        engine = null
        initialized = false
        state = State.INITIALIZING
    }
}
