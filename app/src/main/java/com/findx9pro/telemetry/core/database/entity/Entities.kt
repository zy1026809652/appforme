package com.findx9pro.telemetry.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "telemetry_samples",
    indices = [
        Index(value = ["metric_id", "timestamp_utc_ms"]),
        Index(value = ["timestamp_mono_ns"])
    ]
)
data class TelemetrySampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "metric_id") val metricId: String,
    @ColumnInfo(name = "timestamp_mono_ns") val timestampMonoNs: Long,
    @ColumnInfo(name = "timestamp_utc_ms") val timestampUtcMs: Long,
    @ColumnInfo(name = "value_json") val valueJson: String,
    @ColumnInfo(name = "tier_tag") val tierTag: String,
    @ColumnInfo(name = "source_api") val sourceApi: String,
    @ColumnInfo(name = "accuracy_level") val accuracyLevel: Int = 3,
    @ColumnInfo(name = "calibration_applied") val calibrationApplied: Boolean = false
)

@Entity(tableName = "metric_registry")
data class MetricRegistryEntity(
    @PrimaryKey @ColumnInfo(name = "metric_id") val metricId: String,
    @ColumnInfo(name = "module_id") val moduleId: Int,
    @ColumnInfo(name = "module_name") val moduleName: String,
    val title: String,
    @ColumnInfo(name = "default_tier") val defaultTier: String,
    @ColumnInfo(name = "source_api") val sourceApi: String,
    @ColumnInfo(name = "precision_note") val precisionNote: String,
    @ColumnInfo(name = "availability_status") val availabilityStatus: String,
    @ColumnInfo(name = "unavailable_reason") val unavailableReason: String? = null,
    @ColumnInfo(name = "is_pinned_summary") val isPinnedSummary: Boolean = false,
    @ColumnInfo(name = "is_hidden_by_user") val isHiddenByUser: Boolean = false
)

@Entity(tableName = "calibration_profiles")
data class CalibrationEntity(
    @PrimaryKey @ColumnInfo(name = "profile_key") val profileKey: String,
    @ColumnInfo(name = "params_json") val paramsJson: String,
    @ColumnInfo(name = "reference_device") val referenceDevice: String,
    @ColumnInfo(name = "updated_utc_ms") val updatedUtcMs: Long
)

@Entity(tableName = "device_capability_snapshots")
data class CapabilitySnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "captured_utc_ms") val capturedUtcMs: Long,
    @ColumnInfo(name = "build_display") val buildDisplay: String,
    @ColumnInfo(name = "security_patch") val securityPatch: String,
    @ColumnInfo(name = "kernel_version") val kernelVersion: String,
    @ColumnInfo(name = "shizuku_granted") val shizukuGranted: Boolean,
    @ColumnInfo(name = "manifest_json") val manifestJson: String
)

@Entity(
    tableName = "daily_aggregates",
    primaryKeys = ["day_key", "metric_id"]
)
data class DailyAggregateEntity(
    @ColumnInfo(name = "day_key") val dayKey: String,
    @ColumnInfo(name = "metric_id") val metricId: String,
    @ColumnInfo(name = "sample_count") val sampleCount: Int,
    @ColumnInfo(name = "min_val") val minVal: Double?,
    @ColumnInfo(name = "max_val") val maxVal: Double?,
    @ColumnInfo(name = "avg_val") val avgVal: Double?,
    @ColumnInfo(name = "sum_val") val sumVal: Double?,
    @ColumnInfo(name = "extra_json") val extraJson: String? = null
)
