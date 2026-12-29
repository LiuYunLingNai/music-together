package io.github.yueby.musictogether.ui.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun AppStateColumn(
    modifier: Modifier,
    spacing: Dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val verticalPadding = when {
            maxHeight < 160.dp -> 8.dp
            maxHeight < 320.dp -> 16.dp
            else -> 48.dp
        }
        // A lazy list item already scrolls with its parent.
        val scroll = if (constraints.hasBoundedHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier
        Column(
            modifier = Modifier.fillMaxWidth().then(scroll).padding(
                horizontal = if (maxWidth < 360.dp) 16.dp else 32.dp,
                vertical = verticalPadding,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
fun AppEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    AppStateColumn(modifier, spacing = 8.dp) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp), tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        summary?.let {
            Text(
                it,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
        if (actionText != null && onAction != null) {
            AppButton(text = actionText, onClick = onAction, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
fun AppLoadingState(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    AppStateColumn(modifier, spacing = 12.dp) {
        CircularProgressIndicator()
        label?.let {
            Text(
                it,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun AppSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    alignedToCard: Boolean = true,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(end = AppSpacing.PageHorizontal, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallTitle(
            text = title,
            modifier = Modifier.weight(1f),
            textColor = MiuixTheme.colorScheme.onBackgroundVariant,
            insideMargin = PaddingValues(
                start = if (alignedToCard) AppSpacing.CardSectionHeaderStart else AppSpacing.PageHorizontal,
                end = 8.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        )
        trailing?.let { action ->
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) { action() }
        }
    }
}

@Composable
fun AppListLoadingFooter(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
    }
}

@Composable
fun AppListErrorFooter(
    text: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = AppSpacing.CardHorizontal, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppButton(
            text = text,
            onClick = onRetry,
            primary = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun AppListEndFooter(
    text: String = "已经到底了",
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(horizontal = AppSpacing.PageHorizontal, vertical = 18.dp),
        textAlign = TextAlign.Center,
        style = MiuixTheme.textStyles.footnote1,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}
