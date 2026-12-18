package com.zorlink.pulselink.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ExtendedPlaylistInfo(
    val type: Type = Type.PLAYLIST,
    val url: String? = null,
    val artworkUrl: String? = null,
    val author: String? = null,
    val totalTracks: Int? = null,
) {

    @Serializable
    enum class Type {

        @SerialName("playlist")
        PLAYLIST,

        @SerialName("album")
        ALBUM,

        @SerialName("artist")
        ARTIST,

        @SerialName("recommendations")
        RECOMMENDATIONS
    }
}

@Serializable
data class ExtendedTrackInfo(
    val albumName: String? = null,
    val albumUrl: String? = null,
    val artistUrl: String? = null,
    val artistArtworkUrl: String? = null,
    val previewUrl: String? = null,
    val isPreview: Boolean = false
)
