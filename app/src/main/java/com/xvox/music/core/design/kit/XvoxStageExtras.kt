package com.xvox.music.core.design.kit

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.xvox.music.R
import com.xvox.music.core.design.theme.XvoxContinuousShape
import com.xvox.music.core.design.theme.XvoxTheme
import com.xvox.music.core.model.Song
import com.xvox.music.core.ui.blur.xvoxGlassRim
import com.xvox.music.core.ui.glass.xvoxClearGlassBackdrop
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.features.home.XvoxSongArtwork

/**
 * PrismalAGSL search: large title, a liquid-glass capsule field with leading magnifier, trailing
 * clear, and a Cancel button beside it — then a RESULTS caption over BitChord-styled glass rows.
 */
@Composable
fun StageSearchPage(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onDismiss: () -> Unit,
    songs: List<Song>,
    currentSongId: Long?,
    topPadding: Dp,
    bottomPadding: Dp,
    onPlay: (Song, List<Song>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = XvoxTheme.colors
    val backdrop = xvoxClearGlassBackdrop()
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    val needle = query.text.trim()
    val results = remember(needle, songs) {
        if (needle.isEmpty()) emptyList()
        else songs.filter {
            it.title.contains(needle, true) || it.artist.contains(needle, true) ||
                it.displayName.contains(needle, true) || it.folderName.contains(needle, true)
        }
    }
    val isSearchActive = isFocused || query.text.isNotEmpty()
    val searchAnimationSpec = spring<Float>(dampingRatio = 0.84f, stiffness = 420f)
    val cancelWidth = 56.dp
    val cancelGap = 10.dp
    val cancelSpace by animateDpAsState(
        targetValue = if (isSearchActive) cancelWidth + cancelGap else 0.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 420f),
        label = "searchCancelSpace"
    )
    val cancelAlpha by animateFloatAsState(
        targetValue = if (isSearchActive) 1f else 0f,
        animationSpec = searchAnimationSpec,
        label = "searchCancelAlpha"
    )
    val fieldScale by animateFloatAsState(
        targetValue = if (isSearchActive) 0.985f else 1f,
        animationSpec = searchAnimationSpec,
        label = "searchFieldScale"
    )
    // Keep cancelSpace referenced so the lane animates with focus even when width is weight-based.
    @Suppress("UNUSED_EXPRESSION")
    cancelSpace

    Box(modifier.fillMaxSize().background(colors.background)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding)
        ) {
            item(key = "search_head") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        "Search",
                        color = colors.primaryText, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .graphicsLayer {
                                    scaleX = fieldScale
                                    scaleY = fieldScale
                                }
                        ) {
                            PrismalGlassSurface(
                                modifier = Modifier.fillMaxSize().xvoxGlassRim(RoundedCornerShape(50)),
                                backdrop = backdrop,
                                shape = { PrismalCapsule() },
                                blurRadius = 8.dp,
                                tintAlpha = .40f
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painterResource(R.drawable.ic_xvox_search),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = colors.secondaryText
                                    )
                                    Box(Modifier.weight(1f)) {
                                        if (query.text.isEmpty()) {
                                            Text(
                                                "Search",
                                                color = colors.secondaryText,
                                                fontSize = 17.sp,
                                                letterSpacing = (-0.3).sp
                                            )
                                        }
                                        BasicTextField(
                                            value = query,
                                            onValueChange = onQueryChange,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { isFocused = it.isFocused },
                                            singleLine = true,
                                            textStyle = TextStyle(
                                                color = colors.primaryText,
                                                fontSize = 17.sp,
                                                letterSpacing = (-0.3).sp
                                            ),
                                            cursorBrush = SolidColor(colors.primaryAccent)
                                        )
                                    }
                                    if (query.text.isNotEmpty()) {
                                        Icon(
                                            painterResource(R.drawable.ic_xvox_close),
                                            contentDescription = "Clear",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) {
                                                    onQueryChange(TextFieldValue())
                                                    focusManager.clearFocus()
                                                },
                                            tint = colors.secondaryText
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            Modifier
                                .width(if (isSearchActive) cancelWidth else 0.dp)
                                .height(48.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                "Cancel",
                                color = colors.primaryAccent,
                                fontSize = 17.sp,
                                letterSpacing = (-0.3).sp,
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(start = cancelGap)
                                    .graphicsLayer {
                                        alpha = cancelAlpha
                                        compositingStrategy = CompositingStrategy.ModulateAlpha
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onDismiss()
                                        focusManager.clearFocus()
                                    }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (needle.isNotEmpty()) {
                        Text(
                            when {
                                results.isEmpty() -> "No Results"
                                else -> "${results.size} match${if (results.size == 1) "" else "es"}"
                            },
                            color = colors.secondaryText, fontSize = 13.sp
                        )
                    }
                }
            }
            if (needle.isNotEmpty() && results.isNotEmpty()) {
                item(key = "results_header") {
                    Text(
                        "RESULTS",
                        color = colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 6.dp)
                    )
                }
            }
            items(results, key = { "search_${it.id}" }) { song ->
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val pressedFill = if (colors.isLight) Color.Black.copy(alpha = .07f)
                else Color.White.copy(alpha = .10f)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(XvoxContinuousShape(14.dp))
                        .background(if (pressed) pressedFill else Color.Transparent)
                        .clickable(interactionSource = interaction, indication = null) {
                            onPlay(song, results)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XvoxSongArtwork(
                        artwork = song.artworkUri,
                        requestSize = 128,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(7.dp))
                    )
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(
                            song.title,
                            color = if (song.id == currentSongId) colors.primaryAccent else colors.primaryText,
                            fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                            letterSpacing = (-0.3).sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            song.artist.ifBlank { "Unknown artist" },
                            color = colors.secondaryText, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        painterResource(R.drawable.ic_xvox_caret_right),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = colors.secondaryText.copy(alpha = .55f)
                    )
                }
            }
            if (needle.isNotEmpty() && results.isEmpty()) {
                item(key = "no_results") {
                    Text(
                        "Nothing matches “$needle”.",
                        color = colors.secondaryText,
                        fontSize = 17.sp,
                        letterSpacing = (-0.3).sp,
                        modifier = Modifier.padding(start = 20.dp, top = 24.dp)
                    )
                }
            }
        }
    }
}
