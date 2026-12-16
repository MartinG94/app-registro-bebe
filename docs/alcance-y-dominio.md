# Alcance y Modelo de Dominio — App Registro Bebé

Documento de referencia del **alcance funcional del MVP** y del **modelo conceptual de dominio** para la aplicación web y móvil (APK) de registro y planificación de lactancia, extracciones y pañales en maternidad.

---

## 1. Propósito y contexto de uso

- **Propósito:** Asistir a la usuaria principal durante la maternidad (desde los primeros días en clínica y continuidad en casa) combinando el **registro cronológico real** de tomas de leche, sacadas de leche y pañales con un **cronograma dinámico proyectado hacia adelante** que se recalcula automáticamente a partir de lo ocurrido.
- **Contexto de uso:** Personal (un único bebé en el MVP; no institucional ni multi-paciente).
- **Condición operativa transversal:** Operación **offline-first** (registro y corrección sin conectividad) con **sincronización automática entre dispositivos** (web y celular/APK) al recuperar señal.

---

## 2. Fuentes y trazabilidad

| ID | Fuente | Aporte principal |
|---|---|---|
| `F1` | Pedido inicial del propietario del proyecto | App web y APK móvil para registrar tomas de leche, pañales y sacadas de leche para la maternidad. |
| `F2` | Definiciones de acotamiento del MVP | Uso personal (un solo bebé); sincronización multi-dispositivo con soporte offline; tomas completas (pecho con lado izq/der, cronómetro y memoria de último pecho + mamadera con tipo de leche y `ml`); acotar el MVP estrictamente a los 3 pilares (tomas, pañales y extracciones). |
| `F3` | Relevamiento de voz de la usuaria principal (madre) | Necesidad de anotar cuándo terminó de comer, si se realizó o no cada toma y a qué hora; generación automática del cronograma hacia adelante según intervalo aproximado de `2h 30m` a `3h` para producción de leche y apetito del bebé; indicación explícita de extracción previa ante cada toma de mamadera; existencia de una guía/cronograma pediátrico pendiente de incorporar. |

---

## 3. Frontera de alcance (MVP vs. Fuera de alcance)

### 3.1 Dentro del alcance (MVP)

#### A. Motor de cronograma dinámico *(núcleo diferenciador — `F3`)*
- **Esquema / pauta de lactancia:** parámetros configurables basados en la guía pediátrica (ventana temporal objetivo, ej. `2h 30m` a `3h`, punto de referencia del cálculo, secuencia de turnos y anticipación de extracción previa).
- **Proyección hacia adelante:** genera los próximos turnos esperados (teta, mamadera y extracciones previas requeridas) con horario estimado.
- **Confirmación y desvíos (Plan vs. Ejecución):** permite marcar sobre cada turno proyectado si se cumplió o no y registrar la hora real en que ocurrió.
- **Recálculo automático en cascada:** cuando se registra el fin real de una toma (o se edita/corrige un horario), la app recalcula los turnos pendientes futuros y sus extracciones previas asociadas.
- **Extracción previa acoplada a mamadera:** cada turno proyectado de mamadera incluye la indicación de sacarse leche previamente para disponer de leche para esa toma y sostener la producción.

#### B. Registro de ejecución real *(los 3 pilares — `F1`, `F2`, `F3`)*
- **Tomas de leche (`TomaDeLeche`):**
  - **Pecho (lactancia directa):** lado (`Izquierdo` / `Derecho`), soporte para registrar ambos lados en una sesión, cronómetro en vivo (inicio, pausa/reanudación, cambio de lado, fin), carga manual/retroactiva y **memoria inmediata del último pecho usado**.
  - **Mamadera:** tipo de leche (`Leche materna` o `Fórmula`), volumen en `ml` y horarios de inicio/fin.
  - Nota libre breve opcional.
- **Sacadas de leche / Extracciones (`ExtraccionDeLeche`):**
  - Pueden registrarse en cumplimiento de una extracción proyectada previa a una mamadera o de manera libre.
  - Lado (`Izquierdo`, `Derecho`, `Ambos`), duración (cronómetro opcional o carga manual), volumen obtenido en `ml` y nota breve opcional.
