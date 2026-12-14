package jr.brian.home.jarn

import android.app.Activity
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Display
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import jr.brian.home.data.ShizukuManager
import jr.brian.jarnfe.shell.JarnScreenActivity
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Makes Jarn FE follow the top screen's volume on the AYN Thor.
 *
 * The Thor plays an app with a window on the bottom screen at the bottom screen's volume, so a
 * two-screen launcher sits on the wrong slider. While a Jarn window is showing on the top screen,
 * this copies the media volume to AYN's bottom-screen setting, and puts the player's own bottom
 * level back afterwards. Writing that setting needs Shizuku; without it nothing changes.
 */
@Singleton
class ThorVolumeMirror @Inject constructor(
    @ApplicationContext private val context: Context,
    private val shizuku: ShizukuManager,
) : Application.ActivityLifecycleCallbacks {

    private val audio = context.getSystemService(AudioManager::class.java)
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private val onTop = HashSet<Activity>()
    private var mirroring = false
    private var askedPermission = false
    private var retries = 0

    private val volumeChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = copyTopToBottom()
    }

    /** Shizuku binds after the process starts, so a refused write is tried again for a while. */
    private val retry = Runnable { if (mirroring) copyTopToBottom() else restoreBottom() }

    /** Waits out an activity being recreated before giving the bottom screen its level back. */
    private val stop = Runnable {
        if (onTop.isNotEmpty() || !mirroring) return@Runnable
        mirroring = false
        context.unregisterReceiver(volumeChanged)
        retries = 0
        restoreBottom()
    }

    fun start(application: Application) {
        application.registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityStarted(activity: Activity) {
        if (activity !is JarnScreenActivity || activity.display?.displayId != Display.DEFAULT_DISPLAY) return
        onTop.add(activity)
        handler.removeCallbacks(stop)
        if (!mirroring) begin()
    }

    override fun onActivityStopped(activity: Activity) {
        if (!onTop.remove(activity) || onTop.isNotEmpty()) return
        handler.postDelayed(stop, STOP_DELAY_MS)
    }

    private fun begin() {
        if (bottomLevel() == null) return
        mirroring = true
        retries = 0
        shizuku.initialize()
        shizuku.checkShizukuPermission()
        if (!askedPermission && shizuku.isShizukuAvailable.value && !shizuku.isShizukuPermissionGranted.value) {
            askedPermission = true
            shizuku.requestPermission()
        }
        ContextCompat.registerReceiver(
            context,
            volumeChanged,
            IntentFilter(VOLUME_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        copyTopToBottom()
    }

    private fun copyTopToBottom() {
        val current = bottomLevel() ?: return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (max <= 0) return
        val target = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) * BOTTOM_MAX / max.toFloat()).roundToInt()
        // The first level seen is the player's own; it survives the process until put back.
        if (!prefs.contains(KEY_SAVED)) prefs.edit { putInt(KEY_SAVED, current) }
        if (current != target) write(target)
    }

    private fun restoreBottom() {
        if (!prefs.contains(KEY_SAVED)) return
        val saved = prefs.getInt(KEY_SAVED, BOTTOM_MAX)
        if (bottomLevel() == saved || write(saved)) prefs.edit { remove(KEY_SAVED) }
    }

    private fun write(level: Int): Boolean {
        handler.removeCallbacks(retry)
        val written = shizuku.putSystemSetting(KEY_BOTTOM, level.toString())
        if (written) {
            retries = 0
        } else if (retries < MAX_RETRIES) {
            retries++
            handler.postDelayed(retry, RETRY_MS)
        } else {
            Log.w(TAG, "Could not set the bottom screen volume; is Shizuku running?")
        }
        return written
    }

    /** Null where the firmware has no separate bottom-screen volume. */
    private fun bottomLevel(): Int? =
        Settings.System.getInt(context.contentResolver, KEY_BOTTOM, -1).takeIf { it >= 0 }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    private companion object {
        const val TAG = "ThorVolumeMirror"
        const val PREFS = "thor_volume_mirror"
        const val KEY_SAVED = "bottom_level_before"
        const val KEY_BOTTOM = "secondary_screen_volume_level"
        const val VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        const val BOTTOM_MAX = 15
        const val STOP_DELAY_MS = 700L
        const val RETRY_MS = 1_000L
        const val MAX_RETRIES = 10
    }
}
