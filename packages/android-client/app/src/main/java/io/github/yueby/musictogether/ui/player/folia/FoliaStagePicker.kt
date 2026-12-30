package io.github.yueby.musictogether.ui.player.folia

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import io.github.yueby.musictogether.ui.player.IconButton
import io.github.yueby.musictogether.ui.player.Surface
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
internal fun FoliaStagePicker(selected: FoliaStageMode, onSelect: (FoliaStageMode) -> Unit, onDismiss: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Column(
        Modifier.fillMaxSize().background(Color(0xE8080A0F))
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Folia 舞台", color = Color.White, style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.SemiBold)
                Text("20 种内建歌词舞台 · 实时渲染", color = Color.White.copy(alpha = 0.72f), style = MiuixTheme.textStyles.footnote1)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(Lucide.X, "关闭舞台选择", tint = Color.White)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(148.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 20.dp).overScrollVertical(),
        ) {
            items(FoliaStageMode.entries, key = { it.id }) { mode ->
                val isSelected = mode == selected
                val shape = RoundedCornerShape(16.dp)
                Surface(
                    color = if (isSelected) colors.primaryContainer.copy(alpha = 0.88f) else colors.surfaceContainerHigh.copy(alpha = 0.78f),
                    shape = shape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .border(
                            BorderStroke(
                                1.dp,
                                if (isSelected) colors.primary.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
                            ),
                            shape,
                        )
                        .semantics { this.selected = isSelected },
                ) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onSelect(mode) }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                mode.label,
                                color = if (isSelected) colors.onPrimaryContainer else Color.White,
                                style = MiuixTheme.textStyles.title4,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (isSelected) "当前舞台" else "点按切换",
                                color = if (isSelected) colors.onPrimaryContainer.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.64f),
                                style = MiuixTheme.textStyles.footnote1,
                                maxLines = 1,
                            )
                        }
                        if (isSelected) Icon(Lucide.Check, "当前舞台", Modifier.size(20.dp), tint = colors.onPrimaryContainer)
                    }
                }
            }
        }
    }
}
