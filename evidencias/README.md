# Evidencias — escenarios JSON

Las capturas se generaron con los JSON de `escenarios/` copiados a `files/mock_config.json`, que es el mismo mecanismo de `cambiar-mock.ps1`. No se modificó el mock.
Cada captura `_b` es la misma pantalla con la lista scrolleada.

| # | Escenario | Qué demuestra | Pedido |
|---|---|---|---|
| 01 | http_error, instalación limpia | Error **sin** datos: no se muestra como flota vacía | 2 |
| 02 | normal | R01 habilitado; R02 (batería 15%) y R03 (ERROR) bloqueados, con el motivo | 3, 4 |
| 03 | normal + Críticos | Filtro: R02 y R03 | 3 |
| 04 | rotación | El filtro se conserva; el log muestra 0 GET (sin consulta por recomposición) | 1, 3 |
| 05-06 | low_battery / recovered | La lista de críticos se actualiza al cambiar la flota | 3 |
| 07-08 | threshold | R02 con 20%: no es crítico y puede solicitar | 3, 4 |
| 09 | working | R01 bloqueado por estado WORKING | 4 |
| 10 | stale | Todos bloqueados: telemetría de 60 s (> 30 s) | 4 |
| 11-12 | http_error / timeout con datos | El error no borra los últimos datos válidos | 2 |
| 13 | proceso terminado + reapertura con http_error | Los datos de Room persisten aunque la nueva consulta falle | 2 |
| 14 | empty | Flota vacía confirmada (200 con lista vacía) | 2 |
| 15 | http_error después de empty | Error con datos almacenados (flota vacía) | 2 |
| 16-17 | normal / ACCEPTED | En curso → aceptada (no confirma ejecución física) | 4 |
| 18 | operation_rejected | Rechazo explícito | 4 |
| 19 | operation_timeout + rotación | Resultado desconocido; el log muestra 1 POST, sin reenvío al rotar | 4 |
| 20 | triple toque | El log muestra 1 solo POST | 4 |
| 21 | operator_mock | Consulta de operador desde el ViewModel/Repository | 1 |
| 22 | custom | Flota definida en JSON | 2, 3 |
