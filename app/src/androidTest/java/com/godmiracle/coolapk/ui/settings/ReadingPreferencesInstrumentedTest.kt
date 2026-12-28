package com.godmiracle.coolapk.ui.settings

import android.content.pm.PackageManager
import androidx.fragment.app.Fragment
import androidx.preference.ListPreference
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.godmiracle.coolapk.ui.feed.FeedReplySort
import com.godmiracle.coolapk.ui.topic.TopicReadingSelection
import com.godmiracle.coolapk.ui.topic.TopicSort
import com.godmiracle.coolapk.util.PrefManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.io.File

@RunWith(AndroidJUnit4::class)
class ReadingPreferencesInstrumentedTest {
    private fun findPreferences(fragments: List<Fragment>): SettingsPreferenceFragment? {
        for (fragment in fragments) {
            if (fragment is SettingsPreferenceFragment) return fragment
            findPreferences(fragment.childFragmentManager.fragments)?.let { return it }
        }
        return null
    }

    @Test
    fun preferencesPersistAndRemainIndependentOnActualSettingsScreen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        // 防止误在正式包或可联网的普通 Debug 上执行专用验收。
        assertTrue(context.packageName.startsWith("com.godmiracle.coolapk.readingqa"))
        assertEquals(PackageManager.PERMISSION_DENIED,
            context.checkSelfPermission(android.Manifest.permission.INTERNET))
        val original = listOf(PrefManager.defaultReplySort, PrefManager.defaultTopicSort, PrefManager.defaultProductSort)
        try {
            PrefManager.defaultReplySort = "LATEST"
            PrefManager.defaultTopicSort = "LATEST"
            PrefManager.defaultProductSort = "LATEST"
            ActivityScenario.launch(SettingsActivity::class.java).use { scenario ->
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    val fragment = requireNotNull(findPreferences(activity.supportFragmentManager.fragments))
                    val reply = requireNotNull(fragment.findPreference<ListPreference>("defaultReplySort"))
                    val topic = requireNotNull(fragment.findPreference<ListPreference>("defaultTopicSort"))
                    val product = requireNotNull(fragment.findPreference<ListPreference>("defaultProductSort"))
                    assertEquals("LATEST", reply.value)
                    assertEquals("LATEST", topic.value)
                    assertEquals("LATEST", product.value)
                    reply.value = "HOT"
                    topic.value = "DEFAULT"
                    product.value = "LATEST"
                    assertEquals("HOT", PrefManager.defaultReplySort)
                    assertEquals("DEFAULT", PrefManager.defaultTopicSort)
                    assertEquals("LATEST", PrefManager.defaultProductSort)
                }
                scenario.recreate()
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    val fragment = requireNotNull(findPreferences(activity.supportFragmentManager.fragments))
                    val reply = requireNotNull(fragment.findPreference<ListPreference>("defaultReplySort"))
                    val topic = requireNotNull(fragment.findPreference<ListPreference>("defaultTopicSort"))
                    val product = requireNotNull(fragment.findPreference<ListPreference>("defaultProductSort"))
                    assertEquals("HOT", reply.value)
                    assertEquals("DEFAULT", topic.value)
                    assertEquals("LATEST", product.value)
                    assertEquals(FeedReplySort.HOT, FeedReplySort.fromPreference(reply.value))
                    assertEquals(0, TopicReadingSelection.selectedIndex(listOf("最近回复", "最新发布"), 0, TopicSort.fromPreference(topic.value)))
                    assertEquals(1, TopicReadingSelection.selectedIndex(listOf("最近回复", "最新发布"), 0, TopicSort.fromPreference(product.value)))
                    reply.value = "LATEST"
                    topic.value = "LATEST"
                    product.value = "LATEST"
                    fragment.scrollToPreference("defaultReplySort")
                }
                instrumentation.waitForIdleSync()
                // 真实设置与重建断言已完成。截图为辅助证据，不申请 UiAutomation；
                // 此设备 Android 17 的辅助服务重复注册会让 instrumentation 崩溃。
                Log.i("ReadingQA", "Preference assertions passed; collecting window-only evidence")
                val copyDone = CountDownLatch(1)
                var captured: Bitmap? = null
                scenario.onActivity { activity ->
                    val decor = activity.window.decorView
                    if (decor.width <= 0 || decor.height <= 0) {
                        copyDone.countDown()
                    } else {
                        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                        try {
                            PixelCopy.request(activity.window, bitmap, { result ->
                                if (result == PixelCopy.SUCCESS) captured = bitmap else bitmap.recycle()
                                copyDone.countDown()
                            }, Handler(Looper.getMainLooper()))
                        } catch (error: IllegalArgumentException) {
                            bitmap.recycle()
                            Log.w("ReadingQA", "Optional window capture unavailable", error)
                            copyDone.countDown()
                        }
                    }
                }
                if (copyDone.await(5, TimeUnit.SECONDS)) {
                    captured?.let { screenshot ->
                        File(context.filesDir, "reading-preferences.png").outputStream().use {
                            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                        screenshot.recycle()
                    }
                }

            }
        } finally {
            PrefManager.defaultReplySort = original[0]
            PrefManager.defaultTopicSort = original[1]
            PrefManager.defaultProductSort = original[2]
        }
    }
}
