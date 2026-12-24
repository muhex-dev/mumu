package com.muhex.mumu

import android.content.Context
import android.content.pm.LauncherApps
import android.os.UserManager
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.request.Options

/**
 * A custom Coil Fetcher that loads app icons from the system given an [AppModel].
 */
class AppIconFetcher(
    context: Context,
    private val appModel: AppModel
) : Fetcher {

    private val appContext = context.applicationContext

    override suspend fun fetch(): FetchResult {
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
        val densityDpi = appContext.resources.displayMetrics.densityDpi

        val icon = try {
            val activityList = launcherApps.getActivityList(appModel.packageName, appModel.userHandle)
            val activity = activityList.find { it.name == appModel.className } ?: activityList.firstOrNull()
            activity?.getIcon(densityDpi)
        } catch (_: Exception) {
            null
        } ?: appContext.packageManager.defaultActivityIcon

        return DrawableResult(
            drawable = icon,
            isSampled = false,
            dataSource = DataSource.DISK
        )
    }

    class Factory(context: Context) : Fetcher.Factory<AppModel> {
        private val appContext = context.applicationContext
        override fun create(data: AppModel, options: Options, imageLoader: ImageLoader): Fetcher {
            return AppIconFetcher(appContext, data)
        }
    }

    class IconKeyer(context: Context) : Keyer<AppModel> {
        private val userManager =
            context.applicationContext.getSystemService(Context.USER_SERVICE) as UserManager

        override fun key(data: AppModel, options: Options): String {
            val serial = try {
                userManager.getSerialNumberForUser(data.userHandle)
            } catch (_: Exception) {
                data.userHandle.hashCode().toLong()
            }
            return "app_icon:${data.packageName}/${data.className}@$serial:${data.lastUpdated}"
        }
    }
}
