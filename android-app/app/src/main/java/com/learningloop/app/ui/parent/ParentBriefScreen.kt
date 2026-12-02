package com.learningloop.app.ui.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.learningloop.app.ScreenHeader
import com.learningloop.app.engine.WeeklyBrief
import com.learningloop.app.engine.WeeklyBriefCalculator
import com.learningloop.app.ui.theme.LearningColors

/**
 * 本周学习简报：一屏看完本周做了什么，并可一键复制成文本发给家人。
 *
 * 与「学习报告」的分工：报告看长期能力地图，简报只看本周，说人话、能转发。
 */
@Composable
fun ParentBriefScreen(
    childName: String,
    brief: WeeklyBrief,
    onBack: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenHeader(
            title = "本周学习简报",
            subtitle = "$childName · 可复制发给家人",
            onBack = onBack
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = LearningColors.PrimaryLight.copy(alpha = 0.15f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "${brief.weekStartDay} 至 ${brief.weekEndDay}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BriefStat("做题", "${brief.questionCount} 道")
                    BriefStat("正确率", "${brief.accuracyPercent}%")
                    BriefStat("学习", "${brief.activeDays} 天")
                }
                Text(
                    WeeklyBriefCalculator.compareLine(brief),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                )
            }
        }

        Text("薄弱知识点", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (brief.weakPoints.isEmpty()) {
            Text(
                "暂无明显薄弱点，继续保持。",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        } else {
            brief.weakPoints.forEach { item -> WeakRow(item.kp, item.mastery, item.subject) }
        }

        Text("给家长的建议", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = LearningColors.SecondaryLight.copy(alpha = 0.18f)
            )
        ) {
            Text(
                brief.suggestion,
                modifier = Modifier.padding(14.dp),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f)
            )
        }

        Button(
            onClick = {
                clipboard.setText(
                    AnnotatedString(WeeklyBriefCalculator.toText(childName, brief))
                )
                copied = true
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LearningColors.PrimaryLight),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                if (copied) "已复制，去粘贴给家人" else "复制简报文本",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            "简报只统计本周，数据都在本机计算，不上传。",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun BriefStat(label: String, value: String) {
    Column {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        Text(value, fontSize = 21.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun WeakRow(kp: String, mastery: Int, subject: String) {
    val progress = (mastery / 100f).coerceIn(0f, 1f)
    val barColor = when {
        mastery < 40 -> LearningColors.WrongRed
        mastery < 60 -> LearningColors.AccentStar
        else -> LearningColors.CorrectGreen
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            WeeklyBriefCalculator.displayName(kp),
            modifier = Modifier.weight(1f),
            fontSize = 13.sp
        )
        Text(
            subject,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
        )
        Spacer(Modifier.width(6.dp))
        Box(modifier = Modifier.width(90.dp).height(8.dp).clip(RoundedCornerShape(4.dp))) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                color = barColor,
                trackColor = barColor.copy(alpha = 0.2f)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text("$mastery%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
