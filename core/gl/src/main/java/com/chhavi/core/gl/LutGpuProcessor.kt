package com.chhavi.core.gl

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLES30
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Processes high-resolution bitmaps with the same LUT shader parameters used by preview.
 * Results are read from an offscreen EGL 3.0 context for lossless MediaStore handling.
 */
class LutGpuProcessor : AutoCloseable {
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program = 0
    private var lutTexture = 0
    private var lutSize = 0

    fun process(
        bitmap: Bitmap,
        lut: LutData,
        intensity: Float,
        contrast: Float,
        saturation: Float,
    ): Bitmap {
        initialize(bitmap.width, bitmap.height)
        uploadSource(bitmap)
        uploadLut(lut)

        GLES30.glUseProgram(program)
        GLES30.glUniform1f(uniform("uIntensity"), intensity.coerceIn(0f, 1f))
        GLES30.glUniform1f(uniform("uContrast"), contrast.coerceIn(-1f, 1f))
        GLES30.glUniform1f(uniform("uSaturation"), saturation.coerceIn(-1f, 1f))
        GLES30.glUniform1i(uniform("uLutSize"), lutSize)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTexture)
        GLES30.glUniform1i(uniform("uImage"), 0)
        GLES30.glUniform1i(uniform("uLut"), 1)

        drawQuad(bitmap.width, bitmap.height)

        val pixels = ByteBuffer.allocateDirect(bitmap.width * bitmap.height * 4)
            .order(ByteOrder.nativeOrder())
        GLES30.glReadPixels(
            0,
            0,
            bitmap.width,
            bitmap.height,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            pixels,
        )
        val output = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        pixels.position(0)
        output.copyPixelsFromBuffer(pixels)
        return output
    }

    private fun initialize(width: Int, height: Int) {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "Unable to open EGL display." }
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "Unable to initialize EGL." }

        val configAttributes = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        check(EGL14.eglChooseConfig(display, configAttributes, 0, configs, 0, 1, numConfigs, 0)) {
            "Unable to choose EGL config."
        }
        val config = configs[0] ?: error("No EGL config available.")
        val contextAttributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttributes, 0)
        val surfaceAttributes = intArrayOf(
            EGL14.EGL_WIDTH, width,
            EGL14.EGL_HEIGHT, height,
            EGL14.EGL_NONE,
        )
        surface = EGL14.eglCreatePbufferSurface(display, config, surfaceAttributes, 0)
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "Unable to activate EGL context." }
        compileProgram()
    }

    private fun uploadSource(bitmap: Bitmap) {
        val sourceTexture = IntArray(1)
        GLES30.glGenTextures(1, sourceTexture, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sourceTexture[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
    }

    private fun uploadLut(lut: LutData) {
        lut.validate()?.let { throw LutParseException(it) }
        lutSize = lut.size
        if (lutTexture == 0) {
            val textures = IntArray(1)
            GLES30.glGenTextures(1, textures, 0)
            lutTexture = textures[0]
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_3D, lutTexture)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_3D, GLES30.GL_TEXTURE_WRAP_R, GLES30.GL_CLAMP_TO_EDGE)
        val buffer = ByteBuffer.allocateDirect(lut.values.size * 4).order(ByteOrder.nativeOrder())
        lut.values.forEach { buffer.putFloat(it) }
        buffer.position(0)
        GLES30.glTexImage3D(
            GLES30.GL_TEXTURE_3D,
            0,
            GLES30.GL_RGB32F,
            lutSize,
            lutSize,
            lutSize,
            0,
            GLES30.GL_RGB,
            GLES30.GL_FLOAT,
            buffer,
        )
    }

    private fun compileProgram() {
        val vertex = """
            #version 300 es
            layout(location = 0) in vec2 aPosition;
            layout(location = 1) in vec2 aTexCoord;
            out vec2 vTexCoord;
            void main() {
                vTexCoord = aTexCoord;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """.trimIndent()
        val fragment = """
            #version 300 es
            precision highp float;
            in vec2 vTexCoord;
            uniform sampler2D uImage;
            uniform sampler3D uLut;
            uniform float uIntensity;
            uniform float uContrast;
            uniform float uSaturation;
            uniform int uLutSize;
            out vec4 outColor;
            void main() {
                vec4 src = texture(uImage, vTexCoord);
                vec3 rgb = src.rgb;
                rgb = (rgb - 0.5) * (1.0 + uContrast) + 0.5;
                float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                rgb = mix(vec3(luma), rgb, 1.0 + uSaturation);
                vec3 lutCoord = (rgb * (float(uLutSize) - 1.0) + 0.5) / float(uLutSize);
                vec3 graded = texture(uLut, lutCoord).rgb;
                outColor = vec4(mix(src.rgb, graded, uIntensity), src.a);
            }
        """.trimIndent()
        program = createProgram(vertex, fragment)
    }

    private fun createShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) error(GLES30.glGetShaderInfoLog(shader))
        return shader
    }

    private fun createProgram(vertex: String, fragment: String): Int {
        val program = GLES30.glCreateProgram()
        val vertexShader = createShader(GLES30.GL_VERTEX_SHADER, vertex)
        val fragmentShader = createShader(GLES30.GL_FRAGMENT_SHADER, fragment)
        GLES30.glAttachShader(program, vertexShader)
        GLES30.glAttachShader(program, fragmentShader)
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) error(GLES30.glGetProgramInfoLog(program))
        GLES30.glDeleteShader(vertexShader)
        GLES30.glDeleteShader(fragmentShader)
        return program
    }

    private fun uniform(name: String): Int = GLES30.glGetUniformLocation(program, name)

    private fun drawQuad(width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val positions = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val texCoords = floatArrayOf(0f, 1f, 1f, 1f, 0f, 0f, 1f, 0f)
        val positionBuffer = FloatBuffer.wrap(positions)
        val texBuffer = FloatBuffer.wrap(texCoords)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, positionBuffer)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, 0, texBuffer)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glFinish()
    }

    override fun close() {
        if (lutTexture != 0) {
            GLES30.glDeleteTextures(1, intArrayOf(lutTexture), 0)
            lutTexture = 0
        }
        if (program != 0) {
            GLES30.glDeleteProgram(program)
            program = 0
        }
        if (display != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(
                display,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_SURFACE,
                EGL14.EGL_NO_CONTEXT,
            )
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
            EGL14.eglTerminate(display)
        }
        display = EGL14.EGL_NO_DISPLAY
        context = EGL14.EGL_NO_CONTEXT
        surface = EGL14.EGL_NO_SURFACE
    }
}
