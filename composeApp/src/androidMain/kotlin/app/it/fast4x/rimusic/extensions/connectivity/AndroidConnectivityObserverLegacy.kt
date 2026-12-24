package app.it.fast4x.rimusic.extensions.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.getSystemService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class AndroidConnectivityObserverLegacy(context: Context) {
    private val connectivityManager = context.getSystemService<ConnectivityManager>()!!
    private val handler = Handler(Looper.getMainLooper())

    private val _networkStatus = Channel<Boolean>(Channel.CONFLATED)
    val networkStatus = _networkStatus.receiveAsFlow()
    private var lastReportedStatus: Boolean? = null

    private fun isValidated(network: Network): Boolean =
        connectivityManager.getNetworkCapabilities(network)
            ?.let { capabilities ->
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            } == true

    private val publishUnavailable = Runnable {
        lastReportedStatus = false
        _networkStatus.trySend(false)
    }

    private val refreshActiveNetwork = Runnable {
        val available = connectivityManager.activeNetwork?.let(::isValidated) == true
        if (available) {
            handler.removeCallbacks(publishUnavailable)
            if (lastReportedStatus != true) {
                lastReportedStatus = true
                _networkStatus.trySend(true)
            }
        } else if (lastReportedStatus != false) {
            // Wi-Fi/cellular handovers can briefly leave no validated default network.
            // Do not pause a buffered song unless the loss persists.
            handler.removeCallbacks(publishUnavailable)
            handler.postDelayed(publishUnavailable, 1_500L)
        }
    }

    private fun scheduleRefresh() {
        handler.removeCallbacks(refreshActiveNetwork)
        handler.removeCallbacks(publishUnavailable)
        handler.postDelayed(refreshActiveNetwork, 100L)
    }

    private val internetNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            super.onAvailable(network)
            scheduleRefresh()
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            super.onCapabilitiesChanged(network, capabilities)
            scheduleRefresh()
        }

        override fun onLost(network: Network) {
            super.onLost(network)
            scheduleRefresh()
        }

        override fun onUnavailable() {
            super.onUnavailable()
            scheduleRefresh()
        }
    }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            connectivityManager.registerDefaultNetworkCallback(internetNetworkCallback)
        } else {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, internetNetworkCallback)
        }
        val initialStatus = connectivityManager.activeNetwork?.let(::isValidated) == true
        lastReportedStatus = initialStatus
        _networkStatus.trySend(initialStatus)
    }

    fun unregister() {
        handler.removeCallbacks(refreshActiveNetwork)
        handler.removeCallbacks(publishUnavailable)
        connectivityManager.unregisterNetworkCallback(internetNetworkCallback)
    }
}