- **Pañales (`CambioDePanal`):**
  - Registro rápido de fecha/hora, tipo de contenido (`Pis`, `Caca`, `Ambos`) y nota libre breve opcional.
  - Acompaña el diario cronológico sin bloquear el motor de recálculo de tomas.

#### C. Diario cronológico, estado actual y operación offline *(transversal — `F2`, `F3`)*
- **Perfil mínimo del bebé:** nombre/apodo y fecha de nacimiento.
- **Línea de tiempo unificada:** historial cronológico inverso con filtros por tipo de evento y capacidad de **editar** o **eliminar** registros pasados para corregir errores de carga.
- **Estado actual visible:** tiempo transcurrido desde la última toma, último pecho usado, próximo turno proyectado y próxima extracción requerida.
- **Offline-first y sincronización multi-dispositivo:** toda operación funciona sin conexión conservando la hora real del evento y sincronizando cambios y eliminaciones al recuperar conectividad.

### 3.2 Fuera del alcance en el MVP *(candidatos a Fase 2)*

- **Banco de leche / inventario:** control de lotes en heladera/freezer, fechas de vencimiento y descuento automático de stock al registrar mamaderas (`F2`).
- **Detalle clínico estructurado de pañales:** catálogos de color (meconio, transición, mostaza), consistencia, abundancia o dermatitis (`F2`).
- **Reportes exportables y analítica histórica avanzada** (PDF/CSV para pediatría) (`F2`).
- **Módulos de cuidado adicionales:** sueño/siestas, crecimiento (peso, talla, percentiles), salud (temperatura, medicación, vitaminas, vacunas), baños o hitos (`F2`).
- **Múltiples bebés** (mellizos/hermanos) y **uso institucional** (clínicas, personal de enfermería, múltiples pacientes) (`F2`).

> **Nota sobre notificaciones/alertas:** originalmente quedaron fuera en `F2`, pero tras `F3` (aviso de extracción previa a cada mamadera y cronograma hacia adelante) pasan a estado `TBD-07` para validar si se incorporan alertas locales en la APK dentro del MVP.

---

## 4. Vocabulario ubicuo

| Término | Definición en este dominio |
|---|---|
| **Toma de leche** | Evento real de alimentación del bebé, ya sea a pecho directo, con mamadera o (si se valida) combinado. |
| **Segmento de pecho** | Tramo continuo de succión en un pecho específico (`Izquierdo` o `Derecho`) dentro de una toma a pecho. |
| **Último pecho usado** | Lado del último segmento de pecho cerrado en la toma a pecho más reciente; sirve de referencia para alternar en la siguiente toma. |
| **Extracción / Sacada de leche** | Evento real en el que la madre extrae leche de uno o ambos pechos, registrando tiempo y volumen (`ml`). |
| **Cambio de pañal** | Evento puntual que registra el estado del pañal cambiado (`Pis`, `Caca` o `Ambos`). |
| **Esquema de lactancia** | Conjunto de reglas configurables (basadas en la guía pediátrica) que rigen la proyección de horarios futuros. |
| **Turno planificado** | Acción futura proyectada por el esquema (dar teta, dar mamadera o sacarse leche) con horario estimado y estado de cumplimiento. |
| **Extracción previa acoplada** | Turno planificado de extracción asociado obligatoriamente antes de un turno planificado de mamadera. |
| **Recálculo en cascada** | Actualización automática de los horarios estimados de los turnos futuros pendientes a partir de un evento real confirmado o editado. |

---

## 5. Reglas de negocio e invariantes

