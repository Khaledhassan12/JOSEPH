package com.khaledhassan.joseph.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.calls.SimCarrier
import com.khaledhassan.joseph.hoursMinutesSeconds
import com.khaledhassan.joseph.language.Language
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.playback.Output
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.ui.theme.DeckColors
import com.khaledhassan.joseph.ui.theme.JemRecColors
import com.khaledhassan.joseph.ui.theme.LocalLook
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.ui.theme.LookFonts
import com.khaledhassan.joseph.ui.theme.MultitrackColors
import com.khaledhassan.joseph.ui.theme.deckColors
import com.khaledhassan.joseph.ui.theme.memoColors
import com.khaledhassan.joseph.ui.theme.multitrackColors
import kotlin.math.roundToInt
import com.khaledhassan.joseph.ui.theme.pressedFace

/**
 * What a recording's row can ask for: playing it, seeking and stopping,
 * keeping and sharing it, and selecting it. MainViewModel's, in the app; a
 * picture's rows (ThemePreview) take [None], as they take no taps. A row
 * gets this and the state it draws, not the whole view model.
 */
interface RowEvents {
    fun play(recording: Recording)
    fun seekTo(ms: Int)

    /** Where the sound of the recording playing is now, for the playhead's
     *  every frame; null when nothing can say - the row then draws what its
     *  state says. */
    fun positionNow(): Int? = null
    fun stopPlaying()

    /** The player's button: the earpiece, or back to the speaker. */
    fun chooseOutput(output: Output)
    fun toggleKept(recording: Recording)

    /** The star on a row tapped: this number a favourite, or not any more. */
    fun toggleFavourite(recording: Recording)
    fun share(recording: Recording)

    /** The player's ⓘ: what is known of the recording, and the way from it
     *  to every call with the person (Details). */
    fun details(recording: Recording)
    fun startSelecting(recording: Recording)
    fun toggleSelected(recording: Recording)

    /** Asks for nothing: a picture's rows. */
    object None : RowEvents {
        override fun play(recording: Recording) = Unit
        override fun seekTo(ms: Int) = Unit
        override fun stopPlaying() = Unit
        override fun chooseOutput(output: Output) = Unit
        override fun toggleKept(recording: Recording) = Unit
        override fun toggleFavourite(recording: Recording) = Unit
        override fun share(recording: Recording) = Unit
        override fun details(recording: Recording) = Unit
        override fun startSelecting(recording: Recording) = Unit
        override fun toggleSelected(recording: Recording) = Unit
    }
}

/**
 * One recording in the list, as the look draws it: Memo a card, Deck a
 * recorder's track, Multitrack an editor's lane - and in each the same three
 * lines beside the photo: the name, the details, then the waveform with the
 * length, Keep and Share at its end. Design A of the canvas's "Recordings
 * list, four ways", with player 1 of "The player, three ways" - the user's
 * choices, 2026-10-23, for one layout in all three looks and more room for
 * the name.
 *
 * WHAT THE ROW DID BEFORE, AND WHERE EACH NOW IS:
 * - a tap plays, a long press starts selecting, and while selecting a tap
 *   picks: rowTaps, the same in every look;
 * - the photo, flipping to a tick, and tapped to select: RowAvatar - now in
 *   every look and in the player too, where it used to become the play key;
 * - the name or number, with the contact's favourite star: RowName, now with
 *   the whole width of its line;
 * - direction, message, messenger app, time - each giving way in order when
 *   short of room: RowMeta, now with a phone for a phone call, and in
 *   Multitrack too, which said the kind in words and the time over the photo;
 * - a play mark by the length, a pause mark on the one playing, neither
 *   while selecting: PlayLength;
 * - Keep and Share, gone while selecting: RowActions, now at the end of the
 *   waveform's line;
 * - at least 64dp tall, selecting or not; the playing one tinted, not while
 *   selecting;
 * - the player under the one playing, with its waveform (or the slider
 *   until that is worked out) and a way to fold it: each look's player, now
 *   the card's whole width, its play key at the head of a bar with the time,
 *   Keep, Share and the fold.
 * Dropped, at the user's word: Multitrack's clips as long as their calls -
 * every clip is full width now, so none gives up room for its name.
 */
@Composable
internal fun RecordingRow(recording: Recording, day: Day, state: UiState, events: RowEvents) {
    when (LocalLook.current) {
        Look.MEMO -> MemoRow(recording, day, state, events)
        Look.DECK -> DeckRow(recording, day, state, events)
        Look.MULTITRACK -> MultitrackRow(recording, day, state, events)
    }
}

/**
 * Whether the rows may start a selection: not on the Calls tab, which has
 * none - there a recorded call's row is its Recordings row in every other
 * way, and a long press or a tap on its photo would start a selection with
 * no toolbar to act on it.
 */
internal val LocalRowsSelectable = staticCompositionLocalOf { true }

/**
 * Whether this row is where its recording's player opens. Always, but on
 * the Calls tab, where a call that came in during another's recording (call
 * waiting) shares it: there the player opens under one of their rows (the
 * topmost), not both - each opened its own, two seek bars for one playback.
 * The other row shows the recording playing, tinted, as any current row.
 */
internal val LocalPlayerHere = staticCompositionLocalOf { true }

/** What a tap means: play - or, selecting, pick; a long press starts
 *  selecting, as Material's selection pattern has it: "On touch devices,
 *  select an item by pressing and holding it" (m1.material.io, Patterns >
 *  Selection, read 2026-10-23). Which is why a long press is not a menu.
 *  Not @ReadOnlyComposable: its lambdas are cached in slots, which need a
 *  group of their own (instructionTap, HeaderParts). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.rowTaps(
    recording: Recording,
    state: UiState,
    events: RowEvents,
    interactionSource: MutableInteractionSource? = null,
    /** Whether a tap draws the ripple. A band that lights its own face under a
     *  finger needs no wash of grey laid over it as well. */
    ripple: Boolean = true,
): Modifier {
    val haptics = LocalHapticFeedback.current
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val indication = if (ripple) LocalIndication.current else null
    if (!LocalRowsSelectable.current) {
        return clickable(interactionSource = source, indication = indication, onClickLabel = Strings.get(R.string.calls_action_play)) { haptics.tap(); events.play(recording) }
    }
    // Selecting, the row says whether it is picked - TalkBack's "Selected" -
    // and what a tap does to it: the custom control's own state, as Android
    // asks (Compose accessibility, semantics). Until 1.2 every row said
    // "Select", picked or not; only a picked row's photo said "Selected".
    val picked = state.selecting && recording.name in state.selected
    val selection = if (state.selecting) {
        semantics { selected = picked; stateDescription = if (picked) Strings.get(R.string.recordingrows_selected) else Strings.get(R.string.recordingrows_not_selected) }
    } else {
        this
    }
    return selection.combinedClickable(
        interactionSource = source,
        indication = indication,
        onClickLabel = if (state.selecting) (if (picked) Strings.get(R.string.row_deselect) else Strings.get(R.string.row_select)) else Strings.get(R.string.calls_action_play),
        onLongClickLabel = if (state.selecting) (if (picked) Strings.get(R.string.row_deselect) else Strings.get(R.string.row_select)) else Strings.get(R.string.row_start_selecting),
        onClick = {
            if (state.selecting) {
                haptics.toggle(recording.name !in state.selected)
                events.toggleSelected(recording)
            } else {
                haptics.tap()
                events.play(recording)
            }
        },
        onLongClick = {
            if (state.selecting) {
                haptics.toggle(recording.name !in state.selected)
                events.toggleSelected(recording)
            } else {
                haptics.longPress()
                events.startSelecting(recording)
            }
        },
    )
}

