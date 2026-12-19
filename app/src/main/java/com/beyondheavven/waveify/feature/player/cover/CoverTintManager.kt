package com.beyondheavven.waveify.feature.player.cover

import android.content.Context
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.beyondheavven.waveify.core.color.CoverColorExtractor
import com.beyondheavven.waveify.core.color.CoverTint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Accent colours of the current track's cover. Android only decodes a tiny bitmap through
 * Coil; picking the colours is done by the shared [CoverColorExtractor].
 */
object CoverTintManager {

    private const val TAG = "CoverTintManager"
    private const val SAMPLE_SIZE = 48

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var currentUrl: String? = null

    private val _tint = MutableStateFlow(CoverTint.Default)
    val tint: StateFlow<CoverTint> = _tint.asStateFlow()

    fun update(context: Context, coverUrl: String?) {
        if (coverUrl == currentUrl) return
        currentUrl = coverUrl
        job?.cancel()
        if (coverUrl.isNullOrEmpty()) {
            _tint.value = CoverTint.Default
            return
        }
        val appContext = context.applicationContext
        job = scope.launch {
            _tint.value = loadTint(appContext, coverUrl) ?: CoverTint.Default
        }
    }

    private suspend fun loadTint(context: Context, url: String): CoverTint? = try {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(SAMPLE_SIZE)
            .allowHardware(false)
            .build()
        val drawable = (context.imageLoader.execute(request) as? SuccessResult)?.drawable
        if (drawable == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                val bitmap = drawable.toBitmap(SAMPLE_SIZE, SAMPLE_SIZE)
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                CoverColorExtractor.extract(pixels)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Unable to read cover colours: ${e.message}")
        null
    }
}
