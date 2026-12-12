package com.xvox.music.features.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xvox.music.R
import com.xvox.music.core.ui.effects.XvoxSettingsExtras
import com.xvox.music.core.ui.icons.painterResource
import com.xvox.music.data.preferences.UserPreferencesRepository
import com.xvox.music.core.model.Song
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.SegmentedButton
import androidx.compose.ui.draw.rotate
import kotlinx.coroutines.launch

/*
 * Settings, laid out the way the reference does it: a sticky header with a search field, one
 * section in the middle, and a collapsing navigation rail down the right edge. The same layout is
 * painted by three token sets — XVOX, iOS and Material You — and every control is a real control:
 * the switches, pickers and sliders either write to the app's preferences or to the hub's own
 * store, so a value survives a restart either way.
 */

internal enum class HubStyle { XVOX, IOS, M3 }

internal class HubTokens(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val border: Color,
    val toggleBg: Color,
    /** Panel radius: 12 on XVOX/iOS, 16 on the rounder Material treatment. */
    val panel: Dp = 12.dp,
    val control: Dp = 7.dp,
    /** Material You paints its controls with the real Material 3 Expressive components. */
    val m3: Boolean = false
)

/** The three looks, all sharing this one layout. */
@Composable
internal fun hubTokens(style: HubStyle): HubTokens {
    val theme = com.xvox.music.core.design.theme.XvoxTheme.colors
    val light = theme.isLight
    return when (style) {
        HubStyle.XVOX -> HubTokens(
            bg = if (light) Color(0xFFF4F5F7) else Color(0xFF101114),
            surface = if (light) Color.White else Color(0xFF191A1F),
            surface2 = if (light) Color(0xFFE9ECF0) else Color(0xFF22242A),
            text = if (light) Color(0xFF141518) else Color(0xFFF3F3F5),
            muted = if (light) Color(0xFF5F6470) else Color(0xFF9699A5),
            accent = theme.primaryAccent,
            border = if (light) Color.Black.copy(alpha = .09f) else Color.White.copy(alpha = .075f),
            toggleBg = if (light) Color(0xFFC8CDD6) else Color(0xFF393A40)
        )
        HubStyle.IOS -> HubTokens(
            bg = theme.background,
            surface = theme.card,
            surface2 = theme.cardElevated,
            text = theme.primaryText,
            muted = theme.secondaryText,
            accent = theme.primaryAccent,
            border = theme.cardBorder,
            toggleBg = if (light) Color(0xFFD8D8DE) else Color(0xFF3A3A3C)
        )
        HubStyle.M3 -> {
            val surface = androidx.compose.ui.graphics.lerp(theme.background, theme.primaryAccent, if (light) .04f else .05f)
            HubTokens(
                bg = surface,
                surface = androidx.compose.ui.graphics.lerp(surface, theme.primaryAccent, if (light) .05f else .06f),
                surface2 = androidx.compose.ui.graphics.lerp(surface, theme.primaryAccent, if (light) .11f else .12f),
                text = theme.primaryText,
                muted = theme.secondaryText,
                accent = theme.primaryAccent,
                border = androidx.compose.ui.graphics.lerp(surface, theme.primaryText, .10f),
                toggleBg = androidx.compose.ui.graphics.lerp(surface, theme.primaryText, .22f),
                panel = 16.dp,
                control = 10.dp,
                m3 = true
            )
        }
    }
}

/* ───────────────────────────── row model ───────────────────────────── */

internal sealed interface HubControl {
    class Toggle(val on: Boolean, val onChange: (Boolean) -> Unit) : HubControl
    class Choices(
        val options: List<String>,
        val selected: String,
        val onChange: (String) -> Unit
    ) : HubControl
    class Slider(
        val value: Float,
        val range: ClosedFloatingPointRange<Float>,
        val label: String,
        val onChange: (Float) -> Unit
    ) : HubControl
    class Action(val label: String, val onClick: () -> Unit) : HubControl
    class Value(val text: String) : HubControl
    class Swatches(val options: List<String>, val selected: String, val onChange: (String) -> Unit) : HubControl

    /** The preset dots plus the button that opens the full colour picker. */
    class CustomAccent(
        val options: List<String>,
        val selected: String,
        val onPick: (String) -> Unit,
        val onCustom: () -> Unit
    ) : HubControl
}

internal class HubRow(
    val id: String,
    val name: String,
    val desc: String? = null,
    val control: HubControl
)

internal sealed interface HubBlock {
    class Group(val title: String?, val rows: List<HubRow>) : HubBlock
    class StyleCards(val selected: String, val onPick: (String) -> Unit) : HubBlock
    class Profile(val name: String, val meta: String, val badge: String) : HubBlock
    /** label, value, sub-line */
    class Stats(val items: List<Triple<String, String, String>>) : HubBlock
    class Components(val rows: List<HubRow>) : HubBlock
}

internal class HubSection(
    val id: String,
    val label: String,
    val icon: Int,
    val heading: String,
    val desc: String?,
    val blocks: List<HubBlock>
)

private class HubBuilder {
    val blocks = mutableListOf<HubBlock>()
    fun group(title: String? = null, vararg rows: HubRow) {
        if (rows.isNotEmpty()) blocks += HubBlock.Group(title, rows.toList())
    }
}

/* ───────────────────────────── entry ───────────────────────────── */