/** The photo: tapped, it selects the row (the Gmail split - the photo
 *  selects, the row plays), and it turns over to a tick when picked. */
@Composable
internal fun RowAvatar(
    recording: Recording,
    state: UiState,
    events: RowEvents,
    container: Color = MaterialTheme.colorScheme.secondary,
    content: Color = MaterialTheme.colorScheme.onSecondary,
    edge: Color? = null,
    /** The round shadow under the photo. Off on a lane (Multitrack), where
     *  the clip is the one thing that casts one. */
    lifted: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val size = RowPhoto
    if (!LocalRowsSelectable.current) {
        CallerAvatar(recording.caller, recording.callerPhoto, size, container, content, edge, lifted)
        return
    }
    val selected = recording.name in state.selected
    SelectableAvatar(recording.caller, recording.callerPhoto, selected, size, container, content, edge, lifted = lifted) {
        if (state.selecting) {
            haptics.toggle(!selected)
            events.toggleSelected(recording)
        } else {
            haptics.longPress()
            events.startSelecting(recording)
        }
    }
}

/** The contact's name, or the number, and the favourite star - the user's to
 *  tap where the call has a number or a name to keep it by. */
@Composable
internal fun RowName(recording: Recording, style: TextStyle, events: RowEvents) {
    NameLine(
        recording.caller ?: recording.whenLabel,
        recording.callerFavorite,
        style,
        onFavourite = recording.favouriteKey?.let { { events.toggleFavourite(recording) } },
        merged = recording.merged,
    )
}

/**
 * A row's name line, with the favourite star: a recording's (RowName) and a
 * call's on the Calls tab, so the two kinds, side by side there, are one line -
 * the Calls tab's was a copy of it.
 *
 * Where there is a star to tap ([onFavourite]) it is always drawn, gold when
 * the call is a favourite and a faint one when it is not: a mark that appears
 * only once it is a favourite is a mark nobody can find to make one (Khaled,
 * 2026-12-07 - the star he could not see). The box is 24dp round the 16dp
 * mark, so the mark sits 4dp after the name as it did, the name keeps its
 * single line and its ellipsis, and the star neither moves nor shrinks with the
 * text - one layout, whether the contact's own name holds a star or not.
 */
@Composable
internal fun NameLine(label: String, favourite: Boolean, style: TextStyle, onFavourite: (() -> Unit)? = null, merged: Boolean = false) {
    val haptics = LocalHapticFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            label,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        // A file a merge wrote says so, beside its name and before the star:
        // the joined recording and the parts it was made of are otherwise the
        // same row, and this is what tells them apart (RecordingMarks.Merged).
        if (merged) MergedBadge(Modifier.padding(start = 6.dp))
        if (onFavourite != null || favourite) {
            val ink = style.color.takeIf { it.isSpecified } ?: LocalContentColor.current
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .then(
                        if (onFavourite != null) {
                            Modifier
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = Strings.get(
                                        if (favourite) R.string.recordingrows_remove_from_favourites
                                        else R.string.recordingrows_add_to_favourites,
                                    ),
                                ) {
                                    haptics.tap()
                                    onFavourite()
                                }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = if (onFavourite == null) Strings.get(R.string.row_favourite) else null,
                    tint = if (favourite) JemRecColors.favorite else ink.copy(alpha = 0.35f),
                    modifier = Modifier.size(16.dp).starBounce(favourite, JemRecColors.favorite),
                )
            }
        }
    }
}

/**
 * The line under the name, the same in every look: direction, how the call
 * came - a phone for a phone call, the messenger's own icon for one of
 * theirs, so every row says it and not only the messengers' (the user,
 * 2026-10-23) - a message's mark, when, and for a call recorded in parts
 * which part ("Part 1 of 2", PartNumbers). The time gives way first when
 * room is short (see YieldingRow), the part before it, the app's name in
 * words, where its icon cannot be had, before both. The length is not here:
 * it ends the waveform's line.
 */
@Composable
internal fun RowMeta(recording: Recording, day: Day, style: TextStyle, tint: Color) {
    val names = Language.nameLocale(LocalContext.current)
    // Which app, by its own icon - unless the headline already says it
    // ("Viber call").
    val app = recording.app?.takeIf { recording.caller != Strings.get(R.string.calls_app_call, it) }
    val appIcon = recording.parsedName?.app
        ?.takeIf { app != null }
        ?.let { rememberAppIcon(packagesForTag(it), 16.dp) }
    DetailsLine(
        style, tint,
        // No arrow where the direction is not known (a messenger call whose
        // app did not say).
        incoming = recording.incoming.takeIf { recording.directionKnown },
        phone = recording.app == null,
        appIcon = appIcon,
        appName = app,
        message = recording.message,
        part = recording.partOf?.let { Strings.get(R.string.recordingrows_part_of, it.index, it.of) },
        sim = recording.sim,
        // With no caller the headline already is the date.
        time = if (recording.caller != null) {
            (recording.shownAt ?: recording.startedAtMillis)?.let { timeUnder(day, it, names) } ?: recording.whenLabel
        } else {
            null
        },
    )
}

/**
 * A row's details line - which way, a phone or the messenger's icon, the
 * answering machine's mark, when, which part - giving way in a set order
 * when short of room (YieldingRow): a recording's (RowMeta) and an
 * unrecorded call's on the Calls tab (CallMeta), so the two kinds, side by
 * side there, are one line - the call's was a copy in a plain row, and broke
 * otherwise at large text. [arrowTint] and [arrowWords] are the call's: red, and its kind, for
 * one nobody answered.
 */
