package com.hyperxr.rendering

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The [field] as a texture the camera shader reads, sent once per frame. */
class ParallaxTexture {
    val field = ParallaxField()
    /** This frame's camera image is drawn with depth (false: the same image for both eyes). */
    var active = false
    var texture = 0; private set
    private val buffer = ByteBuffer.allocateDirect(field.w * field.h * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    /** After the graphics context was created again: the old texture is gone. */
    fun reset() { texture = 0; active = false }

    fun upload() {
        buffer.clear(); buffer.put(field.inv); buffer.flip()
        val fresh = texture == 0
        if (fresh) texture = Gl.genTexture()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        if (fresh) {
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R16F, field.w, field.h, 0, GLES30.GL_RED, GLES30.GL_FLOAT, buffer)
        } else GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, field.w, field.h, GLES30.GL_RED, GLES30.GL_FLOAT, buffer)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }
}
