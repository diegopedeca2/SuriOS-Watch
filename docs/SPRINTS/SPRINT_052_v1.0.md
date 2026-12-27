# Sprint 052 v1.0 · Reorganización de SuriOS-Watch

27/12/2026 · Cerrado · Mantenimiento del repositorio

## Objetivo

Reunir el proyecto local `WristOS` bajo el nombre `SuriOS-Watch` y cambiar la rama predeterminada de `master` a `main`.

## Resultado

- La [guía de módulos](../../README.md) enlaza las aplicaciones, las esferas y los documentos de ELY. Se mantienen las dos carpetas de versiones anteriores.
- Se conserva la ruta de `:radarwatch` porque [Gradle](../../settings.gradle.kts) aún la utiliza.
- Las reglas de ELY excluyen tres ZIP de entrega y mantienen visibles los diseños y los 21 paquetes HWT locales.

## Comprobación

Se verificaron los enlaces de la guía, el seguimiento de `origin/main` y las exclusiones de ELY. Se mantiene el [cierre técnico del sprint 051](SPRINT_051_v1.0.md). Este cierre documental no cambia versiones ni certifica una nueva compilación.
