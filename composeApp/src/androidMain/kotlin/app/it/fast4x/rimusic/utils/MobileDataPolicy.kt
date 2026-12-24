package app.it.fast4x.rimusic.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.it.fast4x.rimusic.enums.AudioQualityFormat
import app.it.fast4x.rimusic.enums.ImageQualityFormat
import app.it.fast4x.rimusic.enums.MobileDataMode

object MobileDataPolicy {
    enum class ConnectionType {
        Offline,
        Wifi,
        MobileData,
        Ethernet,
        Other,
    }

    fun mode(context: Context): MobileDataMode =
        context.preferences.getEnum(mobileDataModeKey, MobileDataMode.Automatic)

    fun connectionType(context: Context): ConnectionType {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return ConnectionType.Offline
        val network = manager.activeNetwork ?: return ConnectionType.Offline
        val capabilities = manager.getNetworkCapabilities(network) ?: return ConnectionType.Other
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.Wifi
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionType.MobileData
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectionType.Ethernet
            else -> ConnectionType.Other
        }
    }

    fun isMobileData(context: Context): Boolean = connectionType(context) == ConnectionType.MobileData

    fun isMeteredNetwork(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return manager.isActiveNetworkMetered
    }

    fun appliesToCurrentNetwork(context: Context): Boolean =
        isMobileData(context)

    fun isDataSaverActive(context: Context): Boolean =
        appliesToCurrentNetwork(context) && mode(context) == MobileDataMode.DataSaver

    fun effectiveAudioQuality(
        context: Context,
        configured: AudioQualityFormat,
        connectionMetered: Boolean = isMeteredNetwork(context),
    ): AudioQualityFormat {
        // These modes are explicitly for mobile data. A metered Wi-Fi network must
        // continue to use the user's normal Wi-Fi quality settings.
        if (!isMobileData(context)) return configured
        return when (mode(context)) {
            MobileDataMode.DataSaver -> AudioQualityFormat.Low
            MobileDataMode.HighQuality -> AudioQualityFormat.High
            MobileDataMode.Automatic -> when {
                !connectionMetered && !isMeteredNetwork(context) -> configured
                configured == AudioQualityFormat.Low ||
                    context.preferences.getBoolean(isConnectionMeteredEnabledKey, false) -> AudioQualityFormat.Low
                else -> AudioQualityFormat.Medium
            }
        }
    }

    fun effectiveImageQuality(
        context: Context,
        configured: ImageQualityFormat,
    ): ImageQualityFormat {
        if (!appliesToCurrentNetwork(context)) return configured
        return when (mode(context)) {
            MobileDataMode.DataSaver -> ImageQualityFormat.Low
            MobileDataMode.HighQuality -> ImageQualityFormat.High
            MobileDataMode.Automatic -> when {
                !isMeteredNetwork(context) -> configured
                configured == ImageQualityFormat.Low ||
                    context.preferences.getBoolean(isConnectionMeteredEnabledKey, false) -> ImageQualityFormat.Low
                else -> ImageQualityFormat.Medium
            }
        }
    }

    fun allowAutomaticDownloads(context: Context): Boolean = !isDataSaverActive(context)

    fun allowAnimatedArtwork(context: Context): Boolean = !isDataSaverActive(context)

    fun homeFeedPageLimit(context: Context, forcedRefresh: Boolean): Int =
        if (isDataSaverActive(context)) 1 else if (forcedRefresh) 2 else 1
}
