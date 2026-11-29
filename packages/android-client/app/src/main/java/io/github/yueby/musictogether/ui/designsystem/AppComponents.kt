package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.ui.graphics.compositeOver
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
) {
    Row(
        modifier = modifier
            .background(containerColor)
            .heightIn(min = 56.dp)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingContent?.let { Box(Modifier.padding(end = 12.dp)) { it() } }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            headlineContent()
            supportingContent?.let { supporting ->
                CompositionLocalProvider(
                    LocalContentColor provides MiuixTheme.colorScheme.onSurfaceVariantSummary,
                ) { supporting() }
            }
        }
        trailingContent?.let { Box(Modifier.padding(start = 12.dp)) { it() } }
    }
}

@Composable
fun AppChip(
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val container = if (selected) colors.primaryContainer else colors.surfaceContainer
    val content = if (selected) colors.onPrimaryContainer else colors.onSurface
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(AppRadii.Chip),
        color = container,
        contentColor = content,
        border = if (selected) null else BorderStroke(1.dp, colors.dividerLine),
    ) {
        Row(
            Modifier.heightIn(min = 36.dp).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leadingIcon?.let {
                it()
                Spacer(Modifier.width(6.dp))
            }
            label()
        }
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
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        minHeight = 40.dp,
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

/** Miuix `TabRow` fills its strip with `surface`, which is pure black in the dark scheme; keep it on the page colour. */
@Composable
fun AppTabRow(
    tabs: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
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
