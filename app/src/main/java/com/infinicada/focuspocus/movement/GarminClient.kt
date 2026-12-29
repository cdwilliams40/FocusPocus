package com.infinicada.focuspocus.movement

import com.infinicada.focuspocus.AppJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Why a call to Garmin gave no answer. Never carries a request, a key or a response body. */
enum class GarminFailure { KEY_REJECTED, RATE_LIMITED, OFFLINE, UNEXPECTED }

class GarminException(val failure: GarminFailure) : Exception(failure.name)

class HttpReply(val code: Int, val body: String)

/** One HTTPS request; an interface so the client is tested without a network. */
fun interface HttpTransport {
    /** @throws java.io.IOException when no reply came back. */
    fun send(method: String, path: String, authorization: String): HttpReply
}

/** A bearer token and when it runs out, in epoch millis. */
data class GarminToken(val value: String, val expiresAtMillis: Long) {
    /** Kept out of logs and crash reports. */
    override fun toString() = "GarminToken(expiresAtMillis=$expiresAtMillis)"
}

/** [watchSyncedMillis] is 0 when Garmin doesn't say. */
data class GarminDaySummary(val steps: Int = 0, val watchSyncedMillis: Long = 0L)

/** A recorded activity from the list. [day] is where it started, in local time. */
data class GarminActivity(val id: Long, val minutes: Double, val day: LocalDate, val name: String = "")

/**
 * The few read-only calls of Garmin's Personal API that the movement goal
 * needs. The user's own key is exchanged for a bearer token that lasts up to a
 * day; there are no refresh tokens. Paths and fields follow Garmin's published
 * OpenAPI document (version 1.0.0).
 */
class GarminClient(private val http: HttpTransport = GarminHttp) {

    fun requestToken(apiKey: String): GarminToken {
        val reply = call("POST", TOKEN_PATH, "ApiKey $apiKey")
        // The body is the bare JWT, not a JSON object.
        val token = reply.trim().trim('"')
        return GarminToken(token, expiryMillis(token))
    }

    /** Steps Garmin has for [day]; 0 when nothing has synced yet. */
    fun steps(token: GarminToken, day: LocalDate): Int = parse {
        stepDays(token, day, day)
            .firstOrNull { it.calendarDate == null || it.calendarDate == day.toString() }
            ?.totalSteps ?: 0
    }

    /** Garmin's summary of [day]: another count of its steps, and when the watch last synced. */
    fun daySummary(token: GarminToken, day: LocalDate): GarminDaySummary = parse {
        val body = call("GET", "/usersummary-service/usersummary/daily?calendarDate=$day", "Bearer ${token.value}")
        if (body.isBlank()) return@parse GarminDaySummary()
        val summary = AppJson.json.decodeFromString<DaySummary>(body)
        GarminDaySummary(summary.totalSteps ?: 0, summary.lastSyncTimestampGMT?.let(::gmtMillis) ?: 0L)
    }

    /** Garmin writes these without a zone; an unreadable one is only left out. */
    private fun gmtMillis(text: String): Long? = runCatching {
        LocalDateTime.parse(text.trim().removeSuffix("Z").replace(' ', 'T'))
            .toInstant(ZoneOffset.UTC).toEpochMilli()
    }.getOrNull()

    /** Steps per day, at most 28 days at once. Days Garmin knows nothing about are missing. */
    fun stepsBetween(token: GarminToken, from: LocalDate, to: LocalDate): Map<LocalDate, Int> = parse {
        stepDays(token, from, to).mapNotNull { day ->
            val date = day.calendarDate?.let(LocalDate::parse) ?: return@mapNotNull null
            day.totalSteps?.let { date to it }
        }.toMap()
    }

    private fun stepDays(token: GarminToken, from: LocalDate, to: LocalDate): List<StepsDay> =
        AppJson.decodeListLenient(
            call("GET", "/usersummary-service/stats/steps/daily/$from/$to", "Bearer ${token.value}")
        )

    /** Activities that started on [day], without breathing and gaming "activities". */
    fun activities(token: GarminToken, day: LocalDate): List<GarminActivity> =
        activitiesBetween(token, day, day)

    /** The same for a range of days, newest first. */
    fun activitiesBetween(token: GarminToken, from: LocalDate, to: LocalDate): List<GarminActivity> = parse {
        val limit = if (from == to) ACTIVITY_LIMIT else RANGE_ACTIVITY_LIMIT
        val body = call(
            "GET",
            "/activitylist-service/activities/search/activities" +
                "?start=0&limit=$limit&startDate=$from&endDate=$to",
            "Bearer ${token.value}"
        )
        AppJson.decodeListLenient<ListedActivity>(body)
            .filter { activity ->
                val type = activity.activityType?.typeKey.orEmpty()
                NOT_MOVEMENT.none { it in type }
            }
            .mapNotNull { activity ->
                val id = activity.activityId ?: return@mapNotNull null
                val seconds = activity.duration?.takeIf { it > 0 } ?: return@mapNotNull null
                val day = when (val start = activity.startTimeLocal) {
                    null -> if (from == to) from else return@mapNotNull null
                    else -> runCatching { LocalDate.parse(start.take(10)) }.getOrNull() ?: return@mapNotNull null
                }
                if (day < from || day > to) return@mapNotNull null
                GarminActivity(id, seconds / 60.0, day, activity.activityName.orEmpty().take(80))
            }
    }