@Composable
internal fun DetailsLine(
    style: TextStyle,
    tint: Color,
    incoming: Boolean?,
    phone: Boolean,
    time: String?,
    arrowTint: Color = tint,
    arrowWords: String? = null,
    appIcon: ImageBitmap? = null,
    appName: String? = null,
    message: Boolean = false,
    part: String? = null,
    sim: String? = null,
) {
    YieldingRow(gap = 4.dp) {
        if (incoming != null) {
            if (arrowWords != null) {
                DirectionArrow(incoming, tint = arrowTint, description = arrowWords)
            } else {
                DirectionArrow(incoming, tint = arrowTint)
            }
        }
        if (phone) {
            Icon(Icons.Filled.Call, contentDescription = Strings.get(R.string.row_phone_call), tint = tint, modifier = Modifier.size(14.dp))
        }
        if (appIcon != null) Image(appIcon, contentDescription = appName, modifier = Modifier.size(16.dp))
        if (message) {
            Icon(messageIcon, contentDescription = Strings.get(R.string.row_message), tint = tint, modifier = Modifier.size(16.dp))
        }
        if (time != null) {
            Text(
                time,
                style = style,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId(GivesWay(order = 3)),
            )
        }
        if (sim != null) {
            SimChip(sim, style, tint, Modifier.layoutId(GivesWay(order = 2, whole = true)))
        }
        if (part != null) {
            Text(
                "· $part",
                style = style,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId(GivesWay(order = 2, atLeast = 40.dp)),
            )
        }
        val app = appName
        if (app != null && appIcon == null) {
            Text(
                "· $app",
                style = style,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId(GivesWay(order = 1, atLeast = 40.dp)),
            )
        }
    }
}

/**
 * The SIM a call went through, as a small label after the time, with no outline: the
 * SIM mark and its name, in the line's own colour so it sits quietly in every
 * look. Shown whole or not at all (GivesWay) - a name cut in half says
 * nothing - and a long name is shortened before it is asked to fit.
 */
@Composable
private fun SimChip(name: String, style: TextStyle, tint: Color, modifier: Modifier = Modifier) {
    val shown = if (name.length > SIM_NAME_MOST) name.take(SIM_NAME_MOST - 1) + "…" else name
    val words = Strings.get(R.string.recordingrows_sim, name)
    Row(
        modifier
            .semantics(mergeDescendants = true) { contentDescription = words }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val carrier = SimCarrier.of(name)
        if (carrier != null) {
            SimLogo(carrier)
        } else {
            Icon(SimIcons.Card, contentDescription = null, tint = tint, modifier = Modifier.size(11.dp))
        }
        Text(shown, style = style, color = tint, maxLines = 1, softWrap = false)
    }
}

/**
 * A carrier's mark in a round badge, the same size for every carrier, lifted
 * off the row by a shadow so it stands out toward the front. It settles in once - a small swell from a little
 * smaller, fading in over a third of a second - and then stays still, so a
 * list of calls is not busy.
 */
@Composable
private fun SimLogo(carrier: SimCarrier) {
    val first = remember(carrier) { SimBadgesSettled.first(carrier) }
    var arrived by remember(carrier) { mutableStateOf(!first) }
    LaunchedEffect(carrier) { arrived = true }
    val settle by animateFloatAsState(
        targetValue = if (arrived) 1f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "simLogo",
    )
    Image(
        painterResource(carrier.logo),
        contentDescription = null,
        modifier = Modifier
            .size(SIM_LOGO_SIZE)
            .graphicsLayer {
                val grow = 0.8f + 0.2f * settle
                scaleX = grow
                scaleY = grow
                alpha = settle
            }
            // A third of the caller's circle across, so a fifth of its lift
            // and a quarter of its glow: at the avatar's 5 dp the badge's halo
            // was most of its radius and read as the outline it never had.
            .liftedShadow(elevation = 1.dp),
    )
}

private val SIM_LOGO_SIZE = 14.dp

/** Which carriers' badges have already settled in this run of the app: the
 *  swell plays the first time one is drawn, not again every time a row is
 *  composed or scrolled back into view. */
private object SimBadgesSettled {
    private val seen: MutableSet<SimCarrier> =
        java.util.Collections.synchronizedSet(java.util.EnumSet.noneOf(SimCarrier::class.java))

    fun first(carrier: SimCarrier): Boolean = seen.add(carrier)
}

/** The longest SIM name drawn whole, in characters. */
private const val SIM_NAME_MOST = 14

/**
 * The length, with the play mark that says the row plays and for how long -
 * the pause mark on the one playing; neither while selecting, where a tap
 * picks the row instead.
 */
@Composable
internal fun PlayLength(recording: Recording, state: UiState, style: TextStyle, tint: Color, mark: Color = JemRecColors.play) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        if (!state.selecting) {
            if (state.playingName == recording.name && state.playing) {
                PauseGlyph(tint = mark, size = 13.dp)
            } else {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = mark, modifier = Modifier.size(15.dp))
            }
        }
        Text(recording.durationLabel, style = style, color = tint, maxLines = 1, softWrap = false)
    }
}

/**
 * An icon button [size] across, its ripple round. The rows' Keep and Share
 * are 36dp, under Android's 48dp touch-target advice
 * (developer.android.com, "Make apps more accessible"): the user chose the
 * room for the name over the full size (2026-10-23). The player's are 40dp:
 * Material's icon button DRAWN size - its touch target is 48dp all the same
 * (minimumInteractiveComponentSize), which these, plain clickables, do not
 * keep. Until 1.2 this said 40dp was Material's size; whether to give them the
 * 48dp target, which moves the player's layout, is the user's to decide (the
 * practice audit, 2026-11-17).
 */
