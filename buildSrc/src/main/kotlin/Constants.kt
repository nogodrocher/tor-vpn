import java.net.http.HttpClient
import java.time.Duration
import kotlinx.serialization.json.Json

object Constants {

    /**
     * Reusable configuration for JSON serialization
     */
    val Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    /**
     * Reusable http client for network calls
     */
    fun httpClient() = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(20))
        .build()
}
