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
 * OpenGL ES 2.0 rounded-corner + border + soft shadow frame shader for PiP overlay clips
 * during Media3 Transformer export.
 */
@UnstableApi
class PipFrameGlEffect(
    private val cornerRadiusDp: Float,
    private val borderWidthDp: Float,
    private val borderColorHex: Long,
    private val shadowEnabled: Boolean
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return PipFrameShaderProgram(
            useHdr = useHdr,
            cornerRadiusDp = cornerRadiusDp,
            borderWidthDp = borderWidthDp,
            borderColorHex = borderColorHex,
            shadowEnabled = shadowEnabled
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        cornerRadiusDp <= 0.5f && borderWidthDp <= 0.25f && !shadowEnabled
}

@UnstableApi
private class PipFrameShaderProgram(
    useHdr: Boolean,
    private val cornerRadiusDp: Float,
    private val borderWidthDp: Float,
    borderColorHex: Long,
    private val shadowEnabled: Boolean
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

    private var widthPx: Float = 1f
    private var heightPx: Float = 1f
    private val borderR = Color.red(borderColorHex.toInt()) / 255f
    private val borderG = Color.green(borderColorHex.toInt()) / 255f
    private val borderB = Color.blue(borderColorHex.toInt()) / 255f

    private val glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER).apply {
        setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        widthPx = inputWidth.coerceAtLeast(1).toFloat()
        heightPx = inputHeight.coerceAtLeast(1).toFloat()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val minDim = minOf(widthPx, heightPx)
        // Map dp-like slider ranges (0..48 corner, 0..10 border) into resolution-independent fractions.
        val cornerNorm = (cornerRadiusDp / 180f).coerceIn(0f, 0.45f) * minDim
        val borderNorm = (borderWidthDp / 180f).coerceIn(0f, 0.08f) * minDim
        val shadowPad = if (shadowEnabled) (minDim * 0.035f).coerceAtLeast(2f) else 0f

        glProgram.use()
        glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
        glProgram.setFloatsUniform("uResolution", floatArrayOf(widthPx, heightPx))
        glProgram.setFloatUniform("uCornerRadius", cornerNorm)
        glProgram.setFloatUniform("uBorderWidth", borderNorm)
        glProgram.setFloatsUniform("uBorderColor", floatArrayOf(borderR, borderG, borderB))
        glProgram.setFloatUniform("uShadowPad", shadowPad)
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
            uniform vec2 uResolution;
            uniform float uCornerRadius;
            uniform float uBorderWidth;
            uniform vec3 uBorderColor;
            uniform float uShadowPad;
            varying vec2 vTexSamplingCoord;

            float sdRoundedBox(vec2 p, vec2 b, float r) {
                vec2 q = abs(p) - b + vec2(r);
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
            }

            void main() {
                vec2 px = vTexSamplingCoord * uResolution;
                vec2 halfSize = uResolution * 0.5 - vec2(uShadowPad);
                vec2 center = px - uResolution * 0.5;
                float r = min(uCornerRadius, min(halfSize.x, halfSize.y));
                float dist = sdRoundedBox(center, halfSize, r);

                vec2 innerUv = clamp((px - vec2(uShadowPad)) / max(halfSize * 2.0, vec2(1.0)), 0.0, 1.0);
                vec4 src = texture2D(uTexSampler, innerUv);

                float edgeAlpha = 1.0 - smoothstep(-0.75, 0.75, dist);
                float borderMix = (uBorderWidth > 0.25)
                    ? smoothstep(-uBorderWidth - 0.75, -uBorderWidth + 0.75, dist)
                    : 0.0;
                vec3 fgColor = mix(src.rgb, uBorderColor, borderMix);
                vec4 fg = vec4(fgColor, src.a * edgeAlpha);

                if (uShadowPad > 0.5) {
                    float shadowDist = sdRoundedBox(center - vec2(0.0, -uShadowPad * 0.25), halfSize, r);
                    float shadowAlpha = (1.0 - smoothstep(0.0, uShadowPad, shadowDist)) * 0.48;
                    float outAlpha = fg.a + shadowAlpha * (1.0 - fg.a);
                    vec3 outRgb = (fg.rgb * fg.a) / max(outAlpha, 0.0001);
                    gl_FragColor = vec4(outRgb, outAlpha);
                } else {
                    gl_FragColor = fg;
                }
            }
        """
    }
}
