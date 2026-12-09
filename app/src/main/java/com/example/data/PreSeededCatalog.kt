package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object PreSeededCatalog {
    const val CATEGORY_ALL = "ALL"
    const val CAT_TACTICAL = "Tactical Militia"
    const val CAT_AERONAUTUCK = "Aeronautuck & Star-Road"
    const val CAT_HEROES = "Heroes & Cameos"
    const val CAT_PHYSICS = "Physics & Worlds"
    const val CAT_COMICS = "Comics & Jokes"
    const val CAT_WHISK = "Whisk Imports"

    val categories = listOf(
        CATEGORY_ALL,
        CAT_TACTICAL,
        CAT_AERONAUTUCK,
        CAT_HEROES,
        CAT_PHYSICS,
        CAT_COMICS,
        CAT_WHISK
    )

    val shots: List<ShotAsset> = listOf(
        ShotAsset(
            id = "s1",
            stem = "Testudo flanked by",
            category = CAT_TACTICAL,
            origin = ShotOrigin.FLOW_VIDEO,
            role = "IN_BETWEEN_MOTION_CLIP",
            takesCount = 6,
            driveId = "1hXByISd_XAZwU8Be5ivK2RahbVmsKW_T",
            visual = "Interlocking ping-pong paddle Roman Testudo of hedgehogs marching across alien frost."
        ),
        ShotAsset(
            id = "s2",
            stem = "Pingpong ball rain",
            category = CAT_TACTICAL,
            origin = ShotOrigin.FLOW_VIDEO,
            role = "IN_BETWEEN_MOTION_CLIP",
            takesCount = 6,
            driveId = "1NUEogfdmNXSzROzkg_ngYI0TCTibnrAk",
            visual = "Kinetic downpour of thousands of glowing ping-pong balls bouncing off paddle shields."
        ),
        ShotAsset(
            id = "s3",
            stem = "Badger battalion air",
            category = CAT_TACTICAL,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 6,
            driveId = "1wYni1EOrhI_FrUW1_Af_CY6SuutTPldA",
            visual = "Airborne badger vanguard dropping with ironing-board snowplow wedges."
        ),
        ShotAsset(
            id = "s4",
            stem = "Celestial Foundry Summit",
            category = CAT_TACTICAL,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "SCENE_WORLD_ANCHOR",
            takesCount = 6,
            driveId = "1e4ygCKPhlJROZqqk7ELLYPNxbIOLUsjp",
            visual = "High-altitude molten forge summit surrounded by Minion and Mettaur builders."
        ),
        ShotAsset(
            id = "s5",
            stem = "Minions mining Force-Gems",
            category = CAT_TACTICAL,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 6,
            driveId = "1AYs1lMsDFhbmqLEiWVlXznG-HMeuDxA0",
            visual = "Subterranean crystal cavern with squad extracting glowing Force-Gems."
        ),
        ShotAsset(
            id = "s6",
            stem = "Aeronautuck Elevator storyboard",
            category = CAT_AERONAUTUCK,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 6,
            driveId = "1aPLFChngrUaju7DESfJJwvSrqaWWXQKN",
            visual = "Vertical bamboo and cable atmospheric tether elevator ascending through cloud deck."
        ),
        ShotAsset(
            id = "s7",
            stem = "Ragnarok platform storyboard",
            category = CAT_AERONAUTUCK,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 4,
            driveId = "1DW0R_zGs_LK393Vi0zgF-cGgpWH-5Ksk",
            visual = "Orbital Ragnarok platform confrontation deploying the Atmospheric Anchor sword."
        ),
        ShotAsset(
            id = "s8",
            stem = "Here's our jumping",
            category = CAT_AERONAUTUCK,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "ALTERNATE_MULTI_TAKE",
            takesCount = 7,
            driveId = "1KR4oV5LDPgy7LEPmytbV1jCUyGZxr9Gu",
            visual = "Zero-gravity leap across fractured sky-dock platforms above the basin."
        ),
        ShotAsset(
            id = "s9",
            stem = "Commander manifesting Star-Road",
            category = CAT_AERONAUTUCK,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 4,
            driveId = "11HpsAeRVIEoE2bhf6KSrNji3r9rctjCH",
            visual = "Bio-digital Star-Road prism bridge materializing under Commander gesture."
        ),
        ShotAsset(
            id = "s10",
            stem = "Chosen One descends",
            category = CAT_AERONAUTUCK,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 6,
            driveId = "1EeFvbFCHyf-YamLEOQSR3K2rZ6FMcopD",
            visual = "Vertical beam descent into the thawing caldera arena."
        ),
        ShotAsset(
            id = "s11",
            stem = "Ana-kun in throne",
            category = CAT_HEROES,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "SUBJECT_SEED",
            takesCount = 6,
            driveId = "1OZJeQuEbbNAnL7yvRJFUKidHBkOrnsOB",
            visual = "Protagonist seated in high-altitude command throne overlooking telemetry holo-basin."
        ),
        ShotAsset(
            id = "s12",
            stem = "Angel Slime vs Drowny Bubble",
            category = CAT_HEROES,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 4,
            driveId = "1DsH31xulWBejWI0m6TF6qa4Omrj9czVK",
            visual = "Winged Angel Slime clashing mid-air with iridescent Drowny Bubble."
        ),
        ShotAsset(
            id = "s13",
            stem = "Mew Kirby Pingpong Billiards",
            category = CAT_HEROES,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 4,
            driveId = "1pnnnxwaFB0l25FkLxpdT71iRmqbm9Z0u",
            visual = "Mew and Kirby cosmic ping-pong billiards ricochet trick-shot arena."
        ),
        ShotAsset(
            id = "s14",
            stem = "Mocchi Sorting Hatt and Tables",
            category = CAT_HEROES,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "SUBJECT_SEED",
            takesCount = 1,
            driveId = "13TbmBlheo00SqEi1CV5CWgBbR9aTT1E9",
            visual = "Mocchi wearing the Sorting Hat dispatching cards across modular tables."
        ),
        ShotAsset(
            id = "s15",
            stem = "Tunnel bending waveform attraction",
            category = CAT_PHYSICS,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "SCENE_WORLD_ANCHOR",
            takesCount = 4,
            driveId = "10z2SGlFz_UYtM_Auq6Xw-ysqZWbnNuZ0",
            visual = "Non-linear acoustic and optical corridor warping toward harmonic attractor."
        ),
        ShotAsset(
            id = "s16",
            stem = "Water floaty icey castle melty",
            category = CAT_PHYSICS,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "SCENE_WORLD_ANCHOR",
            takesCount = 4,
            driveId = "1U7XKNoDd4mz3wlVYkhAcgmjBOKz-PBgy",
            visual = "Buoyant thawing glacier citadel transitioning from ice-lock into floating hydro-oasis."
        ),
        ShotAsset(
            id = "s17",
            stem = "Bioregenesis miracle sunflower",
            category = CAT_PHYSICS,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "SCENE_WORLD_ANCHOR",
            takesCount = 4,
            driveId = "1MzbxUCVqaRwHpZMa3Z21XV0MZPL_qkR3",
            visual = "Giant heliotropic crystalline sunflower radiating thermal microclimate."
        ),
        ShotAsset(
            id = "s18",
            stem = "Hedgehogs loading popcorn",
            category = CAT_COMICS,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 6,
            driveId = "16QzZTkMIyo8O-3IpuYe-Z4s9CfRITS_2",
            visual = "Plucky hedgehog artillery crew loading heated popcorn kernels into spoon catapults."
        ),
        ShotAsset(
            id = "s19",
            stem = "Comic for overlapping solutions",
            category = CAT_COMICS,
            origin = ShotOrigin.FLOW_IMAGE,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 1,
            driveId = "1wM0c2S5fnKYPTAd9UhiLbpqJFmIkhfDY",
            visual = "Multi-panel meta-comic diagramming convergent engineering solutions."
        ),
        ShotAsset(
            id = "s20",
            stem = "Whisk Nimbus Oasis Storyboard",
            category = CAT_WHISK,
            origin = ShotOrigin.WHISK_IMPORT,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 12,
            driveId = "1d65wQnpyOITanL6uDnzV9Fw7PD6_NLDS",
            visual = "Whisk subject and scene remix of the Everflowing Oasis Nimbus Augmentation Array."
        ),
        ShotAsset(
            id = "s21",
            stem = "Whisk Composite Vidya Storyboard",
            category = CAT_WHISK,
            origin = ShotOrigin.WHISK_IMPORT,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 8,
            driveId = "10S2xn8u8EW7_2GE5aNgdjtgFsGJ1ssOd",
            visual = "Whisk multi-era retro-futuristic composite storyboard frame."
        ),
        ShotAsset(
            id = "s22",
            stem = "Whisk AI Studio Canvas Batch",
            category = CAT_WHISK,
            origin = ShotOrigin.WHISK_IMPORT,
            role = "PRIMARY_KEYFRAME_ANCHOR",
            takesCount = 49,
            driveId = "1nsvyOMzjv1eeNAkR9mEqCseUIiEsTFeS",
            visual = "Imported Whisk storyboard canvas sequence from Google AI Studio library."
        )
    )

    fun parseSeedManifestJson(rawJson: String): List<ShotAsset> {
        val trimmed = rawJson.trim()
        val array = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val root = JSONObject(trimmed)
                root.optJSONArray("shots")
                    ?: root.optJSONArray("groups")
                    ?: root.optJSONArray("items")
                    ?: JSONArray()
            }
            else -> return emptyList()
        }
        val parsed = mutableListOf<ShotAsset>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val stem = obj.optString("stem").ifBlank { obj.optString("name") }.trim()
            if (stem.isBlank()) continue
            val rawCat = obj.optString("cat").ifBlank { obj.optString("category", CAT_WHISK) }
            val normalizedCat = normalizeCategory(rawCat)
            val origin = ShotOrigin.fromRaw(obj.optString("origin", "FLOW_IMAGE"))
            val role = obj.optString("role", "PRIMARY_KEYFRAME_ANCHOR").take(80)
            val visual = obj.optString("notes").ifBlank { obj.optString("visual", "Imported Flow/Whisk shot group.") }.take(600)
            val takesArray = obj.optJSONArray("takes")
            val takesCount = when {
                takesArray != null && takesArray.length() > 0 -> takesArray.length()
                obj.has("takes") -> obj.optInt("takes", 1)
                else -> 1
            }.coerceIn(1, 100)
            val driveId = when {
                obj.optString("driveId").isNotBlank() -> obj.optString("driveId")
                takesArray != null && takesArray.length() > 0 -> takesArray.optJSONObject(0)?.optString("id").orEmpty()
                else -> ""
            }.take(128)

            parsed.add(
                ShotAsset(
                    id = "seed_${System.currentTimeMillis()}_$i",
                    stem = stem.take(140),
                    category = normalizedCat,
                    origin = origin,
                    role = role,
                    visual = visual,
                    driveId = driveId,
                    takesCount = takesCount
                )
            )
        }
        return parsed
    }

    private fun normalizeCategory(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("tactical") || lower.contains("militia") || lower.contains("hedgehog") -> CAT_TACTICAL
            lower.contains("aero") || lower.contains("ragnarok") || lower.contains("star") -> CAT_AERONAUTUCK
            lower.contains("hero") || lower.contains("cameo") || lower.contains("character") -> CAT_HEROES
            lower.contains("bio") || lower.contains("physics") || lower.contains("wave") || lower.contains("world") -> CAT_PHYSICS
            lower.contains("comic") || lower.contains("joke") || lower.contains("panel") -> CAT_COMICS
            lower.contains("whisk") || lower.contains("canvas") -> CAT_WHISK
            else -> raw.take(80).ifBlank { CAT_WHISK }
        }
    }
}
