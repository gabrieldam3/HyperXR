package com.hyperxr.rendering

import com.hyperxr.handtracking.HandJoint
import com.hyperxr.math.Quat
import com.hyperxr.math.Vec3
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * How near things are in every direction of the camera image, so one camera can feed two eyes: a
 * point [inv] (1 / metres) away moves by eyeOffset * inv between the camera's view and the eye's.
 *
 * A coarse grid in tangents of the view angle, x to the right and y up, row 0 at the bottom. It
 * starts from a plain room (floor, ceiling and walls around the user, turned by the head), takes
 * the Depth API's distances where there are some, and puts the tracked hands on top.
 */
class ParallaxField(val w: Int = 80, val h: Int = 64, val tanX: Float = 1.6f, val tanY: Float = 1.3f) {
    val inv = FloatArray(w * h)
    private val measured = FloatArray(w * h)
    private val trust = FloatArray(w * h)
    private val right = Vec3(); private val up = Vec3(); private val back = Vec3()

    private fun cellX(i: Int) = ((i + 0.5f) / w * 2f - 1f) * tanX
    private fun cellY(j: Int) = ((j + 0.5f) / h * 2f - 1f) * tanY

    /** Fills the grid with the room, seen with the head turned by [head], and what was measured. */
    fun room(head: Quat) {
        head.rotate(Vec3(1f, 0f, 0f), right); head.rotate(Vec3(0f, 1f, 0f), up); head.rotate(Vec3(0f, 0f, 1f), back)
        var k = 0
        for (j in 0 until h) {
            val y = cellY(j)
            for (i in 0 until w) {
                val x = cellX(i)
                // the point one metre deep along the view, in the room's axes
                val dx = right.x * x + up.x * y - back.x
                val dy = right.y * x + up.y * y - back.y
                val dz = right.z * x + up.z * y - back.z
                val wall = hypot(dx, dz) / WALL_M
                val flat = if (dy < 0f) -dy / FLOOR_M else dy / CEILING_M
                val base = max(wall, flat).coerceIn(FAR, NEAR)
                inv[k] = base + (measured[k] - base) * trust[k]
                k++
            }
        }
    }

    /**
     * Distances from a depth image ([cm] centimetres per byte, 0 = none), smoothed over time.
     * [toImage] maps view UV (top-left origin) to the image; the view UV spans [regionTanX], [regionTanY].
     */
    fun measure(cm: ByteArray, iw: Int, ih: Int, toImage: FloatArray, regionTanX: Float, regionTanY: Float) {
        var k = 0
        for (j in 0 until h) {
            val v = 0.5f - cellY(j) / (2f * regionTanY)
            for (i in 0 until w) {
                val u = 0.5f + cellX(i) / (2f * regionTanX)
                val px = ((toImage[0] * u + toImage[4] * v + toImage[12]) * iw).toInt()
                val py = ((toImage[1] * u + toImage[5] * v + toImage[13]) * ih).toInt()
                val d = if (px in 0 until iw && py in 0 until ih) cm[py * iw + px].toInt() and 0xff else 0
                if (d > 0) {
                    val m = (100f / d).coerceIn(FAR, HAND_NEAR)
                    measured[k] = if (trust[k] < 0.02f) m else measured[k] + (m - measured[k]) * 0.3f
                    trust[k] += (1f - trust[k]) * 0.25f
                } else trust[k] *= 0.9f
                k++
            }
        }
    }

    /** Forgets the measured distances (the camera changed). */
    fun clearMeasured() = trust.fill(0f)

