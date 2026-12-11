package ar.edu.dai.robotmonitor.domain

data class Robot(
    val id: String,
    val name: String,
    val sector: String,
    val battery: Int,
    val status: String,
    val updatedAt: Long
) {
    /** Crítico: estado ERROR o batería estrictamente menor a 20 %. */
    val esCritico: Boolean get() = status == "ERROR" || battery < 20

    fun antiguedadMs(ahora: Long): Long = (ahora - updatedAt).coerceAtLeast(0)
}

enum class Filtro { TODOS, CRITICOS }
