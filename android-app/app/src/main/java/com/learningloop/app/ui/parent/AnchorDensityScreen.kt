package com.learningloop.app.ui.parent

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.learningloop.app.ScreenHeader
import com.learningloop.app.data.AnchorCatalog
import com.learningloop.app.data.AnchorDef
import com.learningloop.app.data.AppDatabase
import com.learningloop.app.data.entity.Question
import com.learningloop.app.ui.theme.LearningColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 每格题量低于此值视为稀疏，需要补题 */
private const val MIN_PER_CELL = 2

private data class DensityRow(
    val anchor: AnchorDef,
    val topicName: String,
    val counts: Map<String, Int>
) {
    val total: Int get() = counts.values.sum()
    fun countOf(level: String): Int = counts[level] ?: 0
}

/**
 * 锚点密度热力表：把「锚点 × 记忆/理解/应用」的题量摊开看。
 *
 * 目的：避免某个锚点在某一层只有 1 道题，孩子一轮就答完、无法形成证据。
 * 稀疏格标红，可导出 CSV 交给题库维护时补题。
 */
@Composable
fun AnchorDensityScreen(
    stage: String,
    db: AppDatabase,
    onFixCell: (anchorCode: String, level: String) -> Unit = { _, _ -> },
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember(stage) { mutableStateOf<List<DensityRow>>(emptyList()) }
    var loading by remember(stage) { mutableStateOf(true) }

    LaunchedEffect(stage) {
        loading = true
        rows = withContext(Dispatchers.IO) {
            val questions = db.questionDao().listByStage(stage)
                .filter { it.enabled && it.type == Question.TYPE_CHOICE }
            buildRows(stage, questions)
        }
        loading = false
    }

    val sparseCells = rows.sumOf { row ->
        AnchorCatalog.levels.count { row.countOf(it) < MIN_PER_CELL }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val snapshot = rows
            scope.launch {
                val csv = buildCsv(snapshot)
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()
                            ?.use { it.write(csv) }
                    }
                }.onSuccess {
                    Toast.makeText(context, "知识点覆盖已导出，可用飞书表格或 Excel 打开", Toast.LENGTH_LONG).show()
                }.onFailure {
                    Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val stamp = remember {
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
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
            title = "知识点覆盖",
            subtitle = "看题库家底，不是孩子成绩",
            onBack = onBack
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = LearningColors.PrimaryLight.copy(alpha = 0.10f)
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    DensityStat("知识点", "${rows.size}")
                    DensityStat("题少的格", "$sparseCells")
                    DensityStat("可用题", "${rows.sumOf { it.total }}")
                }
                Text(
                    "这张表看的是题库，不是孩子成绩：每个知识点在记忆、理解、应用三层各有多少道题。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f)
                )
                Text(
                    "绿色=够用（≥$MIN_PER_CELL 题）；红色=题太少，孩子练几轮就会重复，建议补题。",
                    fontSize = 12.sp,
                    color = LearningColors.WrongRed.copy(alpha = 0.9f)
                )
                Text(
                    "点红色格子可直接去补题。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
                Text(
                    "记忆=记住；理解=懂为什么；应用=会解题。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
        }

        if (loading) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator()
                Text("正在统计题量…", fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    DensityHeader()
                    rows.forEachIndexed { index, row ->
                        if (index == 0 || rows[index - 1].topicName != row.topicName) {
                            Text(
                                row.topicName,
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f)
                            )
                        }
                        DensityRowView(row, onFixCell)
                    }
                }
            }

            Button(
                onClick = { exportLauncher.launch("知识点覆盖-$stamp.csv") },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = LearningColors.PrimaryLight),
                shape = RoundedCornerShape(12.dp)
            ) { Text("导出 CSV", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun DensityStat(label: String, value: String) {
    Column {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DensityHeader() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "知识点",
            modifier = Modifier.weight(2.4f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
        AnchorCatalog.levels.forEach { level ->
            Text(
                AnchorCatalog.levelLabel(level),
                modifier = Modifier.weight(1f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        }
        Text(
            "合计",
            modifier = Modifier.weight(0.9f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
    }
}

@Composable
private fun DensityRowView(
    row: DensityRow,
    onFixCell: (anchorCode: String, level: String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            row.anchor.name,
            modifier = Modifier.weight(2.4f).padding(horizontal = 6.dp, vertical = 4.dp),
            fontSize = 13.sp
        )
        AnchorCatalog.levels.forEach { level ->
            val count = row.countOf(level)
            val sparse = count < MIN_PER_CELL
            DensityCell(
                text = "$count",
                modifier = Modifier.weight(1f),
                sparse = sparse,
                onClick = if (sparse) {
                    { onFixCell(row.anchor.code, level) }
                } else null
            )
        }
        Text(
            "${row.total}",
            modifier = Modifier.weight(0.9f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DensityCell(
    text: String,
    modifier: Modifier = Modifier,
    sparse: Boolean,
    onClick: (() -> Unit)? = null
) {
    val bg = if (sparse) LearningColors.WrongRed.copy(alpha = 0.14f)
             else LearningColors.CorrectGreen.copy(alpha = 0.12f)
    val fg = if (sparse) LearningColors.WrongRed
             else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
    Row(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text,
            modifier = Modifier
                .fillMaxWidth()
                .background(bg, RoundedCornerShape(6.dp))
                .border(
                    width = 1.dp,
                    color = if (sparse) LearningColors.WrongRed.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(6.dp)
                )
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
                .padding(vertical = 6.dp),
            fontSize = 13.sp,
            fontWeight = if (sparse) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            textAlign = TextAlign.Center
        )
    }
}

private fun buildRows(stage: String, questions: List<Question>): List<DensityRow> {
    val counts = questions
        .filter { it.anchorCode.isNotEmpty() }
        .groupBy { it.anchorCode to it.cognitiveLevel }
        .mapValues { it.value.size }

    return AnchorCatalog.forStage(stage).map { anchor ->
        DensityRow(
            anchor = anchor,
            topicName = AnchorCatalog.topicOf(anchor.code)?.name ?: "综合",
            counts = AnchorCatalog.levels.associateWith { counts[anchor.code to it] ?: 0 }
        )
    }
}

private fun buildCsv(rows: List<DensityRow>): String = buildString {
    append('\uFEFF')
    appendLine("知识点编号,知识点名称,知识板块,记忆,理解,应用,合计")
    rows.forEach { row ->
        append(row.anchor.code).append(',')
        append(csvCell(row.anchor.name)).append(',')
        append(csvCell(row.topicName)).append(',')
        AnchorCatalog.levels.forEach { level ->
            append(row.countOf(level)).append(',')
        }
        appendLine(row.total)
    }
}

private fun csvCell(value: String): String {
    if (value.none { it == ',' || it == '"' || it == '\n' }) return value
    return '"' + value.replace("\"", "\"\"") + '"'
}
