package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface AppUpdateCheckState {
    data object Idle : AppUpdateCheckState
    data object Checking : AppUpdateCheckState
    data class UpToDate(val currentVersion: String) : AppUpdateCheckState
    data class UpdateAvailable(
        val latestVersion: String,
        val releaseNotes: String,
        val downloadUrl: String
    ) : AppUpdateCheckState
    data class Error(val message: String) : AppUpdateCheckState
}

object AppUpdateHelper {

    fun currentVersionLabel(): String =
        "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    fun normalizeRepoSlug(rawInput: String): String {
        val trimmed = rawInput.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .trim('/')
        val parts = trimmed.split('/').filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
    }

    suspend fun checkGitHubRelease(rawRepoSlug: String): AppUpdateCheckState =
        withContext(Dispatchers.IO) {
            val slug = normalizeRepoSlug(rawRepoSlug)
            if (slug.isEmpty()) {
                return@withContext AppUpdateCheckState.Error(
                    "أدخل رابط أو اسم المستودع أولاً بصيغة: اسم_المستخدم/اسم_المشروع"
                )
            }

            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://api.github.com/repos/$slug/releases/latest")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "ProSales-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = connection.responseCode
                if (code == 404) {
                    return@withContext AppUpdateCheckState.UpToDate(BuildConfig.VERSION_NAME)
                }
                if (code !in 200..299) {
                    return@withContext AppUpdateCheckState.Error("تعذر الاتصال بخدمة التحديثات (رمز $code)")
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val htmlUrl = json.optString("html_url", "https://github.com/$slug/releases")
                val notes = json.optString("body", "").trim()

                var apkUrl = ""
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val dl = asset.optString("browser_download_url", "")
                        if (dl.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = dl
                            break
                        }
                    }
                }
                val finalDownloadUrl = apkUrl.ifBlank { htmlUrl }

                val isNewer = isRemoteTagNewer(tag, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
                if (isNewer) {
                    AppUpdateCheckState.UpdateAvailable(
                        latestVersion = tag.ifBlank { "إصدار جديد" },
                        releaseNotes = notes,
                        downloadUrl = finalDownloadUrl
                    )
                } else {
                    AppUpdateCheckState.UpToDate(BuildConfig.VERSION_NAME)
                }
            } catch (e: Exception) {
                AppUpdateCheckState.Error("تعذر التحقق من الإنترنت: ${e.localizedMessage ?: "خطأ اتصال"}")
            } finally {
                connection?.disconnect()
            }
        }

    fun openExternalUrl(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    fun openPlayStoreUpdate(context: Context) {
        val pkg = context.packageName
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        }.onFailure {
            openExternalUrl(context, "https://play.google.com/store/apps/details?id=$pkg")
        }
    }

    private fun isRemoteTagNewer(tag: String, localVersion: String, localBuild: Int): Boolean {
        val numbersInTag = Regex("\\d+").findAll(tag).mapNotNull { it.value.toIntOrNull() }.toList()
        if (numbersInTag.isEmpty()) return false
        val localNums = Regex("\\d+").findAll(localVersion).mapNotNull { it.value.toIntOrNull() }.toList()
        // Support tags like prosales-v1-12 where last number is build run_number
        if (tag.contains("prosales-v1-", ignoreCase = true) && numbersInTag.size >= 2) {
            val remoteRun = numbersInTag.last()
            return remoteRun > localBuild
        }
        val maxLen = maxOf(numbersInTag.size, localNums.size)
        for (i in 0 until maxLen) {
            val r = numbersInTag.getOrElse(i) { 0 }
            val l = localNums.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }
}
