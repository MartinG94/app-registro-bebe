# Registro Bebé

Diario para Android que funciona sin conexión en un solo celular. Permite registrar pecho, mamadera, extracción, pañal, sueño, temperatura, síntomas, medicación, suplementos y vacunas. La próxima ventana de toma se calcula desde el último fin real.

**[Descargar la última APK](https://github.com/MartinG94/app-registro-bebe/releases/latest/download/RegistroBebe.apk)** · [Ver versiones](https://github.com/MartinG94/app-registro-bebe/releases) · [Alcance y dominio](docs/alcance-y-dominio.md)

## Instalar y actualizar

**Si Play Protect bloquea la instalación**, cancelala y mantené la protección activa. Anotá la versión, de dónde descargaste la APK y el texto del aviso, sin incluir datos del diario. [Google distingue el bloqueo de una solicitud de análisis](https://developers.google.com/android/play-protect/warning-dev-guidance?hl=es-419). El permiso de Android para instalar desde una fuente es otro paso independiente.

**Primera instalación o versión 0.1.10 y anteriores.** En Android 8.0 o posterior, [descargá la APK oficial](https://github.com/MartinG94/app-registro-bebe/releases/latest/download/RegistroBebe.apk) y abrila. El repositorio es público. Si Android lo solicita, autorizá la instalación desde el navegador que usaste. Instalá la APK sobre la anterior. **No desinstales la app ni borres sus datos** si querés conservar el diario.

**Desde la versión 0.1.11** podés actualizar desde la app. Si tenés entre la 0.1.11 y la 0.1.19, actualizá mientras la última publicación siga en la serie 0.1. La 0.1.20 incorpora el soporte para las series siguientes. Si salteaste la transición y tu versión anterior ya no reconoce la publicación, [descargá la APK oficial](https://github.com/MartinG94/app-registro-bebe/releases/latest/download/RegistroBebe.apk) e instalala sobre la actual. Conservá la app instalada y sus datos.

1. Entrá en **Hoy → Perfil y ajustes**. Debajo de **Copias de seguridad** vas a encontrar la versión instalada. Si cambiaste los ajustes, guardalos primero.
2. Tocá **Buscar actualizaciones**. La app consulta la última versión estable en GitHub únicamente cuando lo pedís. Podés saltear versiones intermedias.
3. Si hay una versión nueva, revisá el número y el tamaño. Tocá **Descargar** o elegí **Más tarde**. Se comprueban el tamaño, el SHA-256, la identidad de la aplicación, la versión y el certificado de firma.
4. Si ves **Abrir ajustes**, habilitá en Android **Permitir desde esta fuente** para Registro Bebé y volvé a la app. Este permiso es independiente del que usaste para instalar desde el navegador.
5. Tocá **Instalar** y confirmá la actualización en el instalador de Android. Podés cancelar y seguir usando la versión actual. Si Android cierra la app, abrila de nuevo y revisá la versión en **Perfil y ajustes**.

Si falla la búsqueda, revisá la conexión y probá más tarde. Si la APK no pasa las verificaciones, la app bloquea la instalación. También podés usar el enlace oficial de arriba. La app no envía registros, fotos ni copias al buscar o descargar una actualización.

El diario y las copias locales funcionan sin internet ni cuentas. La descarga de una actualización requiere conexión. Para cambiar de celular, guardá una copia de seguridad y restaurala en el nuevo dispositivo. La app no sincroniza los celulares.

## Primer inicio

Al crear un diario, elegí cómo empezar.

- **Empezar de cero** abre tres pasos. El nombre o apodo y la fecha de nacimiento son opcionales. Todas las funciones están activas y los avisos empiezan apagados. Podés ajustar el intervalo entre tomas y elegir avisos de tomas y extracciones, sueño y copias de seguridad.
- **Restaurar una copia** permite elegir un archivo `.rbb`, ingresar la contraseña y revisar su contenido antes de confirmar. Si cancelás, volvés a la bienvenida.
- **Ir directo a Hoy** abre el diario con la configuración predeterminada. Podés completar los datos más adelante.

Al finalizar elegí **Guardar y ver guía** o **Guardar e ir a Hoy**. Si ya usabas la app, al actualizar conservás tus preferencias y entrás como siempre. En **Hoy → Perfil y ajustes → Guía rápida** podés recorrer las secciones activas y abrir cualquiera de ellas.

## Uso

- En **Hoy**, tocá el cuidado que quieras anotar. Podés usar el cronómetro para pecho o ingresar la hora manualmente. Si hubo pecho y mamadera, guardá dos tomas.
- En **Hoy → Banco de leche**, consultá los ml guardados en la heladera y el freezer. Podés filtrar los recipientes por ubicación y ver todos los movimientos.
- En **Plan**, la tarjeta destacada indica la próxima toma. Después de la primera toma registrada, los horarios siguientes son estimaciones que se ajustan según el fin real de cada toma. Elegí el tipo en cada turno. Las extracciones se registran u omiten por separado. Marcar «No se hizo» no agrega un registro al diario.
- En **Diario**, buscá por texto o combiná filtros. Tocá un cuidado para editarlo o eliminarlo.
- En **Hoy → Consulta pediátrica** o **Diario → Consulta**, agregá observaciones con fotos, anotá preguntas, guardá respuestas y prepará un informe PDF.
- En **Calendario**, usá las flechas para cambiar de mes. Un punto bajo el número indica que hay registros. Tocá una fecha para ver sus cuidados y **Hoy** para volver al día actual.
- En **Datos** o desde **Hoy → Estadísticas**, consultá el gráfico diario y compará períodos de 7, 15 o 30 días.
- En **Datos → Peso y crecimiento**, registrá las medidas al nacer y en cada control. Podés consultar y corregir las mediciones en el historial o desde el calendario.
- Desde el ícono de perfil en **Hoy** podés cambiar el intervalo, completar el perfil y activar avisos locales. Los horarios son orientativos. Android puede demorar las notificaciones.

### Buscar en el Diario

Al abrir **Diario** ves los cuidados más recientes. Escribí una o varias palabras en **Buscar en el diario**. Podés buscar `vomito` para encontrar «Vómitos» o combinar el nombre de un medicamento con una palabra de la nota. La búsqueda funciona en el celular, sin conexión.

En **Filtros**, elegí el tipo de registro y el período. Podés usar **Hoy**, los últimos **7**, **15** o **30 días** o elegir **Desde** y **Hasta** por separado. Tocá **Aplicar filtros**.

- Para ver los pañales con fotos de los últimos 15 días, elegí **Pañal**, **15 días** y **Solo registros con fotos**.
- Para recuperar una indicación del pediatra, elegí **Con respuesta** y buscá una palabra de la consulta o la respuesta. **Pendientes** muestra lo que sigue marcado para consultar.
- Para ver las mamaderas de leche materna, elegí **Mamadera → Materna**. En **Medicación** podés separar las dosis administradas de las omitidas.

Con **Todos** también aparecen coincidencias en la agenda, los tratamientos, el crecimiento, las vacunas programadas, el carnet y los movimientos de leche. Se busca en las notas y los nombres de los PDF adjuntos. El contenido de fotos y archivos queda fuera de la búsqueda.

Los períodos incluyen ambas fechas. Para el sueño cuenta el día en que empezó el tramo y para los tratamientos, la fecha de inicio. El carnet sin fecha solo aparece sin período. Tocá un filtro aplicado para quitarlo o **Limpiar** para volver al diario completo.

### Seguridad y privacidad

El bloqueo viene desactivado. Para habilitarlo, entrá en **Hoy → Perfil y ajustes → Seguridad y privacidad**, activá **Bloqueo de la app**, elegí el plazo y tocá **Activar bloqueo**. Confirmá con Android. Si el celular todavía no tiene PIN, patrón ni contraseña, configurá primero el bloqueo de pantalla.

- Elegí **Inmediato**, **1 min**, **5 min** o **15 min** desde que dejás la app en segundo plano. La pantalla apagada y un inicio desde cero siempre requieren desbloqueo. Podés tocar **Bloquear ahora** en cualquier momento.
- Usá la huella, otra biometría fuerte compatible o la credencial del celular. Cualquier persona que pueda autenticarse con esos métodos podrá entrar. Android también verifica los cambios de plazo y la desactivación. Si cancelás, podés volver a tocar **Desbloquear**.
- El widget y los avisos conservan sus detalles y sus acciones. Abrir el diario desde ellos respeta el bloqueo. Los cronómetros y recordatorios siguen funcionando. La vista de apps recientes se protege y en Android 8 a 12 también se restringen las capturas dentro de la app.
- La app solo guarda la configuración de bloqueo en este celular. Si quitás el bloqueo de pantalla de Android, tenés que volver a configurarlo para entrar. Las copias `.rbb` tienen su propia contraseña. Al restaurar una copia se mantiene la configuración de acceso del celular de destino.

### Personalizar funciones

Entrá en **Hoy → Perfil y ajustes → Personalizar funciones**. Todas las opciones vienen seleccionadas. Desmarcá los accesos que no usás y tocá **Guardar selección**. Para recuperarlos juntos, elegí **Mostrar todas** y guardá.

- Ocultar un acceso cambia la interfaz y el widget. El **Diario** sigue disponible. Podés consultar los registros con sus fotos y notas, incluso en el calendario, las estadísticas y los informes PDF que uses.
- **Los avisos programados siguen activos.** Podés responder desde la notificación y terminar los cronómetros en curso. Para cambiar un aviso de medicación, volvé a mostrar la función y editá el tratamiento.
- **Manos libres** requiere **Pecho**. El **Plan** necesita **Pecho** o **Mamadera**. Si ocultás **Estadísticas**, el acceso a **Peso y crecimiento** pasa a **Hoy**.
- Las copias guardan todo el diario y la selección de funciones. Al importar una copia anterior a esta opción se muestran todos los accesos.

### Personalizar inicio

Entrá en **Hoy → Perfil y ajustes → Personalizar inicio** o en **Hoy → Más opciones → Personalizar inicio**.

- En **Apartados**, subí y bajá las tarjetas con las flechas. Desmarcá las que quieras ocultar solo en Hoy. Los cronómetros de pecho y sueño en curso quedan arriba hasta que los cierres.
- En **Favoritos**, elegí hasta cuatro accesos y ordenalos con las flechas. Si ya tenés cuatro, tocá la **×** de uno para dejar lugar y elegí otro de la lista. Por ejemplo, podés cambiar Extracción por Agenda médica.
- Tocá **Guardar inicio** para aplicar los cambios. Para volver al diseño inicial, tocá **Restablecer diseño original** y después **Guardar inicio**.

En **Más opciones** encontrás las demás funciones activas, incluso si ocultaste todos los apartados. La selección de funciones, los avisos, el widget y los registros se mantienen. Las copias de seguridad incluyen el diseño de Hoy.

En pantallas angostas o con letra grande, **Más opciones** puede aparecer como **Más** y **Manos libres** como un ícono de ondas de voz. En el Diario, la hora pasa debajo del título para dejar más espacio a las notas.

### Agenda médica

Entrá en **Hoy → Agenda médica**. También podés elegir un día en **Calendario** y tocar **Agregar turno este día**.

1. En **Profesionales**, guardá nombre, especialidad, lugar y teléfono. Es opcional. Si cambia el consultorio, los turnos ya guardados conservan los datos anteriores.
2. En **Turnos → Nuevo turno**, elegí **Consulta** o **Estudio**, escribí el motivo y elegí día y hora. Podés seleccionar un profesional y ajustar la dirección para esa visita.
3. Para recibir un único recordatorio, activá **Recibir un aviso** y elegí día y hora hasta el momento del turno. Android puede demorar la notificación. Al tocarla se abre el detalle.
4. En **Vincular pendientes**, seleccioná preguntas, observaciones y registros marcados para consultar. Al guardar una respuesta, también la vas a ver en el historial de Consulta pediátrica.
5. Guardá notas, fotos y archivos en **Orden y preparación** y, por separado, en **Resultados** o **Indicaciones de la visita**. Los PDF se copian al celular y se pueden ampliar sin conexión. Se admiten varios, de hasta 8 MB cada uno, sin contraseña.
6. Cuando pase la hora, tocá **Marcar como realizado**. Hasta entonces el turno sigue pendiente. Podés reprogramarlo o cancelarlo. Los realizados y cancelados quedan en **Historial**.

El calendario marca con un cuadrado los turnos pendientes y realizados. Si ocultás la función, podés consultar todo en **Diario → Agenda médica**. Los avisos se mantienen activos.

### Temperatura y síntomas

En **Hoy**, tocá **+** junto a **Temperatura y síntomas** para registrar un control. Revisá la fecha y la hora. Podés anotar solo la temperatura, solo los síntomas o ambos.

- Para la temperatura en °C usá coma o punto y hasta dos decimales, por ejemplo `37,2`. Podés indicar dónde la mediste.
- Marcá uno o varios síntomas o escribí otros. Podés agregar una nota, varias fotos y una marca para consultar al pediatra.
- **Vincular dosis o vacuna** permite elegir una administración o una vacuna aplicada por nombre o fecha. Si la eliminás o la dosis se corrige a omitida, el control se conserva sin ese vínculo.
- Tocá la tarjeta de **Temperatura y síntomas** para ver la evolución. Elegí **Hoy**, **7 días**, **30 días** o **Todo**. Con dos mediciones aparece el gráfico. Tocá un punto para consultar su valor, fecha, hora y lugar de medición. La cronología muestra también los síntomas sin temperatura y permite mostrar u ocultar medicación y vacunas.
- En **Diario → Temperatura y síntomas** podés consultar y corregir registros aunque ocultes el acceso en Ajustes. En el PDF, **Incluir temperatura y síntomas** agrega los controles del período, sus notas y el gráfico cuando hay dos o más mediciones. Un vínculo aparece si también incluís el registro relacionado del período. Las fotos y respuestas se eligen aparte.

Los controles se guardan en las copias de seguridad. La app no programa avisos de temperatura, interpreta valores ni determina la causa de los síntomas.

### Vacunación

Entrá en **Hoy → Vacunación**.

- En **Dosis**, tocá **Registrar vacuna aplicada** y copiá del carnet el nombre y la fecha real. Podés agregar dosis o refuerzo, lote, lugar, nota, varias fotos y una marca para consultar al pediatra.
- En **Programar una dosis**, elegí la fecha prevista y, si querés, un único día y hora para el aviso. Android puede demorarlo. Tocá **Editar** para cambiar o quitar la fecha. Al recibir la vacuna, usá **Registrar aplicación** en la fecha programada y revisá los datos antes de guardar.
- En **Calendario**, el círculo vacío señala una vacuna programada y el punto lleno indica registros. Solo las aplicaciones confirmadas se agregan al diario y a **Incluir vacunación** en el informe PDF.
- En **Carnet**, guardá fotos de las páginas completas. Este álbum es independiente de las fotos de cada dosis. Para el PDF elegís cada imagen por separado.
- En **Guía argentina** podés consultar sin conexión un resumen del [Calendario Nacional de Vacunación 2026](https://www.argentina.gob.ar/salud/vacunas) hasta los 11 años. Para verificar cambios o dosis pendientes, consultá el sitio oficial o el vacunatorio. La app no calcula el esquema de tu bebé.

Si ocultás el acceso, en **Diario → Vacunación** siguen disponibles las aplicaciones, las fechas programadas y el álbum. Los avisos siguen activos.

### Medicamentos y suplementos

Entrá en **Hoy → Medicamentos y suplementos**. Copiá el nombre, la dosis y la unidad de la indicación profesional. La app no calcula dosis ni recomienda cómo actuar si falta una.

- **Dosis puntual** guarda una administración sin asociarla a un tratamiento. Si corresponde a un horario programado, registrala desde la tarjeta de ese tratamiento.
- **Nuevo tratamiento** permite elegir uno o varios horarios diarios o un intervalo en horas enteras. Elegí el inicio y, si corresponde, el último día inclusive. En **Editar** podés cambiar las indicaciones, activar los avisos o finalizar el tratamiento. Los registros anteriores conservan sus datos.
- **Horario original** mantiene la secuencia prevista. **Hora real** cuenta el intervalo desde la última administración confirmada. Si el horario está pendiente, la app espera que lo revises. Al confirmar una omisión, busca el siguiente horario de la secuencia prevista.
- **Administrado** abre la confirmación. Verificá el nombre, la dosis administrada con su unidad y la hora real antes de guardar. **Omitir** pide confirmación y deja constancia de la omisión. Podés agregar una nota, una foto y marcar el registro para consultar al pediatra.
- **Posponer 10 min** mueve solo el aviso. Las notificaciones se activan por tratamiento y Android puede demorarlas. Los avisos fijos muestran el horario pendiente más reciente. El paso del tiempo no genera registros.

En **Historial**, **Diario → Medicación** o **Calendario**, tocá un registro para corregirlo o eliminarlo. En el informe PDF, **Incluir medicamentos y suplementos** agrega las administraciones y omisiones del período con sus notas. Las respuestas y las fotos se eligen aparte.

### Sueño

1. En **Hoy**, tocá **Se durmió**. El cronómetro continúa al cerrar la app y puede funcionar junto al de pecho. La app sugiere **Siesta** de 07:00 a 18:59 y **Noche** el resto del día. Podés cambiarlo en **Sueño → Corregir horario o tipo**.
2. Tocá **Se despertó** para guardar el tramo. Si vuelve a dormir, tocá otra vez **Se durmió**. La app agrupa los tramos nocturnos de mediodía a mediodía y descuenta el tiempo despierto. Cuenta un despertar cuando el bebé vuelve a dormir esa noche.
3. Para anotar un sueño pasado, entrá en **Sueño**, elegí el día y tocá **Carga manual**. Podés corregir o borrar un registro tocándolo. Si durmió de 22:00 a 02:00, el diario conserva un tramo de cuatro horas y el calendario suma dos a cada día.

En **Sueño**, tocá una fila de la rutina para ver los horarios de sueño, pecho, mamadera o pañal. El resumen de 7, 15 o 30 días muestra el promedio por día con registros, el tramo más largo, las siestas y los despertares. Solo suma tramos terminados.

### Cronómetros con el celular bloqueado

- **Pecho** mantiene la pantalla encendida durante la toma mientras usás la app. Al pausar, finalizar o descartar vuelve el apagado normal. En **Manos libres** la pantalla sigue encendida incluso en pausa para poder dar comandos.
- **Sueño** permite el apagado automático. Activá **Sueño → Aviso de sueño** para ver su cronómetro en el bloqueo. Los dos cronómetros pueden funcionar a la vez.

Bloqueá el celular con el botón de encendido. Al volver a encender la pantalla, podés consultar los avisos silenciosos sin desbloquearlo. El de pecho muestra el lado y el tiempo total de ambos lados. Al pausar queda fijo y al reanudar descuenta la pausa. Tocá el aviso para volver a los controles. Si protegiste el diario, se mantiene el desbloqueo habitual.

Si Android te pide permiso para mostrar notificaciones al iniciar una toma, elegí **Permitir** para ver el reloj. Si lo rechazaste, usá **Activar aviso en pantalla de bloqueo** en la tarjeta de pecho. Cualquiera que vea esa pantalla podrá leer el aviso.

En equipos compatibles, la app solicita una actualización en vivo. Android decide qué avisos destacar. Si hay dos cronómetros, uno puede quedar resumido en un ícono. Desplegá las notificaciones para ver ambos o revisá en Android si se muestran los avisos silenciosos en el bloqueo.

### Toma a pecho con manos libres

1. En Android, instalá o activá [Acceso por voz de Google](https://support.google.com/accessibility/android/answer/6151854?hl=es-419) en español. Iniciá Acceso por voz y abrí **Hoy → Manos libres**. También podés decir «Presionar manos libres» desde Hoy.
2. Decí **«Presionar pecho izquierdo»** o **«Presionar pecho derecho»**. El cronómetro se inicia en ese lado para el próximo turno.
3. Usá **«Presionar pausar»**, **«Presionar reanudar»** o **«Presionar cambiar lado»**. Para terminar, decí **«Presionar finalizar y guardar»**. La app vuelve a Hoy.

Durante este modo la pantalla permanece encendida. Si salís, la toma continúa y podés controlarla desde Hoy. Los botones también funcionan al tacto. Registro Bebé no pide permiso de micrófono ni recibe audio. El reconocimiento depende de Acceso por voz, del idioma y del dispositivo. El diario y el cronómetro funcionan sin conexión.

### Peso y crecimiento

1. Tocá **Al nacer** para anotar las medidas de nacimiento. Si falta la fecha de nacimiento, la fecha que elijas se guardará también en el perfil. Para las demás fechas, tocá **Nuevo control**.
2. Completá al menos una medida. El peso se ingresa en gramos enteros y se muestra también en kilos. Por ejemplo, **3250 g** equivalen a **3,250 kg**. La talla y el perímetro cefálico se ingresan en centímetros con hasta un decimal. Indicá si la talla se midió con el bebé acostado o de pie. Si no lo sabés, elegí **No sé**.
3. Guardá un control por fecha. Tocá una fila de **Historial de controles** para completar una medida, corregirla o eliminar el control. El calendario marca los días con mediciones.
4. Seleccioná **Peso**, **Talla** o **Perímetro**. La tarjeta muestra la última medición disponible de ese tipo y la diferencia con la anterior. Si hay una medida del día de nacimiento, también se muestra. Tocá un punto del gráfico o usá las flechas para consultar otra fecha.

**Curvas de la OMS** es opcional. Para activarlas, indicá la fecha de nacimiento, confirmá que el bebé nació a término y elegí la tabla de niña o niño. Para desactivarlas, desmarcá la opción y guardá. Las medidas se conservan. La app no calcula edad corregida por prematuridad.

La línea con puntos muestra las mediciones y las otras tres líneas representan los percentiles 3, 50 y 97. El percentil de cada control se redondea al entero más cercano. Fuera del intervalo de P1 a P99 se muestra «< P1» o «> P99». La app compara cada medida con la tabla de su edad en días. Si la talla se midió en una posición distinta de la usada en la tabla o se desconoce la posición, se conserva el valor registrado y se omite ese percentil. Consultá la evolución con pediatría.

Las referencias de [peso](https://www.who.int/tools/child-growth-standards/standards/weight-for-age), [longitud y talla](https://www.who.int/tools/child-growth-standards/standards/length-height-for-age) y [perímetro cefálico](https://www.who.int/tools/child-growth-standards/standards/head-circumference-for-age) de la OMS se incluyen en la APK. Los cálculos se hacen en el celular, sin conexión.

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

La copia incluye perfil, ajustes, plan, omisiones, registros, notas, marcas de consulta, preguntas, respuestas, observaciones con todas sus fotos, controles de crecimiento, preferencias de las curvas y el banco de leche con sus movimientos. Si hay una toma en curso, se conserva en pausa con el tiempo acumulado hasta la copia. La toma original continúa. Los informes PDF se pueden volver a generar desde el diario.

La copia también incluye el sueño, los tratamientos, la medicación, las vacunas, las fechas programadas, las fotos del carnet, los controles de temperatura y síntomas y la agenda médica con profesionales, fotos y PDF. Al restaurar, revisá las administraciones posteriores a la copia y los avisos. Se reprograman solo los avisos futuros de vacunación y turnos médicos. Si había un tramo de sueño en curso, tocá **Revisar** y confirmá la hora del despertar. La app lee copias desde la versión 0.1.8. **Restaurar una copia antigua reemplaza todos los datos**, incluidos los registros que todavía no existían en esa versión. Revisá el resumen de ambos diarios antes de confirmar.

**Para restaurar**, instalá la app en el celular de destino, abrí **Restaurar una copia**, elegí el archivo y verificá la contraseña. Revisá la fecha y las cantidades de registros y fotos. **Restaurar esta copia → Reemplazar** sustituye el diario completo del celular de destino. Si querés conservar lo que ya había, cancelá y hacé otra copia primero. El permiso de notificaciones y el widget se configuran en cada celular.

En **Recordatorio de copia** podés elegir cada 7 o 30 días y conceder el permiso de notificaciones. Se propone **No** al empezar. El aviso abre la pantalla de copias para que vos elijas la contraseña y el destino. No se hacen subidas automáticas.

### Estadísticas y evolución

Elegí la cantidad de días y usá las flechas junto a las fechas para recorrer períodos anteriores. Tocá el nombre del indicador o una fila de la comparación para cambiar el gráfico. Para consultar un día, tocá una barra, deslizá el dedo o usá las flechas inferiores. Tocá la fecha bajo el gráfico para abrir ese día en el calendario. Con **Atrás** volvés al gráfico.

La tabla compara los registros del período elegido con los de los días inmediatamente anteriores. Mirá **Días con datos** antes de comparar, sobre todo cuando una semana tiene menos anotaciones o incluye el día en curso. Un guion indica que faltan datos. La información se calcula en el celular.

- **Tomas** incluye pecho y mamadera por separado. Los ml tomados corresponden a las mamaderas. El intervalo medio se calcula desde el fin de una toma hasta el inicio de la siguiente.
- **Extracciones** muestra la cantidad de sesiones y los ml extraídos. Una extracción de 0 ml cuenta como sesión.
- **Pañales** cuenta cada cambio una vez. Un cambio con ambos contenidos aparece en los dos desgloses.

### Consulta pediátrica e informe PDF

Entrá desde **Hoy → Consulta pediátrica** o **Diario → Consulta**.

- En **Observación**, anotá qué te llamó la atención, sacá una o varias fotos o elegilas de la galería. Se puede guardar solo texto o solo fotos. Revisá la fecha y la hora. Tocá una imagen para ampliarla.
- En **Pregunta**, anotá una duda sin asociarla a otro cuidado. También podés activar **Consultar al pediatra** al registrar una toma, una extracción o un pañal.
- En **Pendientes**, tocá **Anotar respuesta** y guardá lo que respondió el pediatra y cuándo. En **Historial** podés editar la respuesta o volver a consultar. Cada registro tiene una respuesta editable. Para conservar otra respuesta por separado, creá otra pregunta.
- **Ya lo consulté** quita la marca sin borrar el registro. Las preguntas y observaciones quedan en **Historial**, en el filtro **Pediatría** del diario y en el calendario.

Para preparar el informe, seguí estos pasos.

1. Tocá **Preparar informe PDF**. Se proponen los últimos 7 días y se amplía el período si hay pendientes más antiguos. También podés entrar por **Datos → PDF** para usar el período del gráfico.
2. Elegí **7, 15 o 30 días** o ajustá **Desde** y **Hasta**. El resumen incluye tomas, extracciones y pañales. Activá **Incluir sueño** para sumar los totales diarios y los despertares. Los tramos individuales siguen la selección de detalle según su fecha de inicio.
3. En **Detalle de cuidados**, elegí **Marcados**, **Todos** o **Sin detalle** para las tomas, extracciones y pañales. Activá **Incluir preguntas y observaciones** para sumar todas las del período. **Incluir respuestas** agrega las respuestas de los registros elegidos, incluso si fueron posteriores. Cada foto se selecciona por separado.
4. Marcá **Incluir crecimiento** para agregar las fechas y medidas del período, incluso si solo hay controles de crecimiento. Cada variación compara con la medición anterior de ese tipo dentro del período. El PDF omite las curvas y los percentiles. El nombre, la fecha de nacimiento y las fotos quedan fuera por defecto. Si cambiás el período, elegí de nuevo las fotos y el crecimiento.
5. En **Vista previa**, revisá cada página antes de tocar **Guardar PDF** o **Compartir**. Android te permite elegir la carpeta o la aplicación de destino.

El PDF se genera en el celular, incluso sin conexión. Las notas y fotos que incluyas pueden contener datos personales. Las copias que guardes o compartas quedan fuera del diario y se conservan aunque luego cambies o borres los registros.

### Widget de Android

Desde **Hoy → Perfil y ajustes**, tocá **Agregar widget a la pantalla de inicio** y confirmá en Android. También podés mantener presionado un espacio libre de la pantalla de inicio y buscar **Registro Bebé** en **Widgets**.

El widget muestra la próxima ventana, el fin real de la última toma y la hora del último pañal. Durante una toma a pecho muestra el lado y el cronómetro, incluso en pausa. **Sueño** muestra el tiempo en curso y abre los controles. Tocá los horarios para volver a **Hoy** o **Pecho**, **Mamadera** o **Pañal** para abrir el formulario. Los horarios quedan visibles para quien vea la pantalla de inicio. El widget no muestra el nombre, las notas ni las fotos y funciona aunque desactives los avisos.

### Avisos interactivos

En **Perfil y ajustes**, activá **Avisos de tomas y extracciones**, concedé el permiso si Android lo solicita y guardá los ajustes. Desplegá la notificación para ver sus acciones.

- **Registrar** abre el cuidado del turno. Para una toma podés elegir pecho o mamadera. **Cronómetro** empieza la toma al tocar el lado inicial.
- Si también corresponde una extracción, aparecen **Toma** y **Extracción**. Para cronometrar desde un aviso combinado, elegí **Toma → Pecho → Registrar ahora**.
- **En 10 min** pospone el aviso sin mover el turno ni crear un registro. Si cambiás el horario, completás u omitís el turno o desactivás los avisos, se descarta el recordatorio que ya no corresponde. Android puede demorar la entrega.

### Adjuntar una foto

Al registrar un pañal u otro cuidado, elegí **Sacar foto** o **Galería** y guardá el registro. Podés agregar una foto después, incluso a una toma ya cronometrada. El ícono de imagen identifica los registros con foto. Abrí el registro y tocá la imagen para ampliarla.

Cada toma, extracción, pañal, tramo de sueño o registro de medicación admite una foto. Las observaciones, los controles de temperatura y síntomas y las vacunas aplicadas admiten varias. Podés quitarlas por separado y guardar los cambios. La app guarda una copia local privada sin los metadatos originales. Reemplazarla, quitarla o borrar el registro elimina esa copia. Si elegiste una imagen de la galería, el original queda intacto.

## Abrir en Android Studio

Abrí la carpeta raíz que contiene `settings.gradle.kts`. Usá el JDK 21, la plataforma Android 37.0 y Build Tools 36.0.0. Sincronizá Gradle y ejecutá el módulo `app`. El proyecto usa Kotlin, Jetpack Compose y SQLite.

Para validar en Windows, con el JDK y el SDK configurados, ejecutá lo siguiente en PowerShell.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

La APK de desarrollo queda en `app/build/outputs/apk/debug/app-debug.apk`. Usa el sufijo `.debug` y un diario independiente para no afectar la instalación de uso diario. La actualización desde GitHub requiere la aplicación con la firma oficial.

Con un emulador de prueba conectado, ejecutá `.\gradlew.bat connectedDebugAndroidTest`. Las [pruebas de integración](app/src/androidTest/java/com/marting94/registrobebe/JournalStoreTest.kt) usan una carpeta temporal por caso para verificar SQLite, migraciones, cronómetros, adjuntos y restauraciones. GitHub Actions compila esas pruebas. La ejecución en Android se hace por separado.

La [guía de revisión de estabilidad](docs/revision-estabilidad.md) reúne los pasos para comprobar interrupciones, actualizaciones, avisos y bloqueo antes de la 1.0.0.

## Publicación

El [flujo de GitHub Actions](.github/workflows/android.yml) ejecuta pruebas, análisis, compilación y firma con cada envío a `main`. Publica la APK y su SHA-256 tras comprobar el paquete, la versión y el certificado. Las publicaciones [esperan en orden](https://docs.github.com/en/actions/how-tos/write-workflows/choose-when-workflows-run/control-workflow-concurrency) para evitar que dos ejecuciones elijan la misma versión.

El código interno de Android (`versionCode`) sigue el [número de ejecución](https://docs.github.com/en/actions/reference/workflows-and-actions/variables) del flujo. El [cálculo de la versión visible](tools/release_version.py) usa `SERIES` del flujo y las publicaciones estables.

- Dejá `SERIES: "0.1"` para mantener `0.1.N` con el código `N` que esperan las instalaciones anteriores.
- Para lanzar la 1.0.0, cambiá únicamente `SERIES` a `"1.0"` en el flujo. El primer envío de la serie se publica como `1.0.0`, el siguiente como `1.0.1` y así sucesivamente. Android conserva la secuencia de códigos entre series.
- Para probar estas reglas localmente, ejecutá `python -B -m unittest discover -s tools -p "test_release_version.py"` y `.\gradlew.bat testDebugUnitTest`.

El actualizador lee [la última publicación estable de GitHub](https://docs.github.com/en/rest/releases/releases#get-the-latest-release). Mantené la etiqueta `vX.Y.Z`, el archivo `RegistroBebe.apk`, su [rótulo de descarga](https://cli.github.com/manual/gh_release_create) `RegistroBebe.apk · compilación N` y su campo `digest` con SHA-256. La app usa ese rótulo para conocer el código antes de descargar y después lo comprueba contra el manifiesto firmado. Solo la serie 0.1 admite publicaciones antiguas sin rótulo.

La firma usa los secretos del repositorio `REGISTRO_KEYSTORE` (PKCS12 en Base64, alias `registro`) y `REGISTRO_PASSWORD`. El flujo comprueba la huella del certificado antes de publicar. Conservá una copia segura de la clave y su contraseña fuera de Git. Cambiar de firma impide actualizar directamente las instalaciones anteriores.
