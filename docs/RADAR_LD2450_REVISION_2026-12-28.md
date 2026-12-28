# Seguimiento en directo con LD2450 en WristOS

28 de diciembre de 2026 · Revisión de código y fuentes · Base Git 106a95a y firmware local

## Decisión

Conservar el transporte V2 de tres objetivos. Priorizar en Mini la caducidad de las posiciones y la recuperación tras cortes. Medir la cobertura real de la segunda unidad con las zonas verificadas. Después, asociar observaciones entre tramas y animar las posiciones de forma independiente al barrido. Conservar en Radar v2 una vista de diagnóstico sin suavizar para comparar.

La [auditoría del sprint 051](AUDIT_SPRINT_051.md) registró pérdida cerca de 1,9 m ya en UART y unos 5,6 m tras sustituir el módulo. Esto apunta al primer módulo o su conexión inmediata. El registro no demuestra que tres personas se mantengan visibles a esa distancia. Tampoco confirma las zonas actuales de la segunda unidad. No se ha repetido el ensayo físico en esta revisión.

## Qué aportan las referencias

| Fuente | Funcionamiento y aplicación |
|---|---|
| [Hi-Link, manual, §§7–8](https://catalog.tinytronics.nl/product_files/006000_HLK-LD2450-Instruction-Manual.pdf) | Hasta tres objetivos móviles, alcance nominal 6 m, azimut ±60°, elevación ±35° y 10 Hz. Usar el montaje mural a 1,5 m como referencia de laboratorio. El alcance en los extremos y con oclusiones debe medirse. |
| [Hi-Link, protocolo v1.03, §§2.2–2.3](https://make.net.za/wp-content/datasheets/HLK%20LD2450%20Serial%20Communication%20Protocol%20v1.03.pdf) | UART por defecto a 256000, 8N1. Cabecera AA FF 03 00, tres bloques de 8 bytes y final 55 CC. X/Y en mm y velocidad en cm/s usan magnitud con bit alto positivo. La resolución es un campo separado. Las zonas se conservan al apagar. |
| [ESPHome](https://esphome.io/components/sensor/ld2450/) | Separa frecuencia interna, publicación de sensores y presencia. La limitación de publicación puede ser útil en domótica. En WristOS interesa cada trama y ya se consulta el estado bruto. |
| [Chreece](https://github.com/Chreece/LD2450-ESPHome/blob/master/esphome-ld2450.yaml) | Componente histórico que expone tres conjuntos de campos y envía comandos de modo. Útil para contrastar el protocolo. Está archivado. |
| [RBEGamer](https://github.com/RBEGamer/HLK-LD2450/blob/main/src/LD2450.cpp) y [Lysdex](https://github.com/Lysdex/HLK-LD2450-library) | El primero usa resolución distinta de cero para validar. El segundo aclara que las ranuras carecen de identidad persistente. Registrar discrepancias con el criterio de distancia de ESPHome antes de añadir otro filtro. Conservar detecciones de velocidad cero. |
| [TillFleisch](https://github.com/TillFleisch/ESPHome-HLK-LD2450) | Aplica márgenes diferentes para adquirir y conservar objetivos cerca del límite. Adaptar la idea al borde del sector y medir parpadeos. |
| [Innocircuitslab](https://github.com/innocircuitslab/ESP32-ld2450-MULTI-TARGET-RADAR) | Mapa local TFT, suavizado visual y pantalla completa en memoria. El zoom modifica la escala. Sus pruebas publicadas con una y dos personas dejan abierta la tercera. |
| [NorthWorks](https://github.com/NorthWorks-Lab/NorthWorks-Wireless-Radar) | Puente UART a Android por UDP con contadores en origen. Reporta 18–20 tramas/s con delimitadores válidos en su montaje. Contar tramas y cambios de coordenadas por separado antes de atribuir esa frecuencia a este sensor. |
| [Wavewalker](https://github.com/Despiix/wavewalker) | Simula tramas de una a tres personas para probar el seguimiento sin hardware. Permite inyectar cruces y pérdidas repetibles. No valida alcance físico. |
| [LD2450 Radar Toolkit](https://github.com/muhibk22/ld2450-radar-toolkit) | Separa captura, seguimiento con Kalman y dibujo del estado más reciente. Es una referencia para evitar colas y comparar sesiones. Probar primero un filtro sencillo y medir el retardo. |

## Recorrido comprobado en el proyecto

1. La [esfera](../watch/watchface/src/main/res/raw/watchface.xml#L644) abre Radar Mini. Los dos módulos reutilizan el cliente BLE del directorio archivado. El [build de Mini](../_radar-mini/build.gradle.kts) conserva esa dependencia.
2. El [YAML local](../_sprint049-esphome/radar-esphome.yaml#L34), ignorado por Git, tiene UART a 256000, búfer de 2048 bytes y callback on_data. En el código generado local, ld2450.cpp convierte la velocidad a mm/s, publica desconocido para distancia cero y llama al callback después de actualizar las ranuras. La deduplicación en ld24xx.h evita republicar valores idénticos. No hay motivo para multiplicar otra vez la velocidad en Kotlin.
3. Las líneas 89–111 leen get_raw_state() y exigen Y positiva, distancia ≤6000 mm y ángulo absoluto ≤60°. Las líneas 154–166 envían los datos aceptados en V2. La comprobación también aparece en el main.cpp generado. La versión instalada en la placa queda por confirmar. El límite de 7560 mm de documentación anterior no describe el radio efectivo de esta ruta.
4. [Mini](../_radar-mini/src/main/java/com/suri/suriosradar/mini/RadarMiniViewModel.kt#L37) usa 9e5d0004, con versión y secuencia seguidas de tres bloques de nueve bytes, cada uno con estado, X, Y, velocidad y resolución. Los [29 bytes](../_radar-mini/src/main/java/com/suri/suriosradar/mini/RadarMiniPacket.kt#L35) ya usan enteros convencionales little-endian. La característica 0005 elige un objetivo y aplica suavizado. Modificar ese suavizado o la retención de V1 no cambia el mapa activo. Los comandos 0x10/0x11 modifican la escala de la vía Mini antigua. El control local de zoom de la app filtra el dibujo.

## Correcciones en orden de prioridad

### 1. Evitar posiciones falsas y recuperar el directo

- [Mini, líneas 108–155](../_radar-mini/src/main/java/com/suri/suriosradar/mini/RadarMiniViewModel.kt#L108) actualiza la edad pero conserva packet al perder BLE. El [mapa](../_radar-mini/src/main/java/com/suri/suriosradar/mini/RadarMiniScreen.kt#L145) lo dibuja sin consultar su edad. Una trama vacía sí borra los puntos de inmediato. Diferenciar escena vacía, silencio y desconexión. Vaciar al desconectar, marcar sin datos tras 300 ms de silencio y ocultar antes de 500 ms. Son valores iniciales para ensayar a 10 Hz. Usar reloj monotónico.
- [V2, líneas 98–145](../_radar-v2/src/main/java/com/suri/suriosradar/v2/RadarV2ViewModel.kt#L98) filtra la antigüedad cada 100 ms pero vuelve a copiar todas las entradas no nulas en cada paquete. Tras un segundo un punto caducado puede reaparecer en ámbar repetidamente. Eliminar entradas vencidas y construir la vista con una única función de caducidad. Invalidar también los contadores actuales al perder la fuente. Separar la presencia de 5 s del mapa.
- Ambos contadores aceptan diferencias modulares de 1 a 127 y se reinician en stop(). Reiniciar también al cambiar de sesión o tras silencio prolongado. Ejemplo aritmético verificado con la regla actual, si se conserva 100 y el emisor reinicia en 0, se ignoran 0…100. El primer valor aceptado es 101, unos 10,1 s después a 10 Hz. Conservar la prueba de 255→0 y el rechazo de duplicados en la misma sesión.

### 2. Aprovechar el sector y representar distancias correctamente

- Leer 0x0091 y 0x00C1 en la unidad actual. Esperar modo 0x0002 y registrar las tres zonas. Si se busca todo el sector y hay una inclusión activa, guardar su configuración, comparar con filtrado desactivado y verificar la lectura tras reiniciar. Los comandos de escritura son 0x0090 y 0x00C2. Evitar reescribir en cada arranque.
- La zona histórica ±4860 mm podría cortar laterales. El extremo geométrico a 6 m y 60° está en X≈5196, Y=3000 mm. El punto (5100,3000) da 5917 mm y 59,53°, pasa el filtro del YAML pero quedaría fuera del rectángulo. Es una comprobación geométrica, sin evidencia de que esa unidad detecte allí.
- Contar en el ESP32 los descartes por motivo antes de poner a cero una ranura. Cerca del borde, comparar el corte actual con una breve tolerancia de salida para pistas ya adquiridas. Marcar las observaciones fuera de escala en diagnóstico y evitar presentar una extrapolación como lectura real.
- [V2, líneas 160–224](../_radar-v2/src/main/java/com/suri/suriosradar/v2/RadarV2Screen.kt#L160) dibuja seis divisiones pero divide por 7560. A 6 m el punto ocupa el 79,37 % del radio, equivalente a 4,76 divisiones. Derivar el radio de 6 × 1000. Los arcos actuales van de 240° a 300° y solo cubren el centro. Para llenar el cono deben empezar en 210° y abarcar 120°. Mini reserva el 20 % interior y reparte la distancia sobre el resto. Documentar esa escala.
- Mini invierte X por defecto y V2 usa X directa. Confirmar con una persona a izquierda, centro y derecha desde el punto de vista del usuario. Definir la orientación una sola vez. Evitar invertir simultáneamente firmware y reloj.

### 3. Suavizar las tres trayectorias sin acumular retraso

El barrido de Mini se actualiza con delay(16), mientras los puntos saltan directamente al último paquete. La velocidad radial no permite inferir el desplazamiento lateral. Una persona que cruza frente a la antena puede tener velocidad radial próxima a cero.

1. Conservar tiempo de llegada monotónico y observaciones originales. Para cada pista predecir X e Y con su desplazamiento reciente y el tiempo real entre muestras.
2. Evaluar las seis permutaciones cuando hay tres pistas y tres observaciones. Permitir coincidencias parciales, altas y bajas. Descartar saltos incompatibles con el tiempo transcurrido. Usar la ranura como desempate. En un cruce ambiguo indicar incertidumbre. No unir dos personas mediante una línea larga.
3. Comparar posición directa, interpolación con una muestra de retardo y predicción limitada a 50–100 ms con corrección gradual. Medir el retraso en giros y paradas. Atenuar una pista perdida brevemente y retirarla si no vuelve. El contador de detecciones solo incluye lecturas presentes.
4. Dibujar con [withFrameNanos](https://developer.android.com/reference/kotlin/androidx/compose/runtime/MonotonicFrameClock), guardar la geometría estática y leer el tiempo en la fase de dibujo. Diferenciar las tres pistas con marcas discretas. Activar logs detallados solo en diagnóstico.
5. El [cliente BLE](../_retired-radar-20261025/watch-radarwatch/src/main/java/com/suri/suriosradar/ble/RadarBleClient.kt#L164) solicita MTU 64 pero continúa aunque falle. Comprobar [resultado y MTU negociada](https://developer.android.com/reference/android/bluetooth/BluetoothGatt#requestMtu(int)) para V2, que requiere al menos 32 para 29 bytes en una notificación ATT ordinaria. Registrar longitudes inválidas y fallos de tryEmit. Su cola de 32 puede acumular unos 3,2 s a 10 Hz si se bloquea el consumidor. Priorizar el estado reciente para dibujo y contabilizar pérdidas antes de descartar. No hay evidencia de saturación en las pruebas anteriores.

## Ensayo de aceptación propuesto

| Ensayo | Registro y criterio |
|---|---|
| Reproducción sintética | 0, 1, 2 y 3 objetivos, ranuras vacías intermedias, velocidades cero y negativas, duplicados, reinicio, intercambio de ranuras y cortes. Ninguna reaparición de pistas vencidas. |
| Cobertura | Medir a 1, 3, 5, 5,6 y 6 m de distancia radial, en 0°, ±30°, ±45° y cerca de ±60°. Hacer tres pasadas de ida y vuelta por dirección, con montaje fijo y después con carcasa. Repetir con tres personas separadas y registrar oclusiones aparte. |
| Seguimiento | Dos cruces simultáneos con tercera persona al fondo, giro brusco, parada y salida individual. Medir porcentaje de tiempo con 3/3, cambios de identidad por cruce, máxima ausencia y tiempo de recuperación. Comparar con vídeo sincronizado si se dispone de él. |
| Transporte | Registrar por secuencia la cuenta UART, ranuras válidas antes y después del filtro, emisión BLE, recepción y primer dibujo. Distinguir pérdida de detección de pérdida de paquete. Para latencia total sincronizar relojes o filmar referencia y pantalla juntas. |
| Fluidez | Comparar en el mismo reloj y con la misma captura el percentil 95 del intervalo de dibujo, edad de la posición, error al detenerse y consumo. Objetivos iniciales de recepción a dibujo p95 ≤50 ms y cero puntos congelados tras 500 ms de silencio. Medir aparte el retardo introducido por el filtro. |

El [test existente de V2](../_radar-v2/src/test/java/com/suri/suriosradar/v2/RadarV2PacketTest.kt) cubre decodificación con dos objetivos y versión errónea. Faltan pruebas de asociación, caducidad, geometría y recuperación. Para reproducir la revisión en otro equipo, conservar una versión saneada del YAML y la versión de ESPHome junto al código, excluyendo secretos y archivos generados.
