package com.learningloop.app.ui.tts

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.learningloop.app.data.VoiceSettings
import com.learningloop.app.engine.TtsController

/**
 * 进程内唯一的 TTS 引擎。
 *
 * 为什么必须唯一：每次 new TextToSpeech 都是一条独立的客户端连接，
 * 只有创建它的那个实例调用 stop() 才会打断它自己的播报。
 * 只要同时存在第二个实例（页面各自 remember、初始化竞态、页面切换时的重建），
 * 就可能出现「上一题的声音一直播、只有结束应用进程才停」的现象。
 */
object SharedTts {

    @Volatile
    private var instance: TtsController? = null

    fun of(context: Context): TtsController {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: run {
                val app = context.applicationContext
                TtsController(app, VoiceSettings(app)).also { instance = it }
            }
        }
    }

    /** 进程级停止；任何页面都可以调用，命中同一个引擎 */
    fun stop() {
        instance?.stop()
    }
}

/**
 * 页面级入口：始终返回同一个进程级实例。
 * 页面销毁时不再 shutdown，否则会把其他页面正在用的引擎一起关掉。
 */
@Composable
fun rememberTtsController(): TtsController {
    val context = LocalContext.current
    return SharedTts.of(context)
}
