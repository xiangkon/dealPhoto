package com.pp.photoprocessor.domain.model

import android.net.Uri

data class PhotoItem(
    val id: Long,
    val albumId: String,
    val albumName: String,
    val uri: Uri,
    val displayName: String,
    val width: Int,
    val height: Int,
    val dateTaken: Long
)
