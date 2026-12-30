package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.bedrock.BedrockPackGenerator
import com.example.bedrock.BoneBox
import com.example.bedrock.RiggedGeometry
import com.example.bedrock.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class ProjectedFace(
    val points: List<Offset>,
    val depth: Float,
    val fill: Color,
    val stroke: Color
)

/**
 * Zero-CDN, offline-capable interactive 3D viewport for Bedrock .geo.json rigs.
 * Supports touch-to-rotate, zoom, wireframe overlay, and live skeletal animations.
 */
@Composable
fun Bedrock3DViewport(
    geometry: RiggedGeometry,
    title: String,
    smoothStyle: Boolean,
    modifier: Modifier = Modifier,
    heightDp: Int = 228
) {
    var yaw by remember { mutableFloatStateOf(-0.65f) }
    var pitch by remember { mutableFloatStateOf(0.32f) }
    var zoom by remember { mutableFloatStateOf(1.0f) }
    var animate by remember { mutableStateOf(true) }
    var wireframe by remember { mutableStateOf(false) }
    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (animate) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            animTime += dt
            if (animTime > 60f) animTime = 0f
        }
    }

    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val accentCyan = MaterialTheme.colorScheme.secondary
    val emerald = MaterialTheme.colorScheme.primary
    val borderColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF101824),
                        surfaceBg
                    )
                )
            )
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .testTag("viewport_3d_canvas")
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        yaw += dragAmount.x * 0.011f
                        pitch = (pitch + dragAmount.y * 0.009f).coerceIn(-1.1f, 1.15f)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.62f
                val baseScale = (minOf(size.width, size.height) / 56f) * zoom

                val cosY = cos(yaw)
                val sinY = sin(yaw)
                val cosP = cos(pitch)
                val sinP = sin(pitch)

                fun project(x: Float, y: Float, z: Float): Pair<Offset, Float> {
                    val rx = x * cosY - z * sinY
                    val rz = x * sinY + z * cosY
                    val ry = y * cosP - rz * sinP
                    val depth = y * sinP + rz * cosP + 90f
                    val persp = 90f / depth.coerceAtLeast(25f)
                    return Offset(cx + rx * baseScale * persp, cy - ry * baseScale * persp) to depth
                }

                // Draw ground blueprint grid
                val gridExtent = 28f
                val step = 7f
                var g = -gridExtent
                while (g <= gridExtent) {
                    val a = project(g, 0f, -gridExtent).first
                    val b = project(g, 0f, gridExtent).first
                    drawLine(gridColor, a, b, strokeWidth = 1f)
                    val c = project(-gridExtent, 0f, g).first
                    val d = project(gridExtent, 0f, g).first
                    drawLine(gridColor, c, d, strokeWidth = 1f)
                    g += step
                }

                // Draw axis gizmo
                val origin = project(0f, 0.2f, 0f).first
                drawLine(Color(0xFFEF4444).copy(alpha = 0.7f), origin, project(12f, 0.2f, 0f).first, strokeWidth = 2f)
                drawLine(emerald.copy(alpha = 0.8f), origin, project(0f, 12f, 0f).first, strokeWidth = 2f)
                drawLine(accentCyan.copy(alpha = 0.8f), origin, project(0f, 0.2f, 12f).first, strokeWidth = 2f)

                val faces = mutableListOf<ProjectedFace>()

                for (bone in geometry.bones) {
                    val name = bone.name.lowercase()
                    var rotX = bone.rotation.x * (PI.toFloat() / 180f)
                    var rotY = bone.rotation.y * (PI.toFloat() / 180f)
                    var rotZ = bone.rotation.z * (PI.toFloat() / 180f)
                    var offsetY = 0f

                    if (animate) {
                        when {
                            name.startsWith("wheel_") -> rotX += animTime * 4.5f
                            name == "steering_wheel" -> rotZ += sin(animTime * 2.5f) * 0.22f
                            name == "jaw" -> rotX += abs(sin(animTime * 3.0f)) * 0.42f
                            name.startsWith("tail") -> rotY += sin(animTime * 2.2f) * 0.26f
                            name == "leg_l" || name == "leg_fl" || name == "leg_br" -> rotX += sin(animTime * 3.8f) * 0.45f
                            name == "leg_r" || name == "leg_fr" || name == "leg_bl" -> rotX -= sin(animTime * 3.8f) * 0.45f
                            name.startsWith("stem") || name.startsWith("leaf") -> rotZ += sin(animTime * 1.8f) * 0.08f
                            name == "body" -> offsetY = sin(animTime * 3.2f) * 0.45f
                            name == "blade" || name == "tip" || name == "gem_core" -> offsetY = sin(animTime * 2.4f) * 0.8f
                        }
                    }

                    for (cube in bone.cubes) {
                        val baseColor = Color(BedrockPackGenerator.parseSafeColor(cube.colorHex, 0xFF22C55E.toInt()))
                        addCubeFaces(
                            cube = cube,
                            pivot = bone.pivot,
                            rot = Vec3(rotX, rotY, rotZ),
                            offsetY = offsetY,
                            baseColor = baseColor,
                            wireframe = wireframe,
                            wireColor = accentCyan,
                            smooth = smoothStyle,
                            project = ::project,
                            out = faces
                        )
                    }
                }

                // Painter's algorithm: farthest first
                faces.sortByDescending { it.depth }
                val path = Path()
                for (face in faces) {
                    path.reset()
                    val pts = face.points
                    path.moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
                    path.close()
                    if (!wireframe) {
                        drawPath(path, face.fill)
                    }
                    drawPath(path, face.stroke, style = Stroke(width = if (wireframe) 1.6f else 1.0f))
                }

                // Draw subtle glow dot at top-center bone indicator
                drawCircle(emerald.copy(alpha = 0.25f), radius = 14f, center = Offset(size.width - 28f, 24f))
                drawCircle(emerald, radius = 5f, center = Offset(size.width - 28f, 24f))
            }

            // Overlay HUD badges
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = "${geometry.bones.size} bones • ${geometry.sourceFormat}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Drag to rotate 3D",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = 10.dp)
            )
        }

        // Bottom toolbar controls (all 48.dp touch targets!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { animate = !animate },
                    modifier = Modifier.testTag("viewport_toggle_anim")
                ) {
                    Icon(
                        imageVector = if (animate) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (animate) "Pause animation" else "Play animation",
                        tint = if (animate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { wireframe = !wireframe },
                    modifier = Modifier.testTag("viewport_toggle_wireframe")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridOn,
                        contentDescription = "Toggle wireframe",
                        tint = if (wireframe) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = if (smoothStyle) "Smooth Rig" else "Voxel Rig",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { zoom = (zoom - 0.18f).coerceAtLeast(0.55f) },
                    modifier = Modifier.testTag("viewport_zoom_out")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomOut,
                        contentDescription = "Zoom out",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { zoom = (zoom + 0.18f).coerceAtMost(1.85f) },
                    modifier = Modifier.testTag("viewport_zoom_in")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Zoom in",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { yaw = -0.65f; pitch = 0.32f; zoom = 1.0f },
                    modifier = Modifier.testTag("viewport_reset_cam")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset camera",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun addCubeFaces(
    cube: BoneBox,
    pivot: Vec3,
    rot: Vec3,
    offsetY: Float,
    baseColor: Color,
    wireframe: Boolean,
    wireColor: Color,
    smooth: Boolean,
    project: (Float, Float, Float) -> Pair<Offset, Float>,
    out: MutableList<ProjectedFace>
) {
    val x0 = cube.originX
    val y0 = cube.originY
    val z0 = cube.originZ
    val x1 = x0 + cube.sizeX
    val y1 = y0 + cube.sizeY
    val z1 = z0 + cube.sizeZ

    val rawVerts = arrayOf(
        Vec3(x0, y0, z0), Vec3(x1, y0, z0), Vec3(x1, y1, z0), Vec3(x0, y1, z0),
        Vec3(x0, y0, z1), Vec3(x1, y0, z1), Vec3(x1, y1, z1), Vec3(x0, y1, z1)
    )

    val cx = cos(rot.x); val sx = sin(rot.x)
    val cy = cos(rot.y); val sy = sin(rot.y)
    val cz = cos(rot.z); val sz = sin(rot.z)

    val projected = rawVerts.map { v ->
        var px = v.x - pivot.x
        var py = v.y - pivot.y
        var pz = v.z - pivot.z
        // Rotate X
        val yA = py * cx - pz * sx
        val zA = py * sx + pz * cx
        py = yA; pz = zA
        // Rotate Y
        val xB = px * cy + pz * sy
        val zB = -px * sy + pz * cy
        px = xB; pz = zB
        // Rotate Z
        val xC = px * cz - py * sz
        val yC = px * sz + py * cz
        project(xC + pivot.x, yC + pivot.y + offsetY, zB + pivot.z)
    }

    val faceDefs = arrayOf(
        intArrayOf(0, 1, 2, 3) to 0.88f, // front
        intArrayOf(5, 4, 7, 6) to 0.72f, // back
        intArrayOf(4, 0, 3, 7) to 0.80f, // left
        intArrayOf(1, 5, 6, 2) to 0.94f, // right
        intArrayOf(3, 2, 6, 7) to 1.08f, // top
        intArrayOf(4, 5, 1, 0) to 0.62f  // bottom
    )

    for ((idx, shade) in faceDefs) {
        val pts = idx.map { projected[it].first }
        val avgDepth = idx.map { projected[it].second }.average().toFloat()
        val shaded = Color(
            red = (baseColor.red * shade).coerceIn(0f, 1f),
            green = (baseColor.green * shade).coerceIn(0f, 1f),
            blue = (baseColor.blue * shade).coerceIn(0f, 1f),
            alpha = 0.96f
        )
        val stroke = if (wireframe) {
            wireColor.copy(alpha = 0.85f)
        } else {
            Color.Black.copy(alpha = if (smooth) 0.14f else 0.34f)
        }
        out.add(ProjectedFace(pts, avgDepth, shaded, stroke))
    }
}
