package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ShotOrigin(val label: String, val badge: String) {
    FLOW_IMAGE("Flow Images", "FLOW·IMG"),
    FLOW_VIDEO("Flow Video", "FLOW·MP4"),
    WHISK_IMPORT("Whisk Imports", "WHISK"),
    LOCAL_IMPORT("Local Photos", "LOCAL");

    companion object {
        fun fromRaw(raw: String?): ShotOrigin {
            val normalized = raw.orEmpty().uppercase()
            return when {
                normalized.contains("VIDEO") -> FLOW_VIDEO
                normalized.contains("WHISK") -> WHISK_IMPORT
                normalized.contains("LOCAL") -> LOCAL_IMPORT
                else -> entries.firstOrNull { it.name == normalized } ?: FLOW_IMAGE
            }
        }
    }
}

data class ShotAsset(
    val id: String,
    val stem: String,
    val category: String,
    val origin: ShotOrigin,
    val role: String,
    val visual: String,
    val driveId: String = "",
    val takesCount: Int = 1,
    val localUri: String? = null,
    val customDocId: String? = null
) {
    val driveThumbnailUrl: String?
        get() = driveId.takeIf { it.isNotBlank() }?.let {
            "https://drive.google.com/thumbnail?id=$it&sz=w800"
        }

    val driveViewUrl: String?
        get() = driveId.takeIf { it.isNotBlank() }?.let {
            "https://drive.google.com/file/d/$it/view"
        }
}

data class QuadrantState(
    val slot: String,
    val label: String,
    val shotId: String,
    val take: Int = 1,
    val pinned: Boolean = false
)

data class BlankSlots(
    val catalyst: String,
    val camera: String,
    val prop: String,
    val twist: String
) {
    fun toFirestoreMap(): Map<String, String> = mapOf(
        "catalyst" to catalyst.take(300),
        "camera" to camera.take(300),
        "prop" to prop.take(300),
        "twist" to twist.take(300)
    )

    companion object {
        fun fromFirestoreMap(map: Map<String, String>?, fallback: BlankSlots): BlankSlots {
            if (map == null) return fallback
            return BlankSlots(
                catalyst = map["catalyst"]?.takeIf { it.isNotBlank() } ?: fallback.catalyst,
                camera = map["camera"]?.takeIf { it.isNotBlank() } ?: fallback.camera,
                prop = map["prop"]?.takeIf { it.isNotBlank() } ?: fallback.prop,
                twist = map["twist"]?.takeIf { it.isNotBlank() } ?: fallback.twist
            )
        }
    }
}

object BlankBanks {
    val catalystOptions = listOf(
        "a rogue ultrasonic ping-pong ricochet",
        "Wooshie thermal core overdrive",
        "an unmapped Star-Road shortcut",
        "Mocchi flipping the sorting table",
        "an accidental resonance surge",
        "a sudden gravity tether snap"
    )
    val cameraOptions = listOf(
        "whip-pan 2.5D isometric zoom",
        "low-angle under-shield dolly shot",
        "split-diopter bifocal rack focus",
        "orbital corkscrew crane dive",
        "handheld smash-cut crash zoom",
        "wide parallax diorama sweep"
    )
    val propOptions = listOf(
        "heated acorn catapults",
        "a modified tinker-toy hairdryer flak cannon",
        "a glowing Force-Gem prism",
        "interlocking #2 Ticonderoga spears",
        "a whistling bamboo elevator brake",
        "a copper sorting whistle"
    )
    val twistOptions = listOf(
        "gravity inverts across the tether",
        "the frozen drones melt into harmonic liquid",
        "a portal hop-off dissolves the frame",
        "both factions team up for billiards",
        "the background silhouette wakes up",
        "a flashback cuts mid-sentence"
    )
}

data class BridgeOption(
    val branch: String, // "A", "B", "C"
    val modeLabel: String,
    val stageTitle: String,
    val transitionBeat: String,
    val fillInTheBlankScript: String,
    val flowOrWhiskPrompt: String,
    val fitAnalysis: String,
    val generatedByAi: Boolean = false
)

