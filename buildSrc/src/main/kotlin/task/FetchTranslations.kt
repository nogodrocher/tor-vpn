package task

import Constants.Json
import Constants.httpClient
import java.io.File
import java.net.URI
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import model.Translation
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

abstract class FetchTranslations : DefaultTask() {

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun fetch() {
        logger.warn("[WARNING]: Fetching translations...")

        val resDir = outputDir.get().asFile
        val configURI = URI.create("$URL_BASE/$FILE_CONFIG")

        val translations = Json.decodeFromString<List<Translation>>(getFile(configURI))
            .filter { translation -> translation.code != "en" }

        translations.forEach { translation ->
            val translationURI = URI("$URL_BASE/${translation.relativePath}")
            val translationDir = File(resDir, "values-${translation.code}")
            val translationFile = File(translationDir, FILE_STRINGS)

            if (translationFile.exists()) {
                val translationContent = getFile(translationURI)
                if (translationContent.lines().size >= THRESHOLD_LINE) {
                    logger.warn("[WARNING]: Updating translation for ${translation.code}")
                    translationFile.writeText(getFile(translationURI))
                }
            } else {
                // New translations must be complete without any failing checks
                if (translation.translatedPercent == "100.0" && translation.failingStrings == "0") {
                    logger.warn("[WARNING]: Downloading translation for ${translation.code}")
                    translationDir.mkdirs()
                    translationFile.writeText(getFile(translationURI))
                }
            }
        }
    }

    private fun getFile(uri: URI): String {
        val request = HttpRequest.newBuilder()
            .header("User-Agent", "curl/8.4.0") // GitLab will otherwise reject the request
            .uri(uri)
            .GET()
            .build()

        val response = httpClient().send(request, HttpResponse.BodyHandlers.ofString())

        if (response.statusCode() != 200) {
            error("[ERROR]: Got HTTP status ${response.statusCode()} while fetching: $uri")
        }

        return response.body()
    }

    companion object {
        private const val URL_BASE = "https://gitlab.torproject.org/tpo/translation/-/raw/tor-vpn"
        private const val FILE_CONFIG = "translation_stats.json"
        private const val FILE_STRINGS = "strings.xml"
        private const val THRESHOLD_LINE = 150
    }
}
