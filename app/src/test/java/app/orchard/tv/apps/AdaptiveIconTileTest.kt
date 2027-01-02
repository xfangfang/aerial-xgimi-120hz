package app.orchard.tv.apps

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Adaptive icons whose background is a plain gradient keep their own two layers. They used to be
 * taken for one plate: Aerial rebuilt the background and faded translucent foreground details
 * such as wiliwili's gamepad outline.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdaptiveIconTileTest {
    @Before fun setUp() {
        TileArtFactory.useCanvasDensity(2f)
        TileArtFactory.unified = true
    }

    /** A white mark with a larger, faint grey shape behind it. */
    private class MarkedForeground : Drawable() {
        override fun draw(canvas: Canvas) {
            canvas.drawRect(
                bounds.left + bounds.width() * 0.25f, bounds.top + bounds.height() * 0.3f,
                bounds.left + bounds.width() * 0.75f, bounds.top + bounds.height() * 0.7f,
                Paint().apply { color = Color.argb(51, 216, 216, 216) },
            )
            canvas.drawRect(
                bounds.left + bounds.width() * 0.35f, bounds.top + bounds.height() * 0.4f,
                bounds.left + bounds.width() * 0.65f, bounds.top + bounds.height() * 0.6f,
                Paint().apply { color = Color.WHITE },
            )
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class GradientBackground : Drawable() {
        override fun draw(canvas: Canvas) {
            // Solid strips rather than a shader, so Robolectric's Canvas paints the same ramp.
            val strips = 32
            for (i in 0 until strips) {
                val t = i / (strips - 1f)
                val top = bounds.top + bounds.height() * i / strips
                val bottom = bounds.top + bounds.height() * (i + 1) / strips
                canvas.drawRect(
                    bounds.left.toFloat(), top.toFloat(), bounds.right.toFloat(), bottom.toFloat(),
                    Paint().apply {
                        color = Color.rgb(255, (122 + (35 - 122) * t).toInt(), (167 + (103 - 167) * t).toInt())
                    },
                )
            }
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }

    @Test fun gradientBackgroundKeepsForegroundColorsAndTranslucentDetail() {
        val art = TileArtFactory.fromIcon(AdaptiveIconDrawable(GradientBackground(), MarkedForeground()))
        val fore = art.fore?.asAndroidBitmap() ?: error("foreground was flattened onto the plate")
        var faint = 0
        for (y in 0 until fore.height) for (x in 0 until fore.width) {
            if (Color.alpha(fore.getPixel(x, y)) in 30..80) faint++
        }
        assertTrue("the faint shape should survive unattenuated, got $faint pixels", faint > 100)

        val back = art.back.asAndroidBitmap()
        val top = back.getPixel(back.width / 2, 1)
        val bottom = back.getPixel(back.width / 2, back.height - 2)
        assertTrue("the background gradient should be kept", Color.red(top) == Color.red(bottom) &&
            (Color.green(top) != Color.green(bottom) || Color.blue(top) != Color.blue(bottom)))
    }

    @Test fun sharpShapesAreNotTakenForAGradient() {
        val n = 32
        val disc = IntArray(n * n) { i ->
            val y = i / n
            val x = i % n
            if ((x - n / 2) * (x - n / 2) + (y - n / 2) * (y - n / 2) < (n / 3) * (n / 3)) {
                0xFFFF0000.toInt()
            } else {
                0xFF00FF00.toInt()
            }
        }
        assertFalse(TileArtFactory.isGradient(disc, n))

        val ramp = IntArray(n * n) { i ->
            val y = i / n
            Color.rgb(255, 122 - y * 2, 167 - y * 2)
        }
        assertTrue(TileArtFactory.isGradient(ramp, n))
    }
}
