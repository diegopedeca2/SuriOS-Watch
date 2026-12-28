# Radar en directo · 28 de diciembre de 2026

El archivo radar-esphome.yaml contiene la configuración completa para ESP32 clásico con TX en GPIO17 y RX en GPIO16, a 256000 baudios. Se ha compilado con ESPHome 2026.10.2 desde una copia idéntica en _sprint049-esphome. Para futuras compilaciones se puede usar directamente este archivo con `esphome compile hardware/ld2450/radar-esphome.yaml`. La compilación no modifica la placa.

La característica 0004 conserva el formato V2 de 29 bytes. Ahora transmite las tres observaciones frontales finitas antes del recorte de pantalla. V1 y 0005 mantienen el comportamiento previo. El registro radar_diag indica por intervalo el tiempo en milisegundos, tramas procesadas fuera de modo eco, última secuencia y observaciones frontales. Los recuentos fuera de radio y de ángulo pueden incluir la misma observación. Calcular Hz como 1000 × frames / ms.

## Enlace con SuriOS-PTF

La variante del 29/12/2026 añade una segunda UART a 115200 baudios, 8N1. Conectar TX GPIO25 del WROOM a RX GPIO16 del S3 y RX GPIO26 del WROOM a TX GPIO17 del S3 con GND común. Los GPIO16 y 17 del WROOM siguen dedicados al LD2450. El puerto USB del PC se usa para programación y diagnóstico. Ambas placas necesitan alimentación para operar.

El S3 recibe una línea ASCII por trama en modo normal. El formato es `WROOM,RADAR,1,secuencia,estado1,x1,y1,estado2,x2,y2,estado3,x3,y3` terminado en LF. La secuencia de 8 bits es compartida con BLE. Cada ranura envía 1 y las coordenadas en mm con X invertida para el mapa, o tres ceros si está vacía o fuera del sector. Se usa la observación actual sin la retención de V1. El modo eco pausa las tramas de radar. El enlace responde a `S3,HELLO,n` con `WROOM,ACK,n` y a `S3,PING` con `WROOM,PONG`.

En Control USB, comprobar que aumentan tanto UART RX (respuestas) como RADAR (tramas), incluso con el reloj desconectado. Después verificar la TFT y Radar Mini a la vez. Si el radar se queda sin datos, comprobar los contadores de recepción antes de interpretar el último punto de la pantalla.

## Prueba de campo

1. Conservar la configuración del LD2450 y consultar el modo multiobjetivo y las tres zonas de la segunda unidad antes de escribir cambios. El firmware no fuerza ninguna zona ni cambia el modo de seguimiento de la antena.
2. Probar una aplicación cada vez. El ESP32 admite una conexión BLE. Usar Radar v2 para leer X/Y y velocidad sin suavizado. Su contador incluye lecturas frontales fuera del mapa. El mapa muestra hasta 6 m y ±60°. La presencia se conserva cinco segundos tras la última detección mientras haya conexión.
3. Confirmar con una persona a ambos lados que la inversión horizontal heredada de Mini coincide con el montaje. Contrastar las lecturas con el registro del puerto serie. Repetir a 1, 3, 5, 5,6 y 6 m, incluyendo los laterales.
4. Probar Mini con tres personas separadas y después con dos cruzándose delante de la tercera. Anotar saltos, pérdidas, paradas, oclusiones y tiempo con tres visibles. La asociación infiere continuidad por proximidad y velocidad. No identifica personas.
5. Interrumpir las tramas y reconectar. Comprobar la desaparición de los marcadores y la recuperación de la secuencia. El fundido termina a los 300 ms de la última observación. El aviso de silencio se evalúa cada 100 ms. La interpolación de 65 ms y la predicción máxima de 80 ms son valores iniciales para calibrar.

Las pruebas unitarias validan secuencias, paquetes, geometría y trayectorias sintéticas. La cobertura, la latencia BLE, el consumo y los fotogramas por segundo requieren medición física. Véase el [plan de ensayos](../../docs/RADAR_LD2450_REVISION_2026-12-28.md).
