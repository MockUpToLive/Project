package dev.bonki.bonkiactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.bonki.bonkiactions.R
import dev.bonki.bonkiactions.data.RunState
import dev.bonki.bonkiactions.data.label
import dev.bonki.bonkiactions.theme.BonkiSizes
import dev.bonki.bonkiactions.theme.BonkiSpacing
import dev.bonki.bonkiactions.theme.StatusColors
import dev.bonki.bonkiactions.theme.SuccessTokens

/**
 * The body of a screen whose top app bar sits on `surfaceContainer`, copied from BonkiGram's
 * `ContentSheet` (core/ui component/ContentSheet.kt): a `surface` sheet with `extraLarge` top
 * corners that scrolls under the bar.
 */
@Composable
fun ContentSheet(
    innerPadding: PaddingValues,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    surround: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable BoxScope.(contentPadding: PaddingValues) -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val sheetPadding = remember(innerPadding) { PaddingValues(top = innerPadding.calculateTopPadding()) }
    val contentPadding =
        remember(innerPadding, direction) {
            PaddingValues(
                start = innerPadding.calculateStartPadding(direction),
                top = BonkiSpacing.small,
                end = innerPadding.calculateEndPadding(direction),
                bottom = innerPadding.calculateBottomPadding(),
            )
        }
    val corner = MaterialTheme.shapes.extraLarge.topStart
    val shape = remember(corner) { SheetShape(corner) }
    Box(
        modifier
            .fillMaxSize()
            .sheetSurround(innerPadding, corner, surround)
            .padding(sheetPadding)
            .clip(shape)
            .background(color),
    ) { content(contentPadding) }
}

private fun Modifier.sheetSurround(
    innerPadding: PaddingValues,
    corner: CornerSize,
    color: Color,
): Modifier =
    drawBehind {
        if (color.alpha == 0f) return@drawBehind
        val top = innerPadding.calculateTopPadding().toPx().coerceAtMost(size.height)
        val radius = corner.toPx(size, this).coerceAtMost(size.height - top)
        drawRect(color, size = Size(size.width, top))
        drawRect(color, topLeft = Offset(0f, top), size = Size(radius, radius))
        drawRect(color, topLeft = Offset(size.width - radius, top), size = Size(radius, radius))
    }

@Immutable
private class SheetShape(private val corner: CornerSize) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val radius = corner.toPx(size, density)
        return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height + radius, CornerRadius(radius)))
    }

    override fun equals(other: Any?): Boolean = other is SheetShape && other.corner == corner

    override fun hashCode(): Int = corner.hashCode()
}

/** The status's icon, from BonkiGram's Material Symbols Rounded drawables. */
val RunState.iconRes: Int
    get() =
        when (this) {
            RunState.Success -> R.drawable.ic_check_circle_filled
            RunState.Failure -> R.drawable.ic_error
            RunState.Running -> R.drawable.ic_play_arrow_filled
            RunState.Queued -> R.drawable.ic_schedule
            RunState.Cancelled -> R.drawable.ic_cancel_filled
            RunState.Skipped -> R.drawable.ic_close
            RunState.Unknown -> R.drawable.ic_history
        }

/** A status badge's container/content pair from the theme's roles, as BonkiGram's category colors. */
@Composable
fun statusColors(state: RunState): StatusColors {
    val cs = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    return when (state) {
        RunState.Success ->
            if (dark) {
                StatusColors(SuccessTokens.DarkContainer, SuccessTokens.DarkContent)
            } else {
                StatusColors(SuccessTokens.LightContainer, SuccessTokens.LightContent)
            }
        RunState.Failure -> StatusColors(cs.errorContainer, cs.onErrorContainer)
        RunState.Running -> StatusColors(cs.primaryContainer, cs.onPrimaryContainer)
        RunState.Queued -> StatusColors(cs.tertiaryContainer, cs.onTertiaryContainer)
        else -> StatusColors(cs.surfaceContainerHighest, cs.onSurfaceVariant)
    }
}

/** A round label, as BonkiGram's chips and badges. */
@Composable
fun Pill(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
) {
    Surface(modifier = modifier, shape = CircleShape, color = container, contentColor = content) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (iconRes != null) {
                Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/** The circle behind a row's icon, as BonkiGram's CategoryIconBadge (§13.10). */
@Composable
fun IconCircle(
    iconRes: Int,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    size: Dp = BonkiSizes.leadingIconContainer,
    iconSize: Dp = BonkiSizes.inlineIcon,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** A status circle: the run state's icon in its container color. */
@Composable
fun StatusBadge(
    state: RunState,
    modifier: Modifier = Modifier,
    size: Dp = BonkiSizes.leadingIconContainer,
) {
    val pair = statusColors(state)
    IconCircle(
        iconRes = state.iconRes,
        container = pair.container,
        content = pair.content,
        modifier = modifier,
        size = size,
        contentDescription = state.label,
    )
}

/** An avatar placeholder in a circle: the name's first letter on a container role, as BonkiGram's Avatars. */
@Composable
fun InitialAvatar(
    name: String,
    index: Int,
    modifier: Modifier = Modifier,
    size: Dp = BonkiSizes.avatar,
) {
    val cs = MaterialTheme.colorScheme
    val pairs =
        listOf(
            cs.primaryContainer to cs.onPrimaryContainer,
            cs.tertiaryContainer to cs.onTertiaryContainer,
            cs.secondaryContainer to cs.onSecondaryContainer,
        )
    val pair = pairs[index.mod(pairs.size)]
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(pair.first),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.take(1).uppercase(),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = pair.second,
        )
    }
}

/** A 48 dp round button for the top bars, as BonkiGram's RoundBackButton. */
@Composable
fun RoundIconButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(48.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(BonkiSizes.icon),
            )
        }
    }
}

/** A Settings-style section header: titleSmallEmphasized in `primary` (§3.3). */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** A failed request, on `errorContainer`, with a Retry action. */
@Composable
fun ErrorCard(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.errorContainer,
        contentColor = cs.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_error),
                contentDescription = null,
                modifier = Modifier.size(BonkiSizes.inlineIcon),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            )
            if (onRetry != null) {
                TextButton(
                    onClick = onRetry,
                    colors = ButtonDefaults.textButtonColors(contentColor = cs.onErrorContainer),
                ) {
                    Text("Retry", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
}

/** A quiet hint inside a list, as BonkiGram's ListNotice. */
@Composable
fun NoticeCard(text: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cs.tertiaryContainer,
        contentColor = cs.onTertiaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp),
        )
    }
}

/** A centered hint for an empty section. */
@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
