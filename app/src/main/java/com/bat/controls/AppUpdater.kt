package com.bat.controls

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed class UpdateCheckResult {
    object UpToDate : UpdateCheckResult()
    data class UpdateAvailable(val tagName: String, val apkUrl: String) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Checks GitHub Releases for BAT Controls and installs APK updates via PackageInstaller.
 */
object AppUpdater {

    const val ACTION_INSTALL_RESULT = "com.bat.controls.ACTION_INSTALL_RESULT"
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/BAT-Software-Solutions/BATControls/releases/latest"

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteTag)
        val currentParts = parseVersionParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').map { it.toIntOrNull() ?: 0 }
    }

    fun checkLatestRelease(currentVersion: String, callback: (UpdateCheckResult) -> Unit) {
        Thread {
            val result = try {
                val conn = (URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    connectTimeout = 10_000
                    readTimeout = 10_000
                }
                val code = conn.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    UpdateCheckResult.Error("GitHub returned HTTP $code")
                } else {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name", "")
                    if (tagName.isEmpty()) {
                        UpdateCheckResult.Error("Invalid release metadata")
                    } else if (!isNewerVersion(tagName, currentVersion)) {
                        UpdateCheckResult.UpToDate
                    } else {
                        val assets = json.optJSONArray("assets")
                        var apkUrl: String? = null
                        if (assets != null) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.optJSONObject(i) ?: continue
                                val name = asset.optString("name", "")
                                if (name.endsWith(".apk", ignoreCase = true)) {
                                    apkUrl = asset.optString("browser_download_url", "")
                                    if (apkUrl.isNotEmpty()) break
                                }
                            }
                        }
                        if (apkUrl.isNullOrEmpty()) {
                            UpdateCheckResult.Error("No APK found in latest release")
                        } else {
                            UpdateCheckResult.UpdateAvailable(tagName, apkUrl)
                        }
                    }
                }
            } catch (e: Exception) {
                UpdateCheckResult.Error(e.message ?: "Network error")
            }
            callback(result)
        }.start()
    }

    fun downloadAndInstall(context: Context, apkUrl: String, onError: (String) -> Unit) {
        Thread {
            var session: PackageInstaller.Session? = null
            try {
                val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 60_000
                }
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    onError("Download failed (HTTP ${conn.responseCode})")
                    return@Thread
                }

                val installer = context.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL
                )
                val sessionId = installer.createSession(params)
                session = installer.openSession(sessionId)

                conn.inputStream.use { input ->
                    session.openWrite("bat_controls_update.apk", 0, -1).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }

                val resultIntent = Intent(ACTION_INSTALL_RESULT).setPackage(context.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_MUTABLE
                    } else {
                        0
                    }
                val pendingIntent = PendingIntent.getBroadcast(context, 100, resultIntent, flags)
                session.commit(pendingIntent.intentSender)
                session.close()
                session = null
            } catch (e: Exception) {
                try {
                    session?.abandon()
                } catch (_: Exception) {
                }
                onError(e.message ?: "Update failed")
            }
        }.start()
    }
}
