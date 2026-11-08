package org.torproject.vpn.utils

import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

object NetworkUtils {

    /**
     * Attempts to fetch the client's geo location from a public geoIP service.
     * Since this is a flaky network operation, we try it 5 times before giving up.
     */
    fun getGeoIPLocale(): String? {
        return fetchGeoIPProperty("YourFuckingCountry")
    }

    /**
     * Attempts to fetch the client's IP address from a public geoIP service.
     * Since this is a flaky network operation, we try it 5 times before giving up.
     */
    fun getExitIP(): String? {
        return fetchGeoIPProperty("YourFuckingIPAddress")
    }

    private fun fetchGeoIPProperty(key: String): String? {
        var maxTries = 0
        while (maxTries < 5) {
            val responseJson = getJsonFromGeoIPService()
            val value = responseJson.optString(key).takeIf { it.isNotBlank() }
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
    private fun getJsonFromGeoIPService(): JSONObject {
        val url = URL("https://wtfismyip.com/json")
        val connection = url.openConnection() as HttpsURLConnection

        try {
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            if (connection.responseCode == HttpsURLConnection.HTTP_OK) {
                val responseText = connection.inputStream.bufferedReader().use { it.readText() }
                return JSONObject(responseText)
            }
        } catch (exception: Exception) {
            exception.printStackTrace()
        } finally {
            connection.disconnect()
        }

        return JSONObject()
    }
}
