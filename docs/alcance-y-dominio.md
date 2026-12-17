# Registro Bebé · Alcance y modelo de dominio

## 1. Para qué sirve

La persona que cuida al bebé necesita anotar qué pasó, consultar la última toma y organizar las próximas horas. Puede hacerlo con una mano, de madrugada o sin señal. La primera versión funciona en **un celular Android, para un bebé, sin cuenta y sin conexión**.

La pregunta principal al abrir la app es «¿Cuándo terminó de comer y cuándo toca la próxima toma?». El diario muestra lo ocurrido. El plan muestra horarios orientativos que se ajustan al registrar lo que pasó. Una estimación nunca cuenta como un cuidado realizado.

## 2. Fuentes y decisiones

| Fuente | Aporte |
| --- | --- |
| F1 · Pedido inicial | Registrar tomas, extracciones y cambios de pañal. La visión original incluye web y celular. |
| F2 · Delimitación inicial | Un bebé, trabajo sin conexión, cronómetro, último pecho, tipos de leche y registro manual. |
| F3 · Relato de la usuaria | Registrar el fin real, indicar si se realizó un turno y recalcular los siguientes. La primera idea vinculaba una extracción previa a cada mamadera. |
| F4 · Ficha de seguimiento aportada, pág. 1 | Cronograma orientativo de nueve turnos, intervalo de 2 h 30 a 3 h y tres extracciones asociadas. |
| F4 · Pág. 2 | Horarios, cantidades, duración, observaciones y detalles de los pañales. |
| F5 · Decisiones del propietario durante la revisión | Entregas por etapas, elección manual del tipo, cálculo desde el fin, omisiones, extracciones independientes, campos opcionales, avisos y publicación. Prevalecen sobre los supuestos iniciales. |
| F6 · Ampliación del diario | Consultar un calendario por mes y día, y documentar un cuidado, en particular un pañal, con una foto. |
| F7 · Accesos desde Android | Consultar horarios y abrir cuidados desde un widget e interactuar con los avisos del plan. |
| F8 · Estadísticas y evolución | Ver la actividad por día y comparar períodos de 7, 15 o 30 días. La evaluación describe diferencias entre registros, sin interpretar la salud del bebé. |
| F9 · Consulta pediátrica e informes | Reunir registros para una consulta y generar un PDF del período elegido. |
| F10 · Copias de seguridad | Conservar el diario con fotos y ajustes en un archivo protegido por contraseña. Permitir restaurarlo en otro celular y programar recordatorios. |
| F11 · Banco de leche materna | Guardar todo el volumen de una extracción en un solo destino. Elegir los recipientes usados en cada mamadera y descontar los ml al guardar. |

La ficha es una referencia personal para organizar horarios. El original y sus datos identificatorios quedan fuera del repositorio. Las metas impresas y los consejos clínicos no se convierten en diagnósticos, límites ni alertas de salud.

## 3. Qué incluye la primera versión

