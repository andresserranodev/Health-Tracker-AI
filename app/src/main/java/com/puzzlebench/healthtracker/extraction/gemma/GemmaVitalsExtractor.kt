package com.puzzlebench.healthtracker.extraction.gemma

import android.graphics.Bitmap
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.puzzlebench.healthtracker.domain.ExtractionResult
import com.puzzlebench.healthtracker.domain.ExtractionStrategy
import com.puzzlebench.healthtracker.domain.VitalsExtractor
import com.puzzlebench.healthtracker.download.GemmaModelStore
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Reads the monitor with Gemma 4 E2B running on the device through LiteRT-LM, the runtime behind
 * Google AI Edge Gallery. It needs the model file from [GemmaModelStore]; until the user has
 * downloaded it, it answers [ExtractionResult.Unsupported] so the next extractor runs.
 *
 * The engine is created for each photo and closed right after: the model takes gigabytes of memory
 * and photos are rare.
 */
class GemmaVitalsExtractor(
    private val store: GemmaModelStore,
    private val cacheDir: File,
) : VitalsExtractor {

    private val lock = Mutex()

    override suspend fun extract(bitmap: Bitmap): ExtractionResult = lock.withLock {
        if (!store.isReady()) return ExtractionResult.Unsupported
        val jpeg = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }.toByteArray()
        // Engine calls block, and an engine must stay on one thread, so keep them in one withContext.
        withContext(Dispatchers.IO) {
            var engine: Engine? = null
            try {
                engine = createEngine(store.file.absolutePath)
                engine.createConversation(
                    ConversationConfig(
                        samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0),
                    ),
                ).use { conversation ->
                    val reply = conversation.sendMessage(
                        Contents.of(Content.ImageBytes(jpeg), Content.Text(PROMPT)),
                    ).toString()
                    GemmaVitalsParser.parse(reply)?.let { ExtractionResult.Success(it, ExtractionStrategy.Gemma) }
                        ?: ExtractionResult.FailedWith("reply: ${reply.replace('\n', ' ').take(80)}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtractionResult.FailedWith("${e.javaClass.simpleName}: ${e.message}".take(90))
            } finally {
                engine?.close()
            }
        }
    }

    // Close is not called here: a second close, or close after a failed initialize, throws.
    override fun close() = Unit

    /** An initialised engine, trying the GPU for the image part first. Throws the last error if the model cannot load. */
    private fun createEngine(modelPath: String): Engine {
        var lastError: Exception? = null
        for (vision in listOf<() -> Backend>({ Backend.GPU() }, { Backend.CPU() })) {
            try {
                val engine = Engine(
                    EngineConfig(
                        modelPath = modelPath,
                        backend = Backend.CPU(),
                        visionBackend = vision(),
                        maxNumTokens = MAX_TOKENS,
                        maxNumImages = 1,
                        cacheDir = cacheDir.path,
                    ),
                )
                engine.initialize()
                return engine
            } catch (e: Exception) {
                // Try the next backend; an engine whose initialize threw must not be closed.
                lastError = e
            }
        }
        throw IllegalStateException("model failed to load: ${lastError?.message}".take(90), lastError)
    }

    private companion object {
        const val MAX_TOKENS = 2048
        const val PROMPT =
            "This is a photo of a blood pressure monitor. Read the three numbers on its display: " +
                "SYS (systolic, the top number), DIA (diastolic, the middle number) and " +
                "PULSE (pulse rate, the bottom number). Reply with only JSON in this form: " +
                "{\"sys\": 120, \"dia\": 80, \"ppm\": 72}. Use only the digits shown on the display."
    }
}
