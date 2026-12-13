package com.findx9pro.telemetry.core.export

import android.content.Context
import com.findx9pro.telemetry.core.database.dao.TelemetryDao
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataExportEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TelemetryDao
) {
    suspend fun exportSamplesCsv(limit: Int = 5000): File {
        val samples = dao.getRecentSamples(limit)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "findx9pro_telemetry_samples.csv")
        val sb = StringBuilder()
        sb.appendLine("id,metric_id,timestamp_mono_ns,timestamp_utc_ms,tier_tag,source_api,accuracy_level,calibration_applied,value_json")
        samples.forEach { s ->
            val safeJson = s.valueJson.replace("\"", "\"\"")
            val safeSource = s.sourceApi.replace("\"", "\"\"")
            sb.appendLine("${s.id},${s.metricId},${s.timestampMonoNs},${s.timestampUtcMs},${s.tierTag},\"$safeSource\",${s.accuracyLevel},${s.calibrationApplied},\"$safeJson\"")
        }
        file.writeText(sb.toString())
        return file
    }
}
