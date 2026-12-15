package com.spapinwar.parity.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spapinwar.parity.R
import com.spapinwar.parity.ui.Level
import com.spapinwar.parity.ui.UnraidFormat
import com.spapinwar.parity.ui.temperatureLevel
import com.spapinwar.parity.ui.theme.BrandOrange
import com.spapinwar.parity.ui.theme.Parity
import com.spapinwar.parity.ui.tileIndex
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// region Layout

/**
 * Scrolling screen body on the grouped background with pull-to-refresh and a readable width.
 * [onRefresh] null disables pull-to-refresh.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScroll(
    modifier: Modifier = Modifier,
    onRefresh: (suspend () -> Unit)? = null,
    maxWidth: Dp = 720.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val body: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
    if (onRefresh == null) {
        Box(modifier.fillMaxSize().background(Parity.colors.screen)) { body() }
    } else {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    try {
                        onRefresh()
                    } finally {
                        refreshing = false
                    }
                }
            },
            modifier = modifier.fillMaxSize().background(Parity.colors.screen),
        ) { body() }
    }
}

/** Small-caps section label with an optional trailing note. */
@Composable
fun SectionLabel(title: String, trailing: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 10.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = Parity.colors.secondaryText,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodySmall, color = Parity.colors.secondaryText)
        }
    }
}

/** Rounded grouped card. Rows inside stack with no spacing; use [CardDivider] between them. */
@Composable
fun ParityCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Parity.colors.card),
        content = content,
    )
}

@Composable
fun CardDivider(inset: Dp = 16.dp) {
    HorizontalDivider(Modifier.padding(start = inset), thickness = 0.5.dp, color = Parity.colors.divider)
}

@Composable
fun FootnoteText(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(14.dp).padding(top = 2.dp), tint = Parity.colors.secondaryText)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = Parity.colors.secondaryText)
    }
}

@Composable
fun LoadingState(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(Parity.colors.screen),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = Parity.colors.secondaryText)
    }
}

/** Centered icon, title and optional description, like ContentUnavailableView. */
@Composable
fun EmptyState(icon: ImageVector, title: String, modifier: Modifier = Modifier, description: String? = null) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(44.dp), tint = Parity.colors.secondaryText)
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (description != null) {
            Text(
                description,
                style = MaterialTheme.typography.bodyMedium,
                color = Parity.colors.secondaryText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun CenteredProgress() {
    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

// endregion

// region Hero cards

/** Gradient card used for the headline number on a screen. Content is always white-on-dark. */
@Composable
fun HeroCard(colors: List<Color>, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(colors))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun HeroCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = Color.White.copy(alpha = 0.7f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun HeroChip(text: String, icon: ImageVector, tint: Color) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = tint)
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

@Composable
fun RowScope.HeroStat(label: String, value: String) {
    Column(
        Modifier.weight(1f).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        HeroCaption(label)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Pill-shaped "go deeper" row at the bottom of a hero card. */
@Composable
fun HeroLink(text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White.copy(alpha = 0.8f))
    }
}

// endregion

// region Bits

/** Rounded-square icon tile used as a row's leading icon. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, size: Dp = 34.dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.verticalGradient(listOf(tint.lighten(0.18f), tint))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.52f), tint = Color.White)
    }
}

/** Letter tile for containers, colored from the name. */
@Composable
fun MonogramTile(name: String, size: Dp = 38.dp) {
    val letter = name.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
    val tint = tileColor(name)
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(Brush.verticalGradient(listOf(tint.lighten(0.18f), tint))),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.48f).sp)
    }
}

@Composable
fun tileColor(name: String): Color {
    val tiles = Parity.colors.tiles
    return tiles[tileIndex(name, tiles.size)]
}

fun Color.lighten(amount: Float): Color = Color(
    red = red + (1 - red) * amount,
    green = green + (1 - green) * amount,
    blue = blue + (1 - blue) * amount,
    alpha = alpha,
)

