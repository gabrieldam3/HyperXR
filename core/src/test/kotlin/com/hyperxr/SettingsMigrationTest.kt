package com.hyperxr

import com.hyperxr.settings.ControllerSettings
import com.hyperxr.settings.HandVisual
import com.hyperxr.settings.HyperSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsMigrationTest {
    @Test fun olderSettingsLoseTheAutomaticClickAndTheSkeleton() {
        val old = HyperSettings(version = 2, controllers = ControllerSettings(dwellClick = true))
        val m = HyperSettings.migrate(old)
        assertFalse(m.controllers.dwellClick)
        assertEquals(HyperSettings.CURRENT_VERSION, m.version)
        val v1 = HyperSettings.migrate(HyperSettings(version = 1).let { it.copy(handTracking = it.handTracking.copy(handVisual = HandVisual.SKELETON)) })
        assertEquals(HandVisual.AURA, v1.handTracking.handVisual)
    }

    @Test fun olderSettingsGetRealSizeAnd3D() {
        val old = HyperSettings(version = 5).let { it.copy(graphics = it.graphics.copy(stereoInMixedReality = false, passthroughFill = false, ipdMm = 61f, viewerId = "shinecon-g10")) }
        val g = HyperSettings.migrate(old).graphics
        assertTrue(g.stereoInMixedReality && g.trueScale && g.wideCamera && g.passthroughFill)
        assertEquals("the headset stays the chosen one", "shinecon-g10", g.viewerId)
        assertEquals(61f, g.ipdMm, 0f)
    }

    @Test fun aChoiceMadeOnTheCurrentVersionIsKept() {
        val now = HyperSettings(controllers = ControllerSettings(dwellClick = true))
        assertTrue(HyperSettings.migrate(now).controllers.dwellClick)
        assertFalse(HyperSettings().controllers.dwellClick)
    }
}