| Tarea | Comportamiento esperado |
| --- | --- |
| Abrir **Hoy** | Consultar la próxima ventana, el tiempo desde el fin de la última toma, el último pecho, la extracción pendiente y los registros recientes. Empezar sin completar el perfil. |
| Registrar **Pecho** | Elegir izquierdo o derecho. Iniciar, pausar, reanudar, cambiar de lado y finalizar. Recuperar el cronómetro al volver. También se puede cargar a mano, con un cambio de lado. |
| Registrar **Mamadera** | Elegir leche materna o fórmula, ingresar los ml tomados y confirmar inicio y fin. Si también hubo pecho, guardar dos tomas. |
| Registrar **Extracción** | Indicar izquierdo, derecho o ambos, inicio, fin y volumen total en ml. Puede vincularse a un turno o quedar libre. Se admite registrar 0 ml. |
| Abrir **Banco de leche** desde **Hoy** | Consultar los ml por ubicación y los recipientes ordenados por fecha de extracción. Cargar una reserva, preparar el registro de una mamadera, trasladar un recipiente, descartar leche o consultar los movimientos. |
| Registrar **Pañal** | Elegir pis, caca o ambos. Fecha y hora editables. Color, consistencia y nota opcionales. |
| Consultar el **Diario** | Ver los eventos en orden inverso de inicio real, filtrarlos por tipo y abrir uno para corregirlo o eliminarlo con confirmación. Todos admiten una nota. |
| Consultar **Calendario** | Recorrer los meses, identificar los días con registros y seleccionar una fecha para ver, corregir o eliminar sus eventos. |
| Consultar **Datos** | Elegir un período y un indicador, recorrer el gráfico diario, abrir el calendario en el día elegido y comparar dos períodos de la misma duración. |
| Preparar la **Consulta** | Marcar un cuidado al crearlo o editarlo. Desde el Diario, repasar todos los pendientes con sus notas y fotos, abrirlos para corregirlos o quitarles la marca. |
| Generar un **informe PDF** | Entrar desde Consulta o Datos. Elegir fechas, detalle, perfil y fotos. Revisar las páginas, ampliarlas y guardar o compartir el archivo desde Android. |
| Adjuntar una foto | Tomar una foto con la cámara o elegir una de la galería. Verla ampliada, cambiarla o quitarla al editar. Se puede guardar el cuidado sin foto. |
| Consultar el **Plan** | Elegir pecho o mamadera por turno, registrar una acción, marcarla como omitida o consultar las próximas ventanas. La extracción tiene su propio estado. |
| Configurar | Nombre o apodo, fecha de nacimiento, intervalo mínimo y máximo, y notificaciones locales opcionales. Sin permiso siguen disponibles el indicador y el registro. |
| Abrir **Copias de seguridad** | Desde Perfil y ajustes, crear una copia cifrada, verificarla y restaurarla en este u otro celular. Elegir una ubicación con el selector de Android, incluido Google Drive si está disponible. |
| Usar el **widget** | Ver próxima toma o cronómetro, fin de la última toma y último pañal. Abrir Hoy, Pecho, Mamadera o Pañal. Se agrega desde Android o desde los ajustes si el sistema lo admite. |
| Responder a un **aviso** | Abrir el turno para registrar la toma o la extracción. Si el aviso es solo de toma, elegir el pecho inicial desde Cronómetro. Posponer el aviso 10 minutos. |

El resumen de **Hoy** cuenta tomas, ml extraídos y cambios iniciados en el día calendario local. Un pañal con pis y caca cuenta como un cambio. Una toma que cruza la medianoche pertenece al día en que empezó. Su fin conserva la fecha del día siguiente.

El diario se guarda en el celular. Descargar otra APK no transfiere el diario. Desinstalar o borrar los datos de la aplicación elimina los registros locales. Una copia `.rbb` permite recuperarlos hasta el momento en que se creó. Un PDF sirve para consultar los datos incluidos.

### Más adelante

- Web y sincronización entre dispositivos. Cada cuidador tendrá su propia cuenta y figurará por nombre en el registro. Habrá que definir invitaciones, permisos, conflictos y el tratamiento de las correcciones y bajas sin conexión.
- Quedan fuera de esta entrega el cálculo de vencimientos, peso y crecimiento, objetivos clínicos, sueño, medicación, otros cuidados, múltiples bebés y uso institucional.

## 4. Cómo se calcula el plan

### La ficha como punto de partida

Se conserva la posición de cada turno aunque cambie su hora. La columna de la ficha sirve para reconocer el turno original. La persona elige el tipo de cada toma en la app.

| Hora de referencia | Toma en la ficha | Extracción asociada |
| --- | --- | --- |
| 08:00 | Pecho | — |
| 10:30 | Pecho | 10–15 min |
| 13:00–13:30 | Pecho | — |
| 16:00 | Pecho | — |
| 18:30–19:00 | Pecho | — |
| 21:00 | Pecho | — |
| 23:30 | Pecho, fin aproximado a medianoche | — |
| 02:30 del día siguiente | Mamadera | Doble, 15–20 min |
| 05:00–05:30 del día siguiente | Mamadera | Doble, 15–20 min |

Los turnos de las 10:30, 02:30 y 05:00 tienen una extracción simultánea que se desplaza con su toma. Cambiar el tipo de toma mantiene esa asociación. Una mamadera elegida en otro horario no agrega una extracción automática. Cada acción se registra o se omite por separado. Siempre se puede anotar una extracción libre.

### Reglas y ejemplos