@Composable
private fun SmallIconButton(onClick: () -> Unit, size: Dp, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Between a row's lines. */
internal val LINES_APART = 2.dp

/** Keep and Share, in [tint] - Keep in [kept] once kept. Keep is the mark
 *  itself, filled when kept. Delete is not here: it lives in selection, a
 *  deliberate step. */
@Composable
internal fun RowActions(recording: Recording, events: RowEvents, tint: Color, kept: Color, size: Dp = 36.dp) {
    val haptics = LocalHapticFeedback.current
    Row {
        SmallIconButton({ haptics.tap(); events.toggleKept(recording) }, size) {
            Icon(
                if (recording.kept) KeepIcons.Kept else KeepIcons.NotKept,
                contentDescription = if (recording.kept) Strings.get(R.string.row_kept) else Strings.get(R.string.row_keep),
                tint = if (recording.kept) kept else tint,
                modifier = Modifier.size(20.dp),
            )
        }
        SmallIconButton({ haptics.tap(); events.share(recording) }, size) {
            Icon(Icons.Filled.Share, contentDescription = Strings.get(R.string.calls_action_share), tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * What stands at the end of the row's name while its player is open: the
 * earpiece where the phone offers one, and the way to the recording's details
 * (Details). In the corner, not in the player's bar: a third button there took
 * the Multitrack timecode's room and it came out "00:01:47 / 00:0..." (the
 * picture, 2026-01-02).
 */
@Composable
private fun cornerSlot(recording: Recording, state: UiState, events: RowEvents, tint: Color, on: Color): @Composable () -> Unit = {
    Row {
        earpieceSlot(state, events, tint, on)?.invoke()
        DetailsButton(recording, events, tint)
    }
}

/** The player's ⓘ: what is known of the recording, and the way from it to
 *  every call with the person (Details). */
@Composable
private fun DetailsButton(recording: Recording, events: RowEvents, tint: Color) {
    val haptics = LocalHapticFeedback.current
    SmallIconButton({ haptics.tap(); events.details(recording) }, 40.dp) {
        Icon(Icons.Outlined.Info, contentDescription = Strings.get(R.string.row_details), tint = tint, modifier = Modifier.size(20.dp))
    }
}

/**
 * The playing card's earpiece button, at the end of its name and details -
 * the player's own bar has no room left for it at 360dp. Offered while the
 * phone has an earpiece and no headphones are in (EarWatch).
 */
private fun earpieceSlot(state: UiState, events: RowEvents, tint: Color, on: Color): (@Composable () -> Unit)? =
    if (state.earpieceOffered) {
        { EarpieceButton(state.earpiece, events, tint, on) }
    } else {
        null
    }

/**
 * The earpiece, or back to the loudspeaker. It shows where the recording
 * plays: a loudspeaker in [tint], or an ear in [on] at the earpiece; a tap
 * moves it to the other. Raising the phone does the same by itself
 * (AtTheEar); this is for a phone without a proximity sensor, one set off by
 * a hand, or Loudspeaker in Settings' "Play recordings".
 */
@Composable
private fun EarpieceButton(earpiece: Boolean, events: RowEvents, tint: Color, on: Color) {
    val haptics = LocalHapticFeedback.current
    SmallIconButton({ haptics.tap(); events.chooseOutput(if (earpiece) Output.SPEAKER else Output.EARPIECE) }, 40.dp) {
        Icon(
            if (earpiece) EarpieceIcons.Ear else EarpieceIcons.Loudspeaker,
            contentDescription = if (earpiece) {
                Strings.get(R.string.row_on_earpiece)
            } else {
                Strings.get(R.string.row_on_speaker)
            },
            tint = if (earpiece) on else tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** [recording] is the one loaded, playing or paused - not while selecting,
 *  which stops it and has a tint of its own. */
private fun isCurrent(recording: Recording, state: UiState) = !state.selecting && state.playingName == recording.name

/** Whether [recording]'s player shows under this row: it is loaded, known
 *  long, the list is not selecting - where the row's taps pick instead -
 *  and the player opens here (LocalPlayerHere). */
@Composable
@ReadOnlyComposable
private fun playerShows(recording: Recording, state: UiState) =
    LocalPlayerHere.current && !state.selecting && state.playingName == recording.name && state.durationMs > 0

/**
 * The photo, centred beside the row's lines: three of them, or - playing -
 * the name and details, with the player under both. Centred, not at the
 * top, at the user's word: the photo is the row's, not its first line's.
 */
@Composable
internal fun RowHead(
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = 12.dp,
    apart: Dp = LINES_APART,
    lines: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        avatar()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(apart), content = lines)
    }
}


/**
 * A recording's lines in a row's head: [name] and [meta], and under them
 * [line] while the player is not open - or, open, [corner] beside them. The
 * line is under the corner, not beside it: as the corner came, the line was
 * at once that much narrower, its buttons a thumb's width to the side.
 */
@Composable
private fun Lines(
    player: PlayerOpening,
    name: @Composable () -> Unit,
    meta: @Composable () -> Unit,
    corner: @Composable () -> Unit,
    gap: Dp = 12.dp,
    line: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LINES_APART)) {
            name()
            meta()
        }
        player.Corner { Box(Modifier.padding(start = gap)) { corner() } }
    }
    player.Line(line)
}

/**
 * The third line: the row's waveform across, then [length] - and, not while
 * selecting, Keep and Share. The waveform gives way to them: it is the line
 * the room was taken from, so the name and details keep all of theirs.
 */
@Composable
private fun WaveLine(
    recording: Recording,
    state: UiState,
    events: RowEvents,
    wave: Color,
    tint: Color,
    kept: Color,
    length: @Composable () -> Unit,
) {
    // As tall selecting as not: without Keep and Share the line would be
    // shorter, and every row would shrink - the list lurching - as
    // selection starts.
    Row(
        Modifier.fillMaxWidth().heightIn(min = ThirdLineHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val levels = rememberRowLevels(recording)
        Box(Modifier.weight(1f).height(16.dp)) {
            if (levels != null) MiniWave(levels, wave, Modifier.fillMaxSize())
        }
        length()
        if (!state.selecting) RowActions(recording, events, tint, kept)
    }
}

/**
 * The waveform the player seeks with, or the plain slider until it is worked
 * out; [onDrag] has where a drag is, for the time shown with it.
 */
@Composable
private fun Seeker(
    state: UiState,
    events: RowEvents,
    dragging: Int?,
    onDrag: (Int?) -> Unit,
    played: Color,
    rest: Color,
    head: Color,
    modifier: Modifier = Modifier,
) {
    val waveform = state.waveform
    if (waveform != null) {
        WaveformScrubber(
            levels = waveform,
            positionMs = dragging ?: state.positionMs,
            durationMs = state.durationMs,
            onDrag = onDrag,
            onSeek = { events.seekTo(it) },
            modifier = modifier,
            played = played,
            rest = rest,
            head = head,
            playing = state.playing && dragging == null,
            positionNow = events::positionNow,
        )
    } else {
        // Where the drag is, read when it ends. A tap, and TalkBack's adjust,
        // call onValueChange and onValueChangeFinished in one go (material3
        // 1.4.0), before [dragging] - this composition's value - can change:
        // reading that, a tap never sought.
        val pending = remember { mutableStateOf<Int?>(null) }
        val drag by rememberUpdatedState(onDrag)
        val asked by rememberUpdatedState(events)
        // The waveform can arrive mid-drag and take the slider's place; the
        // drag then never ends here, and the row's dragging stayed set - the
        // clock frozen, the seek lost. It ends as the slider goes instead.
        DisposableEffect(Unit) {
            onDispose {
                pending.value?.let {
                    asked.seekTo(it)
                    pending.value = null
                    drag(null)
                }
            }
        }
        // What material3 1.5's deprecated value overload does inside (its
        // bytecode): a state given the value each composition, and the change
        // passed straight on - the drag comes back as [dragging]. Its value is
        // a share of the recording: with a range in milliseconds the state was
        // made again as the length changed, the session's after the list's
        // (Playback.play), and let go of a finger already on it.
        val length by rememberUpdatedState(state.durationMs)
        val slider = remember { SliderState(0f, 0, 0f..1f) }
        slider.value = if (length > 0) ((dragging ?: state.positionMs).toFloat() / length).coerceIn(0f, 1f) else 0f
        LeftToRight {
            // As tall as the waveform that takes its place: 4dp taller, it
            // moved the row's controls and every row under them as it went.
            Slider(
                state = slider,
                onValueChange = { share ->
                    val at = (share * length).roundToInt()
                    pending.value = at
                    onDrag(at)
                },
                onValueChangeFinished = {
                    pending.value?.let { events.seekTo(it) }
                    pending.value = null
                    onDrag(null)
                },
                colors = SliderDefaults.colors(thumbColor = head, activeTrackColor = played, inactiveTrackColor = rest),
                modifier = modifier.height(SeekerHeight),
            )
        }
    }
}

/**
 * Play or pause, as a key of the look's own shape at the head of the
 * player's bar - Memo's rounded square, Deck's key, Multitrack's transport
 * button. Never a circle in the photo's place, as it was: the user found it
 * out of line with the photos around it (2026-10-23). Each look gives it
 * corners that follow its card's - the card's radius less the room between
 * them - and as much room below it as beside it, at the user's word.
 * [modifier] is the key's face: its shape and ground, and whatever else the
 * look's keys have - Deck's edge and lower lip (deckKey).
 */
@Composable
private fun PlayKey(
    state: UiState,
    recording: Recording,
    events: RowEvents,
    width: Dp,
    height: Dp,
    ink: Color,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val playing = state.playing && state.playingName == recording.name
    Box(
        modifier
            .size(width, height)
            .clickable(onClickLabel = if (playing) Strings.get(R.string.row_pause) else Strings.get(R.string.calls_action_play)) { haptics.tap(); events.play(recording) }
            .semantics { contentDescription = if (playing) Strings.get(R.string.row_pause) else Strings.get(R.string.calls_action_play) },
        contentAlignment = Alignment.Center,
    ) {
        // The marks in proportion to the key, so a smaller key is not a
        // crowded one.
        if (playing) {
            PauseGlyph(tint = ink, size = height * 0.5f)
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ink, modifier = Modifier.size(height * 0.62f))
        }
    }
}

/**
 * The player's bar, under its waveform: [key] first, then [time], then
 * Keep, Share and the fold - the controls the row has, and one more.
 */
@Composable
private fun TransportBar(
    recording: Recording,
    events: RowEvents,
    tint: Color,
    kept: Color,
    key: @Composable () -> Unit,
    time: @Composable RowScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        key()
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = time)
        Row {
            RowActions(recording, events, tint, kept, size = 40.dp)
            SmallIconButton({ haptics.tap(); events.stopPlaying() }, 40.dp) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = Strings.get(R.string.row_collapse), tint = tint)
            }
        }
    }
}