@Composable
fun StatusDot(isOn: Boolean) {
    Box(
        Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(if (isOn) Parity.colors.green else Parity.colors.secondaryText),
    )
}

@Composable
fun levelColor(level: Level, good: Color = Parity.colors.green): Color = when (level) {
    Level.GOOD -> good
    Level.WARN -> Parity.colors.orange
    Level.BAD -> Parity.colors.red
}

@Composable
fun TemperaturePill(celsius: Double) {
    val tint = levelColor(temperatureLevel(celsius))
    val description = UnraidFormat.temperature(celsius)
    Text(
        "${celsius.roundToInt()}°",
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.18f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clearAndSetSemantics { contentDescription = description },
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = tint,
    )
}

@Composable
fun UsageBar(fraction: Double, tint: Color, modifier: Modifier = Modifier, track: Color = Parity.colors.track, height: Dp = 6.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0.0, 1.0).toFloat(), label = "usage")
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(track),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(maxOf(height, maxWidth * animated))
                .clip(CircleShape)
                .background(tint),
        )
    }
}

/** Bars for the last few samples; the newest one is drawn at full strength. */
@Composable
fun Sparkline(values: List<Double>, tint: Color, modifier: Modifier = Modifier, count: Int = 10) {
    val samples = values.takeLast(count)
    val padded = List(maxOf(0, count - samples.size)) { 0.0 } + samples
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        padded.forEachIndexed { index, value ->
            val fraction by animateFloatAsState(value.coerceIn(0.0, 1.0).toFloat(), label = "spark")
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(maxOf(3.dp, maxHeight * fraction))
                        .clip(RoundedCornerShape(2.dp))
                        .background(tint.copy(alpha = if (index == padded.lastIndex) 1f else 0.4f)),
                )
            }
        }
    }
}

@Composable
fun RowScope.MetricTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    value: String,
    unit: String,
    detail: String?,
    history: List<Double>,
) {
    val description = listOfNotNull("$title: $value$unit", detail).joinToString(", ")
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(22.dp))
            .background(Parity.colors.card)
            .padding(14.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(icon, null, Modifier.size(15.dp), tint = tint)
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Parity.colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(value, fontSize = 28.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                unit,
                modifier = Modifier.padding(bottom = 3.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Parity.colors.secondaryText,
            )
        }
        Sparkline(history, tint, Modifier.fillMaxWidth().height(22.dp))
        BasicText(
            detail ?: " ",
            style = MaterialTheme.typography.bodySmall.copy(color = Parity.colors.secondaryText),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp),
        )
    }
}

/** Leading tile, title, status line and trailing accessory: the row used across every list. */
@Composable
fun EntityRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isOn: Boolean? = null,
    dimmed: Boolean = false,
    leading: @Composable () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.alpha(if (dimmed) 0.45f else 1f)) { leading() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (dimmed) Parity.colors.secondaryText else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (isOn != null) StatusDot(isOn)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Parity.colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

/** Round start/stop button with a spinner while the action runs. */
@Composable
fun RoundActionButton(icon: ImageVector, label: String, busy: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
        } else {
            FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** The app icon artwork. */
@Composable
fun AppLogo(size: Dp) {
    Image(
        painter = painterResource(R.drawable.app_logo),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .shadow(24.dp, RoundedCornerShape(size * 0.225f), ambientColor = BrandOrange, spotColor = BrandOrange)
            .size(size)
            .clip(RoundedCornerShape(size * 0.225f)),
    )
}

@Composable
fun MetricRow(title: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(
            value,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = Parity.colors.secondaryText,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Banner(message: String, icon: ImageVector, tint: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tint.copy(alpha = 0.12f))
            .padding(14.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = tint)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = tint)
    }
}

@Composable
fun ErrorBanner(message: String) = Banner(message, Icons.Rounded.Warning, Parity.colors.red)

@Composable
fun DemoBanner(message: String) = Banner(message, Icons.Rounded.PlayCircle, Parity.colors.blue)


// endregion
