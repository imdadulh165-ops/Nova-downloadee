package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DownloadStatus
import com.example.data.model.DownloadTask
import com.example.data.model.MediaKind
import com.example.ui.components.GlassCard
import com.example.ui.components.NovaEmptyState
import com.example.ui.components.formatBytes
import com.example.ui.theme.NovaPink
import com.example.ui.theme.NovaSuccess
import com.example.ui.theme.NovaViolet
import com.example.ui.theme.NovaVioletDeep

@Composable
fun DownloadsScreen(
    downloads: List<DownloadTask>,
    onRetry: (DownloadTask) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (DownloadTask) -> Unit,
    onClearFinished: () -> Unit,
    onOpenTask: (DownloadTask) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf("all") }
    val filtered = remember(downloads, filter) {
        when (filter) {
            "active" -> downloads.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED }
            "done" -> downloads.filter { it.status == DownloadStatus.COMPLETED }
            "failed" -> downloads.filter { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELLED }
            else -> downloads
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nav_downloads),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Saved to Downloads/Nova",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (downloads.any { it.status != DownloadStatus.DOWNLOADING && it.status != DownloadStatus.QUEUED }) {
                        IconButton(
                            onClick = onClearFinished,
                            modifier = Modifier.testTag("downloads_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear finished",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("all" to "All", "active" to "Active", "done" to "Done", "failed" to "Failed").forEach { (key, label) ->
                    FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("download_filter_$key"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NovaVioletDeep,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                NovaEmptyState(
                    title = if (filter == "all") "No downloads yet" else "Nothing in this filter",
                    subtitle = "Save 320kbps tracks from Music, MP4 episodes from Watch, or paste direct media links on Home."
                )
            }
        } else {
            items(filtered, key = { it.id }) { task ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NovaVioletDeep.copy(alpha = 0.28f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (task.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = task.coverUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = when (task.kind) {
                                        MediaKind.VIDEO -> Icons.Rounded.Movie
                                        MediaKind.AUDIO -> Icons.Rounded.MusicNote
                                        MediaKind.FILE -> Icons.Rounded.FolderOpen
                                    },
                                    contentDescription = null,
                                    tint = if (task.kind == MediaKind.VIDEO) NovaPink else NovaViolet
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = task.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val detailText = when (task.status) {
                                DownloadStatus.DOWNLOADING -> {
                                    val speed = if (task.speedBytesPerSec > 0) " • ${formatBytes(task.speedBytesPerSec)}/s" else ""
                                    "${formatBytes(task.downloadedBytes)} / ${formatBytes(task.totalBytes)}$speed"
                                }
                                DownloadStatus.COMPLETED -> "Completed • ${formatBytes(task.downloadedBytes)}"
                                DownloadStatus.QUEUED -> "Starting…"
                                DownloadStatus.FAILED -> task.errorMessage.ifBlank { "Download failed" }
                                DownloadStatus.CANCELLED -> "Cancelled"
                            }
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (task.status) {
                                    DownloadStatus.COMPLETED -> NovaSuccess
                                    DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                                    else -> NovaViolet
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        when (task.status) {
                            DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                                IconButton(
                                    onClick = { onCancel(task.id) },
                                    modifier = Modifier.testTag("cancel_download_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_cancel),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            DownloadStatus.COMPLETED -> {
                                IconButton(
                                    onClick = { onOpenTask(task) },
                                    modifier = Modifier.testTag("open_download_${task.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(R.string.cd_open_file),
                                        tint = NovaSuccess
                                    )
                                }
                                IconButton(onClick = { onDelete(task) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                                IconButton(onClick = { onRetry(task) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.cd_retry),
                                        tint = NovaViolet
                                    )
                                }
                                IconButton(onClick = { onDelete(task) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (task.status == DownloadStatus.DOWNLOADING) {
                        Spacer(Modifier.height(10.dp))
                        val progress = if (task.totalBytes > 0) {
                            (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        if (task.totalBytes > 0) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = NovaViolet,
                                trackColor = NovaViolet.copy(alpha = 0.2f)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = NovaViolet,
                                trackColor = NovaViolet.copy(alpha = 0.2f)
                            )
                        }
                    }
                }
            }
        }
    }
}
