package model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Translation(
    val code: String,

    @SerialName("file")
    val relativePath: String,

    @SerialName("translated_percent")
    val translatedPercent: String,

    @SerialName("failing_strings")
    val failingStrings: String
)
