package com.pp.photoprocessor.domain.model

enum class PhotoSortField {
    Time,
    Name
}

enum class PhotoSortDirection {
    Ascending,
    Descending
}

data class PhotoSortOption(
    val field: PhotoSortField = PhotoSortField.Time,
    val direction: PhotoSortDirection = PhotoSortDirection.Descending
) {
    val isAscending: Boolean
        get() = direction == PhotoSortDirection.Ascending
}
