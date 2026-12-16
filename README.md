# App Registro Bebé

Aplicación **web y móvil (APK)** para el seguimiento y la planificación dinámica de la rutina de maternidad de un bebé: **tomas de leche** (pecho y mamadera), **extracciones / sacadas de leche** y **cambios de pañal**, con soporte **offline-first** y sincronización entre dispositivos.

## Estado actual

- **Fase:** Definición de alcance funcional y modelo conceptual de dominio (MVP).
- **Pendiente de validación:** Incorporación de las reglas exactas de la guía/cronograma de pediatría y cierre de puntos `TBD` abiertos antes de definir la especificación técnica y la arquitectura.

## Documentación

- [Alcance y Modelo de Dominio](docs/alcance-y-dominio.md): propósito, fuentes de relevamiento, frontera MVP / fuera de alcance, vocabulario ubicuo, reglas de negocio, modelo conceptual (Mermaid) y lista de `TBD`.

## Próximos pasos

1. Incorporar la guía/cronograma de pediatría para fijar las reglas del motor de proyección de turnos.
2. Resolver los puntos `TBD` documentados en [docs/alcance-y-dominio.md](docs/alcance-y-dominio.md).
3. Redactar la especificación funcional y técnica (`SPEC.md`) y definir la arquitectura Web + APK offline-first.
