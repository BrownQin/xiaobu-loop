package com.learningloop.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.learningloop.app.data.ValidationSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 聚合验证回路默认关闭，必须显式加入。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ValidationSettingsTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun defaultOff() {
        assertFalse(ValidationSettings.enabled(context))
    }

    @Test
    fun explicitOptIn() {
        ValidationSettings.setEnabled(context, true)
        assertTrue(ValidationSettings.enabled(context))
        ValidationSettings.setEnabled(context, false)
        assertFalse(ValidationSettings.enabled(context))
    }
}
