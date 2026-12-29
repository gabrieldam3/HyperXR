package com.hyperxr.rendering

/** What a phone viewer's lens shows of the screen, in tangents of the view angle. */
object LensView {
    /** Tangent of the direction in which the eye sees a point [mm] away from the lens centre on the screen. */
    fun viewTangent(mm: Float, screenToLensMm: Float, k1: Float, k2: Float): Float {
        val t = mm / screenToLensMm.coerceAtLeast(1f)
        val r2 = t * t
        return t * (1f + k1 * r2 + k2 * r2 * r2)
    }
}