| ID | Regla / Invariante | Evidencia | Estado |
|---|---|---|---|
| `RN-01` | Al finalizar una toma real (o modificar su horario de cierre), los turnos futuros pendientes del cronograma se recalculan automáticamente hacia adelante. | `F3` | Confirmado |
| `RN-02` | El intervalo base entre tomas es configurable, con rango inicial orientativo de `2h 30m` a `3h`. | `F3` | Confirmado (valor exacto sujeto a guía pediátrica) |
| `RN-03` | Cada turno planificado de mamadera genera o señaliza un turno de extracción previo para preparar la leche antes de la toma. | `F3` | Confirmado (anticipación exacta `TBD-05`) |
| `RN-04` | Todo turno planificado permite registrar si se realizó o no (`Pendiente`, `Cumplido`, `Omitido`) y la marca horaria real en caso de cumplimiento. | `F3` | Confirmado |
| `RN-05` | El **último pecho usado** corresponde al lado del último segmento finalizado de la toma a pecho más reciente. | `F2` | Confirmado |
| `RN-06` | Una toma con mamadera exige indicar tipo de leche (`Leche materna` o `Fórmula`) y volumen positivo en `ml`. | `F2` | Confirmado |
| `RN-07` | Todo evento real posee `fechaHoraInicio` editable para permitir carga retroactiva y corrección de errores. | `F2`, `F3` | Derivado — pendiente validar |
| `RN-08` | En eventos con duración (`TomaDeLeche`, `SegmentoPecho`, `ExtraccionDeLeche`), `fechaHoraFin >= fechaHoraInicio`. Mientras un cronómetro corre, el evento permanece en estado `EnCurso`. | `F2`, `F3` | Derivado — pendiente validar |
| `RN-09` | Las altas, ediciones y bajas realizadas sin conexión conservan la hora real del evento y se propagan al sincronizar evitando reaparición de registros eliminados. | `F2` | Derivado — pendiente validar |

---

## 6. Modelo conceptual de dominio

### 6.1 Catálogo de clases

| Clase | Propósito | Atributos / responsabilidades conceptuales | Patrón | Evidencia | Estado |
|---|---|---|---|---|---|
| `Bebe` | Sujeto único del seguimiento y la planificación en el MVP. | `nombre`, `fechaNacimiento` / conocer último pecho usado, consultar historial y esquema vigente. | — | `F1`, `F2` | Confirmado |
| `EsquemaDeLactancia` | Define la pauta pediátrica vigente para proyectar turnos hacia adelante. | `intervaloMinimo`, `intervaloMaximo`, `puntoDeReferencia`, `anticipacionExtraccion` / proyectar turnos futuros, recalcular cronograma. | Plan–Ejecución (rol Plan) | `F3` | Confirmado (parámetros detallados `TBD`) |
| `TurnoPlanificado` | Representa cada acción futura sugerida en el cronograma (teta, mamadera o extracción previa). | `tipoAccion`, `fechaHoraEstimada`, `estado` / marcar cumplido, marcar omitido, reajustar horario estimado. | Plan–Ejecución (rol Paso del plan) + Transacción previa | `F3` | Confirmado |
| `EventoDeCuidado` | Abstracción común de cualquier hecho real registrado en el diario cronológico del bebé. | `fechaHoraInicio`, `nota` / corregir marca temporal, cancelar/eliminar registro. | Plan–Ejecución (rol Ejecución) | `F1`, `F2`, `F3` | Derivado |
| `TomaDeLeche` | Registro real de alimentación del bebé (pecho y/o mamadera). | `modalidad`, `fechaHoraFin`, `estado` / iniciar toma, finalizar toma, calcular duración total, informar último pecho. | Transacción–Detalle (encabezado) | `F1`, `F2`, `F3` | Confirmado |
| `SegmentoPecho` | Tramo específico de amamantamiento en un lado dentro de una toma a pecho. | `lado`, `fechaHoraInicio`, `fechaHoraFin` / iniciar lado, pausar/cerrar lado, calcular duración del segmento. | Transacción–Detalle (detalle) | `F2` | Derivado — pendiente validar |
| `DetalleMamadera` | Información propia de la ingesta por mamadera dentro de una toma. | `tipoLeche`, `volumenMl` / validar volumen positivo. | Transacción–Detalle (detalle) | `F2`, `F3` | Derivado — pendiente validar |
| `ExtraccionDeLeche` | Registro real de una sacada de leche. | `lado`, `fechaHoraFin`, `volumenMl`, `estado` / iniciar extracción, finalizar extracción, registrar volumen. | — | `F1`, `F2`, `F3` | Confirmado |
| `CambioDePanal` | Registro puntual del cambio de pañal del bebé. | `tipoContenido` / registrar cambio. | — | `F1`, `F2` | Confirmado |

### 6.2 Patrones de dominio aplicados

