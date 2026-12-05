package com.juegoclue.app.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.juegoclue.app.R

/**
 * Representa uno de los 6 sospechosos clásicos de Clue (nombres en español latino).
 */
data class SuspectCard(
    val id: String,
    val shortName: String,
    val fullName: String,
    val color: Color,
    val startsFirst: Boolean = false,
    @DrawableRes val portraitRes: Int
)

/**
 * Representa una de las 6 armas clásicas de Clue.
 */
data class WeaponCard(
    val id: String,
    val name: String,
    @DrawableRes val imageRes: Int?
)

/**
 * Representa una de las 9 habitaciones oficiales de la mansión.
 */
data class RoomCard(
    val id: String,
    val name: String,
    val secretPassageToId: String? = null,
    val secretPassageLabel: String? = null,
    @DrawableRes val imageRes: Int
)

/**
 * Catálogo oficial completo de las 21 cartas clásicas de Juego Clue.
 */
object ClueCatalog {

    val suspects: List<SuspectCard> = listOf(
        SuspectCard(
            id = "escarlata",
            shortName = "Escarlata",
            fullName = "Srta. Escarlata",
            color = Color(0xFFDC2626),
            startsFirst = true,
            portraitRes = R.drawable.retrato_escarlata
        ),
        SuspectCard(
            id = "mostaza",
            shortName = "Mostaza",
            fullName = "Coronel Mostaza",
            color = Color(0xFFD97706),
            portraitRes = R.drawable.retrato_mostaza
        ),
        SuspectCard(
            id = "blanca",
            shortName = "Blanca",
            fullName = "Sra. Blanca",
            color = Color(0xFFE5E7EB),
            portraitRes = R.drawable.retrato_blanca
        ),
        SuspectCard(
            id = "verduzco",
            shortName = "Verduzco",
            fullName = "Sr. Verduzco",
            color = Color(0xFF16A34A),
            portraitRes = R.drawable.retrato_verduzco
        ),
        SuspectCard(
            id = "marlene",
            shortName = "Marlene",
            fullName = "Sra. Marlene",
            color = Color(0xFF2563EB),
            portraitRes = R.drawable.retrato_marlene
        ),
        SuspectCard(
            id = "moradillo",
            shortName = "Moradillo",
            fullName = "Profesor Moradillo",
            color = Color(0xFF9333EA),
            portraitRes = R.drawable.retrato_moradillo
        )
    )

    val weapons: List<WeaponCard> = listOf(
        WeaponCard(id = "candelabro", name = "Candelabro", imageRes = R.drawable.arma_candelabro),
        WeaponCard(id = "daga", name = "Daga", imageRes = R.drawable.arma_daga),
        WeaponCard(id = "tubo", name = "Tubo de plomo", imageRes = R.drawable.arma_tubo),
        WeaponCard(id = "revolver", name = "Revólver", imageRes = R.drawable.arma_revolver),
        WeaponCard(id = "cuerda", name = "Cuerda", imageRes = R.drawable.arma_cuerda),
        WeaponCard(id = "llave", name = "Llave inglesa", imageRes = R.drawable.arma_llave)
    )

    val rooms: List<RoomCard> = listOf(
        RoomCard(id = "cocina", name = "Cocina", secretPassageToId = "estudio", secretPassageLabel = "Pasadizo ↔ Estudio", imageRes = R.drawable.hab_cocina),
        RoomCard(id = "salon_baile", name = "Salón de Baile", imageRes = R.drawable.hab_salon_baile),
        RoomCard(id = "invernadero", name = "Invernadero", secretPassageToId = "sala_estar", secretPassageLabel = "Pasadizo ↔ Sala de Estar", imageRes = R.drawable.hab_invernadero),
        RoomCard(id = "comedor", name = "Comedor", imageRes = R.drawable.hab_comedor),
        RoomCard(id = "salon_billar", name = "Salón de Billar", imageRes = R.drawable.hab_salon_billar),
        RoomCard(id = "biblioteca", name = "Biblioteca", imageRes = R.drawable.hab_biblioteca),
        RoomCard(id = "sala_estar", name = "Sala de Estar", secretPassageToId = "invernadero", secretPassageLabel = "Pasadizo ↔ Invernadero", imageRes = R.drawable.hab_sala_estar),
        RoomCard(id = "vestibulo", name = "Vestíbulo", imageRes = R.drawable.hab_vestibulo),
        RoomCard(id = "estudio", name = "Estudio", secretPassageToId = "cocina", secretPassageLabel = "Pasadizo ↔ Cocina", imageRes = R.drawable.hab_estudio)
    )
}

