# Repository Guidelines

## Estructura del proyecto

Registro Bebé funciona sin conexión. El único módulo Android, `app`, contiene el código Kotlin en `app/src/main/java/com/marting94/registrobebe/`. Encontrás la navegación y `JournalModel` en `MainActivity.kt`, la persistencia SQLite en `JournalStore.kt` y el cálculo de turnos en `Schedule.kt`.

- `app/src/test/java/com/marting94/registrobebe/` contiene las pruebas unitarias.
- `app/src/androidTest/java/com/marting94/registrobebe/` contiene las pruebas de integración con Android y SQLite.
- `app/src/main/res/` reúne íconos, diseños del widget y configuración XML.
- `app/src/main/resources/growth/` contiene las tablas de la OMS. Para regenerarlas, ejecutá `python tools/import_growth.py` con Python 3.10 o posterior.

Revisá las [reglas de dominio](docs/alcance-y-dominio.md) antes de modificar cálculos o formatos de almacenamiento.

## Compilación, pruebas y ejecución local

Abrí el proyecto en Android Studio con JDK 21, Android SDK Platform 37.0 y Build Tools 36.0.0. Ejecutá los comandos desde la raíz en PowerShell. En macOS o Linux reemplazá `.\gradlew.bat` por `./gradlew`.

| Comando | Resultado |
| --- | --- |
| `.\gradlew.bat assembleDebug` | Genera `app/build/outputs/apk/debug/app-debug.apk`. |
| `.\gradlew.bat testDebugUnitTest` | Ejecuta las pruebas unitarias. |
| `.\gradlew.bat connectedDebugAndroidTest` | Ejecuta las pruebas de integración en un emulador de prueba conectado. |
| `.\gradlew.bat lintDebug` | Ejecuta Android Lint. |
| `.\gradlew.bat installDebug` | Instala la APK en un emulador o celular conectado. |

En Android Studio, elegí `app` y pulsá **Run**. La versión de desarrollo (`.debug`) usa un diario independiente.

## Estilo y nombres

Seguí el estilo oficial de Kotlin con cuatro espacios de sangría. Usá PascalCase para clases, archivos y componentes de Compose, y lowerCamelCase para propiedades y demás funciones. Escribí la interfaz en español rioplatense. Separá los cálculos de la presentación, como en `Growth.kt` y `GrowthScreen.kt`.

## Pruebas

Con JUnit 4.13.2, usá el sufijo `Test` en las clases (`JournalTest`) y métodos descriptivos como `intervalUsesActualEndAndFollowsCorrections`. Cubrí las reglas modificadas, especialmente cruces de medianoche y restauración de copias anteriores. El proyecto no exige cobertura mínima.

## Commits y solicitudes de cambio

Usá asuntos breves en español como `Agrega controles de crecimiento`. En cada PR explicá el cambio, enlazá las incidencias relacionadas y detallá las pruebas. Para cambios visuales adjuntá capturas con datos ficticios.

Cada envío a `main` activa la [publicación de la APK](.github/workflows/android.yml). Mantené claves, contraseñas, `local.properties` y registros personales fuera de Git.

<!-- codebase-memory-mcp:start -->
## Instrucciones para agentes

Usá primero `codebase-memory-mcp`. Si falta el índice, ejecutá `index_repository`. Priorizá `search_graph`, `trace_path`, `get_code_snippet`, `query_graph` y `get_architecture`, en ese orden. Usá `search_code` para literales. Recurrí a `grep` solo para literales, configuración, archivos sin código o resultados incompletos del grafo.
<!-- codebase-memory-mcp:end -->
