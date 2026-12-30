package app.houseremote.tvapps

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/**
 * Takes the links from remotes. It has no window and finishes at once, so by itself it pauses what is playing on the TV
 * only for a moment. Any app on the TV can start it too, with any link.
 */
class LinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (val request = intent.dataString?.let(::readLink)) {
            is OpenApp -> open(request.id)
            OpenPictureSettings -> openPictureSettings()
            is ListApps -> scheduleList(request)
            null -> {}
        }
        finish()
    }

    private fun open(id: String) {
        // Without the flag, an app that was opened by a link into another of its screens gets its first screen on top.
        // With it, Android also closes the screens that the app wants closed when it is started again.
        val start =
            packageManager.getLeanbackLaunchIntentForPackage(id)?.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            if (start != null) return startActivity(start)
        } catch (_: SecurityException) {
            // Only the system may open this app, so it counts as missing.
        }
        Toast.makeText(applicationContext, R.string.not_installed, Toast.LENGTH_LONG).show()
    }

    /** Android's own settings for TVs have no page for the picture. Unless the maker added one, all settings open. */
    private fun openPictureSettings() =
        try {
            openSettings(Settings.ACTION_DISPLAY_SETTINGS)
        } catch (_: ActivityNotFoundException) {
            openSettings(Settings.ACTION_SETTINGS)
        }

    /** In their own task and not the link's, so that a second link shows them again and makes no second copy. */
    private fun openSettings(action: String) = startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
