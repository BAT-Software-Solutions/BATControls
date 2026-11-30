package com.bat.controls

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun isNewerVersion_comparesSemverTags() {
        assertTrue(AppUpdater.isNewerVersion("v1.0.1", "1.0"))
        assertTrue(AppUpdater.isNewerVersion("v1.1.0", "1.0.5"))
        assertTrue(AppUpdater.isNewerVersion("2.0", "1.9.9"))
        assertFalse(AppUpdater.isNewerVersion("v1.0", "1.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0"))
        assertFalse(AppUpdater.isNewerVersion("v0.9.9", "1.0"))
        assertTrue(AppUpdater.isNewerVersion("v1.0.1-beta.1", "1.0.0"))
    }
}
