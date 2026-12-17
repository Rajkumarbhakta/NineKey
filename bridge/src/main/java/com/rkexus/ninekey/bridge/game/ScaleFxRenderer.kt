package com.rkexus.ninekey.bridge.game

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.opengl.GLES20.GL_CLAMP_TO_EDGE
import android.opengl.GLES20.GL_COLOR_ATTACHMENT0
import android.opengl.GLES20.GL_COMPILE_STATUS
import android.opengl.GLES20.GL_CURRENT_PROGRAM
import android.opengl.GLES20.GL_EXTENSIONS
import android.opengl.GLES20.GL_FLOAT
import android.opengl.GLES20.GL_FRAGMENT_SHADER
import android.opengl.GLES20.GL_FRAMEBUFFER
import android.opengl.GLES20.GL_FRAMEBUFFER_COMPLETE
import android.opengl.GLES20.GL_LINEAR
import android.opengl.GLES20.GL_LINK_STATUS
import android.opengl.GLES20.GL_MAX_TEXTURE_SIZE
import android.opengl.GLES20.GL_NEAREST
import android.opengl.GLES20.GL_NO_ERROR
import android.opengl.GLES20.GL_RGBA
import android.opengl.GLES20.GL_TEXTURE0
import android.opengl.GLES20.GL_TEXTURE1
import android.opengl.GLES20.GL_TEXTURE_2D
import android.opengl.GLES20.GL_TEXTURE_MAG_FILTER
import android.opengl.GLES20.GL_TEXTURE_MIN_FILTER
import android.opengl.GLES20.GL_TEXTURE_WRAP_S
import android.opengl.GLES20.GL_TEXTURE_WRAP_T
import android.opengl.GLES20.GL_TRIANGLE_STRIP
import android.opengl.GLES20.GL_UNSIGNED_BYTE
import android.opengl.GLES20.GL_VERSION
import android.opengl.GLES20.GL_VERTEX_SHADER
import android.opengl.GLES20.glActiveTexture
import android.opengl.GLES20.glAttachShader
import android.opengl.GLES20.glBindAttribLocation
import android.opengl.GLES20.glBindFramebuffer
import android.opengl.GLES20.glBindTexture
import android.opengl.GLES20.glCheckFramebufferStatus
import android.opengl.GLES20.glCompileShader
import android.opengl.GLES20.glCreateProgram
import android.opengl.GLES20.glCreateShader
import android.opengl.GLES20.glDeleteFramebuffers
import android.opengl.GLES20.glDeleteProgram
import android.opengl.GLES20.glDeleteShader
import android.opengl.GLES20.glDeleteTextures
import android.opengl.GLES20.glDisableVertexAttribArray
import android.opengl.GLES20.glDrawArrays
import android.opengl.GLES20.glEnableVertexAttribArray
import android.opengl.GLES20.glFramebufferTexture2D
import android.opengl.GLES20.glGenFramebuffers
import android.opengl.GLES20.glGenTextures
import android.opengl.GLES20.glGetAttribLocation
import android.opengl.GLES20.glGetError
import android.opengl.GLES20.glGetIntegerv
import android.opengl.GLES20.glGetProgramInfoLog
import android.opengl.GLES20.glGetProgramiv
import android.opengl.GLES20.glGetShaderInfoLog
import android.opengl.GLES20.glGetShaderiv
import android.opengl.GLES20.glGetString
import android.opengl.GLES20.glGetUniformLocation
import android.opengl.GLES20.glLinkProgram
import android.opengl.GLES20.glReadPixels
import android.opengl.GLES20.glShaderSource
import android.opengl.GLES20.glTexImage2D
import android.opengl.GLES20.glTexParameteri
import android.opengl.GLES20.glUniform1i
import android.opengl.GLES20.glUniform2f
import android.opengl.GLES20.glUniformMatrix4fv
import android.opengl.GLES20.glUseProgram
import android.opengl.GLES20.glVertexAttrib4f
import android.opengl.GLES20.glVertexAttribPointer
import android.opengl.GLES20.glViewport
import android.util.Log
import com.rkexus.ninekey.bridge.SCALEFX_ASSETS
import com.rkexus.ninekey.bridge.SCALEFX_MARKER_FRAGMENT
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.lcdui.Canvas
import kotlin.math.abs
import kotlin.math.roundToInt
import ru.playsoftware.j2meloader.config.ShaderInfo

