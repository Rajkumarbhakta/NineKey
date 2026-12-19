package com.rkexus.ninekey.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.LibraryView
import com.rkexus.ninekey.ui.icons.NineKeyIcons

/**
 * One game as a row, as in the Search results: icon, title, vendor · version, and an arrow.
 * [title] lets Search highlight the matched part.
 */
@Composable
fun GameRow(
    game: Game,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: AnnotatedString = AnnotatedString(game.title),
    shape: Shape = RectangleShape,
) {
    Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GameArt(game.iconPath, RoundedCornerShape(18.dp), Modifier.size(56.dp), iconFraction = 0.7f)
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(game.vendor, game.version).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(
                NineKeyIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * A row in a lazy list or grid that, with its neighbours, looks like one rounded card (as the
 * Search results): the first row has the top corners and 8dp above, the last the bottom ones.
 */
@Composable
fun GameListItem(game: Game, index: Int, count: Int, onClick: () -> Unit) {
    val first = index == 0
    val last = index == count - 1
    val corner = 20.dp
    val shape = RoundedCornerShape(
        topStart = if (first) corner else 0.dp,
        topEnd = if (first) corner else 0.dp,
        bottomStart = if (last) corner else 0.dp,
        bottomEnd = if (last) corner else 0.dp,
    )
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
        GameRow(
            game,
            onClick,
            Modifier.padding(top = if (first) 8.dp else 0.dp, bottom = if (last) 8.dp else 0.dp),
        )
    }
}

/** Top bar button: switches the Library and Favourites between grid and list. */
@Composable
fun LibraryViewButton(view: LibraryView, onChange: (LibraryView) -> Unit) {
    IconButton(onClick = { onChange(if (view == LibraryView.Grid) LibraryView.List else LibraryView.Grid) }) {
        if (view == LibraryView.Grid) {
            Icon(NineKeyIcons.ListView, contentDescription = "Show as list")
        } else {
            Icon(NineKeyIcons.Library, contentDescription = "Show as grid")
        }
    }
}
