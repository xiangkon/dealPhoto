package com.pp.photoprocessor.ui.albumphotos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import com.pp.photoprocessor.domain.model.PhotoSortDirection
import com.pp.photoprocessor.domain.model.PhotoSortField
import com.pp.photoprocessor.domain.model.PhotoSortOption
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumPhotosScreen(
    albumId: String,
    onNavigateBack: () -> Unit,
    onOpenPhoto: (Int, PhotoSortOption) -> Unit,
    viewModel: AlbumPhotosViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val context = LocalContext.current
    val density = LocalDensity.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val thumbnailSizePx = with(density) { (screenWidthDp / 4f).dp.roundToPx().coerceAtLeast(1) }

    LaunchedEffect(albumId) {
        viewModel.loadPhotos(albumId)
    }

    LaunchedEffect(uiState.photos, thumbnailSizePx) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .map { it / 4 }
            .distinctUntilChanged()
            .collect { visibleRow ->
                val start = ((visibleRow + 1) * 4).coerceAtMost(uiState.photos.size)
                val end = (start + 12).coerceAtMost(uiState.photos.size)
                for (index in start until end) {
                    val photo = uiState.photos[index]
                    context.imageLoader.enqueue(
                        ImageRequest.Builder(context)
                            .data(photo.uri)
                            .size(thumbnailSizePx)
                            .memoryCacheKey("album-thumb-${photo.id}-$thumbnailSizePx")
                            .diskCacheKey("album-thumb-${photo.id}-$thumbnailSizePx")
                            .build()
                    )
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(uiState.albumName.ifBlank { "相册" }, maxLines = 1)
                        if (uiState.photos.isNotEmpty()) {
                            Text(
                                text = "${uiState.photos.size} 张",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { sortMenuExpanded = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "排序")
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("按时间") },
                                onClick = {
                                    viewModel.setSortField(PhotoSortField.Time)
                                    sortMenuExpanded = false
                                },
                                trailingIcon = {
                                    if (uiState.sortOption.field == PhotoSortField.Time) {
                                        Text("✓")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("按名称") },
                                onClick = {
                                    viewModel.setSortField(PhotoSortField.Name)
                                    sortMenuExpanded = false
                                },
                                trailingIcon = {
                                    if (uiState.sortOption.field == PhotoSortField.Name) {
                                        Text("✓")
                                    }
                                }
                            )
                        }
                    }
                    IconButton(onClick = viewModel::toggleSortDirection) {
                        Icon(
                            imageVector = if (uiState.sortOption.direction == PhotoSortDirection.Ascending) {
                                Icons.Default.ArrowUpward
                            } else {
                                Icons.Default.ArrowDownward
                            },
                            contentDescription = if (uiState.sortOption.direction == PhotoSortDirection.Ascending) {
                                "升序"
                            } else {
                                "降序"
                            }
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )

                uiState.errorMessage != null -> Text(
                    text = uiState.errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center)
                )

                uiState.photos.isEmpty() -> Text(
                    text = "这个相册里没有图片",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(1.dp),
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    itemsIndexed(uiState.photos, key = { _, photo -> photo.id }) { index, photo ->
                        val request = remember(photo.id, thumbnailSizePx) {
                            ImageRequest.Builder(context)
                                .data(photo.uri)
                                .size(thumbnailSizePx)
                                .memoryCacheKey("album-thumb-${photo.id}-$thumbnailSizePx")
                                .diskCacheKey("album-thumb-${photo.id}-$thumbnailSizePx")
                                .build()
                        }
                        AsyncImage(
                            model = request,
                            contentDescription = photo.displayName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onOpenPhoto(index, uiState.sortOption) },
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }
    }
}
