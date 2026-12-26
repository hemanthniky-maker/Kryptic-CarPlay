package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BookmarkCategory
import com.example.data.BookmarkEntity
import com.example.data.HistoryEntity
import com.example.ui.components.KrypticBrandLockup
import com.example.ui.components.ParkedBadgePill
import com.example.ui.theme.AmberParked
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceHigh
import com.example.ui.theme.CrimsonVideo
import com.example.ui.theme.ObsidianBase
import com.example.ui.theme.SkyStream
import com.example.ui.theme.TealContainer
import com.example.ui.theme.TealPrimary
import com.example.ui.theme.VioletMusic
import com.example.util.UrlUtils

@Composable
fun HomeScreen(
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    hasLastUrl: Boolean,
    onOpenUrl: (String) -> Unit,
    onResumeLast: () -> Unit,
    onOpenLibrary: () -> Unit,
    onAddBookmark: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchText by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        val isWide = maxWidth >= 600.dp
        val columns = if (isWide) 4 else 2

        LazyColumn(
            contentPadding = PaddingValues(
                start = if (isWide) 28.dp else 18.dp,
                end = if (isWide) 28.dp else 18.dp,
                top = 14.dp,
                bottom = if (isWide) 28.dp else 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Minimal Expressive Header with borderless krypticplay logo & Oxanium wordmark
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KrypticBrandLockup(
                        symbolSize = 36.dp,
                        modifier = Modifier.weight(1f)
                    )
                    ParkedBadgePill()
                }
            }

            // Expressive 32.dp Hero Surface
            item {
                MinimalHeroCard(
                    isWide = isWide,
                    hasLastUrl = hasLastUrl,
                    onLaunchYouTube = { onOpenUrl(UrlUtils.YOUTUBE_MOBILE_URL) },
                    onResumeLast = onResumeLast
                )
            }

            // Borderless Full-Pill Search Bar
            item {
                TextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (searchText.isNotBlank()) {
                                    keyboardController?.hide()
                                    onOpenUrl(searchText)
                                    searchText = ""
                                }
                            },
                            modifier = Modifier.testTag("home_search_go_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.open_youtube),
                                tint = if (searchText.isNotBlank()) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (searchText.isNotBlank()) {
                                keyboardController?.hide()
                                onOpenUrl(searchText)
                                searchText = ""
                            }
                        }
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = ConsoleSurfaceHigh,
                        unfocusedContainerColor = ConsoleSurface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = TealPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("home_search_input")
                )
            }

            // Quick Launch Section
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.quick_launch_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onAddBookmark,
                        modifier = Modifier.testTag("home_add_bookmark_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add_bookmark),
                            tint = TealPrimary
                        )
                    }
                }
            }

            val rows = bookmarks.chunked(columns)
            items(rows) { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { bookmark ->
                        MinimalQuickTile(
                            bookmark = bookmark,
                            onClick = { onOpenUrl(bookmark.url) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // Recent Section (compact, calm)
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.recent_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenLibrary,
                            modifier = Modifier.testTag("home_view_all_history")
                        ) {
                            Text(
                                text = stringResource(R.string.view_all),
                                color = TealPrimary
                            )
                        }
                    }
                }
            }

            if (history.isEmpty()) {
                item {
                    MinimalEmptyRecent(onLaunchYouTube = { onOpenUrl(UrlUtils.YOUTUBE_MOBILE_URL) })
                }
            } else {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(history.take(10), key = { it.id }) { item ->
                            MinimalRecentPill(
                                entry = item,
                                onClick = { onOpenUrl(item.url) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalHeroCard(
    isWide: Boolean,
    hasLastUrl: Boolean,
    onLaunchYouTube: () -> Unit,
    onResumeLast: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_cockpit_hero_1798247674696)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isWide) Modifier.height(196.dp) else Modifier.aspectRatio(16f / 9.2f)
            )
            .clip(RoundedCornerShape(32.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_cockpit_hero_1798247674696,
            contentDescription = stringResource(R.string.hero_title),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianBase.copy(alpha = 0.90f),
                            ObsidianBase.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth(if (isWide) 0.6f else 0.85f)) {
                Text(
                    text = stringResource(R.string.hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onLaunchYouTube,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TealPrimary,
                        contentColor = ObsidianBase
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("hero_launch_youtube_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.open_youtube),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (hasLastUrl) {
                    FilledTonalButton(
                        onClick = onResumeLast,
                        shape = CircleShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ConsoleSurfaceHigh.copy(alpha = 0.88f),
                            contentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("hero_resume_last_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.resume_last),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalQuickTile(
    bookmark: BookmarkEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accentColor, icon) = bookmarkVisuals(bookmark)

    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("quick_launch_${bookmark.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = bookmark.title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = bookmark.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MinimalRecentPill(
    entry: HistoryEntity,
    onClick: () -> Unit
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .width(210.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("recent_history_${entry.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = UrlUtils.formatRelativeTime(entry.visitedAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MinimalEmptyRecent(onLaunchYouTube: () -> Unit) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onLaunchYouTube)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(TealContainer)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = TealPrimary
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.no_recent_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.no_recent_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun bookmarkVisuals(bookmark: BookmarkEntity): Pair<Color, ImageVector> {
    val lowerTitle = bookmark.title.lowercase()
    val lowerUrl = bookmark.url.lowercase()
    return when {
        lowerTitle.contains("youtube music") || lowerUrl.contains("music.youtube") ->
            VioletMusic to Icons.Rounded.MusicNote
        lowerTitle.contains("youtube") || lowerUrl.contains("youtube.com") ->
            CrimsonVideo to Icons.Rounded.SmartDisplay
        bookmark.category == BookmarkCategory.MUSIC.name ->
            VioletMusic to Icons.Rounded.MusicNote
        bookmark.category == BookmarkCategory.LIVE.name ->
            AmberParked to Icons.Rounded.LiveTv
        bookmark.category == BookmarkCategory.EDUCATION.name ->
            SkyStream to Icons.Rounded.School
        bookmark.category == BookmarkCategory.VIDEO.name ->
            TealPrimary to Icons.Rounded.PlayArrow
        else ->
            SkyStream to Icons.Rounded.Public
    }
}
