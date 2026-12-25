package de.chc.rechnung

import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** [TouchModeAsOnAPhone]: a new window gives its first field the focus only when a keyboard is used. */
@RunWith(AndroidJUnit4::class) @Config(sdk = [29, 34])
class TouchModeAsOnAPhoneTest {
    private fun firstFieldHasFocus(touch: Boolean): Boolean {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(touch)
        var focused = false
        ActivityScenario.launch(ComponentActivity::class.java).use { s ->
            s.onActivity { a ->
                val dialog = android.app.Dialog(a)
                val field = EditText(a)
                dialog.setContentView(field)
                dialog.show()
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                focused = field.isFocused
                dialog.dismiss()
            }
        }
        return focused
    }

    @Test fun touchLeavesTheFieldAlone() = assertEquals(false, firstFieldHasFocus(touch = true))
    @Test fun keyboardGetsTheFirstField() = assertEquals(true, firstFieldHasFocus(touch = false))
}