    /**
     * Whether an activity was typed in by hand instead of recorded. Only the
     * activity's own page says so, not the day's list.
     */
    fun isManual(token: GarminToken, activityId: Long): Boolean = parse {
        val body = call("GET", "/activity-service/activity/$activityId", "Bearer ${token.value}")
        AppJson.json.decodeFromString<ActivityDetail>(body).metadataDTO?.manualActivity == true
    }

    private fun call(method: String, path: String, authorization: String): String {
        val reply = try {
            http.send(method, path, authorization)
        } catch (_: java.io.IOException) {
            throw GarminException(GarminFailure.OFFLINE)
        } catch (_: Exception) {
            // Not chained: an "illegal header value" message quotes the key.
            throw GarminException(GarminFailure.UNEXPECTED)
        }
        return when (reply.code) {
            200 -> reply.body
            204 -> "[]"
            401 -> throw GarminException(GarminFailure.KEY_REJECTED)
            // On a data page, 403 is about that page, not about the key.
            403 -> throw GarminException(
                if (path == TOKEN_PATH) GarminFailure.KEY_REJECTED else GarminFailure.UNEXPECTED
            )
            429 -> throw GarminException(GarminFailure.RATE_LIMITED)
            else -> throw GarminException(GarminFailure.UNEXPECTED)
        }
    }

    private inline fun <T> parse(block: () -> T): T = try {
        block()
    } catch (e: GarminException) {
        throw e
    } catch (_: Exception) {
        throw GarminException(GarminFailure.UNEXPECTED)
    }

    private fun expiryMillis(jwt: String): Long = parse {
        val payload = java.util.Base64.getUrlDecoder().decode(jwt.split('.')[1])
        val claims: JsonObject = AppJson.json.parseToJsonElement(payload.toString(Charsets.UTF_8)).jsonObject
        claims.getValue("exp").jsonPrimitive.longOrNull!! * 1000L
    }

    @Serializable
    private data class StepsDay(val calendarDate: String? = null, val totalSteps: Int? = null)

    @Serializable
    private data class DaySummary(val totalSteps: Int? = null, val lastSyncTimestampGMT: String? = null)

    @Serializable
    private data class ActivityType(val typeKey: String? = null)

    @Serializable
    private data class ListedActivity(
        val activityId: Long? = null,
        val activityName: String? = null,
        val startTimeLocal: String? = null,
        val activityType: ActivityType? = null,
        /** Seconds. */
        val duration: Double? = null
    )

    @Serializable
    private data class ActivityMetadata(val manualActivity: Boolean? = null)

    @Serializable
    private data class ActivityDetail(val metadataDTO: ActivityMetadata? = null)

    companion object {
        private const val TOKEN_PATH = "/personalapitoken-service/personal-api/personal-api-key/token"
        private const val ACTIVITY_LIMIT = 20
        private const val RANGE_ACTIVITY_LIMIT = 100
        private val NOT_MOVEMENT = listOf("breath", "meditation", "esport", "gaming")

        /** A pasted key without stray whitespace, or null when it can't be one. */
        fun cleanKey(pasted: String): String? =
            pasted.trim().takeIf { key -> key.length in 8..4096 && key.all { it in '!'..'~' } }
    }
}

/** HTTPS to Garmin and nowhere else. */
object GarminHttp : HttpTransport {
    private const val BASE_URL = "https://personal.connectapi.garmin.com"
    private const val TIMEOUT_MS = 15_000
    private const val MAX_BODY_BYTES = 2 * 1024 * 1024

    override fun send(method: String, path: String, authorization: String): HttpReply {
        val connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            // A redirect would carry the key or token to another address.
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("Authorization", authorization)
            connection.setRequestProperty("Accept", "*/*")
            if (method == "POST") {
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(0)
                connection.outputStream.close()
            }
            val code = connection.responseCode
            val body = if (code == 200) connection.inputStream.use { readCapped(it) } else ""
            return HttpReply(code, body)
        } finally {
            connection.disconnect()
        }
    }

    private fun readCapped(input: java.io.InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > MAX_BODY_BYTES) throw java.io.IOException("Reply too large")
        }
        return out.toString("UTF-8")
    }
}
