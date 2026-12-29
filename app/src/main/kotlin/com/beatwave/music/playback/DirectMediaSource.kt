package com.beatwave.music.playback

import com.beatwave.storage.domain.NetworkMediaUri

/** Media that can reach the data-source chain without resolving a YouTube video ID. */
internal fun isDirectMediaSource(mediaId: String): Boolean =
    mediaId.startsWith("content://") || mediaId.startsWith("file://") || mediaId.startsWith("/storage/") ||
        mediaId.startsWith(NetworkMediaUri.Scheme + "://")
