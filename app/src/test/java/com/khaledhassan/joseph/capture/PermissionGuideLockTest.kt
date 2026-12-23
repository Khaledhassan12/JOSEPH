package com.khaledhassan.joseph.capture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The card is never drawn over a lock: not the phone's own, and not Joseph's.
 *
 * Both were seen on 2026-12-23: the guide card on top of "Joseph is locked",
 * which the app lock is supposed to cover - the gate covers what Joseph draws
 * in its own window, and the card is a window of its own, so the gate is asked
 * here too. The card still belongs over Android's accessibility list, where
 * Joseph is behind and the list is the whole point (PermissionGuide.mayShow).
 */
class PermissionGuideLockTest {

    @Test fun thePhonesOwnLockIsNeverCovered() {
        assertFalse(
            "the phone is locked: no card, whoever is in front",
            PermissionGuide.mayShow(phoneLocked = true, josephInFront = true, josephLocked = false),
        )
        assertFalse(
            PermissionGuide.mayShow(phoneLocked = true, josephInFront = false, josephLocked = true),
        )
    }

    @Test fun josephsOwnLockScreenIsNeverCovered() {
        assertFalse(
            "Joseph in front and locked: the gate covers the card too",
            PermissionGuide.mayShow(phoneLocked = false, josephInFront = true, josephLocked = true),
        )
    }

    @Test fun theCardIsStillDrawnOverAndroidsList() {
        assertTrue(
            "Joseph behind, over Android's list: the card is the point",
            PermissionGuide.mayShow(phoneLocked = false, josephInFront = false, josephLocked = true),
        )
        assertTrue(
            "Joseph in front, unlocked, asking: the card is up",
            PermissionGuide.mayShow(phoneLocked = false, josephInFront = true, josephLocked = false),
        )
    }
}
