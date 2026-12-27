package com.au.launcher.utils

import android.content.Context

object PackageUtils {
    fun installedPackages(context: Context): Set<String> =
        context.packageManager.getInstalledApplications(0).mapTo(hashSetOf()) { it.packageName }

    fun getPackageNameFromId(id: String): String {
        return id.replace('_', '.')
    }

    fun launchApp(context: Context, packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            context.startActivity(intent)
        }
    }

    fun getInstalledApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val apps = pm.getInstalledApplications(0)
        return apps.filter { 
            (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 
        }.map { 
            AppInfo(
                name = it.loadLabel(pm).toString(),
                packageName = it.packageName
            )
        }.sortedBy { it.name }
    }

    fun getAppVersionName(context: Context): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
}

data class AppInfo(val name: String, val packageName: String)
