package com.vukos.trening.notion

import com.vukos.trening.TreningApp
import com.vukos.trening.i18n.tr

/** Ishod jednog slanja u Notion. */
enum class SyncOutcome { OK, RETRY, FAILED }

/** Jedno slanje izmena u Notion uz belezenje rezultata (zajednicko za Android i iOS). */
suspend fun runNotionSync(): SyncOutcome {
    val settings = TreningApp.instance.settings
    if (!settings.notionConfigured) return SyncOutcome.OK
    return try {
        val r = NotionSync.push(settings)
        settings.recordSync(null, r.created + r.updated + r.archived)
        SyncOutcome.OK
    } catch (e: NotionException) {
        settings.recordSync(e.message ?: tr("Greška", "Error"), 0)
        if (e.status == 429 || e.status >= 500) SyncOutcome.RETRY else SyncOutcome.FAILED
    } catch (e: Exception) {
        if (e is kotlin.coroutines.cancellation.CancellationException) throw e
        settings.recordSync(tr("Nema veze sa Notionom", "No connection to Notion"), 0)
        SyncOutcome.RETRY
    }
}
