package com.muhex.mumu

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.view.View
import android.widget.Toast

/**
 * LaunchApp: Utility object to handle application launching with security checks
 * and smooth icon-origin reveal animations.
 */
object LaunchApp {

    fun launch(context: Context, app: AppModel, sourceView: View? = null) {
        val uniqueId = AppRepository.getInstance(context).getAppUniqueId(app)

        val prefs = context.getSharedPreferences("locked_prefs", Context.MODE_PRIVATE)
        val lockedApps = prefs.getStringSet("locked_apps", emptySet()) ?: emptySet()

        if (lockedApps.contains(uniqueId)) {
            AppAuthenticator(context).authenticate { isSuccess ->
                if (isSuccess) {
                    addToRecents(context, uniqueId)
                    executeLaunch(context, app, sourceView)
                } else {
                    Toast.makeText(context, "${app.label} is locked", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            addToRecents(context, uniqueId)
            executeLaunch(context, app, sourceView)
        }
    }

    private fun addToRecents(context: Context, appId: String) {
        val prefs = context.getSharedPreferences("recents_prefs", Context.MODE_PRIVATE)
        val recentsString = prefs.getString("recent_apps_list", "") ?: ""
        val recentsList = if (recentsString.isEmpty()) mutableListOf() else recentsString.split(",").toMutableList()
        
        // Remove if already exists to move to top
        recentsList.remove(appId)
        // Add to the beginning
        recentsList.add(0, appId)
        
        // Keep only the last 10
        val limitedList = recentsList.take(10)
        prefs.edit().putString("recent_apps_list", limitedList.joinToString(",")).apply()
    }

    private fun executeLaunch(context: Context, app: AppModel, sourceView: View?) {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val optionsBundle = sourceView?.takeIf { it.width > 0 && it.height > 0 }?.let { view ->
            try {
                ActivityOptions.makeClipRevealAnimation(view, 0, 0, view.width, view.height).toBundle()
            } catch (_: Exception) {
                null
            }
        }
        try {
            val componentName = ComponentName(app.packageName, app.className)
            launcherApps.startMainActivity(componentName, app.userHandle, null, optionsBundle)
        } catch (e: Exception) {
            Toast.makeText(context, "Error launching ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }
}