// THE FRAMES: each look's, a recording's row and a call's alike - on the
// Calls tab the two kinds sit in one list, and the call rows' copies of these
// had to be kept in step by hand.

/** The photo beside a row's lines, in every look and both kinds of row. */
internal val RowPhoto = 40.dp

/** A row is at least this tall. */
private val RowHeight = 64.dp

/** A row's third line, at least: the waveform with Keep and Share, or an
 *  unrecorded call's outcome (CallRows' Outcome), so the two kinds of row
 *  are one height. */
internal val ThirdLineHeight = 36.dp

private val MemoCard = RoundedCornerShape(20.dp)

/** Memo's card, [ground] on its [edge]. Pressed, the card rises 3 dp and
 *  its shadow grows to 12 dp ([lift], 0 to 1); 2 dp and 8 dp shipped in 1.16.0
 *  and were too slight to notice on a phone (Khaled, 2026-12-07), so it is a
 *  step clearer. On a dark look that shadow is not seen, and the card's own
 *  face brightens instead - [ground] as pressedFace gives it. */
internal fun Modifier.memoCard(ground: Color, edge: Color, lift: () -> Float = { 0f }): Modifier =
    padding(horizontal = 16.dp, vertical = 4.dp)
        .rowLift(lift, MemoCard, rise = 3.dp, shadow = 12.dp)
        .fillMaxWidth().clip(MemoCard).background(ground).border(1.dp, edge, MemoCard)

/** Where the photo and lines sit in Memo's card - [bottom] more over a
 *  player - with [taps] over all of it. */
internal fun Modifier.memoHead(taps: Modifier = Modifier, bottom: Dp = 4.dp): Modifier =
    then(taps).padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = bottom)

/**
 * Deck's track, on [ground] - the playing one's tint - with [taps] inside the
 * ground and outside the padding.
 *
 * A track has no face of its own at rest, and a shadow needs a face to be cast
 * by: a transparent band lifting drew the shadow's whole rectangle through
 * itself, a grey band across the row, reaching behind the photo - what Khaled
 * saw on a press in every look (2026-12-07). So the track rises with no shadow
 * at all and lights [press] as it does: one highlight, in the band's own shape,
 * which is the whole width because the band is.
 *
 * On a dark look [press] carries Material 3's pressed state layer
 * (pressedFace): a shadow cannot be seen on black, and a graphite band alone
 * would read as a darker patch rather than a lit one (Khaled, 2026-12-07).
 */