| Regla | Criterio verificable | Fuente |
| --- | --- | --- |
| RN-01 | La toma finalizada con el fin real más reciente determina la siguiente ventana. Agregar, corregir o eliminar una toma vuelve a evaluar cuál es la última. Pañales y extracciones no desplazan el plan. | F3, F5 |
| RN-02 | Próxima ventana = fin real + intervalo mínimo hasta fin real + intervalo máximo. Los valores iniciales son 150 y 180 minutos y se pueden cambiar. | F4 pág. 1, F5 |
| RN-03 | Solo las tres posiciones de referencia incluyen extracción. El estado y volumen de esa extracción son independientes de la toma. Reemplaza la regla inicial de extracción previa a toda mamadera. | F4 pág. 1, F5 |
| RN-04 | Un turno está pendiente, cumplido con un registro vinculado u omitido explícitamente. «No se hizo» avanza al siguiente turno sin crear un evento ni modificar el último fin real. El mero paso del tiempo no confirma ni omite. | F3, F5 |
| RN-05 | El último pecho corresponde al último tramo cerrado de la toma a pecho finalizada más reciente. Las pausas no suman duración activa. Una mamadera posterior conserva ese dato. | F2 |
| RN-06 | Cada toma tiene una sola modalidad. La mamadera requiere tipo de leche y volumen mayor que cero. Los ml extraídos se informan aparte. | F2, F5 |
| RN-07 | La hora del evento se puede corregir o cargar a posteriori. Si se vinculó a un turno, la ventana prevista queda separada de las horas reales. | F2, F3 |
| RN-08 | Fin igual o posterior al inicio, con fecha completa. Los tramos de pecho se ordenan sin superponerse. Un cronómetro en curso no cuenta como toma finalizada. | Derivada de F2 y F3 |
| RN-09 | Crear, corregir, borrar, consultar y calcular funcionan sin conexión. La propagación entre dispositivos se difiere a la etapa web. | F2, F5 |
| RN-10 | Los avisos son opcionales. Se solicita permiso al activarlos. Las acciones simultáneas comparten aviso y el plan se actualiza con los cambios. | F5 |
| RN-11 | Un día se marca si existe al menos un evento real cuyo inicio corresponda a esa fecha local. Los turnos pendientes, las omisiones y el cronómetro sin finalizar no cuentan. Al cambiar de fecha o borrar el último evento se actualizan las marcas. | F6, derivada de RN-07 y RN-08 |
| RN-12 | Se admite una foto opcional por evento. Cancelar una captura o descartar una edición conserva la foto anterior. Al guardar un reemplazo, quitar la foto o eliminar el evento se elimina la copia privada que dejó de usarse. El original de la galería se conserva. | F6, criterio de implementación |
| RN-13 | El widget comparte los horarios y el cronómetro con Hoy y funciona sin permiso de notificaciones. Los accesos abren formularios sin guardar eventos ni reemplazar un borrador abierto. Quedan fuera del widget los nombres, fotos y notas. | F7 |
| RN-14 | Posponer cambia solo el aviso. Se conserva la ventana original y se comprueba que todavía corresponda al mismo turno. Al completar u omitir una de dos acciones, el aviso pospuesto conserva solo la pendiente. Corregir la ventana o desactivar avisos invalida el anterior. | F7, derivada de RN-04 y RN-10 |
| RN-15 | Las estadísticas agrupan los eventos guardados por fecha local de inicio. La primera ventana termina hoy y la anterior termina el día previo a su comienzo. Ambas incluyen la misma cantidad de fechas. Una corrección o baja recalcula los resultados. | F8, RN-11 |
| RN-16 | Se cuentan las tomas de pecho y las mamaderas por separado. Los ml ingeridos se suman solo de las mamaderas. Cada extracción cuenta una vez, incluso con 0 ml. Cada pañal cuenta una vez en el total y en cada desglose que corresponda. | F8, RN-06 |
| RN-17 | El intervalo se asigna al día de inicio de la segunda toma, incluso si la primera empezó antes del período. Se mide desde el último fin real hasta el inicio siguiente, sin incluir diferencias negativas. Se promedian todos los intervalos individuales con el mismo peso. | F8, criterio de implementación |
| RN-18 | Un guion representa falta de datos. Se distingue de un cero medido o de una categoría sin casos dentro de un grupo con registros. La diferencia se expresa en las unidades del indicador cuando hay valores en ambos períodos. La pantalla muestra los días con datos y avisa cuando incluye hoy. | F8, criterio de implementación |
| RN-19 | La marca de consulta pertenece al evento guardado y comienza desactivada, también en registros anteriores. «Ya lo consulté» quita solo esa marca. Generar un PDF conserva los pendientes. | F9, criterio de implementación |
| RN-20 | El resumen incluye todos los eventos del período por fecha local de inicio, con ambos extremos incluidos. Usa los mismos cálculos que Datos y lista los días con registros. Se requiere al menos un evento. | F9, RN-15 a RN-18 |
| RN-21 | El detalle puede incluir los pendientes del período con sus notas (opción inicial), todos los eventos con sus notas o ninguno. El perfil es opcional y cada foto se elige expresamente entre las del período. Cambiar las fechas limpia la selección de fotos. | F9, criterio de implementación |
| RN-22 | La generación y vista previa funcionan sin conexión. Para exportar, la persona elige una ubicación o una aplicación. Se entrega una copia del PDF y las modificaciones posteriores del diario no alteran las copias exportadas. | F9, RN-09 |
| RN-23 | La copia contiene el perfil y sus preferencias, el plan con sus elecciones y omisiones, los eventos con tramos, notas, marcas de consulta y fotos. Un cronómetro en marcha se guarda en pausa, sin modificar la toma original. | F10, RN-08 |
| RN-24 | Cada copia requiere una contraseña de al menos 8 caracteres. La app cifra el archivo antes de abrir el selector de destino. El guardado es manual y se confirma al terminar la escritura. La contraseña no se guarda ni se puede recuperar desde la app. | F10, criterio de implementación |
| RN-25 | La app verifica la contraseña, el contenido completo y las fotos antes de mostrar la fecha de la copia y las cantidades. Cancelar, ingresar otra contraseña, abrir un archivo incompleto o fallar al escribir el diario conserva el estado anterior. | F10 |
| RN-26 | Restaurar requiere confirmar el reemplazo del diario completo. Se recalculan el plan, las estadísticas, el widget y los avisos. Los permisos de Android y los widgets instalados corresponden a cada celular. No se fusionan diarios. | F10, criterio de implementación |
| RN-27 | El recordatorio se ofrece desactivado, cada 7 o cada 30 días. Guardar o restaurar reinicia el plazo. El aviso abre Copias de seguridad y funciona independientemente de las notificaciones del plan, sujeto al permiso de Android. | F10, criterio de implementación |
| RN-28 | Cada extracción tiene un solo destino. Uso inmediato deja el volumen fuera del banco. Heladera o Freezer genera un recipiente por el total positivo a la hora de fin real. La etiqueta es opcional. | F11 |
| RN-29 | Una reserva manual ingresa con su fecha de extracción, volumen y ubicación. No agrega un cuidado, no cumple turnos y no afecta las estadísticas. Las extracciones anteriores a la actualización conservan sus datos sin generar reservas. | F11, criterio de implementación |
| RN-30 | Solo una mamadera de leche materna puede usar el banco. La persona elige uno o más recipientes existentes al inicio de la toma. Cada porción debe ser positiva, caber en el saldo correspondiente y, junto a las demás, sumar los ml de la mamadera. | F11 |
| RN-31 | La toma y sus porciones se guardan juntas. Al editar una toma se liberan sus porciones para calcular el nuevo reparto. Eliminarla devuelve esas cantidades al saldo de cada recipiente. Cancelar deja los saldos intactos. | F11 |
| RN-32 | Un traslado cambia de ubicación todo el saldo y conserva la fecha de extracción. Un descarte resta parte o todo el saldo sin contar como toma. Se puede deshacer el último traslado o descarte del recipiente. | F11, criterio de implementación |
| RN-33 | No se puede eliminar un origen con porciones o movimientos vinculados, reducir su volumen por debajo de lo utilizado y descartado ni fecharlo después de su primer uso o movimiento. | F11, criterio de implementación |
| RN-34 | La copia guarda las reservas, los destinos, los movimientos y las porciones. Al restaurar se comprueban las referencias y los saldos antes de reemplazar los datos del celular. Las copias de la versión 0.1.8 dejan el banco vacío. | F10, F11 |

