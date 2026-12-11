package ar.edu.dai.robotmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** UI sin acceso a datos: dibuja el estado y emite acciones. */
@Composable
fun RobotScreen(
    state: RobotUiState,
    onActualizar: () -> Unit,
    onBusqueda: (String) -> Unit,
    onSolicitar: (String) -> Unit,
    onConsultarOperador: () -> Unit
) {
    Scaffold { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Robot Operations Monitor", style = MaterialTheme.typography.headlineSmall)
                Text("DAI · Final", style = MaterialTheme.typography.labelMedium)
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Operador", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = onConsultarOperador, enabled = !state.operadorCargando) {
                            Text("Consultar operador")
                        }
                        if (state.operadorCargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(state.operadorMensaje, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                OutlinedTextField(value = state.busqueda, onValueChange = onBusqueda,
                    label = { Text("Buscar por nombre o ID") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
            }
            item {
                Button(onClick = onActualizar, enabled = !state.actualizando,
                    modifier = Modifier.fillMaxWidth()) { Text("Actualizar") }
                if (state.actualizando) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.mensaje, style = MaterialTheme.typography.bodyMedium)
                Text("Resultado: ${state.resultado}", style = MaterialTheme.typography.bodyMedium)
            }
            item {
                Text("Robots: ${state.robots.size} de ${state.totalRobots}",
                    style = MaterialTheme.typography.titleMedium)
            }
            items(state.robots, key = { it.robot.id }) { item ->
                RobotCard(item, onSolicitar = { onSolicitar(item.robot.id) })
            }
        }
    }
}

@Composable
private fun RobotCard(item: RobotItemUi, onSolicitar: () -> Unit) {
    val robot = item.robot
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("${robot.id} · ${robot.name}", style = MaterialTheme.typography.titleMedium)
            Text("Sector: ${robot.sector}")
            Text("Batería: ${robot.battery}% · Estado: ${robot.status}")
            LinearProgressIndicator(progress = { (robot.battery / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth())
            Text("Antigüedad de telemetría: ${item.antiguedadSeg}s",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = onSolicitar, modifier = Modifier.fillMaxWidth()) { Text("Solicitar operación") }
        }
    }
}
