package dev.weatherapp.data

import android.content.SharedPreferences
import androidx.core.content.edit
import dev.weatherapp.data.remote.GitHubClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A newer version than the installed one: [url] downloads its APK (or opens the release page). */
data class AppUpdate(val version: String, val url: String)

sealed interface UpdateCheck {
    data object Latest : UpdateCheck
    data class Available(val update: AppUpdate) : UpdateCheck
    data object Failed : UpdateCheck
}

/** Version names like "1.2.0", "v1.2.0" or "1.2.0-debug". Pure, unit-tested. */
object Versions {
    fun clean(v: String) = v.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')

    private fun parts(v: String) = clean(v).split('.').map { it.toIntOrNull() ?: 0 }

    /** Whether [remote] is a later version than [local]. */
    fun isNewer(remote: String, local: String): Boolean {
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}

/**
 * "Is there a newer version?" against the latest GitHub release of [repo]. Asks at most once a day
 * (unless forced from settings) and remembers the answer, so the home screen can show it offline.
 */
class Updates(
    private val client: GitHubClient,
    private val prefs: SharedPreferences,
    private val repo: String,
    private val installed: String,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _available = MutableStateFlow(stored())
    val available: StateFlow<AppUpdate?> = _available.asStateFlow()

    suspend fun check(force: Boolean = false): UpdateCheck {
        if (!force && now() - prefs.getLong(CHECKED_AT, 0) < DAY_MS) return _available.value?.let(UpdateCheck::Available) ?: UpdateCheck.Latest
        val release = try {
            client.latestRelease(repo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return UpdateCheck.Failed
        }
        val update = release?.takeIf { !it.draft && !it.prerelease && Versions.isNewer(it.tag, installed) }?.let { r ->
            AppUpdate(Versions.clean(r.tag), r.assets.firstOrNull { it.name.endsWith(".apk") }?.url ?: r.page)
        }
        prefs.edit {
            putLong(CHECKED_AT, now())
            if (update == null) remove(VERSION).remove(URL) else putString(VERSION, update.version).putString(URL, update.url)
        }
        _available.value = update
        return update?.let(UpdateCheck::Available) ?: UpdateCheck.Latest
    }

    /** The remembered update, unless it has been installed since. */
    private fun stored(): AppUpdate? {
        val v = prefs.getString(VERSION, null) ?: return null
        val url = prefs.getString(URL, null) ?: return null
        return AppUpdate(v, url).takeIf { Versions.isNewer(v, installed) }
    }

    private companion object {
        const val CHECKED_AT = "checked_at"
        const val VERSION = "version"
        const val URL = "url"
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
