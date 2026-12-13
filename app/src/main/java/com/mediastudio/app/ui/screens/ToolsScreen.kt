package com.mediastudio.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mediastudio.app.model.ToolCategory
import com.mediastudio.app.model.ToolId
import com.mediastudio.app.ui.components.IosGroupedCard
import com.mediastudio.app.ui.components.IosSectionHeader
import com.mediastudio.app.ui.components.IosSettingRow
import com.mediastudio.app.ui.theme.IosTheme

@Composable
fun ToolsScreen(
    onOpenTool: (ToolId) -> Unit,
) {
    val colors = IosTheme.colors
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ToolCategory?>(null) }

    val filtered = remember(query, selectedCategory) {
        ToolId.entries.filter { tool ->
            val matchCat = selectedCategory == null || tool.category == selectedCategory
            val matchQ = query.isBlank() ||
                tool.title.contains(query, ignoreCase = true) ||
                tool.subtitle.contains(query, ignoreCase = true)
            matchCat && matchQ
        }
    }

    val grouped = remember(filtered) {
        filtered.groupBy { it.category }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text(
                    text = "Studio Tools",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.labelPrimary,
                )
                Text(
                    text = "All 15 Modules • ${ToolId.entries.size} Pro Tools",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.labelSecondary,
                )
            }
        }

        // Clean iOS Search Field
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search trim, LUT, loudnorm, NLE, viral...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.cardBackground,
                    unfocusedContainerColor = colors.cardBackground,
                    focusedBorderColor = colors.blue,
                    unfocusedBorderColor = colors.separator.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Category Filter Pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    CategoryPill("All", selectedCategory == null) { selectedCategory = null }
                }
                items(ToolCategory.entries) { cat ->
                    CategoryPill(cat.title, selectedCategory == cat) { selectedCategory = cat }
                }
            }
        }

        // Grouped Apple Settings-style sections
        grouped.forEach { (category, tools) ->
            item(key = category.name) {
                Column {
                    IosSectionHeader(category.title)
                    IosGroupedCard {
                        tools.forEachIndexed { idx, tool ->
                            val (icon, tint) = iconForCategory(category)
                            IosSettingRow(
                                title = tool.title,
                                subtitle = tool.subtitle,
                                icon = icon,
                                iconTint = tint,
                                trailingText = "M${tool.moduleNumber}",
                                showDivider = idx < tools.lastIndex,
                                onClick = { onOpenTool(tool) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = IosTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.blue else colors.cardBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else colors.labelSecondary,
        )
    }
}

@Composable
private fun iconForCategory(cat: ToolCategory): Pair<ImageVector, Color> {
    val c = IosTheme.colors
    return when (cat) {
        ToolCategory.EDIT -> Icons.Rounded.Tune to c.blue
        ToolCategory.AUDIO -> Icons.Rounded.GraphicEq to c.pink
        ToolCategory.VISUAL -> Icons.Rounded.MovieFilter to c.indigo
        ToolCategory.AI_CREATOR -> Icons.Rounded.AutoAwesome to c.orange
        ToolCategory.NLE_POWER -> Icons.Rounded.Layers to c.teal
    }
}
