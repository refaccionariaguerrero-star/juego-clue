package com.juegoclue.app.game

import java.util.ArrayDeque

/**
 * Coordenada discreta en la cuadrícula oficial de 24 columnas × 25 filas.
 */
data class GridPos(val col: Int, val row: Int)

/**
 * Definición geométrica y lógica de cada una de las 9 habitaciones sobre el tablero 24×25.
 */
data class BoardRoom(
    val id: String,
    val name: String,
    val labelCol: Float,
    val labelRow: Float,
    val doorCorridorTiles: List<GridPos>,
    val tokenSlots: List<GridPos>,
    val secretPassageToRoomId: String? = null,
    val secretPassageLabel: String? = null
)

/**
 * Resultado del cálculo de movimiento válido (BFS) tras tirar los dados.
 */
data class ReachableTargets(
    val corridorTiles: Set<GridPos>,
    val roomIds: Set<String>,
    val shortestPaths: Map<GridPos, List<GridPos>>
)

/**
 * Mapa calibrado exactamente sobre las losetas de piedra de `tablero_clue.jpg` (1024×1024).
 *
 * Calibración medida en píxeles sobre las líneas de loseta:
 * - X: 88 px .. 933 px  (24 columnas × 35.21 px)
 * - Y: 69.5 px .. 954 px (25 filas × 35.38 px)
 */
object BoardData {
    const val COLS = 24
    const val ROWS = 25

    // Fracciones calibradas del rectángulo exacto de la cuadrícula dentro de tablero_clue.jpg
    const val GRID_LEFT = 0.0859f
    const val GRID_TOP = 0.0679f
    const val GRID_RIGHT = 0.9111f
    const val GRID_BOTTOM = 0.9316f

    // Casillas de inicio oficiales de los 6 sospechosos
    val startPositions: Map<String, GridPos> = mapOf(
        "blanca" to GridPos(9, 0),
        "verduzco" to GridPos(14, 0),
        "marlene" to GridPos(23, 6),
        "mostaza" to GridPos(0, 17),
        "moradillo" to GridPos(23, 19),
        "escarlata" to GridPos(7, 24)
    )

