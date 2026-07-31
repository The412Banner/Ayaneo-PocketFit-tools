package com.the412banner.pocketfit.core

import android.os.IBinder
import android.os.Parcel

/**
 * Root helper that sets the GLOBAL SurfaceFlinger display color matrix.
 *
 * This runs OUT of the app process — it is invoked as uid 0 via:
 *
 *     CLASSPATH=<this apk> app_process / \
 *         com.the412banner.pocketfit.core.DisplayColorHelper <args>
 *
 * so it can drive SurfaceFlinger directly. It replicates what the framework's
 * com.android.server.display.color.DisplayTransformManager does: build a 4x4
 * color matrix and hand it to SurfaceFlinger over transaction code 1015
 * (SURFACE_FLINGER_TRANSACTION_COLOR_MATRIX, stable across A10..A14). Unlike
 * ColorDisplayManager.setSaturationLevel (which can only DESATURATE, 0..100),
 * a raw matrix can enrich — saturation > 1, contrast, per-channel gain, warmth.
 *
 * Verify from a shell with:
 *     dumpsys SurfaceFlinger | grep -i colorTransformMatrix
 * Identity at rest, non-identity after an apply.
 *
 * Args (all optional, order-free):
 *     reset                     -> restore identity
 *     sat=<f>                   -> saturation, 1.0 = neutral
 *     contrast=<f>              -> contrast, 1.0 = neutral
 *     rgain=<f> ggain=<f> bgain=<f> -> per-channel gain, 1.0 = neutral
 *     warmth=<f>                -> -1..+1, + warms (more R, less B)
 */
object DisplayColorHelper {

    // AOSP: DisplayTransformManager.SURFACE_FLINGER_TRANSACTION_COLOR_MATRIX
    private const val TRANSACTION_COLOR_MATRIX = 1015
    private const val SF_INTERFACE = "android.ui.ISurfaceComposer"

    // Rec.709 luma weights, matching SurfaceFlinger's own saturation matrix.
    private const val RW = 0.2126f
    private const val GW = 0.7152f
    private const val BW = 0.0722f

    @JvmStatic
    fun main(args: Array<String>) {
        var reset = false
        var sat = 1f
        var contrast = 1f
        var rGain = 1f
        var gGain = 1f
        var bGain = 1f
        var warmth = 0f
        for (a in args) {
            when {
                a.equals("reset", true) -> reset = true
                a.startsWith("sat=") -> sat = a.substringAfter('=').toFloat()
                a.startsWith("contrast=") -> contrast = a.substringAfter('=').toFloat()
                a.startsWith("rgain=") -> rGain = a.substringAfter('=').toFloat()
                a.startsWith("ggain=") -> gGain = a.substringAfter('=').toFloat()
                a.startsWith("bgain=") -> bGain = a.substringAfter('=').toFloat()
                a.startsWith("warmth=") -> warmth = a.substringAfter('=').toFloat()
            }
        }

        val m = if (reset) identity() else compose(sat, contrast, rGain, gGain, bGain, warmth)

        val flinger = surfaceFlinger()
        if (flinger == null) {
            System.out.println("FAILED: SurfaceFlinger service not found")
            return
        }
        val data = Parcel.obtain()
        try {
            data.writeInterfaceToken(SF_INTERFACE)
            data.writeInt(1)               // 1 = matrix present (0 would clear)
            for (i in 0 until 16) data.writeFloat(m[i])
            val ok = flinger.transact(TRANSACTION_COLOR_MATRIX, data, null, 0)
            System.out.println("OK colorMatrix applied=$ok reset=$reset")
        } catch (e: Exception) {
            System.out.println("FAILED: ${e.message}")
        } finally {
            data.recycle()
        }
    }

    /** ServiceManager is @hide, so reach it by reflection. */
    private fun surfaceFlinger(): IBinder? = try {
        val sm = Class.forName("android.os.ServiceManager")
        sm.getMethod("getService", String::class.java)
            .invoke(null, "SurfaceFlinger") as? IBinder
    } catch (e: Exception) {
        null
    }

    // --- matrix math (column-major mat4: out[row] = sum_col M[col*4+row]*in[col]) ---

    private fun identity() = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f,
    )

    /** Pixel order: gain -> warmth -> saturation -> contrast. */
    private fun compose(
        sat: Float, contrast: Float,
        rGain: Float, gGain: Float, bGain: Float, warmth: Float,
    ): FloatArray {
        var m = diag(rGain, gGain, bGain)
        m = mul(warmthMatrix(warmth), m)
        m = mul(saturationMatrix(sat), m)
        m = mul(contrastMatrix(contrast), m)
        return m
    }

    private fun diag(r: Float, g: Float, b: Float) = floatArrayOf(
        r, 0f, 0f, 0f,
        0f, g, 0f, 0f,
        0f, 0f, b, 0f,
        0f, 0f, 0f, 1f,
    )

    /** +warmth pushes red up and blue down, keeping green fixed. */
    private fun warmthMatrix(w: Float): FloatArray {
        val k = 0.20f
        return diag(1f + k * w, 1f, 1f - k * w)
    }

    /** Luminance-preserving saturation. */
    private fun saturationMatrix(s: Float) = floatArrayOf(
        (1 - s) * RW + s, (1 - s) * RW, (1 - s) * RW, 0f,   // col R
        (1 - s) * GW, (1 - s) * GW + s, (1 - s) * GW, 0f,   // col G
        (1 - s) * BW, (1 - s) * BW, (1 - s) * BW + s, 0f,   // col B
        0f, 0f, 0f, 1f,
    )

    /** out = (in - 0.5) * c + 0.5, pivoting around mid-grey. */
    private fun contrastMatrix(c: Float): FloatArray {
        val t = 0.5f * (1f - c)
        return floatArrayOf(
            c, 0f, 0f, 0f,
            0f, c, 0f, 0f,
            0f, 0f, c, 0f,
            t, t, t, 1f,   // translation column
        )
    }

    private fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        for (col in 0 until 4) for (row in 0 until 4) {
            var sum = 0f
            for (k in 0 until 4) sum += a[k * 4 + row] * b[col * 4 + k]
            r[col * 4 + row] = sum
        }
        return r
    }
}
