# Sprint 055 · Enlace con el terminal y SuriOS Remote

29/12/2026 · Cerrado y verificado en el equipo de prueba. Coordinado con el [sprint 7 de SuriOS-PTF](https://github.com/diegopedeca2/SuriOS-PTF/blob/main/docs/SPRINT_7.md).

## Entrega

- El [firmware del WROOM](../../hardware/ld2450/README.md) envía las tres ranuras del LD2450 al S3 por UART a 115200 baudios. Mantiene el enlace BLE con Radar Mini. El S3 recibe las tramas aunque el reloj esté desconectado.
- [SuriOS Remote 1.0](../../watch/remote/README.md) controla el S3 directamente por BLE. La esfera conserva RADAR para Mini y añade MANDO para Remote. Se instalaron las versiones de depuración en el Galaxy Watch Ultra.
- La cruceta permite navegar y confirmar. Los atajos abren herramientas o ponen en reposo la TFT. El reloj muestra el estado confirmado por el S3. ECO del terminal conserva el flujo del radar. El modo de ahorro del WROOM sí puede pausarlo.

## Verificación

Se compilaron la esfera y el mando. Pasaron las dos pruebas de protocolo. En el reloj se comprobó la posición de los botones, el acceso desde la esfera, el cambio de selección, la vuelta al radar y la entrada y salida de ECO. Tras reiniciar el S3, el mando volvió a mostrar el estado del menú y confirmó la apertura de RADAR.

## Continuidad

El [sprint 054](SPRINT_054_v1.0.md) sigue activo. Quedan las pruebas de alcance medido, tres personas simultáneas y reconexión de Radar Mini. Para la siguiente sesión, alimentar las dos placas, abrir MANDO, esperar a que indique conexión y comprobar que el terminal responde sin el control USB. En ECO, esperar a que aparezca ACTIVAR antes de volver a pulsar.
