package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassScrollableTabRow
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight

/** Shared layout rhythm tokens so cards, flat lists, headers, and covers stay aligned across screens. */
object AppSpacing {
    val CardHorizontal = 12.dp
    val PageHorizontal = 16.dp
    val CardContent = 16.dp
    val CardSectionHeaderStart = 28.dp
    val ListBottom = 16.dp
}

/** Shared corner radius tokens keyed by artwork/component scale. */
object AppRadii {
    val CoverSmall = 8.dp
    val CoverMedium = 10.dp
    val CoverLarge = 12.dp
    val CoverHero = 14.dp
    val Chip = 16.dp
}

@Composable
fun AppListItem(
    headlineContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    supportingContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    containerColor: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(horizontal = AppSpacing.PageHorizontal, vertical = 8.dp),
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    onClickLabel: String? = null,
) {
    BasicComponent(
        modifier = modifier.fillMaxWidth().background(containerColor),
        startAction = leadingContent,
        endActions = trailingContent?.let { action -> { action() } },
        insideMargin = contentPadding,
        onClick = onClick,
        onClickLabel = onClickLabel,
        enabled = enabled,
    ) {
        headlineContent()
        supportingContent?.let { supporting ->
            CompositionLocalProvider(
                LocalContentColor provides MiuixTheme.colorScheme.onSurfaceVariantSummary,
            ) { supporting() }
        }
    }
}

@Composable
fun AppChip(
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val selection by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(160),
        label = "chipSelection",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = RoundedCornerShape(AppRadii.Chip),
        color = lerp(colors.surfaceContainer, colors.primaryContainer, selection),
        contentColor = lerp(colors.onSurface, colors.onPrimaryContainer, selection),
        border = if (selection == 1f) null else BorderStroke(
            1.dp,
            colors.dividerLine.copy(alpha = colors.dividerLine.alpha * (1f - selection)),
        ),
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .drawBehind {
                    if (selection > 0f) {
                        val halfWidth = 7.dp.toPx() * selection
                        val y = size.height - 5.dp.toPx()
                        drawLine(
                            color = colors.onPrimaryContainer,
                            start = Offset(center.x - halfWidth, y),
                            end = Offset(center.x + halfWidth, y),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            alpha = selection,
                        )
                    }
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) { label() }
    }
}

/** Non-interactive status pill for static labels (e.g. admin role) so they don't expose fake click affordance. */
@Composable
fun AppTag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MiuixTheme.colorScheme.primaryContainer,
    contentColor: Color = MiuixTheme.colorScheme.onPrimaryContainer,
) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = FontWeight.Medium,
        color = contentColor,
        maxLines = 1,
    )
}

@Composable
fun AppTextAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MiuixTheme.colorScheme.primary,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalInGlassSurface.current) {
        val role = when {
            contentColor == MiuixTheme.colorScheme.error -> top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Destructive
            contentColor == MiuixTheme.colorScheme.primary -> top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Primary
            else -> top.yukonga.miuix.kmp.glass.GlassDialogButtonRole.Normal
        }
        top.yukonga.miuix.kmp.glass.GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = role,
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            content = content,
        )
    } else {
        Button(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            minHeight = 48.dp,
            colors = ButtonDefaults.buttonColors(
                color = Color.Transparent,
                disabledColor = Color.Transparent,
                contentColor = contentColor,
                disabledContentColor = contentColor.copy(alpha = 0.4f),
            ),
            insideMargin = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            content = content,
        )
    }
}

internal val LocalInGlassSurface = staticCompositionLocalOf { false }

@Composable
internal fun AppGroupCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalInGlassSurface.current) {
        GlassCard(modifier = modifier, onClick = onClick, content = content)
    } else {
        Card(modifier = modifier, onClick = onClick, content = content)
    }
}

/** Miuix `TabRow` fills its strip with `surface`, which is pure black in the dark scheme; keep it on the page colour. */
@Composable
fun AppTabRow(
    tabs: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdrop = LocalHeaderBackdrop.current
    val glass = LocalPageGlassEnabled.current
    if (glass && backdrop != null) {
        if (tabs.size <= 3) {
            GlassSegmentedTabRow(
                tabs = tabs,
                selectedIndex = selectedTabIndex,
                onSelect = onTabSelected,
                backdrop = backdrop,
                modifier = modifier,
                height = 48.dp,
            )
        } else {
            GlassScrollableTabRow(
                tabs = tabs,
                selectedIndex = selectedTabIndex,
                onSelect = onTabSelected,
                backdrop = backdrop,
                modifier = modifier,
                contentPadding = PaddingValues(horizontal = 6.dp),
                height = 48.dp,
            )
        }
        return
    }
    if (glass) {
        GlassScrollableTabRow(
            tabs = tabs,
            selectedIndex = selectedTabIndex,
            onSelect = onTabSelected,
            backdrop = null,
            modifier = modifier,
            contentPadding = PaddingValues(horizontal = 6.dp),
            height = 48.dp,
        )
        return
    }
    val page = LocalAppPageBackground.current.takeIf { it != Color.Unspecified } ?: MiuixTheme.colorScheme.background
    TabRow(
        tabs = tabs,
        selectedTabIndex = selectedTabIndex,
        onTabSelected = onTabSelected,
        modifier = modifier,
        colors = TabRowDefaults.tabRowColors(
            backgroundColor = page,
            selectedBackgroundColor = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.12f).compositeOver(page),
        ),
    )
}

/** Fill for controls sitting directly on the page; Miuix container colours can equal the page in dark themes. */
@Composable
fun appRaisedSurfaceColor(): Color {
    val page = LocalAppPageBackground.current.takeIf { it != Color.Unspecified } ?: MiuixTheme.colorScheme.background
    return MiuixTheme.colorScheme.onBackground.copy(alpha = 0.07f).compositeOver(page)
}

/** Elevated surface for modal dialogs and sheets so they separate cleanly from dark and pure-black pages. */
@Composable
fun appOverlaySurfaceColor(): Color = if (LocalAppIsDark.current) {
    MiuixTheme.colorScheme.surfaceContainerHigh
} else {
    MiuixTheme.colorScheme.surfaceContainer
}