| Patrón | Clases en sus roles | Evidencia | Consecuencia de aplicarlo | Estado |
|---|---|---|---|---|
| **Plan–Ejecución del plan** (y Paso del plan–Ejecución) | Plan: `EsquemaDeLactancia`; Paso del plan: `TurnoPlanificado`; Ejecución: `EventoDeCuidado` (`TomaDeLeche`, `ExtraccionDeLeche`). | `F3` (proyectar cronograma adelante y marcar si se cumplió o no y a qué hora real). | Separa lo estimado de lo efectivamente ocurrido; permite registrar omisiones, desvíos y recálculos sin alterar el historial real. | Confirmado |
| **Transacción previa–Transacción** (encadenamiento causal en plan) | Previa: `TurnoPlanificado` (extracción); Subsiguiente: `TurnoPlanificado` (mamadera). | `F3` ("en cada toma de mamadera me indique que también tengo que sacarme la leche antes"). | Cuando se reprograma una mamadera en cascada, su extracción previa asociada se desplaza de forma consistente. | Confirmado |
| **Transacción–Detalle** | Encabezado: `TomaDeLeche`; Detalles: `SegmentoPecho`, `DetalleMamadera`. | `F2` (pecho izq/der con cronómetro + último lado; mamadera con tipo y `ml`). | Permite alternar ambos pechos dentro de una misma sesión de lactancia y soporta tanto tomas simples como eventuales tomas mixtas. | Derivado — pendiente validar (`TBD-02`) |

### 6.3 Diagrama conceptual

> **Nota de notación:** El siguiente `classDiagram` de Mermaid es una **representación conceptual de análisis** (no un archivo UML interoperable ni un diseño de base de datos o arquitectura). No incluye tipos técnicos, visibilidad ni claves foráneas. Las multiplicidades aún no sustentadas se omiten del diagrama y figuran en la sección de `TBD`.

```mermaid
classDiagram
    class Bebe {
        nombre
        fechaNacimiento
    }

    class EsquemaDeLactancia {
        intervaloMinimo
        intervaloMaximo
        puntoDeReferencia
        anticipacionExtraccion
    }

    class TurnoPlanificado {
        tipoAccion
        fechaHoraEstimada
        estado
    }

    class EventoDeCuidado {
        fechaHoraInicio
        nota
    }

    class TomaDeLeche {
        modalidad
        fechaHoraFin
        estado
    }

    class SegmentoPecho {
        lado
        fechaHoraInicio
        fechaHoraFin
    }

    class DetalleMamadera {
        tipoLeche
        volumenMl
    }

    class ExtraccionDeLeche {
        lado
        fechaHoraFin
        volumenMl
        estado
    }

    class CambioDePanal {
        tipoContenido
    }

    Bebe "1" --> "0..1" EsquemaDeLactancia : sigue
    EsquemaDeLactancia "1" --> "0..*" TurnoPlanificado : proyecta
    TurnoPlanificado --> TurnoPlanificado : requiereExtraccionPrevia
    TurnoPlanificado --> EventoDeCuidado : seCumpleCon
    Bebe "1" --> "0..*" EventoDeCuidado : registra
    EventoDeCuidado <|-- TomaDeLeche
    EventoDeCuidado <|-- ExtraccionDeLeche
    EventoDeCuidado <|-- CambioDePanal
    TomaDeLeche *-- SegmentoPecho : incluye pecho
    TomaDeLeche *-- DetalleMamadera : incluye mamadera
```

### 6.4 Relaciones y multiplicidades