    // 9 Habitaciones con sus puertas exactas, centros de placa y espacios para fichas sin encimarse
    val rooms: List<BoardRoom> = listOf(
        BoardRoom(
            id = "cocina",
            name = "COCINA",
            labelCol = 2.8f,
            labelRow = 3.5f,
            doorCorridorTiles = listOf(GridPos(4, 7)),
            tokenSlots = listOf(GridPos(1, 2), GridPos(3, 2), GridPos(4, 2), GridPos(1, 5), GridPos(3, 5), GridPos(4, 5)),
            secretPassageToRoomId = "estudio",
            secretPassageLabel = "↪ Estudio"
        ),
        BoardRoom(
            id = "salon_baile",
            name = "SALÓN DE BAILE",
            labelCol = 11.8f,
            labelRow = 4.5f,
            doorCorridorTiles = listOf(GridPos(7, 5), GridPos(9, 8), GridPos(14, 8), GridPos(16, 5)),
            tokenSlots = listOf(GridPos(9, 3), GridPos(11, 3), GridPos(14, 3), GridPos(9, 6), GridPos(11, 6), GridPos(14, 6))
        ),
        BoardRoom(
            id = "invernadero",
            name = "INVERNADERO",
            labelCol = 20.8f,
            labelRow = 2.8f,
            doorCorridorTiles = listOf(GridPos(18, 5)),
            tokenSlots = listOf(GridPos(19, 2), GridPos(21, 2), GridPos(22, 2), GridPos(19, 4), GridPos(21, 4), GridPos(22, 4)),
            secretPassageToRoomId = "sala_estar",
            secretPassageLabel = "↪ Sala de Estar"
        ),
        BoardRoom(
            id = "comedor",
            name = "COMEDOR",
            labelCol = 3.6f,
            labelRow = 12.2f,
            doorCorridorTiles = listOf(GridPos(8, 12), GridPos(6, 16)),
            tokenSlots = listOf(GridPos(1, 10), GridPos(3, 10), GridPos(5, 10), GridPos(1, 14), GridPos(3, 14), GridPos(5, 14))
        ),
        BoardRoom(
            id = "salon_billar",
            name = "SALÓN DE BILLAR",
            labelCol = 20.8f,
            labelRow = 10.3f,
            doorCorridorTiles = listOf(GridPos(17, 9), GridPos(22, 13)),
            tokenSlots = listOf(GridPos(19, 9), GridPos(21, 9), GridPos(22, 9), GridPos(19, 11), GridPos(21, 11), GridPos(22, 11))
        ),
        BoardRoom(
            id = "biblioteca",
            name = "BIBLIOTECA",
            labelCol = 20.4f,
            labelRow = 16.0f,
            doorCorridorTiles = listOf(GridPos(20, 13), GridPos(16, 16)),
            tokenSlots = listOf(GridPos(18, 15), GridPos(20, 15), GridPos(22, 15), GridPos(18, 17), GridPos(20, 17), GridPos(22, 17))
        ),
        BoardRoom(
            id = "sala_estar",
            name = "SALA DE ESTAR",
            labelCol = 3.2f,
            labelRow = 21.8f,
            doorCorridorTiles = listOf(GridPos(6, 18)),
            tokenSlots = listOf(GridPos(1, 20), GridPos(3, 20), GridPos(5, 20), GridPos(1, 23), GridPos(3, 23), GridPos(5, 23)),
            secretPassageToRoomId = "invernadero",
            secretPassageLabel = "↪ Invernadero"
        ),
        BoardRoom(
            id = "vestibulo",
            name = "VESTÍBULO",
            labelCol = 11.8f,
            labelRow = 21.3f,
            doorCorridorTiles = listOf(GridPos(11, 17), GridPos(12, 17), GridPos(15, 20)),
            tokenSlots = listOf(GridPos(10, 19), GridPos(12, 19), GridPos(13, 19), GridPos(10, 23), GridPos(12, 23), GridPos(13, 23))
        ),
        BoardRoom(
            id = "estudio",
            name = "ESTUDIO",
            labelCol = 20.5f,
            labelRow = 22.8f,
            doorCorridorTiles = listOf(GridPos(17, 20)),
            tokenSlots = listOf(GridPos(18, 22), GridPos(20, 22), GridPos(22, 22), GridPos(18, 23), GridPos(20, 23), GridPos(22, 23)),
            secretPassageToRoomId = "cocina",
            secretPassageLabel = "↪ Cocina"
        )
    )

    val roomsById: Map<String, BoardRoom> = rooms.associateBy { it.id }

    // Mapa de puertas: casilla de pasillo -> lista de roomId accesibles al dar 1 paso más
    val doorTileToRoomIds: Map<GridPos, List<String>> = buildMap {
        rooms.forEach { room ->
            room.doorCorridorTiles.forEach { doorPos ->
                val current = get(doorPos).orEmpty()
                put(doorPos, current + room.id)
            }
        }
    }

    /**
     * Determina si una casilla (col, row) es un pasillo caminable de piedra en tablero_clue.jpg.
     */
    fun isWalkableCorridor(col: Int, row: Int): Boolean {
        if (col !in 0 until COLS || row !in 0 until ROWS) return false

        // Fila superior: solo salidas de Blanca (9,0) y Verduzco (14,0)
        if (row == 0) return col == 9 || col == 14

        // Fila inferior: solo salida de Escarlata (7,24)
        if (row == 24) return col == 7

        // Bloque central CLUE (escaleras): cols 10..14, rows 10..16
        if (col in 10..14 && row in 10..16) return false

        // Habitaciones (no son pasillos)
        if (col in 0..5 && row in 1..6) return false // Cocina
        if (col in 8..15 && row in 2..7) return false // Salón de Baile
        if (col in 10..13 && row == 1) return false // Saliente superior Salón de Baile
        if (col in 18..23 && row in 1..4) return false // Invernadero
        if (col in 19..23 && row == 5) return false // Parte inferior derecha Invernadero
        if (col in 0..7 && row in 10..15) return false // Comedor
        if (col in 0..4 && row == 9) return false // Parte superior Comedor
        if (col in 18..23 && row in 8..12) return false // Salón de Billar
        if (col in 17..23 && row in 14..18) return false // Biblioteca
        if (col in 0..6 && row in 19..24) return false // Sala de Estar
        if (col in 9..14 && row in 18..24) return false // Vestíbulo
        if (col in 17..23 && row in 21..24) return false // Estudio

        // Muescas exteriores del jardín en bordes izquierdo/derecho/superior/inferior
        if (col == 0 && (row == 7 || row == 8 || row == 16 || row == 18)) return false
        if (col == 23 && (row == 5 || row == 7 || row == 13 || row == 20)) return false
        if (row == 1 && (col == 6 || col == 17)) return false
        if (row == 23 && (col == 8 || col == 15 || col == 16)) return false

        return true
    }

