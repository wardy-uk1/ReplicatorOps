package dev.vantara.replicatorops.wallpaper

import android.app.WallpaperManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.res.ResourcesCompat
import dev.vantara.replicatorops.R
import java.io.File

/** Setting Display Matrix art as the wallpaper, or saving it to the gallery. */
object DisplayMatrix {

    /**
     * Pixel size to draw at: the whole screen this app is on. Phones always get a
     * portrait image; tablets and open foldables get the way up they're held now.
     */
    fun targetSize(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
        val large = context.resources.configuration.smallestScreenWidthDp >= 600
        return if (large) w to h else minOf(w, h) to maxOf(w, h)
    }

    /** Antonio, the app's LCARS font, for drawing on a plain Android canvas. */
    fun typeface(context: Context): Typeface =
        runCatching { ResourcesCompat.getFont(context, R.font.antonio) }.getOrNull()
            ?: Typeface.create("sans-serif-condensed", Typeface.NORMAL)

    /** Xiaomi, Redmi and POCO phones (HyperOS / MIUI) often keep their own lock screen. */
    val ownLockScreen: Boolean
        get() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

    /** Sets the home and/or lock screen. Run off the main thread. */
    fun apply(context: Context, home: Bitmap?, lock: Bitmap?) {
        val wm = WallpaperManager.getInstance(context)
        check(wm.isWallpaperSupported && wm.isSetWallpaperAllowed) { "This device doesn't let apps change the wallpaper" }
        if (home != null && lock != null && home === lock) {
            wm.setBitmap(home, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
            return
        }
        home?.let { wm.setBitmap(it, null, true, WallpaperManager.FLAG_SYSTEM) }
        lock?.let { wm.setBitmap(it, null, true, WallpaperManager.FLAG_LOCK) }
    }

    /** Android 9 and older need storage permission to save to the gallery. */
    val galleryNeedsPermission: Boolean get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    /** Saves a PNG to Pictures/Replicator Ops. Run off the main thread. */
    fun saveToGallery(context: Context, bitmap: Bitmap, name: String) {
        val file = "$name.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Replicator Ops")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Couldn't create the picture")
            try {
                resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    ?: error("Couldn't write the picture")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Replicator Ops")
            dir.mkdirs()
            val out = File(dir, file)
            out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            MediaScannerConnection.scanFile(context, arrayOf(out.absolutePath), arrayOf("image/png"), null)
        }
    }
}
