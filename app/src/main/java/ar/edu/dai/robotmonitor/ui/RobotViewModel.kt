package ar.edu.dai.robotmonitor.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ar.edu.dai.robotmonitor.RobotMonitorApp
import ar.edu.dai.robotmonitor.data.FlotaLocal
import ar.edu.dai.robotmonitor.data.OperatorRepository
import ar.edu.dai.robotmonitor.data.ResultadoConsulta
import ar.edu.dai.robotmonitor.data.RobotRepository
import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.Filtro
import ar.edu.dai.robotmonitor.domain.ReglasOperacion
import ar.edu.dai.robotmonitor.domain.Robot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EstadoFlota { CARGA_INICIAL, FLOTA_VACIA, ERROR_SIN_DATOS, ERROR_CON_DATOS, CON_DATOS }

data class RobotItemUi(
    val robot: Robot,
    val antiguedadSeg: Long,
    val motivoBloqueo: String?,          // null = se puede solicitar
    val solicitud: EstadoSolicitud?
)

data class RobotUiState(
    val estado: EstadoFlota = EstadoFlota.CARGA_INICIAL,
    val actualizando: Boolean = false,
    val error: String? = null,
    val ultimaSincronizacion: Long? = null,
    val totalRobots: Int = 0,
    val robots: List<RobotItemUi> = emptyList(),
    val filtro: Filtro = Filtro.TODOS,
    val busqueda: String = "",
    val aviso: String? = null,
    val operadorCargando: Boolean = false,
    val operadorMensaje: String = "Sin consulta"
)

private data class Consulta(val actualizando: Boolean = false, val error: String? = null)
private data class Operador(val cargando: Boolean = false, val mensaje: String = "Sin consulta")

class RobotViewModel(
    private val savedState: SavedStateHandle,
    private val repo: RobotRepository,
    private val operatorRepo: OperatorRepository,
    private val now: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    // Filtro y búsqueda sobreviven a rotación (y a muerte del proceso) vía SavedStateHandle.
    private val filtro = savedState.getStateFlow(KEY_FILTRO, Filtro.TODOS.name)
    private val busqueda = savedState.getStateFlow(KEY_BUSQUEDA, "")

    private val consulta = MutableStateFlow(Consulta())
    private val solicitudes = MutableStateFlow<Map<String, EstadoSolicitud>>(emptyMap())
    private val aviso = MutableStateFlow<String?>(null)
    private val operador = MutableStateFlow(Operador())

    // Última foto de Room, siempre activa: la validación de acciones no depende de que la UI observe.
    private val flota: StateFlow<FlotaLocal?> =
        repo.flota.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Reloj de 1 s: la antigüedad de telemetría avanza aunque no haya nuevas consultas.
    private val reloj = flow { while (true) { emit(now()); delay(1_000) } }

    private var refreshJob: Job? = null
    private var operadorJob: Job? = null

    val uiState: StateFlow<RobotUiState> = combine(
        combine(flota, filtro, busqueda) { a, b, c -> Triple(a, b, c) },
        consulta, solicitudes, reloj,
        combine(aviso, operador) { a, b -> Pair(a, b) }
    ) { (local, filtroTxt, texto), c, sol, ahora, (av, op) ->
        val f = Filtro.valueOf(filtroTxt)
        val todos = local?.robots.orEmpty()
        val visibles = todos
            .filter { f == Filtro.TODOS || it.esCritico }
            .filter { texto.isBlank() || it.name.contains(texto, true) || it.id.contains(texto, true) }
            .map { r ->
                val s = sol[r.id]
                RobotItemUi(r, r.antiguedadMs(ahora) / 1000,
                    ReglasOperacion.motivoBloqueo(r, ahora, s is EstadoSolicitud.EnCurso), s)
            }
        RobotUiState(
            estado = estadoFlota(local, c),
            actualizando = c.actualizando,
            error = c.error,
            ultimaSincronizacion = local?.ultimaSincronizacion,
            totalRobots = todos.size,
            robots = visibles,
            filtro = f,
            busqueda = texto,
            aviso = av,
            operadorCargando = op.cargando,
            operadorMensaje = op.mensaje
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RobotUiState())

    init {
        // Carga inicial: una sola vez por ViewModel (no por recomposición ni por rotación).
        actualizar()
    }

    private fun estadoFlota(local: FlotaLocal?, c: Consulta): EstadoFlota = when {
        local == null -> EstadoFlota.CARGA_INICIAL                     // Room aún no respondió
        local.ultimaSincronizacion == null && local.robots.isEmpty() ->
            if (c.error != null && !c.actualizando) EstadoFlota.ERROR_SIN_DATOS else EstadoFlota.CARGA_INICIAL
        c.error != null -> EstadoFlota.ERROR_CON_DATOS                // hay última info válida (aunque sea vacía)
        local.robots.isEmpty() -> EstadoFlota.FLOTA_VACIA
        else -> EstadoFlota.CON_DATOS
    }

    fun actualizar() {
        if (refreshJob?.isActive == true) return          // evita consultas superpuestas
        refreshJob = viewModelScope.launch {
            consulta.update { it.copy(actualizando = true) }
            when (val r = repo.actualizar()) {
                is ResultadoConsulta.Exito -> consulta.value = Consulta(false, null)
                is ResultadoConsulta.Fallo -> consulta.value = Consulta(false, r.mensaje)
            }
        }
    }

    fun cambiarFiltro(f: Filtro) { savedState[KEY_FILTRO] = f.name }
    fun cambiarBusqueda(t: String) { savedState[KEY_BUSQUEDA] = t }
    fun descartarAviso() { aviso.value = null }

    /** Validación en el procesamiento de la acción, no solo en el botón. */
    fun solicitar(id: String) {
        val ahora = now()
        val robot = flota.value?.robots?.firstOrNull { it.id == id }
        if (robot == null) { aviso.value = "$id: robot inexistente en la flota local"; return }

        var motivo: String? = null
        // Chequeo + marca "en curso" atómicos: dos toques rápidos no generan dos POST.
        solicitudes.update { actual ->
            motivo = ReglasOperacion.motivoBloqueo(robot, ahora, actual[id] is EstadoSolicitud.EnCurso)
            if (motivo == null) actual + (id to EstadoSolicitud.EnCurso) else actual
        }
        motivo?.let { aviso.value = "$id: no se envió la solicitud — $it"; return }

        aviso.value = null
        viewModelScope.launch {
            val resultado = repo.solicitarOperacion(id)   // sin reintentos automáticos
            solicitudes.update { it + (id to resultado) }
        }
    }

    fun consultarOperador() {
        if (operadorJob?.isActive == true) return
        operadorJob = viewModelScope.launch {
            operador.value = Operador(true, "Consultando operador...")
            operador.value = Operador(false, operatorRepo.consultar())
        }
    }

    companion object {
        private const val KEY_FILTRO = "filtro"
        private const val KEY_BUSQUEDA = "busqueda"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as RobotMonitorApp
                RobotViewModel(createSavedStateHandle(), app.robotRepository, app.operatorRepository)
            }
        }
    }
}
