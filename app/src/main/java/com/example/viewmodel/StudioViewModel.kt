package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlankBanks
import com.example.data.BlankSlots
import com.example.data.BridgeOption
import com.example.data.BridgeState
import com.example.data.ChatMessage
import com.example.data.ChatStreamState
import com.example.data.CloudUiState
import com.example.data.GeminiStoryboardService
import com.example.data.LayoutPresets
import com.example.data.PreSeededCatalog
import com.example.data.QuadrantState
import com.example.data.ShotAsset
import com.example.data.ShotOrigin
import com.example.data.StoryboardProject
import com.example.data.StoryboardRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val TAG = "StudioViewModel"
const val MIN_STORYBOARD_FRAMES = 2
const val MAX_STORYBOARD_FRAMES = 9
const val MAX_LAYOUT_ROWS = 4

enum class StudioTab {
    MIXER,
    BRIDGES,
    CHAT,
    LIBRARY
}

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.MIXER,
    val activeProjectId: String = "",
    val projectTitle: String = "Testudo Cascade Cut",
    val projectLogline: String = "Asymmetric 2+3 Flow & Whisk storyboard bridging tactical militia into orbital climax.",
    val layoutRows: List<Int> = listOf(2, 3),
    val quadrants: List<QuadrantState> = defaultFramesForCount(5),
    val bridges: List<BridgeState> = defaultBridgesForCount(5),
    val selectedBridgeIndex: Int = 0,
    val selectedCategory: String = PreSeededCatalog.CATEGORY_ALL,
    val selectedOriginFilter: ShotOrigin? = null,
    val searchQuery: String = "",
    val localImportedShots: List<ShotAsset> = emptyList(),
    val chatMessages: List<ChatMessage> = defaultChatGreeting(),
    val chatStreamState: ChatStreamState = ChatStreamState.Idle,
    val isSavingProject: Boolean = false,
    val isSynthesizingAll: Boolean = false,
    val statusBanner: String? = null
) {
    val layoutSignature: String
        get() = layoutRows.joinToString(" + ")
}

private val DEFAULT_SEED_SHOT_IDS = listOf("s1", "s6", "s20", "s12", "s7", "s18", "s9", "s15", "s11")

private fun defaultFramesForCount(count: Int): List<QuadrantState> {
    val safeCount = count.coerceIn(MIN_STORYBOARD_FRAMES, MAX_STORYBOARD_FRAMES)
    return (0 until safeCount).map { idx ->
        QuadrantState(
            slot = "F${idx + 1}",
            label = LayoutPresets.labelForFrame(idx, safeCount),
            shotId = DEFAULT_SEED_SHOT_IDS[idx % DEFAULT_SEED_SHOT_IDS.size],
            take = if (idx == 1) 2 else 1,
            pinned = false
        )
    }
}

private fun defaultBridgesForCount(frameCount: Int): List<BridgeState> {
    val bridgeCount = (frameCount - 1).coerceAtLeast(1)
    val branches = listOf("A", "B", "C")
    return (0 until bridgeCount).map { idx ->
        BridgeState(
            id = "B${idx + 1}",
            label = "F${idx + 1} → F${idx + 2}",
            fromQuadrantIndex = idx,
            toQuadrantIndex = idx + 1,
            selectedBranch = branches[idx % branches.size],
            blanks = BlankSlots(
                catalyst = BlankBanks.catalystOptions[idx % BlankBanks.catalystOptions.size],
                camera = BlankBanks.cameraOptions[idx % BlankBanks.cameraOptions.size],
                prop = BlankBanks.propOptions[idx % BlankBanks.propOptions.size],
                twist = BlankBanks.twistOptions[idx % BlankBanks.twistOptions.size]
            )
        )
    }
}

private fun defaultChatGreeting(): List<ChatMessage> = listOf(
    ChatMessage(
        id = "welcome_1",
        fromUser = false,
        text = "Welcome to the FlowWhisk Writers' Room! I can see your active non-static storyboard layout and every in-between bridge. Ask me to pitch dialogue, test wild ideas that shouldn't fit together, or invent a bridge linking any two frames."
    )
)

