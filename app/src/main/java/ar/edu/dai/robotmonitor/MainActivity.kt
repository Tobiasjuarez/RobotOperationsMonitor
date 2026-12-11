package ar.edu.dai.robotmonitor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.dai.robotmonitor.ui.RobotScreen
import ar.edu.dai.robotmonitor.ui.RobotViewModel

class MainActivity : ComponentActivity() {
    private val vm: RobotViewModel by viewModels { RobotViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF174C72))) {
                val state by vm.uiState.collectAsStateWithLifecycle()
                RobotScreen(
                    state = state,
                    onActualizar = vm::actualizar,
                    onFiltro = vm::cambiarFiltro,
                    onBusqueda = vm::cambiarBusqueda,
                    onSolicitar = vm::solicitar,
                    onConsultarOperador = vm::consultarOperador,
                    onDescartarAviso = vm::descartarAviso
                )
            }
        }
    }
}