/**
 * Draws a game's frames with Sp00kyFox's ScaleFX (MIT License; the five passes in
 * assets/ninekey-scalefx, unchanged from libretro's glsl-shaders), through the core's
 * [Canvas.FrameRenderer] hook. Runs only for a game whose shader setting is NineKey's ScaleFX
 * marker; for any other game, or if a step fails, the core draws the frame as before.
 *
 * Passes 0–3 work at the game's size, pass 4 makes a 3× picture, which is then drawn into the
 * game's place on screen with bilinear filtering. All on the core's GL thread.
 */
internal class ScaleFxRenderer(private val assets: AssetManager) : Canvas.FrameRenderer {

    private var active = false
    private val programs = IntArray(PASSES + 1)
    private val targets = IntArray(PASSES)
    private val frameBuffers = IntArray(PASSES)
    private var targetWidth = 0
    private var targetHeight = 0
    private var screenWidth = 0
    private var screenHeight = 0
    private var maxTextureSize = 0

    /** Pixel format of the first two passes' results: half float where the GPU can draw to it. */
    private var metricFormat = Format.Bytes

    private val quad: FloatBuffer = ByteBuffer.allocateDirect(QUAD.size * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(QUAD).rewind() }

    override fun onSurfaceCreated(shader: ShaderInfo?) {
        // A new GL context: whatever was made in the last one is gone.
        active = false
        targetWidth = 0
        targetHeight = 0
        if (shader?.fragment != SCALEFX_MARKER_FRAGMENT) return
        active = runCatching { build() }
            .onFailure { Log.w(TAG, "ScaleFX unavailable, drawing without it", it) }
            .getOrDefault(false)
    }

    override fun onSurfaceChanged(width: Int, height: Int) {
        screenWidth = width
        screenHeight = height
    }

    /** The game's size on screen in pixels, from the core's quad, for [capture]. */
    private var shownWidth = 0
    private var shownHeight = 0