**Ejemplo.** Una toma de las 08:00 termina a las 08:25. La ventana siguiente es 10:55–11:25 e incluye la extracción de media mañana. Si se pospone el aviso a las 10:55, se programa de nuevo para las 11:05 y la ventana sigue siendo 10:55–11:25. Si se corrige el fin a las 08:50, ambas acciones pasan a 11:20–11:50. Si se omite la extracción, la toma sigue pendiente. Si el fin real es a las 00:10, la próxima ventana cae a las 02:40–03:10 del mismo día.

### Criterios iniciales de implementación para validar en uso

- Sin tomas todavía, se parte del turno de referencia más cercano al primer uso. Se muestran nueve tomas pendientes. El diario empieza vacío.
- Para estimar ventanas posteriores sin conocer la duración de la toma anterior, se suma el intervalo mínimo al comienzo estimado anterior y se conserva el ancho de la ventana. Se usa el mismo avance al omitir. Estas proyecciones son provisionales hasta que haya un nuevo fin real.
- Una toma libre también mueve el cálculo si es la más reciente. Su posición se aproxima por el inicio real más cercano a la ficha. Se puede desvincular un registro manual del turno ofrecido.
- La duración manual sale de inicio y fin. El cronómetro guarda cada tramo. Si se finaliza en pausa, se toma como fin el instante de la pausa.
- Si se elimina un registro, el plan se reconstruye con los restantes. Una omisión se puede recuperar mientras el turno siga vigente. Los avisos se programan para el comienzo de las ventanas futuras y Android puede demorarlos.

