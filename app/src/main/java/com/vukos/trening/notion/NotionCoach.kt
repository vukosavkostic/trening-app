package com.vukos.trening.notion

import com.vukos.trening.data.CoachStore
import com.vukos.trening.data.Settings
import org.json.JSONArray
import org.json.JSONObject

/**
 * Razgovori sa coachom i "Coach pamti" (povrede, odgovori, vezbe koje smetaju) u Notion bazi "Coach".
 * Baza se pravi sama na stranici Trening ako je nema. Jedna stranica po razgovoru, plus jedna za "Coach pamti".
 * Pun sadrzaj je u polju Data (JSON u delovima), citljiv tekst u polju Text.
 */
object NotionCoach {
    private const val DB = "Coach"
    private const val CHUNK = 1900
    private const val MAX_CHUNKS = 100

    /** Notion tekst je ogranicen na 2000 znakova po delu i 100 delova. */
    private fun chunks(s: String, max: Int = MAX_CHUNKS) = JSONObject().put("rich_text",
        JSONArray(s.chunked(CHUNK).take(max).map { JSONObject().put("text", JSONObject().put("content", it)) }))

    private fun plain(page: JSONObject, prop: String): String {
        val arr = page.optJSONObject("properties")?.optJSONObject(prop)?.optJSONArray("rich_text") ?: return ""
        return (0 until arr.length()).joinToString("") { arr.getJSONObject(it).optString("plain_text") }
    }

    /** ID baze Coach; pravi je ispod stranice Trening ako ne postoji. */
    private suspend fun dbId(c: NotionClient, settings: Settings): String {
        settings.notionDatabases[DB]?.let { return it }
        val routines = settings.notionDatabases["Routines"] ?: throw NotionException(404, "Routines")
        val parent = c.request("GET", "databases/$routines").getJSONObject("parent").getString("page_id")
        val props = JSONObject()
            .put("Name", JSONObject().put("title", JSONObject()))
            .put("Updated", JSONObject().put("date", JSONObject()))
            .put("Messages", JSONObject().put("number", JSONObject()))
            .put("Text", JSONObject().put("rich_text", JSONObject()))
            .put("Data", JSONObject().put("rich_text", JSONObject()))
            .put("AppId", JSONObject().put("rich_text", JSONObject()))
        val r = c.request("POST", "databases", JSONObject()
            .put("parent", JSONObject().put("type", "page_id").put("page_id", parent))
            .put("title", JSONArray().put(JSONObject().put("text", JSONObject().put("content", DB))))
            .put("properties", props))
        val id = r.getString("id")
        settings.notionDatabases = settings.notionDatabases + (DB to id)
        return id
    }

    /** Citljiv tekst razgovora: pitanje pa odgovor coacha. */
    private fun transcript(c: CoachStore.Conversation) = c.entries.joinToString("\n\n") { e ->
        val a = CoachStore.answerOf(e.answerJson)
        "${e.question}\n${a?.askUser?.let { "${a.answer} ${it.question}" } ?: a?.answer ?: ""}"
    }

    /** Salje razgovore i "Coach pamti" koji su menjani. Vraca broj poslatih stranica. */
    suspend fun push(c: NotionClient, settings: Settings): Int {
        val dirty = CoachStore.dirtyChats()
        if (dirty.isEmpty()) return 0
        val db = dbId(c, settings)
        val convs = CoachStore.conversations().associateBy { it.id }
        var n = 0
        for (id in dirty) {
            val props = if (id == CoachStore.MEMORY_ID) {
                val m = CoachStore.memoryJson()
                JSONObject()
                    .put("Name", Props.title(com.vukos.trening.i18n.tr("Coach pamti", "Coach remembers")))
                    .put("Updated", Props.date(Props.dateTime(m.optLong("updated").takeIf { it > 0 } ?: System.currentTimeMillis())))
                    .put("Text", chunks(m.optString("injuries"), 5))
                    .put("Data", chunks(m.toString()))
                    .put("AppId", Props.text(id))
            } else {
                val conv = convs[id]
                if (conv == null) { CoachStore.chatSynced(id, CoachStore.chatPage(id)); continue }
                // Ako je razgovor preveliki za jedno polje, salju se poslednje poruke koje staju.
                var entries = conv.entries
                var data = CoachStore.conversationJson(conv).toString()
                while (data.length > CHUNK * MAX_CHUNKS && entries.size > 1) {
                    entries = entries.drop(1)
                    data = CoachStore.conversationJson(conv.copy(entries = entries)).toString()
                }
                JSONObject()
                    .put("Name", Props.title(conv.title))
                    .put("Updated", Props.date(Props.dateTime(conv.updated)))
                    .put("Messages", Props.number(conv.entries.size * 2))
                    .put("Text", chunks(transcript(conv), 20))
                    .put("Data", chunks(data))
                    .put("AppId", Props.text(id))
            }
            val pageId = upsert(c, db, CoachStore.chatPage(id), props)
            CoachStore.chatSynced(id, pageId)
            n++
        }
        return n
    }

    private suspend fun upsert(c: NotionClient, db: String, pageId: String?, props: JSONObject): String {
        if (pageId != null) {
            try {
                c.request("PATCH", "pages/$pageId", JSONObject().put("properties", props).put("archived", false))
                return pageId
            } catch (e: NotionException) {
                if (e.status != 404 && e.status != 400) throw e
            }
        }
        return c.request("POST", "pages", JSONObject().put("parent", JSONObject().put("database_id", db)).put("properties", props)).getString("id")
    }

    /** Vraca razgovore kojih nema na telefonu i noviji "Coach pamti". Vraca broj vracenih razgovora. */
    suspend fun restore(c: NotionClient, settings: Settings): Int {
        val db = settings.notionDatabases[DB] ?: return 0
        val pages = c.queryDatabase(db)
        val convs = mutableListOf<CoachStore.Conversation>()
        for (p in pages) {
            val id = plain(p, "AppId")
            if (id.isBlank()) continue
            val data = runCatching { JSONObject(plain(p, "Data")) }.getOrNull() ?: continue
            if (id == CoachStore.MEMORY_ID) CoachStore.importMemory(data, force = false)
            else runCatching { CoachStore.conversationOf(data) }.getOrNull()?.let { convs += it }
            CoachStore.chatSynced(id, p.getString("id"))
        }
        return CoachStore.importConversations(convs)
    }
}