    /**
     * The picture ScaleFX drew last, at the game's size on screen. GL thread only (queue it on
     * the game's GLSurfaceView). Null when ScaleFX isn't drawing this game.
     *
     * Read from ScaleFX's own last pass, which keeps the picture: the core's screenshot reads
     * the screen after the frame was shown, and comes back black once ScaleFX draws.
     */
    fun capture(): Bitmap? {
        if (!active || targetWidth == 0) return null
        val w = targetWidth * SCALE
        val h = targetHeight * SCALE
        val pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        glBindFramebuffer(GL_FRAMEBUFFER, frameBuffers[PASSES - 1])
        glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, pixels)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        if (glGetError() != GL_NO_ERROR) return null
        // Row 0 of the pass is the frame's top row (see QUAD), as a bitmap wants it.
        val picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        picture.copyPixelsFromBuffer(pixels.rewind())
        val outW = shownWidth.takeIf { it > 0 } ?: w
        val outH = shownHeight.takeIf { it > 0 } ?: h
        if (outW == w && outH == h) return picture
        return Bitmap.createScaledBitmap(picture, outW, outH, true).also { picture.recycle() }
    }

    override fun drawFrame(texture: Int, width: Int, height: Int, vbo: FloatBuffer): Boolean {
        if (!active) return false
        if (width * SCALE > maxTextureSize || height * SCALE > maxTextureSize) return false
        val coreProgram = IntArray(1).also { glGetIntegerv(GL_CURRENT_PROGRAM, it, 0) }[0]
        if (width != targetWidth || height != targetHeight) {
            if (!makeTargets(width, height)) {
                active = false
                restore(coreProgram, texture, vbo)
                return false
            }
        }
        val w = width.toFloat()
        val h = height.toFloat()

        // Passes 0–3 at the game's size; each reads the one before (pass 2 also reads pass 0).
        glViewport(0, 0, width, height)
        runPass(0, input = texture, inputSize = w to h, outputSize = w to h)
        runPass(1, input = targets[0], inputSize = w to h, outputSize = w to h)
        runPass(2, input = targets[1], inputSize = w to h, outputSize = w to h, extra = "PassPrev2" to targets[0])
        runPass(3, input = targets[2], inputSize = w to h, outputSize = w to h)
        // Pass 4: the 3× picture, made of the game's own colours (it reads the frame again).
        glViewport(0, 0, width * SCALE, height * SCALE)
        runPass(4, input = targets[3], inputSize = w to h, outputSize = w * SCALE to h * SCALE, extra = "PassPrev5" to texture)

        // Into the game's place on screen, as the core would draw the frame.
        // (x, y) of the top-left and bottom-right corners in the core's quad, -1…1.
        shownWidth = (abs(vbo.get(8) - vbo.get(0)) / 2f * screenWidth).roundToInt()
        shownHeight = (abs(vbo.get(1) - vbo.get(5)) / 2f * screenHeight).roundToInt()
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glViewport(0, 0, screenWidth, screenHeight)
        val blit = programs[PASSES]
        glUseProgram(blit)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, targets[PASSES - 1])
        glUniform1i(glGetUniformLocation(blit, "sampler0"), 0)
        pointAttributes(vbo, ATTR_POSITION, ATTR_TEXCOORD)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)

        restore(coreProgram, texture, vbo)
        return true
    }

    private fun runPass(
        index: Int,
        input: Int,
        inputSize: Pair<Float, Float>,
        outputSize: Pair<Float, Float>,
        extra: Pair<String, Int>? = null,
    ) {
        val program = programs[index]
        glBindFramebuffer(GL_FRAMEBUFFER, frameBuffers[index])
        glUseProgram(program)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, input)
        glUniform1i(glGetUniformLocation(program, "Texture"), 0)
        if (extra != null) {
            glActiveTexture(GL_TEXTURE1)
            glBindTexture(GL_TEXTURE_2D, extra.second)
            glUniform1i(glGetUniformLocation(program, "${extra.first}Texture"), 1)
            // Every texture here is the game's size, so the earlier pass's size is the same.
            uniform2(program, "${extra.first}TextureSize", inputSize)
            uniform2(program, "${extra.first}InputSize", inputSize)
        }
        uniform2(program, "TextureSize", inputSize)
        uniform2(program, "InputSize", inputSize)
        uniform2(program, "OutputSize", outputSize)
        glUniformMatrix4fv(glGetUniformLocation(program, "MVPMatrix"), 1, false, IDENTITY, 0)
        quad.position(0)
        glVertexAttribPointer(ATTR_POSITION, 2, GL_FLOAT, false, 16, quad)
        glEnableVertexAttribArray(ATTR_POSITION)
        quad.position(2)
        glVertexAttribPointer(ATTR_TEXCOORD, 2, GL_FLOAT, false, 16, quad)
        glEnableVertexAttribArray(ATTR_TEXCOORD)
        glDisableVertexAttribArray(ATTR_COLOR)
        glVertexAttrib4f(ATTR_COLOR, 1f, 1f, 1f, 1f)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun uniform2(program: Int, name: String, value: Pair<Float, Float>) {
        val location = glGetUniformLocation(program, name)
        if (location >= 0) glUniform2f(location, value.first, value.second)
    }

    /** Puts back what the core expects for its next frame: its program, inputs and texture. */
    private fun restore(coreProgram: Int, texture: Int, vbo: FloatBuffer) {
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glViewport(0, 0, screenWidth, screenHeight)
        glUseProgram(coreProgram)
        if (coreProgram != 0) {
            pointAttributes(
                vbo,
                glGetAttribLocation(coreProgram, "a_position"),
                glGetAttribLocation(coreProgram, "a_texcoord0"),
            )
        }
        glActiveTexture(GL_TEXTURE1)
        glBindTexture(GL_TEXTURE_2D, 0)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, texture)
    }

    /** The core's quad: x, y, u, v for each corner. */
    private fun pointAttributes(vbo: FloatBuffer, position: Int, texCoord: Int) {
        if (position >= 0) {
            vbo.position(0)
            glVertexAttribPointer(position, 2, GL_FLOAT, false, 16, vbo)
            glEnableVertexAttribArray(position)
        }
        if (texCoord >= 0) {
            vbo.position(2)
            glVertexAttribPointer(texCoord, 2, GL_FLOAT, false, 16, vbo)
            glEnableVertexAttribArray(texCoord)
        }
        vbo.position(0)
    }

    private fun build(): Boolean {
        maxTextureSize = IntArray(1).also { glGetIntegerv(GL_MAX_TEXTURE_SIZE, it, 0) }[0]
        metricFormat = Format.best(glGetString(GL_VERSION).orEmpty(), glGetString(GL_EXTENSIONS).orEmpty())
        for (pass in 0 until PASSES) {
            val source = assets.open("$SCALEFX_ASSETS/scalefx-pass$pass.glsl").bufferedReader().use { it.readText() }
            // libretro's files hold both stages. As RetroArch does: no #version line (GLSL ES
            // 1.00) and no "#pragma parameter" lines, which GLSL compilers reject.
            val body = source.lines()
                .filterNot { it.trimStart().startsWith("#version") || it.trimStart().startsWith("#pragma parameter") }
                .joinToString("\n")
            programs[pass] = link("#define VERTEX\n$body", "#define FRAGMENT\n$body")
            if (programs[pass] == 0) return false
        }
        programs[PASSES] = link(BLIT_VERTEX, BLIT_FRAGMENT)
        if (programs[PASSES] == 0) return false
        Log.i(TAG, "ScaleFX on (${metricFormat.name} metric buffers)")
        return true
    }

    private fun link(vertex: String, fragment: String): Int {
        val vs = compile(GL_VERTEX_SHADER, vertex)
        val fs = compile(GL_FRAGMENT_SHADER, fragment)
        if (vs == 0 || fs == 0) return 0
        val program = glCreateProgram()
        glAttachShader(program, vs)
        glAttachShader(program, fs)
        glBindAttribLocation(program, ATTR_POSITION, "VertexCoord")
        glBindAttribLocation(program, ATTR_TEXCOORD, "TexCoord")
        glBindAttribLocation(program, ATTR_COLOR, "COLOR")
        glBindAttribLocation(program, ATTR_POSITION, "a_position")
        glBindAttribLocation(program, ATTR_TEXCOORD, "a_texcoord0")
        glLinkProgram(program)
        glDeleteShader(vs)
        glDeleteShader(fs)
        val status = IntArray(1).also { glGetProgramiv(program, GL_LINK_STATUS, it, 0) }[0]
        if (status == 0) {
            Log.w(TAG, "link: ${glGetProgramInfoLog(program)}")
            glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compile(type: Int, code: String): Int {
        val shader = glCreateShader(type)
        glShaderSource(shader, code)
        glCompileShader(shader)
        val status = IntArray(1).also { glGetShaderiv(shader, GL_COMPILE_STATUS, it, 0) }[0]
        if (status == 0) {
            Log.w(TAG, "compile: ${glGetShaderInfoLog(shader)}")
            glDeleteShader(shader)
            return 0
        }
        return shader
    }

    /** One texture and frame buffer per pass. False if the GPU can't draw into them. */
    private fun makeTargets(width: Int, height: Int): Boolean {
        if (targetWidth != 0) {
            glDeleteFramebuffers(PASSES, frameBuffers, 0)
            glDeleteTextures(PASSES, targets, 0)
        }
        targetWidth = width
        targetHeight = height
        glGenTextures(PASSES, targets, 0)
        glGenFramebuffers(PASSES, frameBuffers, 0)
        glActiveTexture(GL_TEXTURE0)
        for (pass in 0 until PASSES) {
            val last = pass == PASSES - 1
            val w = if (last) width * SCALE else width
            val h = if (last) height * SCALE else height
            // Passes 0 and 1 hold colour distances, which need more than 8 bits to compare well.
            var format = if (pass <= 1) metricFormat else Format.Bytes
            if (!target(pass, w, h, format, filter = if (last) GL_LINEAR else GL_NEAREST)) {
                if (format == Format.Bytes) return false
                format = Format.Bytes
                metricFormat = Format.Bytes
                if (!target(pass, w, h, format, filter = GL_NEAREST)) return false
            }
        }
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        return true
    }

    private fun target(pass: Int, w: Int, h: Int, format: Format, filter: Int): Boolean {
        glBindTexture(GL_TEXTURE_2D, targets[pass])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexImage2D(GL_TEXTURE_2D, 0, format.internal, w, h, 0, GL_RGBA, format.type, null)
        glBindFramebuffer(GL_FRAMEBUFFER, frameBuffers[pass])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, targets[pass], 0)
        val complete = glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE
        if (!complete) Log.w(TAG, "can't draw into a ${format.name} ${w}×$h texture")
        return complete
    }

    private enum class Format(val internal: Int, val type: Int) {
        Bytes(GL_RGBA, GL_UNSIGNED_BYTE),
        /** OpenGL ES 3: a sized half-float format. */
        HalfFloat3(GL_RGBA16F, GL_HALF_FLOAT),
        /** OpenGL ES 2 with the half-float texture extensions. */
        HalfFloat2(GL_RGBA, GL_HALF_FLOAT_OES);

        companion object {
            fun best(version: String, extensions: String): Format {
                val drawable = "GL_EXT_color_buffer_half_float" in extensions ||
                    "GL_EXT_color_buffer_float" in extensions
                return when {
                    version.startsWith("OpenGL ES 3") &&
                        (drawable || version.startsWith("OpenGL ES 3.2")) -> HalfFloat3
                    "GL_OES_texture_half_float" in extensions &&
                        "GL_EXT_color_buffer_half_float" in extensions -> HalfFloat2
                    else -> Bytes
                }
            }
        }
    }

    private companion object {
        const val TAG = "NineKeyScaleFx"
        const val PASSES = 5
        const val SCALE = 3
        const val ATTR_POSITION = 0
        const val ATTR_TEXCOORD = 1
        const val ATTR_COLOR = 2

        const val GL_RGBA16F = 0x881A
        const val GL_HALF_FLOAT = 0x140B
        const val GL_HALF_FLOAT_OES = 0x8D61

        val IDENTITY = floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f)

        /** The whole target: x, y, u, v; v = 0 is the frame's top row, as in the core's texture. */
        val QUAD = floatArrayOf(
            -1f, -1f, 0f, 0f,
            -1f, 1f, 0f, 1f,
            1f, -1f, 1f, 0f,
            1f, 1f, 1f, 1f,
        )

        const val BLIT_VERTEX = """
attribute vec4 a_position;
attribute vec2 a_texcoord0;
varying vec2 v_texcoord0;
void main() {
    gl_Position = a_position;
    v_texcoord0 = a_texcoord0;
}
"""
        const val BLIT_FRAGMENT = """
precision mediump float;
uniform sampler2D sampler0;
varying vec2 v_texcoord0;
void main() {
    gl_FragColor = texture2D(sampler0, v_texcoord0);
}
"""
    }
}
