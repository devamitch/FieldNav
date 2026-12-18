// Package declaration: groups REST (Retrofit) and WebSocket (OkHttp) cloud sync tools together.
package com.example.fieldnav.sync

// Domain models for tractor GPS state and cross-track error telemetry packets.
import com.example.fieldnav.domain.models.CrossTrackTelemetry
import com.example.fieldnav.domain.models.RecordedTrack
import com.example.fieldnav.domain.models.TractorLocationState
import com.example.fieldnav.geo.GeoJsonParser
// Coroutines Flow gives reactive UI status updates without blocking Android's main UI thread.
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
// Serialization converts Kotlin data classes cleanly into JSON strings for WebSocket / REST packets.
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
// OkHttp provides production-grade HTTP + persistent bidirectional WebSocket support.
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
// Retrofit turns clean Kotlin interfaces into real HTTP REST API clients.
import retrofit2.Response as RetrofitResponse
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

/**
 * Represents the live state of our real-time WebSocket connection to a farm telemetry server.
 */
enum class WebSocketStatus(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting..."),
    CONNECTED("Live Streaming"),
    ERROR("Offline / Unreachable")
}

data class WebSocketSyncState(
    val status: WebSocketStatus = WebSocketStatus.DISCONNECTED,
    val endpointUrl: String = "",
    val packetsSent: Int = 0,
    val lastMessage: String = "Idle"
)

/**
 * JSON packet streamed in real time over WebSocket to a FastAPI / farm cloud dashboard.
 */
@Serializable
data class TractorTelemetryPacket(
    val fieldId: String,
    val latitude: Double,
    val longitude: Double,
    val speedMps: Double,
    val bearingDeg: Double,
    val accuracyMeters: Float,
    val crossTrackMeters: Double?,
    val activeSwath: Int?,
    val timestampMillis: Long
)

@Serializable
data class TrackSyncRequest(
    val trackName: String,
    val fieldId: String,
    val distanceMeters: Double,
    val geoJsonFeature: String
)

/**
 * Real Retrofit REST interface ready for Python FastAPI / gRPC-Gateway cloud endpoints.
 */
interface FieldCloudApi {
    @GET("api/v1/fields")
    suspend fun fetchRemoteFields(): RetrofitResponse<String>

    @POST("api/v1/tracks/sync")
    suspend fun uploadRecordedTrack(@Body body: TrackSyncRequest): RetrofitResponse<Unit>
}

/**
 * Manages a real OkHttp WebSocket connection + Retrofit client factory.
 *
 * Why this exists:
 * - Precision tractors stream live GPS & cross-track telemetry via WebSockets (`ws://` / `wss://`)
 *   so farm managers or cloud analytics can monitor work progress in real time.
 * - Completed tracks & fields sync in batches via REST (`Retrofit`) or binary `gRPC` (see `fieldnav_sync.proto`).
 */
class TelemetryWebSocketClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // WebSockets stay open indefinitely while streaming
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _syncState = MutableStateFlow(WebSocketSyncState())
    val syncState: StateFlow<WebSocketSyncState> = _syncState.asStateFlow()

    private var activeSocket: WebSocket? = null

    /**
     * Converts an HTTP base URL (e.g. `http://10.0.2.2:8000`) into a WebSocket URL (`ws://10.0.2.2:8000/ws/telemetry`).
     */
    fun buildWebSocketUrl(httpBaseUrl: String): String {
        val trimmed = httpBaseUrl.trim().trimEnd('/')
        val wsBase = when {
            trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
            trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
            else -> "ws://$trimmed"
        }
        return "$wsBase/ws/telemetry"
    }

    /**
     * Opens a real OkHttp WebSocket connection to the configured FastAPI / telemetry endpoint.
     */
    fun connect(httpBaseUrl: String) {
        disconnect()
        val wsUrl = buildWebSocketUrl(httpBaseUrl)
        _syncState.value = WebSocketSyncState(
            status = WebSocketStatus.CONNECTING,
            endpointUrl = wsUrl,
            lastMessage = "Opening WebSocket to $wsUrl"
        )

        val request = runCatching { Request.Builder().url(wsUrl).build() }.getOrElse { err ->
            _syncState.value = WebSocketSyncState(
                status = WebSocketStatus.ERROR,
                endpointUrl = wsUrl,
                lastMessage = "Invalid URL: ${err.message}"
            )
            return
        }

        activeSocket = okHttpClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    _syncState.value = _syncState.value.copy(
                        status = WebSocketStatus.CONNECTED,
                        lastMessage = "Connected (${response.code})"
                    )
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    _syncState.value = _syncState.value.copy(
                        lastMessage = "Server ack: ${text.take(60)}"
                    )
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    activeSocket = null
                    _syncState.value = _syncState.value.copy(
                        status = WebSocketStatus.ERROR,
                        lastMessage = "Server offline (${t.javaClass.simpleName}): staying 100% local"
                    )
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    activeSocket = null
                    _syncState.value = _syncState.value.copy(
                        status = WebSocketStatus.DISCONNECTED,
                        lastMessage = "Closed ($code)"
                    )
                }
            }
        )
    }

    /**
     * Sends one JSON telemetry packet over the active WebSocket (no-op if not connected).
     */
    fun sendTelemetry(
        fieldId: String,
        tractor: TractorLocationState,
        crossTrack: CrossTrackTelemetry?
    ) {
        val socket = activeSocket ?: return
        if (_syncState.value.status != WebSocketStatus.CONNECTED) return

        val packet = TractorTelemetryPacket(
            fieldId = fieldId,
            latitude = tractor.position.latitude,
            longitude = tractor.position.longitude,
            speedMps = tractor.speedMps,
            bearingDeg = tractor.bearingDegrees,
            accuracyMeters = tractor.accuracyMeters,
            crossTrackMeters = crossTrack?.distanceMeters,
            activeSwath = crossTrack?.activeSwathIndex,
            timestampMillis = tractor.timestampMillis
        )
        val payload = json.encodeToString(packet)
        if (socket.send(payload)) {
            _syncState.value = _syncState.value.copy(packetsSent = _syncState.value.packetsSent + 1)
        }
    }

    fun buildTrackSyncPayload(track: RecordedTrack): TrackSyncRequest = TrackSyncRequest(
        trackName = track.name,
        fieldId = track.fieldId,
        distanceMeters = track.distanceMeters,
        geoJsonFeature = GeoJsonParser.lineStringToGeoJsonString(track.points, track.name)
    )

    fun createRetrofitApi(baseUrl: String): FieldCloudApi {
        val normalized = baseUrl.trim().trimEnd('/') + "/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .build()
            .create(FieldCloudApi::class.java)
    }

    fun disconnect() {
        activeSocket?.close(1000, "User disconnected")
        activeSocket = null
        _syncState.value = _syncState.value.copy(
            status = WebSocketStatus.DISCONNECTED,
            lastMessage = "Disconnected"
        )
    }
}
