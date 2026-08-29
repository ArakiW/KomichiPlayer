package live.komichi.player.shimeji

import android.graphics.Bitmap
import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import live.komichi.player.data.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class ShimejiServiceDeviceTest {
    @Test
    fun overlayServiceRendersAndRespondsToLiveSettings() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertTrue("SYSTEM_ALERT_WINDOW must be granted for this device test", Settings.canDrawOverlays(context))

        val prefs = AppPreferences(context)
        val oldCount = prefs.petCount
        val oldStyle = prefs.petStyle
        val oldSize = prefs.petSpriteDp
        val oldInset = prefs.petEdgeInsetDp
        val oldEnabled = prefs.petEnabled

        try {
            prefs.petEnabled = true
            prefs.petCount = 1
            prefs.petStyle = 0
            prefs.petSpriteDp = 120
            prefs.petEdgeInsetDp = 20
            ShimejiService.start(context)
            waitUntil { ShimejiService.running && ShimejiService.stateSummary.isNotBlank() }
            assertEquals(1, ShimejiService.stateSummary.split(',').size)

            instrumentation.uiAutomation.executeShellCommand("input keyevent KEYCODE_HOME").close()
            Thread.sleep(2_000)
            saveScreenshot(context, instrumentation.uiAutomation.takeScreenshot(), "shimeji-normal-15-device-test.png")

            prefs.petStyle = 1
            Thread.sleep(2_000)
            saveScreenshot(context, instrumentation.uiAutomation.takeScreenshot(), "shimeji-q-15-device-test.png")
        } finally {
            ShimejiService.stop(context)
            prefs.petCount = oldCount
            prefs.petStyle = oldStyle
            prefs.petSpriteDp = oldSize
            prefs.petEdgeInsetDp = oldInset
            prefs.petEnabled = oldEnabled
        }
    }

    private fun saveScreenshot(context: android.content.Context, screenshot: Bitmap, name: String) {
        assertTrue(screenshot.width > 0 && screenshot.height > 0)
        val output = File(context.getExternalFilesDir(null), name)
        FileOutputStream(output).use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitUntil(timeoutMs: Long = 8_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(100)
        }
        assertTrue("condition was not reached; state=${ShimejiService.stateSummary}", condition())
    }
}
