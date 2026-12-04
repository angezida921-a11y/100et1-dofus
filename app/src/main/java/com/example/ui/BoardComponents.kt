package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private const val BOARD_VIRTUAL_W = 1900f
private const val BOARD_VIRTUAL_H = 1650f

/**
 * Generates 101 evenly arc-length spaced points along a winding closed elliptical loop
 * ("une ellipse qui tourne en boucle / boucle hasardeuse").
 */
private fun generateEllipticalLoopPoints(count: Int, widthPx: Float, heightPx: Float): List<Offset> {
    val samples = 2400
    val cx = widthPx * 0.5f
    val cy = heightPx * 0.5f
    val rawPoints = ArrayList<Offset>(samples + 1)
    val cumDist = FloatArray(samples + 1)

    for (i in 0..samples) {
        val theta = (i.toDouble() / samples.toDouble()) * 2.0 * PI
        // Organic winding elliptical radius with multi-harmonic waves
        val rNorm = 0.33f +
            0.075f * cos(5.0 * theta + 0.35).toFloat() +
            0.032f * sin(3.0 * theta - 0.75).toFloat() +
            0.018f * cos(7.0 * theta + 1.1).toFloat()

        // Start Case 1 at bottom (theta = PI/2) and wind clockwise
        val angle = theta + PI / 2.0
        val x = cx + (widthPx * rNorm * 1.04f) * cos(angle).toFloat()
        val y = cy + (heightPx * rNorm * 0.98f) * sin(angle).toFloat()
        val pt = Offset(x, y)
        rawPoints.add(pt)
        if (i > 0) {
            val prev = rawPoints[i - 1]
            cumDist[i] = cumDist[i - 1] + hypot(pt.x - prev.x, pt.y - prev.y)
        }
    }

    val totalLength = cumDist[samples]
    val result = ArrayList<Offset>(count)
    var rawIdx = 0
    for (k in 0 until count) {
        val target = (k.toFloat() / count.toFloat()) * totalLength
        while (rawIdx < samples - 1 && cumDist[rawIdx + 1] < target) {
            rawIdx++
        }
        val d0 = cumDist[rawIdx]
        val d1 = cumDist[rawIdx + 1]
        val t = if (d1 > d0) (target - d0) / (d1 - d0) else 0f
        val p0 = rawPoints[rawIdx]
        val p1 = rawPoints[rawIdx + 1]
        result.add(Offset(p0.x + (p1.x - p0.x) * t, p0.y + (p1.y - p0.y) * t))
    }
    return result
}

