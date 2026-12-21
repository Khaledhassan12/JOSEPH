package com.khaledhassan.joseph.capture

import com.khaledhassan.joseph.capture.GuideFlow.Move
import com.khaledhassan.joseph.capture.GuideFlow.Stage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every way through the permission guide, on a desk: the overlay page first,
 * the card over Android's list, a call taking it away and giving it back once,
 * the service coming on and the card closing itself, and the close that ends
 * it for good. No phone, no Android: GuideFlow holds none.
 */
class GuideFlowTest {

    private val flow = GuideFlow()

    @Test fun aServiceAlreadyOnIsNotGuided() {
        assertEquals(emptyList<Move>(), flow.tapped(on = true, canDraw = true))
        assertEquals(Stage.IDLE, flow.stage)
        assertEquals(0, flow.shows)
        assertFalse(flow.up)
    }

    @Test fun theOverlayPageComesFirstBecauseTheCardCannotDraw() {
        assertEquals(listOf(Move.OPEN_OVERLAY_PAGE), flow.tapped(on = false, canDraw = false))
        assertEquals(Stage.WAITING_FOR_OVERLAY, flow.stage)
        assertFalse("no card yet: it could not be seen", flow.up)
        assertEquals(0, flow.shows)
    }

    @Test fun comingBackWithTheOverlayAllowedStartsTheCard() {
        flow.tapped(on = false, canDraw = false)
        assertEquals(listOf(Move.SHOW_CARD), flow.back(on = false, canDraw = true))
        assertEquals(Stage.ASKING, flow.stage)
        assertTrue(flow.up)
        assertEquals(1, flow.shows)
    }

    @Test fun comingBackWithoutTheOverlayIsANoAndIsNotAskedAgain() {
        flow.tapped(on = false, canDraw = false)
        assertEquals(emptyList<Move>(), flow.back(on = false, canDraw = false))
        assertEquals(Stage.IDLE, flow.stage)
        assertEquals(emptyList<Move>(), flow.tick(on = false, callUp = false))
    }

    @Test fun theTapWithTheOverlayAllowedShowsTheCardAndOpensAndroidsList() {
        assertEquals(listOf(Move.SHOW_CARD, Move.OPEN_LIST), flow.tapped(on = false, canDraw = true))
        assertTrue(flow.up)
        assertEquals(1, flow.shows)
    }

    @Test fun tappingTheRowWithTheCardUpOnlyReopensTheList() {
        flow.tapped(on = false, canDraw = true)
        assertEquals(listOf(Move.OPEN_LIST), flow.tapped(on = false, canDraw = true))
        assertEquals("the one re-show is not spent on it", 1, flow.shows)
    }

    @Test fun aCallTakesTheCardAwayAndItComesBackOnce() {
        flow.tapped(on = false, canDraw = true)
        assertEquals(listOf(Move.HIDE_CARD), flow.tick(on = false, callUp = true))
        assertFalse(flow.up)
        assertEquals("nothing while the call is up", emptyList<Move>(), flow.tick(on = false, callUp = true))
        assertEquals(listOf(Move.SHOW_CARD), flow.tick(on = false, callUp = false))
        assertEquals(2, flow.shows)
        // A second call: the card goes, and there is no third showing.
        assertEquals(listOf(Move.HIDE_CARD), flow.tick(on = false, callUp = true))
        assertEquals(emptyList<Move>(), flow.tick(on = false, callUp = false))
        assertEquals(Stage.IDLE, flow.stage)
    }

    @Test fun theServiceComingOnIsCelebratedAndTheCardClosesItself() {
        flow.tapped(on = false, canDraw = true)
        assertEquals("the card animates itself", emptyList<Move>(), flow.tick(on = true, callUp = false))
        assertTrue(flow.celebrating)
        assertEquals(listOf(Move.HIDE_CARD), flow.finished())
        assertEquals(Stage.DONE, flow.stage)
        assertFalse(flow.celebrating)
        assertFalse(flow.up)
        assertEquals(emptyList<Move>(), flow.tick(on = true, callUp = false))
    }

    @Test fun theServiceComingOnWithTheCardDownJustEnds() {
        flow.tapped(on = false, canDraw = true)
        flow.tick(on = false, callUp = true)
        assertEquals("nothing to celebrate on screen", emptyList<Move>(), flow.tick(on = true, callUp = false))
        assertEquals(Stage.DONE, flow.stage)
        assertFalse(flow.up)
    }

    @Test fun theCloseEndsItAndItIsNotShownAgain() {
        flow.tapped(on = false, canDraw = true)
        assertEquals(listOf(Move.HIDE_CARD), flow.closed())
        assertEquals(Stage.IDLE, flow.stage)
        assertEquals(emptyList<Move>(), flow.tick(on = false, callUp = false))
        assertEquals(emptyList<Move>(), flow.back(on = false, canDraw = true))
        assertEquals("and the service is left as it was", 1, flow.shows)
    }

    @Test fun aNewAskAfterTheCloseShowsTheCardAgain() {
        flow.tapped(on = false, canDraw = true)
        flow.closed()
        // The row is tapped again: a new ask, with its own two showings.
        assertEquals(listOf(Move.SHOW_CARD, Move.OPEN_LIST), flow.tapped(on = false, canDraw = true))
        assertEquals(1, flow.shows)
        assertEquals(Stage.ASKING, flow.stage)
    }

    @Test fun withinOneAskNothingIsShownAThirdTime() {
        flow.tapped(on = false, canDraw = true)
        flow.tick(on = false, callUp = true)
        flow.tick(on = false, callUp = false)
        assertEquals(GuideFlow.MOST_SHOWS, flow.shows)
        // A second call: the card goes, and there is no third showing.
        assertEquals(listOf(Move.HIDE_CARD), flow.tick(on = false, callUp = true))
        assertEquals(emptyList<Move>(), flow.tick(on = false, callUp = false))
        assertEquals(Stage.IDLE, flow.stage)
        assertEquals(GuideFlow.MOST_SHOWS, flow.shows)
    }
}
