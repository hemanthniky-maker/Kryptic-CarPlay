package com.example.auto

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Snapshot of Android Auto readiness checks computed locally on the device.
 */
data class CarAutoDiagnostics(
    val androidAutoInstalled: Boolean,
    val androidAutoVersion: String?,
    val carAppServiceResolvable: Boolean,
    val carLauncherResolvable: Boolean,
    val installerPackage: String?,
    val isPlayStoreInstaller: Boolean,
    val installerLabel: String,
    val androidVersionLabel: String
) {
    val allManifestChecksPassed: Boolean
        get() = carAppServiceResolvable && carLauncherResolvable

    val hasInstallerWarning: Boolean
        get() = !isPlayStoreInstaller
}

object CarAutoDiagnosticsHelper {

    const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
    const val PLAY_STORE_PACKAGE = "com.android.vending"
    private const val CAR_APP_SERVICE_ACTION = "androidx.car.app.CarAppService"
    private const val CAR_LAUNCHER_CATEGORY = "android.intent.category.CAR_LAUNCHER"

    fun collect(context: Context): CarAutoDiagnostics {
        val pm = context.packageManager
        val pkgName = context.packageName

        val autoVersion = getPackageVersion(pm, ANDROID_AUTO_PACKAGE)
        val carAppServiceOk = canResolveService(
            pm = pm,
            packageName = pkgName,
            action = CAR_APP_SERVICE_ACTION
        )
        val carLauncherOk = canResolveActivity(
            pm = pm,
            packageName = pkgName,
            category = CAR_LAUNCHER_CATEGORY
        )
        val installerPkg = getInstallerPackage(pm, pkgName)
        val isPlayStore = installerPkg == PLAY_STORE_PACKAGE
        val release = Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT.toString()

        return CarAutoDiagnostics(
            androidAutoInstalled = autoVersion != null,
            androidAutoVersion = autoVersion,
            carAppServiceResolvable = carAppServiceOk,
            carLauncherResolvable = carLauncherOk,
            installerPackage = installerPkg,
            isPlayStoreInstaller = isPlayStore,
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

    fun openPlayStore(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(PLAY_STORE_PACKAGE)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        if (launchIntent != null) {
            return runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }
        val marketFallback = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$ANDROID_AUTO_PACKAGE")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(marketFallback)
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

    private fun canResolveService(
        pm: PackageManager,
        packageName: String,
        action: String
    ): Boolean {
        val intent = Intent(action).setPackage(packageName)
        return runCatching {
            val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentServices(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentServices(intent, 0)
            }
            matches.isNotEmpty()
        }.getOrDefault(false)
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
