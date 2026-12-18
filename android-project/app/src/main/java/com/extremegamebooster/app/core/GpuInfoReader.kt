package com.extremegamebooster.app.core

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20

data class GpuHardwareInfo(
    val renderer: String,
    val vendor: String,
    val glVersion: String,
    val utilizationNote: String
)

/**
 * Queries real GPU hardware identity via an offscreen EGL14 pbuffer context.
 * Stock unprivileged Android APIs do not expose real-time GPU % utilization
 * across vendors — that restriction is disclosed honestly.
 */
object GpuInfoReader {

    fun query(): GpuHardwareInfo {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        return try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) {
                return fallback("EGL display unavailable")
            }
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                return fallback("EGL init failed")
            }
            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || configs[0] == null) {
                return fallback("No EGL config")
            }
            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            val surfAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
            surface = EGL14.eglCreatePbufferSurface(display, configs[0], surfAttribs, 0)
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) {
                return fallback("Unable to bind EGL context")
            }

            GpuHardwareInfo(
                renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "Unknown GPU",
                vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "Unknown Vendor",
                glVersion = GLES20.glGetString(GLES20.GL_VERSION) ?: "OpenGL ES",
                utilizationNote = "Live GPU % utilization requires root or OEM vendor counters; Thermal headroom reflects combined CPU/GPU load."
            )
        } catch (_: Throwable) {
            fallback("GLES query restricted on this device")
        } finally {
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                EGL14.eglTerminate(display)
            }
        }
    }

    private fun fallback(note: String) = GpuHardwareInfo(
        renderer = "Unavailable",
        vendor = "Android OS",
        glVersion = "OpenGL ES",
        utilizationNote = note
    )
}
