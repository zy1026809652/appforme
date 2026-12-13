package com.findx9pro.telemetry.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.findx9pro.telemetry.core.database.entity.CalibrationEntity
import com.findx9pro.telemetry.core.database.entity.CapabilitySnapshotEntity
import com.findx9pro.telemetry.core.database.entity.MetricRegistryEntity
import com.findx9pro.telemetry.core.database.entity.TelemetrySampleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TelemetryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetrics(items: List<MetricRegistryEntity>)

    @Query("SELECT * FROM metric_registry ORDER BY metric_id ASC")
    fun observeAllMetrics(): Flow<List<MetricRegistryEntity>>

    @Query("SELECT COUNT(*) FROM metric_registry")
    suspend fun countMetrics(): Int

    @Query("UPDATE metric_registry SET is_pinned_summary = :pinned WHERE metric_id = :metricId")
    suspend fun setPinned(metricId: String, pinned: Boolean)

    @Query("UPDATE metric_registry SET is_hidden_by_user = :hidden WHERE metric_id = :metricId")
    suspend fun setHidden(metricId: String, hidden: Boolean)

    @Insert
    suspend fun insertSample(sample: TelemetrySampleEntity)

    @Query("SELECT COUNT(*) FROM telemetry_samples")
    fun observeSampleCount(): Flow<Long>

    @Query("SELECT * FROM telemetry_samples ORDER BY timestamp_utc_ms DESC LIMIT :limit")
    suspend fun getRecentSamples(limit: Int): List<TelemetrySampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalibration(profile: CalibrationEntity)

    @Query("SELECT * FROM calibration_profiles")
    fun observeCalibrations(): Flow<List<CalibrationEntity>>

    @Insert
    suspend fun insertCapabilitySnapshot(snapshot: CapabilitySnapshotEntity): Long

    @Query("SELECT * FROM device_capability_snapshots ORDER BY captured_utc_ms DESC LIMIT 20")
    fun observeCapabilitySnapshots(): Flow<List<CapabilitySnapshotEntity>>
}
