package jr.brian.jarnfe.library

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import coil.decode.BitmapFactoryDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.SvgDecoder
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ThemeImageBuilderTest {
    private fun decoder(path: String, animate: Boolean) =
        themeImageBuilder(ApplicationProvider.getApplicationContext<Application>(), path, animate)
            .build()
            .decoderFactory

    private fun cacheKey(path: String, animate: Boolean) =
        themeImageBuilder(ApplicationProvider.getApplicationContext<Application>(), path, animate)
            .build()
            .memoryCacheKey

    @Test
    fun `a still frame never answers for the animation`() {
        assertNotEquals(cacheKey("/t/neon.webp", animate = true), cacheKey("/t/neon.webp", animate = false))
    }

    @Test
    fun `animated formats use the animating decoder`() {
        listOf("/t/neon.webp", "/t/neon.gif", "/t/NEON.WEBP").forEach { path ->
            assertTrue(path, decoder(path, animate = true) is ImageDecoderDecoder.Factory)
        }
    }

    @Test
    fun `other pictures stay still`() {
        assertTrue(decoder("/t/wall.png", animate = true) is BitmapFactoryDecoder.Factory)
        assertTrue(decoder("/t/logo.svg", animate = true) is SvgDecoder.Factory)
    }

    @Test
    fun `reduced motion keeps animated formats still`() {
        assertTrue(decoder("/t/neon.webp", animate = false) is BitmapFactoryDecoder.Factory)
        assertTrue(decoder("/t/neon.gif", animate = false) is BitmapFactoryDecoder.Factory)
    }
}
