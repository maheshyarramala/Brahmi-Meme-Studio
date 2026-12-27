package com.example.core.video

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * Real OpenGL ES 2.0 chroma-key shader effect for Media3 Transformer export.
 * Makes pixels near [keyColorHex] transparent with smooth edge feathering.
 */
@UnstableApi
class ChromaKeyGlEffect(
    private val keyColorHex: Long,
    private val similarity: Float,
    private val softness: Float = 0.08f
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return ChromaKeyShaderProgram(useHdr, keyColorHex, similarity, softness)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = false
}

@UnstableApi
private class ChromaKeyShaderProgram(
    useHdr: Boolean,
    keyColorHex: Long,
    private val similarity: Float,
    private val softness: Float
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private val keyR = Color.red(keyColorHex.toInt()) / 255f
    private val keyG = Color.green(keyColorHex.toInt()) / 255f
    private val keyB = Color.blue(keyColorHex.toInt()) / 255f

    private val glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
        setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        glProgram.setFloatsUniform("uKeyColor", floatArrayOf(keyR, keyG, keyB))
        glProgram.setFloatUniform("uSimilarity", similarity.coerceIn(0.05f, 0.85f))
        glProgram.setFloatUniform("uSoftness", softness.coerceIn(0.01f, 0.30f))
        glProgram.bindAttributesAndUniforms()
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GlUtil.checkGlError()
    }

    override fun release() {
        super.release()
        glProgram.delete()
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec3 uKeyColor;
            uniform float uSimilarity;
            uniform float uSoftness;
            varying vec2 vTexSamplingCoord;
            void main() {
                vec4 src = texture2D(uTexSampler, vTexSamplingCoord);
                float dist = length(src.rgb - uKeyColor) / 1.7320508;
                float alphaMask = smoothstep(uSimilarity, uSimilarity + uSoftness, dist);
                gl_FragColor = vec4(src.rgb, src.a * alphaMask);
            }
        """
    }
}
