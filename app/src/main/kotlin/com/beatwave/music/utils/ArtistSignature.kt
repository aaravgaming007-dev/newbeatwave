package com.beatwave.music.utils

/** Android entry point for the shared artist wordmark lookup. */
object ArtistSignature {
    suspend fun findUrl(artistName: String): String? = com.beatwave.music.canvas.ArtistSignature.findUrl(artistName)
}
