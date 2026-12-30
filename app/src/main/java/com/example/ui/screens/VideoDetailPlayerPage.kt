package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.DownloadOption
import com.example.data.model.Episode
import com.example.data.model.MovieSubject
import com.example.data.model.SubtitleOption
import com.example.ui.components.GlassCard
import com.example.ui.components.formatBytes
import com.example.ui.state.WatchDetailState
import com.example.ui.theme.NovaGlassBorder
import com.example.ui.theme.NovaInk
import com.example.ui.theme.NovaPink
import com.example.ui.theme.NovaSuccess
import com.example.ui.theme.NovaSurface
import com.example.ui.theme.NovaSurfaceHigh
import com.example.ui.theme.NovaSurfaceHighest
import com.example.ui.theme.NovaTextMuted
import com.example.ui.theme.NovaViolet
import com.example.ui.theme.NovaVioletDeep
import com.example.ui.theme.NovaWarning

private val WarmResourceTint = Color(0xFF473E34)
private val WarmResourceBorder = Color(0x55C8A981)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoDetailPlayerPage(
    state: WatchDetailState,
    relatedSubjects: List<MovieSubject>,
    isSavedInList: Boolean,
    onClose: () -> Unit,
    onSelectEpisode: (Episode) -> Unit,
    onSelectOption: (DownloadOption) -> Unit,
    onToggleSave: (MovieSubject) -> Unit,
    onDownloadOption: (MovieSubject, Episode?, DownloadOption) -> Unit,
    onDownloadSubtitle: (MovieSubject, Episode?, SubtitleOption) -> Unit,
    onOpenRelated: (MovieSubject) -> Unit,
    onRetryLinks: () -> Unit
) {
    val detail = state.detail ?: return
    val subject = detail.subject
    val context = LocalContext.current

    var isFullscreen by remember { mutableStateOf(false) }
    var showInfoExpanded by remember(subject.subjectId) { mutableStateOf(false) }
    var selectedTab by remember(subject.subjectId) { mutableIntStateOf(0) } // 0 = For you, 1 = Sources
    var showDownloadSheet by remember { mutableStateOf(false) }
    var qualityMenuExpanded by remember { mutableStateOf(false) }
    var seasonMenuExpanded by remember { mutableStateOf(false) }

    val availableSeasons = remember(detail.episodes) {
        detail.episodes.map { it.season }.distinct().sorted()
    }
    var activeSeason by remember(subject.subjectId, availableSeasons) {
        mutableIntStateOf(state.selectedEpisode?.season ?: availableSeasons.firstOrNull() ?: 1)
    }
    LaunchedEffect(state.selectedEpisode?.season) {
        state.selectedEpisode?.season?.let { activeSeason = it }
    }

    val seasonEpisodes = remember(detail.episodes, activeSeason) {
        detail.episodes.filter { it.season == activeSeason }
    }

    val options = state.links?.downloads.orEmpty()
    val captions = state.links?.captions.orEmpty()
    val activeOption = state.selectedOption ?: options.firstOrNull()
    val filteredRelated = remember(relatedSubjects, subject.subjectId) {
        relatedSubjects.filter { it.subjectId != subject.subjectId }
    }

    val epLabel = state.selectedEpisode?.let { "S${it.season}E${it.episode}" }
    val resLabel = activeOption?.let { if (it.resolution > 0) "${it.resolution}p" else it.format }
    val subtitleText = listOfNotNull(epLabel, resLabel).joinToString(" • ")
        .ifBlank { subject.genre.ifBlank { "Video" } }

    BackHandler(onBack = {
        when {
            isFullscreen -> isFullscreen = false
            else -> onClose()
        }
    })

    val shareTitle: () -> Unit = {
        val text = buildString {
            append(subject.title)
            if (subject.releaseDate.isNotBlank()) append(" (${subject.releaseDate.take(4)})")
            if (subject.imdb.isNotBlank() && subject.imdb != "0") append("\nIMDb: ${subject.imdb}")
            if (subject.genre.isNotBlank()) append("\nGenre: ${subject.genre}")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, subject.title))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaInk)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Pinned 16:9 video player / backdrop area
            val playerModifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            }

            if (activeOption != null) {
                EmbeddedExoPlayerBox(
                    url = activeOption.url,
                    title = subject.title,
                    subtitle = subtitleText,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = { isFullscreen = !isFullscreen },
                    onBack = { if (isFullscreen) isFullscreen = false else onClose() },
                    onOpenSources = { selectedTab = 1 },
                    modifier = playerModifier
                )
            } else {
                PosterLoadingHeader(
                    subject = subject,
                    isLoading = state.isLoadingDetail || state.isLoadingLinks,
                    error = state.error,
                    onBack = onClose,
                    onRetry = onRetryLinks,
                    modifier = playerModifier
                )
            }

            if (!isFullscreen) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = 92.dp)
                ) {
                    Spacer(Modifier.height(14.dp))

                    // 2. Title + Info > row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = subject.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showInfoExpanded = !showInfoExpanded }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("player_info_toggle"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.player_info),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NovaTextMuted
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_view_details),
                                tint = NovaTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // 3. Metadata line (movie icon | amber star 6.4 | 2026 | country | genre)
                    MetadataStrip(
                        subject = subject,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )

                    // Expandable synopsis/details panel
                    AnimatedVisibility(visible = showInfoExpanded) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            if (subject.description.isNotBlank()) {
                                Text(
                                    text = subject.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            val extraMeta = listOfNotNull(
                                subject.releaseDate.takeIf { it.isNotBlank() }?.let { "Release: $it" },
                                subject.country.takeIf { it.isNotBlank() }?.let { "Country: $it" },
                                subject.genre.takeIf { it.isNotBlank() }?.let { "Genre: $it" },
                                subject.subtitles.takeIf { it.isNotBlank() }?.let { "Subtitles: $it" }
                            )
                            extraMeta.forEach { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NovaTextMuted
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 4. Horizontal action chip row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActionPill(
                            icon = Icons.Rounded.Download,
                            label = stringResource(R.string.player_download),
                            testTag = "player_action_download",
                            onClick = {
                                if (options.size == 1) {
                                    onDownloadOption(subject, state.selectedEpisode, options.first())
                                } else if (options.isNotEmpty()) {
                                    showDownloadSheet = true
                                } else {
                                    onRetryLinks()
                                }
                            }
                        )
                        ActionPill(
                            icon = if (isSavedInList) Icons.Rounded.BookmarkAdded else Icons.Rounded.PlaylistAdd,
                            label = stringResource(
                                if (isSavedInList) R.string.player_saved else R.string.player_add_to_list
                            ),
                            highlighted = isSavedInList,
                            testTag = "player_action_list",
                            onClick = { onToggleSave(subject) }
                        )
                        ActionPill(
                            icon = Icons.Rounded.Share,
                            label = stringResource(R.string.player_share),
                            testTag = "player_action_share",
                            onClick = shareTitle
                        )
                        ActionPill(
                            icon = Icons.Rounded.Info,
                            label = stringResource(R.string.player_view_details),
                            highlighted = showInfoExpanded,
                            testTag = "player_action_details",
                            onClick = { showInfoExpanded = !showInfoExpanded }
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    // 5. Resources section
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.player_resources),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(Modifier.width(10.dp))
                        val resourceSummary = buildString {
                            if (activeOption != null) {
                                if (activeOption.resolution > 0) append("${activeOption.resolution}p ")
                                append(activeOption.format)
                                if (activeOption.sizeBytes > 0) append(" • ${formatBytes(activeOption.sizeBytes)}")
                            } else if (state.isLoadingLinks || state.isLoadingDetail) {
                                append("Fetching sources…")
                            } else {
                                append("No sources yet")
                            }
                        }
                        Text(
                            text = resourceSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = NovaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // Season & quality dropdown pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (availableSeasons.size > 1) {
                            Box {
                                SelectorDropdownPill(
                                    label = "Season $activeSeason",
                                    onClick = { seasonMenuExpanded = true },
                                    testTag = "player_season_dropdown"
                                )
                                DropdownMenu(
                                    expanded = seasonMenuExpanded,
                                    onDismissRequest = { seasonMenuExpanded = false },
                                    containerColor = NovaSurfaceHigh
                                ) {
                                    availableSeasons.forEach { season ->
                                        DropdownMenuItem(
                                            text = { Text("Season $season", color = Color.White) },
                                            onClick = {
                                                activeSeason = season
                                                seasonMenuExpanded = false
                                                detail.episodes.firstOrNull { it.season == season }
                                                    ?.let(onSelectEpisode)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (options.isNotEmpty()) {
                            Box {
                                val label = activeOption?.let {
                                    val q = if (it.resolution > 0) "${it.resolution}p" else it.format
                                    val hd = if (it.resolution >= 720) " HD" else ""
                                    "$q$hd"
                                } ?: "Quality"
                                SelectorDropdownPill(
                                    label = label,
                                    onClick = { qualityMenuExpanded = true },
                                    testTag = "player_quality_dropdown"
                                )
                                DropdownMenu(
                                    expanded = qualityMenuExpanded,
                                    onDismissRequest = { qualityMenuExpanded = false },
                                    containerColor = NovaSurfaceHigh
                                ) {
                                    options.forEach { opt ->
                                        val optLabel = buildString {
                                            if (opt.resolution > 0) append("${opt.resolution}p ")
                                            append(opt.format)
                                            if (opt.sizeBytes > 0) append(" (${formatBytes(opt.sizeBytes)})")
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = optLabel,
                                                    color = if (opt == activeOption) NovaViolet else Color.White
                                                )
                                            },
                                            onClick = {
                                                qualityMenuExpanded = false
                                                onSelectOption(opt)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Highlighted active resource card (matching warm tinted full-width bar in reference)
                    Surface(
                        onClick = {
                            if (options.size > 1) {
                                qualityMenuExpanded = true
                            } else if (options.isEmpty()) {
                                onRetryLinks()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = WarmResourceTint,
                        border = BorderStroke(1.dp, WarmResourceBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .heightIn(min = 52.dp)
                            .testTag("player_active_resource_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = buildString {
                                    append(subject.title)
                                    if (epLabel != null) append(" • $epLabel")
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Episodes strip for series
                    if (seasonEpisodes.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(seasonEpisodes, key = { "${it.season}:${it.episode}" }) { ep ->
                                val selected = state.selectedEpisode == ep
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectEpisode(ep) },
                                    label = {
                                        Text(
                                            text = "%02d".format(ep.episode),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = NovaSurfaceHigh,
                                        labelColor = Color.White,
                                        selectedContainerColor = NovaVioletDeep,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("episode_chip_${ep.season}_${ep.episode}")
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    // 6. Tabs: For you | Sources
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerTabItem(
                            label = stringResource(R.string.player_for_you),
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            testTag = "player_tab_for_you"
                        )
                        PlayerTabItem(
                            label = if (options.isNotEmpty()) {
                                "${stringResource(R.string.player_sources)} (${options.size})"
                            } else {
                                stringResource(R.string.player_sources)
                            },
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            testTag = "player_tab_sources"
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    if (selectedTab == 0) {
                        // 3-column "For you" poster grid matching screenshot
                        RelatedPosterGrid(
                            items = filteredRelated,
                            onOpen = onOpenRelated
                        )
                    } else {
                        // Real Sources + Subtitles list
                        SourcesTabContent(
                            subject = subject,
                            episode = state.selectedEpisode,
                            options = options,
                            captions = captions,
                            activeOption = activeOption,
                            isLoading = state.isLoadingLinks,
                            error = state.error,
                            onSelectOption = onSelectOption,
                            onDownloadOption = { opt -> onDownloadOption(subject, state.selectedEpisode, opt) },
                            onDownloadSubtitle = { sub -> onDownloadSubtitle(subject, state.selectedEpisode, sub) },
                            onRetry = onRetryLinks
                        )
                    }
                }
            }
        }

        // 7. Floating bottom Download pill CTA (matching reference screenshot)
        if (!isFullscreen && options.isNotEmpty()) {
            Surface(
                onClick = {
                    if (options.size == 1) {
                        onDownloadOption(subject, state.selectedEpisode, options.first())
                    } else {
                        showDownloadSheet = true
                    }
                },
                shape = RoundedCornerShape(32.dp),
                color = NovaSuccess,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
                    .shadow(12.dp, RoundedCornerShape(32.dp))
                    .heightIn(min = 50.dp)
                    .testTag("player_floating_download_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 30.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.cd_download),
                        tint = NovaInk,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.player_download),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = NovaInk
                    )
                }
            }
        }
    }

    if (showDownloadSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDownloadSheet = false },
            sheetState = sheetState,
            containerColor = NovaSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.player_choose_quality),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                options.forEach { opt ->
                    GlassCard(
                        strong = opt == activeOption,
                        onClick = {
                            showDownloadSheet = false
                            onDownloadOption(subject, state.selectedEpisode, opt)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (opt.resolution > 0) "${opt.resolution}p " else ""}${opt.format}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = listOfNotNull(
                                        opt.sizeBytes.takeIf { it > 0 }?.let(::formatBytes),
                                        opt.codec.takeIf { it.isNotBlank() }
                                    ).joinToString(" • ").ifBlank { "MP4 Video" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NovaTextMuted
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.cd_download),
                                tint = NovaSuccess
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterLoadingHeader(
    subject: MovieSubject,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color.Black)) {
        if (subject.coverUrl.isNotBlank()) {
            AsyncImage(
                model = subject.coverUrl,
                contentDescription = stringResource(R.string.cd_movie_poster),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.65f),
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.80f)
                        )
                    )
                )
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .testTag("player_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = Color.White
            )
        }
        if (isLoading) {
            CircularProgressIndicator(
                color = NovaViolet,
                modifier = Modifier
                    .size(34.dp)
                    .align(Alignment.Center)
            )
        } else if (error != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun MetadataStrip(subject: MovieSubject, modifier: Modifier = Modifier) {
    val year = subject.releaseDate.take(4).takeIf { it.length == 4 }
    val firstGenre = subject.genre.split(",", "/").firstOrNull()?.trim()?.takeIf { it.isNotBlank() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Movie,
            contentDescription = null,
            tint = NovaTextMuted,
            modifier = Modifier.size(15.dp)
        )
        if (subject.imdb.isNotBlank() && subject.imdb != "0") {
            Text("|", color = NovaTextMuted.copy(alpha = 0.45f), style = MaterialTheme.typography.bodySmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = NovaWarning,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = subject.imdb,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = NovaWarning
                )
            }
        }
        listOfNotNull(year, subject.country.takeIf { it.isNotBlank() }, firstGenre).forEach { part ->
            Text("|", color = NovaTextMuted.copy(alpha = 0.45f), style = MaterialTheme.typography.bodySmall)
            Text(
                text = part,
                style = MaterialTheme.typography.bodySmall,
                color = NovaTextMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    highlighted: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (highlighted) NovaVioletDeep.copy(alpha = 0.45f) else NovaSurfaceHigh,
        border = if (highlighted) BorderStroke(1.dp, NovaViolet) else null,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) NovaViolet else Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SelectorDropdownPill(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = NovaSurfaceHigh,
        border = BorderStroke(1.dp, NovaSurfaceHighest),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PlayerTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (selected) Color.White else NovaTextMuted
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 56.dp else 0.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) Color.White else Color.Transparent)
        )
    }
}

@Composable
private fun RelatedPosterGrid(
    items: List<MovieSubject>,
    onOpen: (MovieSubject) -> Unit
) {
    if (items.isEmpty()) {
        Text(
            text = "No related titles loaded yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = NovaTextMuted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items.take(12).chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpen(item) }
                            .testTag("related_card_${item.subjectId}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(NovaSurfaceHigh)
                        ) {
                            if (item.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = item.coverUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Movie,
                                    contentDescription = null,
                                    tint = NovaViolet,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .align(Alignment.Center)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = if (item.subjectType == 2) "Series" else "Movie",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SourcesTabContent(
    subject: MovieSubject,
    episode: Episode?,
    options: List<DownloadOption>,
    captions: List<SubtitleOption>,
    activeOption: DownloadOption?,
    isLoading: Boolean,
    error: String?,
    onSelectOption: (DownloadOption) -> Unit,
    onDownloadOption: (DownloadOption) -> Unit,
    onDownloadSubtitle: (SubtitleOption) -> Unit,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isLoading) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NovaPink)
                Spacer(Modifier.width(10.dp))
                Text("Loading streams…", color = NovaTextMuted, style = MaterialTheme.typography.bodyMedium)
            }
        } else if (error != null && options.isEmpty()) {
            GlassCard {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onRetry) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry")
                }
            }
        } else {
            options.forEach { opt ->
                val isSelected = opt == activeOption
                GlassCard(strong = isSelected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${if (opt.resolution > 0) "${opt.resolution}p " else ""}${opt.format}" +
                                    if (isSelected) " • Playing" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) NovaViolet else Color.White
                            )
                            Text(
                                text = listOfNotNull(
                                    opt.sizeBytes.takeIf { it > 0 }?.let(::formatBytes),
                                    opt.codec.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { "MP4 Video" },
                                style = MaterialTheme.typography.bodySmall,
                                color = NovaTextMuted
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { onDownloadOption(opt) },
                                modifier = Modifier.testTag("source_download_${opt.resolution}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = stringResource(R.string.cd_download),
                                    tint = NovaSuccess
                                )
                            }
                            Button(
                                onClick = { onSelectOption(opt) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) NovaSurfaceHighest else NovaVioletDeep
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isSelected) "Active" else "Play")
                            }
                        }
                    }
                }
            }
        }

        if (captions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.player_subtitles),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            captions.forEach { sub ->
                GlassCard(onClick = { onDownloadSubtitle(sub) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = NovaViolet, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(sub.languageName, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                if (sub.sizeBytes > 0) {
                                    Text(formatBytes(sub.sizeBytes), style = MaterialTheme.typography.labelSmall, color = NovaTextMuted)
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.cd_download),
                            tint = NovaTextMuted
                        )
                    }
                }
            }
        }
    }
}
