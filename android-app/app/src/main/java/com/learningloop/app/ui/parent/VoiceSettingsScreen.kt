package com.learningloop.app.ui.parent

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.learningloop.app.ScreenHeader
import com.learningloop.app.data.VoiceSettings
import com.learningloop.app.engine.TtsController
import com.learningloop.app.ui.theme.LearningColors
import kotlinx.coroutines.delay

/**
 * 家长端「朗读与声音」：把读题相关的检查与系统设置入口收拢到后台，
 * 孩子答题页保持干净，只在失败时留一行提示。
 */
@Composable
fun VoiceSettingsScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val settings = remember { VoiceSettings(context) }
    val tts = remember { TtsController(context, settings) }
    val audio = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var state by remember { mutableStateOf(tts.state()) }
    var issue by remember { mutableStateOf<TtsController.Issue?>(null) }
    var rate by remember { mutableStateOf(settings.rate) }
    var volume by remember { mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    DisposableEffect(tts) {
        tts.onIssue = { issue = it }
        onDispose { tts.shutdown() }
    }

    LaunchedEffect(tts) {
        repeat(15) {
            state = tts.state()
            if (state != TtsController.State.INITIALIZING) return@LaunchedEffect
            delay(200)
        }
    }

    // 从系统设置返回后音量可能已变，页面停留时每秒刷新
    LaunchedEffect(Unit) {
        while (true) {
            volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(
            title = "朗读与声音",
            subtitle = "孩子答题页的读题声音在这里检查",
            onBack = onBack
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("当前状态", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                StatusRow("语音引擎", when (state) {
                    TtsController.State.READY -> "正常"
                    TtsController.State.INITIALIZING -> "正在检查…"
                    TtsController.State.NO_CHINESE_VOICE -> "缺少中文语音包"
                    TtsController.State.UNAVAILABLE -> "系统语音引擎不可用"
                })
                StatusRow("媒体音量", "$volume / $maxVolume" + if (volume == 0) "（已静音）" else "")
                StatusRow("朗读语速", VoiceSettings.rateLabel(rate))
                if (issue != null) {
                    Text(
                        issueText(issue!!),
                        fontSize = 12.sp,
                        color = LearningColors.WrongRed
                    )
                }
                Button(
                    onClick = {
                        issue = null
                        tts.speak("宝宝你好，我们一起开始读题吧。")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = LearningColors.PrimaryLight),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("试听一句", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("朗读语速", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceSettings.RATES.forEach { option ->
                        val selected = kotlin.math.abs(option - rate) < 0.01f
                        Button(
                            onClick = {
                                settings.rate = option
                                rate = option
                                tts.applyVoice()
                                tts.speak("宝宝的朗读速度调好了。")
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) LearningColors.PrimaryLight
                                else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text(VoiceSettings.rateLabel(option), fontSize = 14.sp) }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("还是没声音？按顺序检查", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "1. 把媒体音量调大（不是通话音量）。\n" +
                        "2. 系统「文字转语音」里确认已启用中文语音包。\n" +
                        "3. 回来点「试听一句」，能听到就说明设置成功。",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    lineHeight = 20.sp
                )
                Button(
                    onClick = { openSoundSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("打开系统声音设置", fontSize = 14.sp) }
                Button(
                    onClick = { openTtsSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("打开系统文字转语音设置", fontSize = 14.sp) }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

private fun issueText(issue: TtsController.Issue): String = when (issue) {
    TtsController.Issue.ENGINE_UNAVAILABLE -> "系统语音引擎没有启动，请检查系统「文字转语音」设置。"
    TtsController.Issue.NO_CHINESE_VOICE -> "没有找到中文语音，请安装或启用中文语音包。"
    TtsController.Issue.SPEAK_FAILED -> "已发出朗读请求但没有开始播报，请检查媒体音量和语音包。"
}

private fun openSoundSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

private fun openTtsSettings(context: Context) {
    runCatching {
        context.startActivity(
            Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
