package com.example.travlr.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travlr.LocalUnitSystem
import com.example.travlr.data.LocationPoint
import com.example.travlr.data.LocationPointDao
import com.example.travlr.data.SessionDao
import com.example.travlr.ui.viewmodel.WrappedViewModel
import com.example.travlr.util.GeoUtils
import com.example.travlr.util.UnitFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class WrappedStats(
    val totalDistance: Double,
    val longestTripDistance: Double,
    val topSpeed: Float,
    val totalTrackedTimeMs: Long,
    val sessionCount: Int,
    val mostActiveHour: Int?,
    val favoritePlace: GeoUtils.Place?,
    val favoritePlaceName: String?,
    val farthestPoint: LocationPoint?,
    val farthestPointName: String?,
    val farthestDistanceFromHome: Float,
    val homeBase: GeoUtils.Place?,
    val totalPoints: Int
)

// Page color themes — each page gets a unique gradient
private data class PageTheme(
    val top: Color,
    val bottom: Color,
    val accent: Color
)

private val pageThemes = listOf(
    PageTheme(Color(0xFF1A1A2E), Color(0xFF16213E), Color(0xFFE94560)),     // intro - dark navy/red
    PageTheme(Color(0xFF0F3460), Color(0xFF533483), Color(0xFF00FFF5)),     // distance - blue/purple/cyan
    PageTheme(Color(0xFF2D1B69), Color(0xFF11998E), Color(0xFFFFE066)),     // trips - purple/teal/gold
    PageTheme(Color(0xFF1B1B3A), Color(0xFF693668), Color(0xFFF5A623)),     // time - dark/magenta/orange
    PageTheme(Color(0xFFE8175D), Color(0xFFCC5333), Color(0xFFFFFFFF)),     // top speed - red/orange/white
    PageTheme(Color(0xFF0B486B), Color(0xFF3B8686), Color(0xFF79BD9A)),     // longest trip - ocean greens
    PageTheme(Color(0xFF4A0E4E), Color(0xFF812F89), Color(0xFFFFD700)),     // active time - purple/gold
    PageTheme(Color(0xFF1D4350), Color(0xFFA43931), Color(0xFFE8F5E9)),     // favorite place - teal/red
    PageTheme(Color(0xFF141E30), Color(0xFF243B55), Color(0xFF00D2FF)),     // farthest - dark blue/cyan
    PageTheme(Color(0xFF0F2027), Color(0xFF2C5364), Color(0xFFE94560)),     // summary
)

@Composable
fun WrappedScreen(viewModel: WrappedViewModel = viewModel(factory = WrappedViewModel.Factory)) {
    val context = LocalContext.current

    val stats by viewModel.stats.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val totalPoints by viewModel.totalPoints.collectAsState(initial = 0)

    LaunchedEffect(totalPoints) {
        viewModel.refreshStats(context)
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1A1A2E)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Color(0xFFE94560))
        }
    } else if (stats == null || stats!!.sessionCount == 0) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1A1A2E), Color(0xFF16213E))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "No journeys yet",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Start tracking to unlock\nyour Wrapped",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        val s = stats!!
        val units = LocalUnitSystem.current

        // Build pages dynamically based on available data
        val pages = buildList {
            add(WrappedPage.Intro)
            add(WrappedPage.Stat("Total Distance", UnitFormatter.formatDistance(s.totalDistance, units), "That's how far your\nfeet have taken you"))
            add(WrappedPage.Stat("Trips Taken", "${s.sessionCount}", if (s.sessionCount == 1) "Your first adventure" else "Each one a story"))
            add(WrappedPage.Stat("Time Explored", formatDurationLong(s.totalTrackedTimeMs), "Spent discovering\nthe world around you"))
            add(WrappedPage.Stat("Top Speed", UnitFormatter.formatSpeed(s.topSpeed, units), "Your fastest moment"))
            add(WrappedPage.Stat("Longest Trip", UnitFormatter.formatDistance(s.longestTripDistance, units), "Your most epic\nsingle journey"))
            if (s.mostActiveHour != null) {
                add(WrappedPage.Stat("Most Active", GeoUtils.formatHourPeriod(s.mostActiveHour), "That's your prime\nexploring time"))
            }
            if (s.favoritePlace != null) {
                val fav = s.favoritePlace
                val favDisplay = s.favoritePlaceName
                    ?: "%.4f, %.4f".format(fav.centerLat, fav.centerLon)
                add(WrappedPage.Stat(
                    "Favorite Spot",
                    favDisplay,
                    "${fav.visitCount} trips keep bringing\nyou back here"
                ))
            }
            if (s.farthestPoint != null) {
                val farDisplay = s.farthestPointName
                    ?: "%.4f, %.4f".format(s.farthestPoint.latitude, s.farthestPoint.longitude)
                add(WrappedPage.Stat(
                    "Farthest You've Been",
                    UnitFormatter.formatDistance(s.farthestDistanceFromHome.toDouble(), units),
                    farDisplay
                ))
            }
            add(WrappedPage.Summary(s))
        }

        val pagerState = rememberPagerState(pageCount = { pages.size })

        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val theme = pageThemes[pageIndex % pageThemes.size]
                when (val page = pages[pageIndex]) {
                    is WrappedPage.Intro -> IntroPage(theme)
                    is WrappedPage.Stat -> StatPage(page.label, page.value, page.subtitle, theme)
                    is WrappedPage.Summary -> SummaryPage(page.stats, theme)
                }
            }

            // Page indicator dots
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (isSelected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) Color.White
                                else Color.White.copy(alpha = 0.3f)
                            )
                    )
                }
            }
        }
    }
}

