package com.khaledhassan.joseph.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.recordings.Recordings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** The weeks both charts draw: this one, and the seven before it. */
private const val WEEKS = 8
private const val DAY_MS = 24 * 60 * 60 * 1000L

/**
 * What the app can honestly say about itself, from the list it already holds:
 * how many recordings, how long they run, and the last eight weeks of both.
 * Nothing here is measured specially for the screen - a number it cannot work
 * out from the recordings is a number it does not show.
 */
internal data class DeveloperFacts(
    val count: Int = 0,
    val totalMillis: Long = 0,
    val longestMillis: Long = 0,
    val averageMillis: Long = 0,
    /** When the oldest recording was, in the list's own words. */
    val firstWhen: String? = null,
    /** Recordings in each of the last [WEEKS] weeks, oldest first. */
    val weeks: List<Int> = List(WEEKS) { 0 },
    /** Minutes recorded in each of those weeks, oldest first. */
    val minutes: List<Int> = List(WEEKS) { 0 },
) {
    val empty: Boolean get() = count == 0

    companion object {
        /** [recordings] as the screen's numbers, [now] the phone's clock. */
        fun of(recordings: List<Recording>, now: Long): DeveloperFacts {
            if (recordings.isEmpty()) return DeveloperFacts()
            val total = recordings.sumOf { it.durationMillis }
            val longest = recordings.maxOf { it.durationMillis }
            val oldest = recordings.filter { it.startedAtMillis != null }.minByOrNull { it.startedAtMillis!! }
            val counts = IntArray(WEEKS)
            val seconds = LongArray(WEEKS)
            for (recording in recordings) {
                val at = recording.startedAtMillis ?: continue
                val days = (now - at) / DAY_MS
                // A recording from the future (a clock set wrong) is left out
                // rather than drawn in this week.
                if (days < 0) continue
                val week = (days / 7).toInt()
                if (week !in 0 until WEEKS) continue
                val index = WEEKS - 1 - week
                counts[index]++
                seconds[index] += recording.durationMillis / 1000L
            }
            return DeveloperFacts(
                count = recordings.size,
                totalMillis = total,
                longestMillis = longest,
                averageMillis = total / recordings.size,
                firstWhen = oldest?.whenLabel,
                weeks = counts.toList(),
                minutes = seconds.map { (it / 60.0).roundToInt() },
            )
        }
    }
}

/**
 * The Developer: who makes Joseph, what the app has recorded, what it is built
 * with, where to find him, and what each version brought.
 *
 * A page of its own rather than a sheet, because it is a place to look around
 * in, not an action on the list behind it. Every number on it is worked out
 * from the recordings on the phone ([DeveloperFacts]); the version history is
 * the releases' own notes, shipped as assets; nothing is typed in here that
 * the app cannot stand behind.
 */
