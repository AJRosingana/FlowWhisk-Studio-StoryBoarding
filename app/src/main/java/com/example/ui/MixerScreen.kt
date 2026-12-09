package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BridgeState
import com.example.data.LayoutPresets
import com.example.data.PreSeededCatalog
import com.example.data.QuadrantState
import com.example.data.ShotAsset
import com.example.viewmodel.MAX_LAYOUT_ROWS
import com.example.viewmodel.MAX_STORYBOARD_FRAMES
import com.example.viewmodel.MIN_STORYBOARD_FRAMES
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MixerScreen(
    state: StudioUiState,
    allShots: List<ShotAsset>,
    resolveShot: (String) -> ShotAsset,
    onApplyLayoutRows: (List<Int>) -> Unit,
    onAdjustRowColumns: (Int, Int) -> Unit,
    onAddRow: () -> Unit,
    onRemoveRow: (Int) -> Unit,
    onShuffleUnpinned: () -> Unit,
    onSynthesizeAll: () -> Unit,
    onTogglePin: (Int) -> Unit,
    onCycleTake: (Int) -> Unit,
    onAssignShot: (Int, String) -> Unit,
    onOpenBridge: (Int) -> Unit,
    onSaveProject: (String, String, Boolean) -> Unit,
    onExportMarkdown: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pickerFrameIndex by remember { mutableStateOf<Int?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showLayoutSheet by remember { mutableStateOf(false) }

    // Precompute frame index ranges for each configured row (e.g. [2, 3] -> [0..1], [2..4])
    val rowSlices = remember(state.layoutRows, state.quadrants.size) {
        val result = mutableListOf<List<Int>>()
        var cursor = 0
        for (cols in state.layoutRows) {
            val end = (cursor + cols).coerceAtMost(state.quadrants.size)
            if (cursor < end) {
                result.add((cursor until end).toList())
            }
            cursor = end
        }
        result
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Cut Header, Row Layout Selector & Quick Actions
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "LAYOUT ${state.layoutSignature} · ${state.quadrants.size} FRAMES · ${state.bridges.size} BRIDGES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = state.projectTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { showLayoutSheet = true },
                            modifier = Modifier.testTag("open_layout_config_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DashboardCustomize,
                                contentDescription = "Configure storyboard rows",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                val md = onExportMarkdown()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "${state.projectTitle} — FlowWhisk Storyboard")
                                    putExtra(Intent.EXTRA_TEXT, md)
                                }
                                context.startActivity(Intent.createChooser(intent, "Export Storyboard Script"))
                            },
                            modifier = Modifier.testTag("export_storyboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.IosShare,
                                contentDescription = stringResource(R.string.action_export_script),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    // 1-Tap Non-Static Row Preset Bar
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LayoutPresets.all, key = { it.id }) { preset ->
                            val isActive = state.layoutRows == preset.rows
                            FilterChip(
                                selected = isActive,
                                onClick = { onApplyLayoutRows(preset.rows) },
                                label = {
                                    Text(
                                        text = preset.badge,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("preset_${preset.id}")
                            )
                        }
                        item(key = "custom_rows_chip") {
                            AssistChip(
                                onClick = { showLayoutSheet = true },
                                label = { Text("Custom Rows", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DashboardCustomize,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.testTag("custom_rows_chip")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onShuffleUnpinned,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shuffle_unpinned_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_shuffle), maxLines = 1)
                        }

                        Button(
                            onClick = onSynthesizeAll,
                            enabled = !state.isSynthesizingAll,
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("synthesize_all_bridges_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            if (state.isSynthesizingAll) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_synthesize_all), maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { showSaveDialog = true },
                            enabled = !state.isSavingProject,
                            modifier = Modifier
                                .weight(0.95f)
                                .testTag("save_cut_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_save_board), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Dynamic Non-Static Storyboard Rows (supports 1, 2, or 3 frames per row independently!)
        items(rowSlices.indices.toList(), key = { rIdx -> "row_${rIdx}_${rowSlices[rIdx].size}" }) { rowIdx ->
            val indices = rowSlices[rowIdx]
            val cols = indices.size
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ROW ${rowIdx + 1} · $cols ${if (cols == 1) "HERO FRAME" else "FRAMES"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            onClick = { onAdjustRowColumns(rowIdx, -1) },
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Fewer frames in row ${rowIdx + 1}",
                                tint = if (cols > 1 && state.quadrants.size > MIN_STORYBOARD_FRAMES) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                        Surface(
                            onClick = { onAdjustRowColumns(rowIdx, +1) },
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "More frames in row ${rowIdx + 1}",
                                tint = if (cols < 3 && state.quadrants.size < MAX_STORYBOARD_FRAMES) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (cols == 3) 8.dp else 10.dp)
                ) {
                    indices.forEach { frameIdx ->
                        val frame = state.quadrants[frameIdx]
                        FrameCard(
                            frame = frame,
                            shot = resolveShot(frame.shotId),
                            columnsInRow = cols,
                            onPinToggle = { onTogglePin(frameIdx) },
                            onCycleTake = { onCycleTake(frameIdx) },
                            onSwapClick = { pickerFrameIndex = frameIdx },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Dynamic In-Between Bridge Conduit Strip (B1 .. B(N-1))
        item {
            Text(
                text = "IN-BETWEEN BRIDGE CONDUITS (${state.bridges.size} TRANSITIONS)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(state.bridges.indices.toList(), key = { state.bridges[it].id }) { idx ->
            val bridge = state.bridges[idx]
            val fromQ = state.quadrants[bridge.fromQuadrantIndex]
            val toQ = state.quadrants[bridge.toQuadrantIndex]
            val fromShot = resolveShot(fromQ.shotId)
            val toShot = resolveShot(toQ.shotId)
            val resolved = bridge.resolveOption(fromShot, fromQ.take, toShot, toQ.take)

            BridgeSummaryRow(
                bridge = bridge,
                fromStem = fromShot.stem,
                toStem = toShot.stem,
                stageTitle = resolved.stageTitle,
                aiGenerated = resolved.generatedByAi,
                onClick = { onOpenBridge(idx) }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Non-Static Row Layout Configurator Bottom Sheet
    if (showLayoutSheet) {
        LayoutConfiguratorSheet(
            layoutRows = state.layoutRows,
            totalFrames = state.quadrants.size,
            onApplyPreset = { rows ->
                onApplyLayoutRows(rows)
            },
            onAdjustRow = onAdjustRowColumns,
            onAddRow = onAddRow,
            onRemoveRow = onRemoveRow,
            onDismiss = { showLayoutSheet = false }
        )
    }

    // Shot Picker Bottom Sheet
    pickerFrameIndex?.let { fIdx ->
        if (fIdx !in state.quadrants.indices) {
            pickerFrameIndex = null
            return@let
        }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var query by remember { mutableStateOf("") }
        var catFilter by remember { mutableStateOf(PreSeededCatalog.CATEGORY_ALL) }
        val filtered = remember(allShots, query, catFilter) {
            allShots.filter { shot ->
                val catMatch = catFilter == PreSeededCatalog.CATEGORY_ALL || shot.category == catFilter
                val q = query.trim().lowercase()
                val textMatch = q.isEmpty() ||
                    shot.stem.lowercase().contains(q) ||
                    shot.visual.lowercase().contains(q) ||
                    shot.origin.badge.lowercase().contains(q)
                catMatch && textMatch
            }
        }

        ModalBottomSheet(
            onDismissRequest = { pickerFrameIndex = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Assign Shot to ${state.quadrants[fIdx].slot} (${state.quadrants[fIdx].label})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(onClick = { pickerFrameIndex = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close picker")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search Flow or Whisk stems…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("picker_search_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PreSeededCatalog.categories) { cat ->
                        FilterChip(
                            selected = cat == catFilter,
                            onClick = { catFilter = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { shot ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAssignShot(fIdx, shot.id)
                                    pickerFrameIndex = null
                                },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ShotFrameVisual(
                                    shot = shot,
                                    take = 1,
                                    modifier = Modifier
                                        .size(width = 78.dp, height = 50.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = shot.stem,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Text(
                                            text = "${shot.takesCount}×",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = shot.visual,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveStoryboardDialog(
            initialTitle = state.projectTitle,
            initialLogline = state.projectLogline,
            hasExistingProject = state.activeProjectId.isNotBlank(),
            onDismiss = { showSaveDialog = false },
            onSave = { title, logline, saveAsNew ->
                onSaveProject(title, logline, saveAsNew)
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun FrameCard(
    frame: QuadrantState,
    shot: ShotAsset,
    columnsInRow: Int,
    onPinToggle: () -> Unit,
    onCycleTake: () -> Unit,
    onSwapClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val compact = columnsInRow >= 3
    val aspect = when (columnsInRow) {
        1 -> 16f / 7.5f
        2 -> 16f / 10f
        else -> 4f / 3f
    }
    val borderColor = if (frame.pinned) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }

    Card(
        modifier = modifier.testTag("frame_card_${frame.slot.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(if (frame.pinned) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clickable(onClick = onSwapClick)
            ) {
                ShotFrameVisual(
                    shot = shot,
                    take = frame.take,
                    modifier = Modifier.fillMaxSize()
                )

                // Top Row: Slot badge + Pin toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (compact) 6.dp else 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = frame.slot,
                            style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 2.dp)
                        )
                    }

                    Surface(
                        onClick = onPinToggle,
                        shape = RoundedCornerShape(8.dp),
                        color = if (frame.pinned) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.background.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (frame.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("pin_${frame.slot.lowercase()}_button")
                    ) {
                        Icon(
                            imageVector = if (frame.pinned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(R.string.cd_pin_quadrant),
                            tint = if (frame.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(if (compact) 4.dp else 6.dp)
                                .size(if (compact) 14.dp else 16.dp)
                        )
                    }
                }

                // Bottom Overlay: Origin & Take badge
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(if (compact) 6.dp else 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!compact) {
                        Text(
                            text = shot.origin.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "T${frame.take}/${shot.takesCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Metadata & Actions
            Column(
                modifier = Modifier.padding(if (compact) 8.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
            ) {
                if (!compact) {
                    Text(
                        text = frame.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = shot.stem,
                    style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = if (compact) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact) {
                    Text(
                        text = shot.visual,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (compact) {
                    // Compact 3-column icon-pill row for clean touch targets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = onCycleTake,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cycle_take_${frame.slot.lowercase()}_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = stringResource(R.string.cd_cycle_take),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Surface(
                            onClick = onSwapClick,
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("swap_${frame.slot.lowercase()}_button")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = stringResource(R.string.cd_swap_shot),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AssistChip(
                            onClick = onCycleTake,
                            label = { Text("Take", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Repeat, contentDescription = stringResource(R.string.cd_cycle_take), modifier = Modifier.size(14.dp))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cycle_take_${frame.slot.lowercase()}_button"),
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                        AssistChip(
                            onClick = onSwapClick,
                            label = { Text("Swap", style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = stringResource(R.string.cd_swap_shot), modifier = Modifier.size(14.dp))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("swap_${frame.slot.lowercase()}_button"),
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    }

                    shot.driveViewUrl?.let { url ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Drive · ${shot.driveId.take(8)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open in Google Drive",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LayoutConfiguratorSheet(
    layoutRows: List<Int>,
    totalFrames: Int,
    onApplyPreset: (List<Int>) -> Unit,
    onAdjustRow: (Int, Int) -> Unit,
    onAddRow: () -> Unit,
    onRemoveRow: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Non-Static Row Layout",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "${layoutRows.joinToString(" + ")} · $totalFrames frames · ${(totalFrames - 1).coerceAtLeast(1)} bridges",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close layout configurator")
                    }
                }
            }

            // Live Wireframe Preview of Asymmetric Rows
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        var cursor = 1
                        layoutRows.forEachIndexed { rIdx, cols ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repeat(cols) {
                                    val slotNum = cursor++
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(26.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (rIdx % 2 == 0) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.secondaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "F$slotNum",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (rIdx % 2 == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Per-Row Custom Steppers
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CUSTOMIZE EACH ROW (1–3 FRAMES)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = onAddRow,
                        enabled = layoutRows.size < MAX_LAYOUT_ROWS && totalFrames < MAX_STORYBOARD_FRAMES,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("add_layout_row_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Row")
                    }
                }
            }

            items(layoutRows.indices.toList(), key = { "cfg_row_$it" }) { rIdx ->
                val cols = layoutRows[rIdx]
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Row ${rIdx + 1}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = { onAdjustRow(rIdx, -1) },
                                enabled = cols > 1 && totalFrames > MIN_STORYBOARD_FRAMES,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease row ${rIdx + 1} columns", modifier = Modifier.size(16.dp))
                            }
                            Text(
                                text = "$cols ${if (cols == 1) "frame" else "frames"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FilledTonalIconButton(
                                onClick = { onAdjustRow(rIdx, +1) },
                                enabled = cols < 3 && totalFrames < MAX_STORYBOARD_FRAMES,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase row ${rIdx + 1} columns", modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { onRemoveRow(rIdx) },
                                enabled = layoutRows.size > 1 && (totalFrames - cols) >= MIN_STORYBOARD_FRAMES,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove row ${rIdx + 1}",
                                    tint = if (layoutRows.size > 1 && (totalFrames - cols) >= MIN_STORYBOARD_FRAMES) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Curated Asymmetric & Classic Presets
            item {
                Text(
                    text = "QUICK ASYMMETRIC & CLASSIC PRESETS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(LayoutPresets.all, key = { "sheet_${it.id}" }) { preset ->
                val active = layoutRows == preset.rows
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onApplyPreset(preset.rows) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(
                        if (active) 1.5.dp else 1.dp,
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = preset.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = preset.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = preset.badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BridgeSummaryRow(
    bridge: BridgeState,
    fromStem: String,
    toStem: String,
    stageTitle: String,
    aiGenerated: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("bridge_summary_${bridge.id.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (aiGenerated) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = bridge.id,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Opt ${bridge.selectedBranch}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stageTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = if (aiGenerated) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (bridge.isGenerating) "Generating…" else if (aiGenerated) "Gemini AI" else "Template",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (aiGenerated) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "${bridge.label}: $fromStem → $toStem",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Inspect bridge",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SaveStoryboardDialog(
    initialTitle: String,
    initialLogline: String,
    hasExistingProject: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var logline by remember { mutableStateOf(initialLogline) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save Storyboard Cut to Cloud") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 120) title = it },
                    label = { Text("Cut Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_title_input")
                )
                OutlinedTextField(
                    value = logline,
                    onValueChange = { if (it.length <= 500) logline = it },
                    label = { Text("Logline / Direction Notes") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_logline_input")
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasExistingProject) {
                    TextButton(
                        onClick = { onSave(title, logline, true) },
                        enabled = title.isNotBlank()
                    ) {
                        Text("Save as New")
                    }
                }
                Button(
                    onClick = { onSave(title, logline, false) },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.testTag("confirm_save_cut_button")
                ) {
                    Text(if (hasExistingProject) "Update Cut" else "Save Cut")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
