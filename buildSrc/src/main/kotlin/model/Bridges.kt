package model

import kotlinx.serialization.Serializable

@Serializable
data class Config(
    val bridges: Bridges
)

@Serializable
data class Bridges(
    val obfs4: List<String>,
    val snowflake: List<String>
)
