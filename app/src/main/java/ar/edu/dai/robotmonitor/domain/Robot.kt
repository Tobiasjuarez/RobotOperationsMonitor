package ar.edu.dai.robotmonitor.domain

data class Robot(
    val id: String,
    val name: String,
    val sector: String,
    val battery: Int,
    val status: String,
    val updatedAt: Long
) {
    fun antiguedadMs(ahora: Long): Long = (ahora - updatedAt).coerceAtLeast(0)
}