### Ejemplo de comparación

Si hoy es 16 de diciembre, la vista de 7 días compara del 10 al 16 con el 3 al 9. Una toma que termina a las 08:25 y otra que comienza a las 10:55 aportan un intervalo de 2 h 30 min. Omitir o posponer un aviso no agrega una toma. Si se olvidó registrar una toma, el intervalo observado puede ser mayor.

Los gráficos y totales se calculan a partir del diario local. No se guardan copias de las estadísticas, fotos ni notas en una tabla adicional.

### Preparar la consulta

Desde el Diario se proponen los últimos 7 días, ampliados hasta el pendiente más antiguo si hace falta. Desde Datos se propone el período del gráfico. Se puede elegir otro período de 7, 15 o 30 días que termine hoy o ajustar ambas fechas. Las opciones del detalle afectan la lista de cuidados individuales, sin cambiar los totales ni la selección de fotos. Cada imagen elegida se identifica con la fecha, la hora y el tipo de cuidado.

La app guarda la vista previa en su caché privada. Al cerrarla elimina el archivo salvo que se haya abierto el menú para compartir. En ese caso lo conserva para que la aplicación elegida pueda leerlo. Al iniciar la app o generar otro PDF se eliminan los informes temporales de más de 24 horas.

### Banco de leche

El saldo del recipiente se obtiene restando del volumen inicial las porciones de las mamaderas y los descartes. Los recipientes con saldo positivo se ordenan del más antiguo al más reciente. Los vacíos se pueden consultar en Movimientos. La ubicación indica dónde se registró la leche. La app no evalúa su conservación.

Para una mamadera de 130 ml se eligen una bolsa con 80 ml y un frasco con 120 ml. La app propone 80 ml y 50 ml, en orden de selección. Si se ingresan 60 ml para la bolsa y se deja el otro campo vacío, propone 70 ml para el frasco. Al guardar queda una sola toma, con un saldo de 20 ml en la bolsa y 50 ml en el frasco.

### Transferir el diario

La app genera un archivo cifrado temporal en su caché privada y lo entrega al destino que elige la persona. El nombre sugerido solo contiene el nombre de la app y el momento de creación. Los permisos, los avisos pospuestos, las capturas sin guardar, la caché de PDF y las fechas de recordatorios del dispositivo anterior quedan fuera de la copia.

Al restaurar, cada foto recibe un identificador nuevo para que pueda coexistir con las fotos anteriores. La app comprueba el archivo y solicita confirmación. Una transacción de SQLite reemplaza los registros y verifica que puedan volver a leerse antes de confirmar los cambios. Una vez confirmados, se eliminan las fotos que quedaron sin referencias. Si la app se interrumpe, en el próximo inicio se conservan las fotos asociadas al diario persistido.

