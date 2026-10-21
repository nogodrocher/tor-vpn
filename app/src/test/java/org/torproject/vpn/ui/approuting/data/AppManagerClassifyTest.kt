package org.torproject.vpn.ui.approuting.data

import org.junit.Assert.assertEquals
import org.junit.Test
import org.torproject.vpn.database.app.Category

class AppManagerClassifyTest {

    private fun classify(
        isTorPoweredApp: Boolean = false,
        isBrowser: Boolean = false,
        hasLauncherActivity: Boolean? = true,
        isSystemApp: Boolean = false
    ) = AppManager.classify(isTorPoweredApp, isBrowser, hasLauncherActivity, isSystemApp)

    @Test
    fun torPoweredAppWinsOverEverything() {
        assertEquals(
            Category.TOR,
            classify(
                isTorPoweredApp = true,
                isBrowser = true,
                hasLauncherActivity = false,
                isSystemApp = true
            )
        )
    }

    @Test
    fun browserWinsOverLauncherAndSystemFlags() {
        assertEquals(Category.BROWSER, classify(isBrowser = true, isSystemApp = true))
        assertEquals(Category.BROWSER, classify(isBrowser = true, hasLauncherActivity = false))
    }

    @Test
    fun userInstalledAppWithLauncherIsOther() {
        assertEquals(Category.OTHER, classify(hasLauncherActivity = true, isSystemApp = false))
    }

    @Test
    fun preloadedAppWithLauncherIsOther() {
        assertEquals(Category.OTHER, classify(hasLauncherActivity = true, isSystemApp = true))
    }

    @Test
    fun nonSystemAppWithoutLauncherIsSystem() {
        assertEquals(Category.SYSTEM, classify(hasLauncherActivity = false, isSystemApp = false))
    }

    @Test
    fun systemAppWithoutLauncherIsSystem() {
        assertEquals(Category.SYSTEM, classify(hasLauncherActivity = false, isSystemApp = true))
    }

    @Test
    fun unknownLauncherStateFallsBackToSystemFlag() {
        assertEquals(Category.SYSTEM, classify(hasLauncherActivity = null, isSystemApp = true))
        assertEquals(Category.OTHER, classify(hasLauncherActivity = null, isSystemApp = false))
    }
}
