package com.example.auto

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Snapshot of Android 15+ native parked-app readiness checks computed locally on the device.
 */
data class CarAutoDiagnostics(
    val androidAutoInstalled: Boolean,
    val androidAutoVersion: String?,
    val supportsParkedAppsOs: Boolean,
    val carLauncherResolvable: Boolean,
    val hasGameCategory: Boolean,
    val isIgnoringBatteryOptimizations: Boolean,
    val installerPackage: String?,
    val installerLabel: String,
    val androidVersionLabel: String
) {
    val allParkedChecksPassed: Boolean
        get() = androidAutoInstalled && supportsParkedAppsOs && carLauncherResolvable && hasGameCategory
}

object CarAutoDiagnosticsHelper {

    const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
    const val PLAY_STORE_PACKAGE = "com.android.vending"
    private const val CAR_LAUNCHER_CATEGORY = "android.intent.category.CAR_LAUNCHER"
    private const val ANDROID_15_API = 35

    fun collect(context: Context): CarAutoDiagnostics {
        val pm = context.packageManager
        val pkgName = context.packageName

        val autoVersion = getPackageVersion(pm, ANDROID_AUTO_PACKAGE)
        val carLauncherOk = canResolveActivity(
            pm = pm,
            packageName = pkgName,
            category = CAR_LAUNCHER_CATEGORY
        )
        val hasGameCat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.applicationInfo.category == ApplicationInfo.CATEGORY_GAME
        } else {
            false
        }
        val installerPkg = getInstallerPackage(pm, pkgName)
        val release = Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString()

        val powerManager = context.getSystemService(PowerManager::class.java)
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(pkgName) ?: false

        return CarAutoDiagnostics(
            androidAutoInstalled = autoVersion != null,
            androidAutoVersion = autoVersion,
            supportsParkedAppsOs = Build.VERSION.SDK_INT >= ANDROID_15_API,
            carLauncherResolvable = carLauncherOk,
            hasGameCategory = hasGameCat,
            isIgnoringBatteryOptimizations = ignoringBattery,
            installerPackage = installerPkg,
            installerLabel = formatInstallerLabel(installerPkg),
            androidVersionLabel = "Android $release (API ${Build.VERSION.SDK_INT})"
        )
    }

    fun openAndroidAutoAppInfo(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", ANDROID_AUTO_PACKAGE, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openOwnAppSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun getPackageVersion(pm: PackageManager, targetPackage: String): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(targetPackage, PackageManager.PackageInfoFlags.of(0)).versionName
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(targetPackage, 0).versionName
            }
        }.getOrNull()
    }

    private fun canResolveActivity(
        pm: PackageManager,
        packageName: String,
        category: String
    ): Boolean {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(category)
            .setPackage(packageName)
        return runCatching {
            val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            matches.isNotEmpty()
        }.getOrDefault(false)
    }

    private fun getInstallerPackage(pm: PackageManager, packageName: String): String? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(packageName)
            }
        }.getOrNull()
    }

    private fun formatInstallerLabel(installerPkg: String?): String = when {
        installerPkg == null -> "Direct / ADB"
        installerPkg == PLAY_STORE_PACKAGE -> "Google Play Store"
        installerPkg == "com.android.shell" -> "ADB"
        installerPkg.contains("packageinstaller", ignoreCase = true) -> "Files / Direct APK"
        installerPkg.contains("files", ignoreCase = true) -> "Files / Direct APK"
        installerPkg.contains("filemanager", ignoreCase = true) -> "Files / Direct APK"
        else -> installerPkg.substringAfterLast('.')
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }
}
