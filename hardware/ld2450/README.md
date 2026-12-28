# Radar en directo · 28 de diciembre de 2026

El archivo radar-esphome.yaml contiene la configuración completa para ESP32 clásico con TX en GPIO17 y RX en GPIO16, a 256000 baudios. Se ha compilado con ESPHome 2026.10.2 desde una copia idéntica en _sprint049-esphome. Para futuras compilaciones se puede usar directamente este archivo con `esphome compile hardware/ld2450/radar-esphome.yaml`. La compilación no modifica la placa.

La característica 0004 conserva el formato V2 de 29 bytes. Ahora transmite las tres observaciones frontales finitas antes del recorte de pantalla. V1 y 0005 mantienen el comportamiento previo. El registro radar_diag indica por intervalo el tiempo en milisegundos, tramas procesadas fuera de modo eco, última secuencia y observaciones frontales. Los recuentos fuera de radio y de ángulo pueden incluir la misma observación. Calcular Hz como 1000 × frames / ms.

## Prueba de campo

1. Conservar la configuración del LD2450 y consultar el modo multiobjetivo y las tres zonas de la segunda unidad antes de escribir cambios. El firmware no fuerza ninguna zona ni cambia el modo de seguimiento de la antena.
2. Probar una aplicación cada vez. El ESP32 admite una conexión BLE. Usar Radar v2 para leer X/Y y velocidad sin suavizado. Su contador incluye lecturas frontales fuera del mapa. El mapa muestra hasta 6 m y ±60°. La presencia se conserva cinco segundos tras la última detección mientras haya conexión.
3. Confirmar con una persona a ambos lados que la inversión horizontal heredada de Mini coincide con el montaje. Contrastar las lecturas con el registro del puerto serie. Repetir a 1, 3, 5, 5,6 y 6 m, incluyendo los laterales.
4. Probar Mini con tres personas separadas y después con dos cruzándose delante de la tercera. Anotar saltos, pérdidas, paradas, oclusiones y tiempo con tres visibles. La asociación infiere continuidad por proximidad y velocidad. No identifica personas.
5. Interrumpir las tramas y reconectar. Comprobar la desaparición de los marcadores y la recuperación de la secuencia. El fundido termina a los 300 ms de la última observación. El aviso de silencio se evalúa cada 100 ms. La interpolación de 65 ms y la predicción máxima de 80 ms son valores iniciales para calibrar.

Las pruebas unitarias validan secuencias, paquetes, geometría y trayectorias sintéticas. La cobertura, la latencia BLE, el consumo y los fotogramas por segundo requieren medición física. Véase el [plan de ensayos](../../docs/RADAR_LD2450_REVISION_2026-12-28.md).
