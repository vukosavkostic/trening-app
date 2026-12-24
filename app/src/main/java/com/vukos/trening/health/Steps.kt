package com.vukos.trening.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.LocalDate
import java.time.ZoneId

/**
 * Koraci iz Health Connect (Samsung Health, Google Fit i druge aplikacije ih upisuju tamo).
 * Samo citanje broja koraka po danu; nista se ne cuva u bazi aplikacije.
 */
object Steps {
    val permissions = setOf(HealthPermission.getReadPermission(StepsRecord::class))

    fun available(ctx: Context) = runCatching { HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE }.getOrDefault(false)

    suspend fun granted(ctx: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions().containsAll(permissions)
    }.getOrDefault(false)

    /**
     * Koraci za dan, null ako citanje ne uspe. Zbir Health Connect-a racuna samo aplikacije sa liste prioriteta,
     * pa se uzima i zbir svake aplikacije posebno (npr. Samsung Health) i prikazuje veci broj, bez sabiranja izvora.
     */
    suspend fun forDay(ctx: Context, day: LocalDate): Long? = runCatching {
        val zone = ZoneId.systemDefault()
        val range = TimeRangeFilter.between(day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant())
        val client = HealthConnectClient.getOrCreate(ctx)
        val total = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), range))[StepsRecord.COUNT_TOTAL] ?: 0L
        val perApp = mutableMapOf<String, Long>()
        var token: String? = null
        do {
            val page = client.readRecords(ReadRecordsRequest(StepsRecord::class, range, pageSize = 5000, pageToken = token))
            page.records.forEach { perApp.merge(it.metadata.dataOrigin.packageName, it.count, Long::plus) }
            token = page.pageToken
        } while (token != null)
        maxOf(total, perApp.values.maxOrNull() ?: 0L)
    }.getOrNull()
}
