package com.spapinwar.parity.data

import android.annotation.SuppressLint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.Socket
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509ExtendedTrustManager
import javax.net.ssl.X509TrustManager
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

val ParityJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    isLenient = true
}

/** GraphQL over HTTP POST with the `x-api-key` header, mirroring the iOS GraphQLService. */
class GraphQLClient(
    private val client: OkHttpClient = defaultClient(),
) {
    @Volatile
    var credentials: UnraidCredentials? = null

    private val selfSignedClients = ConcurrentHashMap<String, OkHttpClient>()

    suspend fun validate(credentials: UnraidCredentials) {
        perform(GraphQLOperations.healthCheck, null, credentials, JsonElement.serializer())
    }

    suspend fun dashboard(): DashboardData =
        perform(GraphQLOperations.dashboard, null, required(), DashboardData.serializer(), allowPartialData = true)

    suspend fun dockerContainers(): List<DockerContainer> =
        perform(GraphQLOperations.dockerContainers, null, required(), DockerContainersResponse.serializer())
            .docker?.containers.orEmpty()

    suspend fun virtualMachines(): List<VirtualMachine> =
        parseVirtualMachines(perform(GraphQLOperations.vms, null, required(), JsonObject.serializer()))

    suspend fun notifications(
        type: NotificationListType,
        importance: NotificationImportanceFilter,
    ): NotificationPayload {
        val variables = buildJsonObject {
            put("filter", buildJsonObject {
                put("type", type.raw)
                put("offset", 0)
                put("limit", 50)
                if (importance != NotificationImportanceFilter.ALL) put("importance", importance.raw)
            })
        }
        return perform(GraphQLOperations.notifications, variables, required(), NotificationsResponse.serializer())
            .notifications
    }

    suspend fun startContainer(id: String) = mutation(GraphQLOperations.startContainer, id)
    suspend fun stopContainer(id: String) = mutation(GraphQLOperations.stopContainer, id)
    suspend fun startVM(id: String) = mutation(GraphQLOperations.startVM, id)
    suspend fun stopVM(id: String) = mutation(GraphQLOperations.stopVM, id)
    suspend fun startArray() = mutation(GraphQLOperations.startArray)
    suspend fun stopArray() = mutation(GraphQLOperations.stopArray)

    private suspend fun mutation(query: String, id: String? = null) {
        val variables = id?.let { buildJsonObject { put("id", it) } }
        perform(query, variables, required(), JsonElement.serializer())
    }

    private fun required(): UnraidCredentials = credentials ?: throw ParityError.MissingCredentials()

    private suspend fun <T> perform(
        query: String,
        variables: JsonObject?,
        credentials: UnraidCredentials,
        deserializer: DeserializationStrategy<T>,
        allowPartialData: Boolean = false,
    ): T {
        val url = ServerAddress.normalize(credentials.serverUrl).toHttpUrlOrNull()
            ?: throw ParityError.InvalidUrl()
        val payload = buildJsonObject {
            put("query", query)
            if (variables != null) put("variables", variables)
        }
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("x-api-key", credentials.apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        val http = if (credentials.allowsSelfSignedCertificate && url.isHttps) selfSignedClient(url.host) else client

        val (code, text) = try {
            http.newCall(request).await()
        } catch (e: IOException) {
            throw mapIOException(e)
        }
        return withContext(Dispatchers.Default) { decode(code, text, deserializer, allowPartialData) }
    }

    private fun <T> decode(code: Int, text: String, deserializer: DeserializationStrategy<T>, allowPartialData: Boolean): T {
        val envelope = runCatching { ParityJson.parseToJsonElement(text) as? JsonObject }.getOrNull()
        val firstError = (envelope?.get("errors") as? JsonArray)
            ?.firstNotNullOfOrNull { (it as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull }
        if (code !in 200..299) {
            throw if (firstError != null) ParityError.Server(firstError) else ParityError.HttpStatus(code)
        }
        if (envelope == null) throw ParityError.Unreadable(null)
        val data = envelope["data"]
        if (firstError != null && (!allowPartialData || data == null || data is JsonNull)) {
            throw ParityError.Server(firstError)
        }
        if (data == null || data is JsonNull) throw ParityError.EmptyData()
        return try {
            ParityJson.decodeFromJsonElement(deserializer, data)
        } catch (e: SerializationException) {
            throw ParityError.Unreadable(e)
        } catch (e: IllegalArgumentException) {
            throw ParityError.Unreadable(e)
        }
    }

    /**
     * A client that also accepts a self-signed certificate, but only from [host]: the system trust
     * check runs first, and a failure is ignored only when the TLS peer is the configured host.
     */
    private fun selfSignedClient(host: String): OkHttpClient = selfSignedClients.getOrPut(host.lowercase()) {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as KeyStore?)
        val system = factory.trustManagers.filterIsInstance<X509TrustManager>().first()
        val trustManager = HostScopedTrustManager(host, system)
        val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
        val defaultVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
        client.newBuilder()
            .sslSocketFactory(context.socketFactory, trustManager)
            .hostnameVerifier(HostnameVerifier { hostname, session ->
                hostname.equals(host, ignoreCase = true) || defaultVerifier.verify(hostname, session)
            })
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .callTimeout(10, TimeUnit.SECONDS)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()

        /** `vms { domain { ... } }` is an object holding a list; older iOS code treated it as a list of nodes. */
        fun parseVirtualMachines(data: JsonObject): List<VirtualMachine> {
            val listSerializer = ListSerializer(VirtualMachine.serializer())
            return when (val vms = data["vms"]) {
                is JsonObject -> {
                    val domains = vms["domain"] as? JsonArray ?: vms["domains"] as? JsonArray ?: return emptyList()
                    ParityJson.decodeFromJsonElement(listSerializer, domains)
                }
                is JsonArray -> vms.flatMap { node ->
                    when (val domain = (node as? JsonObject)?.get("domain")) {
                        is JsonObject -> listOf(ParityJson.decodeFromJsonElement(VirtualMachine.serializer(), domain))
                        is JsonArray -> ParityJson.decodeFromJsonElement(listSerializer, domain)
                        else -> emptyList()
                    }
                }
                else -> emptyList()
            }
        }

        fun mapIOException(e: IOException): ParityError = when {
            e is ParityError -> e
            e is SSLPeerUnverifiedException -> ParityError.UntrustedCertificate(e)
            e is SSLHandshakeException && e.hasCause<CertificateException>() -> ParityError.UntrustedCertificate(e)
            e is InterruptedIOException -> ParityError.Timeout(e)
            else -> ParityError.Network(e)
        }

        private inline fun <reified T : Throwable> Throwable.hasCause(): Boolean {
            var current: Throwable? = this
            while (current != null) {
                if (current is T) return true
                current = current.cause
            }
            return false
        }
    }
}

@kotlinx.serialization.Serializable
private data class DockerContainersResponse(val docker: DockerInfo? = null)

@kotlinx.serialization.Serializable
private data class NotificationsResponse(val notifications: NotificationPayload = NotificationPayload())

// Deliberate: used only when the user turns on "Allow self-signed certificate" for a server,
// and only relaxes the check for that server's host. Every other host gets the system check.
@SuppressLint("CustomX509TrustManager")
private class HostScopedTrustManager(
    private val host: String,
    private val system: X509TrustManager,
) : X509ExtendedTrustManager() {
    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String, socket: Socket?) {
        try {
            val extended = system as? X509ExtendedTrustManager
            if (extended != null) extended.checkServerTrusted(chain, authType, socket) else system.checkServerTrusted(chain, authType)
        } catch (e: CertificateException) {
            val peer = (socket as? SSLSocket)?.handshakeSession?.peerHost
            if (!peer.equals(host, ignoreCase = true) || chain.isEmpty()) throw e
        }
    }

    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String, engine: SSLEngine?) {
        try {
            val extended = system as? X509ExtendedTrustManager
            if (extended != null) extended.checkServerTrusted(chain, authType, engine) else system.checkServerTrusted(chain, authType)
        } catch (e: CertificateException) {
            if (!engine?.peerHost.equals(host, ignoreCase = true) || chain.isEmpty()) throw e
        }
    }

    // Without a socket the peer is unknown, so only the system check applies.
    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) =
        system.checkServerTrusted(chain, authType)

    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String, socket: Socket?) =
        system.checkClientTrusted(chain, authType)

    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String, engine: SSLEngine?) =
        system.checkClientTrusted(chain, authType)

    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) =
        system.checkClientTrusted(chain, authType)

    override fun getAcceptedIssuers(): Array<X509Certificate> = system.acceptedIssuers
}

/** Runs the call on OkHttp's dispatcher and reads the body there, never on the caller's (main) thread. */
private suspend fun Call.await(): Pair<Int, String> = suspendCancellableCoroutine { continuation ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            val result = try {
                response.use { it.code to it.body?.string().orEmpty() }
            } catch (e: IOException) {
                continuation.resumeWithException(e)
                return
            }
            continuation.resume(result)
        }

        override fun onFailure(call: Call, e: IOException) {
            continuation.resumeWithException(e)
        }
    })
    continuation.invokeOnCancellation { runCatching { cancel() } }
}
