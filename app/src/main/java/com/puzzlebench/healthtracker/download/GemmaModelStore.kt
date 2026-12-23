package com.puzzlebench.healthtracker.download

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The on-device Gemma model file (LiteRT-LM format) and its download.
 *
 * The file is about 2.5 GB, so it is never bundled and never fetched without the user asking. It is
 * downloaded from a public Hugging Face repository into app storage, resuming a partial file if the
 * connection drops, and it only counts as ready when it has exactly the expected size.
 */
class GemmaModelStore(
    private val dir: File,
    private val url: String = MODEL_URL,
    private val expectedSize: Long = MODEL_SIZE_BYTES,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    val file = File(dir, FILE_NAME)
    private val partial = File(dir, "$FILE_NAME.part")
    private var job: Job? = null

    private val _state = MutableStateFlow<ModelState>(if (isReady()) ModelState.Ready else ModelState.NotDownloaded)
    val state: StateFlow<ModelState> = _state.asStateFlow()

    fun isReady(): Boolean = file.isFile && file.length() == expectedSize

    /** Starts the download in the background; does nothing if it is running or the model is already here. */
    fun download() {
        if (job?.isActive == true || isReady()) return
        job = scope.launch { downloadNow() }
    }

    /** Stops a running download. The partial file stays so the next download resumes it. */
    fun cancel() {
        job?.cancel()
        job = null
        _state.value = if (isReady()) ModelState.Ready else ModelState.NotDownloaded
    }

    fun delete() {
        cancel()
        file.delete()
        partial.delete()
        _state.value = ModelState.NotDownloaded
    }

    /** Downloads until done or failed, then leaves the result in [state]. Cancelling the caller stops it. */
    suspend fun downloadNow() = withContext(Dispatchers.IO) {
        dir.mkdirs()
        var have = if (partial.isFile) partial.length() else 0L
        if (have > expectedSize) {
            partial.delete()
            have = 0
        }
        if (dir.usableSpace < expectedSize - have + SPARE_BYTES) {
            _state.value = ModelState.Failed(DownloadFailure.Storage)
            return@withContext
        }
        _state.value = ModelState.Downloading(have, expectedSize)

        var connection: HttpURLConnection? = null
        try {
            if (have < expectedSize) {
                connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    if (have > 0) setRequestProperty("Range", "bytes=$have-")
                }
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                    _state.value = ModelState.Failed(DownloadFailure.Network)
                    return@withContext
                }
                // A server that ignores the Range header sends the whole file again.
                val resumed = code == HttpURLConnection.HTTP_PARTIAL
                if (!resumed) have = 0
                connection.inputStream.use { input ->
                    FileOutputStream(partial, resumed).use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        var sinceReport = 0L
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            have += n
                            sinceReport += n
                            if (sinceReport >= REPORT_EVERY_BYTES) {
                                sinceReport = 0
                                _state.value = ModelState.Downloading(have, expectedSize)
                            }
                        }
                    }
                }
            }
            if (partial.length() != expectedSize) {
                // Wrong size: a truncated or different file. Start over next time.
                partial.delete()
                _state.value = ModelState.Failed(DownloadFailure.Network)
                return@withContext
            }
            file.delete()
            if (partial.renameTo(file)) {
                _state.value = ModelState.Ready
            } else {
                _state.value = ModelState.Failed(DownloadFailure.Storage)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            _state.value = ModelState.Failed(DownloadFailure.Network)
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val FILE_NAME = "gemma-4-E2B-it.litertlm"
        const val MODEL_URL =
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm"
        const val MODEL_SIZE_BYTES = 2_481_831_936L

        private const val TIMEOUT_MS = 30_000
        private const val BUFFER_BYTES = 64 * 1024
        private const val REPORT_EVERY_BYTES = 1L * 1024 * 1024
        private const val SPARE_BYTES = 200L * 1024 * 1024

        @Volatile
        private var instance: GemmaModelStore? = null

        /** One store for the whole app, so a download keeps going while screens come and go. */
        fun get(context: Context): GemmaModelStore =
            instance ?: synchronized(this) {
                instance ?: GemmaModelStore(File(context.applicationContext.filesDir, "models")).also { instance = it }
            }
    }
}
