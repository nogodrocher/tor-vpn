package task

import Constants.Json
import Constants.httpClient
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import model.Config
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class FetchDefaultBridges : DefaultTask() {

    @get:OutputDirectory
    abstract val assetsDir: DirectoryProperty

    @TaskAction
    fun fetch() {
        logger.warn("[WARNING]: Fetching Tor bridges...")
        val request = HttpRequest.newBuilder()
            .header("User-Agent", "curl/8.4.0") // GitLab will otherwise reject the request
            .uri(URI.create(URL_CONFIG))
            .GET()
            .build()

        val response = httpClient().send(request, HttpResponse.BodyHandlers.ofString())

        if (response.statusCode() != 200) {
            error("[ERROR]: Got HTTP status ${response.statusCode()} while fetching bridges")
        }

        val config = Json.decodeFromString<Config>(response.body())
        val directory = assetsDir.get().also { dir ->
            dir.asFile.mkdirs()
        }

        directory.file(FILE_OBFS4).asFile.writeText(config.bridges.obfs4.joinToString("\n"))
        directory.file(FILE_SNOWFLAKE).asFile.writeText(config.bridges.snowflake.joinToString("\n"))
    }

    companion object {
        private const val URL_CONFIG = "https://gitlab.torproject.org/tpo/applications/" +
                "tor-browser-build/-/raw/main/projects/tor-expert-bundle/pt_config.json"

        private const val FILE_OBFS4 = "obfs4.txt"
        private const val FILE_SNOWFLAKE = "snowflake.txt"
    }
}
