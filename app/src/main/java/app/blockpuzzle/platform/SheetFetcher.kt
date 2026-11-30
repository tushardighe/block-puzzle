package app.blockpuzzle.platform

import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface FetchResult {
    data class Ok(val text: String) : FetchResult

    /** No connection, a timeout, or a server error. */
    data object Unreachable : FetchResult

    /** The address answered, but not with a sheet (a sign-in page, a missing sheet). */
    data object NotASheet : FetchResult
}

/** Downloads the settings tab. This is the app's only network call, and it sends nothing. */
object SheetFetcher {

    private const val TAG = "SheetFetcher"
    private const val TIMEOUT_MILLIS = 10_000
    private const val MAX_BYTES = 256 * 1024

    /** Blocking; call from a background thread. */
    fun fetch(url: String): FetchResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MILLIS
                readTimeout = TIMEOUT_MILLIS
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("Accept", "text/csv, text/plain")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = connection.responseCode
            if (code in 500..599) return FetchResult.Unreachable
            if (code != HttpURLConnection.HTTP_OK) return FetchResult.NotASheet
            if (connection.contentType.orEmpty().contains("html", ignoreCase = true)) return FetchResult.NotASheet

            val bytes = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    bytes.write(buffer, 0, read)
                    if (bytes.size() > MAX_BYTES) return FetchResult.NotASheet
                }
            }
            val text = bytes.toByteArray().decodeToString()
            if (text.trimStart(Char(0xFEFF), ' ', '\n', '\r', '\t').startsWith("<")) FetchResult.NotASheet else FetchResult.Ok(text)
        } catch (e: IOException) {
            Log.w(TAG, "Reading the sheet failed: $e")
            FetchResult.Unreachable
        } catch (e: RuntimeException) {
            Log.w(TAG, "Reading the sheet was refused: $e")
            FetchResult.NotASheet
        } finally {
            connection?.disconnect()
        }
    }
}