private fun buildTileShapePath(shape: TileShape, width: Float, height: Float, pad: Float = 2f): Path {
    val cx = width / 2f
    val cy = height / 2f
    val rx = (width / 2f) - pad
    val ry = (height / 2f) - pad
    val path = Path()

    when (shape) {
        TileShape.SQUARE -> {
            val r = min(width, height) * 0.16f
            path.addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = pad,
                    top = pad,
                    right = width - pad,
                    bottom = height - pad,
                    cornerRadius = CornerRadius(r, r)
                )
            )
        }
        TileShape.CIRCLE -> {
            path.addOval(
                androidx.compose.ui.geometry.Rect(
                    left = pad,
                    top = pad,
                    right = width - pad,
                    bottom = height - pad
                )
            )
        }
        TileShape.TRIANGLE -> {
            path.moveTo(cx, pad)
            path.lineTo(width - pad, height - pad)
            path.lineTo(pad, height - pad)
            path.close()
        }
        TileShape.DIAMOND -> {
            path.moveTo(cx, pad)
            path.lineTo(width - pad, cy)
            path.lineTo(cx, height - pad)
            path.lineTo(pad, cy)
            path.close()
        }
        TileShape.EXPLOSION -> {
            // Spiky starburst explosion for traps!
            val spikes = 11
            val outerR = min(rx, ry) * 1.04f
            val innerR = min(rx, ry) * 0.62f
            for (i in 0 until spikes * 2) {
                val angle = (i * PI / spikes) - PI / 2.0
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        TileShape.STAR -> {
            // Rare 5-pointed Star!
            val points = 5
            val outerR = min(rx, ry) * 1.05f
            val innerR = min(rx, ry) * 0.45f
            for (i in 0 until points * 2) {
                val angle = (i * PI / points) - PI / 2.0
                val r = if (i % 2 == 0) outerR else innerR
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        TileShape.HEXAGON -> {
            val r = min(rx, ry)
            for (i in 0 until 6) {
                val angle = (i * PI / 3.0) - PI / 6.0
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        TileShape.PENTAGON -> {
            val r = min(rx, ry)
            for (i in 0 until 5) {
                val angle = (i * 2.0 * PI / 5.0) - PI / 2.0
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        TileShape.OCTAGON -> {
            val r = min(rx, ry)
            for (i in 0 until 8) {
                val angle = (i * PI / 4.0) + PI / 8.0
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        TileShape.SHIELD -> {
            path.moveTo(pad + rx * 0.12f, pad + ry * 0.1f)
            path.lineTo(cx, pad)
            path.lineTo(width - pad - rx * 0.12f, pad + ry * 0.1f)
            path.lineTo(width - pad - rx * 0.08f, cy + ry * 0.25f)
            path.lineTo(cx, height - pad)
            path.lineTo(pad + rx * 0.08f, cy + ry * 0.25f)
            path.close()
        }
    }
    return path
}

@Composable
fun Dofus101Board(
    tiles: List<PropertyTile>,
    players: List<Player>,
    traps: List<BoardTrap>,
    currentPlayer: Player?,
    diceResult: Pair<Int, Int>,
    isRolling: Boolean,
    bankPioux: Long,
    cardsRemaining: Int,
    bannerMessage: String?,
    onTileClick: (PropertyTile) -> Unit,
    onDiceClick: () -> Unit,
    canRoll: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1A3A29), Color(0xFF0E2117), Color(0xFF07130D))
                )
            )
    ) {
        val viewportW = with(density) { maxWidth.toPx() }
        val viewportH = with(density) { maxHeight.toPx() }
        val boardWPx = with(density) { BOARD_VIRTUAL_W.dp.toPx() }
        val boardHPx = with(density) { BOARD_VIRTUAL_H.dp.toPx() }

        val fitScale = remember(viewportW, viewportH, boardWPx, boardHPx) {
            min(viewportW / boardWPx, viewportH / boardHPx) * 0.95f
        }

        val loopPoints = remember(boardWPx, boardHPx) {
            generateEllipticalLoopPoints(101, boardWPx, boardHPx)
        }

        var followPlayer by remember { mutableStateOf(true) }
        var manualScale by remember { mutableStateOf(0.95f) }
        var manualOffset by remember { mutableStateOf(Offset.Zero) }

        val targetScale = if (followPlayer) manualScale.coerceIn(0.65f, 1.75f) else fitScale
        val targetOffset = if (followPlayer && currentPlayer != null) {
            val pt = loopPoints.getOrElse(currentPlayer.position) { Offset(boardWPx / 2f, boardHPx / 2f) }
            Offset(
                x = (boardWPx / 2f - pt.x) * targetScale,
                y = (boardHPx / 2f - pt.y) * targetScale
            )
        } else if (followPlayer) {
            manualOffset
        } else {
            Offset.Zero
        }

        val animatedScale by animateFloatAsState(
            targetValue = targetScale,
            animationSpec = spring(stiffness = 220f),
            label = "cam_scale"
        )
        val animatedOffsetX by animateFloatAsState(
            targetValue = targetOffset.x,
            animationSpec = spring(stiffness = 180f),
            label = "cam_x"
        )
        val animatedOffsetY by animateFloatAsState(
            targetValue = targetOffset.y,
            animationSpec = spring(stiffness = 180f),
            label = "cam_y"
        )

        val displayScale = if (followPlayer || !followPlayer) animatedScale else manualScale
        val displayOffset = if (followPlayer) Offset(animatedOffsetX, animatedOffsetY) else manualOffset

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(fitScale) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (kotlin.math.abs(pan.x) > 3f || kotlin.math.abs(pan.y) > 3f || kotlin.math.abs(zoom - 1f) > 0.02f) {
                            if (followPlayer) {
                                manualOffset = Offset(animatedOffsetX, animatedOffsetY)
                                manualScale = animatedScale
                                followPlayer = false
                            }
                            val nextScale = (manualScale * zoom).coerceIn(fitScale * 0.9f, 2.0f)
                            manualScale = nextScale
                            val limitX = (boardWPx * nextScale) * 0.55f
                            val limitY = (boardHPx * nextScale) * 0.55f
                            manualOffset = Offset(
                                x = (manualOffset.x + pan.x).coerceIn(-limitX, limitX),
                                y = (manualOffset.y + pan.y).coerceIn(-limitY, limitY)
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Virtual 1900dp x 1650dp Elliptical Loop Board
            Box(
                modifier = Modifier
                    .requiredSize(BOARD_VIRTUAL_W.dp, BOARD_VIRTUAL_H.dp)
                    .graphicsLayer(
                        scaleX = displayScale,
                        scaleY = displayScale,
                        translationX = displayOffset.x,
                        translationY = displayOffset.y
                    )
            ) {
                // 1. Background Elliptical Track & Connectors
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = Path()
                    loopPoints.forEachIndexed { idx, pt ->
                        if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                    }
                    path.close()

                    // Soft aura under loop
                    drawPath(
                        path = path,
                        color = EmeraldPrimary.copy(alpha = 0.45f),
                        style = Stroke(width = 36f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Dashed golden road line
                    drawPath(
                        path = path,
                        color = GoldAccent.copy(alpha = 0.85f),
                        style = Stroke(
                            width = 6f,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
                        )
                    )

                    // Subtle inner ellipse sanctuary halo
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1F4C35), Color(0xFF133122), Color.Transparent),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension * 0.24f
                        ),
                        topLeft = Offset(size.width * 0.27f, size.height * 0.27f),
                        size = Size(size.width * 0.46f, size.height * 0.46f)
                    )
                }

                // 2. Center Ellipse Sanctuary: Bank 100M Pioux + 150 Cards + Dice + Banner
                CenterEllipticalSanctuary(
                    bankPioux = bankPioux,
                    cardsRemaining = cardsRemaining,
                    diceResult = diceResult,
                    isRolling = isRolling,
                    currentPlayer = currentPlayer,
                    bannerMessage = bannerMessage,
                    canRoll = canRoll,
                    onDiceClick = onDiceClick,
                    modifier = Modifier.align(Alignment.Center)
                )

                // 3. All 101 Shaped Tiles along the Winding Elliptical Loop
                tiles.forEachIndexed { index, tile ->
                    val pt = loopPoints[index]
                    val tileDpSize = when (tile.shape) {
                        TileShape.STAR, TileShape.OCTAGON -> 64.dp
                        TileShape.EXPLOSION -> 60.dp
                        else -> 54.dp
                    }
                    val tilePx = with(density) { tileDpSize.toPx() }
                    val xDp = with(density) { (pt.x - tilePx / 2f).toDp() }
                    val yDp = with(density) { (pt.y - tilePx / 2f).toDp() }

                    val owner = players.find { it.id == tile.ownerId }
                    val trap = traps.find { it.tileIndex == index }
                    val playersHere = players.filter { !it.isBankrupt && it.position == index }

                    ShapedLoopTile(
                        tile = tile,
                        owner = owner,
                        trap = trap,
                        playersOnTile = playersHere,
                        isCurrentPlayerHere = currentPlayer?.position == index,
                        tileSize = tileDpSize,
                        onClick = { onTileClick(tile) },
                        modifier = Modifier.offset(x = xDp, y = yDp)
                    )
                }
            }

            // Camera HUD Controls (Vue Globale / Suivre + Zoom +/-)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = followPlayer,
                    onClick = {
                        followPlayer = !followPlayer
                        if (!followPlayer) {
                            manualScale = fitScale
                            manualOffset = Offset.Zero
                        } else {
                            manualScale = 0.95f
                        }
                    },
                    label = {
                        Text(
                            text = if (followPlayer) "🎯 Suivi" else "🗺️ Vue 101",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldAccent,
                        selectedLabelColor = InkDark,
                        labelColor = Color.White
                    ),
                    modifier = Modifier.height(30.dp)
                )

                IconButton(
                    onClick = {
                        followPlayer = false
                        manualScale = (displayScale - 0.25f).coerceAtLeast(fitScale * 0.9f)
                        if (manualScale <= fitScale * 1.08f) manualOffset = Offset.Zero
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Dézoomer", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = {
                        if (followPlayer) {
                            manualScale = (manualScale + 0.25f).coerceAtMost(1.75f)
                        } else {
                            manualScale = (displayScale + 0.25f).coerceAtMost(2.0f)
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoomer", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            // Legend Pill bottom-left (Shapes)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
                color = Color.Black.copy(alpha = 0.62f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "⬜Domaine 🔺Défi ⚪Carte 🔷Taxe 💥Piège ⭐Étoile",
                    color = GoldSoft,
                    fontSize = 8.5.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun CenterEllipticalSanctuary(
    bankPioux: Long,
    cardsRemaining: Int,
    diceResult: Pair<Int, Int>,
    isRolling: Boolean,
    currentPlayer: Player?,
    bannerMessage: String?,
    canRoll: Boolean,
    onDiceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(330.dp, 250.dp),
        shape = RoundedCornerShape(36.dp),
        color = ParchmentCream.copy(alpha = 0.95f),
        shadowElevation = 12.dp,
        border = androidx.compose.foundation.BorderStroke(3.dp, GoldAccent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "LES 101 CASES DU DOFUS",
                color = EmeraldPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )

            // Bank Vault Gauge
            Surface(
                color = EmeraldDark,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "🏦 BANQUE CENTRALE (MAX 100M)",
                        color = GoldSoft,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatExactPioux(bankPioux),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (bankPioux.toFloat() / BoardData.INITIAL_BANK_PIOUX.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = GoldAccent,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }

            // Dice + 150 Cards count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color(0xFF1565C0),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🃏 CARTES", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text("$cardsRemaining / 150", color = GoldSoft, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = canRoll && !isRolling) { onDiceClick() }
                        .padding(4.dp)
                        .testTag("board_center_dice")
                ) {
                    DiceFace(value = diceResult.first, isRolling = isRolling, size = 40.dp)
                    DiceFace(value = diceResult.second, isRolling = isRolling, size = 40.dp)
                }
            }

            // Live turn banner
            Text(
                text = bannerMessage ?: (currentPlayer?.let { "Tour de ${it.token.symbol} ${it.name}" } ?: ""),
                color = InkDark,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShapedLoopTile(
    tile: PropertyTile,
    owner: Player?,
    trap: BoardTrap?,
    playersOnTile: List<Player>,
    isCurrentPlayerHere: Boolean,
    tileSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fillColor = when {
        tile.isMortgaged -> Color(0xFFBCAAA4)
        tile.shape == TileShape.STAR -> Color(0xFFFFE082)
        tile.shape == TileShape.EXPLOSION -> Color(0xFFFFCDD2)
        tile.type == TileType.GO -> Color(0xFFA5D6A7)
        tile.type == TileType.PRISON -> Color(0xFFFFCC80)
        tile.groupColor != Color.Gray -> tile.groupColor.copy(alpha = 0.25f)
        else -> ParchmentCream
    }

    val strokeColor = when {
        isCurrentPlayerHere -> GoldAccent
        owner != null -> owner.color
        tile.groupColor != Color.Gray -> tile.groupColor
        else -> BoardBorder
    }

    Box(
        modifier = modifier
            .size(tileSize)
            .clickable(onClick = onClick)
            .testTag("board_tile_${tile.id}"),
        contentAlignment = Alignment.Center
    ) {
        // Custom vector shape canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = buildTileShapePath(tile.shape, size.width, size.height, pad = 2.5f)
            drawPath(path = path, color = fillColor)
            drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(
                    width = if (isCurrentPlayerHere) 5.5f else if (owner != null) 4.5f else 3f,
                    join = StrokeJoin.Round
                )
            )
        }

        // Tile content centered inside shape
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${tile.displayNumber}",
                color = if (tile.shape == TileShape.STAR || tile.shape == TileShape.EXPLOSION) InkDark else strokeColor,
                fontSize = 8.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 9.sp
            )

            val icon = when {
                trap != null -> trap.type.emoji
                tile.type == TileType.GO -> "🏁"
                tile.type == TileType.PRISON -> "🔒"
                tile.type == TileType.GO_TO_PRISON -> "👮"
                tile.type == TileType.TRAP_ZONE -> "💥"
                tile.type == TileType.STAR_BONUS -> "⭐"
                tile.type == TileType.DOFUS_SANCTUARY -> "🥚"
                tile.type == TileType.CARD_EVENT -> "🃏"
                tile.type == TileType.GAGE_TILE -> "🎭"
                tile.type == TileType.DONJON -> "🏰"
                tile.type == TileType.ZAAP -> "⚡"
                tile.type == TileType.TAX -> "💸"
                tile.houses > 0 -> if (tile.houses == 4) "🏰" else "🏠".repeat(tile.houses.coerceAtMost(2))
                else -> ""
            }
            if (icon.isNotEmpty()) {
                Text(text = icon, fontSize = 9.sp, lineHeight = 10.sp)
            }

            Text(
                text = tile.shortName,
                color = InkDark,
                fontSize = 6.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                lineHeight = 7.5.sp
            )
        }

        // Owner badge dot
        if (owner != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(owner.color)
                    .border(1.dp, Color.White, CircleShape)
            )
        }

        // Player tokens sitting on this case
        if (playersOnTile.isNotEmpty()) {
            TileTokensCluster(
                players = playersOnTile,
                modifier = Modifier.align(Alignment.BottomCenter).offset(y = 2.dp)
            )
        }
    }
}

@Composable
fun DiceFace(value: Int, isRolling: Boolean, size: Dp = 32.dp) {
    val rotation by animateFloatAsState(
        targetValue = if (isRolling) 24f else 0f,
        animationSpec = spring(),
        label = "dice_rot"
    )
    Surface(
        modifier = Modifier
            .size(size)
            .rotate(rotation),
        shape = RoundedCornerShape(8.dp),
        color = ParchmentCream,
        shadowElevation = 4.dp,
        border = androidx.compose.foundation.BorderStroke(1.2.dp, GoldAccent)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
            val w = this.size.width
            val h = this.size.height
            val r = w * 0.12f
            val pipColor = if (value == 1) CrimsonAccent else InkDark
            fun pip(nx: Float, ny: Float) {
                drawCircle(color = pipColor, radius = r, center = Offset(w * nx, h * ny))
            }
            when (value) {
                1 -> pip(0.5f, 0.5f)
                2 -> { pip(0.25f, 0.25f); pip(0.75f, 0.75f) }
                3 -> { pip(0.25f, 0.25f); pip(0.5f, 0.5f); pip(0.75f, 0.75f) }
                4 -> { pip(0.25f, 0.25f); pip(0.75f, 0.25f); pip(0.25f, 0.75f); pip(0.75f, 0.75f) }
                5 -> { pip(0.25f, 0.25f); pip(0.75f, 0.25f); pip(0.5f, 0.5f); pip(0.25f, 0.75f); pip(0.75f, 0.75f) }
                6 -> {
                    pip(0.25f, 0.2f); pip(0.75f, 0.2f)
                    pip(0.25f, 0.5f); pip(0.75f, 0.5f)
                    pip(0.25f, 0.8f); pip(0.75f, 0.8f)
                }
            }
        }
    }
}

@Composable
fun TileTokensCluster(players: List<Player>, modifier: Modifier = Modifier) {
    val visible = players.take(3)
    val extra = players.size - visible.size
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.92f))
            .padding(horizontal = 2.dp, vertical = 1.dp),
        horizontalArrangement = Arrangement.spacedBy((-3).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        visible.forEach { p ->
            Box(
                modifier = Modifier
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(p.color)
                    .border(1.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = p.token.symbol, fontSize = 8.sp, lineHeight = 9.sp)
            }
        }
        if (extra > 0) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(InkDark),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "+$extra", color = Color.White, fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
