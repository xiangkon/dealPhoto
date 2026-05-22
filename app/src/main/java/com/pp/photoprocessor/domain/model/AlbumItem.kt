package com.pp.photoprocessor.domain.model

import android.net.Uri

data class AlbumItem(
    val id: String,
    val name: String,
    val coverUri: Uri,
    val photoCount: Int,
    val latestDateTaken: Long
)
