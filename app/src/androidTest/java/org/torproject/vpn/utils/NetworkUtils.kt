package org.torproject.vpn.utils

import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object NetworkUtils {

    @Serializable
    private data class GeoIPResponse(
        @SerialName("YourFuckingCountry") val country: String? = null,
        @SerialName("YourFuckingIPAddress") val ipAddress: String? = null
    )

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Attempts to fetch the client's geo location from a public geoIP service.
     * Since this is a flaky network operation, we try it 5 times before giving up.
     */
    fun getGeoIPLocale(): String? {
        return fetchGeoIPProperty { it.country }
    }

    /**
     * Attempts to fetch the client's IP address from a public geoIP service.
     * Since this is a flaky network operation, we try it 5 times before giving up.
     */
    fun getExitIP(): String? {
        return fetchGeoIPProperty { it.ipAddress }
    }

    private fun fetchGeoIPProperty(propertySelector: (GeoIPResponse) -> String?): String? {
        var maxTries = 0
        while (maxTries < 5) {
            val response = getGeoIPServiceResponse()
            val value = response?.let(propertySelector)?.takeIf { it.isNotBlank() }
            if (value != null) {
                return value
            }
            maxTries++
            if (maxTries < 5) {
                try {
                    Thread.sleep(1000)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    break
                }
            }
        }
        return null
    }

    /**
     * Calls wtfismyip as geoip service.
     */
    private fun getGeoIPServiceResponse(): GeoIPResponse? {
        val url = URL("https://wtfismyip.com/json")
        val connection = url.openConnection() as HttpsURLConnection

        try {
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            if (connection.responseCode == HttpsURLConnection.HTTP_OK) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                return json.decodeFromString<GeoIPResponse>(responseText)
            }
        } catch (exception: Exception) {
            exception.printStackTrace()
        } finally {
            connection.disconnect()
        }

        return null
    }
}
