package io.github.lector81.suplus

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import io.github.lector81.suplus.core.compareVersions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Current : UpdateState
    data class Available(val version: String) : UpdateState
    data class Downloading(val version: String, val percent: Int) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Nowe wersje z wydan na GitHubie. Android instaluje aktualizacje tylko wtedy, gdy plik jest podpisany tym samym kluczem co dzialajaca
 * aplikacja, wiec podmieniony plik zostanie odrzucony.
 */
class Updater(private val context: Context, private val scope: CoroutineScope) {
    private val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val flow: StateFlow<UpdateState> get() = state

    private class Release(val version: String, val url: String)
    private var found: Release? = null
    private val busy get() = state.value is UpdateState.Checking || state.value is UpdateState.Downloading

    fun check(quiet: Boolean = false) {
        if (busy) return
        state.value = UpdateState.Checking
        scope.launch {
            state.value = try {
                val r = withContext(Dispatchers.IO) { latest() }
                if (r != null && compareVersions(r.version, BuildConfig.VERSION_NAME) > 0) {
                    found = r
                    UpdateState.Available(r.version)
                } else UpdateState.Current
            } catch (e: Exception) {
                if (quiet) UpdateState.Idle else UpdateState.Failed(e.message ?: "Nie udało się sprawdzić wersji.")
            }
        }
    }

    fun install() {
        val r = found ?: return check()
        if (busy) return
        state.value = UpdateState.Downloading(r.version, 0)
        scope.launch {
            state.value = try {
                val file = withContext(Dispatchers.IO) { download(r) }
                val uri = FileProvider.getUriForFile(context, context.packageName + ".pliki", file)
                context.startActivity(
                    Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                UpdateState.Available(r.version)
            } catch (e: Exception) {
                UpdateState.Failed("Nie udało się pobrać aktualizacji.")
            }
        }
    }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("User-Agent", "Suplus/" + BuildConfig.VERSION_NAME)
    }

    private fun latest(): Release? {
        val c = open("https://api.github.com/repos/${BuildConfig.REPO}/releases/latest")
        try {
            when (val code = c.responseCode) {
                200 -> Unit
                404 -> throw IOException("Brak publicznych wydań na GitHubie.")
                else -> throw IOException("GitHub odpowiedział kodem $code.")
            }
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            val assets = o.getJSONArray("assets")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.getString("name") == BuildConfig.PLIK) return Release(o.getString("tag_name").removePrefix("v"), a.getString("browser_download_url"))
            }
            return null
        } finally {
            c.disconnect()
        }
    }

    private fun download(r: Release): File {
        val dir = File(context.cacheDir, "aktualizacja").apply { mkdirs() }
        val file = File(dir, "Suplus.apk")
        val c = open(r.url)
        try {
            if (c.responseCode != 200) throw IOException("kod ${c.responseCode}")
            val total = c.contentLengthLong
            c.inputStream.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(65536)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) state.value = UpdateState.Downloading(r.version, (done * 100 / total).toInt())
                    }
                    if (total > 0 && done != total) throw IOException("plik niepełny")
                }
            }
            return file
        } finally {
            c.disconnect()
        }
    }
}