class StudioViewModel(
    private val repository: StoryboardRepository,
    private val geminiService: GeminiStoryboardService
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val savedStoryboardsState: StateFlow<CloudUiState<List<StoryboardProject>>> =
        repository.observeStoryboards()
            .map<List<StoryboardProject>, CloudUiState<List<StoryboardProject>>> { CloudUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(CloudUiState.Error(rootError.message ?: "Failed to sync saved storyboards."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = CloudUiState.Loading
            )

    private val cloudCustomShots: StateFlow<List<ShotAsset>> =
        repository.observeCustomShots()
            .map { records -> records.map { it.toShotAsset() } }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.e(TAG, "Error observing custom shots", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val allShots: StateFlow<List<ShotAsset>> = combine(
        _uiState.map { it.localImportedShots },
        cloudCustomShots
    ) { localShots, cloudShots ->
        localShots + cloudShots + PreSeededCatalog.shots
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PreSeededCatalog.shots
    )

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun resolveShot(shotId: String): ShotAsset {
        return allShots.value.firstOrNull { it.id == shotId } ?: PreSeededCatalog.shots.first()
    }

    // --- Dynamic / Asymmetric Row Layout Controls ---

    fun applyLayoutRows(rawRows: List<Int>, announcement: String? = null) {
        val sanitized = sanitizeLayoutRows(rawRows)
        val newTotal = sanitized.sum()
        val pool = allShots.value.ifEmpty { PreSeededCatalog.shots }

        _uiState.update { state ->
            val oldFrames = state.quadrants
            val oldBridges = state.bridges

            val newFrames = (0 until newTotal).map { idx ->
                val existing = oldFrames.getOrNull(idx)
                val slotName = "F${idx + 1}"
                val label = LayoutPresets.labelForFrame(idx, newTotal)
                if (existing != null) {
                    existing.copy(slot = slotName, label = label)
                } else {
                    val usedIds = oldFrames.map { it.shotId }.toSet()
                    val candidate = pool.firstOrNull { it.id !in usedIds }
                        ?: pool[idx % pool.size]
                    QuadrantState(
                        slot = slotName,
                        label = label,
                        shotId = candidate.id,
                        take = 1,
                        pinned = false
                    )
                }
            }

            val defaults = defaultBridgesForCount(newTotal)
            val newBridges = defaults.mapIndexed { idx, defaultBridge ->
                val prev = oldBridges.getOrNull(idx)
                if (prev != null &&
                    oldFrames.getOrNull(idx)?.shotId == newFrames[idx].shotId &&
                    oldFrames.getOrNull(idx + 1)?.shotId == newFrames[idx + 1].shotId
                ) {
                    prev.copy(
                        id = "B${idx + 1}",
                        label = "F${idx + 1} → F${idx + 2}",
                        fromQuadrantIndex = idx,
                        toQuadrantIndex = idx + 1
                    )
                } else {
                    defaultBridge
                }
            }

            val sig = sanitized.joinToString(" + ")
            state.copy(
                layoutRows = sanitized,
                quadrants = newFrames,
                bridges = newBridges,
                selectedBridgeIndex = state.selectedBridgeIndex.coerceIn(0, newBridges.lastIndex),
                statusBanner = announcement ?: "Layout switched to $sig ($newTotal frames · ${newBridges.size} bridges)"
            )
        }
    }

    fun adjustRowColumnCount(rowIndex: Int, delta: Int) {
        val current = _uiState.value.layoutRows.toMutableList()
        if (rowIndex !in current.indices) return
        val nextVal = (current[rowIndex] + delta).coerceIn(1, 3)
        if (nextVal == current[rowIndex]) return
        val candidate = current.toMutableList().apply { this[rowIndex] = nextVal }
        val total = candidate.sum()
        if (total < MIN_STORYBOARD_FRAMES || total > MAX_STORYBOARD_FRAMES) {
            _uiState.update {
                it.copy(statusBanner = "Keep total frames between $MIN_STORYBOARD_FRAMES and $MAX_STORYBOARD_FRAMES.")
            }
            return
        }
        applyLayoutRows(candidate)
    }

    fun addLayoutRow() {
        val current = _uiState.value.layoutRows
        if (current.size >= MAX_LAYOUT_ROWS) {
            _uiState.update { it.copy(statusBanner = "Maximum of $MAX_LAYOUT_ROWS rows reached.") }
            return
        }
        val remaining = MAX_STORYBOARD_FRAMES - current.sum()
        if (remaining <= 0) {
            _uiState.update { it.copy(statusBanner = "Maximum of $MAX_STORYBOARD_FRAMES frames reached.") }
            return
        }
        val newCols = remaining.coerceAtMost(2)
        applyLayoutRows(current + newCols)
    }

    fun removeLayoutRow(rowIndex: Int) {
        val current = _uiState.value.layoutRows
        if (current.size <= 1 || rowIndex !in current.indices) return
        val candidate = current.filterIndexed { idx, _ -> idx != rowIndex }
        if (candidate.sum() < MIN_STORYBOARD_FRAMES) {
            _uiState.update { it.copy(statusBanner = "At least $MIN_STORYBOARD_FRAMES frames are needed for a bridge.") }
            return
        }
        applyLayoutRows(candidate)
    }

    private fun sanitizeLayoutRows(rows: List<Int>): List<Int> {
        val trimmed = rows.take(MAX_LAYOUT_ROWS).map { it.coerceIn(1, 3) }.toMutableList()
        if (trimmed.isEmpty()) return listOf(2, 3)
        while (trimmed.sum() > MAX_STORYBOARD_FRAMES) {
            val lastIdx = trimmed.lastIndex
            if (trimmed[lastIdx] > 1) {
                trimmed[lastIdx] = trimmed[lastIdx] - 1
            } else {
                trimmed.removeAt(lastIdx)
            }
        }
        if (trimmed.sum() < MIN_STORYBOARD_FRAMES) {
            trimmed[0] = MIN_STORYBOARD_FRAMES
        }
        return trimmed
    }

    fun updateCategoryFilter(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun updateOriginFilter(origin: ShotOrigin?) {
        _uiState.update { it.copy(selectedOriginFilter = origin) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun assignShotToQuadrant(quadrantIndex: Int, shotId: String) {
        _uiState.update { state ->
            if (quadrantIndex !in state.quadrants.indices) return@update state
            val updatedQuadrants = state.quadrants.toMutableList()
            updatedQuadrants[quadrantIndex] = updatedQuadrants[quadrantIndex].copy(
                shotId = shotId,
                take = 1
            )
            val updatedBridges = state.bridges.map { b ->
                if (b.fromQuadrantIndex == quadrantIndex || b.toQuadrantIndex == quadrantIndex) {
                    b.copy(aiOptions = emptyMap(), errorMessage = null)
                } else {
                    b
                }
            }
            state.copy(
                quadrants = updatedQuadrants,
                bridges = updatedBridges,
                statusBanner = "Assigned \"${resolveShot(shotId).stem}\" to ${updatedQuadrants[quadrantIndex].slot}"
            )
        }
    }

    fun togglePinQuadrant(quadrantIndex: Int) {
        _uiState.update { state ->
            if (quadrantIndex !in state.quadrants.indices) return@update state
            val list = state.quadrants.toMutableList()
            list[quadrantIndex] = list[quadrantIndex].copy(pinned = !list[quadrantIndex].pinned)
            state.copy(quadrants = list)
        }
    }

    fun cycleQuadrantTake(quadrantIndex: Int) {
        _uiState.update { state ->
            if (quadrantIndex !in state.quadrants.indices) return@update state
            val list = state.quadrants.toMutableList()
            val q = list[quadrantIndex]
            val shot = resolveShot(q.shotId)
            val nextTake = (q.take % shot.takesCount.coerceAtLeast(1)) + 1
            list[quadrantIndex] = q.copy(take = nextTake)
            state.copy(quadrants = list)
        }
    }

    fun shuffleUnpinnedQuadrants() {
        val pool = allShots.value
        if (pool.isEmpty()) return
        _uiState.update { state ->
            val updated = state.quadrants.map { q ->
                if (q.pinned) {
                    q
                } else {
                    val pick = pool[Random.nextInt(pool.size)]
                    val take = Random.nextInt(pick.takesCount.coerceAtLeast(1)) + 1
                    q.copy(shotId = pick.id, take = take)
                }
            }
            val clearedBridges = state.bridges.map { it.copy(aiOptions = emptyMap(), errorMessage = null) }
            state.copy(
                quadrants = updated,
                bridges = clearedBridges,
                statusBanner = "Shuffled unpinned frames — tap AI Bridges to synthesize fresh links!"
            )
        }
    }

    fun selectBridge(index: Int) {
        _uiState.update { state ->
            if (index !in state.bridges.indices) return@update state
            state.copy(selectedBridgeIndex = index)
        }
    }

    fun selectBridgeBranch(bridgeIndex: Int, branch: String) {
        if (branch !in setOf("A", "B", "C")) return
        _uiState.update { state ->
            if (bridgeIndex !in state.bridges.indices) return@update state
            val list = state.bridges.toMutableList()
            list[bridgeIndex] = list[bridgeIndex].copy(selectedBranch = branch)
            state.copy(bridges = list)
        }
    }

    fun cycleBlankSlot(bridgeIndex: Int, slotKey: String) {
        _uiState.update { state ->
            if (bridgeIndex !in state.bridges.indices) return@update state
            val list = state.bridges.toMutableList()
            val current = list[bridgeIndex].blanks
            val nextBlanks = when (slotKey) {
                "catalyst" -> current.copy(catalyst = nextFromBank(current.catalyst, BlankBanks.catalystOptions))
                "camera" -> current.copy(camera = nextFromBank(current.camera, BlankBanks.cameraOptions))
                "prop" -> current.copy(prop = nextFromBank(current.prop, BlankBanks.propOptions))
                "twist" -> current.copy(twist = nextFromBank(current.twist, BlankBanks.twistOptions))
                else -> current
            }
            list[bridgeIndex] = list[bridgeIndex].copy(blanks = nextBlanks)
            state.copy(bridges = list)
        }
    }

    fun updateBlankSlotValue(bridgeIndex: Int, slotKey: String, newValue: String) {
        val clean = newValue.trim().take(300)
        if (clean.isEmpty()) return
        _uiState.update { state ->
            if (bridgeIndex !in state.bridges.indices) return@update state
            val list = state.bridges.toMutableList()
            val current = list[bridgeIndex].blanks
            val nextBlanks = when (slotKey) {
                "catalyst" -> current.copy(catalyst = clean)
                "camera" -> current.copy(camera = clean)
                "prop" -> current.copy(prop = clean)
                "twist" -> current.copy(twist = clean)
                else -> current
            }
            list[bridgeIndex] = list[bridgeIndex].copy(blanks = nextBlanks)
            state.copy(bridges = list)
        }
    }

    fun updateBridgeScriptManually(bridgeIndex: Int, newScript: String) {
        _uiState.update { state ->
            if (bridgeIndex !in state.bridges.indices) return@update state
            val list = state.bridges.toMutableList()
            val b = list[bridgeIndex]
            val fromQ = state.quadrants[b.fromQuadrantIndex]
            val toQ = state.quadrants[b.toQuadrantIndex]
            val currentOpt = b.resolveOption(resolveShot(fromQ.shotId), fromQ.take, resolveShot(toQ.shotId), toQ.take)
            val updatedMap = b.aiOptions.toMutableMap()
            updatedMap[b.selectedBranch] = currentOpt.copy(fillInTheBlankScript = newScript.take(2500))
            list[bridgeIndex] = b.copy(aiOptions = updatedMap)
            state.copy(bridges = list)
        }
    }

    fun synthesizeBridge(bridgeIndex: Int) {
        viewModelScope.launch {
            runBridgeSynthesis(bridgeIndex)
        }
    }

    fun synthesizeAllBridges() {
        viewModelScope.launch {
            val count = _uiState.value.bridges.size
            _uiState.update { it.copy(isSynthesizingAll = true, statusBanner = "Synthesizing all $count bridges with Gemini…") }
            try {
                for (i in 0 until count) {
                    if (i in _uiState.value.bridges.indices) {
                        runBridgeSynthesis(i)
                    }
                }
                _uiState.update { it.copy(statusBanner = "All $count in-between bridges synthesized!") }
            } finally {
                _uiState.update { it.copy(isSynthesizingAll = false) }
            }
        }
    }

    private suspend fun runBridgeSynthesis(bridgeIndex: Int) {
        val state = _uiState.value
        if (bridgeIndex !in state.bridges.indices) return
        val bridge = state.bridges[bridgeIndex]
        val fromQ = state.quadrants.getOrNull(bridge.fromQuadrantIndex) ?: return
        val toQ = state.quadrants.getOrNull(bridge.toQuadrantIndex) ?: return
        val fromShot = resolveShot(fromQ.shotId)
        val toShot = resolveShot(toQ.shotId)
        val boardSummary = buildBoardContextSummary(state)

        _uiState.update { s ->
            if (bridgeIndex !in s.bridges.indices) return@update s
            val list = s.bridges.toMutableList()
            list[bridgeIndex] = list[bridgeIndex].copy(isGenerating = true, errorMessage = null)
            s.copy(bridges = list)
        }

        try {
            val options = geminiService.synthesizeBridgeOptions(
                bridgeId = bridge.id,
                fromSlot = fromQ.slot,
                fromShot = fromShot,
                fromTake = fromQ.take,
                toSlot = toQ.slot,
                toShot = toShot,
                toTake = toQ.take,
                blanks = bridge.blanks,
                boardSummary = boardSummary
            )
            _uiState.update { s ->
                if (bridgeIndex !in s.bridges.indices) return@update s
                val list = s.bridges.toMutableList()
                list[bridgeIndex] = list[bridgeIndex].copy(
                    aiOptions = options,
                    isGenerating = false,
                    errorMessage = null
                )
                s.copy(bridges = list)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Bridge synthesis timed out for ${bridge.id}", e)
            setBridgeError(bridgeIndex, "Gemini timed out while generating ${bridge.id}. Please retry.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Bridge synthesis failed for ${bridge.id}", e)
            setBridgeError(bridgeIndex, e.localizedMessage ?: "Failed to synthesize ${bridge.id}.")
        }
    }

    private fun setBridgeError(bridgeIndex: Int, message: String) {
        _uiState.update { s ->
            if (bridgeIndex !in s.bridges.indices) return@update s
            val list = s.bridges.toMutableList()
            list[bridgeIndex] = list[bridgeIndex].copy(isGenerating = false, errorMessage = message)
            s.copy(bridges = list)
        }
    }

    fun sendChatMessage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            fromUser = true,
            text = clean
        )
        val priorHistory = _uiState.value.chatMessages
        val boardContext = buildBoardContextSummary(_uiState.value)

        _uiState.update { state ->
            state.copy(
                chatMessages = state.chatMessages + userMsg,
                chatStreamState = ChatStreamState.Loading
            )
        }

        viewModelScope.launch {
            try {
                val reply = geminiService.streamWritersRoomReply(
                    history = priorHistory,
                    storyboardContext = boardContext,
                    userMessage = clean,
                    onPartialUpdate = { partial ->
                        _uiState.update { it.copy(chatStreamState = ChatStreamState.Streaming(partial)) }
                    }
                )
                if (reply.isNotBlank()) {
                    val modelMsg = ChatMessage(
                        id = "m_${System.currentTimeMillis()}",
                        fromUser = false,
                        text = reply
                    )
                    _uiState.update { state ->
                        state.copy(
                            chatMessages = state.chatMessages + modelMsg,
                            chatStreamState = ChatStreamState.Idle
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(chatStreamState = ChatStreamState.Error("Gemini returned an empty response."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Writers' Room chat timed out", e)
                _uiState.update {
                    it.copy(chatStreamState = ChatStreamState.Error("Writers' Room reply timed out. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Writers' Room chat failed", e)
                _uiState.update {
                    it.copy(chatStreamState = ChatStreamState.Error(e.localizedMessage ?: "Chat generation failed."))
                }
            }
        }
    }

    fun applyChatReplyToBridge(bridgeIndex: Int, replyText: String) {
        val trimmed = replyText.trim().take(2500)
        _uiState.update { state ->
            if (bridgeIndex !in state.bridges.indices) return@update state
            val list = state.bridges.toMutableList()
            val b = list[bridgeIndex]
            val fromQ = state.quadrants[b.fromQuadrantIndex]
            val toQ = state.quadrants[b.toQuadrantIndex]
            val baseOpt = b.resolveOption(resolveShot(fromQ.shotId), fromQ.take, resolveShot(toQ.shotId), toQ.take)
            val updatedMap = b.aiOptions.toMutableMap()
            updatedMap[b.selectedBranch] = baseOpt.copy(
                stageTitle = "Writers' Room Pitch (${b.id})",
                fillInTheBlankScript = trimmed,
                generatedByAi = true
            )
            list[bridgeIndex] = b.copy(aiOptions = updatedMap)
            state.copy(
                bridges = list,
                selectedBridgeIndex = bridgeIndex,
                statusBanner = "Applied Writers' Room script into ${b.id} (Option ${b.selectedBranch})!"
            )
        }
    }

    fun importLocalPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val newShots = uris.mapIndexed { idx, uri ->
            val rawName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringBeforeLast('.')
                ?.replace('_', ' ')
                ?.replace('-', ' ')
                ?.trim()
                ?.take(80)
                .orEmpty()
                .ifBlank { "Local Flow Frame ${idx + 1}" }

            ShotAsset(
                id = "local_${System.currentTimeMillis()}_$idx",
                stem = rawName,
                category = PreSeededCatalog.CAT_WHISK,
                origin = ShotOrigin.LOCAL_IMPORT,
                role = "PRIMARY_KEYFRAME_ANCHOR",
                visual = "Imported from device Photo Picker ($rawName).",
                takesCount = 1,
                localUri = uri.toString()
            )
        }
        _uiState.update { state ->
            state.copy(
                localImportedShots = newShots + state.localImportedShots,
                statusBanner = "Imported ${newShots.size} local photo(s) into your Shot Library!"
            )
        }
    }

    fun importJsonSeedManifest(rawJson: String) {
        viewModelScope.launch {
            try {
                val parsed = PreSeededCatalog.parseSeedManifestJson(rawJson)
                if (parsed.isEmpty()) {
                    _uiState.update { it.copy(statusBanner = "No valid shot entries found in JSON manifest.") }
                    return@launch
                }
                var savedCount = 0
                parsed.take(25).forEach { shot ->
                    val res = repository.addCustomShot(shot)
                    if (res.isSuccess) savedCount++
                }
                _uiState.update {
                    it.copy(statusBanner = "Imported $savedCount shot group(s) from JSON manifest into your Cloud Library!")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse JSON manifest", e)
                _uiState.update { it.copy(statusBanner = "JSON import failed: ${e.localizedMessage ?: "Invalid JSON"}") }
            }
        }
    }

    fun addCustomShotToCloud(
        stem: String,
        category: String,
        origin: ShotOrigin,
        visual: String,
        driveId: String,
        takesCount: Int
    ) {
        viewModelScope.launch {
            val shot = ShotAsset(
                id = "pending",
                stem = stem.trim().take(140),
                category = category,
                origin = origin,
                role = "PRIMARY_KEYFRAME_ANCHOR",
                visual = visual.trim().take(600),
                driveId = driveId.trim().take(128),
                takesCount = takesCount.coerceIn(1, 100)
            )
            val result = repository.addCustomShot(shot)
            result.onSuccess {
                _uiState.update { it.copy(statusBanner = "Added \"${shot.stem}\" to your cloud Shot Library.") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.localizedMessage ?: "Failed to save custom shot.") }
            }
        }
    }

    fun deleteCustomShot(customDocId: String) {
        viewModelScope.launch {
            val res = repository.deleteCustomShot(customDocId)
            res.onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.localizedMessage ?: "Could not delete shot.") }
            }
        }
    }

    fun saveCurrentStoryboard(title: String, logline: String, saveAsNew: Boolean = false) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "Please enter a title before saving.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProject = true) }
            val s = _uiState.value
            val q = s.quadrants
            val q0 = q.getOrElse(0) { QuadrantState("F1", "Opening", "s1") }
            val q1 = q.getOrElse(1) { q0 }
            val q2 = q.getOrElse(2) { q1 }
            val q3 = q.getOrElse(3) { q2 }

            val resolvedBridges = s.bridges.map { b ->
                val fromQ = q[b.fromQuadrantIndex]
                val toQ = q[b.toQuadrantIndex]
                val opt = b.resolveOption(resolveShot(fromQ.shotId), fromQ.take, resolveShot(toQ.shotId), toQ.take)
                b to opt
            }

            val b0Pair = resolvedBridges.getOrNull(0)
            val b1Pair = resolvedBridges.getOrNull(1) ?: b0Pair
            val b2Pair = resolvedBridges.getOrNull(2) ?: b1Pair

            val framesPayload = q.map { frame ->
                mapOf<String, Any>(
                    "slot" to frame.slot.take(16),
                    "label" to frame.label.take(80),
                    "shotId" to frame.shotId.take(128),
                    "take" to frame.take.coerceIn(1, 100),
                    "pinned" to frame.pinned
                )
            }

            val bridgesPayload = resolvedBridges.map { (b, opt) ->
                mapOf<String, Any>(
                    "id" to b.id.take(16),
                    "branch" to b.selectedBranch,
                    "stageTitle" to opt.stageTitle.take(200),
                    "script" to opt.fillInTheBlankScript.take(2500),
                    "flowPrompt" to opt.flowOrWhiskPrompt.take(1500),
                    "blanks" to b.blanks.toFirestoreMap()
                )
            }

            val project = StoryboardProject(
                id = if (saveAsNew) "" else s.activeProjectId,
                title = cleanTitle,
                logline = logline.trim().take(500),
                q1ShotId = q0.shotId,
                q2ShotId = q1.shotId,
                q3ShotId = q2.shotId,
                q4ShotId = q3.shotId,
                q1Take = q0.take,
                q2Take = q1.take,
                q3Take = q2.take,
                q4Take = q3.take,
                q1Pinned = q0.pinned,
                q2Pinned = q1.pinned,
                q3Pinned = q2.pinned,
                q4Pinned = q3.pinned,
                b1Branch = b0Pair?.first?.selectedBranch ?: "A",
                b2Branch = b1Pair?.first?.selectedBranch ?: "B",
                b3Branch = b2Pair?.first?.selectedBranch ?: "C",
                b1StageTitle = b0Pair?.second?.stageTitle.orEmpty().take(200),
                b2StageTitle = b1Pair?.second?.stageTitle.orEmpty().take(200),
                b3StageTitle = b2Pair?.second?.stageTitle.orEmpty().take(200),
                b1Script = b0Pair?.second?.fillInTheBlankScript.orEmpty().take(2500),
                b2Script = b1Pair?.second?.fillInTheBlankScript.orEmpty().take(2500),
                b3Script = b2Pair?.second?.fillInTheBlankScript.orEmpty().take(2500),
                b1FlowPrompt = b0Pair?.second?.flowOrWhiskPrompt.orEmpty().take(1500),
                b2FlowPrompt = b1Pair?.second?.flowOrWhiskPrompt.orEmpty().take(1500),
                b3FlowPrompt = b2Pair?.second?.flowOrWhiskPrompt.orEmpty().take(1500),
                b1Blanks = b0Pair?.first?.blanks?.toFirestoreMap().orEmpty(),
                b2Blanks = b1Pair?.first?.blanks?.toFirestoreMap().orEmpty(),
                b3Blanks = b2Pair?.first?.blanks?.toFirestoreMap().orEmpty(),
                layoutRows = s.layoutRows,
                frames = framesPayload,
                bridges = bridgesPayload
            )

            val result = repository.saveStoryboard(project)
            result.onSuccess { docId ->
                _uiState.update {
                    it.copy(
                        activeProjectId = docId,
                        projectTitle = cleanTitle,
                        projectLogline = logline.trim().take(500),
                        isSavingProject = false,
                        statusBanner = "Saved \"$cleanTitle\" (${s.layoutSignature}) to cloud!"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSavingProject = false,
                        statusBanner = err.localizedMessage ?: "Failed to save storyboard."
                    )
                }
            }
        }
    }

    fun loadStoryboardProject(project: StoryboardProject) {
        val hasDynamic = project.layoutRows.isNotEmpty() && project.frames.size >= MIN_STORYBOARD_FRAMES
        val loadedRows = if (hasDynamic) sanitizeLayoutRows(project.layoutRows) else listOf(2, 2)
        val total = loadedRows.sum()

        val loadedFrames = if (hasDynamic) {
            (0 until total).map { idx ->
                val raw = project.frames.getOrNull(idx)
                QuadrantState(
                    slot = "F${idx + 1}",
                    label = (raw?.get("label") as? String)?.takeIf { it.isNotBlank() }
                        ?: LayoutPresets.labelForFrame(idx, total),
                    shotId = (raw?.get("shotId") as? String)?.takeIf { it.isNotBlank() }
                        ?: DEFAULT_SEED_SHOT_IDS[idx % DEFAULT_SEED_SHOT_IDS.size],
                    take = ((raw?.get("take") as? Number)?.toInt() ?: 1).coerceIn(1, 100),
                    pinned = (raw?.get("pinned") as? Boolean) ?: false
                )
            }
        } else {
            listOf(
                QuadrantState("F1", "Opening Anchor (K0)", project.q1ShotId, project.q1Take.coerceAtLeast(1), project.q1Pinned),
                QuadrantState("F2", "Catalyst / Pivot", project.q2ShotId, project.q2Take.coerceAtLeast(1), project.q2Pinned),
                QuadrantState("F3", "Escalation / Clash", project.q3ShotId, project.q3Take.coerceAtLeast(1), project.q3Pinned),
                QuadrantState("F4", "Resolution / Hook (Kn)", project.q4ShotId, project.q4Take.coerceAtLeast(1), project.q4Pinned)
            )
        }

        val defaultBridges = defaultBridgesForCount(loadedFrames.size)
        val loadedBridges = if (hasDynamic && project.bridges.isNotEmpty()) {
            defaultBridges.mapIndexed { idx, base ->
                val raw = project.bridges.getOrNull(idx)
                if (raw == null) {
                    base
                } else {
                    val blanksRaw = (raw["blanks"] as? Map<*, *>)?.entries
                        ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
                        ?.toMap()
                        .orEmpty()
                    hydrateBridge(
                        base = base,
                        branch = (raw["branch"] as? String) ?: base.selectedBranch,
                        stageTitle = (raw["stageTitle"] as? String).orEmpty(),
                        script = (raw["script"] as? String).orEmpty(),
                        flowPrompt = (raw["flowPrompt"] as? String).orEmpty(),
                        blanksMap = blanksRaw
                    )
                }
            }
        } else {
            listOf(
                hydrateBridge(defaultBridges[0], project.b1Branch, project.b1StageTitle, project.b1Script, project.b1FlowPrompt, project.b1Blanks),
                hydrateBridge(defaultBridges[1], project.b2Branch, project.b2StageTitle, project.b2Script, project.b2FlowPrompt, project.b2Blanks),
                hydrateBridge(defaultBridges[2], project.b3Branch, project.b3StageTitle, project.b3Script, project.b3FlowPrompt, project.b3Blanks)
            )
        }

        _uiState.update {
            it.copy(
                activeProjectId = project.id,
                projectTitle = project.title,
                projectLogline = project.logline,
                layoutRows = loadedRows,
                quadrants = loadedFrames,
                bridges = loadedBridges,
                selectedBridgeIndex = 0,
                activeTab = StudioTab.MIXER,
                statusBanner = "Loaded \"${project.title}\" (${loadedRows.joinToString(" + ")})"
            )
        }
    }

    fun deleteStoryboardProject(projectId: String) {
        viewModelScope.launch {
            val res = repository.deleteStoryboard(projectId)
            res.onSuccess {
                _uiState.update { s ->
                    s.copy(
                        activeProjectId = if (s.activeProjectId == projectId) "" else s.activeProjectId,
                        statusBanner = "Deleted saved storyboard."
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.localizedMessage ?: "Failed to delete storyboard.") }
            }
        }
    }

    fun buildExportMarkdown(): String {
        val s = _uiState.value
        val q = s.quadrants
        val totalBeats = q.size + s.bridges.size
        return buildString {
            appendLine("# ${s.projectTitle} — FlowWhisk ${totalBeats}-Beat Storyboard (${s.layoutSignature})")
            if (s.projectLogline.isNotBlank()) {
                appendLine("> ${s.projectLogline}")
            }
            appendLine()
            for (i in q.indices) {
                val frame = q[i]
                val shot = resolveShot(frame.shotId)
                appendLine("## ${frame.slot}: ${frame.label} — ${shot.stem} (Take ${frame.take}/${shot.takesCount})")
                appendLine("- Origin: ${shot.origin.badge} | Category: ${shot.category}")
                appendLine("- Visual: ${shot.visual}")
                if (shot.driveViewUrl != null) appendLine("- Drive: ${shot.driveViewUrl}")
                appendLine()
                if (i < s.bridges.size && i + 1 < q.size) {
                    val b = s.bridges[i]
                    val nextQ = q[i + 1]
                    val opt = b.resolveOption(shot, frame.take, resolveShot(nextQ.shotId), nextQ.take)
                    appendLine("### ${b.id} [${opt.modeLabel}] — ${opt.stageTitle}")
                    appendLine("- Transition Beat: ${opt.transitionBeat}")
                    appendLine("- Fit Analysis: ${opt.fitAnalysis}")
                    appendLine("```text")
                    appendLine(opt.fillInTheBlankScript)
                    appendLine("```")
                    appendLine("**Flow / Whisk Intermediate Frame Prompt:**")
                    appendLine("> ${opt.flowOrWhiskPrompt}")
                    appendLine()
                }
            }
        }
    }

    private fun hydrateBridge(
        base: BridgeState,
        branch: String,
        stageTitle: String,
        script: String,
        flowPrompt: String,
        blanksMap: Map<String, String>
    ): BridgeState {
        val blanks = BlankSlots.fromFirestoreMap(blanksMap, base.blanks)
        val safeBranch = branch.takeIf { it in setOf("A", "B", "C") } ?: base.selectedBranch
        val aiMap = if (script.isNotBlank() || flowPrompt.isNotBlank()) {
            mapOf(
                safeBranch to BridgeOption(
                    branch = safeBranch,
                    modeLabel = when (safeBranch) {
                        "B" -> "Option B · Comedic / Chaotic Twist"
                        "C" -> "Option C · Atmospheric / Mythic Scale"
                        else -> "Option A · Tactical / Kinetic Bridge"
                    },
                    stageTitle = stageTitle.ifBlank { "Saved Stage ($safeBranch)" },
                    transitionBeat = "Restored from cloud storyboard cut.",
                    fillInTheBlankScript = script,
                    flowOrWhiskPrompt = flowPrompt,
                    fitAnalysis = "Loaded from saved cloud cut.",
                    generatedByAi = true
                )
            )
        } else {
            emptyMap()
        }
        return base.copy(selectedBranch = safeBranch, blanks = blanks, aiOptions = aiMap)
    }

    private fun buildBoardContextSummary(state: StudioUiState): String {
        return buildString {
            appendLine("ACTIVE ROW LAYOUT: [${state.layoutSignature}] (${state.quadrants.size} frames, ${state.bridges.size} bridges)")
            state.quadrants.forEach { q ->
                val shot = resolveShot(q.shotId)
                appendLine("${q.slot} (${q.label}): \"${shot.stem}\" [Take ${q.take}/${shot.takesCount}, ${shot.origin.badge}] — ${shot.visual}")
            }
            state.bridges.forEach { b ->
                val fromQ = state.quadrants.getOrNull(b.fromQuadrantIndex) ?: return@forEach
                val toQ = state.quadrants.getOrNull(b.toQuadrantIndex) ?: return@forEach
                val opt = b.resolveOption(resolveShot(fromQ.shotId), fromQ.take, resolveShot(toQ.shotId), toQ.take)
                appendLine("${b.id} (${b.label}, Branch ${b.selectedBranch}): ${opt.stageTitle} | Catalyst=${b.blanks.catalyst} | Twist=${b.blanks.twist}")
            }
        }
    }

    private fun nextFromBank(current: String, bank: List<String>): String {
        val idx = bank.indexOf(current)
        return bank[(idx + 1) % bank.size]
    }
}