private sealed class WrappedPage {
    data object Intro : WrappedPage()
    data class Stat(val label: String, val value: String, val subtitle: String) : WrappedPage()
    data class Summary(val stats: WrappedStats) : WrappedPage()
}

@Composable
private fun IntroPage(theme: PageTheme) {
    var showTitle by remember { mutableStateOf(false) }
    var showSubtitle by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(300)
        showTitle = true
        delay(600)
        showSubtitle = true
        delay(800)
        showHint = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(theme.top, theme.bottom))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(800)) + slideInVertically(
                    tween(800, easing = FastOutSlowInEasing)
                ) { it / 2 }
            ) {
                Text(
                    text = "Your\nTravlr\nWrapped",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 56.sp,
                        lineHeight = 60.sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedVisibility(
                visible = showSubtitle,
                enter = fadeIn(tween(600)) + slideInVertically(
                    tween(600, easing = FastOutSlowInEasing)
                ) { it }
            ) {
                Text(
                    text = "Let's see where you've been",
                    style = MaterialTheme.typography.titleLarge,
                    color = theme.accent,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            AnimatedVisibility(
                visible = showHint,
                enter = fadeIn(tween(500))
            ) {
                Text(
                    text = "Swipe to explore",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun StatPage(label: String, value: String, subtitle: String, theme: PageTheme) {
    var showLabel by remember { mutableStateOf(false) }
    var showValue by remember { mutableStateOf(false) }
    var showSub by remember { mutableStateOf(false) }

    // Animated counter for numeric values
    val numericPart = value.takeWhile { it.isDigit() || it == '.' || it == ',' }
    val suffix = value.removePrefix(numericPart)
    val targetNumber = numericPart.replace(",", "").toDoubleOrNull()

    val animatedNumber = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(200)
        showLabel = true
        delay(400)
        showValue = true
        if (targetNumber != null) {
            animatedNumber.animateTo(
                targetValue = targetNumber.toFloat(),
                animationSpec = tween(1200, easing = FastOutSlowInEasing)
            )
        }
        delay(300)
        showSub = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(theme.top, theme.bottom))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            AnimatedVisibility(
                visible = showLabel,
                enter = fadeIn(tween(600)) + slideInVertically(
                    tween(600, easing = FastOutSlowInEasing)
                ) { it }
            ) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = 4.sp
                    ),
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedVisibility(
                visible = showValue,
                enter = fadeIn(tween(400))
            ) {
                val displayValue = if (targetNumber != null && animatedNumber.value < targetNumber.toFloat()) {
                    val animated = animatedNumber.value
                    if (numericPart.contains(".")) {
                        "%.1f".format(animated) + suffix
                    } else {
                        "%.0f".format(animated) + suffix
                    }
                } else {
                    value
                }

                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 64.sp,
                        lineHeight = 68.sp
                    ),
                    fontWeight = FontWeight.Black,
                    color = theme.accent,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedVisibility(
                visible = showSub,
                enter = fadeIn(tween(600)) + slideInVertically(
                    tween(600, easing = FastOutSlowInEasing)
                ) { it / 2 }
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    lineHeight = 26.sp
                )
            }
        }
    }
}

@Composable
private fun SummaryPage(stats: WrappedStats, theme: PageTheme) {
    val units = LocalUnitSystem.current
    var showTitle by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(300)
        showTitle = true
        delay(600)
        showStats = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(theme.top, theme.bottom))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(800)) + slideInVertically(
                    tween(800, easing = FastOutSlowInEasing)
                ) { it / 2 }
            ) {
                Text(
                    text = "Your Year\nin Review",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            AnimatedVisibility(
                visible = showStats,
                enter = fadeIn(tween(800))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryRow("Distance", UnitFormatter.formatDistance(stats.totalDistance, units), theme.accent)
                    SummaryRow("Trips", "${stats.sessionCount}", theme.accent)
                    SummaryRow("Time", formatDurationLong(stats.totalTrackedTimeMs), theme.accent)
                    SummaryRow("Top Speed", UnitFormatter.formatSpeed(stats.topSpeed, units), theme.accent)
                    SummaryRow("Longest Trip", UnitFormatter.formatDistance(stats.longestTripDistance, units), theme.accent)
                    SummaryRow("Points", "${stats.totalPoints}", theme.accent)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            AnimatedVisibility(
                visible = showStats,
                enter = fadeIn(tween(1000, delayMillis = 400))
            ) {
                Text(
                    text = "Keep exploring.",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = theme.accent,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.6f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = accent
        )
    }
}

suspend fun computeWrappedStats(
    context: android.content.Context,
    dao: LocationPointDao,
    sessionDao: SessionDao
): WrappedStats = withContext(Dispatchers.Default) {
    val sessions = sessionDao.getAllSessionsOnce()
    val allPoints = dao.getAllSessionPoints()
    val maxSpeed = dao.getMaxSpeed() ?: 0f
    val totalTrackedTime = sessionDao.getTotalTrackedTimeMs() ?: 0L
    val timestamps = dao.getAllTimestamps()

    var totalDistance = 0.0
    var longestTripDistance = 0.0

    for (session in sessions) {
        val points = dao.getPointsBySessionAscOnce(session.id)
        val dist = GeoUtils.totalDistance(points)
        totalDistance += dist
        if (dist > longestTripDistance) {
            longestTripDistance = dist
        }
    }

    val places = GeoUtils.clusterPlaces(allPoints)
    val homeBase = GeoUtils.findHomeBase(places)
    val favoritePlace = places.maxByOrNull { it.visitCount }

    val farthestResult = if (homeBase != null) {
        GeoUtils.farthestPointFrom(homeBase.centerLat, homeBase.centerLon, allPoints)
    } else null

    val mostActiveHour = GeoUtils.mostActiveHour(timestamps)

    // Reverse geocode key places
    val favPlaceName = if (favoritePlace != null) {
        withContext(Dispatchers.IO) {
            GeoUtils.reverseGeocode(context, favoritePlace.centerLat, favoritePlace.centerLon)
        }
    } else null

    val farthestName = if (farthestResult != null) {
        withContext(Dispatchers.IO) {
            GeoUtils.reverseGeocode(context, farthestResult.first.latitude, farthestResult.first.longitude)
        }
    } else null

    WrappedStats(
        totalDistance = totalDistance,
        longestTripDistance = longestTripDistance,
        topSpeed = maxSpeed,
        totalTrackedTimeMs = totalTrackedTime,
        sessionCount = sessions.size,
        mostActiveHour = mostActiveHour,
        favoritePlace = favoritePlace,
        favoritePlaceName = favPlaceName,
        farthestPoint = farthestResult?.first,
        farthestPointName = farthestName,
        farthestDistanceFromHome = farthestResult?.second ?: 0f,
        homeBase = homeBase,
        totalPoints = allPoints.size
    )
}

private fun formatDurationLong(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return when {
        hours > 24 -> "${hours / 24}d ${hours % 24}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}