La app escribe archivos `.rbb` de versión 2 y lee versiones 1 y 2. La versión 2 incorpora las reservas manuales en la configuración del diario y los datos del banco asociados a cada evento. Ambas versiones usan una cabecera `RBBK`, versión, sal aleatoria de 16 bytes y un prefijo aleatorio de 8 bytes. La clave de 256 bits se deriva con PBKDF2-HMAC-SHA256 y 600 000 iteraciones. Cada bloque se cifra con AES-GCM, etiqueta de 128 bits, cabecera autenticada y un valor único formado por el prefijo y un contador de 32 bits que comienza en cero. Se escribe el tamaño de cada bloque cifrado en 4 bytes. Los enteros se escriben en orden de mayor a menor peso.

El primer bloque contiene la fecha, la configuración del diario y el número de eventos. Sigue un bloque JSON por evento y, cuando corresponde, su JPEG. Se verifica la secuencia completa y el fin del archivo. Para limitar el consumo de memoria se procesan las fotos de a una y se admiten hasta 100 000 eventos, 1 MiB por bloque JSON, 48 MiB de JSON en total y 8 MiB por foto. Los cambios incompatibles requieren una versión de formato nueva y deben conservar la lectura de versiones anteriores.

## 5. Modelo conceptual

Un **esquema** define el intervalo y la secuencia de referencia. Un **turno** es una acción esperada con una ventana y un estado. Un **evento de cuidado** es lo que ocurrió. Un **segmento** representa el tiempo activo continuo en un lado. El diario y el resumen se obtienen de los eventos.

| Concepto | Qué representa | Evidencia |
| --- | --- | --- |
| Bebe | Sujeto único del diario, con perfil opcional. | F2, F5 |
| EsquemaDeLactancia | Referencias diarias e intervalo configurable para proyectar las ventanas. | F3–F5 |
| TurnoPlanificado | Una toma de tipo elegible o una extracción. Distingue posición de referencia, ventana prevista y estado. | F3–F5 |
| EventoDeCuidado | Inicio real, nota y foto opcionales y marca de consulta. | F1, F2, F6, F9 |
| InformeDeConsulta | Resumen derivado del diario en un período. Puede incluir el perfil, detalles y fotos seleccionadas. | F9 |
| CopiaDeSeguridad | Archivo cifrado del estado del diario en una fecha. Permite reemplazar el diario completo en otro celular o en el mismo. | F10 |
| TomaDeLeche | Una toma a pecho o una mamadera, con fin real propio. | F2, F5 |
| SegmentoPecho | Tramo activo de una toma a pecho, con lado e inicio y fin. | F2 |
| DetalleMamadera | Tipo de leche, volumen ingerido y, si corresponde, porciones del banco. | F2, F11 |
| ExtraccionDeLeche | Lado, fin, volumen total obtenido y destino, con o sin turno. | F2, F4, F5, F11 |
| Recipiente | Leche de una extracción o de una reserva manual. Tiene identidad propia, etiqueta opcional, fecha, volumen inicial y ubicación. | F11 |
| PorcionDeLeche | Ml utilizados de un recipiente concreto en una mamadera. | F11 |
| CambioDeRecipiente | Traslado a otra ubicación o descarte de una cantidad, con fecha y motivo opcional del descarte. | F11 |
| CambioDePanal | Evento puntual con contenido, color y consistencia. | F2, F4 pág. 2, F5 |

### Diagrama de clases

Representación conceptual en Mermaid. Los datos opcionales y las restricciones por modalidad se aclaran debajo del diagrama.