@Composable
internal fun Modifier.deckTrack(
    taps: Modifier = Modifier,
    ground: Color = Color.Transparent,
    lift: () -> Float = { 0f },
    press: Color = Color.Transparent,
    /** How tall at least: 0 while the row's player is open, which draws the
     *  face and its height itself. */
    least: Dp = 64.dp,
    /** The face's own inset from the list's sides, made up in the padding so
     *  the photo and the buttons stay where the other tracks' are. */
    inset: Dp = 0.dp,
    bottom: Dp = 4.dp,
): Modifier {
    // Material 3's pressed layer over the face, worked out once for the
    // press and faded in below, so the lift's tick draws without recomposing
    // the row.
    val lit = pressedFace(press, 1f)
    return heightIn(min = least)
        // The band rises a little less than Memo's card: it is the whole width
        // of the list, and a card's lift across that reads as the list moving.
        .rowLift(lift, RectangleShape, rise = 2.dp, shadow = 0.dp)
        .background(ground)
        .drawBehind {
            val up = lift()
            if (up > 0f && press.alpha > 0f) {
                // The face a playing track wears, in the shape and the place it
                // wears it: inset 6dp and 4dp with 18dp corners, as DeckPlaying
                // draws it. A full-width rectangle with square corners and a
                // shadow sat on the page like a separate strip, not the row's
                // own shape (Khaled, 2026-12-07).
                val side = 6.dp.toPx()
                val top = 4.dp.toPx()
                drawRoundRect(
                    color = lit.copy(alpha = press.alpha * up),
                    topLeft = Offset(side, top),
                    size = Size(size.width - side * 2, size.height - top * 2),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                )
            }
        }
        .then(taps).padding(start = 16.dp - inset, end = 8.dp - inset, top = 8.dp, bottom = bottom)
}

/** Multitrack's lane: [ground] - the playing one's - on the line under it. */
internal fun Modifier.multitrackLane(c: MultitrackColors, ground: Color = Color.Transparent): Modifier =
    // Rounded like the clip it sits under: a straight-edged band behind a
    // rounded card read as two overlapping rectangles (Khaled, 2026-12-07).
    background(ground, RoundedCornerShape(8.dp)).lineUnder(c.lane)

/**
 * A lane's row: the photo 12dp in, then its clip; [taps] as Deck's.
 *
 * The lane itself never lifts and never casts a shadow. Only the clip on it
 * does, in its own rounded shape: a full-width band rising under an inset card
 * cast a rectangle with straight edges round a rounded shape, and that, with
 * the photo's own shadow over it, is the scattering Khaled saw on a press
 * (2026-12-07).
 */
internal fun Modifier.multitrackRow(
    c: MultitrackColors,
    ground: Color = Color.Transparent,
    taps: Modifier = Modifier,
): Modifier =
    heightIn(min = 64.dp)
        .multitrackLane(c, ground).then(taps).padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)

/** The same row with its player open, or on its way: the clip is under all of
 *  it, and [taps] are inside the clip. */
private fun Modifier.multitrackOpenRow(taps: Modifier, least: Dp, top: Dp, bottom: Dp): Modifier =
    heightIn(min = least).padding(start = 12.dp, end = 8.dp, top = top).then(taps).padding(bottom = bottom)

/** Inside a lane's clip, the name, details and third line, 9dp in. */
internal val MultitrackClipPadding = PaddingValues(start = 9.dp, end = 2.dp, top = 5.dp, bottom = 1.dp)

// MEMO: a card per recording; playing, the card holds the player.

