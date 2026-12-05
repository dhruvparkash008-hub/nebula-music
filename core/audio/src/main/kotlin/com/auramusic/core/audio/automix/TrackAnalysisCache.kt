package com.auramusic.core.audio.automix

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thread-safe in-memory + disk cache for AutoMix [TrackAnalysis] results using org.json.
 */
@Singleton
class TrackAnalysisCache @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val mutex = Mutex()
    private val memory = object : LinkedHashMap<String, TrackAnalysis>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TrackAnalysis>?): Boolean = size > 64
    }
    private val cacheDir by lazy {
        File(context.cacheDir, "automix_analysis").apply { mkdirs() }
    }

    suspend fun get(trackId: String): TrackAnalysis? = mutex.withLock {
        memory[trackId]?.let { return@withLock it }
        withContext(Dispatchers.IO) {
            val file = File(cacheDir, "${trackId.hashCode()}.json")
            if (!file.exists()) return@withContext null
            runCatching {
                decode(JSONObject(file.readText())).also {
                    if (it.trackId == trackId) memory[trackId] = it
                }
            }.getOrNull()
        }
    }

    suspend fun put(analysis: TrackAnalysis) = mutex.withLock {
        memory[analysis.trackId] = analysis
        withContext(Dispatchers.IO) {
            val file = File(cacheDir, "${analysis.trackId.hashCode()}.json")
            runCatching { file.writeText(encode(analysis).toString()) }
        }
    }

    private fun encode(a: TrackAnalysis): JSONObject = JSONObject().apply {
        put("trackId", a.trackId)
        put("durationMs", a.durationMs)
        put("sampleRateHz", a.sampleRateHz)
        put("bpm", a.bpm.toDouble())
        put("beatIntervalSec", a.beatIntervalSec.toDouble())
        put("beatConfidence", a.beatConfidence.toDouble())
        put("audibleStartSec", a.audibleStartSec.toDouble())
        put("audibleEndSec", a.audibleEndSec.toDouble())
        put("integratedRmsDb", a.integratedRmsDb.toDouble())
        put("mixOutCueSec", a.mixOutCueSec.toDouble())
        put("mixInCueSec", a.mixInCueSec.toDouble())
        put("vocalActivityMask", JSONArray(a.vocalActivityMask.map { it.toDouble() }))
    }

    private fun decode(o: JSONObject): TrackAnalysis {
        val maskArr = o.optJSONArray("vocalActivityMask")
        val mask = buildList {
            if (maskArr != null) {
                for (i in 0 until maskArr.length()) add(maskArr.optDouble(i, 0.0).toFloat())
            }
        }
        return TrackAnalysis(
            trackId = o.getString("trackId"),
            durationMs = o.optLong("durationMs", 0L),
            sampleRateHz = o.optInt("sampleRateHz", 11025),
            bpm = o.optDouble("bpm", 0.0).toFloat(),
            beatIntervalSec = o.optDouble("beatIntervalSec", 0.0).toFloat(),
            beatConfidence = o.optDouble("beatConfidence", 0.0).toFloat(),
            audibleStartSec = o.optDouble("audibleStartSec", 0.0).toFloat(),
            audibleEndSec = o.optDouble("audibleEndSec", 0.0).toFloat(),
            integratedRmsDb = o.optDouble("integratedRmsDb", -14.0).toFloat(),
            vocalActivityMask = mask,
            mixOutCueSec = o.optDouble("mixOutCueSec", 0.0).toFloat(),
            mixInCueSec = o.optDouble("mixInCueSec", 0.0).toFloat()
        )
    }
}
