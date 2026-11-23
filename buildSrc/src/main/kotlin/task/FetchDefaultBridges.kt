package task

import Constants.Json
import Constants.httpClient
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import model.Bridges
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class FetchDefaultBridges : DefaultTask() {

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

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

        val bridges = Json.decodeFromString<Bridges>(response.body())
        val directory = outputDir.get().also { dir ->
            dir.asFile.mkdirs()
        }

        directory.file(FILE_OBFS4).asFile
            .writeText(bridges.obfs4.joinToString(separator = "\n", postfix = "\n"))
        directory.file(FILE_SNOWFLAKE).asFile
            .writeText(bridges.snowflake.joinToString(separator = "\n", postfix = "\n"))
    }

    companion object {
        private const val URL_CONFIG = "https://gitlab.torproject.org/tpo/anti-censorship/" +
                "rdsys-admin/-/raw/main/conf/builtin.json"

        private const val FILE_OBFS4 = "obfs4.txt"
        private const val FILE_SNOWFLAKE = "snowflake.txt"
    }
}