| Origen | Relación | Destino | Multiplicidad | Justificación / evidencia | Estado |
|---|---|---|---|---|---|
| `Bebe` | Asociación (`sigue`) | `EsquemaDeLactancia` | `1` a `0..1` | En el MVP se sigue a un único bebé (`F2`), que puede tener un esquema de lactancia activo o aún no configurado (`F3`). | Derivado — pendiente validar |
| `EsquemaDeLactancia` | Asociación (`proyecta`) | `TurnoPlanificado` | `1` a `0..*` | Un esquema genera cero o más turnos proyectados hacia adelante (`F3`). | Confirmado |
| `TurnoPlanificado` | Asociación (`requiereExtraccionPrevia`) | `TurnoPlanificado` | `TBD` | Cada mamadera proyectada requiere una extracción previa (`F3`), pero resta definir si siempre es `1:1` o si se puede reutilizar una extracción anterior (`TBD-05`). | Pendiente (`TBD-05`) |
| `TurnoPlanificado` | Asociación (`seCumpleCon`) | `EventoDeCuidado` | `TBD` | Un turno proyectado puede quedar sin ejecutar (`0`) o cumplirse con un evento real (`F3`), y eventos espontáneos como pañales no nacen de un turno; resta validar tomas mixtas (`TBD-02`). | Pendiente (`TBD-02`) |
| `Bebe` | Asociación (`registra`) | `EventoDeCuidado` | `1` a `0..*` | El bebé comienza sin registros y acumula eventos reales de cuidado (`F1`, `F2`). | Confirmado |
| `EventoDeCuidado` | Generalización | `TomaDeLeche` / `ExtraccionDeLeche` / `CambioDePanal` | — | Los tres pilares comparten fecha/hora y nota en la línea de tiempo unificada (`F1`, `F2`). | Derivado |
| `TomaDeLeche` | Composición (`incluye pecho`) | `SegmentoPecho` | `TBD` | Una toma a pecho agrupa segmentos por lado sin vida independiente (`F2`); su multiplicidad depende de si se admiten tomas mixtas o registros sin detalle de lado (`TBD-02`). | Pendiente (`TBD-02`) |
| `TomaDeLeche` | Composición (`incluye mamadera`) | `DetalleMamadera` | `TBD` | Los datos de biberón pertenecen a la toma (`F2`); multiplicidad sujeta a definición de tomas mixtas (`TBD-02`). | Pendiente (`TBD-02`) |

---

## 7. TBD y preguntas pendientes de validación

| ID | Elemento afectado | Dato faltante / conflicto | Pregunta de validación |
|---|---|---|---|
| `TBD-01` | Acceso multi-dispositivo (`F2`) | Tensión entre uso individual (1 persona) y sincronización en vivo entre varios dispositivos (ej. mamá + papá). | ¿Se modela una **única cuenta personal** abierta en varios dispositivos, o **cuidadores separados** con trazabilidad de quién registró cada evento? |
| `TBD-02` | `TomaDeLeche`, `SegmentoPecho`, `DetalleMamadera` | No está definido si pecho + complemento de mamadera se registran en una misma toma o por separado. | ¿Se admiten **tomas mixtas** (pecho + mamadera en un mismo evento) o se registran como dos eventos separados? |
| `TBD-03` | `EsquemaDeLactancia` (`F3`) | Falta la guía/cronograma de pediatría mencionada por la usuaria principal. | ¿Qué secuencia exacta define la guía entre **teta** y **mamadera** (alternada, por franja horaria día/noche, o elegida manualmente en cada turno)? |
| `TBD-04` | `EsquemaDeLactancia.puntoDeReferencia` (`F3`) | La usuaria indicó calcular desde que **terminó** de comer; conviene contrastarlo con la guía pediátrica. | ¿El intervalo (`2h 30m–3h`) se cuenta siempre desde el **fin** de la toma, desde el **inicio**, o debe ser configurable? |
| `TBD-05` | `TurnoPlanificado` (`requiereExtraccionPrevia`) | No está definida la ventana previa de extracción ni el caso de leche ya extraída previamente. | ¿Con cuánta **anticipación** antes de la mamadera debe indicarse la extracción (ej. 30 min, 1 h, turno previo)? Si ya hay leche lista, ¿puede omitirse esa extracción? |
| `TBD-06` | `TurnoPlanificado.estado` (`Omitido`) | La usuaria pidió anotar si le dio o no, pero no se definió la regla de replanificación ante un "No". | Al marcar un turno como **no realizado / omitido**, ¿se pospone X minutos, se pasa al siguiente bloque o queda en espera de la próxima toma real? |
| `TBD-07` | Alcance MVP — Notificaciones (`F2` vs `F3`) | En `F2` no se seleccionaron alertas, pero `F3` pide que la app le indique cuándo sacarse leche antes de la mamadera y el cronograma adelante. | ¿Se incluyen **notificaciones locales en la APK** para avisar extracciones previas y próximas tomas, o alcanza con el indicador en pantalla? |
| `TBD-08` | `ExtraccionDeLeche` y vista diaria | Detalle fino de carga y vista de cabecera. | En extracciones dobles, ¿alcanza con **volumen total (`ml`)** o se requiere desglose por pecho (`ml` izq / `ml` der)? ¿Se incluye un **resumen numérico simple del día de hoy** en la pantalla principal? |
