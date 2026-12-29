package com.hyperxr

import com.hyperxr.handtracking.HandJoint
import com.hyperxr.math.Quat
import com.hyperxr.rendering.LensView
import com.hyperxr.rendering.ParallaxField
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParallaxFieldTest {
    /** An open hand, fingers up, centred on ([cx], [cy]) and [z] metres away. */
    private fun hand(cx: Float, cy: Float, z: Float): FloatArray {
        val j = FloatArray(HandJoint.COUNT * 2)
        fun put(i: Int, x: Float, y: Float) { j[i * 2] = cx + x / z; j[i * 2 + 1] = cy + y / z }
        put(0, 0f, -0.05f)
        for (n in 1..4) put(n, -0.02f - 0.012f * n, -0.04f + 0.02f * n)
        for (f in 1..4) for (n in 0..3) put(1 + f * 4 + n, -0.05f + 0.022f * f, 0.04f + 0.024f * n)
        return j
    }

    @Test fun nearThingsMoveMoreBetweenTheEyes() {
        val f = ParallaxField().apply { room(Quat()) }
        val wall = f.cameraTangent(0f, 0f, 0.0315f)
        assertEquals(0.0315f / 2.4f, wall, 0.002f)
        f.hand(hand(0f, 0f, 0.45f), 1f / 0.45f, 1f)
        val palm = f.cameraTangent(-0.0315f / 0.45f, 0f, 0.0315f)
        assertEquals("the hand's own distance decides its shift", 0f, palm, 0.01f)
    }

    @Test fun bothEyesMeetOnTheHand() {
        val f = ParallaxField().apply { room(Quat()); hand(hand(0.2f, -0.1f, 0.4f), 2.5f, 1f) }
        val inHand = f.at(0.2f, -0.1f)
        assertEquals(2.5f, inHand, 0.12f)
        val left = f.cameraTangent(0.2f + 0.0315f * inHand, -0.1f, -0.0315f)
        val right = f.cameraTangent(0.2f - 0.0315f * inHand, -0.1f, 0.0315f)
        assertEquals(left, right, 0.02f)
    }

    @Test fun theStepsSettleEverywhereAroundTheHand() {
        val f = ParallaxField().apply { room(Quat()); hand(hand(0f, 0f, 0.35f), 1f / 0.35f, 1f) }
        for (e in floatArrayOf(-0.0325f, 0.0325f)) for (n in -60..60) {
            val x = n / 60f
            val c = f.cameraTangent(x, 0f, e)
            assertTrue("x=$x", abs(x + e * f.at(c, 0f) - c) < 0.02f)
        }
    }

    @Test fun theFloorIsNearerThanTheWallAndFollowsTheHead() {
        val f = ParallaxField().apply { room(Quat()) }
        assertTrue(f.at(0f, -0.9f) > f.at(0f, 0f) * 1.5f)
        // looking down 45 degrees the floor fills the middle
        f.room(Quat.fromAxisAngle(1f, 0f, 0f, -0.785f))
        assertTrue(f.at(0f, 0f) > 0.55f)
    }

    @Test fun measuredDistancesReplaceTheRoom() {
        val f = ParallaxField()
        val toImage = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
        val cm = ByteArray(160 * 90) { 125.toByte() }
        repeat(30) { f.measure(cm, 160, 90, toImage, 0.6f, 0.45f) }
        f.room(Quat())
        assertEquals(0.8f, f.at(0f, 0f), 0.03f)
        assertEquals("outside the depth image the room stays", 1.41f / 2.4f, f.at(1f, 0f), 0.06f)
    }

    @Test fun lensTangentGrowsTowardsTheEdge() {
        assertEquals(0f, LensView.viewTangent(0f, 42f, 0.3f, 0.28f), 1e-6f)
        assertEquals(0.0238f, LensView.viewTangent(1f, 42f, 0.3f, 0.28f), 1e-3f)
        // top of a 6.9 inch screen behind a 42 mm lens: about 50 degrees
        assertEquals(1.22f, LensView.viewTangent(36.7f, 42f, 0.3f, 0.28f), 0.02f)
    }
}