@Composable
internal fun DeveloperScreen(state: UiState, vm: MainViewModel) {
    val now = LocalNow.current()
    val facts = remember(state.recordings, now) { DeveloperFacts.of(state.recordings, now) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        DeveloperHead(state.appVersion)
        Text(
            stringResource(R.string.developer_bio),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Stats(facts)
        if (!facts.empty) {
            ChartCard(
                title = stringResource(R.string.developer_week_chart),
                note = stringResource(R.string.developer_week_chart_note),
            ) { WeekBars(facts.weeks) }
            ChartCard(
                title = stringResource(R.string.developer_talk_chart),
                note = stringResource(R.string.developer_talk_chart_note),
            ) { TalkLine(facts.minutes) }
        }
        BuiltWith()
        FindHim(onOpen = vm::openUrl)
        VersionHistory()
        Credits()
    }
}

/** The two parts of the head the tests reach for: the whole row, for a picture
 *  of the name beside the photo, and the circle itself, for a finger. */
internal const val DEVELOPER_HEAD = "developer-head"
internal const val DEVELOPER_PORTRAIT = "developer-portrait"

/**
 * A finger landing anywhere on what this is put on, for the portrait's turn:
 * no click of its own, so nothing beside it gains a tap target that reads as a
 * button, and the picture keeps the row's own reading order.
 */
private fun Modifier.turnsOnTap(onTap: () -> Unit): Modifier =
    pointerInput(Unit) { detectTapGestures { onTap() } }

/** The photo, the name, and the version on the phone. The portrait is a
 *  bundled image cropped to the circle; the monogram stays underneath it for a
 *  build that carries no such file.
 *
 *  The circle turns once about its upright axis every time the page opens, and
 *  again under a finger (Khaled, 2026-12-10). It goes the whole way round, so it
 *  comes back to the face it started on and nothing has to be put back, and it is
 *  turned where it is drawn rather than where it is laid out, so the name beside
 *  it does not move. A phone with its animations turned off is given the photo as
 *  it is. */
@Composable
private fun DeveloperHead(version: String) {
    var turns by remember { mutableIntStateOf(0) }
    val turn = remember { Animatable(0f) }
    val still = rememberAnimationsStilled()
    LaunchedEffect(turns, still) {
        turn.snapTo(0f)
        if (still) return@LaunchedEffect
        turn.animateTo(360f, tween(durationMillis = PORTRAIT_TURN_MS, easing = FastOutSlowInEasing))
    }
    Row(
        modifier = Modifier.testTag(DEVELOPER_HEAD),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(64.dp)
                .liftedShadow()
                .graphicsLayer {
                    // The whole way round about its upright axis, drawn where
                    // it is rather than laid out: the name beside it does not
                    // move, and the row keeps its height.
                    rotationY = turn.value
                }
                .clip(RoundedCornerShape(32.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .turnsOnTap { turns++ }
                .testTag(DEVELOPER_PORTRAIT),
            contentAlignment = Alignment.Center,
        ) {
            if (hasPortrait()) {
                Image(
                    painter = painterResource(R.drawable.developer_portrait),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    "KH",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Kha Led Hassan",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(R.string.developer_role),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (version.isNotBlank()) {
                Text(
                    stringResource(R.string.developer_version, version),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Whether this build carries the portrait: it is an ordinary drawable, so a
 *  build without one falls back to the monogram rather than failing to draw. */
@Composable
private fun hasPortrait(): Boolean {
    val resources = LocalResources.current
    return remember(resources) {
        runCatching { resources.getDrawable(R.drawable.developer_portrait, null) }.isSuccess
    }
}

/** The numbers, as tiles: three across, then the two that are dates and
 *  averages. */
@Composable
private fun Stats(facts: DeveloperFacts) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.developer_stats),
            style = MaterialTheme.typography.titleMedium,
        )
        if (facts.empty) {
            Text(
                stringResource(R.string.developer_nothing_yet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(stringResource(R.string.developer_stat_recordings), facts.count.toString(), Modifier.weight(1f))
            Tile(stringResource(R.string.developer_stat_time), Recordings.duration(facts.totalMillis), Modifier.weight(1f))
            Tile(stringResource(R.string.developer_stat_longest), Recordings.duration(facts.longestMillis), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile(stringResource(R.string.developer_stat_average), Recordings.duration(facts.averageMillis), Modifier.weight(1f))
            facts.firstWhen?.let { whenItWas ->
                Tile(stringResource(R.string.developer_stat_first), whenItWas, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

/** A chart's card: its name, what it counts, and the drawing itself. */
@Composable
private fun ChartCard(title: String, note: String, chart: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            chart()
        }
    }
}

/** The two charts, for the tests to press and measure. */
internal const val WEEK_CHART = "developer-week-chart"
internal const val TALK_CHART = "developer-talk-chart"

/** How long one bar or point waits behind the one before it, and the headroom
 *  the settle is given: a spring goes a little past its number before it rests
 *  there, and the tallest bar must not run out of the top of its box. */
private const val CHART_STAGGER_MS = 120L
private const val CHART_HEADROOM = 0.92f

/**
 * How the bars and points come up: a softer spring than the app's other
 * motion, and slower to rest. Khaled found the first cut of these charts too
 * fast (2026-12-10) and asked for them to take their time - this page is the
 * one place that is a show rather than an answer to a tap, so it is the one
 * place allowed to run past the 120-250 ms band everything else lands in.
 * StiffnessMedium had each bar at its number in about a fifth of a second, so
 * the eight weeks were over almost before they were seen.
 */
private const val CHART_SETTLE_STIFFNESS = 220f
private const val CHART_SETTLE_DAMPING = 0.7f

/**
 * How long the portrait takes to turn the whole way round, on opening the page
 * and again under a finger: slow enough to watch the face go edge-on and come
 * back, which is the whole of the effect (Khaled, 2026-12-10).
 */
private const val PORTRAIT_TURN_MS = 1_500

/**
 * How far each bar or point has grown, 0 to 1, one number each: from nothing
 * when the page opens and from nothing again each time a finger lands on it,
 * so what is drawn comes to rest on the same numbers it drew before (Khaled,
 * 2026-12-10). [data] is what the chart counts, and new numbers replay it too.
 *
 * They set off one behind another and each springs up, so the chart reads as
 * climbing rather than appearing, and settles on its own number rather than
 * stopping dead. A phone with its animations turned off is given the real
 * numbers at once, as [pulsing] keeps still for the same setting.
 */
@Composable
private fun staggeredGrowth(count: Int, data: Any, replays: Int, still: Boolean): List<Float> {
    val marks = remember(count) { List(count) { Animatable(0f) } }
    LaunchedEffect(count, data, replays, still) {
        marks.forEach { it.snapTo(if (still) 1f else 0f) }
        if (still) return@LaunchedEffect
        marks.forEachIndexed { index, mark ->
            launch {
                delay(index * CHART_STAGGER_MS)
                mark.animateTo(1f, spring(dampingRatio = CHART_SETTLE_DAMPING, stiffness = CHART_SETTLE_STIFFNESS))
            }
        }
    }
    return marks.map { it.value }
}

/** How many fingers have landed on a chart since it was composed: none until
 *  the first press, one more for each after it. */
@Composable
private fun rememberReplays(source: InteractionSource): Int {
    var replays by remember { mutableIntStateOf(0) }
    val pressed by source.collectIsPressedAsState()
    LaunchedEffect(pressed) { if (pressed) replays++ }
    return replays
}

/**
 * A bar for each week, grown from the floor when the screen opens and again
 * under a finger - the animation is the only thing that moves, so a chart read
 * twice reads the same.
 */
@Composable
private fun WeekBars(counts: List<Int>) {
    val source = remember { MutableInteractionSource() }
    val growth = staggeredGrowth(counts.size, counts, rememberReplays(source), rememberAnimationsStilled())
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val tallest = max(1, counts.maxOrNull() ?: 1)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
            .reportsPress(source)
            .testTag(WEEK_CHART),
    ) {
        val n = counts.size
        if (n == 0) return@Canvas
        val gap = 8.dp.toPx()
        val width = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
        val radius = CornerRadius(width / 2, width / 2)
        counts.forEachIndexed { index, value ->
            val slot = if (rtl) n - 1 - index else index
            val x = slot * (width + gap)
            drawRoundRect(color = track, topLeft = Offset(x, 0f), size = Size(width, size.height), cornerRadius = radius)
            val tall = size.height * CHART_HEADROOM * (value.toFloat() / tallest) * growth[index]
            if (tall > 0f) {
                drawRoundRect(
                    color = bar,
                    topLeft = Offset(x, size.height - tall),
                    // A week with one recording is a short bar, not a dot.
                    size = Size(width, tall.coerceAtLeast(6.dp.toPx())),
                    cornerRadius = radius,
                )
            }
        }
    }
}

/**
 * The week's talk time as a line, climbing from the first point to the last as
 * the screen opens and again under a finger: each point springs up a little
 * after the one before it, so the line is pulled into place rather than
 * appearing whole.
 */
@Composable
private fun TalkLine(minutes: List<Int>) {
    val source = remember { MutableInteractionSource() }
    val growth = staggeredGrowth(minutes.size, minutes, rememberReplays(source), rememberAnimationsStilled())
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ink = MaterialTheme.colorScheme.primary
    val dot = MaterialTheme.colorScheme.secondary
    val tallest = max(1, minutes.maxOrNull() ?: 1)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
            .reportsPress(source)
            .testTag(TALK_CHART),
    ) {
        val n = minutes.size
        if (n < 2) return@Canvas
        val step = size.width / (n - 1)
        fun at(index: Int): Offset {
            val along = index * step
            val x = if (rtl) size.width - along else along
            val y = size.height - size.height * CHART_HEADROOM * (minutes[index].toFloat() / tallest) * growth[index]
            return Offset(x, y)
        }
        // Up to the last point that has set off: the line is pulled into place
        // from one end rather than drawn along its length.
        val drawn = Path()
        var started = 0
        minutes.indices.forEach { index ->
            if (growth[index] <= 0f) return@forEach
            val point = at(index)
            if (started == 0) drawn.moveTo(point.x, point.y) else drawn.lineTo(point.x, point.y)
            started++
        }
        if (started >= 2) {
            drawPath(
                drawn,
                color = ink,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        // The weeks themselves, so the line has something to sit on.
        minutes.forEachIndexed { index, value ->
            if (value <= 0 || growth[index] <= 0f) return@forEachIndexed
            val point = at(index)
            if (point.x <= (if (rtl) size.width else 0f) || point.x >= (if (rtl) 0f else size.width)) return@forEachIndexed
            drawCircle(color = dot, radius = 3.dp.toPx(), center = point)
        }
    }
}

/** The stack, in the app's own terms: no library names beyond the two a person
 *  would recognise, and nothing it does not use. */
@Composable
/**
 * A brand's mark, as the brand itself draws it: a vector in the brand's own
 * colours, so it is not tinted to the theme - the mark of a thing should look
 * like that thing on every look. GitHub's mark is one colour by design and
 * its near black would vanish on the dark looks, so it takes the theme's ink
 * instead, as a single-colour mark is meant to ([BrandInk]).
 */
@Composable
private fun BrandMark(@DrawableRes mark: Int, size: Dp = 24.dp) {
    Image(
        painter = painterResource(mark),
        contentDescription = null,
        modifier = Modifier.size(size),
    )
}

/** A single-colour mark, in the theme's ink, so it reads on every look. */
@Composable
private fun BrandInk(@DrawableRes mark: Int) {
    Icon(
        painter = painterResource(mark),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(24.dp),
    )
}

/** Two marks on one row's leading edge: Kotlin, and the Compose it draws in. */
@Composable
private fun BrandPair(@DrawableRes first: Int, @DrawableRes second: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(first, 22.dp)
        BrandMark(second, 22.dp)
    }
}

private fun BuiltWith() {
    SettingsGroup(stringResource(R.string.developer_built)) {
        row {
            SettingsRow(
                title = stringResource(R.string.developer_built_language),
                leading = { BrandPair(R.drawable.brand_kotlin, R.drawable.brand_compose) },
            )
        }
        row {
            SettingsRow(
                title = stringResource(R.string.developer_built_design),
                leading = { BrandMark(R.drawable.brand_material) },
            )
        }
        row {
            SettingsRow(
                title = stringResource(R.string.developer_built_capture),
                icon = SettingsIcons.Mic,
            )
        }
        row {
            SettingsRow(
                title = stringResource(R.string.developer_built_offline),
                icon = SettingsIcons.CloudOff,
            )
        }
    }
}

/** Where to find him: each row opens the page in whatever app the phone has. */
@Composable
private fun FindHim(onOpen: (String) -> Unit) {
    SettingsGroup(stringResource(R.string.developer_find_him)) {
        row {
            SettingsRow(
                title = "GitHub",
                summary = stringResource(R.string.developer_github_what),
                leading = { BrandInk(R.drawable.brand_github) },
                onClick = { onOpen(GITHUB) },
            )
        }
        row {
            SettingsRow(
                title = "YouTube",
                summary = stringResource(R.string.developer_youtube_what),
                leading = { BrandMark(R.drawable.brand_youtube) },
                onClick = { onOpen(YOUTUBE) },
            )
        }
        row {
            SettingsRow(
                title = "Facebook",
                summary = stringResource(R.string.developer_facebook_what),
                leading = { BrandMark(R.drawable.brand_facebook) },
                onClick = { onOpen(FACEBOOK) },
            )
        }
    }
}

/**
 * What each version brought, newest first: the releases' own notes, read from
 * the assets the build ships, in the app's language.
 */
@Composable
private fun VersionHistory() {
    val context = LocalContext.current
    val arabic = Strings.isArabic()
    val history by produceState(emptyList<Pair<String, String>>(), arabic) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.list("").orEmpty()
                    .filter { it.matches(VERSION_FILE) }
                    .map { file ->
                        val notes = context.assets.open(file).bufferedReader().use { it.readText() }
                        val version = file.removeSuffix(".md")
                        val line = ReleaseNotesText.forLanguage(notes, arabic)
                            .lines()
                            .firstOrNull { it.isNotBlank() && !it.trim().startsWith("#") }
                            .orEmpty()
                            .trim()
                            .replace("**", "")
                        version to line
                    }
                    .sortedByDescending { (version, _) ->
                        version.split('.').map { it.toIntOrNull() ?: 0 }
                            .let { parts -> parts.getOrElse(0) { 0 } * 10000 + parts.getOrElse(1) { 0 } * 100 + parts.getOrElse(2) { 0 } }
                    }
                    .take(6)
            }.getOrDefault(emptyList())
        }
    }
    if (history.isEmpty()) return
    SettingsGroup(stringResource(R.string.developer_history), note = stringResource(R.string.developer_history_note)) {
        history.forEach { (version, line) ->
            row(key = version) {
                SettingsRow(title = version, summary = line.ifBlank { null }, icon = Icons.Filled.Info)
            }
        }
    }
}

/** The sign-off the releases carry, in the same form. */
@Composable
private fun Credits() {
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.developer_credits_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.developer_credits_names),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
        )
    }
}

private val VERSION_FILE = Regex("""\d+\.\d+\.\d+\.md""")
private const val GITHUB = "https://github.com/Khaledhassan12"
private const val YOUTUBE = "https://www.youtube.com/@spyhuman9273"
private const val FACEBOOK = "https://www.facebook.com/Khaledbanzema"