data class BridgeState(
    val id: String, // "B1", "B2", "B3"
    val label: String,
    val fromQuadrantIndex: Int,
    val toQuadrantIndex: Int,
    val selectedBranch: String = "A",
    val blanks: BlankSlots,
    val aiOptions: Map<String, BridgeOption> = emptyMap(),
    val isGenerating: Boolean = false,
    val errorMessage: String? = null
) {
    fun resolveOption(fromShot: ShotAsset, fromTake: Int, toShot: ShotAsset, toTake: Int): BridgeOption {
        val aiOpt = aiOptions[selectedBranch]
        if (aiOpt != null) {
            return aiOpt.copy(
                fillInTheBlankScript = applyBlanks(aiOpt.fillInTheBlankScript, blanks),
                flowOrWhiskPrompt = applyBlanks(aiOpt.flowOrWhiskPrompt, blanks)
            )
        }
        return buildDefaultTemplateOption(selectedBranch, id, fromShot, fromTake, toShot, toTake, blanks)
    }

    fun resolveOptionForBranch(branch: String, fromShot: ShotAsset, fromTake: Int, toShot: ShotAsset, toTake: Int): BridgeOption {
        val aiOpt = aiOptions[branch]
        if (aiOpt != null) {
            return aiOpt.copy(
                fillInTheBlankScript = applyBlanks(aiOpt.fillInTheBlankScript, blanks),
                flowOrWhiskPrompt = applyBlanks(aiOpt.flowOrWhiskPrompt, blanks)
            )
        }
        return buildDefaultTemplateOption(branch, id, fromShot, fromTake, toShot, toTake, blanks)
    }
}

fun applyBlanks(template: String, blanks: BlankSlots): String {
    return template
        .replace("[CATALYST]", blanks.catalyst)
        .replace("[CAMERA]", blanks.camera)
        .replace("[PROP]", blanks.prop)
        .replace("[TWIST]", blanks.twist)
}

fun buildDefaultTemplateOption(
    branch: String,
    bridgeId: String,
    fromShot: ShotAsset,
    fromTake: Int,
    toShot: ShotAsset,
    toTake: Int,
    blanks: BlankSlots
): BridgeOption {
    return when (branch) {
        "B" -> BridgeOption(
            branch = "B",
            modeLabel = "Option B · Comedic / Chaotic Twist",
            stageTitle = "Improvised Detour (${fromShot.stem.take(18)} → ${toShot.stem.take(18)})",
            transitionBeat = "Unexpected fourth-wall hiccup between \"${fromShot.stem}\" (Take $fromTake) and \"${toShot.stem}\" (Take $toTake) where the squad improvises around ${blanks.catalyst}.",
            fillInTheBlankScript = "VANGUARD SCOUT: \"Wait—who swapped our blueprint for ${blanks.prop}?! Brace for ${blanks.catalyst}!\"\n[SFX: HONK-WOOSH!]\nACTION: ${blanks.camera} catches the whole squad scrambling as ${blanks.twist}.",
            flowOrWhiskPrompt = "Flow/Whisk Bridge ($bridgeId · Comedic): ${blanks.camera} bridging [${fromShot.visual}] into [${toShot.visual}], chaos sparked by ${blanks.catalyst} with ${blanks.prop} as ${blanks.twist}.",
            fitAnalysis = "Productive Chaos · Breaks tension with slapstick rhythm before snapping into the next keyframe.",
            generatedByAi = false
        )
        "C" -> BridgeOption(
            branch = "C",
            modeLabel = "Option C · Atmospheric / Mythic Scale",
            stageTitle = "Horizon Shift (${fromShot.stem.take(18)} → ${toShot.stem.take(18)})",
            transitionBeat = "Environmental metamorphosis dissolving \"${fromShot.stem}\" (Take $fromTake) into \"${toShot.stem}\" (Take $toTake) as ${blanks.twist}.",
            fillInTheBlankScript = "NARRATOR (V.O.): \"As ${blanks.catalyst} echoed across the basin, only ${blanks.prop} stood between the expedition and the horizon.\"\nCAMERA: Slow ${blanks.camera} as ${blanks.twist}.",
            flowOrWhiskPrompt = "Flow/Whisk Bridge ($bridgeId · Mythic): Atmospheric ${blanks.camera} morphing [${fromShot.visual}] into [${toShot.visual}], luminous scale, ${blanks.prop} glowing while ${blanks.twist}.",
            fitAnalysis = "Seamless Mythic Glue · Smooths tonal jumps between wildly different world assets via environmental scale.",
            generatedByAi = false
        )
        else -> BridgeOption(
            branch = "A",
            modeLabel = "Option A · Tactical / Kinetic Bridge",
            stageTitle = "Kinetic Link (${fromShot.stem.take(18)} → ${toShot.stem.take(18)})",
            transitionBeat = "Mid-action momentum bridge driving \"${fromShot.stem}\" (Take $fromTake) directly into \"${toShot.stem}\" (Take $toTake).",
            fillInTheBlankScript = "COMMANDER: \"Hold formation! Trigger ${blanks.catalyst} and deploy ${blanks.prop} before ${blanks.twist}!\"\nCAMERA: ${blanks.camera} locks onto the vanguard momentum.",
            flowOrWhiskPrompt = "Flow/Whisk Bridge ($bridgeId · Tactical): ${blanks.camera} transitioning from [${fromShot.visual}] to [${toShot.visual}], featuring ${blanks.catalyst} and ${blanks.prop} while ${blanks.twist}, consistent lighting continuity.",
            fitAnalysis = "High Continuity · Direct physical cause-and-effect motion link between adjacent quadrants.",
            generatedByAi = false
        )
    }
}

