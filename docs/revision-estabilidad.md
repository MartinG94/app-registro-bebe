# Revisión de estabilidad antes de la versión 1.0.0

Usá datos ficticios y un emulador de prueba. La APK de desarrollo usa un diario independiente. Para comprobar una actualización, usá las APK firmadas del mismo paquete.

## Pruebas repetibles

Desde la raíz, con JDK 21 y el SDK indicados en el [README](../README.md), ejecutá en PowerShell los siguientes comandos.

```powershell
python -B -m unittest discover -s tools -p test_release_version.py
.\gradlew.bat testDebugUnitTest lintDebug lintRelease assembleRelease
.\gradlew.bat connectedDebugAndroidTest
```

Las pruebas de Android crean una base y archivos temporales para cada caso. Comprueban la migración desde el esquema 1, el primer ingreso, los cronómetros, los saldos del banco y las relaciones entre controles, medicamentos, consultas y turnos. También generan un PDF de varias páginas y restauran una copia con imagen y PDF.

## Fallos que hay que poder recuperar

| Situación | Resultado esperado |
| --- | --- |
| Falla la escritura durante la restauración | Se conservan el diario anterior y el estado de bienvenida. Se puede reintentar. |
| Dos ventanas editan la misma versión del diario | El segundo guardado detecta el conflicto. Se recargan los datos y se informa que hay que repetir el cambio. |
| Se abandona o falla una importación | Se eliminan los archivos preparados para esa importación. Los adjuntos guardados y los borradores de otras ventanas se conservan. |
| Se cierra el proceso con un cronómetro en marcha | Al abrir de nuevo se recupera el tiempo real. Pausar, cambiar de lado y finalizar genera una sola toma. |
| Se interrumpe un formulario de pañal al enviar la app al fondo | Al recuperar la misma tarea se conservan el contenido y la nota. El borrador no aparece en el Diario hasta guardar. |

## Comprobaciones en el dispositivo

- Con bloqueo inmediato, abrí un acceso del widget o una notificación. Cancelá la verificación y comprobá que el diario siga bloqueado. Al desbloquear, revisá que se abra la acción pendiente sin crear registros.
- Activá el aviso de sueño. Comprobá que el tiempo avance en segundo plano y que el aviso se retire al guardar el despertar.
- Verificá una copia con contraseña incorrecta, cancelá y revisá los totales originales. Probá la contraseña correcta y compará el resumen antes de confirmar.
- Al actualizar sin desinstalar, compará cantidades, notas, fotos, configuración y cronómetros. Probá tanto la última versión como una anterior a la 0.1.19.

## Compatibilidad y avisos en segundo plano

Probá como mínimo Android 8.0 (API 26), una versión intermedia y la versión objetivo. Ejecutá las pruebas de integración en cada una. En Android 8 y 9 verificá especialmente el cierre de `JournalStore`. [SQLiteOpenHelper implementa AutoCloseable desde la API 29](https://developer.android.com/sdk/api_diff/29/changes/android.database.sqlite.SQLiteOpenHelper).

Con un diario ficticio, activá un aviso, instalá encima la APK siguiente y verificá que el aviso se reprograme **antes de abrir de nuevo la app**. Buscá errores de `Registro` en Logcat. Un diario visible al volver a entrar no garantiza que la actualización en segundo plano haya funcionado. Compará después la nota, el tipo de registro y la cantidad de entradas.

## Instalador y Play Protect

Usá una imagen de Google Play con el análisis activado y probá desde **Perfil y ajustes**. Una actualización por ADB sirve para comprobar la migración, pero no reproduce el flujo del instalador del usuario. Anotá la versión de origen y destino, la procedencia y el texto exacto de cualquier alerta. Usá capturas sin datos personales.

Distinguí la autorización para instalar desde una fuente, la solicitud de análisis y el bloqueo por posible daño. Ante un bloqueo, cancelá la instalación. Compará el SHA-256 con el archivo publicado y el certificado con el de la versión anterior. Eso comprueba la identidad del archivo, sin determinar la causa del aviso. Para investigar una clasificación errónea seguí la [guía de Google y su procedimiento de apelación](https://developers.google.com/android/play-protect/warning-dev-guidance?hl=es-419).

## Cambio de serie

El flujo conserva la serie 0.1 hasta que se decida lanzar la 1.0.0. Los actualizadores anteriores a 0.1.20 solo reconocen la serie 0.1. Para el salto de serie se puede instalar primero la última 0.1 o descargar la APK oficial nueva e instalarla sobre la anterior.

Anotá la versión de origen y destino, Android y dispositivo, pruebas ejecutadas y cualquier incidencia. Distinguí las verificaciones en emulador de las realizadas en un celular físico.
