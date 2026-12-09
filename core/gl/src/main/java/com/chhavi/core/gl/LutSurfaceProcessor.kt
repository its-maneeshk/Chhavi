package com.chhavi.core.gl

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.view.Surface
import androidx.camera.core.SurfaceOutput
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.processing.SurfaceProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executor

/**
 * CameraX SurfaceProcessor that applies a 3D LUT to preview frames using OpenGL ES 3.0.
 *
 * The input OES texture and output surface are owned by CameraX. EGL resources are released
 * when the input/output surface lifecycle ends.
 */
class LutSurfaceProcessor(
    private val executor: Executor,
) : SurfaceProcessor {
    @Volatile
    var lut: LutData? = null
    @Volatile
    var intensity: Float = 1f
    @Volatile
    var contrast: Float = 0f
    @Volatile
    var saturation: Float = 0f

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program = 0
    private var lutTexture = 0
    private var lutSize = 16
    private var inputSurfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null
    private var outputSurface: SurfaceOutput? = null

    override fun onInputSurface(request: SurfaceRequest) {
        executor.execute {
            try {
                initialize()
                val output = outputSurface ?: run {
                    request.willNotProvideSurface()
                    return@execute
                }
                val texture = IntArray(1)
                GLES30.glGenTextures(1, texture, 0)
                GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture[0])
                GLES30.glTexParameteri(
                    GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                    GLES30.GL_TEXTURE_MIN_FILTER,
                    GLES30.GL_LINEAR,
                )
                GLES30.glTexParameteri(
                    GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
                    GLES30.GL_TEXTURE_MAG_FILTER,
                    GLES30.GL_LINEAR,
                )
                val surfaceTexture = SurfaceTexture(texture[0])
                surfaceTexture.setDefaultBufferSize(request.resolution.width, request.resolution.height)
                val cameraSurface = Surface(surfaceTexture)
                inputSurfaceTexture = surfaceTexture
                inputSurface = cameraSurface

                val transform = FloatArray(16)
                surfaceTexture.setOnFrameAvailableListener {
                    executor.execute { drawFrame(surfaceTexture, output, transform) }
                }

                request.provideSurface(
                    cameraSurface,
                    executor,
                ) { result ->
                    if (result.resultCode != SurfaceRequest.Result.RESULT_SURFACE_USED_SUCCESSFULLY) {
                        release()
                    }
                }
            } catch (error: Throwable) {
                request.willNotProvideSurface()
                release()
            }
        }
    }

    override fun onOutputSurface(output: SurfaceOutput) {
        executor.execute {
            outputSurface = output
            eglSurface = EGL14.eglCreateWindowSurface(
                eglDisplay,
                getConfig(),
                output.surface,
                intArrayOf(EGL14.EGL_NONE),
                0,
            )
            check(eglSurface != EGL14.EGL_NO_SURFACE) { "Unable to create preview output surface." }
            check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                "Unable to activate preview EGL context."
            }
            output.updateTransformMatrix(FloatArray(16), FloatArray(16))
        }
    }

    private fun initialize() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        EGL14.eglInitialize(eglDisplay, version, 0, version, 1)
        val configAttributes = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, configAttributes, 0, configs, 0, 1, count, 0)
        val contextAttributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        eglContext = EGL14.eglCreateContext(
            eglDisplay,
            configs[0],
            EGL14.EGL_NO_CONTEXT,
            contextAttributes,
            0,
        )
        program = createProgram()
    }

    private fun getConfig(): EGLConfig {
        val attributes = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(eglDisplay, attributes, 0, configs, 0, 1, count, 0)
        return configs[0] ?: error("No EGL preview config available.")
    }

    private fun drawFrame(
        surfaceTexture: SurfaceTexture,
        output: SurfaceOutput,
        transform: FloatArray,
    ) {
        if (eglSurface == EGL14.EGL_NO_SURFACE) return
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(transform)

        val size = output.size
        GLES30.glViewport(0, 0, size.width, size.height)
        GLES30.glUseProgram(program)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uIntensity"), intensity)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uContrast"), contrast)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(program, "uSaturation"), saturation)
        GLES30.glUniformMatrix4fv(
            GLES30.glGetUniformLocation(program, "uSurfaceTransform"),
            1,
            false,
            transform,
            0,
        )

        val activeLut = lut
        if (activeLut != null && intensity > 0f) uploadLut(activeLut)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uLutSize"), lutSize)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uLut"), 1)

        drawQuad()
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun uploadLut(lut: LutData) {
        val data = lut.validate()
        if (data != null) return
        if (lutTexture == 0) {
            val texture = IntArray(1)
            GLES30.glGenTextures(1, texture, 0)
            lutTexture = texture[0]
        }
        lutSize = lut.size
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

    private fun createProgram(): Int {
        val vertex = """
            #version 300 es
            layout(location = 0) in vec2 aPosition;
            layout(location = 1) in vec2 aTexCoord;
            uniform mat4 uSurfaceTransform;
            out vec2 vTexCoord;
            void main() {
                vec4 transformed = uSurfaceTransform * vec4(aTexCoord, 0.0, 1.0);
                vTexCoord = transformed.xy;
                gl_Position = vec4(aPosition, 0.0, 1.0);
            }
        """.trimIndent()
        val fragment = """
            #version 300 es
            #extension GL_OES_EGL_image_external_essl3 : require
            precision highp float;
            in vec2 vTexCoord;
            uniform samplerExternalOES uImage;
            uniform sampler3D uLut;
            uniform float uIntensity;
            uniform float uContrast;
            uniform float uSaturation;
            uniform int uLutSize;
            out vec4 outColor;
            void main() {
                vec3 rgb = texture(uImage, vTexCoord).rgb;
                vec3 src = rgb;
                rgb = (rgb - 0.5) * (1.0 + uContrast) + 0.5;
                float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
                rgb = mix(vec3(luma), rgb, 1.0 + uSaturation);
                vec3 lutCoord = (rgb * (float(uLutSize) - 1.0) + 0.5) / float(uLutSize);
                vec3 graded = texture(uLut, lutCoord).rgb;
                outColor = vec4(mix(src, graded, uIntensity), 1.0);
            }
        """.trimIndent()
        val vertexShader = shader(GLES30.GL_VERTEX_SHADER, vertex)
        val fragmentShader = shader(GLES30.GL_FRAGMENT_SHADER, fragment)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vertexShader)
        GLES30.glAttachShader(program, fragmentShader)
        GLES30.glLinkProgram(program)
        GLES30.glDeleteShader(vertexShader)
        GLES30.glDeleteShader(fragmentShader)
        return program
    }

    private fun shader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) error(GLES30.glGetShaderInfoLog(shader))
        return shader
    }

    private fun drawQuad() {
        val positions = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val texCoords = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(
            0,
            2,
            GLES30.GL_FLOAT,
            false,
            0,
            FloatBuffer.wrap(positions),
        )
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(
            1,
            2,
            GLES30.GL_FLOAT,
            false,
            0,
            FloatBuffer.wrap(texCoords),
        )
        GLES30.glUniform1i(GLES30.glGetUniformLocation(program, "uImage"), 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    fun release() {
        executor.execute {
            inputSurface?.release()
            inputSurfaceTexture?.release()
            if (lutTexture != 0) GLES30.glDeleteTextures(1, intArrayOf(lutTexture), 0)
            if (program != 0) GLES30.glDeleteProgram(program)
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT,
                )
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                EGL14.eglTerminate(eglDisplay)
            }
            eglSurface = EGL14.EGL_NO_SURFACE
            eglContext = EGL14.EGL_NO_CONTEXT
            eglDisplay = EGL14.EGL_NO_DISPLAY
            lutTexture = 0
            program = 0
            outputSurface?.close()
            outputSurface = null
        }
    }
}
