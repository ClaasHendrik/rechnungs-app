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
        // Centre icon: 288 dp area, masked by Android to a 192 dp circle (splash without icon background), 3x density.
        val d = 3f; val cx = w / 2f; val cy = h / 2f
        val icon = Bitmap.createBitmap((288 * d).toInt(), (288 * d).toInt(), Bitmap.Config.ARGB_8888)
        ContextCompat.getDrawable(ctx, R.drawable.splash_icon)!!.apply { setBounds(0, 0, icon.width, icon.height); draw(Canvas(icon)) }
        val masked = Bitmap.createBitmap(icon.width, icon.height, Bitmap.Config.ARGB_8888)
        Canvas(masked).apply {
            val p = Paint(Paint.ANTI_ALIAS_FLAG); drawCircle(icon.width / 2f, icon.height / 2f, 96 * d, p)
            p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN); drawBitmap(icon, 0f, 0f, p)
        }
        c.drawBitmap(masked, cx - 144 * d, cy - 144 * d, null)
        ContextCompat.getDrawable(ctx, R.drawable.splash_branding)!!.apply {
            setBounds((cx - 100 * d).toInt(), (h - 60 * d - 78 * d).toInt(), (cx + 100 * d).toInt(), (h - 60 * d).toInt()); draw(c)
        }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun splashLight() = render("R98_Start_01_hell")
    @Config(qualifiers = "night") @Test fun splashDark() = render("R98_Start_02_dunkel")
}
