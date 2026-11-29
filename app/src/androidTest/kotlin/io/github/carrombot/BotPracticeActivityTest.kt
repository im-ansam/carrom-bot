package io.github.carrombot

import android.os.SystemClock
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BotPracticeActivityTest {
    @Test
    fun previewsPlaysAndResetsWithoutPermissionSetup() {
        ActivityScenario.launch(BotPracticeActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> activity.button(R.string.bot_practice_preview).performClick() }
            awaitStatus(scenario, R.string.bot_practice_aim_ready)
            scenario.onActivity { activity -> activity.button(R.string.bot_practice_play).performClick() }
            awaitStatus(scenario, R.string.bot_practice_complete)
            scenario.onActivity { activity ->
                assertFalse(activity.button(R.string.bot_practice_play).isEnabled)
                activity.button(R.string.bot_practice_reset).performClick()
                assertTrue(activity.button(R.string.bot_practice_play).isEnabled)
            }
            awaitStatus(scenario, R.string.bot_practice_ready)
        }
    }

    private fun BotPracticeActivity.button(text: Int): Button = matchingText(text).filterIsInstance<Button>().single()

    private fun BotPracticeActivity.matchingText(text: Int): List<TextView> {
        val matches = arrayListOf<View>()
        val label = getString(text)
        window.decorView.findViewsWithText(matches, label, View.FIND_VIEWS_WITH_TEXT)
        return matches.filterIsInstance<TextView>().filter { it.text.toString() == label }
    }

    private fun awaitStatus(
        scenario: ActivityScenario<BotPracticeActivity>,
        text: Int,
    ) {
        val deadline = SystemClock.elapsedRealtime() + STATUS_TIMEOUT_MILLIS
        do {
            var found = false
            scenario.onActivity { activity -> found = activity.matchingText(text).isNotEmpty() }
            if (found) return
            SystemClock.sleep(POLL_MILLIS)
        } while (SystemClock.elapsedRealtime() < deadline)
        throw AssertionError("Expected practice status resource $text")
    }

    private companion object {
        const val STATUS_TIMEOUT_MILLIS = 12_000L
        const val POLL_MILLIS = 50L
    }
}
