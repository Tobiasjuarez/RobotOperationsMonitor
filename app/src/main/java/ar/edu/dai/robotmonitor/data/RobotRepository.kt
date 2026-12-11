package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.remote.RobotApi
import ar.edu.dai.robotmonitor.remote.RobotDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.HttpException
import java.io.IOException

sealed interface ResultadoConsulta {
    data class Exito(val cantidad: Int) : ResultadoConsulta
    data class Fallo(val mensaje: String) : ResultadoConsulta
}

/** Única puerta a la flota: la UI ya no conoce Retrofit. (Pedido 2 reemplaza la caché en memoria por Room.) */
class RobotRepository(private val api: RobotApi) {
    private val cache = MutableStateFlow<List<Robot>>(emptyList())
    val robots: Flow<List<Robot>> = cache.asStateFlow()

    suspend fun actualizar(): ResultadoConsulta = try {
        val lista = api.obtenerRobots()
        cache.value = lista.map { it.toDomain() }
        ResultadoConsulta.Exito(lista.size)
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        ResultadoConsulta.Fallo("Error HTTP ${e.code()}")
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

private fun RobotDto.toDomain() = Robot(id, name, sector, battery, status, updatedAt)
