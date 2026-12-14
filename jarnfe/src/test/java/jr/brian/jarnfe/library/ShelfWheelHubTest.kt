package jr.brian.jarnfe.library

import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfWheelHubTest {
    @Test
    fun `a hub right of the card is kept`() {
        assertEquals(ShelfWheel(-6.5f, 4.3f), shelfWheel(true, -6.5f, 4.3f))
    }

    @Test
    fun `a hub left of the card is kept`() {
        assertEquals(ShelfWheel(6.5f, -3.2f), shelfWheel(true, 6.5f, -3.2f))
    }
}
