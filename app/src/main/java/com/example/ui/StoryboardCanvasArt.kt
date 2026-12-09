package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.data.PreSeededCatalog
import com.example.data.ShotAsset
import com.example.ui.theme.CatAirshipCyan
import com.example.ui.theme.CatComicViolet
import com.example.ui.theme.CatHeroRose
import com.example.ui.theme.CatPhysicsEmerald
import com.example.ui.theme.CatTacticalAmber
import com.example.ui.theme.CatWhiskGold
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlate
import kotlin.math.abs
import kotlin.math.sin

fun categoryAccentColor(category: String): Color = when (category) {
    PreSeededCatalog.CAT_TACTICAL -> CatTacticalAmber
    PreSeededCatalog.CAT_AERONAUTUCK -> CatAirshipCyan
    PreSeededCatalog.CAT_HEROES -> CatHeroRose
    PreSeededCatalog.CAT_PHYSICS -> CatPhysicsEmerald
    PreSeededCatalog.CAT_COMICS -> CatComicViolet
    else -> CatWhiskGold
}

@Composable
fun ShotFrameVisual(
    shot: ShotAsset,
    take: Int,
    modifier: Modifier = Modifier
) {
    val imageModel = shot.localUri ?: shot.driveThumbnailUrl
    Box(modifier = modifier.background(StudioObsidian)) {
        if (imageModel != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageModel)
                    .crossfade(true)
                    .build(),
                contentDescription = shot.stem,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    ProceduralStoryboardCanvas(shot = shot, take = take, modifier = Modifier.fillMaxSize())
                },
                error = {
                    ProceduralStoryboardCanvas(shot = shot, take = take, modifier = Modifier.fillMaxSize())
                }
            )
        } else {
            ProceduralStoryboardCanvas(shot = shot, take = take, modifier = Modifier.fillMaxSize())
        }

        // Subtle bottom vignette for crisp badge readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            StudioObsidian.copy(alpha = 0.25f),
                            StudioObsidian.copy(alpha = 0.85f)
                        )
                    )
                )
        )
    }
}

@Composable
fun ProceduralStoryboardCanvas(
    shot: ShotAsset,
    take: Int,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(shot.category)
    val seed = abs((shot.stem.hashCode() * 31) + take * 17)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Deep cinema gradient backdrop
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    StudioObsidian,
                    accent.copy(alpha = 0.24f),
                    StudioSlate
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Category-distinctive geometric cinema motif
        when (shot.category) {
            PreSeededCatalog.CAT_TACTICAL -> {
                // Shield phalanx hex / chevron lattice
                val cols = 6
                val rows = 3
                val cellW = w / cols
                val cellH = h / rows
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        val cx = c * cellW + ((take * 9) % 24)
                        val cy = r * cellH
                        drawRect(
                            color = accent.copy(alpha = if ((r + c + seed) % 3 == 0) 0.22f else 0.08f),
                            topLeft = Offset(cx + 3f, cy + 3f),
                            size = Size(cellW - 8f, cellH - 8f),
                            style = Stroke(width = 1.5f)
                        )
                    }
                }
            }
            PreSeededCatalog.CAT_AERONAUTUCK -> {
                // Vertical tether beam + horizon altitude arcs
                val beamX = w * (0.28f + ((seed % 5) * 0.1f))
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset(beamX, 0f),
                    end = Offset(beamX, h),
                    strokeWidth = 3f
                )
                for (i in 1..4) {
                    val y = h * (i / 5f)
                    drawLine(
                        color = accent.copy(alpha = 0.22f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.2f
                    )
                }
                drawCircle(
                    color = accent.copy(alpha = 0.28f),
                    radius = h * 0.28f,
                    center = Offset(beamX, h * 0.42f),
                    style = Stroke(width = 2f)
                )
            }
            PreSeededCatalog.CAT_HEROES -> {
                // Radiant character silhouette halo + dramatic spotlight beams
                val center = Offset(w * (0.45f + (take % 3) * 0.08f), h * 0.45f)
                for (r in 1..3) {
                    drawCircle(
                        color = accent.copy(alpha = 0.34f / r),
                        radius = h * (0.16f * r),
                        center = center,
                        style = Stroke(width = 2.2f)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.35f), Color.Transparent),
                        center = center,
                        radius = h * 0.5f
                    ),
                    radius = h * 0.5f,
                    center = center
                )
            }
            PreSeededCatalog.CAT_PHYSICS -> {
                // Harmonic resonant waveforms
                for (wave in 0..2) {
                    val path = Path()
                    val baseY = h * (0.3f + wave * 0.2f)
                    val amp = h * (0.08f + wave * 0.03f)
                    path.moveTo(0f, baseY)
                    var x = 0f
                    while (x <= w) {
                        val y = baseY + sin((x / w) * 10f + take + wave).toFloat() * amp
                        path.lineTo(x, y)
                        x += 8f
                    }
                    drawPath(
                        path = path,
                        color = accent.copy(alpha = 0.42f - wave * 0.08f),
                        style = Stroke(width = 2.2f)
                    )
                }
            }
            PreSeededCatalog.CAT_COMICS -> {
                // Dynamic comic speedlines radiating from focal point
                val focus = Offset(w * 0.72f, h * 0.38f)
                for (i in 0..11) {
                    val endX = if (i % 2 == 0) 0f else w
                    val endY = (h / 11f) * i
                    drawLine(
                        color = accent.copy(alpha = 0.25f),
                        start = focus,
                        end = Offset(endX, endY),
                        strokeWidth = 1.6f
                    )
                }
            }
            else -> {
                // Whisk overlapping prism canvases
                val shift = (take * 12f) % 36f
                drawRect(
                    color = accent.copy(alpha = 0.28f),
                    topLeft = Offset(w * 0.14f + shift * 0.3f, h * 0.16f),
                    size = Size(w * 0.46f, h * 0.56f),
                    style = Stroke(width = 2f)
                )
                drawRect(
                    color = CatAirshipCyan.copy(alpha = 0.32f),
                    topLeft = Offset(w * 0.36f - shift * 0.2f, h * 0.28f),
                    size = Size(w * 0.48f, h * 0.54f),
                    style = Stroke(width = 2f)
                )
            }
        }

        // Subtle cinema rule-of-thirds camera viewfinder guides
        val guideColor = Color.White.copy(alpha = 0.08f)
        drawLine(guideColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1f)
        drawLine(guideColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), strokeWidth = 1f)
        drawLine(guideColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1f)
        drawLine(guideColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), strokeWidth = 1f)
    }
}
