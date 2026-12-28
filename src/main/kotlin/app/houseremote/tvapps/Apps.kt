package app.houseremote.tvapps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import okio.Buffer
import okio.ByteString

private const val ICON_SIZE = 192
private const val ICON_QUALITY = 90

/**
 * Icons stay in memory until the garbage collector runs. By itself it runs late, and 100 apps then take well over 100
 * MB for a moment, on TVs with 1 or 2 GB in all.
 */
private const val APPS_PER_GC = 10

/** The apps with a place on the TV's home screen, without this one. */
fun Context.appsOnTv(): List<ListedApp> {
    val homeScreens = packageManager.activitiesOf(Intent.CATEGORY_HOME).map { it.activityInfo.packageName }.toSet()
    val painter = IconPainter()
    return packageManager
        .activitiesOf(Intent.CATEGORY_LEANBACK_LAUNCHER)
        .distinctBy { it.activityInfo.packageName }
        .filter { it.activityInfo.packageName != packageName }
        .mapIndexed { index, app ->
            if (index % APPS_PER_GC == 0) Runtime.getRuntime().gc()
            val icon = app.icon(packageManager)?.let(painter::paint) ?: ByteString.EMPTY
            val id = app.activityInfo.packageName
            ListedApp(id, app.loadLabel(packageManager).toString(), icon, id in homeScreens)
        }
}

private fun PackageManager.activitiesOf(category: String) =
    queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)

/** The app's icon in its highest resolution. Null when it has none, or it cannot be read. */
private fun ResolveInfo.icon(packages: PackageManager): Drawable? =
    try {
        packages
            .getResourcesForApplication(activityInfo.applicationInfo)
            .getDrawableForDensity(iconResource, DisplayMetrics.DENSITY_XXXHIGH, null)
    } catch (_: Resources.NotFoundException) {
        null
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

/** Draws icons on one reused bitmap and saves them as WebP. */
private class IconPainter {
    private val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)

    fun paint(icon: Drawable): ByteString {
        bitmap.eraseColor(Color.TRANSPARENT)
        if (icon is AdaptiveIconDrawable) {
            // The whole square, as Google Play shows it. The layers go on for a quarter beyond each of its sides.
            for (layer in listOfNotNull(icon.background, icon.foreground)) layer.paintAt(-ICON_SIZE / 4, -ICON_SIZE / 4)
        } else {
            // In its own shape, as big as fits.
            val longest = maxOf(icon.intrinsicWidth, icon.intrinsicHeight)
            if (longest <= 0) icon.paintAt(0, 0)
            else
                icon.paintAt(
                    (ICON_SIZE - ICON_SIZE * icon.intrinsicWidth / longest) / 2,
                    (ICON_SIZE - ICON_SIZE * icon.intrinsicHeight / longest) / 2,
                )
        }
        val file = Buffer()
        @Suppress("DEPRECATION") // its newer name needs Android 11
        bitmap.compress(Bitmap.CompressFormat.WEBP, ICON_QUALITY, file.outputStream())
        return file.readByteString()
    }

    /** Leaves [left] free on the left and right, and [top] above and below. Negative goes beyond the edges. */
    private fun Drawable.paintAt(left: Int, top: Int) {
        setBounds(left, top, ICON_SIZE - left, ICON_SIZE - top)
        draw(canvas)
    }
}
