package studio.gooofy.arclight.android.player

import android.content.Context
import android.net.ConnectivityManager

fun isOnMobileData(context: Context): Boolean =
    context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: false
