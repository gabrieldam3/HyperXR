package com.hyperxr.mixedreality

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build

/** Which back camera to open: the main one, or the one that sees the widest. */
class BackCamera(val id: String, /** Zoom to ask for (below 1 when the wide lens hides behind the main camera). */ val zoom: Float, /** Tangent of half the horizontal view. */ val tanX: Float) {
    companion object {
        /** Clearly wider than a main camera (about 65 to 75 degrees across). */
        private const val WIDE_TAN = 0.95f

        private fun tanX(ch: CameraCharacteristics): Float {
            val sensor = ch.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE) ?: return 0f
            val focal = ch.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.minOrNull() ?: return 0f
            return sensor.width / (2f * focal)
        }

        fun main(cm: CameraManager): BackCamera? = all(cm).firstOrNull()

        /** The ultra-wide lens, or null when the phone does not offer one to apps. */
        fun wide(cm: CameraManager): BackCamera? {
            val all = all(cm)
            all.maxByOrNull { it.tanX }?.takeIf { it.tanX > WIDE_TAN }?.let { return it }
            // some phones only reach it by zooming the main camera out
            val main = all.firstOrNull() ?: return null
            if (Build.VERSION.SDK_INT < 30) return null
            val low = cm.getCameraCharacteristics(main.id).get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)?.lower ?: 1f
            return if (low < 0.8f && main.tanX / low > WIDE_TAN) BackCamera(main.id, low, main.tanX / low) else null
        }

        private fun all(cm: CameraManager): List<BackCamera> = cm.cameraIdList.mapNotNull { id ->
            val ch = cm.getCameraCharacteristics(id)
            if (ch.get(CameraCharacteristics.LENS_FACING) == CameraMetadata.LENS_FACING_BACK) BackCamera(id, 1f, tanX(ch)) else null
        }
    }
}