@Composable
private fun MemoRow(recording: Recording, day: Day, state: UiState, events: RowEvents) {
    val c = memoColors()
    val scheme = MaterialTheme.colorScheme
    val lit = playingShare(isCurrent(recording, state))
    val player = rememberPlayerOpening(playerShows(recording, state), state, events)
    val press = rememberRowPress()
    Column(
        Modifier.memoCard(
            ground = pressedFace(mixed(c.card, c.cardPlaying, lit), press.lift),
            edge = mixed(c.cardEdge, c.cardPlayingEdge, lit),
            lift = { press.lift },
        ),
    ) {
        RowHead(
            modifier = Modifier.memoHead(taps = Modifier.rowTaps(recording, state, events, press.source), bottom = player.between(4.dp, 6.dp)),
            avatar = { RowAvatar(recording, state, events) },
            // The player's opening draws the gap between the lines itself.
            apart = 0.dp,
        ) {
            Lines(
                player,
                name = { RowName(recording, MaterialTheme.typography.bodyLarge, events) },
                meta = { RowMeta(recording, day, MaterialTheme.typography.bodySmall, scheme.onSurfaceVariant) },
                corner = cornerSlot(recording, state, events, tint = scheme.secondary, on = scheme.primary),
            ) {
                WaveLine(recording, state, events, c.strip, tint = scheme.secondary, kept = scheme.primary) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(c.lengthPill)
                            .padding(start = 7.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                    ) {
                        PlayLength(
                            recording,
                            state,
                            MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            tint = c.lengthInk,
                            mark = c.lengthInk,
                        )
                    }
                }
            }
        }
        player.Player {
            val (state, events) = player.state to player.events
            var dragging by remember { mutableStateOf<Int?>(null) }
            // The key 48x36 (it was 56x40, large beside the photo on the
            // Honor), 12dp from the card's edge below as beside it - the bar
            // is 40dp tall, the key 36 - and its corners the card's, less
            // that 12dp, so they curve round with the card's.
            Column(Modifier.padding(start = 12.dp, end = 6.dp, bottom = 10.dp)) {
                Seeker(
                    state, events, dragging, { dragging = it },
                    played = scheme.primary, rest = scheme.secondaryContainer, head = scheme.primary,
                    modifier = Modifier.fillMaxWidth().padding(end = 6.dp),
                )
                TransportBar(
                    recording, events, tint = scheme.secondary, kept = scheme.primary,
                    key = {
                        PlayKey(
                            state, recording, events, 48.dp, 36.dp,
                            ink = scheme.onPrimary,
                            modifier = Modifier.clip(RoundedCornerShape(20.dp - 12.dp)).background(scheme.primary),
                        )
                    },
                ) {
                    Text(
                        clock(dragging ?: state.positionMs) + " / " + clock(state.durationMs),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// DECK: a recorder's track; playing, one aluminium card with the LCD.

@Composable
private fun DeckRow(recording: Recording, day: Day, state: UiState, events: RowEvents) {
    val c = deckColors()
    val scheme = MaterialTheme.colorScheme
    val current = isCurrent(recording, state)
    val player = rememberPlayerOpening(playerShows(recording, state), state, events)
    val open = player.share
    val mono = deckMono
    val press = rememberRowPress()
    // Open, the face is inset by 6dp; the paddings inside make up the rest, so
    // the photo and the buttons sit where the other tracks' do, 16dp in and
    // 8dp from the end. (The edge is drawn over the padding, not beside it.)
    val inset = player.between(0.dp, 6.dp)
    val shape = RoundedCornerShape(18.dp * open)
    val ground = mixed(mixed(Color.Transparent, c.rowPlaying, playingShare(current)), c.face, open)
    Column(
        Modifier
            .padding(horizontal = inset, vertical = player.between(0.dp, 4.dp))
            .fillMaxWidth()
            .then(
                if (open > 0f) {
                    Modifier.clip(shape).background(ground).border(1.dp, mixed(Color.Transparent, c.faceEdge, open), shape)
                } else {
                    Modifier.background(ground)
                },
            ),
    ) {
        RowHead(
            modifier = Modifier.deckTrack(
                taps = Modifier.rowTaps(recording, state, events, press.source, ripple = false),
                lift = { press.lift },
                press = c.rowPlaying,
                least = player.between(RowHeight, 0.dp),
                inset = inset,
                bottom = player.between(4.dp, 6.dp),
            ),
            avatar = { RowAvatar(recording, state, events) },
            apart = 0.dp,
        ) {
            Lines(
                player,
                name = { RowName(recording, MaterialTheme.typography.bodyLarge, events) },
                meta = { RowMeta(recording, day, mono, mixed(scheme.onSurfaceVariant, c.label, open)) },
                corner = cornerSlot(recording, state, events, tint = scheme.secondary, on = scheme.onSurface),
            ) {
                WaveLine(
                    recording, state, events,
                    wave = if (current) c.wavePlaying else c.wave,
                    tint = scheme.secondary, kept = scheme.onSurface,
                ) {
                    PlayLength(recording, state, mono.copy(fontSize = 14.sp), tint = scheme.onSurface)
                }
            }
        }
        player.Player { DeckPlayer(recording, player.state, player.events, c, inset) }
    }
}

/**
 * A time in the LCD's dots, its colon two plain squares: Doto's own colon is
 * a pair of dotted marks that read as a dagger (the user, on the canvas,
 * 2026-10-23). Heard as the time it shows.
 */
@Composable
private fun DeckClock(ms: Int, style: TextStyle, ink: Color, modifier: Modifier = Modifier, sign: String = "") {
    val words = clock(ms)
    val minutes = words.substringBefore(':')
    val seconds = words.substringAfter(':')
    val dot = with(LocalDensity.current) { (style.fontSize * 0.18f).toDp() }
    Row(
        modifier.clearAndSetSemantics { contentDescription = sign + words },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(sign + minutes, style = style, maxLines = 1, softWrap = false)
        Column(
            Modifier.padding(horizontal = dot),
            verticalArrangement = Arrangement.spacedBy(dot * 1.6f),
        ) {
            repeat(2) { Box(Modifier.size(dot).background(ink)) }
        }
        Text(seconds, style = style, maxLines = 1, softWrap = false)
    }
}

/**
 * The track that is playing, as one piece of the recorder: its line - the
 * photo where the other tracks have theirs, the name - then the LCD across
 * the whole card, with where it is, what is left and the waveform to seek
 * in, and under it the keys: play and pause, Keep, Share and the fold. The
 * row's own small waveform and length are not drawn twice.
 */
@Composable
private fun DeckPlayer(recording: Recording, state: UiState, events: RowEvents, c: DeckColors, inset: Dp) {
    val scheme = MaterialTheme.colorScheme
    var dragging by remember { mutableStateOf<Int?>(null) }
    val position = dragging ?: state.positionMs
    val glow = deckGlow(c)
    val lcdText = TextStyle(fontFamily = LookFonts.lcd, fontWeight = FontWeight.Black, fontSize = 17.sp, color = c.ink, shadow = glow)
    val lcdShape = RoundedCornerShape(10.dp)
    // The face and the head above are the row's own now (DeckRow): what is
    // left is the LCD across the card and the keys under it.
    Column {
        Column(
            Modifier
                .padding(horizontal = 16.dp - inset)
                .fillMaxWidth()
                .clip(lcdShape)
                .background(c.lcd)
                .border(3.dp, c.bezel, lcdShape)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            // Where it is and what is left, as a recorder's counter does.
            Row(Modifier.fillMaxWidth()) {
                DeckClock(position, lcdText, c.ink, Modifier.weight(1f))
                DeckClock((state.durationMs - position).coerceAtLeast(0), lcdText, c.ink, sign = "-")
            }
            Seeker(
                state, events, dragging, { dragging = it },
                played = c.ink, rest = c.ink.copy(alpha = 0.28f), head = c.ink,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        // 10dp under the key to the face's edge, as beside it; the key's
        // corners are the face's less that 10dp.
        Box(Modifier.padding(start = 16.dp - inset, end = 8.dp - inset, top = 6.dp, bottom = 8.dp)) {
            TransportBar(
                // The rows' Keep and Share grey, not the face's darker icon
                // grey: the same buttons, one grey.
                recording, events, tint = scheme.secondary, kept = scheme.onSurface,
                key = {
                    PlayKey(
                        state, recording, events, 52.dp, 36.dp,
                        ink = c.keyMark,
                        modifier = Modifier.deckKey(c, on = true, RoundedCornerShape(18.dp - 10.dp)),
                    )
                },
            ) {}
        }
    }
}

// MULTITRACK: an editor's lane - a clip in the caller's colour - and,
// playing, the clip opened up across the lane with its transport.

/** A caller's colour: theirs, so a caller's clips are one colour all down
 *  the list; a bare number's is the neutral one. */
@Composable
@ReadOnlyComposable
internal fun hueOf(recording: Recording, c: MultitrackColors): Color = hueFor(recording.caller, c)

/** The colour for [caller], a name or a number: the one CallerColours gave
 *  the name, so the Calls tab's rows wear the same colour as the caller's
 *  recordings - or, not given one yet, the name's hash's. */
@Composable
@ReadOnlyComposable
internal fun hueFor(caller: String?, c: MultitrackColors): Color {
    val name = caller?.takeIf { CallerColours.named(it) } ?: return c.unknown
    val index = LocalCallerColours.current[CallerColours.keyOf(name)] ?: CallerColours.legacyIndex(name, c.hues.size)
    return c.hues[index % c.hues.size]
}

/** Deck's small engraved words: a row's details, the Calls tab's. */
internal val deckMono = TextStyle(fontFamily = LookFonts.engraved, fontSize = 13.sp)

/** Deck's LCD glow in dark - its segments lit, a negative LCD's - or none
 *  in light: the header's, the player's, Settings' bar and marks. */
internal fun deckGlow(c: DeckColors, ink: Color = c.ink, blur: Float = 14f): Shadow? =
    if (c.glow) Shadow(ink.copy(alpha = 0.55f), blurRadius = blur) else null

internal val multitrackName =
    TextStyle(fontFamily = LookFonts.grotesk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)

internal val multitrackMono = TextStyle(fontFamily = LookFonts.mono, fontSize = 11.sp, letterSpacing = 0.04.em)

@Composable
private fun MultitrackRow(recording: Recording, day: Day, state: UiState, events: RowEvents) {
    val c = multitrackColors()
    val hue = hueOf(recording, c)
    val player = rememberPlayerOpening(playerShows(recording, state), state, events)
    val open = player.share
    val press = rememberRowPress()
    // The lines' place in the clip, none of it once the clip is round the
    // whole row.
    val inside = with(MultitrackClipPadding) {
        PaddingValues(
            start = player.between(calculateStartPadding(LayoutDirection.Ltr), 0.dp),
            end = player.between(calculateEndPadding(LayoutDirection.Ltr), 0.dp),
            top = player.between(calculateTopPadding(), 0.dp),
            bottom = player.between(calculateBottomPadding(), 0.dp),
        )
    }
    val shape = RoundedCornerShape(8.dp)
    val clip = Modifier.clip(shape).background(hue.copy(alpha = c.tint))
    val ground = mixed(mixed(Color.Transparent, c.lanePlaying, playingShare(isCurrent(recording, state))), c.lanePlaying, open)
    Box(Modifier.fillMaxWidth().multitrackLane(c, ground)) {
        // The clip on its way across the lane: under the row, which stays
        // where it is, from beside the photo to 4dp from the lane's sides.
        val from = player.between(12.dp + RowPhoto + PHOTO_TO_CLIP, 4.dp)
        val to = player.between(8.dp, 4.dp)
        if (open > 0f) {
            // No stroke: a 1 dp line in the caller's colour read as an
            // outline on a card, and an outline is the one thing he asked not
            // to have. The same soft shadow the clip wears shut does the
            // separating (Khaled, 2026-12-07).
            Box(
                Modifier.matchParentSize()
                    .padding(start = from, end = to, top = 6.dp, bottom = 6.dp)
                    .shadow(3.dp, shape, ambientColor = mixed(Color.Transparent, LiftShadow, open), spotColor = mixed(Color.Transparent, LiftShadow, open))
                    .then(clip),
            )
        }
        Column {
            val taps = Modifier.rowTaps(recording, state, events, press.source)
            RowHead(
                modifier = if (open > 0f) {
                    Modifier.multitrackOpenRow(
                        taps,
                        least = player.between(RowHeight, 0.dp),
                        top = player.between(6.dp, 12.dp),
                        bottom = player.between(6.dp, 0.dp),
                    )
                } else {
                    Modifier.multitrackRow(c, taps = taps)
                },
                avatar = {
                    // No ring round the photo: a hairline there read as a
                    // stroke as well (Khaled, 2026-12-07). The disc is filled
                    // in the caller's colour, which places it without an
                    // outline - and it casts no shadow of its own: on a lane
                    // the clip is the one thing that does (Khaled,
                    // 2026-12-07).
                    RowAvatar(
                        recording, state, events,
                        container = mixed(hue.copy(alpha = c.tint), c.panel, open),
                        content = hue, edge = null, lifted = false,
                    )
                },
                gap = PHOTO_TO_CLIP,
            ) {
                // The clip: every one the lane's whole width.
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(if (open > 0f) Modifier else Modifier.rowLift({ press.lift }, shape, rise = 2.dp, shadow = 8.dp, rest = 1.5.dp))
                        .then(if (open > 0f) Modifier else clip)
                        // On a dark look the shadow is not seen, so Material
                        // 3's pressed state layer goes over the clip's own
                        // tint instead, inside the clip's own rounded shape
                        // (pressedLayer).
                        .pressedLayer(press.lift)
                        .padding(inside),
                ) {
                    Lines(
                        player,
                        name = { RowName(recording, multitrackName.copy(color = c.text), events) },
                        meta = { RowMeta(recording, day, multitrackMono, c.muted) },
                        corner = cornerSlot(recording, state, events, tint = c.control, on = MaterialTheme.colorScheme.primary),
                        gap = PHOTO_TO_CLIP,
                    ) {
                        WaveLine(
                            recording, state, events,
                            wave = hue.copy(alpha = 0.85f),
                            tint = c.control, kept = MaterialTheme.colorScheme.primary,
                        ) {
                            PlayLength(recording, state, multitrackMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), tint = hue, mark = hue)
                        }
                    }
                }
            }
            // Only as far as the clip has come, and the clip's own distance
            // from the lane's foot under it: the key and the waveform stood
            // out over the clip's edges on the way.
            player.Player { MultitrackPlayer(recording, player.state, player.events, c, hue, Modifier.within(from, to)) }
            Spacer(Modifier.height(player.between(0.dp, 6.dp)))
        }
    }
}

/** Drawn only from [start] to [end] in from its sides, in the language's order. */
private fun Modifier.within(start: Dp, end: Dp): Modifier = drawWithContent {
    val (left, right) = if (layoutDirection == LayoutDirection.Ltr) start to end else end to start
    clipRect(left = left.toPx(), right = size.width - right.toPx()) { this@drawWithContent.drawContent() }
}

/** Between a lane's photo and its clip. */
private val PHOTO_TO_CLIP = 10.dp

/** Hours, minutes and seconds, as an editor's timecode: 00:01:43 - the
 *  app's own format (hoursMinutesSeconds), which is written out rather than
 *  formatted because the player asks for it every frame it is open. */
private fun timecode(ms: Int): String = hoursMinutesSeconds((ms / 1000).toLong())

/**
 * The lane that is playing: its clip opened up across the lane, holding
 * the photo and the name, the waveform to seek in, and the transport - the
 * play key, the timecode, Keep, Share and the fold. The clip starts 4dp in
 * and its padding makes up the rest, so the photo inside it sits where the
 * other lanes' do, 12dp in - in whole pixels (3 and 9 rounded a pixel
 * apart at 1.5x).
 */
@Composable
private fun MultitrackPlayer(
    recording: Recording,
    state: UiState,
    events: RowEvents,
    c: MultitrackColors,
    hue: Color,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf<Int?>(null) }
    // The clip and the head above are the row's own now (MultitrackRow):
    // what is left is what the open clip holds, under the name.
    Column(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 6.dp)) {
        Seeker(
            state, events, dragging, { dragging = it },
            played = hue, rest = hue.copy(alpha = 0.3f), head = c.text,
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp),
        )
        TransportBar(
            recording, events, tint = c.control, kept = MaterialTheme.colorScheme.primary,
            // The clip's 8dp corners less the 8dp to its edge would leave
            // none, and a square key looked wrong (the user, 2026-10-23):
            // 4dp, never square.
            key = {
                PlayKey(
                    state, recording, events, 44.dp, 32.dp,
                    ink = c.keyInk,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(c.key),
                )
            },
        ) {
            Text(
                timecode(dragging ?: state.positionMs) + " / " + timecode(state.durationMs),
                fontFamily = LookFonts.mono,
                fontSize = 12.sp,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
