package ar.edu.dai.robotmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.Filtro
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** UI sin acceso a datos: dibuja el estado y emite acciones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RobotScreen(
    state: RobotUiState,
    onActualizar: () -> Unit,
    onFiltro: (Filtro) -> Unit,
    onBusqueda: (String) -> Unit,
    onSolicitar: (String) -> Unit,
    onConsultarOperador: () -> Unit,
    onDescartarAviso: () -> Unit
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = state.filtro == Filtro.TODOS,
                        onClick = { onFiltro(Filtro.TODOS) }, label = { Text("Todos") })
                    FilterChip(selected = state.filtro == Filtro.CRITICOS,
                        onClick = { onFiltro(Filtro.CRITICOS) },
                        label = { Text("Críticos (ERROR o batería < 20%)") })
                }
            }
            item {
                Button(onClick = onActualizar, enabled = !state.actualizando,
                    modifier = Modifier.fillMaxWidth()) { Text("Actualizar") }
                if (state.actualizando) LinearProgressIndicator(Modifier.fillMaxWidth())
                EstadoFlotaBanner(state)
                state.aviso?.let {
                    Row {
                        Text(it, color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDescartarAviso) { Text("OK") }
                    }
                }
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
private fun EstadoFlotaBanner(state: RobotUiState) {
    val sync = state.ultimaSincronizacion?.let { "Última consulta válida: ${hora(it)}" }
    val (texto, color) = when (state.estado) {
        EstadoFlota.CARGA_INICIAL -> "Carga inicial…" to Color.Unspecified
        EstadoFlota.FLOTA_VACIA -> "Flota vacía confirmada por el servidor. $sync" to Color.Unspecified
        EstadoFlota.ERROR_SIN_DATOS -> "${state.error}. No hay datos almacenados." to MaterialTheme.colorScheme.error
        EstadoFlota.ERROR_CON_DATOS ->
            "${state.error}. Se muestran datos almacenados. $sync" to Color(0xFFB26A00)
        EstadoFlota.CON_DATOS -> "Datos actualizados. $sync" to Color.Unspecified
    }
    Text(texto, color = color, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun RobotCard(item: RobotItemUi, onSolicitar: () -> Unit) {
    val robot = item.robot
    Card(
        Modifier.fillMaxWidth(),
        colors = if (robot.esCritico) CardDefaults.cardColors(containerColor = Color(0xFFFFE9E6))
        else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("${robot.id} · ${robot.name}" + if (robot.esCritico) "  ⚠ CRÍTICO" else "",
                style = MaterialTheme.typography.titleMedium)
            Text("Sector: ${robot.sector}")
            Text("Batería: ${robot.battery}% · Estado: ${robot.status}")
            LinearProgressIndicator(progress = { (robot.battery / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth())
            Text("Antigüedad de telemetría: ${item.antiguedadSeg}s",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = onSolicitar, enabled = item.motivoBloqueo == null,
                modifier = Modifier.fillMaxWidth()) { Text("Solicitar operación") }
            item.motivoBloqueo?.let {
                Text("No disponible: $it", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
            item.solicitud?.let { SolicitudTexto(it) }
        }
    }
}

@Composable
private fun SolicitudTexto(s: EstadoSolicitud) {
    val (texto, color) = when (s) {
        EstadoSolicitud.EnCurso -> "Solicitud en curso…" to Color(0xFF174C72)
        is EstadoSolicitud.Aceptada ->
            "Aceptada: ${s.detalle}. La aceptación no confirma la ejecución física." to Color(0xFF1B6E2E)
        is EstadoSolicitud.Rechazada -> "Rechazada: ${s.detalle}" to MaterialTheme.colorScheme.error
        is EstadoSolicitud.Desconocida ->
            "Resultado desconocido (${s.detalle}). No se reenvía automáticamente: verificar telemetría antes de reintentar." to Color(0xFFB26A00)
    }
    Text(texto, color = color, style = MaterialTheme.typography.bodySmall)
}

private fun hora(ms: Long): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(ms))
