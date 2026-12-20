package studio.gooofy.arclight.android.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

fun isOnMobileData(context: Context): Boolean {
    val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
}