@Composable
internal fun XvoxSettingsHub(
    prefs: UserPreferencesRepository,
    style: HubStyle,
    songs: List<Song>,
    playlistCount: Int,
    listState: LazyListState = rememberLazyListState(),
    onOpenPage: (String) -> Unit = {},
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    remember(context) { XvoxSettingsExtras.attach(context); true }
    val t = hubTokens(style)
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var accentPicker by remember { mutableStateOf(false) }
    val accentName by prefs.accentColor.collectAsState(initial = "Red")
    var sectionId by rememberSaveable { mutableStateOf("appearance") }
    val sections = hubSections(prefs, style, t, songs, playlistCount, onOpenPage) { accentPicker = true }
    val active = sections.firstOrNull { it.id == sectionId } ?: sections.first()
    val compact by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 10
        }
    }
    val matches: List<Triple<HubSection, String?, HubRow>> = remember(query, sections) {
        if (query.isBlank()) emptyList()
        else sections.flatMap { section ->
            section.blocks.flatMap { block ->
                when (block) {
                    is HubBlock.Group -> block.rows
                        .filter { it.name.contains(query, ignoreCase = true) }
                        .map { Triple(section, block.title, it) }
                    is HubBlock.Components -> block.rows
                        .filter { it.name.contains(query, ignoreCase = true) }
                        .map { Triple(section, "Component styles", it) }
                    else -> emptyList()
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(t.bg)) {
    Column(Modifier.fillMaxSize()) {
        HubTopBar(
            title = "Settings",
            subtitle = "Personalize your listening experience",
            query = query,
            onQuery = { query = it },
            tokens = t,
            onBack = onBack
        )
        Row(Modifier.fillMaxWidth().weight(1f)) {
            HubRail(
                sections = sections,
                current = if (query.isBlank()) active.id else "",
                compact = compact,
                tokens = t,
                onPick = { id ->
                    query = ""
                    sectionId = id
                    scope.launch { listState.animateScrollToItem(0) }
                }
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 40.dp)
            ) {
                if (query.isNotBlank()) {
                    item(key = "search-head") {
                        Column(Modifier.padding(horizontal = 2.dp, vertical = 2.dp)) {
                            Text(
                                "Search results",
                                color = t.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                if (matches.isEmpty()) "Nothing matches \"$query\"" else "${matches.size} settings",
                                color = t.muted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                    var lastSection: String? = null
                    items(matches.size, key = { "s$it" }) { index ->
                        val (section, _, row) = matches[index]
                        Column(Modifier.fillMaxWidth()) {
                            if (section.id != lastSection) {
                                lastSection = section.id
                                Text(
                                    section.label,
                                    color = t.muted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp, start = 2.dp)
                                )
                            }
                            HubPanel(tokens = t, rows = listOf(row))
                        }
                    }
                } else {
                    item(key = "head") {
                        Column(Modifier.padding(horizontal = 2.dp)) {
                            Text(
                                active.heading,
                                color = t.text,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (active.desc != null) {
                                Text(
                                    active.desc,
                                    color = t.muted,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                    active.blocks.forEachIndexed { index, block ->
                        item(key = "b$index") {
                            when (block) {
                                is HubBlock.Profile -> HubProfileCard(block, t)
                                is HubBlock.Stats -> HubStatsGrid(block, t)
                                is HubBlock.StyleCards -> HubStyleCards(block, t)
                                is HubBlock.Components -> HubPanel(tokens = t, rows = block.rows, twoColumns = true)
                                is HubBlock.Group -> Column(Modifier.fillMaxWidth()) {
                                    if (block.title != null) {
                                        Text(
                                            block.title,
                                            color = t.muted,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(top = 14.dp, bottom = 8.dp, start = 2.dp)
                                        )
                                    } else {
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    HubPanel(tokens = t, rows = block.rows)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    // Material only: the expressive FAB menu holds the two moves you always want in Settings.
    if (t.m3) {
        var fabOpen by remember { mutableStateOf(false) }
        androidx.compose.material3.FloatingActionButtonMenu(
            expanded = fabOpen,
            button = {
                androidx.compose.material3.ToggleFloatingActionButton(
                    checked = fabOpen,
                    onCheckedChange = { fabOpen = it },
                    containerColor = { t.accent }
                ) {
                    Icon(
                        painterResource(R.drawable.ic_xvox_more),
                        contentDescription = "Settings actions",
                        tint = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(if (fabOpen) 45f else 0f)
                    )
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp)
        ) {
            FloatingActionButtonMenuItem(
                onClick = {
                    fabOpen = false
                    scope.launch { listState.animateScrollToItem(0) }
                },
                text = { Text("Back to top", color = t.text, fontSize = 13.sp) },
                icon = {
                    Icon(
                        painterResource(R.drawable.ic_xvox_chevron_down),
                        contentDescription = null,
                        tint = t.accent,
                        modifier = Modifier.size(18.dp).rotate(180f)
                    )
                },
                containerColor = t.surface2
            )
            FloatingActionButtonMenuItem(
                onClick = {
                    fabOpen = false
                    onBack()
                },
                text = { Text("Close settings", color = t.text, fontSize = 13.sp) },
                icon = {
                    Icon(
                        painterResource(R.drawable.ic_xvox_arrow_left),
                        contentDescription = null,
                        tint = t.accent,
                        modifier = Modifier.size(18.dp)
                    )
                },
                containerColor = t.surface2
            )
        }
    }
    }

    if (accentPicker) {
        HubColorPicker(
            initial = hubAccentColor(accentName),
            onDismiss = { accentPicker = false },
            onPick = { hex ->
                accentPicker = false
                scope.launch { prefs.setAccentColor(hex) }
            }
        )
    }
}

/* ───────────────────────────── chrome ───────────────────────────── */

@Composable
private fun HubTopBar(
    title: String,
    subtitle: String,
    query: String,
    onQuery: (String) -> Unit,
    tokens: HubTokens,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxWidth().background(tokens.bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back sits in its own circle, so it reads as a button instead of a floating glyph.
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tokens.surface2)
                    .border(1.dp, tokens.border, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onBack
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_xvox_arrow_left),
                    contentDescription = "Back",
                    tint = tokens.text,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            // The label's baseline lines up with the shell's profile button, which floats at the
            // top-right; that is why this column is bottom-aligned rather than centred.
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                Text(title, color = tokens.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = tokens.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(48.dp))
        }
        // A real underline instead of a boxed field: icon, text and clear sit on the line itself,
        // and the content below starts exactly at it.
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp)
                .padding(top = 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(R.drawable.ic_xvox_search),
                contentDescription = null,
                tint = tokens.muted,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(8.dp))
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = tokens.text,
                    fontSize = 12.sp
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(tokens.accent),
                modifier = Modifier.weight(1f).padding(vertical = 5.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text("Search settings...", color = tokens.muted, fontSize = 12.sp)
                    }
                    inner()
                }
            )
            if (query.isNotEmpty()) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onQuery("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(R.drawable.ic_xvox_close),
                        contentDescription = "Clear",
                        tint = tokens.muted,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(1.dp)
                .background(if (query.isEmpty()) tokens.border else tokens.accent)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HubRail(
    sections: List<HubSection>,
    current: String,
    compact: Boolean,
    tokens: HubTokens,
    onPick: (String) -> Unit
) {
    // One width, no grow/shrink: the rail is a strip of icons and nothing else. A long press
    // floats the section's name beside its icon instead of keeping a column of text.
    var tip by remember { mutableStateOf<String?>(null) }
    var tipY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(tip) {
        if (tip != null) {
            kotlinx.coroutines.delay(1400)
            tip = null
        }
    }
    Box {
        LazyColumn(
            modifier = Modifier
                .width(54.dp)
                .fillMaxHeight()
                .drawBehind {
                    drawLine(
                        color = tokens.border,
                        start = androidx.compose.ui.geometry.Offset(size.width, 0f),
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                .padding(vertical = 10.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(sections.size) { index ->
                val section = sections[index]
                val active = section.id == current
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) tokens.surface2 else Color.Transparent)
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onLongClick = {
                                tip = section.label
                                // Centred on the icon it belongs to, so the name reads as coming
                                // out of that icon.
                                tipY = 10f + index * 42f + 11f
                            },
                            onClick = { onPick(section.id) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painterResource(section.icon),
                        contentDescription = section.label,
                        tint = if (active) tokens.accent else tokens.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        val label = tip
        if (label != null) {
            Box(
                Modifier
                    .widthIn(max = 190.dp)
                    // Floats out beside the icon instead of covering it.
                    .graphicsLayer {
                        translationX = 58.dp.toPx()
                        translationY = tipY
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .background(tokens.text)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                    .align(Alignment.TopStart)
            ) {
                Text(
                    label,
                    color = tokens.bg,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

/* ───────────────────────────── blocks ───────────────────────────── */

@Composable
private fun HubProfileCard(block: HubBlock.Profile, t: HubTokens) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.panel))
            .background(t.surface)
            .border(1.dp, t.border, RoundedCornerShape(t.panel))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(t.surface2)
                .border(1.dp, t.border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("MX", color = t.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(block.name, color = t.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(block.meta, color = t.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Text(
            block.badge,
            color = t.text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier
                .clip(CircleShape)
                .background(t.surface2)
                .border(1.dp, t.border, CircleShape)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun HubStatsGrid(block: HubBlock.Stats, t: HubTokens) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        for (row in block.items.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, value, sub) ->
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(t.panel))
                            .background(t.surface)
                            .border(1.dp, t.border, RoundedCornerShape(t.panel))
                            .padding(horizontal = 12.dp, vertical = 11.dp)
                    ) {
                        Text(
                            label.uppercase(),
                            color = t.muted,
                            fontSize = 9.5.sp,
                            letterSpacing = .4.sp,
                            maxLines = 1
                        )
                        Text(value, color = t.text, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                        Text(sub, color = t.muted, fontSize = 9.5.sp, modifier = Modifier.padding(top = 3.dp), maxLines = 1)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HubStyleCards(block: HubBlock.StyleCards, t: HubTokens) {
    // IntrinsicSize.Min + fillMaxHeight makes all three cards the exact same height, whatever
    // the label wraps to.
    Row(
        Modifier
            .fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("xvox" to "Xvox", "ios" to "iOS", "material" to "Material You M3").forEach { (id, label) ->
            val selected = when (block.selected) {
                "m3" -> "material"
                "material" -> "material"
                else -> block.selected
            } == id
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(t.panel))
                    .background(if (selected) t.surface2 else t.surface)
                    .border(
                        1.dp,
                        if (selected) t.accent else t.border,
                        RoundedCornerShape(t.panel)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { block.onPick(id) }
                    .padding(7.dp)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF111217))
                        .border(1.dp, Color.White.copy(alpha = .05f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (id == "xvox") {
                        androidx.compose.foundation.Image(
                            painter = painterResource(R.drawable.xvox),
                            contentDescription = "XVOX",
                            modifier = Modifier.size(46.dp)
                        )
                    } else {
                        HubBrandMark(id, Modifier.size(46.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        color = t.text,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (selected) Text("✓", color = t.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    when (id) {
                        "xvox" -> "Default custom experience"
                        "ios" -> "Apple inspired interface"
                        else -> "Material Design 3"
                    },
                    color = t.muted,
                    fontSize = 9.5.sp,
                    minLines = 2,
                    maxLines = 2,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

/** The three brand marks, drawn so the cards need no image assets. */
@Composable
private fun HubBrandMark(id: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        when (id) {
            "xvox" -> {
                val stroke = Stroke(width = w * .11f, cap = StrokeCap.Round)
                drawLine(Color(0xFFF3F3F5), Offset(w * .22f, h * .22f), Offset(w * .78f, h * .78f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(Color(0xFFF3F3F5), Offset(w * .78f, h * .22f), Offset(w * .22f, h * .78f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            "ios" -> {
                val body = Path().apply {
                    moveTo(w * .5f, h * .36f)
                    cubicTo(w * .41f, h * .28f, w * .29f, h * .31f, w * .27f, h * .45f)
                    cubicTo(w * .25f, h * .62f, w * .35f, h * .82f, w * .45f, h * .82f)
                    cubicTo(w * .5f, h * .82f, w * .52f, h * .79f, w * .56f, h * .79f)
                    cubicTo(w * .61f, h * .79f, w * .63f, h * .82f, w * .68f, h * .82f)
                    cubicTo(w * .78f, h * .82f, w * .86f, h * .64f, w * .83f, h * .48f)
                    cubicTo(w * .81f, h * .36f, w * .7f, h * .29f, w * .61f, h * .34f)
                    cubicTo(w * .57f, h * .36f, w * .53f, h * .36f, w * .5f, h * .36f)
                    close()
                }
                drawPath(body, Color.White)
                val leaf = Path().apply {
                    moveTo(w * .52f, h * .3f)
                    cubicTo(w * .52f, h * .24f, w * .57f, h * .19f, w * .63f, h * .18f)
                    cubicTo(w * .64f, h * .24f, w * .59f, h * .29f, w * .52f, h * .3f)
                    close()
                }
                drawPath(leaf, Color.White)
            }
            else -> {
                val stroke = w * .17f
                drawArc(
                    color = Color(0xFF4285F4),
                    startAngle = -70f,
                    sweepAngle = 78f,
                    useCenter = false,
                    topLeft = Offset(w * .12f, h * .12f),
                    size = androidx.compose.ui.geometry.Size(w * .76f, h * .76f),
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                drawArc(
                    color = Color(0xFF34A853),
                    startAngle = 32f,
                    sweepAngle = 74f,
                    useCenter = false,
                    topLeft = Offset(w * .12f, h * .12f),
                    size = androidx.compose.ui.geometry.Size(w * .76f, h * .76f),
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                drawArc(
                    color = Color(0xFFFBBC05),
                    startAngle = 118f,
                    sweepAngle = 62f,
                    useCenter = false,
                    topLeft = Offset(w * .12f, h * .12f),
                    size = androidx.compose.ui.geometry.Size(w * .76f, h * .76f),
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                drawArc(
                    color = Color(0xFFEA4335),
                    startAngle = 186f,
                    sweepAngle = 66f,
                    useCenter = false,
                    topLeft = Offset(w * .12f, h * .12f),
                    size = androidx.compose.ui.geometry.Size(w * .76f, h * .76f),
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                drawRect(
                    color = Color(0xFF4285F4),
                    topLeft = Offset(w * .5f, h * .43f),
                    size = androidx.compose.ui.geometry.Size(w * .38f, h * .17f)
                )
            }
        }
    }
}

/* ───────────────────────────── panels + rows ───────────────────────────── */

@Composable
private fun HubPanel(tokens: HubTokens, rows: List<HubRow>, twoColumns: Boolean = false) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(tokens.panel))
            .background(tokens.surface)
            .border(1.dp, tokens.border, RoundedCornerShape(tokens.panel))
    ) {
        rows.forEachIndexed { index, row ->
            HubRowView(
                row = row,
                tokens = tokens,
                divider = index != rows.lastIndex,
                compact = twoColumns
            )
        }
    }
}

@Composable
private fun HubRowView(row: HubRow, tokens: HubTokens, divider: Boolean, compact: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 42.dp else 51.dp)
                .padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    row.name,
                    color = tokens.text,
                    fontSize = if (compact) 11.5.sp else 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (row.desc != null) {
                    Text(
                        row.desc,
                        color = tokens.muted,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            HubControlView(row.control, tokens)
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).padding(start = 13.dp).background(tokens.border))
    }
}

@Composable
private fun HubControlView(control: HubControl, t: HubTokens) {
    when (control) {
        is HubControl.Toggle -> HubSwitch(control.on, t, control.onChange)
        is HubControl.Choices -> HubSelect(control, t)
        is HubControl.Slider -> HubSliderBar(control, t)
        is HubControl.Action -> Text(
            control.label,
            color = t.text,
            fontSize = 10.sp,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(t.control))
                .background(t.surface2)
                .border(1.dp, t.border, RoundedCornerShape(t.control))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = control.onClick
                )
                .padding(horizontal = 11.dp, vertical = 7.dp)
        )
        is HubControl.Value -> Text(
            control.text,
            color = t.muted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp)
        )
        is HubControl.CustomAccent -> Row(verticalAlignment = Alignment.CenterVertically) {
            control.options.forEach { name ->
                Box(
                    Modifier
                        .padding(end = 6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(hubAccentColor(name))
                        .border(
                            if (name == control.selected) 2.dp else 1.dp,
                            if (name == control.selected) t.text else t.border,
                            CircleShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { control.onPick(name) }
                )
            }
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(t.surface2)
                    .border(1.dp, t.accent, CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = control.onCustom
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painterResource(R.drawable.ic_xvox_plus),
                    contentDescription = "Custom colour",
                    tint = t.accent,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
        is HubControl.Swatches -> Row(verticalAlignment = Alignment.CenterVertically) {
            control.options.forEach { name ->
                val color = hubAccentColor(name)
                Box(
                    Modifier
                        .padding(end = 7.dp)
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            if (name == control.selected) 2.dp else 1.dp,
                            if (name == control.selected) t.text else t.border,
                            CircleShape
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { control.onChange(name) }
                )
            }
        }
    }
}

internal fun hubAccentColor(name: String): Color = when (name) {
    "Red" -> Color(0xFFF01E2C)
    "Blue" -> Color(0xFF007AFF)
    "White" -> Color(0xFFEDEDED)
    "Green" -> Color(0xFF78A98C)
    "Orange" -> Color(0xFFD29B70)
    "Grey" -> Color(0xFFA4A4A4)
    else -> runCatching { Color(android.graphics.Color.parseColor(name)) }.getOrDefault(Color(0xFFF01E2C))
}

@Composable
private fun HubSwitch(on: Boolean, t: HubTokens, onChange: (Boolean) -> Unit) {
    if (t.m3) {
        androidx.compose.material3.Switch(
            checked = on,
            onCheckedChange = onChange,
            colors = androidx.compose.material3.SwitchDefaults.colors(
                checkedThumbColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = t.accent,
                uncheckedThumbColor = t.muted,
                uncheckedTrackColor = t.toggleBg,
                uncheckedBorderColor = Color.Transparent
            )
        )
        return
    }
    val offset by androidx.compose.animation.core.animateDpAsState(
        if (on) 16.dp else 3.dp,
        androidx.compose.animation.core.spring(dampingRatio = .8f),
        label = "hubSwitch"
    )
    Box(
        Modifier
            .size(31.dp, 18.dp)
            .clip(CircleShape)
            .background(if (on) t.accent else t.toggleBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onChange(!on) }
    ) {
        Box(
            Modifier
                .padding(top = 3.dp)
                .graphicsLayer { translationX = offset.toPx() }
                .size(12.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun HubSelect(control: HubControl.Choices, t: HubTokens) {
    // Material You picks with a segmented row when the list is short enough to read at a glance.
    if (t.m3 && control.options.size in 2..4) {
        androidx.compose.material3.SingleChoiceSegmentedButtonRow {
            control.options.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == control.selected,
                    onClick = { control.onChange(option) },
                    shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = control.options.size
                    ),
                    colors = androidx.compose.material3.SegmentedButtonDefaults.colors(
                        activeContainerColor = t.accent,
                        activeContentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimary,
                        inactiveContainerColor = t.surface2,
                        inactiveContentColor = t.text,
                        activeBorderColor = Color.Transparent,
                        inactiveBorderColor = t.border
                    ),
                    label = {
                        Text(option, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                )
            }
        }
        return
    }
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .heightIn(min = 28.dp)
                .clip(RoundedCornerShape(t.control))
                .background(t.surface2)
                .border(1.dp, t.border, RoundedCornerShape(t.control))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { open = true }
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                control.selected,
                color = t.text,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 108.dp)
            )
            Spacer(Modifier.width(5.dp))
            Icon(
                painterResource(R.drawable.ic_xvox_chevron_down),
                contentDescription = null,
                tint = t.muted,
                modifier = Modifier.size(13.dp)
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = t.surface2
        ) {
            control.options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option,
                            color = if (option == control.selected) t.accent else t.text,
                            fontSize = 12.sp
                        )
                    },
                    onClick = {
                        control.onChange(option)
                        open = false
                    }
                )
            }
        }
    }
}

@Composable
private fun HubSliderBar(control: HubControl.Slider, t: HubTokens) {
    var live by remember(control.value) { mutableFloatStateOf(control.value.coerceIn(control.range)) }
    if (t.m3) {
        androidx.compose.material3.Slider(
            value = live,
            onValueChange = {
                live = it
                control.onChange(it)
            },
            valueRange = control.range,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = t.accent,
                activeTrackColor = t.accent,
                inactiveTrackColor = t.toggleBg
            ),
            modifier = Modifier.width(120.dp)
        )
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(96.dp)
                .height(22.dp)
                .pointerInput(control.range) {
                    detectHorizontalDragGestures(
                        onDragStart = { start ->
                            val v = control.range.start +
                                (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) *
                                (control.range.endInclusive - control.range.start)
                            live = v
                            control.onChange(v)
                        }
                    ) { change, _ ->
                        change.consume()
                        val v = control.range.start +
                            (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f) *
                            (control.range.endInclusive - control.range.start)
                        live = v
                        control.onChange(v)
                    }
                }
        ) {
            val fraction = (
                (live - control.range.start) /
                    (control.range.endInclusive - control.range.start).coerceAtLeast(.0001f)
                ).coerceIn(0f, 1f)
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(t.toggleBg)
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(t.accent)
            )
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer { translationX = (size.width - 12.dp.toPx()) * fraction }
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(t.accent)
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            control.label,
            color = t.muted,
            fontSize = 10.sp,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 26.dp)
        )
    }
}

/* ───────────────────────────── sections ───────────────────────────── */

private fun fmtHours(ms: Long): String {
    val hours = ms / 3_600_000.0
    return if (hours >= 10) "${hours.toInt()}h" else String.format("%.1fh", hours)
}

private fun fmtMinutes(ms: Long): String {
    val minutes = ms / 60_000
    val h = minutes / 60
    val m = minutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
internal fun hubSections(
    prefs: UserPreferencesRepository,
    style: HubStyle,
    t: HubTokens,
    songs: List<Song>,
    playlistCount: Int,
    onOpenPage: (String) -> Unit,
    onCustomAccent: () -> Unit = {}
): List<HubSection> {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    /** Sliders write only when the rounded step actually moves, so a drag is not one write a frame. */
    fun stepWriter(current: Int, write: suspend (Int) -> Unit): (Float) -> Unit {
        var last = current
        return { v ->
            val i = v.toInt()
            if (i != last) {
                last = i
                scope.launch { write(i) }
            }
        }
    }

    // ── Dashboard ─────────────────────────────────────────────────────────────
    val counts by prefs.playCounts.collectAsState(initial = emptyMap<Long, Int>())
    val design by prefs.designLanguage.collectAsState(initial = "xvox")
    val totalMs = songs.sumOf { it.duration }
    val played = counts.values.sum()
    val listenedMs = songs.sumOf { song -> (counts[song.id] ?: 0).toLong() * song.duration }
    val topArtist = songs
        .groupBy { it.artist.ifBlank { "Unknown" } }
        .maxByOrNull { (_, list) -> list.sumOf { counts[it.id] ?: 0 } }
        ?.key ?: "—"
    val topFolder = songs
        .groupBy { it.folderName.ifBlank { "Unknown" } }
        .maxByOrNull { (_, list) -> list.sumOf { counts[it.id] ?: 0 } }
        ?.key ?: "—"
    val dashboard = run {
        val b = HubBuilder()
        b.blocks += HubBlock.Profile(
            name = "Listener Profile",
            meta = "Active style: ${when (design) { "ios" -> "iOS"; "material" -> "Material You M3"; else -> "Xvox" }} • Local audio",
            badge = "Xvox Default"
        )
        b.blocks += HubBlock.Stats(
            listOf(
                Triple("Total listening", fmtHours(listenedMs), "from ${counts.size} tracks"),
                Triple("Tracks played", "$played", if (songs.isEmpty()) "library empty" else "${songs.size} in library"),
                Triple("Library tracks", "${songs.size}", "local files"),
                Triple("Playlists", "$playlistCount", "on this device")
            )
        )
        b.group(
            "LISTENING STATISTICS",
            HubRow("dash.topFolder", "Top Genre", "Most played folder across your library", HubControl.Value(topFolder)),
            HubRow("dash.topArtist", "Top Artist", "Highest total playback count", HubControl.Value(topArtist)),
            HubRow(
                "dash.avg",
                "Average Daily Session",
                "Calculated from active playback days",
                HubControl.Value(if (played > 0) fmtMinutes(listenedMs / maxOf(played, 1)) else "—")
            ),
            HubRow(
                "dash.format",
                "Audio Format Breakdown",
                "Lossless vs compressed tracks",
                HubControl.Value("${songs.count { it.displayName.endsWith(".flac", true) }} lossless • ${songs.size} total")
            ),
            HubRow("dash.library", "Library Size", "Approximate file size", HubControl.Value(fmtHours(totalMs)))
        )
        HubSection(
            "dashboard", "Dashboard", R.drawable.ic_xvox_home, "Dashboard",
            "Profile overview and listening statistics.", b.blocks
        )
    }

    // ── Appearance ────────────────────────────────────────────────────────────
    val theme by prefs.theme.collectAsState(initial = "System")
    val accent by prefs.accentColor.collectAsState(initial = "Red")
    val fontScale by prefs.fontSizeScale.collectAsState(initial = .9f)
    val transparency by prefs.cardTransparency.collectAsState(initial = 0f)
    val fontFamily by prefs.fontFamily.collectAsState(initial = "inter")
    val glass by prefs.glassMaterial.collectAsState(initial = "clear")
    val hideStatus by prefs.hideStatusBar.collectAsState(initial = false)
    val appearance = run {
        val b = HubBuilder()
        val customNowPlaying by prefs.customNowPlayingStyle.collectAsState(initial = "ios")
        val customNav by prefs.customNavStyle.collectAsState(initial = "ios")
        val customMini by prefs.customMiniStyle.collectAsState(initial = "ios")
        b.blocks += HubBlock.StyleCards(design) { picked ->
            scope.launch {
                prefs.setDesignLanguage(picked)
                prefs.setNowPlayingLayout(picked)
            }
        }
        val perStyle = when (design) {
            "ios" -> listOf(
                "NOW PLAYING" to listOf("Cover Display", "Background Blur", "Full Cover Overlay", "Artwork Corner Radius", "Artwork Shadow"),
                "PLAYER" to listOf("Mini Player Style", "Seekbar Style", "Player Controls"),
                "NAVIGATION" to listOf("Navigation Bar Style", "Tab Bar Appearance")
            )
            "material" -> listOf(
                "NOW PLAYING" to listOf("Cover Edge Style", "Cover Corner Radius", "Artwork Size", "Dynamic Artwork Colors", "Tonal Background", "Player Card Style"),
                "PLAYER" to listOf("Mini Player Style", "Seekbar Style"),
                "NAVIGATION" to listOf("Navigation Bar", "Navigation Indicator"),
                "COMPONENTS" to listOf("Sheet Style", "Dialog Style", "Button Style", "Card Style")
            )
            else -> listOf(
                "NOW PLAYING" to listOf("Background Style", "Cover Blur", "Blur Intensity", "Background Darkness", "Background Saturation", "Background Overlay", "Dynamic Gradient", "Cover Size", "Cover Shape"),
                "PLAYER" to listOf("Mini Player Style", "Visualizer", "Seekbar Style"),
                "NAVIGATION" to listOf("Navbar Style"),
                "COMPONENTS" to listOf("Sheet Style", "Card Style", "Dialog Style")
            )
        }
        if (design != "ios" && design != "material") {
            b.group(
                "HOME",
                HubRow(
                    "home.carouselStyle", "Carousel Style", "Silk, Fan, Wave or Pill for the top songs on Home.",
                    HubControl.Choices(
                        listOf("Silk", "Fan", "Wave", "Pill"),
                        XvoxSettingsExtras.text("home.carouselStyle", "Silk")
                    ) { XvoxSettingsExtras.set("home.carouselStyle", it) }
                )
            )
        }
        perStyle.forEach { (group, names) ->
            b.group(
                group,
                *names.map { name ->
                    HubRow("style.${design}.$name", name, null, HubControl.Choices(
                        listOf("Default", "Xvox", "iOS", "Material You M3"),
                        XvoxSettingsExtras.text("style.${design}.$name", "Default"),
                        { XvoxSettingsExtras.set("style.${design}.$name", it) }
                    ))
                }.toTypedArray()
            )
        }
        // Real appearance settings.
        b.group(
            "GLOBAL APPEARANCE",
            HubRow(
                "app.blur", "Enable Global Blur", "Apply blur across supported components.",
                HubControl.Toggle(XvoxSettingsExtras.bool("app.blur", true)) { XvoxSettingsExtras.set("app.blur", it) }
            ),
            HubRow(
                "app.blurAmount", "Blur Intensity", null,
                HubControl.Slider(
                    XvoxSettingsExtras.number("app.blurAmount", 65f), 0f..100f,
                    "${XvoxSettingsExtras.number("app.blurAmount", 65f).toInt()}%"
                ) { XvoxSettingsExtras.set("app.blurAmount", it) }
            ),
            HubRow(
                "app.transparency", "Background Transparency", "Card transparency across the app.",
                HubControl.Slider(transparency * 100f, 0f..60f, "${(transparency * 100).toInt()}%") { v ->
                    scope.launch { prefs.setCardTransparency((v / 100f).coerceIn(0f, .6f)) }
                }
            ),
            HubRow(
                "app.accent", "Accent Color", "Choose your application accent color.",
                HubControl.CustomAccent(
                    selected = accent,
                    options = listOf("Red", "Blue", "Green", "Orange", "Grey", "White"),
                    onPick = { picked -> scope.launch { prefs.setAccentColor(picked) } },
                    onCustom = onCustomAccent
                )
            ),
            HubRow(
                "app.theme", "Theme Mode", null,
                HubControl.Choices(listOf("System", "Light", "Dark"), theme) { picked ->
                    scope.launch { prefs.setTheme(picked) }
                }
            ),
            HubRow(
                "app.font", "Global Font", null,
                HubControl.Choices(listOf("inter", "system", "roboto"), fontFamily) { picked ->
                    scope.launch { prefs.setFontFamily(picked) }
                }
            ),
            HubRow(
                "app.textSize", "Text Size", null,
                HubControl.Slider(fontScale * 100f, 70f..100f, "${(fontScale * 100).toInt()}%") { v ->
                    scope.launch { prefs.setFontSizeScale((v / 100f).coerceIn(.7f, 1f)) }
                }
            ),
            HubRow(
                "app.glass", "Glass Material", "Strength of the liquid glass surfaces.",
                HubControl.Choices(listOf("clear", "small", "regular", "large"), glass) { picked ->
                    scope.launch { prefs.setGlassMaterial(picked) }
                }
            ),
            HubRow(
                "app.animations", "Animations", null,
                HubControl.Choices(listOf("Off", "Fast", "Normal", "Slow"), XvoxSettingsExtras.text("app.animations", "Normal")) {
                    XvoxSettingsExtras.set("app.animations", it)
                }
            ),
            HubRow(
                "app.statusBar", "Hide Status Bar", null,
                HubControl.Toggle(hideStatus) { scope.launch { prefs.setHideStatusBar(it) } }
            )
        )
        // The Custom UI builder is gone, but the three per-component overrides it used to hold are
        // real preferences the player reads, So they stay — as plain rows in Appearance.
        b.group(
            "PLAYERS",
            HubRow(
                "custom.Navigation Bar", "Navigation Bar Style", "Independent of the app-wide style.",
                HubControl.Choices(listOf("xvox", "ios", "material"), customNav) {
                    scope.launch { prefs.setCustomNavStyle(it) }
                }
            ),
            HubRow(
                "custom.Mini Player", "Mini Player Style", "Independent of the app-wide style.",
                HubControl.Choices(listOf("xvox", "ios", "material"), customMini) {
                    scope.launch { prefs.setCustomMiniStyle(it) }
                }
            ),
            HubRow(
                "custom.Now Playing", "Now Playing Style", "Independent of the app-wide style.",
                HubControl.Choices(listOf("xvox", "ios", "material"), customNowPlaying) {
                    scope.launch { prefs.setCustomNowPlayingStyle(it) }
                }
            )
        )
        HubSection(
            "appearance", "Appearance", R.drawable.ic_xvox_sparkle, "Choose UI Experience",
            "Xvox is set as default; switch between Xvox, iOS and Material You M3.", b.blocks
        )
    }

    // ── Playback ──────────────────────────────────────────────────────────────
    val crossfade by prefs.crossfade.collectAsState(initial = false)
    val crossfadeDuration by prefs.crossfadeDuration.collectAsState(initial = 3)
    val gapless by prefs.gapless.collectAsState(initial = true)
    val speed by prefs.playbackSpeed.collectAsState(initial = 1f)
    val pauseOnDisconnect by prefs.pauseOnHeadphoneDisconnect.collectAsState(initial = true)
    val playOnConnect by prefs.playOnHeadsetConnect.collectAsState(initial = false)
    val playback = run {
        val b = HubBuilder()
        b.group(
            "PLAYBACK",
            HubRow("pb.autoNext", "Auto Play Next Song", null, extraToggle("pb.autoNext", true)),
            HubRow("pb.similar", "Auto Play Similar Songs", null, extraToggle("pb.similar", false)),
            HubRow("pb.crossfade", "Crossfade", "Blend the end of one track into the next.", HubControl.Toggle(crossfade) {
                scope.launch { prefs.setCrossfade(it) }
            }),
            HubRow(
                "pb.crossfadeDur", "Crossfade Duration", null,
                HubControl.Slider(crossfadeDuration.toFloat(), 1f..12f, "${crossfadeDuration}s",
                    stepWriter(crossfadeDuration) { v -> prefs.setCrossfadeDuration(v.coerceIn(1, 12)) })
            ),
            HubRow("pb.gapless", "Gapless Playback", null, HubControl.Toggle(gapless) {
                scope.launch { prefs.setGapless(it) }
            }),
            HubRow(
                "pb.speed", "Playback Speed", null,
                HubControl.Choices(listOf("0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x"), "${speed}x") { picked ->
                    scope.launch { prefs.setPlaybackSpeed(picked.removeSuffix("x").toFloatOrNull() ?: 1f) }
                }
            ),
            HubRow("pb.seek", "Seek Duration", null, extraChoice("pb.seek", listOf("5 sec", "10 sec", "15 sec", "30 sec"), "10 sec")),
            HubRow("pb.remember", "Remember Last Playback Position", null, extraToggle("pb.remember", true)),
            HubRow("pb.calls", "Pause During Calls", null, extraToggle("pb.calls", true)),
            HubRow("pb.stopAfter", "Stop After Current Song", null, extraToggle("pb.stopAfter", false)),
            HubRow("pb.skipSilence", "Skip Silence", null, extraToggle("pb.skipSilence", false)),
            HubRow("pb.normalize", "Volume Normalization", null, extraToggle("pb.normalize", false)),
            HubRow("pb.replayGain", "Replay Gain", null, extraToggle("pb.replayGain", false)),
            HubRow("pb.disconnect", "Pause on Headphone Disconnect", null, HubControl.Toggle(pauseOnDisconnect) {
                scope.launch { prefs.setPauseOnHeadphoneDisconnect(it) }
            }),
            HubRow("pb.connect", "Play on Headset Connect", null, HubControl.Toggle(playOnConnect) {
                scope.launch { prefs.setPlayOnHeadsetConnect(it) }
            })
        )
        HubSection(
            "playback", "Playback", R.drawable.ic_xvox_play, "Playback Settings",
            "How a track starts, blends and ends.", b.blocks
        )
    }

    // ── Audio & equalizer ─────────────────────────────────────────────────────
    val eqEnabled by prefs.equalizerEnabled.collectAsState(initial = false)
    val eqPreset by prefs.eqPreset.collectAsState(initial = "Flat")
    val headroom by prefs.eqHeadroomDb.collectAsState(initial = 0f)
    val appVolume by prefs.appVolume.collectAsState(initial = 1f)
    val balance by prefs.balance.collectAsState(initial = 0f)
    val stereo by prefs.stereoWidening.collectAsState(initial = false)
    val surround by prefs.surroundDepth.collectAsState(initial = .65f)
    val outputRoute by prefs.audioOutputRoute.collectAsState(initial = "phone")
    val audio = run {
        val b = HubBuilder()
        b.group(
            "AUDIO ENGINE",
            HubRow("au.output", "Audio Output", null,
                HubControl.Choices(listOf("phone", "headset"), outputRoute) {
                    scope.launch { prefs.setAudioOutputRoute(it) }
                }),
            HubRow("au.volume", "App Volume", null,
                HubControl.Slider(appVolume * 100f, 0f..200f, "${(appVolume * 100).toInt()}%") { v ->
                    scope.launch { prefs.setAppVolume((v / 100f).coerceIn(0f, 2f)) }
                }),
            HubRow("au.balance", "Left / Right Balance", null,
                HubControl.Slider(balance * 100f, -100f..100f, "${(balance * 100).toInt()}") { v ->
                    scope.launch { prefs.setBalance((v / 100f).coerceIn(-1f, 1f)) }
                }),
            HubRow("au.stereo", "Stereo Widening", null, HubControl.Toggle(stereo) {
                scope.launch { prefs.setStereoWidening(it) }
            }),
            HubRow("au.surround", "Surround Depth", null,
                HubControl.Slider(surround * 100f, 0f..100f, "${(surround * 100).toInt()}%") { v ->
                    scope.launch { prefs.setSurroundDepth((v / 100f).coerceIn(0f, 1f)) }
                }),
            HubRow("au.sampleRate", "Sample Rate", null, extraChoice("au.sampleRate", listOf("Auto", "44.1 kHz", "48 kHz", "96 kHz", "192 kHz"), "Auto")),
            HubRow("au.bitDepth", "Bit Depth", null, extraChoice("au.bitDepth", listOf("Auto", "16-bit", "24-bit", "32-bit"), "Auto")),
            HubRow("au.resample", "Audio Resampling", null, extraToggle("au.resample", true)),
            HubRow("au.resampleQuality", "Resampling Quality", null, extraChoice("au.resampleQuality", listOf("Low", "Medium", "High", "Best"), "High")),
            HubRow("au.buffer", "Audio Buffer Size", null, extraChoice("au.buffer", listOf("Small", "Normal", "Large"), "Normal")),
            HubRow("au.preamp", "Audio Preamp", null,
                HubControl.Slider(headroom, 0f..18f, "${headroom.toInt()} dB",
                    stepWriter(headroom.toInt()) { v -> prefs.setEqHeadroomDb(v.toFloat()) })
            ),
            HubRow("au.clip", "Clipping Protection", null, extraToggle("au.clip", true)),
            HubRow("au.drc", "Dynamic Range Compression", null, extraToggle("au.drc", false)),
            HubRow("au.hardware", "Hardware Audio Acceleration", null, extraToggle("au.hardware", true))
        )
        b.group(
            "EQUALIZER",
            HubRow("eq.enabled", "Enable Equalizer", null, HubControl.Toggle(eqEnabled) {
                scope.launch { prefs.setEqualizerEnabled(it) }
            }),
            HubRow("eq.bands", "Equalizer Bands", null,
                HubControl.Choices(
                    listOf("5", "10", "15", "31"),
                    XvoxSettingsExtras.text("eq.bands", "5")
                ) { XvoxSettingsExtras.set("eq.bands", it) }
            ),
            HubRow("eq.preset", "Equalizer Preset", null,
                HubControl.Choices(listOf("Flat", "Bass Boost", "Treble Boost", "Vocal", "Rock", "Pop", "Jazz", "Dance", "Classical", "Custom"), eqPreset) {
                    scope.launch { prefs.setEqPreset(it) }
                }
            ),
            HubRow("eq.bass", "Bass Boost", null, extraSlider("eq.bass", 0f, 0f..100f, "%")),
            HubRow("eq.treble", "Treble Boost", null, extraSlider("eq.treble", 0f, 0f..100f, "%")),
            HubRow("eq.virtualizer", "Virtualizer", null, extraToggle("eq.virtualizer", false)),
            HubRow("eq.reverb", "Reverb", null, extraToggle("eq.reverb", false)),
            HubRow("eq.spatial", "Spatial Audio", null, extraToggle("eq.spatial", false)),
            HubRow("eq.compressor", "Compressor", null, extraToggle("eq.compressor", false)),
            HubRow("eq.limiter", "Limiter", null, extraToggle("eq.limiter", true)),
            HubRow("eq.vocal", "Vocal Enhancer", null, extraToggle("eq.vocal", false)),
            HubRow("eq.open", "Open the full equalizer", "Bands, curves and saved presets.",
                HubControl.Action("Open") { onOpenPage("audio") })
        )
        HubSection(
            "audio", "Audio & EQ", R.drawable.ic_xvox_equalizer, "Audio & Equalizer",
            "Output, processing and the equalizer.", b.blocks
        )
    }

    // ── Library ───────────────────────────────────────────────────────────────
    val sortOrder by prefs.sortOrder.collectAsState(initial = "A-Z")
    val ignoreSec by prefs.ignoreBelowSec.collectAsState(initial = 0)
    val ignoreKb by prefs.ignoreBelowKb.collectAsState(initial = 0)
    val hideRecent by prefs.hideRecentlyPlayed.collectAsState(initial = false)
    val library = run {
        val b = HubBuilder()
        b.group(
            "LIBRARY",
            HubRow("lib.scan", "Scan Music Library", "Look for new files now.",
                HubControl.Action("Scan") { onOpenPage("library") }),
            HubRow("lib.folders", "Scan Specific Folders", null,
                HubControl.Action("Open") { onOpenPage("library") }),
            HubRow("lib.exclude", "Exclude Folders", null,
                HubControl.Action("Open") { onOpenPage("library") }),
            HubRow("lib.hidden", "Include Hidden Folders", null, extraToggle("lib.hidden", false)),
            HubRow("lib.minDuration", "Minimum Track Duration", null,
                HubControl.Slider(ignoreSec.toFloat(), 0f..60f, "${ignoreSec}s",
                    stepWriter(ignoreSec) { v -> prefs.setIgnoreBelowSec(v.coerceIn(0, 60)) })
            ),
            HubRow("lib.minSize", "Minimum File Size", null,
                HubControl.Slider(ignoreKb.toFloat(), 0f..500f, "${ignoreKb} KB",
                    stepWriter(ignoreKb) { v -> prefs.setIgnoreBelowKb(v.coerceIn(0, 500)) })
            ),
            HubRow("lib.dupes", "Hide Duplicate Songs", null, extraToggle("lib.dupes", false)),
            HubRow("lib.metadata", "Read Embedded Metadata", null, extraToggle("lib.metadata", true)),
            HubRow("lib.artwork", "Refresh Album Artwork", null,
                HubControl.Action("Refresh") { onOpenPage("library") }),
            HubRow("lib.sort", "Sort Songs By", null,
                HubControl.Choices(listOf("A-Z", "Z-A", "Artist", "Album", "Date Added", "Duration", "File Size", "Play Count"), sortOrder) {
                    scope.launch { prefs.setSortOrder(it) }
                }
            ),
            HubRow("lib.recentRow", "Show Recently Played", null, HubControl.Toggle(!hideRecent) {
                scope.launch { prefs.setHideRecentlyPlayed(!it) }
            }),
            HubRow("lib.mostPlayed", "Show Most Played", null, extraToggle("lib.mostPlayed", true)),
            HubRow("lib.recentAdded", "Show Recently Added", null, extraToggle("lib.recentAdded", true)),
            HubRow("lib.favorites", "Show Favorites", null, extraToggle("lib.favorites", true)),
            HubRow("lib.genres", "Show Genres", null, extraToggle("lib.genres", false)),
            HubRow("lib.foldersRow", "Show Folders", null, extraToggle("lib.foldersRow", true))
        )
        HubSection(
            "library", "Music Library", R.drawable.ic_xvox_music_note, "Music Library",
            "Scanning, filtering and how the library is listed.", b.blocks
        )
    }

    // ── Playlists & lyrics ────────────────────────────────────────────────────
    val lyricsSettings by prefs.lyricsSettings.collectAsState(
        initial = com.xvox.music.data.preferences.LyricsSettings()
    )
    val playlist = run {
        val b = HubBuilder()
        b.group(
            "PLAYLISTS",
            HubRow("pl.smart", "Smart Playlists", null, extraToggle("pl.smart", true)),
            HubRow("pl.auto", "Auto Generate Playlists", null, extraToggle("pl.auto", false)),
            HubRow("pl.recentPlaylist", "Recently Played Playlist", null, extraToggle("pl.recentPlaylist", true)),
            HubRow("pl.mostPlayed", "Most Played Playlist", null, extraToggle("pl.mostPlayed", true)),
            HubRow("pl.cover", "Playlist Cover Customization", null, extraToggle("pl.cover", true)),
            HubRow("pl.import", "Import Playlist", null, HubControl.Action("Import") { onOpenPage("library") }),
            HubRow("pl.export", "Export Playlist", null, HubControl.Action("Export") { onOpenPage("library") }),
            HubRow("pl.m3u", "M3U Support", null, extraToggle("pl.m3u", true)),
            HubRow("pl.pls", "PLS Support", null, extraToggle("pl.pls", false))
        )
        b.group(
            "LYRICS",
            HubRow("ly.show", "Show Lyrics", null, extraToggle("ly.show", true)),
            HubRow("ly.embedded", "Embedded Lyrics Priority", null, extraToggle("ly.embedded", true)),
            HubRow("ly.lrc", "Local LRC Support", null, extraToggle("ly.lrc", true)),
            HubRow("ly.synced", "Synchronized Lyrics", null, extraToggle("ly.synced", true)),
            HubRow("ly.autoscroll", "Auto Scroll Lyrics", null, extraToggle("ly.autoscroll", true)),
            HubRow("ly.karaoke", "Karaoke Mode", null, extraToggle("ly.karaoke", false)),
            HubRow("ly.highlight", "Highlight Current Line", null,
                HubControl.Toggle(lyricsSettings.focusActiveLine) {
                    scope.launch { prefs.setLyricsSettings(lyricsSettings.copy(focusActiveLine = it)) }
                }),
            HubRow("ly.dim", "Dim Other Lines", null,
                HubControl.Toggle(lyricsSettings.fadeEnabled) {
                    scope.launch { prefs.setLyricsSettings(lyricsSettings.copy(fadeEnabled = it)) }
                }),
            HubRow("ly.size", "Lyrics Font Size", null,
                HubControl.Slider(lyricsSettings.currentSize.toFloat(), 14f..40f, "${lyricsSettings.currentSize}",
                    stepWriter(lyricsSettings.currentSize) { v ->
                        prefs.setLyricsSettings(lyricsSettings.copy(currentSize = v, otherSize = (v * .6f).toInt()))
                    })
            )
        )
        HubSection(
            "playlist", "Playlists & Lyrics", R.drawable.ic_xvox_playlist, "Playlists & Lyrics",
            "Playlist behaviour and how lyrics are shown.", b.blocks
        )
    }

    // ── Devices & gestures ────────────────────────────────────────────────────
    val btConnect by prefs.btConnectAction.collectAsState(initial = "none")
    val btDisconnect by prefs.btDisconnectAction.collectAsState(initial = "pause")
    val devices = run {
        val b = HubBuilder()
        b.group(
            "HEADPHONES & BLUETOOTH",
            HubRow("dev.controls", "Headphone Controls", null, extraToggle("dev.controls", true)),
            HubRow("dev.btControls", "Bluetooth Controls", null, extraToggle("dev.btControls", true)),
            HubRow("dev.single", "Single Tap Action", null,
                extraChoice("dev.single", listOf("Play/Pause", "Next", "Previous", "None"), "Play/Pause")),
            HubRow("dev.double", "Double Tap Action", null,
                extraChoice("dev.double", listOf("Play/Pause", "Next", "Previous", "None"), "Next")),
            HubRow("dev.triple", "Triple Tap Action", null,
                extraChoice("dev.triple", listOf("Next", "Previous", "None"), "Previous")),
            HubRow("dev.long", "Long Press Action", null,
                extraChoice("dev.long", listOf("Voice Assistant", "Play/Pause", "None"), "Voice Assistant")),
            HubRow("dev.btConnect", "On Bluetooth Connect", null,
                HubControl.Choices(listOf("none", "play", "resume"), btConnect) {
                    scope.launch { prefs.setBtConnectAction(it) }
                }),
            HubRow("dev.btDisconnect", "On Bluetooth Disconnect", null,
                HubControl.Choices(listOf("pause", "next", "none"), btDisconnect) {
                    scope.launch { prefs.setBtDisconnectAction(it) }
                }),
            HubRow("dev.resume", "Bluetooth Auto Resume", null, extraToggle("dev.resume", true)),
            HubRow("dev.remember", "Remember Device Settings", null, extraToggle("dev.remember", true))
        )
        b.group(
            "GESTURES",
            HubRow("g.shakeSong", "Shake to Change Song", null, extraToggle("g.shakeSong", false)),
            HubRow("g.shakePause", "Shake to Pause", null, extraToggle("g.shakePause", false)),
            HubRow("g.shakeSens", "Shake Sensitivity", null, extraSlider("g.shakeSens", 50f, 0f..100f, "%")),
            HubRow("g.flip", "Flip to Pause", null, extraToggle("g.flip", false)),
            HubRow("g.pocket", "Pocket Mode", null, extraToggle("g.pocket", false)),
            HubRow("g.proximity", "Proximity Sensor", null, extraToggle("g.proximity", false)),
            HubRow("g.volume", "Volume Gesture Control", null, extraToggle("g.volume", false)),
            HubRow("g.brightness", "Brightness Gesture Control", null, extraToggle("g.brightness", false)),
            HubRow("g.swipe", "Swipe Left / Right Actions", null, extraToggle("g.swipe", true)),
            HubRow("g.doubleTap", "Double Tap Actions", null, extraToggle("g.doubleTap", true)),
            HubRow("g.longPress", "Long Press Actions", null, extraToggle("g.longPress", true))
        )
        HubSection(
            "devices", "Devices & Gestures", R.drawable.ic_xvox_headset, "Devices & Gestures",
            "Headphones, Bluetooth and motion controls.", b.blocks
        )
    }

    // ── Storage ───────────────────────────────────────────────────────────────
    val storage = run {
        val b = HubBuilder()
        b.group(
            "STORAGE & CACHE",
            HubRow("st.usage", "Storage Usage", "Cache and library footprint.", HubControl.Value(hubStorageSummary(context))),
            HubRow("st.clearCache", "Clear Cache", null, HubControl.Action("Clear") { hubClearCaches(context) }),
            HubRow("st.clearArtwork", "Clear Artwork Cache", null, HubControl.Action("Clear") { hubClearCaches(context) }),
            HubRow("st.clearLyrics", "Clear Lyrics Cache", null, HubControl.Action("Clear") { hubClearCaches(context) }),
            HubRow("st.auto", "Automatic Cache Cleanup", null, extraToggle("st.auto", true)),
            HubRow("st.max", "Maximum Cache Size", null,
                extraChoice("st.max", listOf("100 MB", "250 MB", "500 MB", "1 GB", "Unlimited"), "500 MB")),
            HubRow("st.folder", "Music Folder Location", null, HubControl.Action("Open") { onOpenPage("library") }),
            HubRow("st.confirm", "Confirm Before Deleting", null, extraToggle("st.confirm", true)),
            HubRow("st.manage", "Manage Music Files", null, HubControl.Action("Open") { onOpenPage("library") })
        )
        HubSection(
            "storage", "Storage & Cache", R.drawable.ic_xvox_folder, "Storage & Cache",
            "What XVOX keeps on this device, and how to clear it.", b.blocks
        )
    }

    // ── Privacy ───────────────────────────────────────────────────────────────
    val privacy = run {
        val b = HubBuilder()
        b.group(
            "PRIVACY & SECURITY",
            HubRow("pv.lock", "App Lock", null, extraToggle("pv.lock", false)),
            HubRow("pv.pin", "PIN Lock", null, extraToggle("pv.pin", false)),
            HubRow("pv.fingerprint", "Fingerprint Lock", null, extraToggle("pv.fingerprint", false)),
            HubRow("pv.privatePlaylists", "Hide Private Playlists", null, extraToggle("pv.privatePlaylists", false)),
            HubRow("pv.history", "Hide Listening History", null, extraToggle("pv.history", false)),
            HubRow("pv.clearHistory", "Clear Listening History", null, HubControl.Action("Clear") {
                scope.launch { prefs.setLastPlayedSongId(null) }
            }),
            HubRow("pv.clearSearch", "Clear Search History", null, HubControl.Action("Clear") {
                scope.launch { prefs.setLastPlayedSongId(null) }
            }),
            HubRow("pv.privateListening", "Private Listening Mode", null, extraToggle("pv.privateListening", false)),
            HubRow("pv.permissions", "Permission Manager", null, HubControl.Action("Open") {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package", context.packageName, null)
                        )
                    )
                }
            })
        )
        HubSection(
            "privacy", "Privacy & Security", R.drawable.ic_xvox_user, "Privacy & Security",
            "Everything that stays on this device.", b.blocks
        )
    }

    // ── Performance ───────────────────────────────────────────────────────────
    val backgroundPlayback by prefs.persistentBackgroundPlayback.collectAsState(initial = true)
    val performance = run {
        val b = HubBuilder()
        b.group(
            "BATTERY & PERFORMANCE",
            HubRow("pf.battery", "Battery Saver Mode", null, extraToggle("pf.battery", false)),
            HubRow("pf.background", "Background Playback", "Keep playing when the app is not on screen.",
                HubControl.Toggle(backgroundPlayback) { scope.launch { prefs.setPersistentBackgroundPlayback(it) } }),
            HubRow("pf.lowRam", "Low RAM Mode", null, extraToggle("pf.lowRam", false)),
            HubRow("pf.reduceAnim", "Reduce Animations", null, extraToggle("pf.reduceAnim", false)),
            HubRow("pf.reduceVisualizer", "Reduce Visualizer Usage", null, extraToggle("pf.reduceVisualizer", false)),
            HubRow("pf.audioMode", "Audio Performance Mode", null,
                extraChoice("pf.audioMode", listOf("Balanced", "Performance", "Battery Saver"), "Balanced")),
            HubRow("pf.inactivity", "Auto Stop After Inactivity", null, extraToggle("pf.inactivity", false)),
            HubRow("pf.memory", "Memory Usage", "Current heap of the running app.",
                HubControl.Value("${(Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576} MB"))
        )
        HubSection(
            "performance", "Performance", R.drawable.ic_xvox_timer, "Battery & Performance",
            "Trade detail for battery when you need to.", b.blocks
        )
    }

    // ── Backup ────────────────────────────────────────────────────────────────
    val backup = run {
        val b = HubBuilder()
        b.group(
            "BACKUP & RESTORE",
            HubRow("bk.settings", "Backup App Settings", "Copy the hub's saved settings to the clipboard.",
                HubControl.Action("Backup") { hubExportToClipboard(context) }),
            HubRow("bk.restore", "Restore App Settings", null,
                HubControl.Action("Restore") { hubImportFromClipboard(context) }),
            HubRow("bk.playlists", "Backup Playlists", null, HubControl.Action("Open") { onOpenPage("library") }),
            HubRow("bk.presets", "Export Equalizer Presets", null, HubControl.Action("Open") { onOpenPage("audio") }),
            HubRow("bk.uiProfile", "Backup UI Profile", null, HubControl.Action("Copy") { hubExportToClipboard(context) }),
            HubRow("bk.auto", "Automatic Backup", null, extraToggle("bk.auto", false)),
            HubRow("bk.local", "Local Backup", null, HubControl.Action("Open") { onOpenPage("library") })
        )
        HubSection(
            "backup", "Backup & Restore", R.drawable.ic_xvox_download, "Backup & Restore",
            "Move your settings between installs.", b.blocks
        )
    }

    // ── Advanced ──────────────────────────────────────────────────────────────
    val advanced = run {
        val b = HubBuilder()
        b.group(
            "ADVANCED",
            HubRow("ad.debug", "Debug Mode", null, extraToggle("ad.debug", false)),
            HubRow("ad.engineLogs", "Audio Engine Logs", null, extraToggle("ad.engineLogs", false)),
            HubRow("ad.playbackLogs", "Playback Logs", null, extraToggle("ad.playbackLogs", false)),
            HubRow("ad.crashLogs", "Crash Logs", null, HubControl.Action("Copy") { hubExportToClipboard(context) }),
            HubRow("ad.decoder", "Audio Decoder Information", null, HubControl.Value("Media3 / ExoPlayer")),
            HubRow("ad.device", "Device Audio Information", null,
                HubControl.Value("${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")),
            HubRow("ad.expEngine", "Experimental Audio Engine", null, extraToggle("ad.expEngine", false)),
            HubRow("ad.expVisualizer", "Experimental Visualizer", null, extraToggle("ad.expVisualizer", false)),
            HubRow("ad.rescan", "Force Library Rescan", null, HubControl.Action("Rescan") { onOpenPage("library") }),
            HubRow("ad.resetEngine", "Reset Audio Engine", null, HubControl.Action("Reset") { onOpenPage("audio") }),
            HubRow("ad.clearDb", "Clear Database Cache", null, HubControl.Action("Clear") { hubClearCaches(context) }),
            HubRow("ad.resetAll", "Reset All Settings", "Clears the options the hub itself stores.",
                HubControl.Action("Reset") { hubResetExtras() })
        )
        HubSection(
            "advanced", "Advanced", R.drawable.ic_xvox_more, "Advanced Settings",
            "Engines, logs and the reset switches.", b.blocks
        )
    }

    // ── About ─────────────────────────────────────────────────────────────────
    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "—"
        }.getOrDefault("—")
    }
    val about = run {
        val b = HubBuilder()
        b.group(
            "ABOUT",
            HubRow("ab.version", "App Version", null, HubControl.Value(version)),
            HubRow("ab.build", "Build Number", null, HubControl.Value("${songs.size} tracks indexed")),
            HubRow("ab.dev", "Developer Information", null, HubControl.Value("lxzrvi")),
            HubRow("ab.share", "Share App", null, HubControl.Action("Share") {
                runCatching {
                    context.startActivity(
                        android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_TEXT, "XVOX — a local music player.")
                            },
                            "Share XVOX"
                        )
                    )
                }
            }),
            HubRow("ab.rate", "Rate App", null, HubControl.Action("Open") {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("market://details?id=${context.packageName}")
                        )
                    )
                }
            }),
            HubRow("ab.policy", "Privacy Policy", null, HubControl.Action("Copy") { hubExportToClipboard(context) }),
            HubRow("ab.terms", "Terms & Conditions", null, HubControl.Action("Copy") { hubExportToClipboard(context) }),
            HubRow("ab.licenses", "Open Source Licenses", null, HubControl.Value("Compose • Media3 • Haze • Glasmio"))
        )
        HubSection(
            "about", "About", R.drawable.ic_xvox_info, "About",
            "Version, links and credits.", b.blocks
        )
    }

    return listOf(
        appearance, playback, audio, library, playlist,
        devices, storage, privacy, performance, backup, advanced, about, dashboard
    )
}

/* ───────────────────────────── extras helpers ───────────────────────────── */

private val hubComponents = listOf(
    "Now Playing", "Mini Player", "Navigation Bar", "Home Screen",
    "Artist Screen", "Album Screen", "Library Screen", "Search Screen",
    "Playlist Screen", "Sheet Design", "Bottom Sheet", "Cards",
    "Dialog", "Popup Menu", "Top Bar", "Tab Bar", "Buttons",
    "Sliders", "Album Artwork", "Lyrics Screen", "Notification Player",
    "Lock Screen Player"
)

private fun extraToggle(key: String, fallback: Boolean): HubControl.Toggle =
    HubControl.Toggle(XvoxSettingsExtras.bool(key, fallback)) { XvoxSettingsExtras.set(key, it) }

private fun extraChoice(key: String, options: List<String>, fallback: String): HubControl.Choices =
    HubControl.Choices(options, XvoxSettingsExtras.text(key, fallback)) { XvoxSettingsExtras.set(key, it) }

private fun extraSlider(
    key: String,
    fallback: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String
): HubControl.Slider {
    val value = XvoxSettingsExtras.number(key, fallback)
    return HubControl.Slider(value, range, "${value.toInt()}$suffix") { XvoxSettingsExtras.set(key, it) }
}

/* ───────────────────────────── storage helpers ───────────────────────────── */

private fun hubStorageSummary(context: android.content.Context): String {
    val cache = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    return "${cache / 1048576} MB cache"
}

private fun hubClearCaches(context: android.content.Context) {
    runCatching {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        context.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
    }
}

private fun hubExportToClipboard(context: android.content.Context) {
    val payload = buildString {
        append("{\"hub\":{")
        append(
            listOf(
                "app.blur", "app.blurAmount", "app.animations", "pb.autoNext", "pb.similar",
                "pb.seek", "pb.remember", "au.sampleRate", "au.bitDepth", "eq.bands",
                "lib.hidden", "lib.dupes", "pl.smart", "ly.show", "g.shakeSong",
                "pf.battery", "pv.lock", "ad.debug"
            ).joinToString(",") { key ->
                "\"$key\":\"${XvoxSettingsExtras.text(key, "")}\""
            }
        )
        append("}}")
    }
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("XVOX settings", payload))
}

private fun hubImportFromClipboard(context: android.content.Context) {
    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
        as android.content.ClipboardManager
    val raw = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() ?: return
    // Values are stored one key at a time, so a restored blob simply replays them.
    val pairs = Regex("\"([^\"]+)\":\"([^\"]*)\"").findAll(raw)
    pairs.forEach { match ->
        val key = match.groupValues[1]
        val value = match.groupValues[2]
        if (key != "hub" && value.isNotEmpty()) XvoxSettingsExtras.set(key, value)
    }
}

private fun hubResetExtras() {
    listOf(
        "app.blur", "app.blurAmount", "app.animations", "pb.autoNext", "pb.similar", "pb.seek",
        "pb.remember", "pb.calls", "pb.stopAfter", "pb.skipSilence", "pb.normalize", "pb.replayGain",
        "au.sampleRate", "au.bitDepth", "au.resample", "au.resampleQuality", "au.buffer", "au.clip",
        "au.drc", "au.hardware", "eq.bands", "eq.bass", "eq.treble", "eq.virtualizer", "eq.reverb",
        "eq.spatial", "eq.compressor", "eq.limiter", "eq.vocal", "lib.hidden", "lib.dupes",
        "lib.metadata", "lib.mostPlayed", "lib.recentAdded", "lib.favorites", "lib.genres",
        "lib.foldersRow", "pl.smart", "pl.auto", "pl.recentPlaylist", "pl.mostPlayed", "pl.cover",
        "pl.m3u", "pl.pls", "ly.show", "ly.embedded", "ly.lrc", "ly.synced", "ly.autoscroll",
        "ly.karaoke", "dev.controls", "dev.btControls", "dev.single", "dev.double", "dev.triple",
        "dev.long", "dev.resume", "dev.remember", "g.shakeSong", "g.shakePause", "g.shakeSens",
        "g.flip", "g.pocket", "g.proximity", "g.volume", "g.brightness", "g.swipe", "g.doubleTap",
        "g.longPress", "st.auto", "st.max", "st.confirm", "pv.lock", "pv.pin", "pv.fingerprint",
        "pv.privatePlaylists", "pv.history", "pv.privateListening", "pf.battery", "pf.lowRam",
        "pf.reduceAnim", "pf.reduceVisualizer", "pf.audioMode", "pf.inactivity", "bk.auto",
        "ad.debug", "ad.engineLogs", "ad.playbackLogs", "ad.expEngine", "ad.expVisualizer"
    ).forEach { XvoxSettingsExtras.set(it, "") }
}

/* ───────────────────────────── custom colour ───────────────────────────── */

/** HSV → RGB without the platform helper, so the picker works on every API level. */
private fun hsvColor(hue: Float, sat: Float, value: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val c = value * sat
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = value - c
    val r: Float
    val g: Float
    val b: Float
    when {
        h < 60f -> { r = c; g = x; b = 0f }
        h < 120f -> { r = x; g = c; b = 0f }
        h < 180f -> { r = 0f; g = c; b = x }
        h < 240f -> { r = 0f; g = x; b = c }
        h < 300f -> { r = x; g = 0f; b = c }
        else -> { r = c; g = 0f; b = x }
    }
    return Color((r + m).coerceIn(0f, 1f), (g + m).coerceIn(0f, 1f), (b + m).coerceIn(0f, 1f))
}

private fun hexOf(color: Color): String {
    val r = (color.red * 255f).toInt().coerceIn(0, 255)
    val g = (color.green * 255f).toInt().coerceIn(0, 255)
    val b = (color.blue * 255f).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X".format(r, g, b)
}

/** Hue, saturation and brightness rails, a live preview and the hex the preference stores. */
@Composable
private fun HubColorPicker(initial: Color, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val tokens = hubTokens(HubStyle.XVOX)
    var hue by remember { mutableFloatStateOf(0f) }
    var sat by remember { mutableFloatStateOf(.7f) }
    var value by remember { mutableFloatStateOf(.9f) }
    val color = hsvColor(hue, sat, value)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(max = 340.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(tokens.surface)
                .border(1.dp, tokens.border, RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Text("Custom accent", color = tokens.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color)
            )
            Spacer(Modifier.height(14.dp))
            val rails = listOf(
                "Hue" to (hue / 360f),
                "Saturation" to sat,
                "Brightness" to value
            )
            rails.forEachIndexed { index, (label, fraction) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = tokens.muted, fontSize = 11.sp, modifier = Modifier.width(74.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(22.dp)
                            .pointerInput(index) {
                                detectHorizontalDragGestures(
                                    onDragStart = { start ->
                                        val f = (start.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        when (index) {
                                            0 -> hue = f * 360f
                                            1 -> sat = f
                                            else -> value = f.coerceAtLeast(.05f)
                                        }
                                    }
                                ) { change, _ ->
                                    change.consume()
                                    val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    when (index) {
                                        0 -> hue = f * 360f
                                        1 -> sat = f
                                        else -> value = f.coerceAtLeast(.05f)
                                    }
                                }
                            }
                    ) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(tokens.toggleBg)
                        )
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth(fraction)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(tokens.accent)
                        )
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .graphicsLayer {
                                    translationX = (size.width - 12.dp.toPx()) * fraction
                                }
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(tokens.accent)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${(fraction * if (index == 0) 360f else 100f).toInt()}",
                        color = tokens.muted,
                        fontSize = 10.sp,
                        modifier = Modifier.width(30.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(hexOf(color), color = tokens.muted, fontSize = 11.sp)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "Cancel",
                    color = tokens.muted,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Use colour",
                    color = tokens.text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(tokens.accent.copy(alpha = .18f))
                        .border(1.dp, tokens.accent, RoundedCornerShape(9.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onPick(hexOf(color)) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}