```mermaid
classDiagram
    class Bebe {
        nombre
        fechaNacimiento
    }
    class EsquemaDeLactancia {
        intervaloMinimo
        intervaloMaximo
        secuenciaDeReferencia
    }
    class TurnoPlanificado {
        accion
        posicionDeReferencia
        modalidadElegida
        desde
        hasta
        estado
    }
    class EventoDeCuidado {
        inicioReal
        nota
        fotoOpcional
        consultarAlPediatra
    }
    class InformeDeConsulta {
        desde
        hasta
        detalle
        incluirPerfil
        fotosSeleccionadas
    }
    class CopiaDeSeguridad {
        version
        fechaCreacion
        cantidadEventos
    }
    class TomaDeLeche {
        modalidad
        finReal
        estado
    }
    class SegmentoPecho {
        lado
        inicio
        fin
    }
    class DetalleMamadera {
        tipoDeLeche
        volumenMl
    }
    class ExtraccionDeLeche {
        lado
        finReal
        volumenTotalMl
        destino
    }
    class Recipiente {
        identificador
        etiqueta
        extraidaEn
        volumenInicialMl
        ubicacionInicial
    }
    class PorcionDeLeche {
        volumenMl
    }
    class CambioDeRecipiente {
        fecha
        nuevaUbicacion
        descarteMl
        motivo
    }
    class CambioDePanal {
        contenido
        color
        consistencia
    }
    Bebe "1" --> "1" EsquemaDeLactancia : sigue
    Bebe "1" --> "0..*" EventoDeCuidado : tiene
    InformeDeConsulta ..> EventoDeCuidado : resume
    CopiaDeSeguridad ..> Bebe : incluye perfil
    CopiaDeSeguridad ..> EventoDeCuidado : conserva
    CopiaDeSeguridad ..> EsquemaDeLactancia : incluye
    EsquemaDeLactancia "1" --> "0..*" TurnoPlanificado : proyecta
    TurnoPlanificado "0..1" --> "0..1" TurnoPlanificado : acompaña
    TurnoPlanificado "0..1" --> "0..1" EventoDeCuidado : se cumple con
    EventoDeCuidado <|-- TomaDeLeche
    EventoDeCuidado <|-- ExtraccionDeLeche
    EventoDeCuidado <|-- CambioDePanal
    TomaDeLeche "1" *-- "0..*" SegmentoPecho : contiene
    TomaDeLeche "1" *-- "0..1" DetalleMamadera : detalla
    ExtraccionDeLeche "0..1" --> "0..1" Recipiente : origina
    Bebe "1" --> "0..*" Recipiente : tiene
    Recipiente "1" *-- "0..*" CambioDeRecipiente : registra
    DetalleMamadera "1" *-- "0..*" PorcionDeLeche : usa
    PorcionDeLeche "0..*" --> "1" Recipiente : procede de
    CopiaDeSeguridad ..> Recipiente : conserva
```

### Relaciones y restricciones

- **Banco de leche** (F11). Un recipiente sin extracción asociada corresponde a una reserva manual. Cada mamadera puede incluir como máximo una porción por recipiente. El historial presenta juntas las porciones de una misma mamadera.
- **Plan y ejecución** (F3–F5). El bebé sigue un esquema inicial editable. Cada turno pertenece al esquema. Una toma planificada puede tener una extracción asociada. Ambas son turnos diferentes y cada una puede cumplirse con un único evento de la clase correspondiente. Los pañales y los eventos libres no cumplen turnos.
- **Transacción y detalle** (F2, F5). Cada tramo o detalle pertenece a una sola toma. Una toma a pecho finalizada tiene uno o más segmentos y ningún detalle de mamadera. Una mamadera tiene exactamente un detalle y ningún segmento. El cronómetro puede tener un segmento abierto durante la toma.
- **Derivaciones**. Los turnos simultáneos sustituyen la dependencia previa del modelo anterior. El estado cumplido se deduce del vínculo con un evento. El perfil, los registros y el esquema existen aunque no se haya ingresado el nombre.

## 6. Resultado de la revisión

| Pregunta original | Resolución |
| --- | --- |
| TBD-01 · Acceso | Un celular sin cuenta ahora. Cuentas individuales con nombre de cuidador al sincronizar. |
| TBD-02 · Toma mixta | Dos registros independientes. |
| TBD-03 · Secuencia | Tipo elegido manualmente por turno, con la ficha como referencia. |
| TBD-04 · Cálculo | Desde el fin real más reciente. |
| TBD-05 · Extracción | Simultánea en los tres turnos de referencia, desplazable y omitible por separado. |
| TBD-06 · Omisión | Avanzar al siguiente turno sin registrar una toma ficticia. |
| TBD-07 · Avisos | Indicador en pantalla y notificaciones locales opcionales. |
| TBD-08 · Detalle | Resumen de hoy, total extraído en ml, color y consistencia de pañal opcionales. |
| Banco · Destino | Un destino por extracción, con todo el volumen. |
| Banco · Descuento | Elegir los recipientes y descontar sus porciones al guardar la mamadera. |

La distribución de la APK y la restauración en otro celular se documentan en el [README](../README.md). La sincronización y los permisos entre cuidadores pertenecen a la etapa siguiente.
