package com.pulsevault.app.data.healthconnect

import android.content.Context
import android.os.RemoteException
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import kotlin.math.roundToInt
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.pulsevault.app.data.HealthDataSource
import com.pulsevault.app.data.HealthSdkStatus
import com.pulsevault.app.model.BiometricMetric
import com.pulsevault.app.model.BloodPressureReading
import com.pulsevault.app.model.DailyBiometricSnapshot
import com.pulsevault.app.model.ExerciseSession
import com.pulsevault.app.model.HeartRateSample
import com.pulsevault.app.model.SleepSession
import com.pulsevault.app.model.SleepStage
import com.pulsevault.app.model.SleepStageType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import kotlin.reflect.KClass

/**
 * Health Connect implementation of [HealthDataSource].
 *
 * Guarantees:
 * - Deterministic SDK availability checks.
 * - Partial-permission tolerance: denied or failing record types evaluate to `null`
 *   without failing the entire snapshot read.
 * - On-demand execution on [ioDispatcher] with no background polling.
 */
class HealthConnectManager(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val includeSpo2AndBp: Boolean = com.pulsevault.app.BuildConfig.INCLUDE_SPO2_AND_BP
) : HealthDataSource {

    private val appContext: Context = context.applicationContext

    private val metricPermissions: Map<BiometricMetric, String> = buildMap {
        put(BiometricMetric.HEART_RATE, HealthPermission.getReadPermission(HeartRateRecord::class))
        put(BiometricMetric.RESTING_HEART_RATE, HealthPermission.getReadPermission(RestingHeartRateRecord::class))
        put(BiometricMetric.SLEEP, HealthPermission.getReadPermission(SleepSessionRecord::class))
        put(BiometricMetric.STEPS, HealthPermission.getReadPermission(StepsRecord::class))
        put(BiometricMetric.EXERCISE, HealthPermission.getReadPermission(ExerciseSessionRecord::class))
        if (includeSpo2AndBp) {
            put(BiometricMetric.SPO2, HealthPermission.getReadPermission(OxygenSaturationRecord::class))
            put(BiometricMetric.BLOOD_PRESSURE, HealthPermission.getReadPermission(BloodPressureRecord::class))
        }
    }

    override fun checkSdkStatus(): HealthSdkStatus {
        return when (HealthConnectClient.getSdkStatus(appContext, PROVIDER_PACKAGE_NAME)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthSdkStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthSdkStatus.UPDATE_REQUIRED
            else -> HealthSdkStatus.UNAVAILABLE
        }
    }

    override fun requiredPermissions(): Set<String> = metricPermissions.values.toSet()

    override fun metricPermissionMap(): Map<BiometricMetric, String> = metricPermissions

    override suspend fun getGrantedPermissions(): Result<Set<String>> = withContext(ioDispatcher) {
        val client = getClientOrNull()
            ?: return@withContext Result.failure(
                IllegalStateException("Health Connect SDK is not available.")
            )
        try {
            Result.success(client.permissionController.getGrantedPermissions())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun readDailySnapshot(date: LocalDate): Result<DailyBiometricSnapshot> =
        withContext(ioDispatcher) {
            val client = getClientOrNull()
                ?: return@withContext Result.failure(
                    IllegalStateException("Health Connect SDK is not available.")
                )

            try {
                val granted = client.permissionController.getGrantedPermissions()
                val zone = ZoneId.systemDefault()
                val startTime = date.atStartOfDay(zone).toInstant()
                val endTime = date.plusDays(1).atStartOfDay(zone).toInstant()
                val timeFilter = TimeRangeFilter.between(startTime, endTime)

                val heartRateSamples = readIfGranted(BiometricMetric.HEART_RATE, granted) {
                    readAllPages(client, HeartRateRecord::class, timeFilter)
                        .flatMap { record ->
                            record.samples.map { sample ->
                                HeartRateSample(
                                    timestamp = sample.time,
                                    bpm = sample.beatsPerMinute
                                )
                            }
                        }
                        .sortedBy { it.timestamp }
                }

                val restingHeartRateBpm = readIfGranted(BiometricMetric.RESTING_HEART_RATE, granted) {
                    readAllPages(client, RestingHeartRateRecord::class, timeFilter)
                        .maxByOrNull { it.time }
                        ?.beatsPerMinute
                }

                val sleepSessions = readIfGranted(BiometricMetric.SLEEP, granted) {
                    readAllPages(client, SleepSessionRecord::class, timeFilter)
                        .map { record ->
                            SleepSession(
                                startTime = record.startTime,
                                endTime = record.endTime,
                                totalDuration = clampNonNegative(
                                    Duration.between(record.startTime, record.endTime)
                                ),
                                stages = record.stages.map { stage ->
                                    SleepStage(
                                        startTime = stage.startTime,
                                        endTime = stage.endTime,
                                        stage = mapSleepStage(stage.stage)
                                    )
                                }
                            )
                        }
                        .sortedBy { it.startTime }
                }

                val stepsData: Pair<Long?, List<Long>>? = readIfGranted(BiometricMetric.STEPS, granted) {
                    val response = client.aggregate(
                        AggregateRequest(
                            metrics = setOf(StepsRecord.COUNT_TOTAL),
                            timeRangeFilter = timeFilter
                        )
                    )
                    val totalSteps = response[StepsRecord.COUNT_TOTAL]
                    val hourlyRaw = LongArray(24)
                    val stepRecords = try {
                        readAllPages(client, StepsRecord::class, timeFilter)
                    } catch (_: Exception) {
                        emptyList()
                    }
                    for (rec in stepRecords) {
                        val hour = rec.startTime.atZone(zone).hour.coerceIn(0, 23)
                        hourlyRaw[hour] += rec.count.coerceAtLeast(0L)
                    }
                    val rawSum = hourlyRaw.sum()
                    val cumulative = if (totalSteps != null && totalSteps > 0L) {
                        val out = MutableList(24) { 0L }
                        var running = 0L
                        val scale = if (rawSum > 0L) totalSteps.toDouble() / rawSum.toDouble() else 0.0
                        for (h in 0 until 24) {
                            running += hourlyRaw[h]
                            out[h] = if (rawSum > 0L) {
                                (running * scale).toLong().coerceAtMost(totalSteps)
                            } else {
                                ((totalSteps * (h + 1)) / 24L)
                            }
                        }
                        if (out.isNotEmpty()) out[out.lastIndex] = totalSteps
                        out
                    } else {
                        emptyList()
                    }
                    totalSteps to cumulative
                }
                val stepsCount = stepsData?.first
                val hourlyCumulativeSteps = stepsData?.second.orEmpty()

                val exerciseSessions = readIfGranted(BiometricMetric.EXERCISE, granted) {
                    readAllPages(client, ExerciseSessionRecord::class, timeFilter)
                        .map { record ->
                            ExerciseSession(
                                title = record.title?.takeIf { it.isNotBlank() },
                                exerciseType = mapExerciseType(record.exerciseType),
                                startTime = record.startTime,
                                endTime = record.endTime,
                                duration = clampNonNegative(
                                    Duration.between(record.startTime, record.endTime)
                                )
                            )
                        }
                        .sortedBy { it.startTime }
                }

                val spo2Percentage = readIfGranted(BiometricMetric.SPO2, granted) {
                    readAllPages(client, OxygenSaturationRecord::class, timeFilter)
                        .maxByOrNull { it.time }
                        ?.percentage
                        ?.value
                }

                val bloodPressureReadings = readIfGranted(BiometricMetric.BLOOD_PRESSURE, granted) {
                    readAllPages(client, BloodPressureRecord::class, timeFilter)
                        .map { record ->
                            BloodPressureReading(
                                timestamp = record.time,
                                systolicMmHg = record.systolic.inMillimetersOfMercury,
                                diastolicMmHg = record.diastolic.inMillimetersOfMercury
                            )
                        }
                        .sortedBy { it.timestamp }
                }

                // Optional read-only hydration read; gracefully null if permission is not granted.
                val hydrationPermission = HealthPermission.getReadPermission(HydrationRecord::class)
                val hydrationMl: Int? = if (hydrationPermission in granted) {
                    try {
                        val response = client.aggregate(
                            AggregateRequest(
                                metrics = setOf(HydrationRecord.VOLUME_TOTAL),
                                timeRangeFilter = timeFilter
                            )
                        )
                        response[HydrationRecord.VOLUME_TOTAL]?.inMilliliters?.roundToInt()
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }

                Result.success(
                    DailyBiometricSnapshot(
                        date = date,
                        heartRateSamples = heartRateSamples,
                        restingHeartRateBpm = restingHeartRateBpm,
                        sleepSessions = sleepSessions,
                        stepsCount = stepsCount,
                        exerciseSessions = exerciseSessions,
                        spo2Percentage = spo2Percentage,
                        bloodPressureReadings = bloodPressureReadings,
                        hourlyCumulativeSteps = hourlyCumulativeSteps,
                        hydrationMl = hydrationMl
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (checkSdkStatus() == HealthSdkStatus.AVAILABLE) {
            HealthConnectClient.getOrCreate(appContext, PROVIDER_PACKAGE_NAME)
        } else {
            null
        }
    }

    private suspend fun <T> readIfGranted(
        metric: BiometricMetric,
        granted: Set<String>,
        block: suspend () -> T
    ): T? {
        val permission = metricPermissions[metric] ?: return null
        if (permission !in granted) return null
        return try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: SecurityException) {
            null
        } catch (_: RemoteException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    private suspend fun <T : Record> readAllPages(
        client: HealthConnectClient,
        recordType: KClass<T>,
        timeRangeFilter: TimeRangeFilter
    ): List<T> {
        val collected = mutableListOf<T>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = recordType,
                    timeRangeFilter = timeRangeFilter,
                    pageToken = pageToken
                )
            )
            collected.addAll(response.records)
            pageToken = response.pageToken
        } while (!pageToken.isNullOrEmpty())
        return collected
    }

    private fun mapSleepStage(stage: Int): SleepStageType = when (stage) {
        SleepSessionRecord.STAGE_TYPE_AWAKE -> SleepStageType.AWAKE
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepStageType.SLEEPING
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageType.OUT_OF_BED
        SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStageType.LIGHT
        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
        SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> SleepStageType.AWAKE_IN_BED
        else -> SleepStageType.UNKNOWN
    }

    private fun mapExerciseType(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON -> "Badminton"
        ExerciseSessionRecord.EXERCISE_TYPE_BASEBALL -> "Baseball"
        ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> "Basketball"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Stationary Cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP -> "Boot Camp"
        ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> "Boxing"
        ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "Calisthenics"
        ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> "Dancing"
        ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
        ExerciseSessionRecord.EXERCISE_TYPE_EXERCISE_CLASS -> "Exercise Class"
        ExerciseSessionRecord.EXERCISE_TYPE_GUIDED_BREATHING -> "Guided Breathing"
        ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
        ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
        ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> "Pilates"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING -> "Rowing"
        ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing Machine"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill Running"
        ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING -> "Stair Climbing"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Strength Training"
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> "Stretching"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Open Water Swim"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL -> "Pool Swim"
        ExerciseSessionRecord.EXERCISE_TYPE_TENNIS -> "Tennis"
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Weightlifting"
        ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT -> "Workout"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
        else -> "Exercise (#$type)"
    }

    private fun clampNonNegative(duration: Duration): Duration =
        if (duration.isNegative) Duration.ZERO else duration

    companion object {
        const val PROVIDER_PACKAGE_NAME = "com.google.android.apps.healthdata"
    }
}
