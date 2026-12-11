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
    val esCritico: Boolean get() = status == "ERROR" || battery < ReglasOperacion.BATERIA_MINIMA

    fun antiguedadMs(ahora: Long): Long = (ahora - updatedAt).coerceAtLeast(0)
}

enum class Filtro { TODOS, CRITICOS }

/** Reglas de negocio puras: las usa la UI (para mostrar el motivo) y el ViewModel (al procesar la acción). */
object ReglasOperacion {
    const val BATERIA_MINIMA = 20
    const val ANTIGUEDAD_MAXIMA_MS = 30_000L

    /** Devuelve null si se puede solicitar; si no, el motivo legible. */
    fun motivoBloqueo(robot: Robot, ahora: Long, solicitudEnCurso: Boolean): String? {
        val motivos = buildList {
            if (solicitudEnCurso) add("ya hay una solicitud en curso")
            if (robot.status != "IDLE") add("estado ${robot.status} (se requiere IDLE)")
            if (robot.battery < BATERIA_MINIMA) add("batería ${robot.battery}% (< $BATERIA_MINIMA%)")
            val edad = robot.antiguedadMs(ahora)
            if (edad > ANTIGUEDAD_MAXIMA_MS) add("telemetría de ${edad / 1000}s (> ${ANTIGUEDAD_MAXIMA_MS / 1000}s)")
        }
        return if (motivos.isEmpty()) null else motivos.joinToString("; ")
    }
}

/** Resultado de una solicitud operativa. La aceptación NO demuestra ejecución física. */
sealed interface EstadoSolicitud {
    data object EnCurso : EstadoSolicitud
    data class Aceptada(val detalle: String) : EstadoSolicitud
    data class Rechazada(val detalle: String) : EstadoSolicitud
    data class Desconocida(val detalle: String) : EstadoSolicitud
}
