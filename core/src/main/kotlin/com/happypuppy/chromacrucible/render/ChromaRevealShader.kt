package com.happypuppy.chromacrucible.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable
import com.happypuppy.chromacrucible.sim.CrucibleState
import com.happypuppy.chromacrucible.sim.PigmentColor

/**
 * Custom GLES2 live monochrome-to-RGB shader with radial completion shockwave
 * and automatic vertex-tint fallback when shader compilation is unavailable.
 */
class ChromaRevealShader : Disposable {
    private val program: ShaderProgram?
    val isShaderReady: Boolean
    private val fallbackTint = Color(1f, 1f, 1f, 1f)

    init {
        ShaderProgram.pedantic = false
        val compiled = ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (compiled.isCompiled) {
            program = compiled
            isShaderReady = true
        } else {
            compiled.dispose()
            program = null
            isShaderReady = false
        }
    }

    fun applyToBatch(batch: SpriteBatch, crucible: CrucibleState, darkVoidActive: Boolean) {
        val rMix = crucible.shaderChannelMix(PigmentColor.RED)
        val gMix = crucible.shaderChannelMix(PigmentColor.GREEN)
        val bMix = crucible.shaderChannelMix(PigmentColor.BLUE)
        val overall = crucible.overallReveal
        val wave = crucible.shockwaveProgress

        val shader = program
        if (shader != null && isShaderReady) {
            batch.shader = shader
            shader.setUniformf("u_channelMix", rMix, gMix, bMix)
            shader.setUniformf("u_overallReveal", overall)
            shader.setUniformf("u_shockwaveProgress", wave)
            shader.setUniformf("u_voidDarken", if (darkVoidActive) 0.16f else 1.0f)
            batch.setColor(1f, 1f, 1f, 1f)
        } else {
            batch.shader = null
            val base = if (darkVoidActive) 0.16f else 1.0f
            val lumaBase = 0.42f + 0.58f * maxOf(overall, wave)
            fallbackTint.set(
                (0.45f + 0.55f * rMix) * lumaBase * base,
                (0.45f + 0.55f * gMix) * lumaBase * base,
                (0.45f + 0.55f * bMix) * lumaBase * base,
                1f,
            )
            batch.color = fallbackTint
        }
    }

    fun clearFromBatch(batch: SpriteBatch) {
        batch.shader = null
        batch.setColor(1f, 1f, 1f, 1f)
    }

    override fun dispose() {
        program?.dispose()
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec4 v_color;
            varying vec2 v_texCoords;
            void main() {
                v_color = a_color;
                v_texCoords = a_texCoord0;
                gl_Position = u_projTrans * a_position;
            }
        """

        private const val FRAGMENT_SHADER = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec4 v_color;
            varying vec2 v_texCoords;
            uniform sampler2D u_texture;
            uniform vec3 u_channelMix;
            uniform float u_overallReveal;
            uniform float u_shockwaveProgress;
            uniform float u_voidDarken;

            void main() {
                vec4 tex = texture2D(u_texture, v_texCoords) * v_color;
                float luma = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
                // Crisp 3-tone slate monochrome ramp (#1E2433 .. #B8C4D9)
                vec3 slateDark = vec3(0.118, 0.141, 0.200);
                vec3 slateMid  = vec3(0.360, 0.410, 0.500);
                vec3 slateLit  = vec3(0.722, 0.769, 0.851);
                vec3 mono = luma < 0.42
                    ? mix(slateDark, slateMid, clamp(luma / 0.42, 0.0, 1.0))
                    : mix(slateMid, slateLit, clamp((luma - 0.42) / 0.58, 0.0, 1.0));

                float distFromCenter = distance(v_texCoords, vec2(0.5, 0.5)) * 1.42;
                float waveMask = u_shockwaveProgress > 0.0
                    ? 1.0 - smoothstep(u_shockwaveProgress - 0.12, u_shockwaveProgress + 0.08, distFromCenter)
                    : 0.0;

                vec3 channelReveal = max(u_channelMix, vec3(u_overallReveal * 0.45));
                channelReveal = max(channelReveal, vec3(waveMask));
                vec3 outRgb = mix(mono, tex.rgb, clamp(channelReveal, 0.0, 1.0)) * u_voidDarken;
                gl_FragColor = vec4(outRgb, tex.a);
            }
        """
    }
}
