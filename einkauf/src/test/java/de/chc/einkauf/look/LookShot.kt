package de.chc.einkauf.look

import android.graphics.BitmapFactory
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import java.io.File

/*
 * C6 look check of this app: a measuring walk, not a regression test. It only runs with LOOK_AUDIT=1 and never fails
 * on a finding. Output: build/look/<config>/ in this module.
 *
 * LOOK_AUDIT=1 ./gradlew :einkauf:testDebugUnitTest --rerun --tests 'de.chc.einkauf.look.*'
 */

internal const val PHONE = "w360dp-h740dp-xhdpi"
internal const val TABLET = "w1333dp-h800dp-land-hdpi"
internal const val PAGE = "w360dp-h3200dp-xhdpi" // a very tall phone, so long forms are measured below the fold

internal val looking: Boolean get() = System.getenv("LOOK_AUDIT") == "1"

/** The phone's own text size, set before the screen starts. */
class TextSize(private val scale: Float) : ExternalResource() {
    override fun before() = RuntimeEnvironment.setFontScale(scale)
}

private fun write(cfg: String, name: String, lines: List<String>) =
    File("build/look/$cfg/$name.tsv").apply { parentFile!!.mkdirs() }.writeText(lines.joinToString("\n", postfix = "\n"))

/** Runs [go], then pictures and measures the topmost window. A step that fails is written down, not thrown. */
internal fun ComposeTestRule.look(cfg: String, name: String, go: () -> Unit) {
    val problem = runCatching { go(); waitForIdle(); Thread.sleep(150); waitForIdle() }.exceptionOrNull()
        ?.let { "$name\tWALK\t${it.javaClass.simpleName}: ${it.message?.lineSequence()?.firstOrNull()?.take(200)}\t\t0\t0\t0\t0" }
    val file = File("build/look/$cfg/$name.png").apply { parentFile!!.mkdirs() }
    captureScreenRoboImage(file, RoborazziOptions())
    val bmp = BitmapFactory.decodeFile(file.absolutePath)
    val merged = onAllNodes(isRoot()).fetchSemanticsNodes()
    val unmerged = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
    val top = merged.last()
    val offX = if (merged.size > 1) (bmp.width - top.size.width) / 2 else 0
    val offY = if (merged.size > 1) (bmp.height - top.size.height) / 2 else 0
    val found = LookAudit.audit(top, unmerged.last(), density.density, bmp, offX, offY).map { it.tsv(name) }
    write(cfg, name, listOfNotNull(problem) + found + "$name\tSEEN\t${merged.size} window(s), ${bmp.width}x${bmp.height}\t\t0\t0\t0\t0")
}
