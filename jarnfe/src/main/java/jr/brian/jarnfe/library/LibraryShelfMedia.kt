package jr.brian.jarnfe.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import jr.brian.core.model.MediaKind
import jr.brian.core.ui.components.JarnText
import jr.brian.core.ui.theme.JarnTheme
import jr.brian.jarnfe.themekit.themeArt

/**
 * A game on a shelf as one piece of its media (a wheel of marquees), bare with no card behind it.
 * A game without that media shows its title.
 */
@Composable
internal fun LibraryShelfMedia(game: JarnLibraryGame, kind: MediaKind, slot: LibraryShelfSlotCard) {
    val context = LocalContext.current
    val library = remember(context) { context.jarnLibraryDataOrNull() }
    // Empty until the library answers, so the title does not flash before the art arrives.
    val path by produceState<String?>("", library, game.id, kind) {
        if (library == null) value = null
        library?.themeArt(game.id)?.collect { value = it.slots[kind]?.path }
    }
    Box(
        slot.modifier
            .fillMaxWidth()
            .aspectRatio(slot.aspectRatio)
            .clickable(onClick = slot.onClick)
            .semantics { contentDescription = slot.description }
            .graphicsLayer { alpha = slot.artAlpha() },
        contentAlignment = Alignment.Center,
    ) {
        val shown = path
        when {
            shown == null -> JarnText(game.title, JarnTheme.type.labelStrong, JarnTheme.colors.textHigh, maxLines = 2)
            shown.isNotBlank() -> Box(Modifier.fillMaxSize()) {
                LibraryArt(shown, game.title, ContentScale.Fit)
            }
        }
    }
}
