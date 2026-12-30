package dev.vantara.replicatorops.ui.screens

import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.min

/**
 * Draws a camera frame fitted to the box, enlarged on the GPU so it stays clean when
 * zoomed in: bicubic (Catmull-Rom) enlargement instead of blurry bilinear, an
 * edge-preserving smooth that hides JPEG blocks and speckle, then light sharpening.
 * The shader runs per screen pixel after the zoom, so it works at every zoom level.
 * Android 13+ (AGSL); older phones get the plain image.
 */
@Composable
fun SharpFrame(frame: ImageBitmap, description: String, modifier: Modifier = Modifier) {
    // If the shader can't be built on this phone, fall back to the plain image.
    val shader: Any? = remember { if (Build.VERSION.SDK_INT >= 33) runCatching { Enhancer.create() }.getOrNull() else null }
    if (shader == null || Build.VERSION.SDK_INT < 33) {
        Image(frame, contentDescription = description, modifier = modifier, contentScale = ContentScale.Fit)
        return
    }
    Canvas(modifier.semantics { contentDescription = description }) {
        Enhancer.draw(this, shader as RuntimeShader, frame)
    }
}

@RequiresApi(33)
private object Enhancer {
    fun create() = RuntimeShader(SRC)

    fun draw(scope: androidx.compose.ui.graphics.drawscope.DrawScope, shader: RuntimeShader, frame: ImageBitmap) = with(scope) {
        val bw = frame.width.toFloat()
        val bh = frame.height.toFloat()
        if (bw <= 0f || bh <= 0f || size.width <= 0f || size.height <= 0f) return@with
        val s = min(size.width / bw, size.height / bh)
        val w = bw * s
        val h = bh * s
        val ox = (size.width - w) / 2f
        val oy = (size.height - h) / 2f
        val image = BitmapShader(frame.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            .apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
        shader.setInputShader("image", image)
        shader.setFloatUniform("imageSize", bw, bh)
        shader.setFloatUniform("origin", ox, oy)
        shader.setFloatUniform("inv", 1f / s)
        drawRect(ShaderBrush(shader), Offset(ox, oy), Size(w, h))
    }

    private const val SRC = """
uniform shader image;
uniform float2 imageSize;
uniform float2 origin;
uniform float inv;

half3 tap(float2 p) {
    return image.eval(clamp(p, float2(0.5), imageSize - 0.5)).rgb;
}

// Catmull-Rom bicubic from 9 bilinear taps.
half3 bicubic(float2 p) {
    float2 c = floor(p - 0.5) + 0.5;
    float2 f = p - c;
    float2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f));
    float2 w1 = 1.0 + f * f * (-2.5 + 1.5 * f);
    float2 w2 = f * (0.5 + f * (2.0 - 1.5 * f));
    float2 w3 = f * f * (-0.5 + 0.5 * f);
    float2 w12 = w1 + w2;
    float2 o12 = w2 / w12;
    float2 t0 = c - 1.0;
    float2 t3 = c + 2.0;
    float2 t12 = c + o12;
    half3 r = half3(0);
    r += tap(float2(t0.x, t0.y)) * (w0.x * w0.y);
    r += tap(float2(t12.x, t0.y)) * (w12.x * w0.y);
    r += tap(float2(t3.x, t0.y)) * (w3.x * w0.y);
    r += tap(float2(t0.x, t12.y)) * (w0.x * w12.y);
    r += tap(float2(t12.x, t12.y)) * (w12.x * w12.y);
    r += tap(float2(t3.x, t12.y)) * (w3.x * w12.y);
    r += tap(float2(t0.x, t3.y)) * (w0.x * w3.y);
    r += tap(float2(t12.x, t3.y)) * (w12.x * w3.y);
    r += tap(float2(t3.x, t3.y)) * (w3.x * w3.y);
    return r;
}

// One neighbour for the edge-preserving smooth: returns its weighted colour and weight,
// and adds it to the plain blur used for sharpening.
half4 near(float2 p, float2 o, half3 c, inout half3 blur) {
    half3 n = tap(p + o);
    blur += n;
    half3 d = n - c;
    half w = half(exp(-float(dot(d, d)) * 120.0) * 0.6);
    return half4(n * w, w);
}

half4 main(float2 xy) {
    float2 p = (xy - origin) * inv;
    half3 c = clamp(bicubic(p), half3(0), half3(1));
    // Edge-preserving smooth over the neighbouring camera pixels: similar colours
    // (JPEG blocks, sensor speckle) blend, real edges are left alone.
    half4 acc = half4(c, 1.0);
    half3 blur = c;
    acc += near(p, float2(1, 0), c, blur);
    acc += near(p, float2(-1, 0), c, blur);
    acc += near(p, float2(0, 1), c, blur);
    acc += near(p, float2(0, -1), c, blur);
    acc += near(p, float2(1, 1), c, blur);
    acc += near(p, float2(-1, 1), c, blur);
    acc += near(p, float2(1, -1), c, blur);
    acc += near(p, float2(-1, -1), c, blur);
    half3 sum = acc.rgb;
    half wsum = acc.a;
    half3 smooth = sum / wsum;
    blur /= 9.0;
    // Light unsharp mask to bring back detail.
    half3 outc = smooth + (c - blur) * 0.45;
    return half4(clamp(outc, half3(0), half3(1)), 1.0);
}
"""
}
