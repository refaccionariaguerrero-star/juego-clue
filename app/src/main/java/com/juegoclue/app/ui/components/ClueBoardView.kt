package com.juegoclue.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.juegoclue.app.R
import com.juegoclue.app.game.BoardData
import com.juegoclue.app.game.ClueGameState
import com.juegoclue.app.game.GridPos
import com.juegoclue.app.game.PlayerState
import com.juegoclue.app.model.ClueCatalog
import com.juegoclue.app.ui.theme.LocalClueColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Tablero interactivo calibrado 24×25 de Juego Clue sobre `tablero_clue.jpg`.
 *
 * Incluye:
 * - Zoom con pellizco (pinch-to-zoom) centrado en el gesto.
 * - Doble tap inteligente con animación spring para acercar y alejar.
 * - Arrastre fluido con inercia (fling + exponentialDecay) y límites suaves.
 * - Fichas Opción C (medallón 3D con silueta de peón + etiqueta de nombre al hacer zoom ≥ 1.35x).
 * - Placas elegantes en español para las 9 habitaciones y el centro CLUE.
 * - Botón flotante "Centrar" en la ficha del jugador actual.
 */
@Composable
fun ClueBoardView(
    state: ClueGameState,
    smartCameraEnabled: Boolean,
    onCorridorTileClick: (GridPos) -> Unit,
    onRoomClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clueColors = LocalClueColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val scaleAnim = remember { Animatable(1f) }
    val offsetAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    var inspectedPlayer by remember { mutableStateOf<PlayerState?>(null) }

    // Animación pulsante para casillas alcanzables y aro de turno activo
    val infiniteTransition = rememberInfiniteTransition(label = "boardPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    // Ocultar globito de perfil de ficha tras unos segundos
    LaunchedEffect(inspectedPlayer) {
        if (inspectedPlayer != null) {
            delay(2600)
            inspectedPlayer = null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(clueColors.cardCornerRadius))
            .border(1.5.dp, clueColors.cardBorder, RoundedCornerShape(clueColors.cardCornerRadius))
            .background(Color(0xFF0E0B0A))
            .clipToBounds()
    ) {
        val boardPx = with(density) { maxWidth.toPx() }
        val minScale = 1f
        val maxScale = 2.9f

        fun clampOffset(offset: Offset, scale: Float): Offset {
            val maxPan = ((boardPx * scale) - boardPx).coerceAtLeast(0f) / 2f
            return Offset(
                x = offset.x.coerceIn(-maxPan, maxPan),
                y = offset.y.coerceIn(-maxPan, maxPan)
            )
        }

        fun focusOnNormalizedPoint(nx: Float, ny: Float, targetScale: Float) {
            scope.launch {
                val s = targetScale.coerceIn(minScale, maxScale)
                val targetX = (0.5f - nx) * boardPx * s
                val targetY = (0.5f - ny) * boardPx * s
                val clamped = clampOffset(Offset(targetX, targetY), s)
                launch {
                    scaleAnim.animateTo(
                        s,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
                launch {
                    offsetAnim.animateTo(
                        clamped,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                    )
                }
            }
        }

        // Cámara inteligente cuando cambia una habitación clave
        LaunchedEffect(state.cameraFocusRoomId, smartCameraEnabled) {
            val roomId = state.cameraFocusRoomId
            if (smartCameraEnabled && roomId != null && scaleAnim.value > 1.15f) {
                val room = BoardData.roomsById[roomId]
                if (room != null) {
                    val (nx, ny) = BoardData.tileCenterNormalized(room.labelCol, room.labelRow)
                    focusOnNormalizedPoint(nx, ny, scaleAnim.value)
                }
            }
        }

        // Calcular posiciones de todas las fichas (evitando superposición dentro de habitaciones)
        val tokenPositions = remember(state.players) {
            val roomOccupancy = mutableMapOf<String, Int>()
            state.players.map { player ->
                val gridPos = if (player.roomId != null) {
                    val room = BoardData.roomsById[player.roomId]
                    val slotIdx = roomOccupancy.getOrDefault(player.roomId, 0)
                    roomOccupancy[player.roomId] = slotIdx + 1
                    room?.tokenSlots?.getOrNull(slotIdx % room.tokenSlots.size) ?: GridPos(11, 12)
                } else {
                    player.corridorPos ?: BoardData.startPositions[player.suspectId] ?: GridPos(7, 24)
                }
                val (nx, ny) = BoardData.tileCenterNormalized(gridPos.col.toFloat(), gridPos.row.toFloat())
                player to Offset(nx, ny)
            }
        }

        // Procesador de toque simple en coordenadas de tablero (0..1)
        fun handleBoardTap(tapScreenOffset: Offset) {
            val s = scaleAnim.value
            val off = offsetAnim.value
            val contentX = (tapScreenOffset.x - boardPx / 2f - off.x) / s + boardPx / 2f
            val contentY = (tapScreenOffset.y - boardPx / 2f - off.y) / s + boardPx / 2f
            val nx = contentX / boardPx
            val ny = contentY / boardPx

            // 1. Verificar si tocó una casilla de pasillo alcanzable
            val cellW = (BoardData.GRID_RIGHT - BoardData.GRID_LEFT) / BoardData.COLS
            val cellH = (BoardData.GRID_BOTTOM - BoardData.GRID_TOP) / BoardData.ROWS
            val col = ((nx - BoardData.GRID_LEFT) / cellW).toInt()
            val row = ((ny - BoardData.GRID_TOP) / cellH).toInt()
            val tappedGrid = GridPos(col, row)

            if (tappedGrid in state.reachable.corridorTiles) {
                onCorridorTileClick(tappedGrid)
                return
            }

            // 2. Verificar si tocó una puerta o el área de una habitación alcanzable
            val doorRooms = BoardData.doorTileToRoomIds[tappedGrid].orEmpty()
            val reachableDoorRoom = doorRooms.firstOrNull { it in state.reachable.roomIds }
            if (reachableDoorRoom != null) {
                onRoomClick(reachableDoorRoom)
                return
            }

            // Verificar cercanía al centro de alguna habitación alcanzable
            val tappedRoom = BoardData.rooms.firstOrNull { room ->
                if (room.id !in state.reachable.roomIds) return@firstOrNull false
                val (rx, ry) = BoardData.tileCenterNormalized(room.labelCol, room.labelRow)
                hypot(nx - rx, ny - ry) < 0.11f
            }
            if (tappedRoom != null) {
                onRoomClick(tappedRoom.id)
                return
            }

            // 3. Si no era destino de movimiento, revisar si tocó una ficha para mostrar perfil rápido
            val tappedToken = tokenPositions.minByOrNull { (_, pos) ->
                hypot(nx - pos.x, ny - pos.y)
            }
            if (tappedToken != null && hypot(nx - tappedToken.second.x, ny - tappedToken.second.y) < 0.045f) {
                inspectedPlayer = tappedToken.first
            } else {
                inspectedPlayer = null
            }
        }

        // Gestos combinados: Pellizco + Doble Tap + Arrastre con Inercia + Tap simple
        var lastTapTimeMs by remember { mutableStateOf(0L) }
        var lastTapPos by remember { mutableStateOf(Offset.Zero) }

        val gestureModifier = Modifier.pointerInput(state.reachable, tokenPositions, boardPx) {
            awaitEachGesture {
                val firstDown = awaitFirstDown(requireUnconsumed = false)
                scope.launch {
                    scaleAnim.stop()
                    offsetAnim.stop()
                }

                val velocityTracker = VelocityTracker()
                var totalDragDistance = 0f
                var hadMultiTouch = false
                var lastSinglePos = firstDown.position
                val downTime = System.currentTimeMillis()

                do {
                    val event = awaitPointerEvent()
                    val pressedChanges = event.changes.filter { it.pressed }

                    if (pressedChanges.size >= 2) {
                        hadMultiTouch = true
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)

                        val oldScale = scaleAnim.value
                        val newScale = (oldScale * zoomChange).coerceIn(minScale, maxScale)
                        val scaleRatio = newScale / oldScale

                        // Mantener el punto pellizcado bajo los dedos
                        val center = Offset(boardPx / 2f, boardPx / 2f)
                        val currentOffset = offsetAnim.value
                        val adjustedOffset = (currentOffset - (centroid - center)) * scaleRatio + (centroid - center) + panChange
                        val clamped = clampOffset(adjustedOffset, newScale)

                        scope.launch {
                            scaleAnim.snapTo(newScale)
                            offsetAnim.snapTo(clamped)
                        }
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    } else if (pressedChanges.size == 1) {
                        val change = pressedChanges.first()
                        val pan = change.position - change.previousPosition
                        lastSinglePos = change.position
                        totalDragDistance += pan.getDistance()

                        if (totalDragDistance > 8f && scaleAnim.value > 1.01f) {
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val clamped = clampOffset(offsetAnim.value + pan, scaleAnim.value)
                            scope.launch { offsetAnim.snapTo(clamped) }
                            change.consume()
                        }
                    }
                } while (event.changes.any { it.pressed })

                // Al soltar: distinguir tap / doble tap / fling inercial
                val upTime = System.currentTimeMillis()
                if (!hadMultiTouch && totalDragDistance <= 14f && (upTime - downTime) < 320L) {
                    val isDoubleTap = (upTime - lastTapTimeMs) < 300L &&
                        (lastSinglePos - lastTapPos).getDistance() < 65f

                    if (isDoubleTap) {
                        lastTapTimeMs = 0L
                        if (scaleAnim.value > 1.25f) {
                            focusOnNormalizedPoint(0.5f, 0.5f, 1f)
                        } else {
                            val s = scaleAnim.value
                            val off = offsetAnim.value
                            val nx = ((lastSinglePos.x - boardPx / 2f - off.x) / s + boardPx / 2f) / boardPx
                            val ny = ((lastSinglePos.y - boardPx / 2f - off.y) / s + boardPx / 2f) / boardPx
                            focusOnNormalizedPoint(nx, ny, 2.15f)
                        }
                    } else {
                        lastTapTimeMs = upTime
                        lastTapPos = lastSinglePos
                        handleBoardTap(lastSinglePos)
                    }
                } else if (!hadMultiTouch && scaleAnim.value > 1.01f) {
                    // Inercia fluida (fling)
                    val velocity = velocityTracker.calculateVelocity()
                    val vOffset = Offset(velocity.x, velocity.y)
                    if (abs(vOffset.x) > 80f || abs(vOffset.y) > 80f) {
                        scope.launch {
                            val decay = exponentialDecay<Offset>(frictionMultiplier = 2.4f)
                            val s = scaleAnim.value
                            val maxPan = ((boardPx * s) - boardPx).coerceAtLeast(0f) / 2f
                            offsetAnim.updateBounds(
                                lowerBound = Offset(-maxPan, -maxPan),
                                upperBound = Offset(maxPan, maxPan)
                            )
                            offsetAnim.animateDecay(vOffset, decay)
                            offsetAnim.updateBounds(null, null)
                        }
                    }
                }
            }
        }

        // Capa transformada del tablero (imagen + resaltados + placas + fichas)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(gestureModifier)
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = offsetAnim.value.x
                    translationY = offsetAnim.value.y
                }
        ) {
            // 1. Arte realista del tablero
            Image(
                painter = painterResource(id = R.drawable.tablero_clue),
                contentDescription = "Tablero de la mansión",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // 2. Viñeta cinematográfica sutil + casillas alcanzables + puertas iluminadas
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Viñeta atmosférica en los bordes
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color(0x55080504)),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width * 0.72f
                    )
                )

                val gridW = (BoardData.GRID_RIGHT - BoardData.GRID_LEFT) * size.width
                val gridH = (BoardData.GRID_BOTTOM - BoardData.GRID_TOP) * size.height
                val cellW = gridW / BoardData.COLS
                val cellH = gridH / BoardData.ROWS
                val leftPx = BoardData.GRID_LEFT * size.width
                val topPx = BoardData.GRID_TOP * size.height

                // Resaltar casillas de pasillo alcanzables
                val highlightColor = if (clueColors.isClassic) Color(0xFFF5D061) else Color(0xFF38BDF8)
                state.reachable.corridorTiles.forEach { pos ->
                    val x = leftPx + pos.col * cellW
                    val y = topPx + pos.row * cellH
                    drawRoundRect(
                        color = highlightColor.copy(alpha = pulseAlpha * 0.55f),
                        topLeft = Offset(x + 1.5f, y + 1.5f),
                        size = Size(cellW - 3f, cellH - 3f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = highlightColor.copy(alpha = 0.92f),
                        topLeft = Offset(x + 1.5f, y + 1.5f),
                        size = Size(cellW - 3f, cellH - 3f),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = 1.6f)
                    )
                }

                // Resaltar puertas de habitaciones alcanzables
                state.reachable.roomIds.forEach { roomId ->
                    val room = BoardData.roomsById[roomId] ?: return@forEach
                    room.doorCorridorTiles.forEach { doorPos ->
                        val x = leftPx + doorPos.col * cellW
                        val y = topPx + doorPos.row * cellH
                        drawCircle(
                            color = Color(0xFF22C55E).copy(alpha = pulseAlpha),
                            radius = cellW * 0.52f,
                            center = Offset(x + cellW / 2f, y + cellH / 2f)
                        )
                    }
                }
            }

            // 3. Placa central CLUE / SOBRE SECRETO
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (boardPx * 0.50f).roundToInt(),
                            y = (boardPx * 0.48f).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        translationX = -size.width / 2f
                        translationY = -size.height / 2f
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xEB140B09),
                    border = BorderStroke(1.2.dp, Color(0xFFD4AF37))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "CLUE",
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp,
                            letterSpacing = 1.5.sp,
                            color = Color(0xFFF5D061)
                        )
                        Text(
                            text = "SOBRE SECRETO",
                            fontSize = 5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFE7D9BE)
                        )
                    }
                }
            }

            // 4. Placas en español de las 9 habitaciones (iluminadas en verde si son alcanzables)
            BoardData.rooms.forEach { room ->
                val (nx, ny) = BoardData.tileCenterNormalized(room.labelCol, room.labelRow)
                val isReachableRoom = room.id in state.reachable.roomIds
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (boardPx * nx).roundToInt(),
                                y = (boardPx * ny).roundToInt()
                            )
                        }
                        .graphicsLayer {
                            translationX = -size.width / 2f
                            translationY = -size.height / 2f
                        }
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isReachableRoom) Color(0xEB14532D) else Color(0xE6140B09),
                        border = BorderStroke(
                            width = if (isReachableRoom) 1.5.dp else 1.dp,
                            color = if (isReachableRoom) Color(0xFF4ADE80) else Color(0xFFD4AF37)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = room.name,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 6.2.sp,
                                color = Color(0xFFFBF0D9),
                                maxLines = 1
                            )
                            if (room.secretPassageLabel != null) {
                                Text(
                                    text = room.secretPassageLabel,
                                    fontSize = 4.8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFF5D061),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 5. Fichas de los jugadores (Opción C: Silueta clásica + etiqueta al hacer zoom >= 1.35x)
            val showTokenNames = scaleAnim.value >= 1.35f
            tokenPositions.forEach { (player, normOffset) ->
                val suspect = ClueCatalog.suspects.firstOrNull { it.id == player.suspectId }
                val tokenColor = suspect?.color ?: Color.Red
                val isTurn = player.index == state.currentPlayerIndex
                val isWhiteToken = player.suspectId == "blanca"

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (boardPx * normOffset.x).roundToInt(),
                                y = (boardPx * normOffset.y).roundToInt()
                            )
                        }
                        .graphicsLayer {
                            translationX = -size.width / 2f
                            translationY = -size.height / 2f
                        },
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.size(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                // Aro pulsante para el jugador en turno
                                if (isTurn) {
                                    drawCircle(
                                        color = Color(0xFFFDE047).copy(alpha = pulseAlpha),
                                        radius = size.minDimension * 0.72f,
                                        style = Stroke(width = 2.2f)
                                    )
                                }
                                // Medallón 3D del personaje
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.35f),
                                            tokenColor,
                                            Color.Black.copy(alpha = 0.45f)
                                        ),
                                        center = Offset(size.width * 0.35f, size.height * 0.3f),
                                        radius = size.minDimension * 0.65f
                                    ),
                                    radius = size.minDimension * 0.48f
                                )
                                drawCircle(
                                    color = Color(0xFFE5C158),
                                    radius = size.minDimension * 0.48f,
                                    style = Stroke(width = 1.6f)
                                )
                                // Silueta clásica de peón
                                val iconColor = if (isWhiteToken) Color(0xFF1F2937) else Color(0xFFFFFDF7)
                                drawCircle(
                                    color = iconColor,
                                    radius = size.minDimension * 0.13f,
                                    center = Offset(size.width * 0.5f, size.height * 0.34f)
                                )
                                val bodyPath = Path().apply {
                                    moveTo(size.width * 0.39f, size.height * 0.49f)
                                    lineTo(size.width * 0.61f, size.height * 0.49f)
                                    lineTo(size.width * 0.68f, size.height * 0.74f)
                                    lineTo(size.width * 0.32f, size.height * 0.74f)
                                    close()
                                }
                                drawPath(path = bodyPath, color = iconColor)
                            }
                        }

                        // Etiqueta pequeña con el nombre real (visible al acercar >= 135%)
                        AnimatedVisibility(
                            visible = showTokenNames,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(150))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = Color(0xEB140B09),
                                border = BorderStroke(0.6.dp, Color(0xFFD4AF37)),
                                modifier = Modifier.padding(top = 1.dp)
                            ) {
                                Text(
                                    text = suspect?.shortName ?: player.name,
                                    fontSize = 4.6.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFF8E7),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Globito flotante al tocar una ficha (muestra retrato realista + nombre)
        AnimatedVisibility(
            visible = inspectedPlayer != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
        ) {
            val p = inspectedPlayer
            val s = p?.let { ClueCatalog.suspects.firstOrNull { c -> c.id == it.suspectId } }
            if (p != null && s != null) {
                OutlinedCard(
                    shape = RoundedCornerShape(999.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color(0xEE1A1110)),
                    border = BorderStroke(1.dp, s.color)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = s.portraitRes),
                            contentDescription = s.fullName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, s.color, CircleShape)
                        )
                        Text(
                            text = "${s.fullName} · ${p.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFDF3E1),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Botón flotante "Centrar en mi ficha"
        OutlinedCard(
            onClick = {
                val activeToken = tokenPositions.firstOrNull { it.first.index == state.currentPlayerIndex }
                if (scaleAnim.value > 1.25f) {
                    focusOnNormalizedPoint(0.5f, 0.5f, 1f)
                } else if (activeToken != null) {
                    focusOnNormalizedPoint(activeToken.second.x, activeToken.second.y, 1.9f)
                }
            },
            shape = RoundedCornerShape(999.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = Color(0xDD140B09)),
            border = BorderStroke(1.dp, Color(0xFFD4AF37)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = "Centrar en ficha",
                    tint = Color(0xFFF5D061),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (scaleAnim.value > 1.25f) "Ver todo" else "Centrar",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFFDF3E1)
                )
            }
        }
    }
}

