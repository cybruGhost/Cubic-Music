package app.it.fast4x.rimusic

import android.app.Application
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.content.Context
import coil3.SingletonImageLoader
import coil3.ImageLoader

import app.kreate.android.R
import app.cubic.android.core.network.NetworkClientFactory
import app.cubic.android.core.network.Store
import app.cubic.android.core.utils.cipher.CipherDeobfuscator
import app.kreate.android.service.CubicPlaybackResolver
import app.it.fast4x.rimusic.notifications.AppAnnouncementNotifier
import app.it.fast4x.rimusic.service.modern.PlayerServiceModern
import app.it.fast4x.rimusic.service.MyDownloadHelper
import app.it.fast4x.rimusic.utils.CaptureCrash
import app.it.fast4x.rimusic.utils.FileLoggingTree
import app.it.fast4x.rimusic.utils.logDebugEnabledKey
import app.it.fast4x.rimusic.utils.preferences
import app.it.fast4x.rimusic.utils.ytCookieKey
import app.it.fast4x.rimusic.utils.ytDataSyncIdKey
import app.it.fast4x.rimusic.utils.ytVisitorDataKey
import it.fast4x.innertube.Innertube
import it.fast4x.innertube.utils.NewPipeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

class MainApplication : Application(), SingletonImageLoader.Factory {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Install diagnostics before any network, database, or media initialization.
        // Otherwise an early startup failure never reaches Rescue Center.
        val dir = filesDir.resolve("logs").also { if (!it.exists()) it.mkdir() }
        val runtimeLogFile = File(dir, "Cubic-Music_log.txt").also {
            if (!it.exists()) it.createNewFile()
        }
        Thread.setDefaultUncaughtExceptionHandler(CaptureCrash(dir.absolutePath, packageName))
        Timber.uprootAll()
        Timber.plant(Timber.DebugTree())
        Timber.plant(FileLoggingTree(runtimeLogFile) {
            preferences.getBoolean(logDebugEnabledKey, false)
        })
        reportPreviousProcessExit()

        //DatabaseInitializer()
        Dependencies.init(this)
        CipherDeobfuscator.initialize(this)
        NetworkClientFactory.configure(proxy = null, cacheDir = cacheDir)
        NewPipeUtils.init {
            NetworkClientFactory.getClient()
        }
        Store.initialize(this)
        initializeYouTubeSession()
        CubicPlaybackResolver.initialize(this)

        createNotificationChannels()

        AppAnnouncementNotifier.maybeShow(this)
        AppAnnouncementNotifier.scheduleBackgroundChecks(this)
        prewarmPlaybackResolver()
    }

    private fun reportPreviousProcessExit() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val activityManager = getSystemService(ActivityManager::class.java) ?: return
            val marker = getSharedPreferences("process_exit_diagnostics", MODE_PRIVATE)
            val lastReportedAt = marker.getLong("last_reported_at", 0L)
            val previous = activityManager
                .getHistoricalProcessExitReasons(packageName, 0, 4)
                .filter { it.timestamp > lastReportedAt }
                .maxByOrNull { it.timestamp } ?: return
            val reason = when (previous.reason) {
                ApplicationExitInfo.REASON_CRASH -> "JAVA_CRASH"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
                ApplicationExitInfo.REASON_ANR -> "ANR"
                ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
                ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
                else -> "OTHER(${previous.reason})"
            }
            Timber.w(
                "Previous Cubic process exit reason=%s status=%d importance=%d time=%d",
                reason,
                previous.status,
                previous.importance,
                previous.timestamp,
            )
            marker.edit().putLong("last_reported_at", previous.timestamp).apply()
        }.onFailure { Timber.w(it, "Could not read the previous process exit reason") }
    }

    private fun prewarmPlaybackResolver() {
        applicationScope.launch {
            // Let the first frame and local database work settle before warming the player
            // config, cipher state, visitor identity, and token provider together.
            delay(3_500L)
            runCatching {
                withContext(Dispatchers.IO) {
                    CubicPlaybackResolver.prewarm()
                }
            }.onSuccess {
                Timber.d("Cubic playback resolver pre-warmed")
            }.onFailure {
                Timber.w(it, "Playback resolver pre-warm skipped; on-demand generation will be used")
            }
        }
    }

    private fun initializeYouTubeSession() {
        val savedCookie = preferences.getString(ytCookieKey, "").orEmpty()
        if (savedCookie.isBlank()) return

        Innertube.cookie = savedCookie
        Innertube.visitorData = preferences.getString(ytVisitorDataKey, "").orEmpty()
            .ifBlank { Innertube.DEFAULT_VISITOR_DATA }
        Innertube.dataSyncId = preferences.getString(ytDataSyncIdKey, "").orEmpty()
            .ifBlank { null }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Channel for music player
            val playerChannel = NotificationChannel(
                PlayerServiceModern.NotificationChannelId,
                applicationContext.getString(R.string.player),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = applicationContext.getString(R.string.player)
                setShowBadge(false)
            }

            // Channel for sleep timer
            val sleepTimerChannel = NotificationChannel(
                PlayerServiceModern.SleepTimerNotificationChannelId,
                applicationContext.getString(R.string.sleep_timer),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = applicationContext.getString(R.string.sleep_timer)
                setShowBadge(false)
            }

            // Channel for downloads
            val downloadChannel = NotificationChannel(
                MyDownloadHelper.DOWNLOAD_NOTIFICATION_CHANNEL_ID,
                applicationContext.getString(R.string.download),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = applicationContext.getString(R.string.download)
                setShowBadge(false)
            }

            val announcementChannel = NotificationChannel(
                AppAnnouncementNotifier.CHANNEL_ID,
                applicationContext.getString(R.string.app_announcements_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = applicationContext.getString(R.string.app_announcements_channel_description)
                setShowBadge(true)
            }

            notificationManager.createNotificationChannels(
                listOf(playerChannel, sleepTimerChannel, downloadChannel, announcementChannel)
            )
        }
    }

    override fun newImageLoader(context: Context): ImageLoader {
        return if (Dependencies.isInitialized) {
            app.kreate.android.me.knighthat.coil.ImageCacheFactory.LOADER
        } else {
            ImageLoader.Builder(context).build()
        }
    }



}

object Dependencies {
    lateinit var application: MainApplication
        private set

    val isInitialized: Boolean
        get() = ::application.isInitialized

    internal fun init(application: MainApplication) {

        this.application = application
    }
}
