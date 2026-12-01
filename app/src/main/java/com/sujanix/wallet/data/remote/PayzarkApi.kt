package com.sujanix.wallet.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import java.io.IOException
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

/** Error raised for any non-2xx Payzark response (or a provider `status: false`). */
class PayzarkException(
    val httpCode: Int,
    override val message: String,
    val missing: List<String> = emptyList(),
) : Exception(message) {
    val isTokenExpired: Boolean get() = httpCode == 401 || httpCode == 422
}

/** Thrown when the phone can't reach the server at all. */
class OfflineException(cause: Throwable) : IOException("You're offline. Check your internet connection and try again.", cause)

/**
 * Thin client for the Payzark REST API (see "Payzark API Reference (Test Server)").
 * Every function returns the parsed JSON body; mapping to app models lives in [PayzarkBackend].
 */
class PayzarkApi(
    private val baseUrl: String,
    private val tokenProvider: () -> String?,
    private val agentIdProvider: () -> String?,
    debugLogging: Boolean,
    client: OkHttpClient? = null,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonType = "application/json".toMediaType()

    private val http: OkHttpClient = client ?: OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .apply {
            if (debugLogging) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BODY
                        redactHeader("Authorization")
                        redactHeader("AGENT-ID")
                    },
                )
            }
        }
        .build()

    // ------------------------------------------------------------------ Agent & auth

    suspend fun register(body: JsonObject) = post("/agent/register", body)
    suspend fun agentLogin(mobile: String) = post("/agent/agentlogin", obj { put("mobile_number", mobile) })
    suspend fun verifyLogin(mobile: String, otp: String) =
        post("/agent/verifylogin", obj { put("mobile_number", mobile); put("otp", otp) })
    suspend fun me() = get("/agent/me", Auth.BEARER)
    suspend fun updateAgent(body: JsonObject) = request("PUT", "/agent/updateagent", body, Auth.BEARER)
    suspend fun checkBalance() = get("/agent/checkbal", Auth.BEARER)
    suspend fun addBalance(rupees: BigDecimal) =
        post("/agent/addbal", obj { put("addmoney", rupees) }, Auth.BEARER)
    suspend fun testJwt() = get("/agent/testjwt", Auth.BEARER)

    // ------------------------------------------------------------------ Standalone OTP

    suspend fun smsSend(mobile: String) = post("/sms/send", obj { put("mobile_number", mobile) })
    suspend fun smsResend(mobile: String) = post("/sms/resend", obj { put("mobile_number", mobile) })
    suspend fun smsVerify(mobile: String, otp: String) =
        post("/sms/verify", obj { put("mobile_number", mobile); put("otp", otp) })

    // ------------------------------------------------------------------ Bank & KYC (AGENT-ID)

    suspend fun addKyc(body: JsonObject) = post("/agentkyc", body, Auth.AGENT_ID)
    suspend fun listKyc() = get("/agentkyc", Auth.AGENT_ID)
    suspend fun listBanks() = get("/kyc/agentbank", Auth.AGENT_ID)

    // ------------------------------------------------------------------ Providers (envelope)

    suspend fun verifyPan(pan: String, name: String) =
        provider("/cashfree/verifypan", obj { put("pan", pan); put("name", name) })
    suspend fun bbpsBalance() = provider("/pay2india02/check_bal", JsonObject(emptyMap()))
    suspend fun fetchBill(billerId: String, consumerNumber: String) =
        provider("/pay2india02/fetchBill", obj { put("biller_id", billerId); put("consumer_number", consumerNumber) })
    suspend fun payBill(body: JsonObject) = provider("/pay2india02/payBill", body)
    suspend fun checkStatus(reference: String) =
        provider("/pay2india01/check_status", obj { put("reference", reference) })

    /**
     * Provider endpoints wrap their result: `{status, mock, endpoint, request, response}`.
     * Returns `response`, or throws when the envelope or the provider reports failure.
     */
    private suspend fun provider(path: String, body: JsonObject): JsonObject {
        val envelope = post(path, body)
        val response = envelope["response"] as? JsonObject ?: envelope
        val ok = envelope.bool("status") != false &&
            response.str("status")?.uppercase() != "FAILURE"
        if (!ok) {
            throw PayzarkException(200, response.str("message") ?: envelope.str("MSG") ?: "Request failed")
        }
        return response
    }

    // ------------------------------------------------------------------ Plumbing

    private enum class Auth { NONE, BEARER, AGENT_ID }

    private suspend fun get(path: String, auth: Auth = Auth.NONE) = request("GET", path, null, auth)
    private suspend fun post(path: String, body: JsonObject, auth: Auth = Auth.NONE) = request("POST", path, body, auth)

    private suspend fun request(method: String, path: String, body: JsonObject?, auth: Auth): JsonObject =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(baseUrl.trimEnd('/') + path)
                .header("Accept", "application/json")
            when (auth) {
                Auth.BEARER -> tokenProvider()?.let { builder.header("Authorization", "Bearer $it") }
                Auth.AGENT_ID -> agentIdProvider()?.let { builder.header("AGENT-ID", it) }
                Auth.NONE -> Unit
            }
            val reqBody = body?.let { json.encodeToString(JsonObject.serializer(), it).toRequestBody(jsonType) }
            builder.method(method, reqBody ?: if (method == "GET") null else "{}".toRequestBody(jsonType))

            val response = try {
                http.newCall(builder.build()).execute()
            } catch (e: IOException) {
                throw OfflineException(e)
            }
            response.use { res ->
                val text = res.body?.string().orEmpty()
                val parsed: JsonElement = runCatching { json.parseToJsonElement(text) }.getOrDefault(JsonNull)
                val obj = when (parsed) {
                    is JsonObject -> parsed
                    is JsonArray -> JsonObject(mapOf("items" to parsed))
                    else -> JsonObject(emptyMap())
                }
                if (!res.isSuccessful) {
                    val missing = (obj["missing"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
                    throw PayzarkException(res.code, obj.str("MSG") ?: obj.str("message") ?: "Server error (${res.code})", missing)
                }
                // Some endpoints (e.g. /sms/resend cooldown, provider failures) reply 200 with status=false.
                if (obj.bool("status") == false) {
                    val msg = obj.str("MSG") ?: obj.obj("response")?.str("message") ?: obj.str("message") ?: "Request failed"
                    throw PayzarkException(res.code, msg)
                }
                obj
            }
        }

    private fun obj(block: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) = buildJsonObject(block)
}

// ---------------------------------------------------------------------- JSON helpers

fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it != "null" }
fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.let { it.booleanOrNull ?: it.contentOrNull?.toBooleanStrictOrNull() }
fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
fun JsonObject.array(key: String): List<JsonObject> = (this[key] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

/** Payzark sends rupees as numbers (500.0) or strings ("1250.00"); the app works in paise. */
fun JsonObject.paise(key: String): Long? =
    str(key)?.toBigDecimalOrNull()?.movePointRight(2)?.setScale(0, java.math.RoundingMode.HALF_UP)?.toLong()

fun paiseToRupees(paise: Long): BigDecimal = BigDecimal.valueOf(paise, 2)
