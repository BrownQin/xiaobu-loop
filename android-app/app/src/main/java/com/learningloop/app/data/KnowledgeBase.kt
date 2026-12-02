package com.learningloop.app.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * 题库配套知识库（v1）。
 *
 * 题目负责「考什么」，知识库负责「不会时怎么讲」：
 * 每个锚点对应一张知识卡，包含核心概念、三步辅导、常见错误和家长陪练提示。
 * 答错时由答题结果页读取，生成孩子能听懂的口头化辅导；完全离线，随 APK 发版。
 */
data class Coaching(
    val anchorCode: String,
    val title: String,
    val concept: String,
    val steps: List<String>,
    val pitfalls: List<String>,
    val parentTip: String
) {
    /** 朗读用文本：概念 + 三步辅导 + 家长提示 */
    fun speechText(): String = buildString {
        if (concept.isNotBlank()) append(concept).append("。")
        steps.forEachIndexed { index, step ->
            append("第${index + 1}步，").append(step)
            if (!step.endsWith("。")) append("。")
        }
        if (parentTip.isNotBlank()) append("家长可以这样陪：").append(parentTip)
    }
}

object KnowledgeBase {

    const val ASSET_NAME = "knowledge_base.json"

    @Volatile
    private var cache: Map<String, Coaching>? = null

    /** 读取某个锚点的知识卡；没有配置时返回 null，界面自动隐藏辅导区 */
    fun forAnchor(context: Context, anchorCode: String): Coaching? {
        if (anchorCode.isBlank()) return null
        return load(context)[anchorCode]
    }

    fun load(context: Context): Map<String, Coaching> {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val parsed = runCatching {
                context.assets.open(ASSET_NAME)
                    .bufferedReader()
                    .use { it.readText() }
                    .let { parse(it) }
            }.getOrDefault(emptyMap())
            cache = parsed
            return parsed
        }
    }

    /** 解析知识库 JSON，供加载与单元测试共用 */
    fun parse(text: String): Map<String, Coaching> {
        if (text.isBlank()) return emptyMap()
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return emptyMap()
        val entries = runCatching { root["entries"]?.jsonArray }.getOrNull()
            ?: return emptyMap()
        val out = LinkedHashMap<String, Coaching>()
        entries.forEach { element ->
            val obj = runCatching { element.jsonObject }.getOrNull() ?: return@forEach
            val code = obj.string("anchorCode")
            if (code.isEmpty()) return@forEach
            out[code] = Coaching(
                anchorCode = code,
                title = obj.string("title"),
                concept = obj.string("concept"),
                steps = obj.stringList("steps"),
                pitfalls = obj.stringList("pitfalls"),
                parentTip = obj.string("parentTip")
            )
        }
        return out
    }

    private fun JsonObject.string(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.stringList(key: String): List<String> =
        runCatching {
            this[key]?.jsonArray?.mapNotNull { item ->
                item.jsonPrimitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            }.orEmpty()
        }.getOrDefault(emptyList())
}
