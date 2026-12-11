package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.local.RobotDao
import ar.edu.dai.robotmonitor.local.RobotEntity
import ar.edu.dai.robotmonitor.remote.RobotApi
import ar.edu.dai.robotmonitor.remote.RobotDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import retrofit2.HttpException
import java.io.IOException

/** Lo que hay en Room: robots + instante de la última consulta exitosa (null = nunca). */
data class FlotaLocal(val robots: List<Robot>, val ultimaSincronizacion: Long?)

sealed interface ResultadoConsulta {
    data class Exito(val cantidad: Int) : ResultadoConsulta
    data class Fallo(val mensaje: String) : ResultadoConsulta
}

/**
 * Única puerta a la flota. Room es la fuente de verdad observable;
 * la red solo escribe en Room cuando la respuesta es válida.
 */
class RobotRepository(
    private val dao: RobotDao,
    private val api: RobotApi,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    val flota: Flow<FlotaLocal> =
        combine(dao.observarTodos(), dao.observarSync()) { robots, sync ->
            FlotaLocal(robots.map { it.toDomain() }, sync?.lastSuccessAt)
        }

    suspend fun actualizar(): ResultadoConsulta = try {
        val robots = api.obtenerRobots()
        // Lista vacía válida (200) = flota vacía: también se reemplaza.
        dao.reemplazarFlota(robots.map { it.toEntity() }, now())
        ResultadoConsulta.Exito(robots.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        ResultadoConsulta.Fallo("Error HTTP ${e.code()}")   // Room no se toca
    } catch (e: IOException) {
        ResultadoConsulta.Fallo("Sin comunicación: ${e.message ?: "timeout"}")
    } catch (e: Exception) {
        ResultadoConsulta.Fallo("Respuesta inválida: ${e.message}")
    }

    suspend fun solicitarOperacion(id: String): String = try {
        val reply = api.solicitarOperacion(id)
        if (reply.accepted) "Aceptada: ${reply.detail}" else "Rechazada: ${reply.detail}"
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "Sin respuesta: ${e.message}"
    }
}

private fun RobotEntity.toDomain() = Robot(id, name, sector, battery, status, updatedAt)
private fun RobotDto.toEntity() = RobotEntity(id, name, sector, battery, status, updatedAt)
