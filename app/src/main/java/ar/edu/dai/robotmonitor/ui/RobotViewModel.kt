package ar.edu.dai.robotmonitor.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ar.edu.dai.robotmonitor.RobotMonitorApp
import ar.edu.dai.robotmonitor.data.OperatorRepository
import ar.edu.dai.robotmonitor.data.ResultadoConsulta
import ar.edu.dai.robotmonitor.data.RobotRepository
import ar.edu.dai.robotmonitor.domain.Robot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RobotItemUi(val robot: Robot, val antiguedadSeg: Long)

data class RobotUiState(
    val actualizando: Boolean = false,
    val mensaje: String = "Sin información",
    val resultado: String = "Sin solicitudes",
    val totalRobots: Int = 0,
    val robots: List<RobotItemUi> = emptyList(),
    val busqueda: String = "",
    val operadorCargando: Boolean = false,
    val operadorMensaje: String = "Sin consulta"
)

private data class Consulta(val actualizando: Boolean = false, val mensaje: String = "Sin información")
private data class Operador(val cargando: Boolean = false, val mensaje: String = "Sin consulta")

class RobotViewModel(
    private val savedState: SavedStateHandle,
    private val repo: RobotRepository,
    private val operatorRepo: OperatorRepository,
    private val now: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val busqueda = savedState.getStateFlow(KEY_BUSQUEDA, "")
    private val consulta = MutableStateFlow(Consulta())
    private val resultado = MutableStateFlow("Sin solicitudes")
    private val operador = MutableStateFlow(Operador())

    // Reloj de 1 s: la antigüedad se calcula en el ViewModel, no "al renderizar".
    private val reloj = flow { while (true) { emit(now()); delay(1_000) } }

    private var refreshJob: Job? = null
    private var operadorJob: Job? = null

    val uiState: StateFlow<RobotUiState> = combine(
        repo.robots, busqueda, consulta, combine(resultado, operador) { a, b -> Pair(a, b) }, reloj
    ) { todos, texto, c, (res, op), ahora ->
        val visibles = todos
            .filter { texto.isBlank() || it.name.contains(texto, true) || it.id.contains(texto, true) }
            .map { RobotItemUi(it, it.antiguedadMs(ahora) / 1000) }
        RobotUiState(c.actualizando, c.mensaje, res, todos.size, visibles, texto, op.cargando, op.mensaje)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RobotUiState())

    init {
        // Carga inicial: una vez por ViewModel, no por recomposición ni por rotación.
        actualizar()
    }

    fun actualizar() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            consulta.update { it.copy(actualizando = true) }
            consulta.value = when (val r = repo.actualizar()) {
                is ResultadoConsulta.Exito -> Consulta(false, "Consulta finalizada")
                is ResultadoConsulta.Fallo -> Consulta(false, r.mensaje)
            }
        }
    }

    fun cambiarBusqueda(t: String) { savedState[KEY_BUSQUEDA] = t }

    fun solicitar(id: String) {
        viewModelScope.launch {
            resultado.value = "$id: enviando solicitud..."
            resultado.value = "$id: " + repo.solicitarOperacion(id)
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
        private const val KEY_BUSQUEDA = "busqueda"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as RobotMonitorApp
                RobotViewModel(createSavedStateHandle(), app.robotRepository, app.operatorRepository)
            }
        }
    }
}
