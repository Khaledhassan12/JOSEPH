package com.khaledhassan.joseph.capture

/**
 * WHAT THE PERMISSION GUIDE DOES NEXT, AS A VALUE.
 *
 * The card over Android's screen (PermissionGuide, PermissionGuideWindow) has
 * to know three things it can see without a new permission: whether Android
 * lists Joseph's accessibility service, whether Joseph's own window came back
 * to the front, and whether a call is up. This class turns those into moves;
 * it holds no Android, reads nothing and draws nothing, so a test walks every
 * way through the guide on a desk.
 *
 * The shape it enforces:
 * - one ask, and at most one calm re-show ([MOST_SHOWS]) - never a loop;
 * - the card's own close ends it for good, with the service left as it was;
 * - the overlay page comes first, because until "Display over other apps" is
 *   allowed the card cannot draw at all;
 * - nothing is ever written to Android: [Move.OPEN_LIST] opens Android's own
 *   screen and the user decides there (AccessibilityKeepAlive).
 */
internal class GuideFlow {

    /** What the caller does with the card or with Android. */
    enum class Move {
        /** Android's page for "Display over other apps", which the card needs
         *  before it can be seen. */
        OPEN_OVERLAY_PAGE,

        /** Android's own accessibility list, where only the user can turn the
         *  service on. */
        OPEN_LIST,

        SHOW_CARD,
        HIDE_CARD,
    }

    /** Where the ask stands. [DONE] and [IDLE] both mean no card is coming. */
    enum class Stage { IDLE, WAITING_FOR_OVERLAY, ASKING, DONE }

    var stage: Stage = Stage.IDLE
        private set

    /** How many times the card has been put up for this ask: the first, and
     *  at most one calm re-show. */
    var shows: Int = 0
        private set

    /** The card is up. */
    var up: Boolean = false
        private set

    /** Android now lists Joseph's service: the card is showing it come on and
     *  will close itself. */
    var celebrating: Boolean = false
        private set

    /**
     * The row or the card's switch was tapped. [on] is Android's answer about
     * the service, [canDraw] whether Joseph may draw over other apps.
     */
    fun tapped(on: Boolean, canDraw: Boolean): List<Move> {
        // A new ask: the two showings are per ask, so a tap weeks later is
        // not spent on what an earlier ask already used.
        if (stage == Stage.IDLE || stage == Stage.DONE) {
            shows = 0
            celebrating = false
        }
        // Already on: nothing to guide. The row opens Android's screen, so it
        // can be turned off there.
        if (on || celebrating) return emptyList()
        // The card is up and he tapped the row again: take him back to the
        // list, and do not spend the one re-show on it.
        if (stage == Stage.ASKING && up) return listOf(Move.OPEN_LIST)
        if (!canDraw) {
            stage = Stage.WAITING_FOR_OVERLAY
            return listOf(Move.OPEN_OVERLAY_PAGE)
        }
        return show(openList = true)
    }

    /**
     * Joseph's own window is in front again. [on] and [canDraw] as above.
     *
     * Coming back from the overlay page with it allowed is the card's start;
     * coming back without it is a no and is not asked again. Coming back while
     * asking puts the card up once more if it is not up already.
     */
    fun back(on: Boolean, canDraw: Boolean): List<Move> = when (stage) {
        Stage.IDLE, Stage.DONE -> emptyList()
        Stage.WAITING_FOR_OVERLAY -> if (canDraw) show(openList = false) else end()
        Stage.ASKING -> if (on || up) emptyList() else show(openList = false)
    }

    /**
     * A tick of the card's watch: Android's answer about the service, and
     * whether a call is up. A call takes the card away, and the card comes
     * back once when the call is over - if there is a showing left.
     */
    fun tick(on: Boolean, callUp: Boolean): List<Move> {
        if (stage != Stage.ASKING) return emptyList()
        if (on) {
            // Seen on with the card down (a call took it, or Android hid it):
            // nothing to celebrate on screen, and the row says on.
            if (!up) {
                stage = Stage.DONE
                return emptyList()
            }
            celebrating = true
            return emptyList()
        }
        if (celebrating) return emptyList()
        if (callUp && up) {
            up = false
            return listOf(Move.HIDE_CARD)
        }
        if (!callUp && !up) return show(openList = false)
        return emptyList()
    }

    /** The card's own close: it ends the ask, and leaves the service alone. */
    fun closed(): List<Move> {
        up = false
        celebrating = false
        stage = Stage.IDLE
        return listOf(Move.HIDE_CARD)
    }

    /** The card has shown the service on and its beat is over. */
    fun finished(): List<Move> {
        up = false
        celebrating = false
        stage = Stage.DONE
        return listOf(Move.HIDE_CARD)
    }

    private fun show(openList: Boolean): List<Move> {
        if (shows >= MOST_SHOWS) return end()
        stage = Stage.ASKING
        shows++
        up = true
        return if (openList) listOf(Move.SHOW_CARD, Move.OPEN_LIST) else listOf(Move.SHOW_CARD)
    }

    private fun end(): List<Move> {
        stage = Stage.IDLE
        return emptyList()
    }

    internal companion object {
        /** The first card and one calm re-show. Never a third. */
        const val MOST_SHOWS = 2
    }
}
