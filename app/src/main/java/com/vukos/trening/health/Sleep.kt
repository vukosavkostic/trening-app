package com.vukos.trening.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * San iz Health Connect (sat ili aplikacija za san ga upisuju tamo). Samo citanje trajanja prosle noci;
 * nista se ne cuva u bazi aplikacije. Dozvola je posebna od koraka, pa koraci rade i bez nje.
 */
object Sleep {
    val permissions = setOf(HealthPermission.getReadPermission(SleepSessionRecord::class))

    suspend fun granted(ctx: Context): Boolean = runCatching {
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions().containsAll(permissions)
    }.getOrDefault(false)

    /** Minuti sna koji se zavrsio izmedju juce u 18 h i danas u 14 h; null ako nema zapisa ili citanje ne uspe. */
    suspend fun lastNightMinutes(ctx: Context, today: LocalDate = LocalDate.now()): Int? = runCatching {
        val zone = ZoneId.systemDefault()
        val from = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
        val to = today.atTime(14, 0).atZone(zone).toInstant()
        val recs = HealthConnectClient.getOrCreate(ctx)
            .readRecords(ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(from, to))).records
        // Vise aplikacija moze upisati istu noc: uzima se najduzi zapis po aplikaciji, ne zbir svih.
        recs.groupBy { it.metadata.dataOrigin.packageName }
            .maxOfOrNull { (_, r) -> r.sumOf { Duration.between(it.startTime, it.endTime).toMinutes() } }
            ?.toInt()?.takeIf { it > 0 }
    }.getOrNull()
}
