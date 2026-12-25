package de.chc.rechnung.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.createMainThreadComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 756 (A8): amounts in the style's figures font – Teko only from 22 sp, never with „Besonders gut lesbar“. */
@RunWith(AndroidJUnit4::class)
class FiguresFontTest {
    @get:Rule val compose = createMainThreadComposeRule()

    private fun familyFor(style: AppStyle, size: Float, legible: Boolean = false): FontFamily? {
        var out: FontFamily? = null
        compose.setContent {
            CompositionLocalProvider(LocalStyleSpec provides style.spec) {
                MaterialTheme(typography = typographyFor(legible, style.headingFont, style.spec.bodyFont)) {
                    out = figures(TextStyle(fontSize = size.sp)).fontFamily
                }
            }
        }
        compose.waitForIdle()
        return out
    }

    @Test fun driveInUsesRobotoMono() = assertEquals(RobotoMonoFigures, familyFor(de.chc.rechnung.ui.theme.styles.DRIVE_IN, 16f))
}

@RunWith(AndroidJUnit4::class)
class FiguresFontTekoTest {
    @get:Rule val compose = createMainThreadComposeRule()
    @Test fun anstossOnlyBig() {
        var small: FontFamily? = null; var big: FontFamily? = null
        compose.setContent {
            CompositionLocalProvider(LocalStyleSpec provides de.chc.rechnung.ui.theme.styles.ANSTOSS.spec) {
                small = figures(TextStyle(fontSize = 16.sp)).fontFamily
                big = figures(TextStyle(fontSize = 24.sp)).fontFamily
            }
        }
        compose.waitForIdle()
        assertEquals(null, small)
        assertEquals(TekoFigures, big)
    }
}

@RunWith(AndroidJUnit4::class)
class FiguresFontLegibleTest {
    @get:Rule val compose = createMainThreadComposeRule()
    @Test fun legibleWins() {
        var f: FontFamily? = null
        compose.setContent {
            CompositionLocalProvider(LocalStyleSpec provides de.chc.rechnung.ui.theme.styles.DRIVE_IN.spec) {
                MaterialTheme(typography = typographyFor(true)) { f = figures(TextStyle(fontSize = 16.sp)).fontFamily }
            }
        }
        compose.waitForIdle()
        assertEquals(null, f)
    }
}
