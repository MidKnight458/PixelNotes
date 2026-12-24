package com.midknight.pixelnotes.features.updates.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.midknight.pixelnotes.BuildConfig
import java.io.File

interface AppUpdatePlatformBridge {
    fun getInstalledVersion(): String
    fun canRequestPackageInstalls(): Boolean
    fun openInstallUnknownAppsSettings(): Boolean
    fun launchApkInstaller(apkFile: File): Boolean
    fun openExternalUrl(url: String): Boolean
    fun isOnline(): Boolean
}

class AndroidAppUpdatePlatformBridge(
    context: Context,
    private val fallbackVersion: String = BuildConfig.VERSION_NAME
) : AppUpdatePlatformBridge {
    private val appContext = context.applicationContext

    override fun getInstalledVersion(): String {
        return try {
            val packageManager = appContext.packageManager
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(appContext.packageName, 0)
            }
            packageInfo.versionName?.takeIf { it.isNotBlank() } ?: fallbackVersion
        } catch (_: Exception) {
            fallbackVersion
        }
    }

    override fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                appContext.packageManager.canRequestPackageInstalls()
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    override fun openInstallUnknownAppsSettings(): Boolean {
        return try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun launchApkInstaller(apkFile: File): Boolean {
        return try {
            val authority = "${appContext.packageName}.fileprovider"
            val apkUri = FileProvider.getUriForFile(appContext, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            appContext.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun openExternalUrl(url: String): Boolean {
        if (!GitHubUpdateService.isTrustedGitHubUrl(url)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun isOnline(): Boolean {
        return try {
            val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val activeNetwork = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }
}
