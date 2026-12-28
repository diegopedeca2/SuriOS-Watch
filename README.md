# SuriOS-Watch

Aplicaciones y esferas para Wear OS. El [archivo de configuración de Gradle](settings.gradle.kts) define los módulos y sus rutas reales.

| Área | Contenido |
| --- | --- |
| [app](app/) | Aplicación móvil |
| [watch](watch/) | Esferas, sonda y protocolo de comunicación |
| [_radar-v2](_radar-v2/) y [_radar-mini](_radar-mini/) | Variantes de radar |
| [_wallet-bridge](_wallet-bridge/) | Integración de Wallet |
| [Guía del proyecto](docs/PROJECT_GUIDE/PROJECT_GUIDE_v1.2.md) | Organización y desarrollo |
| [Publicaciones de ELY](docs/RELEASES/ELY/) | Material de tienda y documentación |

## Versiones anteriores

[Previous Version](Previous%20Version/README.md) y [Previous Versions](Previous%20Versions/README.md) conservan capturas de distintas etapas de desarrollo. Gradle todavía carga el módulo `:radarwatch` desde `_retired-radar-20261025/watch-radarwatch`. Mantén esa ruta mientras siga declarada en la configuración.

## Publicación

La [entrega de ELY para Wear OS](docs/RELEASES/ELY/PLAY_STORE/) permanece aquí. Las esferas para Huawei, los editables y los paquetes de entrega se trasladaron al proyecto independiente SuriOS-HUAWEI el 28/12/2026.

## Mantenimiento

[Sprint 053 · Separación de esferas por plataforma](docs/SPRINTS/SPRINT_053_v1.0.md) · Cierre documental del 28/12/2026

[Sprint 052 v1.0 · Reorganización del repositorio](docs/SPRINTS/SPRINT_052_v1.0.md) · 27/12/2026