    /**
     * Calcula con BFS todas las casillas de pasillo y habitaciones alcanzables
     * con exactamente hasta [steps] pasos, evitando casillas ocupadas por otros jugadores.
     */
    fun computeReachable(
        startPos: GridPos?,
        currentRoomId: String?,
        steps: Int,
        occupiedCorridorTiles: Set<GridPos>
    ): ReachableTargets {
        val corridorResults = mutableSetOf<GridPos>()
        val roomResults = mutableSetOf<String>()
        val paths = mutableMapOf<GridPos, List<GridPos>>()

        // Cola BFS: par (posición, distancia usada)
        val queue = ArrayDeque<Pair<GridPos, Int>>()
        val visited = mutableSetOf<GridPos>()

        if (currentRoomId != null) {
            // Al salir de una habitación, cada puerta cuenta como el primer paso (distancia = 1)
            val room = roomsById[currentRoomId]
            room?.doorCorridorTiles?.forEach { doorTile ->
                if (isWalkableCorridor(doorTile.col, doorTile.row) && doorTile !in occupiedCorridorTiles) {
                    visited.add(doorTile)
                    queue.add(doorTile to 1)
                    paths[doorTile] = listOf(doorTile)
                    if (steps >= 1) corridorResults.add(doorTile)
                }
            }
        } else if (startPos != null) {
            visited.add(startPos)
            queue.add(startPos to 0)
            paths[startPos] = listOf(startPos)
        }

        val directions = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

        while (queue.isNotEmpty()) {
            val (current, dist) = queue.removeFirst()

            // Si estamos en una puerta y aún nos queda al menos 1 paso, podemos entrar a esa sala
            if (dist < steps) {
                doorTileToRoomIds[current]?.forEach { targetRoomId ->
                    if (targetRoomId != currentRoomId) {
                        roomResults.add(targetRoomId)
                    }
                }
            }

            if (dist >= steps) continue

            val currentPath = paths[current].orEmpty()
            for ((dc, dr) in directions) {
                val next = GridPos(current.col + dc, current.row + dr)
                if (next !in visited && isWalkableCorridor(next.col, next.row) && next !in occupiedCorridorTiles) {
                    visited.add(next)
                    val nextDist = dist + 1
                    queue.add(next to nextDist)
                    paths[next] = currentPath + next
                    corridorResults.add(next)
                }
            }
        }

        return ReachableTargets(
            corridorTiles = corridorResults,
            roomIds = roomResults,
            shortestPaths = paths
        )
    }

    /**
     * Convierte una coordenada (col, row) al punto normalizado (0f..1f) del centro de esa loseta.
     */
    fun tileCenterNormalized(col: Float, row: Float): Pair<Float, Float> {
        val cellW = (GRID_RIGHT - GRID_LEFT) / COLS.toFloat()
        val cellH = (GRID_BOTTOM - GRID_TOP) / ROWS.toFloat()
        val x = GRID_LEFT + (col + 0.5f) * cellW
        val y = GRID_TOP + (row + 0.5f) * cellH
        return x to y
    }
}

