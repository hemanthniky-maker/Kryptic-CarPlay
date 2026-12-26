package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.BookmarkCategory
import com.example.data.BookmarkEntity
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
    activeSessionTitle: String?,
    activeSessionUrl: String?,
    onOpenUrl: (String) -> Unit,
    onResumeActive: () -> Unit,
    onAddBookmark: () -> Unit,
    onEditBookmark: (BookmarkEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchText by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    val hasActiveSession = !activeSessionUrl.isNullOrBlank()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBase)
    ) {
        val isWide = maxWidth >= 600.dp
        val columns = if (isWide) 3 else 2

        LazyColumn(
            contentPadding = PaddingValues(
                start = if (isWide) 28.dp else 18.dp,
                end = if (isWide) 28.dp else 18.dp,
                top = 14.dp,
                bottom = if (isWide) 28.dp else 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.statusBars.union(WindowInsets.displayCutout)
                )
                .then(
                    if (isWide) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    else Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                )
        ) {
            // Minimal dark cinema header: brand + Parked badge + Add shortcut (+)
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KrypticBrandLockup(
                        symbolSize = 34.dp,
                        onClick = { /* already on Home */ },
                        modifier = Modifier.weight(1f)
                    )
                    ParkedBadgePill()
                    Surface(
                        color = ConsoleSurfaceHigh,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onAddBookmark)
                            .testTag("home_add_bookmark_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.add_bookmark),
                                tint = TealPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Borderless Google search / direct URL bar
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
                                contentDescription = stringResource(R.string.search_placeholder),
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
                        .height(54.dp)
                        .testTag("home_search_input")
                )
            }

            // Text + Resume hero card (no YouTube branding)
            item {
                CockpitHeroCard(
                    hasActiveSession = hasActiveSession,
                    activeTitle = activeSessionTitle?.ifBlank {
                        activeSessionUrl?.let { UrlUtils.extractHost(it) }
                    },
                    onResume = onResumeActive
                )
            }

            // Equal streaming apps grid header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.home_apps_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.home_long_press_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Equal-sized streaming app tiles (no YouTube hero bias, long-press to edit/delete)
            val rows = bookmarks.chunked(columns)
            items(rows) { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { bookmark ->
                        EqualAppTile(
                            bookmark = bookmark,
                            isWide = isWide,
                            onClick = { onOpenUrl(bookmark.url) },
                            onLongClick = { onEditBookmark(bookmark) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CockpitHeroCard(
    hasActiveSession: Boolean,
    activeTitle: String?,
    onResume: () -> Unit
) {
    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            TealContainer.copy(alpha = 0.85f),
                            ConsoleSurfaceHigh,
                            ConsoleSurface
                        )
                    )
                )
                .padding(horizontal = 22.dp, vertical = 22.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.hero_kicker).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    color = TealPrimary
                )
                Text(
                    text = stringResource(R.string.hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasActiveSession) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = TealPrimary,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onResume)
                            .testTag("hero_resume_last_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.resume_last),
                                tint = ObsidianBase,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (!activeTitle.isNullOrBlank()) {
                                    "${stringResource(R.string.resume_last)} · $activeTitle"
                                } else {
                                    stringResource(R.string.resume_last)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianBase,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteFaviconBadge(
    siteUrl: String,
    label: String,
    accentColor: Color,
    fallbackIcon: ImageVector,
    badgeSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp
) {
    val context = LocalContext.current
    val faviconUrl = remember(siteUrl) { UrlUtils.faviconUrl(siteUrl) }
    val fallbackBox: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(accentColor.copy(alpha = 0.22f))
        ) {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(badgeSize)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(faviconUrl)
                .crossfade(true)
                .build(),
            contentDescription = label,
            contentScale = ContentScale.Fit,
            loading = { fallbackBox() },
            error = { fallbackBox() },
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EqualAppTile(
    bookmark: BookmarkEntity,
    isWide: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (accentColor, icon, monogram) = streamingAppBrand(bookmark)

    Surface(
        color = ConsoleSurface,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .then(if (isWide) Modifier.height(126.dp) else Modifier.aspectRatio(1.22f))
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("quick_launch_${bookmark.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.22f),
                            ConsoleSurface
                        )
                    )
                )
                .padding(14.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                SiteFaviconBadge(
                    siteUrl = bookmark.url,
                    label = bookmark.title,
                    accentColor = accentColor,
                    fallbackIcon = icon,
                    badgeSize = 54.dp,
                    iconSize = 28.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = bookmark.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class AppBrandVisual(
    val color: Color,
    val icon: ImageVector,
    val monogram: String? = null
)

private fun streamingAppBrand(bookmark: BookmarkEntity): AppBrandVisual {
    val lowerTitle = bookmark.title.lowercase()
    val lowerUrl = bookmark.url.lowercase()
    return when {
        lowerTitle.contains("youtube music") || lowerUrl.contains("music.youtube") ->
            AppBrandVisual(Color(0xFFFF4D6D), Icons.Rounded.MusicNote)
        lowerTitle.contains("youtube") || lowerUrl.contains("youtube.com") ->
            AppBrandVisual(CrimsonVideo, Icons.Rounded.SmartDisplay)
        lowerTitle.contains("netflix") || lowerUrl.contains("netflix.com") ->
            AppBrandVisual(Color(0xFFE50914), Icons.Rounded.Movie, "N")
        lowerTitle.contains("hotstar") || lowerUrl.contains("hotstar.com") ->
            AppBrandVisual(Color(0xFF38BDF8), Icons.Rounded.LiveTv, "JH")
        lowerTitle.contains("apple tv") || lowerUrl.contains("tv.apple.com") ->
            AppBrandVisual(Color(0xFFE5E7EB), Icons.Rounded.Tv, "tv+")
        lowerTitle.contains("prime") || lowerUrl.contains("primevideo.com") ->
            AppBrandVisual(Color(0xFF00A8E1), Icons.Rounded.PlayArrow, "P")
        bookmark.category == BookmarkCategory.MUSIC.name ->
            AppBrandVisual(VioletMusic, Icons.Rounded.MusicNote)
        bookmark.category == BookmarkCategory.LIVE.name ->
            AppBrandVisual(AmberParked, Icons.Rounded.LiveTv)
        bookmark.category == BookmarkCategory.EDUCATION.name ->
            AppBrandVisual(SkyStream, Icons.Rounded.School)
        bookmark.category == BookmarkCategory.VIDEO.name ->
            AppBrandVisual(TealPrimary, Icons.Rounded.PlayArrow)
        else ->
            AppBrandVisual(SkyStream, Icons.Rounded.Public)
    }
}
