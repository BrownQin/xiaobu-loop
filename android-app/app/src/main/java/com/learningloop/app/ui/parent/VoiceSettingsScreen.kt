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
 * ??????????:????????????????????,
 * ?????????,???????????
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

    // ??????????????,?????????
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
            title = "?????",
            subtitle = "???????????????",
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
                Text("????", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                StatusRow("????", when (state) {
                    TtsController.State.READY -> "??"
                    TtsController.State.INITIALIZING -> "????."
                    TtsController.State.NO_CHINESE_VOICE -> "???????"
                    TtsController.State.UNAVAILABLE -> "?????????"
                })
                StatusRow("????", "$volume / $maxVolume" + if (volume == 0) "(???)" else "")
                StatusRow("????", VoiceSettings.rateLabel(rate))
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
                        tts.speak("????,??????????")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = LearningColors.PrimaryLight),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("????", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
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
                Text("????", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceSettings.RATES.forEach { option ->
                        val selected = kotlin.math.abs(option - rate) < 0.01f
                        Button(
                            onClick = {
                                settings.rate = option
                                rate = option
                                tts.applyVoice()
                                tts.speak("???????????")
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
                Text("???????????", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    "1. ???????(??????)?\n" +
                        "2. ?????????????????????\n" +
                        "3. ?????????,???????????",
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
                ) { Text("????????", fontSize = 14.sp) }
                Button(
                    onClick = { openTtsSettings(context) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("???????????", fontSize = 14.sp) }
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
    TtsController.Issue.ENGINE_UNAVAILABLE -> "??????????,???????????????"
    TtsController.Issue.NO_CHINESE_VOICE -> "????????,????????????"
    TtsController.Issue.SPEAK_FAILED -> "??????????????,????????????"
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
