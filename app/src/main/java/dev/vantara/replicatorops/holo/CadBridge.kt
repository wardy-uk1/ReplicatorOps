package dev.vantara.replicatorops.holo

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads STEP and IGES files with OpenCascade (occt-import-js, WebAssembly) in a hidden
 * WebView, all on the phone. The file is served to the page from the app's cache; the
 * triangles come back as base64 floats, with the colours and names of the CAD parts.
 */
class CadBridge(private val context: Context) {

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun read(file: File, name: String): HoloModel {
        val dir = File(context.cacheDir, "holo-cad").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val ext = name.substringAfterLast('.', "step").lowercase()
        val copy = File(dir, "model.$ext")
        withContext(Dispatchers.IO) { file.copyTo(copy, overwrite = true) }
        val kind = if (ext == "igs" || ext == "iges") "iges" else "step"

        val (meta, bytes) = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Pair<String, ByteArray>> { cont ->
                val loader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                    .addPathHandler("/cad/", WebViewAssetLoader.InternalStoragePathHandler(context, dir))
                    .build()
                val web = WebView(context)
                val main = Handler(Looper.getMainLooper())
                fun finish(block: () -> Unit) = main.post { runCatching { web.destroy() }; block() }
                var meta = ""
                val out = ByteArrayOutputStream()
                web.settings.javaScriptEnabled = true
                web.settings.allowFileAccess = false
                web.addJavascriptInterface(object {
                    @JavascriptInterface fun begin(parts: String, size: Int) { meta = parts; out.reset() }
                    @JavascriptInterface fun chunk(b64: String) { out.write(Base64.decode(b64, Base64.DEFAULT)) }
                    @JavascriptInterface fun done() { finish { if (cont.isActive) cont.resume(meta to out.toByteArray()) } }
                    @JavascriptInterface fun fail(message: String) {
                        finish { if (cont.isActive) cont.resumeWithException(IllegalArgumentException("Couldn't read this CAD file: $message")) }
                    }
                }, "Holo")
                web.webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                        loader.shouldInterceptRequest(request.url)?.also { r ->
                            if (request.url.path?.endsWith(".wasm") == true) r.mimeType = "application/wasm"
                        }
                    override fun onPageFinished(view: WebView, url: String) {
                        view.evaluateJavascript("importCad('https://appassets.androidplatform.net/cad/${copy.name}', '$kind')", null)
                    }
                }
                cont.invokeOnCancellation { main.post { runCatching { web.destroy() } } }
                web.loadUrl("https://appassets.androidplatform.net/assets/holo/cad.html")
            }
        }

        // Split the floats back into parts.
        val floats = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        val all = FloatArray(floats.remaining()).also { floats.get(it) }
        val parts = ArrayList<HoloPart>()
        var pos = 0
        for (p in Json.parseToJsonElement(meta).jsonArray) {
            val o = p.jsonObject
            val count = (o["count"] as? JsonPrimitive)?.intOrNull ?: 0
            val n = count * 9
            if (n <= 0 || pos + n > all.size) continue
            val colour = (o["color"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.doubleOrNull }?.takeIf { it.size == 3 }?.let { c ->
                0xFF000000L or ((c[0] * 255).toLong().coerceIn(0, 255) shl 16) or ((c[1] * 255).toLong().coerceIn(0, 255) shl 8) or (c[2] * 255).toLong().coerceIn(0, 255)
            }
            parts += HoloPart((o["name"] as? JsonPrimitive)?.contentOrNull ?: "Part ${parts.size + 1}", all.copyOfRange(pos, pos + n), colour)
            pos += n
        }
        if (parts.isEmpty()) throw IllegalArgumentException("No solids in this CAD file")
        // CAD files are Z-up like the bed; drop it onto the middle of it.
        return HoloLoader.onBed(HoloModel(name, file, parts))
    }
}
