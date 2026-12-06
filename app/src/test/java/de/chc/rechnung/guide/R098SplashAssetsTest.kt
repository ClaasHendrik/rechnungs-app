package de.chc.rechnung.guide

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the start-screen assets (0.9.7): app icon as a launcher would mask it (circle) and the splash layout
 * (centre icon on its Midnight circle + Kontor lockup at the bottom), light and dark. Visual check only –
 * the real system splash cannot run under Robolectric.
 */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
class R098SplashAssetsTest {
    private val dir = File(System.getProperty("shots.dir") ?: "build/guide-shots").apply { mkdirs() }

    private fun render(name: String) {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val w = 1080; val h = 2000
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(ContextCompat.getColor(ctx, R.color.splash_background))
        // Centre icon: 240 dp area, 160 dp visible circle (Android 12 splash with icon background) at 3x density.
        val d = 3f; val cx = w / 2f; val cy = h / 2f
        c.drawCircle(cx, cy, 80 * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(ctx, R.color.ic_launcher_background) })
        ContextCompat.getDrawable(ctx, R.drawable.ic_launcher_foreground)!!.apply {
            setBounds((cx - 120 * d).toInt(), (cy - 120 * d).toInt(), (cx + 120 * d).toInt(), (cy + 120 * d).toInt()); draw(c)
        }
        ContextCompat.getDrawable(ctx, R.drawable.splash_branding)!!.apply {
            setBounds((cx - 100 * d).toInt(), (h - 60 * d - 78 * d).toInt(), (cx + 100 * d).toInt(), (h - 60 * d).toInt()); draw(c)
        }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun splashLight() = render("R98_Start_01_hell")
    @Config(qualifiers = "night") @Test fun splashDark() = render("R98_Start_02_dunkel")
}
