package com.yywspace.anethack

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.edit
import androidx.core.net.toUri
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object AppUpdateChecker {
    private const val RELEASES_URL =
        "https://api.github.com/repos/yywSpace/ANetHack/releases?per_page=100"
    private const val RELEASES_PAGE_URL = "https://github.com/yywSpace/ANetHack/releases"
    private const val PREFS_NAME = "update_check"
    private const val KEY_LAST_AUTO_CHECK = "lastAutoCheckAt"
    private const val KEY_LAST_PROMPTED = "lastPromptedVersion"
    private const val KEY_AVAILABLE_VERSION = "availableVersion"
    private const val AUTO_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
    @Volatile
    private var checking = false
    @Volatile
    private var showingDialog = false

    fun checkAutomatically(activity: Activity) = check(activity, manual = false)

    fun checkManually(activity: Activity, onFinished: () -> Unit = {}) {
        val cached = readAvailableRelease(activity)
        if (cached != null) {
            val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            showUpdateDialog(activity, cached) {
                prefs.edit { putString(KEY_LAST_PROMPTED, cached.versionName) }
            }
            onFinished()
            return
        }
        check(activity, manual = true, onFinished)
    }

    fun availableUpdateVersion(context: Context): String? = readAvailableRelease(context)?.versionName

    private fun readAvailableRelease(context: Context): RemoteRelease? {
        val current = AppVersion.parse(BuildConfig.VERSION_NAME) ?: return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val versionName = prefs.getString(KEY_AVAILABLE_VERSION, null) ?: return null
        val version = AppVersion.parse(versionName) ?: return null
        if (version <= current) return null
        return RemoteRelease(
            version = version,
            versionName = versionName
        )
    }

    private fun check(activity: Activity, manual: Boolean, onFinished: () -> Unit = {}) {
        if (checking) return
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!manual) {
            val now = System.currentTimeMillis()
            if (now - prefs.getLong(KEY_LAST_AUTO_CHECK, 0L) < AUTO_CHECK_INTERVAL_MS) {
                return
            }
            prefs.edit { putLong(KEY_LAST_AUTO_CHECK, now) }
        }
        checking = true
        if (manual) {
            Toast.makeText(activity, R.string.update_checking, Toast.LENGTH_SHORT).show()
        }

        Thread {
            val result = runCatching { fetchReleases() }
            activity.runOnUiThread {
                checking = false
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                result.fold(
                    onSuccess = { releases ->
                        handleReleases(activity, prefs, manual, releases)
                    },
                    onFailure = {
                        if (manual) {
                            Toast.makeText(
                                activity,
                                R.string.update_check_failed,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
                onFinished()
            }
        }.start()
    }

    private fun handleReleases(
        activity: Activity,
        prefs: SharedPreferences,
        manual: Boolean,
        releases: List<RemoteRelease>
    ) {
        val current = AppVersion.parse(BuildConfig.VERSION_NAME)
        if (current == null) {
            if (manual) {
                Toast.makeText(activity, R.string.update_check_failed, Toast.LENGTH_SHORT).show()
            }
            return
        }

        val candidate = releases.asSequence().filter { it.version > current }.maxByOrNull { it.version }
        if (candidate == null) {
            prefs.edit {
                remove(KEY_AVAILABLE_VERSION)
            }
            if (manual) {
                Toast.makeText(activity, R.string.update_latest, Toast.LENGTH_SHORT).show()
            }
            return
        }
        prefs.edit {
            putString(KEY_AVAILABLE_VERSION, candidate.versionName)
        }

        val alreadyPrompted = prefs.getString(KEY_LAST_PROMPTED, null) == candidate.versionName
        if (!manual && alreadyPrompted) return
        showUpdateDialog(activity, candidate) {
            prefs.edit { putString(KEY_LAST_PROMPTED, candidate.versionName) }
        }
    }

    private fun showUpdateDialog(activity: Activity, release: RemoteRelease, onShown: () -> Unit) {
        if (showingDialog) return
        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.update_available_title)
            .setMessage(
                activity.getString(
                    R.string.update_available_message,
                    BuildConfig.VERSION_NAME,
                    release.versionName
                )
            )
            .setPositiveButton(R.string.update_open_release) { _, _ ->
                runCatching {
                    activity.startActivity(
                        Intent(Intent.ACTION_VIEW, RELEASES_PAGE_URL.toUri())
                    )
                }
            }
            .setNegativeButton(R.string.update_later, null)
            .create()
        dialog.setOnDismissListener { showingDialog = false }
        showingDialog = true
        runCatching { dialog.show() }
            .onSuccess { onShown() }
            .onFailure { showingDialog = false }
    }

    private fun fetchReleases(): List<RemoteRelease> {
        val connection = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "ANetHack-UpdateChecker")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IOException("GitHub API returned HTTP ${connection.responseCode}")
            }
            val json = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parseReleases(JSONArray(json))
        } finally {
            connection.disconnect()
        }
    }

    private fun parseReleases(array: JSONArray): List<RemoteRelease> {
        val releases = mutableListOf<RemoteRelease>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optBoolean("draft")) continue
            val versionName = obj.optString("tag_name").removePrefix("v")
            val version = AppVersion.parse(versionName) ?: continue
            releases += RemoteRelease(
                version = version,
                versionName = versionName
            )
        }
        return releases
    }

    private data class RemoteRelease(
        val version: AppVersion,
        val versionName: String
    )
}

internal data class AppVersion(
    val nativeVersion: List<Int>,
    val appVersion: List<Int>,
    val preNumber: Int?
) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        compareParts(nativeVersion, other.nativeVersion).let { if (it != 0) return it }
        compareParts(appVersion, other.appVersion).let { if (it != 0) return it }
        return when {
            preNumber == null && other.preNumber != null -> 1
            preNumber != null && other.preNumber == null -> -1
            else -> (preNumber ?: 0).compareTo(other.preNumber ?: 0)
        }
    }

    companion object {
        private val PATTERN = Regex(
            """^v?(\d+)\.(\d+)\.(\d+)-app(\d+)\.(\d+)\.(\d+)(?:-pre(\d+))?$"""
        )

        fun parse(text: String): AppVersion? {
            val match = PATTERN.matchEntire(text.trim()) ?: return null
            val groups = match.groupValues
            return AppVersion(
                nativeVersion = listOf(groups[1].toInt(), groups[2].toInt(), groups[3].toInt()),
                appVersion = listOf(groups[4].toInt(), groups[5].toInt(), groups[6].toInt()),
                preNumber = groups[7].toIntOrNull()
            )
        }

        private fun compareParts(a: List<Int>, b: List<Int>): Int {
            for (i in a.indices) {
                val result = a[i].compareTo(b[i])
                if (result != 0) return result
            }
            return 0
        }
    }
}
