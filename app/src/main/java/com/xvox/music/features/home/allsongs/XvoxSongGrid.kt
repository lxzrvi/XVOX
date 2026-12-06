package com.xvox.music.features.home.allsongs

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.effects.xvoxThumbBorder
import com.xvox.music.core.ui.effects.xvoxSongPress
import com.xvox.music.core.ui.effects.hiddenWhileHeld
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.features.home.XvoxSongArtwork

/** All songs as square cards, four per row: cover, title below it, then the artist. */
fun LazyListScope.allSongsGridItems(
    songs: List<Song>,
    currentSongId: Long?,
    selectedSongIds: Set<Long>,
    onSongClick: (Song) -> Unit,
    onSongLongClick: (Song) -> Unit
) {
    if (songs.isEmpty()) {
        item(key = "grid_empty") {
            Text(
                "No songs match your library filters",
                color = XvoxTheme.colors.secondaryText,
                fontSize = 13.sp,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }
    val rows = songs.chunked(4)
    items(
        count = rows.size,
        key = { "grid_row_${rows[it].first().id}" },
        contentType = { "grid_row" }
    ) { index ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rows[index].forEach { song ->
                GridSongCard(
                    song = song,
                    current = song.id == currentSongId,
                    selected = song.id in selectedSongIds,
                    onClick = { onSongClick(song) },
                    onMore = { onSongLongClick(song) },
                    modifier = Modifier.weight(1f)
                )
            }
            repeat(4 - rows[index].size) { Box(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun GridSongCard(
    song: Song,
    current: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = XvoxTheme.colors
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.xvoxSongPress(onClick = onClick, onLongClick = onMore, pressedScale = .95f)) {
        // A hairline border with only a sliver between it and the cover.
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .border(1.dp, colors.primaryText.copy(alpha = if (current) .5f else .16f), shape)
                .padding(2.5.dp)
        ) {
            XvoxSongArtwork(
                artwork = song.artworkUri,
                requestSize = 384,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(13.5.dp))
                    .background(if (selected) colors.accentSoft else colors.card)
            )
        }
        // Title and artist are exactly as wide as the cover and end in an ellipsis.
        Text(
            song.title,
            color = if (current) colors.primaryAccent else colors.primaryText,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = 15.sp,
            style = com.xvox.music.features.home.XvoxCompactLine,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )
        Text(
            song.artist.ifBlank { "Unknown artist" },
            color = colors.secondaryText,
            fontSize = 11.sp,
            lineHeight = 13.sp,
            style = com.xvox.music.features.home.XvoxCompactLine,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