data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Loading : ChatStreamState
    data class Streaming(val partialText: String) : ChatStreamState
    data class Error(val message: String) : ChatStreamState
}

data class LayoutPreset(
    val id: String,
    val name: String,
    val badge: String,
    val rows: List<Int>,
    val tagline: String
)

object LayoutPresets {
    val all = listOf(
        LayoutPreset("asymmetric_2_3", "2 + 3 Cascade", "2 / 3", listOf(2, 3), "Two wide opening anchors feeding three kinetic payoff beats"),
        LayoutPreset("classic_2_2", "Classic 2×2", "2 / 2", listOf(2, 2), "Balanced four-quadrant storyboard grid"),
        LayoutPreset("pyramid_1_2_3", "1 + 2 + 3 Pyramid", "1 / 2 / 3", listOf(1, 2, 3), "Hero splash expanding into dual pivots and a 3-beat climax"),
        LayoutPreset("funnel_3_2", "3 + 2 Funnel", "3 / 2", listOf(3, 2), "Three converging threads snapping into two closing frames"),
        LayoutPreset("triptych_1_3_1", "1 + 3 + 1 Triptych", "1 / 3 / 1", listOf(1, 3, 1), "Opening frame, three-beat middle montage, closing hook"),
        LayoutPreset("grid_3_3", "3 + 3 Panorama", "3 / 3", listOf(3, 3), "Six-frame wide storyboard strip across two rows")
    )

    fun labelForFrame(index: Int, total: Int): String {
        if (index == 0) return "Opening Anchor (K0)"
        if (index == total - 1) return "Resolution / Hook (Kn)"
        return when (index) {
            1 -> "Catalyst / Pivot"
            2 -> "Escalation / Turn"
            3 -> "Clash / Complication"
            4 -> "Reversal / Wildcard"
            5 -> "Climax Surge"
            6 -> "Aftershock Beat"
            else -> "Story Beat ${index + 1}"
        }
    }
}

// --- Firestore Persisted Models (1:1 parity with firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class StoryboardProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val logline: String = "",
    val q1ShotId: String = "s1",
    val q2ShotId: String = "s6",
    val q3ShotId: String = "s20",
    val q4ShotId: String = "s7",
    val q1Take: Int = 1,
    val q2Take: Int = 1,
    val q3Take: Int = 1,
    val q4Take: Int = 1,
    val q1Pinned: Boolean = false,
    val q2Pinned: Boolean = false,
    val q3Pinned: Boolean = false,
    val q4Pinned: Boolean = false,
    val b1Branch: String = "A",
    val b2Branch: String = "B",
    val b3Branch: String = "C",
    val b1StageTitle: String = "",
    val b2StageTitle: String = "",
    val b3StageTitle: String = "",
    val b1Script: String = "",
    val b2Script: String = "",
    val b3Script: String = "",
    val b1FlowPrompt: String = "",
    val b2FlowPrompt: String = "",
    val b3FlowPrompt: String = "",
    val b1Blanks: Map<String, String> = emptyMap(),
    val b2Blanks: Map<String, String> = emptyMap(),
    val b3Blanks: Map<String, String> = emptyMap(),
    val layoutRows: List<Int> = emptyList(),
    val frames: List<Map<String, Any>> = emptyList(),
    val bridges: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomShotRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stem: String = "",
    val category: String = "",
    val origin: String = "FLOW_IMAGE",
    val role: String = "PRIMARY_KEYFRAME_ANCHOR",
    val visual: String = "",
    val driveId: String = "",
    val takesCount: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toShotAsset(): ShotAsset = ShotAsset(
        id = "custom_$id",
        stem = stem,
        category = category,
        origin = ShotOrigin.fromRaw(origin),
        role = role,
        visual = visual,
        driveId = driveId,
        takesCount = takesCount.coerceIn(1, 100),
        customDocId = id
    )
}
