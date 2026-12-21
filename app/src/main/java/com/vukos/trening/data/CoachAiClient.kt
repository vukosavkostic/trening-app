package com.vukos.trening.data

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.vukos.trening.TreningApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.YearMonth

/** Poziv Anthropic API-ja direktno sa telefona (bez servera), sa kljucem iz Podesavanja. */
object CoachAiClient {
    class LimitReached : Exception("limit")
    class NoAnswer(reason: String) : Exception(reason)

    private fun client(key: String): AnthropicClient =
        AnthropicOkHttpClient.builder().apiKey(key).timeout(Duration.ofSeconds(120)).build()

    fun month(): String = YearMonth.now().toString()

    fun limitReached(): Boolean {
        val s = TreningApp.instance.settings
        return s.aiUsage(month()).second >= s.aiLimitCents * 10_000L
    }

    /** Salje jedan zahtev i vraca JSON tekst koji odgovara [schema]. */
    suspend fun call(prompt: String, schema: Map<String, Any>): String = withContext(Dispatchers.IO) {
        val s = TreningApp.instance.settings
        val key = s.anthropicKey ?: throw NoAnswer("no key")
        if (limitReached()) throw LimitReached()
        val c = client(key)
        try {
            val format = JsonOutputFormat.builder()
                .schema(JsonOutputFormat.Schema.builder().putAllAdditionalProperties(schema.mapValues { JsonValue.from(it.value) }).build())
                .build()
            val params = MessageCreateParams.builder()
                .model(CoachAi.MODEL)
                .maxTokens(8000L)
                .system(CoachAi.SYSTEM)
                .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.MEDIUM).format(format).build())
                .addUserMessage(prompt)
                .build()
            val r = c.messages().create(params)
            s.addAiUsage(month(), CoachAi.costMicroUsd(r.usage().inputTokens(), r.usage().outputTokens()))
            val stop = r.stopReason().orElse(null)
            if (stop != StopReason.END_TURN) throw NoAnswer("stop: $stop")
            r.content().mapNotNull { b -> b.text().orElse(null)?.text() }.lastOrNull() ?: throw NoAnswer("empty")
        } finally {
            c.close()
        }
    }

    /** Provera kljuca: citanje podataka o modelu, bez troska tokena. */
    suspend fun testKey(key: String): Boolean = withContext(Dispatchers.IO) {
        val c = client(key)
        try { runCatching { c.models().retrieve(CoachAi.MODEL) }.isSuccess } finally { c.close() }
    }
}
