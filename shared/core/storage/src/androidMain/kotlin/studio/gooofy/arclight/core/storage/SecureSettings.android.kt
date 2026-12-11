package studio.gooofy.arclight.core.storage

import android.content.Context
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings

fun secureSettings(context: Context): Settings =
    SharedPreferencesSettings(context.getSharedPreferences("arclight_credentials", Context.MODE_PRIVATE))
