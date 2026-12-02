package com.learningloop.app.data

import android.content.Context

/**
 * 聚合验证回路的独立开关。
 *
 * 与「匿名使用统计」分开：默认关闭，必须由家长在隐私政策页显式加入。
 * 开启后只上传端侧计算好的统计值（正确率、题数等），
 * 不传单条作答、时间戳、设备标识，也不传题目或答案内容。
 */
object ValidationSettings {

    private const val PREFS = "validation_settings"
    private const val KEY_ENABLED = "enabled"

    /** 默认关闭；家长显式加入后才打开 */
    fun enabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
