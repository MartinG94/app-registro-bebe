# Registro Bebé

Diario para Android que funciona sin conexión en un solo celular. Permite registrar pecho, mamadera, extracción y pañal, y consultar la próxima ventana de toma desde el último fin real.

**[Descargar la última APK](https://github.com/MartinG94/app-registro-bebe/releases/latest/download/RegistroBebe.apk)** · [Ver versiones](https://github.com/MartinG94/app-registro-bebe/releases) · [Alcance y dominio](docs/alcance-y-dominio.md)

## Instalar y actualizar

1. En un celular con Android 8.0 o posterior, iniciá sesión en GitHub con una cuenta que tenga acceso a este repositorio privado.
2. Abrí el enlace de descarga y elegí `RegistroBebe.apk`. Si Android lo solicita, autorizá la instalación desde el navegador utilizado.
3. Para actualizar, instalá la nueva APK sobre la anterior. **No desinstales la app ni borres sus datos** si querés conservar el diario.

El diario y las copias locales funcionan sin internet ni cuentas. La descarga de una actualización requiere conexión. Para cambiar de celular, guardá una copia de seguridad y restaurala en el nuevo dispositivo. La app no sincroniza los celulares.

## Uso

- En **Hoy**, tocá el cuidado que quieras anotar. Podés usar el cronómetro para pecho o ingresar la hora manualmente. Si hubo pecho y mamadera, guardá dos tomas.
- En **Hoy → Banco de leche**, consultá los ml guardados en la heladera y el freezer. Podés filtrar los recipientes por ubicación y ver todos los movimientos.
- En **Plan**, elegí el tipo de cada toma. Las extracciones de media mañana y madrugada se registran u omiten por separado. Marcar «No se hizo» no agrega un registro al diario.
- En **Diario**, filtrá por cuidado y tocá un registro para editarlo o eliminarlo.
- En **Diario → Consulta**, revisá lo que querés preguntarle al pediatra y prepará un informe PDF.
- En **Calendario**, usá las flechas para cambiar de mes. Un punto bajo el número indica que hay registros. Tocá una fecha para ver sus cuidados y **Hoy** para volver al día actual.
- En **Datos** o desde **Hoy → Estadísticas**, consultá el gráfico diario y compará períodos de 7, 15 o 30 días.
- Desde el ícono de perfil en **Hoy** podés cambiar el intervalo, completar el perfil y activar avisos locales. Los horarios son orientativos. Android puede demorar las notificaciones.

### Banco de leche

1. Al registrar una **Extracción**, elegí **Heladera** o **Freezer**. Todo el volumen queda en un solo recipiente con la fecha y hora de fin de la extracción. Podés ponerle una etiqueta para identificarlo. **Uso inmediato** deja la extracción fuera del banco.
2. Para anotar una **Mamadera** de leche **Materna**, ingresá los ml tomados y activá **Usar leche del banco**. Elegí los recipientes que usaste. También podés tocar un recipiente y elegir **Usar en mamadera**.
3. Si elegiste varios, revisá los ml sugeridos en el orden de selección. Podés escribir una cantidad y dejar los demás campos vacíos para repartir el resto. Los ml se descuentan al guardar. Si corregís o eliminás la mamadera, se recalcula lo que queda en cada recipiente.

Por ejemplo, si tenés 120 ml en un frasco y 80 ml en una bolsa, podés registrar una sola mamadera de 130 ml con 70 ml del frasco y 60 ml de la bolsa. Quedarán 50 ml y 20 ml respectivamente.

Tocá un recipiente para trasladar todo el saldo a otra ubicación o descartar una parte o la totalidad. En **Movimientos** podés revisar los ingresos, las mamaderas, los traslados y los descartes. Desde ahí podés abrir incluso un recipiente vacío y deshacer su último traslado o descarte. La app lleva las cantidades y las fechas sin evaluar el estado de la leche ni calcular vencimientos.

**Al actualizar**, las extracciones anteriores quedan fuera del banco. Si todavía tenés toda la leche de una extracción, podés editarla y elegir su destino. Para agregar solo lo que te queda o cargar leche sin una extracción en el diario, usá **Cargar reserva**. Elegí una sola de estas opciones para cada recipiente y evitá contar la misma leche dos veces.

### Copias de seguridad

Entrá en **Hoy → Perfil y ajustes → Copias de seguridad**. Si editaste el perfil, guardá los ajustes antes de entrar.

1. Tocá **Crear copia**. Elegí una contraseña de al menos 8 caracteres y repetila. Guardala aparte. La app no puede recuperarla.
2. Tocá **Preparar copia** y después **Elegir dónde guardar**. Guardá el archivo `.rbb` en una carpeta del celular o en Google Drive si aparece en el selector de Android. Esperá el mensaje de confirmación. Si elegís Drive, verificá la subida desde Drive.
3. Conservá otra copia fuera del celular para poder recuperarla si perdés el equipo. Para comprobarla, abrila desde **Restaurar una copia**, ingresá la contraseña, tocá **Verificar copia** y cancelá al ver el resumen.

La copia incluye perfil, ajustes, plan, omisiones, registros, notas, marcas de consulta, fotos y el banco de leche con sus movimientos. Si hay una toma en curso, se conserva en pausa con el tiempo acumulado hasta la copia. La toma original continúa. Los informes PDF se pueden volver a generar desde el diario.

Desde la versión 0.1.9 podés abrir tanto las copias nuevas como las de la 0.1.8. **Restaurar una copia anterior al banco de leche deja el banco vacío**. Antes de confirmar, revisá también los ml de la copia y del celular.

**Para restaurar**, instalá la app en el celular de destino, abrí **Restaurar una copia**, elegí el archivo y verificá la contraseña. Revisá la fecha y las cantidades de registros y fotos. **Restaurar esta copia → Reemplazar** sustituye el diario completo del celular de destino. Si querés conservar lo que ya había, cancelá y hacé otra copia primero. El permiso de notificaciones y el widget se configuran en cada celular.

En **Recordatorio de copia** podés elegir cada 7 o 30 días y conceder el permiso de notificaciones. Se propone **No** al empezar. El aviso abre la pantalla de copias para que vos elijas la contraseña y el destino. No se hacen subidas automáticas.

### Estadísticas y evolución

Elegí la cantidad de días y usá las flechas junto a las fechas para recorrer períodos anteriores. Tocá el nombre del indicador o una fila de la comparación para cambiar el gráfico. Para consultar un día, tocá una barra, deslizá el dedo o usá las flechas inferiores. Tocá la fecha bajo el gráfico para abrir ese día en el calendario. Con **Atrás** volvés al gráfico.

La tabla compara los registros del período elegido con los de los días inmediatamente anteriores. Mirá **Días con datos** antes de comparar, sobre todo cuando una semana tiene menos anotaciones o incluye el día en curso. Un guion indica que faltan datos. La información se calcula en el celular.

- **Tomas** incluye pecho y mamadera por separado. Los ml tomados corresponden a las mamaderas. El intervalo medio se calcula desde el fin de una toma hasta el inicio de la siguiente.
- **Extracciones** muestra la cantidad de sesiones y los ml extraídos. Una extracción de 0 ml cuenta como sesión.
- **Pañales** cuenta cada cambio una vez. Un cambio con ambos contenidos aparece en los dos desgloses.

### Consulta pediátrica e informe PDF

Al crear o editar un cuidado, escribí tu pregunta en la nota y activá **Consultar al pediatra**. En **Diario → Consulta** vas a encontrar todos los pendientes con sus fechas, notas y fotos. Tocá una imagen para ampliarla. **Ya lo consulté** quita la marca y conserva el registro completo en el diario.

1. Tocá **Preparar informe PDF**. Se proponen los últimos 7 días y se amplía el período si hay pendientes más antiguos. También podés entrar por **Datos → PDF** para usar el período del gráfico.
2. Elegí **7, 15 o 30 días** o ajustá **Desde** y **Hasta**. El resumen incluye todos los cuidados registrados en esas fechas y los totales por día.
3. En **Detalle con notas**, elegí **Marcados** para incluir solo los pendientes, **Todos** para incluir cada cuidado o **Sin detalle** para omitir las notas y el detalle individual.
4. El nombre, la fecha de nacimiento y las fotos quedan fuera por defecto. Podés incluir el perfil y elegir fotos de a una, independientemente del detalle. Si cambiás el período, elegí las fotos de nuevo.
5. En **Vista previa**, revisá cada página antes de tocar **Guardar PDF** o **Compartir**. Android te permite elegir la carpeta o la aplicación de destino.

El PDF se genera en el celular, incluso sin conexión. Las notas y fotos que incluyas pueden contener datos personales. Las copias que guardes o compartas quedan fuera del diario y se conservan aunque luego cambies o borres los registros.

### Widget de Android

Desde **Hoy → Perfil y ajustes**, tocá **Agregar widget a la pantalla de inicio** y confirmá en Android. También podés mantener presionado un espacio libre de la pantalla de inicio y buscar **Registro Bebé** en **Widgets**.

El widget muestra la próxima ventana, el fin real de la última toma y la hora del último pañal. Durante una toma a pecho muestra el lado y el cronómetro, incluso en pausa. Tocá los horarios para volver a **Hoy** o **Pecho**, **Mamadera** o **Pañal** para abrir el formulario. Los horarios quedan visibles para quien vea la pantalla de inicio. El widget no muestra el nombre, las notas ni las fotos y funciona aunque desactives los avisos.

### Avisos interactivos

En **Perfil y ajustes**, activá **Avisos de tomas y extracciones**, concedé el permiso si Android lo solicita y guardá los ajustes. Desplegá la notificación para ver sus acciones.

- **Registrar** abre el cuidado del turno. Para una toma podés elegir pecho o mamadera. **Cronómetro** empieza la toma al tocar el lado inicial.
- Si también corresponde una extracción, aparecen **Toma** y **Extracción**. Para cronometrar desde un aviso combinado, elegí **Toma → Pecho → Registrar ahora**.
- **En 10 min** pospone el aviso sin mover el turno ni crear un registro. Si cambiás el horario, completás u omitís el turno o desactivás los avisos, se descarta el recordatorio que ya no corresponde. Android puede demorar la entrega.

### Adjuntar una foto

Al registrar un pañal u otro cuidado, elegí **Sacar foto** o **Galería** y guardá el registro. Podés agregar una foto después, incluso a una toma ya cronometrada. El ícono de imagen identifica los registros con foto. Abrí el registro y tocá la imagen para ampliarla.

Cada registro admite una foto. Podés reemplazarla o elegir **Quitar foto** y guardar los cambios. La app guarda una copia local privada sin los metadatos originales. Reemplazarla, quitarla o borrar el registro elimina esa copia. Si elegiste una imagen de la galería, el original queda intacto.

## Abrir en Android Studio

Abrí la carpeta raíz que contiene `settings.gradle.kts`. Usá el JDK 21, la plataforma Android 37.0 y Build Tools 36.0.0. Sincronizá Gradle y ejecutá el módulo `app`. El proyecto usa Kotlin, Jetpack Compose y SQLite.

Para validar en Windows, con el JDK y el SDK configurados, ejecutá lo siguiente en PowerShell.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

La APK de desarrollo queda en `app/build/outputs/apk/debug/app-debug.apk`. Usa el sufijo `.debug` y un diario independiente para no afectar la instalación de uso diario.

## Publicación

El [flujo de GitHub Actions](.github/workflows/android.yml) ejecuta pruebas, análisis, compilación y firma con cada envío a `main`. Si pasa las verificaciones, publica en GitHub Releases la APK y su SHA-256. El número de ejecución da la versión `0.1.N` y el código de versión `N`. La descarga estable apunta a la última publicación.

La firma usa los secretos del repositorio `REGISTRO_KEYSTORE` (PKCS12 en Base64, alias `registro`) y `REGISTRO_PASSWORD`. El flujo comprueba la huella del certificado antes de publicar. Conservá una copia segura de la clave y su contraseña fuera de Git. Cambiar de firma impide actualizar directamente las instalaciones anteriores.
