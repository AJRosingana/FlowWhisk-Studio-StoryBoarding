package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.CloudUiState
import com.example.data.PreSeededCatalog
import com.example.data.ShotAsset
import com.example.data.ShotOrigin
import com.example.data.StoryboardProject
import com.example.viewmodel.StudioUiState

@Composable
fun LibraryAndProjectsScreen(
    state: StudioUiState,
    allShots: List<ShotAsset>,
    savedStoryboardsState: CloudUiState<List<StoryboardProject>>,
    userDisplayName: String,
    userEmail: String,
    onCategoryChange: (String) -> Unit,
    onOriginFilterChange: (ShotOrigin?) -> Unit,
    onSearchChange: (String) -> Unit,
    onAssignToQuadrant: (Int, String) -> Unit,
    onImportPhotos: (List<Uri>) -> Unit,
    onImportJsonSeed: (String) -> Unit,
    onAddCustomShot: (String, String, ShotOrigin, String, String, Int) -> Unit,
    onDeleteCustomShot: (String) -> Unit,
    onLoadProject: (StoryboardProject) -> Unit,
    onDeleteProject: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var sectionIndex by remember { mutableIntStateOf(0) } // 0 = Shot Library, 1 = Saved Cuts
    var showAddShotDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for importing local Flow / Whisk images
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPhotos(uris)
        }
    }

    // Zero-permission SAF Document Picker for importing flow_whisk_aistudio_seed.json
    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    onImportJsonSeed(reader.readText())
                }
            } catch (_: Exception) {
                onImportJsonSeed("")
            }
        }
    }

    val filteredShots = remember(allShots, state.selectedCategory, state.selectedOriginFilter, state.searchQuery) {
        val q = state.searchQuery.trim().lowercase()
        allShots.filter { shot ->
            val catOk = state.selectedCategory == PreSeededCatalog.CATEGORY_ALL || shot.category == state.selectedCategory
            val originOk = state.selectedOriginFilter == null || shot.origin == state.selectedOriginFilter
            val searchOk = q.isEmpty() ||
                shot.stem.lowercase().contains(q) ||
                shot.visual.lowercase().contains(q) ||
                shot.category.lowercase().contains(q)
            catOk && originOk && searchOk
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Section Toggle: Shot Library vs Cloud Saved Cuts
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = sectionIndex == 0,
                onClick = { sectionIndex = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("segment_shot_library")
            ) {
                Text("Shot Library (${allShots.size})")
            }
            SegmentedButton(
                selected = sectionIndex == 1,
                onClick = { sectionIndex = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("segment_saved_cuts")
            ) {
                val count = (savedStoryboardsState as? CloudUiState.Success)?.data?.size
                Text(if (count != null) "Saved Cuts ($count)" else "Saved Cuts")
            }
        }

        if (sectionIndex == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Import & Add Controls
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_photos_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_import_photos), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { jsonPickerLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_json_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("JSON Seed", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showAddShotDialog = true },
                            modifier = Modifier.testTag("add_custom_shot_button"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_shot), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Search Bar
                item {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search stems, visuals, or categories…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input")
                    )
                }

                // Category Filter Pills
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PreSeededCatalog.categories) { cat ->
                            FilterChip(
                                selected = state.selectedCategory == cat,
                                onClick = { onCategoryChange(cat) },
                                label = { Text(cat, maxLines = 1) }
                            )
                        }
                    }
                }

                // Origin Filter Pills
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedOriginFilter == null,
                                onClick = { onOriginFilterChange(null) },
                                label = { Text("All Origins") }
                            )
                        }
                        items(ShotOrigin.entries) { origin ->
                            FilterChip(
                                selected = state.selectedOriginFilter == origin,
                                onClick = {
                                    onOriginFilterChange(if (state.selectedOriginFilter == origin) null else origin)
                                },
                                label = { Text(origin.label) }
                            )
                        }
                    }
                }

                if (filteredShots.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text("No shots match your filters.", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Try clearing your search or importing local Flow/Whisk photos above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    val slotNames = state.quadrants.map { it.slot }
                    items(filteredShots, key = { it.id }) { shot ->
                        LibraryShotCard(
                            shot = shot,
                            slotNames = slotNames,
                            onAssign = { fIdx -> onAssignToQuadrant(fIdx, shot.id) },
                            onDelete = shot.customDocId?.let { docId -> { onDeleteCustomShot(docId) } }
                        )
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            // Cloud Saved Cuts + Account Profile
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "CLOUD STUDIO ACCOUNT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                Text(
                                    text = userDisplayName.ifBlank { "Google Creator" },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (userEmail.isNotBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_sign_out))
                            }
                        }
                    }
                }

                when (savedStoryboardsState) {
                    is CloudUiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is CloudUiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = savedStoryboardsState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    is CloudUiState.Success -> {
                        val projects = savedStoryboardsState.data
                        if (projects.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("No cloud-saved storyboard cuts yet.", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Arrange your 4 quadrants in the Mixer tab and tap Save Cut to sync them here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(projects, key = { it.id }) { project ->
                                SavedCutCard(
                                    project = project,
                                    isActive = project.id == state.activeProjectId,
                                    onLoad = { onLoadProject(project) },
                                    onDelete = { onDeleteProject(project.id) }
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showAddShotDialog) {
        AddCustomShotDialog(
            onDismiss = { showAddShotDialog = false },
            onAdd = { stem, cat, origin, visual, driveId, takes ->
                onAddCustomShot(stem, cat, origin, visual, driveId, takes)
                showAddShotDialog = false
            }
        )
    }
}

@Composable
private fun LibraryShotCard(
    shot: ShotAsset,
    slotNames: List<String>,
    onAssign: (Int) -> Unit,
    onDelete: (() -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShotFrameVisual(
                    shot = shot,
                    take = 1,
                    modifier = Modifier
                        .size(width = 88.dp, height = 56.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shot.stem,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "${shot.takesCount}×",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "${shot.origin.badge} · ${shot.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = shot.visual,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Assign:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(slotNames.size) { idx ->
                        val slot = slotNames[idx]
                        Surface(
                            onClick = { onAssign(idx) },
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("assign_${shot.id}_to_${slot.lowercase()}")
                        ) {
                            Text(
                                text = slot,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedCutCard(
    project: StoryboardProject,
    isActive: Boolean,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            if (isActive) 1.5.dp else 1.dp,
            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (project.logline.isNotBlank()) {
                        Text(
                            text = project.logline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val layoutLabel = if (project.layoutRows.isNotEmpty()) {
                    project.layoutRows.joinToString(" + ")
                } else {
                    "2 + 2"
                }
                Text(
                    text = "Layout [$layoutLabel] · B1(${project.b1Branch}) · B2(${project.b2Branch})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                FilledTonalButton(
                    onClick = onLoad,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isActive) "Active" else "Load Cut")
                }
            }
        }
    }
}

@Composable
private fun AddCustomShotDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, ShotOrigin, String, String, Int) -> Unit
) {
    var stem by remember { mutableStateOf("") }
    var visual by remember { mutableStateOf("") }
    var driveId by remember { mutableStateOf("") }
    var takesText by remember { mutableStateOf("4") }
    var selectedOrigin by remember { mutableStateOf(ShotOrigin.FLOW_IMAGE) }
    var selectedCategory by remember { mutableStateOf(PreSeededCatalog.CAT_WHISK) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Flow / Whisk Shot") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = stem,
                    onValueChange = { if (it.length <= 140) stem = it },
                    label = { Text("Shot Stem / Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = visual,
                    onValueChange = { if (it.length <= 600) visual = it },
                    label = { Text("Visual Framing Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = driveId,
                        onValueChange = { if (it.length <= 128) driveId = it },
                        label = { Text("Drive ID (optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = takesText,
                        onValueChange = { takesText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Takes") },
                        singleLine = true,
                        modifier = Modifier.weight(0.6f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(ShotOrigin.FLOW_IMAGE, ShotOrigin.FLOW_VIDEO, ShotOrigin.WHISK_IMPORT)) { orig ->
                        FilterChip(
                            selected = selectedOrigin == orig,
                            onClick = { selectedOrigin = orig },
                            label = { Text(orig.badge) }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PreSeededCatalog.categories.drop(1)) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val takes = takesText.toIntOrNull()?.coerceIn(1, 100) ?: 1
                    onAdd(stem, selectedCategory, selectedOrigin, visual, driveId, takes)
                },
                enabled = stem.isNotBlank()
            ) {
                Text("Add to Cloud Library")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