    /**
     * Puts a hand on top: [joints] are the 21 joints as x, y tangents, [handInv] its 1 / metres and
     * [weight] 0..1 fades it in and out. Around it the distance eases back to the room's.
     */
    fun hand(joints: FloatArray, handInv: Float, weight: Float) {
        if (weight <= 0.01f) return
        val ease = EASE_M * handInv
        // the forearm runs on below the wrist, away from the middle knuckle
        val wx = joints[HandJoint.WRIST * 2]; val wy = joints[HandJoint.WRIST * 2 + 1]
        val ax = wx - joints[HandJoint.MIDDLE_MCP * 2]; val ay = wy - joints[HandJoint.MIDDLE_MCP * 2 + 1]
        val al = hypot(ax, ay).coerceAtLeast(1e-4f)
        val ex = wx + ax / al * FOREARM_M * handInv; val ey = wy + ay / al * FOREARM_M * handInv
        var x0 = min(wx, ex); var x1 = max(wx, ex); var y0 = min(wy, ey); var y1 = max(wy, ey)
        for (n in 0 until HandJoint.COUNT) {
            x0 = min(x0, joints[n * 2]); x1 = max(x1, joints[n * 2]); y0 = min(y0, joints[n * 2 + 1]); y1 = max(y1, joints[n * 2 + 1])
        }
        val pad = ease + ARM_R * handInv
        val i0 = (((x0 - pad) / tanX + 1f) / 2f * w).toInt().coerceIn(0, w - 1); val i1 = (((x1 + pad) / tanX + 1f) / 2f * w).toInt().coerceIn(0, w - 1)
        val j0 = (((y0 - pad) / tanY + 1f) / 2f * h).toInt().coerceIn(0, h - 1); val j1 = (((y1 + pad) / tanY + 1f) / 2f * h).toInt().coerceIn(0, h - 1)
        for (j in j0..j1) for (i in i0..i1) {
            val x = cellX(i); val y = cellY(j)
            var d = segment(x, y, wx, wy, ex, ey) - ARM_R * handInv
            for (b in HandJoint.BONES) {
                d = min(d, segment(x, y, joints[b[0] * 2], joints[b[0] * 2 + 1], joints[b[1] * 2], joints[b[1] * 2 + 1]) - FINGER_R * handInv)
            }
            if (d >= ease) continue
            val t = (1f - d / ease).coerceIn(0f, 1f)
            val k = j * w + i
            val target = inv[k] + (handInv - inv[k]) * (t * t * (3f - 2f * t)) * weight
            if (target > inv[k]) inv[k] = target
        }
    }

    private fun segment(x: Float, y: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax; val dy = by - ay
        val t = (((x - ax) * dx + (y - ay) * dy) / max(dx * dx + dy * dy, 1e-9f)).coerceIn(0f, 1f)
        return hypot(x - ax - dx * t, y - ay - dy * t)
    }

    /** 1 / metres in the direction ([x], [y]), between the cells like the graphics chip reads it. */
    fun at(x: Float, y: Float): Float {
        val fx = ((x / tanX + 1f) / 2f * w - 0.5f).coerceIn(0f, w - 1f); val fy = ((y / tanY + 1f) / 2f * h - 0.5f).coerceIn(0f, h - 1f)
        val i = min(fx.toInt(), w - 2); val j = min(fy.toInt(), h - 2)
        val a = fx - i; val b = fy - j; val k = j * w + i
        return (inv[k] * (1 - a) + inv[k + 1] * a) * (1 - b) + (inv[k + w] * (1 - a) + inv[k + w + 1] * a) * b
    }

    /** Where the camera sees what an eye [eyeX] metres to the side sees at ([x], [y]): the same steps as the shader. */
    fun cameraTangent(x: Float, y: Float, eyeX: Float): Float {
        var c = x
        repeat(STEPS) { c = x + eyeX * at(c, y) }
        return c
    }

    companion object {
        const val STEPS = 8
        private const val WALL_M = 2.4f
        private const val FLOOR_M = 1.1f
        private const val CEILING_M = 1.4f
        private const val FAR = 0.2f
        private const val NEAR = 1.2f
        private const val HAND_NEAR = 4f
        private const val FINGER_R = 0.014f
        private const val ARM_R = 0.045f
        private const val FOREARM_M = 0.3f
        /** Metres around the hand over which the distance eases back, wide enough for the steps to settle. */
        private const val EASE_M = 0.045f
    }
}
