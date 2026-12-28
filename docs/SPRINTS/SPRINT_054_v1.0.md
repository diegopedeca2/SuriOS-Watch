# Sprint 054 · Seguimiento en directo con LD2450

Abierto el 28/12/2026. Implementación instalada y validación física pendiente. Continúa el [Sprint 051](SPRINT_051_v1.0.md).

**Objetivo** — Seguir hasta tres personas con baja latencia en el sector nominal de 6 m y ±60°. Separar la detección del módulo, el transporte BLE y el movimiento mostrado en el Galaxy Watch Ultra.

## Punto de reanudación

La próxima prueba es un recorrido recto con distancias medidas, sin tendedero y con la antena vertical en el borde de la mesa. Conservar el firmware y la escala actuales hasta comparar las tres ranuras. No dar por hecho que T1 corresponde siempre a la persona. Las observaciones por encima de 6 m están disponibles en V2 y pueden ser reflejos.

## Entregado

- [Revisión previa](../RADAR_LD2450_REVISION_2026-12-28.md) y [firmware reproducible](../../hardware/ld2450/README.md). ESP32-WROOM con ESPHome 2026.10.2. V2 conserva tres observaciones frontales en 29 bytes y cuenta lecturas fuera del sector. Se mantienen V1 y la característica antigua de un objetivo.
- Radar Mini con asociación por distancia predicha, suavizado adaptativo, transición de 65 ms, predicción limitada a 80 ms, fundido hasta 300 ms y dibujo sincronizado con pantalla. Los parámetros son provisionales. El código compartido sigue en `_retired-radar-20261025/watch-radarwatch`.
- BLE con comprobación de MTU, prioridad al paquete reciente y recuperación de secuencia. Radar v2 muestra datos sin suavizar, arcos de 120° y radio de 6 m con la orientación de Mini.
- Compilaron las dos APK de depuración y el firmware. Pasaron 15 pruebas unitarias (8 Mini, 2 V2 y 5 Watch). Gradle usó una resolución local del complemento Compose 2.4.10. Se instaló Mini por ADB y se verificó la escritura del ESP32 a 115200 baudios. La actualización de V2 quedó compilada, pendiente de instalación.
- En este PC, `output/radar-live/` contiene las grabaciones, APK, firmware, hashes y la copia de los primeros 704 KiB de flash. La copia cubre las regiones modificadas. El intento de lectura completa a 460800 baudios falló antes de escribir.

## Evidencias del 28 de diciembre

Los CSV contienen contadores por intervalo y una posición por ranura aproximadamente cada segundo. Las detecciones se suman entre ranuras. El contador puede superar el número de tramas. La frecuencia medida en el ESP32 rondó 11,25 Hz. Los fotogramas del reloj no representan mediciones adicionales. Los tiempos de vídeo y puerto serie se compararon de forma aproximada.

| Prueba | Resultado y límites |
|---|---|
| [Recta](054/recta-20261228-192643.csv) | Máximo muestreado de 5,75 m. En el tramo analizado hubo 336 tramas y 336 detecciones frontales. |
| [Recta con vídeo](054/recta-video-20261228-193231.csv) · [píxeles](054/marcador-193231.csv) | 5,40 m, 396 tramas en el recorrido. Desplazamiento máximo de 3,16 px entre fotogramas en la ventana de un marcador analizada. |
| [Entradas y salidas](054/gata-20261228-194335.csv) | Tres marcadores brevemente sin tres sujetos confirmados. 33,1 s sin detecciones y unas 20 muestras consecutivas idénticas a 2,51 m. No se pudo atribuir una lectura a la gata, a la respiración ni al paso a través de una pared. |
| [Mesa con botellas](054/vacio-20261228-200529.csv) · [sin botellas](054/sin-botellas-20261228-202507.csv) | 684 detecciones en 684 tramas por ensayo. Medianas de 52,9 y 28,2 cm. |
| [Borde de mesa](054/borde-mesa-20261228-202803.csv) | Cero detecciones en 684 tramas durante 60,86 s. La colocación influye. Falta repetir para aislar la causa. |
| [Movimiento libre](054/libre-20261228-203107.csv) · [píxeles](054/libre-marcadores.csv) | Una persona superó 4,5 m. T1 alcanzó 4,41 m en las muestras. T2 marcó 5,60–6,03 m y después 7,16–7,63 m. Se movió un tendedero, sin marca temporal. Solo el primer episodio mostró dos puntos. A los 84,93–85,41 s desapareció el marcador cerca del borde angular. |

## Pendientes para cerrar

- [ ] Repetir el vacío con la misma orientación en el centro y el borde. Leer modo multiobjetivo y zonas persistentes de la segunda unidad antes de escribir ajustes. Comprobar izquierda y derecha.
- [ ] Registrar 1–6 m con pausas de 5 s, 10 s en 6 m y regreso fluido. Si hay espacio, añadir 7 m como control. Marcar los tiempos reales y comparar las tres ranuras con el vídeo. Repetir con movimiento del tendedero a una hora anotada.
- [ ] Probar dos y tres personas separadas, cruces, parada, salida individual y oclusión. Medir tiempo con 3/3 visibles, intercambios, falsas altas y recuperación. Evitar filtros que oculten sujetos reales sin comparar capturas.
- [ ] Reproducir el arranque con Bluetooth apagado. Al activarlo se observó un nuevo escaneo tras suscribirse y Mini quedó buscando hasta reiniciar la app. Cancelar reintentos obsoletos y verificar reconexión sin reiniciar. Comprobar silencio, duplicados y reinicio del emisor.
- [ ] Medir el borde ±60° y evaluar histéresis. Registrar cada trama con tiempos de recepción y dibujo para cuantificar latencia, pérdidas y temblor. Comparar consumo y fluidez con la versión instalada. Repetir tests y compilación antes de desplegar cambios.
