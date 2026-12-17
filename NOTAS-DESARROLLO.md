# Notas de desarrollo — Electro Defra

Registro técnico de la primera tanda de mejoras (diciembre 2026) para que cualquier desarrollador o IA pueda continuar desde acá sin perder contexto.

---

## 1. Qué se hizo en cada mejora y archivos tocados

### Mejora 1: Deshacer en el plano (`6f3ac5a`)
- **Núcleo:** se agregó `LIMITE_HISTORIAL = 30` y la estructura inmutable `Historial` en `app/src/main/java/io/github/neflim/electrodefra/nucleo/Modelo.kt` (registra libros anteriores ignorando cambios sin efecto real y recorta a los últimos 30 pasos).
- **ViewModel:** en `app/src/main/java/io/github/neflim/electrodefra/ElectroViewModel.kt`, `modificar(registrarHistorial = ...)` apila los cambios de la obra abierta (ambientes, puntos y circuitos) en memoria sin escribir el historial a disco, y `deshacer()` restaura el `Libro` anterior, lo guarda en `Almacen`, ajusta la selección si el elemento elegido dejó de existir y muestra «Cambio deshecho».
- **UI:**
  - `app/src/main/java/io/github/neflim/electrodefra/ui/Iconos.kt`: ícono `Iconos.Deshacer` (trazo Lucide `undo-2`).
  - `app/src/main/java/io/github/neflim/electrodefra/ui/Piezas.kt`: parámetro opcional `habilitado` en `BotonIcono`.
  - `app/src/main/java/io/github/neflim/electrodefra/ui/Plano.kt`: botón flotante **Deshacer** arriba a la derecha al lado de **Encuadrar**.
- **Pruebas y docs:** `ObraTest.kt` (`historialDeshaceEnOrdenYRespetaLimite`, `historialIgnoraCambiosVacios`) y `README.md`.

### Mejora 2: Duplicar un ambiente con sus puntos (`aa9a058`)
- **Núcleo:** `SEPARACION_DUPLICADO = 0.5`, `Libro.duplicarAmbiente(obraId, id)` y `nombreCopia(...)` en `app/src/main/java/io/github/neflim/electrodefra/nucleo/Modelo.kt`. Crea la copia 0,5 m a la derecha (alineada a 25 cm), con nombre `Nombre (2)` (o el siguiente libre sin anidar `(2) (2)`), y copia los puntos propios del ambiente desplazados con el mismo `dx`, conservando sus circuitos y notas.
- **ViewModel:** `duplicarAmbiente(ambiente)` en `ElectroViewModel.kt` (registrado en `Historial` para poder deshacerlo de una sola vez, y deja seleccionada la copia nueva para arrastrarla enseguida).
- **UI:**
  - `app/src/main/java/io/github/neflim/electrodefra/ui/Iconos.kt`: ícono `Iconos.Copiar` (trazo Lucide `copy`).
  - `app/src/main/java/io/github/neflim/electrodefra/ui/Plano.kt`: botón **Duplicar** en la cabecera de `PanelAmbiente`.
- **Pruebas y docs:** `ObraTest.kt` (`duplicarAmbienteCopiaPuntosYCircuitosAlLado`, `duplicarAmbienteDentroDeSectorConservaCircuitoYNoRobaSubambientes`) y `README.md`.

### Mejora 3: Exportar el plano a PDF (`c504440`)
- **Núcleo:** `EncuadrePlano`, `encuadrarPlano(...)` (calcula escala 1:1 y centrado para un recuadro con margen) y `nombreArchivoPdf(...)` (limpia acentos y caracteres no alfanuméricos) en `app/src/main/java/io/github/neflim/electrodefra/nucleo/Texto.kt`.
- **Generación y compartido de PDF:**
  - `app/src/main/java/io/github/neflim/electrodefra/ui/PdfPlano.kt`: dibuja páginas A4 (595×842 pt) sobre fondo blanco con `android.graphics.pdf.PdfDocument` (sin librerías nuevas): encabezado, plano a escala con grilla suave, ambientes, puntos con color/letra/marca de circuito manual y barra de escala exacta, leyenda de tipos, tarjetas de circuitos con conteo/estado, resumen por ambiente paginado automáticamente y totales. Escribe el archivo en `cacheDir/exportados/` (limpiando temporales viejos) y lo comparte con `Intent.ACTION_SEND`, `FLAG_GRANT_READ_URI_PERMISSION` y `ClipData`.
  - `app/src/main/AndroidManifest.xml` y `app/src/main/res/xml/rutas_archivos.xml`: configuración de `androidx.core.content.FileProvider` con authority `${applicationId}.archivos`.
- **UI:**
  - `app/src/main/java/io/github/neflim/electrodefra/ui/Iconos.kt`: ícono `Iconos.Documento` (trazo Lucide `file-text`).
  - `app/src/main/java/io/github/neflim/electrodefra/ui/Resumen.kt`: botones **Exportar plano en PDF** y **Compartir resumen en texto** (a ancho completo para no cortarse con fuentes grandes).
- **Pruebas y docs:** `ObraTest.kt` (`encuadrePdfCentraTodoDentroDelRecuadro`, `nombreArchivoPdfLimpiaAcentosYSimbolos`) y `README.md`.

### Mejora 4: Estado de la obra y datos del cliente (`8982bf1`)
- **Núcleo:** en `app/src/main/java/io/github/neflim/electrodefra/nucleo/Modelo.kt` se agregó `VERSION_DATOS = 2`, `enum class EstadoObra` (`Relevada`, `Presupuestada`, `EnCurso`, `Terminada`), campos `estado`, `cliente` y `telefono` en `Obra`, parámetros opcionales en `agregarObra`/`cambiarObra` y `Libro.obrasPorEstado(estado)`.
- **JSON:** `app/src/main/java/io/github/neflim/electrodefra/nucleo/Json.kt` subió `VERSION_ACTUAL` a `VERSION_DATOS` (2), serializa `estado` (por código estable en minúsculas), `cliente` y `telefono`, y mantiene compatibilidad hacia atrás con archivos versión 1 (cargan como `Relevada` con cliente/teléfono vacíos).
- **Resumen y PDF:** `Texto.kt` y `PdfPlano.kt` ahora muestran también el estado y los datos del cliente/teléfono cuando están cargados.
- **ViewModel y UI:**
  - `ElectroViewModel.kt`: `FormObra` incluye `estado`, `cliente`, `telefono`; se sumó `filtroEstado` en el ViewModel.
  - `Piezas.kt`: `Campo` acepta `tipoTeclado: KeyboardType?` opcional (usado para `KeyboardType.Phone` en el teléfono).
  - `Obras.kt`: barra de filtro por estado (`Todas` + los 4 estados con color), chip de estado y datos de cliente/teléfono en `TarjetaObra`, y nuevos campos en `FormularioObra`.
  - `App.kt`: el subtítulo del encabezado de la obra muestra cliente y/o dirección.
- **Pruebas y docs:** `ObraTest.kt` (`estadoDatosDeClienteYFiltroPorEstado`, `leeJsonVersionUnoSinEstadoNiCliente`, y ampliación de `idaYVueltaPorJson`) y `README.md`.

### Rediseño visual: Plano Técnico + modos oscuro y claro
- **Tema dinámico:** se rediseñó `app/src/main/java/io/github/neflim/electrodefra/ui/Tema.kt` con la paleta semántica **Plano Técnico (Opción B)** en `ColoresOscuro` (pizarra azulada `#0B1017` + azul eléctrico `#38BDF8`) y `ColoresClaro` (papel técnico `#F2F6FA` + azul `#0284C7`), provistos vía `LocalColores` / `colores`. El ámbar (`#F5B942` / `#B45309`) queda reservado para la insignia del rayo y los avisos de «lleno» / «sin circuito». Se mantiene intacto el orden de los 8 colores de `Paleta` y se sumó `colorDeTrazo(indice, oscuro)` para mejorar el contraste de trazos y textos en modo claro.
- **Preferencia local y barras del sistema:** `ElectroViewModel.kt` guarda `ModoTema` (`Automático` / `Oscuro` / `Claro`) en `SharedPreferences` del teléfono (sin modificar `datos.json`); `MainActivity.kt` actualiza `SystemBarStyle.dark` / `light` en vivo al cambiar el tema; se agregó `res/values-night/themes.xml` para evitar parpadeos en el arranque.
- **Identidad eléctrica y migración de UI:** se eliminaron los colores fijos de `Piezas.kt`, `App.kt`, `Obras.kt`, `Plano.kt`, `Circuitos.kt`, `Resumen.kt` y `Ajustes.kt`. Se agregó la insignia del rayo en el encabezado de `Obras.kt`, banda lateral de color estilo térmica DIN (`Tarjeta(..., banda = ...)`) en `Circuitos.kt` y `Resumen.kt`, números tabulares (`tnum`) en conteos, grilla técnica en claro/oscuro en `Plano.kt` y selector **Apariencia** en `Ajustes.kt`.
- **Pruebas y docs:** `app/src/test/java/io/github/neflim/electrodefra/ui/TemaTest.kt` y `README.md`.

### Tanda 2: dibujar más rápido
- **Migrar `BasicTextField` a `TextFieldState` (`06642e8`):** `Campo` en `ui/Piezas.kt` migrado a `BasicTextField(state = ...)` manteniendo la firma y los filtros de entrada sin cambiar su comportamiento. Eliminó el aviso de *deprecated* en compilación.
- **Paredes que se enganchan (`a033bb1`):** lógica pura en `nucleo/Enganche.kt` (`engancharAlMover` y `engancharAlRedimensionar`, recibiendo tolerancia en metros e ignorando los subambientes arrastrados). `Libro.moverAmbiente` agregó `redondearMedidas = true` para no perder enganches exactos a ambientes con medidas escritas a mano. En `ui/Plano.kt` usa ~12 dp convertidos a metros según el zoom y dibuja líneas guía punteadas ámbar al enganchar.
- **Redimensionar desde las 4 esquinas (`f3512ca`):** en `ui/Plano.kt` se muestran y detectan los 4 tiradores de esquina al elegir un ambiente, con radio adaptativo para ambientes chicos en pantalla, fijando siempre la esquina opuesta y con enganche en los 4 bordes.
- **Foto de fondo para calcar:**
  - `nucleo/Modelo.kt` y `nucleo/Json.kt`: `VERSION_DATOS = 3`, `FondoPlano(archivo, x, y, metrosPorPixel)` con calibración de escala por dos puntos (`calibrar`) manteniendo quieto el punto medio, y operaciones `ponerFondo`, `moverFondo`, `calibrarFondo` y `quitarFondo`. Lectura retrocompatible de JSON v1 y v2.
  - `Fondos.kt`: importa la foto desde Photo Picker (`PickVisualMedia`), corrige orientación EXIF con `android.media.ExifInterface` nativo, la achica a máx. 2000 px y la guarda atómicamente en `filesDir/fondos/<obraId>.jpg`. Borra el archivo local al quitar la foto o borrar la obra.
  - `ElectroViewModel.kt`, `ui/Plano.kt`, `ui/Iconos.kt`, `ui/Ajustes.kt`: botón **Foto de fondo** arriba a la derecha del plano, dibujo debajo de la grilla con zoom/pan sincronizado, `PanelFondo` (mostrar/ocultar, opacidad con `Slider`, calibrar escala, mover foto, cambiar foto, quitar con confirmación), `PanelCalibracion` paso a paso (puntos A y B + metros reales) y aviso en Ajustes aclarando que la copia JSON no incluye las fotos.
- **Pruebas y docs:** pruebas en `ObraTest.kt` para enganche, 4 esquinas, calibración de foto y JSON v2/v3; `README.md` actualizado.

### Tanda 3: fotos por punto y copia de seguridad completa
- **Fotos por punto (`e2f59a3`):**
  - `nucleo/Modelo.kt` y `nucleo/Json.kt`: `VERSION_DATOS = 4`, `Punto.fotos: List<String>` con `agregarFotoPunto`, `borrarFotoPunto` y `siguienteNombreFotoPunto` (`<puntoId>-<n>.jpg`). Lectura retrocompatible de v1, v2 y v3; `duplicarAmbiente` deja la copia sin las fotos del punto original.
  - `Fondos.kt` y `res/xml/rutas_archivos.xml`: `importarFotoPunto` (EXIF + achicado a máx. 1600 px en `filesDir/fotos/`), `crearDestinoCamara` con `cache-path` `camara/` para `ActivityResultContracts.TakePicture` sin requerir permiso runtime `CAMERA`, y borrado de archivos al quitar foto, punto u obra.
  - `ElectroViewModel.kt`, `ui/Plano.kt`, `ui/App.kt`, `ui/Iconos.kt`: botones **Sacar foto** y **Galería** en `PanelPunto`, fila de miniaturas (`maxLado = 256`), `VisorFoto` a pantalla completa con zoom de dos dedos (1x..5x) y borrado con confirmación en `Borrable(Tipo.FotoPunto, puntoId, archivo)`. La captura temporal de cámara vive en el ViewModel para sobrevivir a rotaciones.
- **Copia de seguridad completa en `.zip` (`e9536a3`):**
  - `nucleo/Almacen.kt`: `exportarZip` (`datos.json`, `fondos/` y `fotos/`) y `restaurar(InputStream)` con autodetección por magic bytes (`PK` vs JSON viejo), validación previa + protección anti Zip-Slip (`nombreSeguro`), y respaldo previo completo en `respaldos/antes-de-restaurar-*.zip`.
  - `ElectroViewModel.kt`, `ui/Ajustes.kt`, `ui/App.kt`: exportación/restauración en `Dispatchers.IO`, selector `.zip` al guardar y `.zip`/`.json` al restaurar.
- **Fotos en el PDF:**
  - `nucleo/Texto.kt`: `FotoParaPdf` y `Obra.fotosParaPdf()` ordenadas por ambiente.
  - `ui/PdfPlano.kt` y `ui/Resumen.kt`: interruptor **Incluir fotos de los puntos** (cuando la obra tiene fotos), generación del PDF en `Dispatchers.IO` y páginas A4 al final (2 tarjetas por hoja con marca del tipo, ambiente, circuito, nota e imagen escalada reciclando cada `Bitmap`).
- **Buscar puntos con nota o foto:**
  - `nucleo/Modelo.kt`: `Obra.puntosConNotaOFoto(tipos, consulta)` con búsqueda sin tildes por nota, ambiente, tipo o circuito, ordenada por ambiente.
  - `ElectroViewModel.kt`, `ui/Resumen.kt`, `ui/Plano.kt`: tarjeta buscable en Resumen; al tocar un punto llama `vm.irAlPunto(id)` y `Vista.centrarEn` centra el punto arriba del `PanelPunto` con zoom cómodo.
- **Pruebas y docs:** pruebas en `ObraTest.kt` para fotos por punto, duplicado sin fotos, JSON v3/v4, ZIP ida y vuelta + respaldo previo + rechazo de ZIP malicioso, orden de fotos en PDF y búsqueda de puntos; `README.md` actualizado.

### Tanda 4: tipo de circuito, tablero y avisos (v0.2.1 → v0.3.0)
- **Tipo de circuito y amperaje (`42b293d`):**
  - `nucleo/Modelo.kt` y `nucleo/Json.kt`: `TipoCircuito` (*Luces* 15 bocas / 10 A, *Tomas* 15 / 16 A, *Especial* 12 / 20 A) y `Circuito.amperaje` (ambos opcionales para mantener circuitos viejos como «Sin tipo»). `VERSION_DATOS` subió a 5 (retrocompatible con v1..v4).
  - `ElectroViewModel.kt`, `ui/Circuitos.kt`, `nucleo/Texto.kt`, `ui/PdfPlano.kt`: sugerencia automática de límite y térmica al crear un circuito (todo editable) y visualización en tarjetas, texto y PDF.
- **Tablero (`9e01fbf`, publicado en `0.2.1`):**
  - `nucleo/Modelo.kt` y `nucleo/Json.kt`: `Disyuntor(id, nombre, amperaje)` (se agregan a mano, no vienen automáticos), `Circuito.disyuntor` y `reordenarCircuitos`.
  - `ui/Tablero.kt`, `ui/App.kt`, `ui/Circuitos.kt`, `ui/Iconos.kt`, `ElectroViewModel.kt`: cuarta pestaña **Tablero** con cada disyuntor y sus térmicas debajo (y bloque «Sin disyuntor asignado»), reordenamiento arrastrando desde el ícono vertical de la derecha, edición inline para cambiar amperaje o mover la térmica a otro disyuntor, y resaltado + encuadre de ambientes/puntos en `ui/Plano.kt` al tocar una térmica.
  - `ui/PdfPlano.kt`: sección **TABLERO** con disyuntores y orden de térmicas.
- **Avisos (cierre de etapa `0.3.0`):**
  - `nucleo/Avisos.kt`: 5 funciones puras (`avisosTomaEnCircuitoDeLuces`, `avisosLuzEnCircuitoDeTomas`, `avisosTomaEspecialEnCircuitoComun`, `avisosTermicaDesproporcionada` y `avisosTableroDisyuntor`).
  - `nucleo/Modelo.kt` y `nucleo/Json.kt`: `VERSION_DATOS = 6`, `Obra.avisosIgnorados`, `ignorarAviso` y `reactivarAviso` (retrocompatible con v1..v5).
  - `ui/Circuitos.kt`, `ui/Resumen.kt`, `ui/App.kt`, `nucleo/Texto.kt`, `ui/PdfPlano.kt`: `TarjetaAvisos` reutilizable en Circuitos y Resumen con botón «Ignorar» y opción «Ver ignorados» para reactivarlos; los avisos activos también aparecen en el resumen de texto, en el PDF y en el indicador de alerta de la barra inferior.
- **Duplicar subambientes:** el electricista confirmó mantener el comportamiento actual (conservar el circuito heredado del sector y sus datos), sin cambios de código necesarios.
- **Pruebas y docs:** pruebas unitarias de cada regla pura de avisos, disyuntores, reorden, tipo de circuito y JSON v4/v5/v6 en `ObraTest.kt`; `README.md` actualizado.

### Tanda 5: materiales y presupuesto (v0.3.1 → v1.0.0)
- **Materiales por tipo de punto (`764e6bf`):**
  - `nucleo/Materiales.kt`, `nucleo/Modelo.kt`, `nucleo/Json.kt`: `VERSION_DATOS = 7`, `Insumo(material, cantidad)`, `MATERIALES_INICIALES` con insumos típicos de instalación residencial argentina (todos editables) y `TipoPunto.materiales`. Retrocompatible con JSON v1..v6 (carga ejemplos iniciales en tipos base).
  - `ElectroViewModel.kt`, `ui/Ajustes.kt`: edición de lista de materiales por cada tipo de punto dentro de **Ajustes → Tipos de punto**.
- **Lista automática de materiales de la obra (`4eea657`, publicado en `0.3.1`):**
  - `nucleo/Materiales.kt`, `nucleo/Modelo.kt`, `nucleo/Json.kt`: `Obra.materialesDeObra(tipos)` (suma insumos de todos los puntos agrupados por nombre normalizado sin tildes/mayúsculas, 1 térmica bipolar por circuito y los disyuntores del tablero), `Circuito.largoMetros` opcional para calcular caño corrugado (`ceil(largo)`) y cable unipolar (`ceil(largo × 3)` según sección por tipo de circuito: 1,5 mm² luces, 2,5 mm² tomas, 4 mm² especial), y `Obra.textoMateriales(tipos)`.
  - `ui/Circuitos.kt`, `ui/Resumen.kt`: campo opcional de largo aproximado en el formulario del circuito y tarjeta **Lista de materiales** con botón **Compartir** en Resumen.
- **Precios editables y cálculo de presupuesto (`d1c9fa8`):**
  - `nucleo/Presupuesto.kt`, `nucleo/Modelo.kt`, `nucleo/Json.kt`: `VERSION_DATOS = 8`, `Precios(diaTrabajo, materiales)` en `Libro` y `DatosPresupuesto(diasTrabajo, ajustePorcentaje, validoHasta)` en `Obra`. `Obra.calcularPresupuesto(tipos, precios)` calcula materiales, mano de obra por día (admite medios días), `%` de ajuste (positivo o negativo) y total general siempre en **pesos enteros (`Long`) sin centavos** usando `roundToLong()`, más formato argentino (`pesos(Long)` → `$ 136.427`) y `Libro.catalogoMateriales()`. Retrocompatible con JSON v1..v7.
  - `ElectroViewModel.kt`, `ui/Ajustes.kt`, `ui/Resumen.kt`: tarjeta **Precios** en Ajustes (valor por día + lista desplegable inline para cargar precio unitario de cada material del catálogo) y tarjeta **Presupuesto** en Resumen (días, `%` de ajuste, fecha de validez con atajos `+15 d` / `+30 d`, totales tabulares y aviso si falta algún precio).
- **PDF de presupuesto aparte y texto compartible (`503b90d`):**
  - `nucleo/Texto.kt`: `nombreArchivoPresupuestoPdf(obra)` (`presupuesto-<nombre>.pdf`).
  - `ui/PdfPresupuesto.kt`, `ui/PdfPlano.kt`, `ui/Resumen.kt`: generador A4 nativo (`PdfDocument`) independiente del plano con datos del cliente, tabla de materiales paginada con repetición de cabecera, mano de obra, desglose de ajuste, recuadro destacado de total y notas de validez/precios faltantes; botones **PDF de presupuesto** y **Compartir presupuesto en texto** (listo para WhatsApp) guardando automáticamente cambios pendientes antes de exportar.
- **Ofrecer PDF al pasar obra a «Presupuestada» (`9613356`):**
  - `nucleo/Presupuesto.kt`: función pura `debeOfrecerPdfPresupuesto(estadoAnterior, estadoNuevo)`.
  - `ElectroViewModel.kt`, `ui/Obras.kt`: al cambiar una obra existente a `EstadoObra.Presupuestada`, aparece arriba en **Obras** una tarjeta destacada con el total estimado y botones **Generar PDF**, **Revisar presupuesto** (salta directo a la pestaña Resumen) y **Ahora no**.
- **Pruebas y docs:** pruebas en `ObraTest.kt` para materiales por tipo, lista de materiales con tablero/cable/caño, redondeos de presupuesto en pesos enteros, JSON v6/v7/v8, texto/nombre de archivo de presupuesto y regla `debeOfrecerPdfPresupuesto`; `README.md` actualizado.

### Optimización y arreglos (`1.1.0`)
- **Núcleo, almacenamiento y APK liviano (`900b8a1`):**
  - `app/build.gradle.kts`: `isShrinkResources = true`, `androidResources { localeFilters += listOf("es") }` y exclusión de `META-INF/androidx/**` / `LICENSE*` redundantes; redujo el APK release de **1.801 KB** a **~1.294 KB** (-28%).
  - `nucleo/`: `sinTildes` / `normalizarEspacios` con `Regex` precompiladas compartidas entre `Modelo.kt`, `Avisos.kt`, `Materiales.kt` y `Texto.kt`; `ambienteEn` y `circuitoDeAmbiente` en una pasada sin alocar ni ordenar listas; `estados`, `sinCircuito` y `puntosConNotaOFoto` con mapas precalculados; `porTipoEnAmbiente` y `avisosSeparados`; blindaje contra `"dias": null` (`NaN`) en `Json.kt`.
  - `Almacen.kt`, `Fondos.kt`, `ElectroViewModel.kt`: rotación automática de respaldos (últimos 14 diarios y últimos 3 `.zip` previos a restaurar), limpieza de capturas temporales viejas de cámara (> 1 hora), fallback ante `AtomicMoveNotSupportedException` y omisión de escritura en disco en `modificar` cuando `nuevo == anterior`.
- **Fluidez de Canvas/UI, PDFs y casos borde (`9b5047a`):**
  - `ui/Plano.kt`: `rememberTextMeasurer(cacheSize = 64)`, `DatosDibujoPlano` y `PathEffect` memorizados con `remember(...)` para no ordenar ambientes ni recalcular circuitos en cada frame de zoom/arrastre; resguardo contra `escala <= 0f`; reset de `arrastre` al cambiar de obra; encuadre correcto al abrir una obra que solo tiene foto de fondo; eliminación del flash falso de error en `VisorFoto` mientras carga el `Bitmap`; `MiniaturaFotoPunto` con clave por archivo; `PanelAmbiente` usando `porTipoEnAmbiente`.
  - `ui/App.kt`, `Circuitos.kt`, `Tablero.kt`, `Resumen.kt`, `Ajustes.kt`, `Obras.kt`: memorización con `remember(...)` de `estados`, `sueltos`, `avisosSeparados`, `materialesDeObra`, `calcularPresupuesto`, `catalogoMateriales`, etc. (eliminando ejecuciones cuadruplicadas de `obra.avisos`).
  - `ui/PdfPlano.kt`, `PdfPresupuesto.kt`, `Iconos.kt`: utilidades y constantes A4 unificadas (`prepararArchivoExportado` solo borra PDFs viejos > 1 hora para no pisar exportaciones consecutivas de plano y presupuesto), reutilización de `Paint` fuera de loops y eliminación de `Iconos.Casa` sin usar.

### Cableado a color, puertas, cotas y exportación al PDF (`1.2.0`)
- **Cableado con colores reales y fondo transparente (`9fcca9a`):**
  - `nucleo/Cableado.kt`, `Modelo.kt`, `Json.kt`: `VERSION_DATOS = 9` (retrocompatible con v1..v8), `ColorCable` con 8 colores estándar de obra (Negro, Verde/Amarillo rayado para tierra, Azul, Rojo, Blanco, Violeta, Amarillo y Marrón), `TramoCable(id, desdePuntoId, hastaPuntoId, colores, distanciaManual, nota)` con cálculo automático en planta (`hypot`) u override manual, duplicado automático con el ambiente y limpieza al borrar un punto.
  - `ElectroViewModel.kt`, `ui/Iconos.kt`, `ui/Plano.kt`: botón **Fondo transparente** (`Iconos.Capas`) arriba a la derecha para atenuar ambientes y grilla mientras se cablea, herramienta **Cable** (`Modo.Cablear`) en la barra inferior y botón directo en `PanelPunto`, trazado paralelo de cada conductor con contorno de contraste (para negro en modo oscuro y blanco en modo claro) + verde/amarillo rayado + etiqueta de distancia en el punto medio, y `PanelTramo` con selector múltiple de colores, distancia real y nota.
- **Puertas, altura piso/techo y cotas automáticas (`5aea9c6`):**
  - `nucleo/Cableado.kt`, `Modelo.kt`, `Json.kt`: `LadoPared`, `Puerta(id, ambienteId, lado, posicion, ancho)`, `Ambiente.alturaTecho`, `Punto.alturaPiso` y `Obra.cotasDePunto(p)` (paredes más cercanas, esquina más cercana, distancia a puerta más cercana, distancia al techo `alturaTecho - alturaPiso` y lista de cajas conectadas). Las puertas se ajustan al redimensionar, se duplican y se borran con su ambiente.
  - `ui/Plano.kt`: dibujo arquitectónico de puertas en el Canvas (vano abierto + hoja + arco de barrido de 90°), líneas de cota en vivo hacia las dos paredes más cercanas al seleccionar/arrastrar un punto, carga de altura de techo y gestión de puertas en `PanelAmbiente`, y bloque **Ubicación y medidas** en `PanelPunto` con atajos rápidos de altura desde el piso (`0,3 m`, `1,1 m`, `2,1 m`) y salto directo a cada cable conectado.
- **Exportación de puertas, cableado y cotas al PDF del plano (`1d83a14`):**
  - `ui/PdfPlano.kt`, `ui/Resumen.kt`, `README.md`: opción **Incluir cableado y cotas** en Resumen; el PDF del plano dibuja las puertas, suaviza el relleno de ambientes cuando hay cableado, dibuja cada conductor paralelo con sus colores (incluyendo tierra rayada y borde en blanco) y distancias entre cajas sobre el plano, y agrega las secciones **CABLEADO** (leyenda de colores + lista de tramos + suma total) y **UBICACIÓN Y MEDIDAS DE CAJAS** (planilla agrupada por ambiente con paredes, esquina, puerta, piso/techo y cajas conectadas).
- **Pruebas:** `ObraTest.kt` (`cableadoConColoresDistanciaManualDuplicadoYJson` y `puertasAlturaPisoTechoYCotasDePuntoYJson`).

### Pulido y optimizaciones post-auditoría (`1.2.1`)
- **Fixes:** `ajustarSeleccion` en `ElectroViewModel.kt` limpia `Modo.Cablear` si el punto origen desaparece al deshacer; `Puerta.segmentoEn` en `Cableado.kt` evita `IllegalArgumentException` si un ambiente mide menos de 0,3 m; `Json.kt` descarta puertas/tramos huérfanos o lazos al cargar; `PdfPlano.kt` evita encabezados huérfanos en saltos de página de **CABLEADO** y **UBICACIÓN Y MEDIDAS DE CAJAS** y elimina el hueco vertical en puntos fuera de ambientes con cables; toque vacío en modo Cable muestra aviso normal en vez de error rojo y `PanelAmbiente` ajusta el ancho inicial de puerta a paredes angostas.
- **Rendimiento y limpieza:** eliminación de boxing de `Pair<Double, Double>` por frame en `Plano.kt` + `TextMeasurer(cacheSize = 96)`; `Obra.cotasDeTodosLosPuntos()` en `O(P + T)` para el PDF; `obra.estados(tipos)` calculado una sola vez en `EscritorPdf`; `calcularPresupuesto` reutiliza `materiales` memorizados en `Resumen.kt`; eliminados 3 helpers sin usar en `Cableado.kt` (`esRayado`, `resumenCorto`, `metrosTramo`). Nueva prueba `segmentoPuertaEnParedChicaCotasEnLoteYJsonDescartaHuerfanos`.

### Recorrido de cableado por paredes y quiebres (`1.3.0`)
- **Núcleo y persistencia:**
  - `nucleo/Cableado.kt`, `nucleo/Modelo.kt`, `nucleo/Json.kt`: `VERSION_DATOS = 10` (retrocompatible con v1..v9), `MAX_QUIEBRES_TRAMO = 12`, `Vertice(x, y)` y `TramoCable.quiebres`. Helpers puros de polilínea (`recorridoDeTramo`, `longitudPolilinea`, `puntoMedioPolilinea`, `quiebresEnL`, `agregarQuiebreEnMedio`) y `Libro.cambiarQuiebresTramo`. `distanciaPlantaDeTramo` y `cotasDePunto` calculan la longitud total sumando todos los segmentos doblados; `moverAmbiente` y `duplicarAmbiente` trasladan/copian también los quiebres de cables internos del ambiente; `Texto.encuadrarPlano` incluye los quiebres en el recuadro.
  - `nucleo/Enganche.kt`: `Obra.engancharQuiebre(x, y, vecinos, tolerancia)` engancha magnéticamente un quiebre a cualquier pared de los ambientes o a la horizontal/vertical (90°) de las cajas y quiebres vecinos, con redondeo fino de 5 cm cuando no engancha.
- **Plano, ViewModel y PDF:**
  - `ElectroViewModel.kt`: `actualizarQuiebresTramo`, `tramoRecto`, `tramoEnL`, `agregarQuiebreTramo` y `quitarUltimoQuiebreTramo` (todos registrados en `Historial` para Deshacer).
  - `ui/Plano.kt` y `ui/PdfPlano.kt`: `desplazarPolilineaPantalla` desplaza cada conductor paralelo manteniendo esquinas en inglete limpio (con tope `2.2×` y filtrado de vértices degenerados) tanto en Compose `Canvas` como en el PDF A4 (`android.graphics.Path` + `Paint.Join.ROUND`). Al elegir un cable en el plano aparecen atajos en `PanelTramo` (**Recto**, **En L 1**, **En L 2**, **+ Quiebre**, **Quitar quiebre**), tiradores azules arrastrables en cada quiebre (con líneas guía ámbar de enganche) y un tirador `+` en el punto medio de segmentos largos para doblar el cable arrastrando directo.
- **Pruebas y docs:** `ObraTest.kt` (`quiebresDeCableadoEnLEngancheDistanciaYPersistenciaJson`), `TemaTest.kt` (`desplazarPolilineaMantieneParaleloEnNoventaGradosYResguardaCasosBorde`) y `README.md`.

### Arreglo de fotos, actualizador, nombres en el plano y cotas globales (`1.4.0`)
- **Carga robusta de fotos (cámara, galería y fondo):**
  - `Fondos.kt`: copia el `Uri` una única vez a un archivo temporal en `cacheDir/importar/` (evitando fallas por abrir 3 veces proveedores de un solo uso como WhatsApp/Google Fotos/Drive) y decodifica en Android 9+ con `ImageDecoder` (`ALLOCATOR_SOFTWARE`, soporte nativo de HEIC/HEIF/WebP/PNG/JPEG y orientación EXIF en una pasada), con respaldo a `BitmapFactory` + `ExifInterface`. `importarFotoPuntoDesdeArchivo` lee directo el temporal de la cámara y `crearDestinoCamara` crea el archivo previamente.
  - `ui/Plano.kt`, `ElectroViewModel.kt`, `AndroidManifest.xml`: todos los launchers (`PickVisualMedia`, respaldo automático a `GetContent("image/*")` con `try/catch` y `TakePicture`) subieron al nivel superior de `PantallaPlano` y la importación corre en `viewModelScope` guardando `puntoFotoPendienteId` en el ViewModel para no perder capturas si se cierra el panel o rota la pantalla. `MainActivity` pasó a `launchMode="singleTop"`.
- **Actualizaciones desde GitHub Releases:**
  - `nucleo/Actualizacion.kt` y `Actualizador.kt`: parseo puro de versiones (`parsearVersion`, `esVersionMasNueva`, `parsearReleaseGitHub` validando `draft`/`prerelease` y prefijo HTTPS del repo oficial), consulta/descarga con `HttpURLConnection` nativo (sin librerías externas) a `cacheDir/actualizaciones/` (expuesto en `rutas_archivos.xml`) verificando cabecera `PK` y apertura del instalador del sistema (o ajuste de «Instalar apps desconocidas» si falta). Permisos `INTERNET` y `REQUEST_INSTALL_PACKAGES` en `AndroidManifest.xml`.
  - `ElectroViewModel.kt`, `ui/App.kt`, `ui/Obras.kt`, `ui/Ajustes.kt`, `ui/Iconos.kt`: chequeo silencioso al iniciar (no molesta sin internet), banner descartable en Obras si hay versión nueva, tarjeta **Electro Defra y actualizaciones** en Ajustes con progreso de descarga e íconos `Iconos.Descargar` / `Iconos.Actualizar`.
- **Nombres visibles en el plano y botón global de distancias:**
  - `nucleo/Modelo.kt`: `Obra.siguienteNombrePunto(tipo)` (sugiere `Luz 1`, `Luz 2`… sin repetir) y parámetro opcional `nota` en `Libro.agregarPunto`.
  - `ui/Plano.kt`, `ui/PdfPlano.kt`, `ui/Iconos.kt`: botón flotante **Ver distancias** (`Iconos.Regla`) arriba a la derecha del plano para prender/apagar a la vez las líneas a paredes más cercanas y alturas desde el piso (`h 1,1m`) de todos los puntos; etiquetas de nombre visibles debajo de cada punto en el plano y en el PDF; campo **Nombre en plano** subido arriba en `PanelPunto` con chip `+ Luz 1` de un toque y toggle `Numerar: Sí/No` en la barra de ayuda al colocar puntos.
- **Pruebas y docs:** `ObraTest.kt` (`siguienteNombrePuntoYAgregarPuntoConNota` y `parseoDeVersionYReleaseDeGitHub`) y `README.md`.

---

## 2. Decisiones tomadas y por qué

- **`Historial` puro en el núcleo y vaciado ante cambios globales:** modelar la pila como `data class` inmutable en `Modelo.kt` permite probar el tope de 30 y el descarte de cambios vacíos en JUnit sin Android. Como cada snapshot es un `Libro` completo (con todas las obras y tipos), cualquier modificación global (crear/editar/borrar obras o tipos de punto, cambiar de obra o restaurar copia) limpia `historial` para que deshacer dentro de una obra nunca pise cambios hechos en otra pantalla.
- **Separación de 0,5 m y selección de puntos por `ambienteEn` al duplicar:** 0,5 m a la derecha (definido con Josué) evita que un punto apoyado en la pared derecha quede dentro del borde (`BORDE = 0.001`) de ambos ambientes. Además se filtran los puntos por `o.ambienteEn(p.x, p.y)?.id == a.id` para coincidir exactamente con el conteo que muestra `PanelAmbiente`/`resumenPorAmbiente()` y no copiar puntos de un subambiente contenido o de un ambiente pegado.
- **Circuito heredado al duplicar un subambiente:** si un ambiente no tiene circuito propio porque lo heredaba de un sector contenedor (ej. Cocina dentro de Sector 2), al duplicarlo se copia `a.circuito ?: o.circuitoDeAmbiente(a)` para que la copia conserve el mismo circuito aunque caiga fuera del sector. Queda marcado como decisión revisable con el electricista.
- **`FileProvider` sin dependencias nuevas:** `androidx.core.content.FileProvider` ya llega transitivamente por `androidx.activity:activity-compose`, por lo que no se agregó ninguna librería en `app/build.gradle.kts`. Se validó con `assembleRelease` (R8/ProGuard + `lintVitalRelease`).
- **Colores de alto contraste en PDF:** sobre papel blanco A4 los textos de estado (verde/ámbar/rojo) y los bordes de ambientes usan versiones oscurecidas para leerse bien tanto en pantalla como impresos, manteniendo la paleta de 8 colores para los círculos de puntos y chips de circuitos.
- **Códigos explícitos de `EstadoObra` en JSON:** guardar `"relevada"`, `"presupuestada"`, `"en_curso"`, `"terminada"` en vez de `enum.name` evita romper datos guardados si algún día se renombra un valor del enum. Compartir `VERSION_DATOS` entre `Modelo.kt` y `Json.kt` mantiene sincronizada la versión por defecto de `Libro` con la que devuelve `libroDesdeJson`.
- **Tema visual guardado en `SharedPreferences` (no en `datos.json`):** el modo oscuro/claro es una preferencia de cada teléfono (como el brillo) y no un dato de obra; guardarlo en `SharedPreferences` evita subir innecesariamente `VERSION_DATOS` y evita que restaurar una copia pise la preferencia visual del otro celular. Arranque por defecto en `Automático` (sigue el sistema).
- **Foto de fondo en `filesDir/fondos/<obraId>.jpg` y orientación EXIF nativa:** se usa `android.media.ExifInterface` del SDK (sin librerías externas) para que fotos tomadas con la cámara no queden giradas 90°, y `versionFondo` en el ViewModel fuerza la recarga del `ImageBitmap` al reemplazar la foto con el mismo nombre de archivo. La foto queda fuera del PDF exportado (solo sirve para calcar) y `opacidad`/`visible` viven en memoria del ViewModel para mantener liviano el JSON (solo archivo, posición y escala). Quitar la foto limpia el archivo físico y no entra en `Historial` para evitar deshacer hacia un archivo borrado.
- **Fotos por punto con `TakePicture` sin permiso `CAMERA`:** al delegar la foto a la app de cámara del sistema vía `FileProvider` (`cacheDir/camara/`), no hace falta declarar ni pedir permiso runtime `CAMERA`. Guardar el archivo temporal en el ViewModel evita perder la captura si la cámara rota la pantalla. Al borrar una foto o un punto con fotos no se apila el paso en `Historial` para que deshacer nunca apunte a un `.jpg` borrado.
- **Copia `.zip` detectada por contenido y con respaldo previo completo:** `Almacen.restaurar(InputStream)` lee los primeros bytes (`PK`) en vez de confiar en extensión o MIME (que Drive/WhatsApp pueden cambiar), extrae en carpeta temporal validando `datos.json` antes de tocar los archivos reales y guarda un `antes-de-restaurar-*.zip` completo antes de pisar.
- **Tablero como cuarta pestaña y disyuntores manuales:** se implementó como pestaña separada (**Tablero**) siguiendo el orden de `Obra.circuitos` (sin campo duplicado de índice) y moviendo térmicas entre disyuntores al editarlas; queda anotado como alternativa a evaluar a futuro una versión integrada arriba/abajo dentro de Circuitos.
- **Claves estables en avisos y sin falsos positivos:** cada `AvisoObra` usa una clave determinista (`regla:circuito:ambiente:tipo`) para poder ignorarlo y persistirlo por obra. `avisosTableroDisyuntor` solo advierte sobre circuitos sin disyuntor cuando la obra ya tiene al menos un disyuntor cargado, para no molestar en obras que no usan esa función. `avisosTomaEnCircuitoDeLuces` excluye tomas especiales (las cubre `avisosTomaEspecialEnCircuitoComun`) para no duplicar avisos sobre el mismo punto.
- **Dinero siempre en `Long` (pesos enteros) y materiales normalizados:** todos los precios, subtotales, ajustes y totales se representan en `Long` (pesos argentinos sin centavos) y los cálculos fraccionarios (`días × valorDía` y `subtotal × % / 100.0`) se redondean con `roundToLong()`, evitando centavos raros de punto flotante. Los nombres de materiales se unifican por `claveMaterial` (minúsculas y sin tildes) para sumar correctamente insumos repetidos entre distintos tipos de punto.
- **Presupuesto separado del plano y sin forzar precios iniciales:** como los precios en Argentina cambian seguido y el electricista todavía no pasó lista propia, el catálogo de materiales trae ejemplos razonables de insumos por punto (editables) pero los precios arrancan en `$ 0` con aviso visible de qué falta cargar. El PDF de presupuesto es un archivo separado (`presupuesto-*.pdf`) listo para mandar directo al cliente por WhatsApp sin mezclar detalles internos del relevamiento.
- **Ofrecimiento del PDF solo en transición real a «Presupuestada»:** `debeOfrecerPdfPresupuesto` solo dispara la tarjeta cuando una obra existente cambia desde otro estado a `Presupuestada` (no al crear una obra vacía nueva ni al editar el teléfono de una obra que ya estaba presupuestada).
- **Puertas ancladas a la pared del ambiente y alturas en 2D:** guardar cada `Puerta` por `(ambienteId, lado, posicion, ancho)` hace que acompañe automáticamente al ambiente al moverlo, se acomode al redimensionar y permita calcular exacto `distanciaPuntoASegmento` contra el vano. Como el plano es 2D en planta, las cotas verticales se modelan con `Ambiente.alturaTecho` y `Punto.alturaPiso` (con atajos de obra `0,3 m`, `1,1 m`, `2,1 m`), calculando sola la distancia al techo.
- **Cableado punto a punto con colores reales, recorridos doblados y contraste en ambos temas:** cada `TramoCable` conecta dos cajas y puede tener hasta 12 `quiebres` (`List<Vertice>`) para seguir paredes, pasillos o esquinas a 90°. Los conductores paralelos se dibujan como polilíneas desplazadas en inglete (`desplazarPolilineaPantalla`, con tope de 2,2× para evitar picos en ángulos agudos) con contorno de contraste automático (claro para Negro en tema oscuro; oscuro para Blanco en tema claro y papel PDF) y trazo rayado verde/amarillo para Tierra. La distancia suma todos los segmentos del recorrido real (reflejada en el plano, `PanelPunto`, `PanelTramo` y PDF) y permite override manual si el tendido sube/baja por pared o cielorraso.

- **Actualizador nativo sin librerías y sin romper el trabajo offline:** `Actualizador.kt` usa `HttpURLConnection` estándar contra `releases/latest` y valida que el APK provenga exclusivamente de `https://github.com/Neflim/electro-defra/` y empiece con cabecera ZIP (`PK`). En el arranque corre en modo silencioso ignorando errores de red para no molestar en obra sin señal; las obras siguen 100 % locales.
- **Reuso de `Punto.nota` como nombre visible en el plano:** en vez de duplicar un segundo campo de texto en `Punto` (que requeriría subir `VERSION_DATOS` y obligar a llenar dos campos), `Punto.nota` ya se usa en cables, búsqueda, cotas y PDF; ahora se muestra debajo del punto en el plano y en el PDF, con atajo de numeración rápida (`Luz 1`, `Luz 2`…) y toggle de autonumeración opcional.

---

## 3. Pendiente, a confirmar y problemas encontrados

### A confirmar / revisar con el electricista
- **Lista inicial de materiales por tipo de punto:** se cargaron ejemplos típicos de obra residencial argentina (`MATERIALES_INICIALES`), todos editables desde Ajustes; ajustar los nombres/cantidades por defecto cuando el electricista pase la lista definitiva de su padre.
- **Pruebas visuales en celular real (v1.0.0):** validar en campo el PDF del plano (con fotos y tablero), el PDF de presupuesto por WhatsApp, el reordenamiento por arrastre en Tablero y el tacto de los controles en ambos temas (claro/oscuro). *(Confirmado por el electricista: duplicar un subambiente conserva el circuito heredado del sector tal como quedó implementado.)*

### Ideas futuras / ajustes post 1.2
- Evaluar a futuro una variante visual del **Tablero** integrado arriba/abajo dentro de la pestaña **Circuitos** para compararla con la cuarta pestaña actual.
- Opcional a futuro: sumar automáticamente los tramos de cableado (`Obra.tramos`) como sugerencia en la lista de materiales cuando el electricista lo quiera usar así.
- Ajustes menores y fixes según devolución del uso real en obra de la `1.2.0`.

### Problemas de entorno encontrados en la PC de desarrollo
1. **`compileSdk 37.1` no estaba instalado en el SDK local:** el SDK estaba en `C:\Program Files (x86)\Android\android-sdk` con `android-36` y `android-37.0`, y Gradle no podía autoinstalar `platforms;android-37.1` sin elevación. Se instaló con `sdkmanager` elevado (script en Descargas) y se configuró `ANDROID_HOME` a nivel de sistema (más `local.properties`, ignorado por git).
2. **Comilla suelta en `PATH` de Windows rompía `:app:testDebugUnitTest`:** el `PATH` del sistema tenía una comilla doble al final de `C:\Program Files\Microsoft SQL Server\170\DTS\Binn"`, lo que cortaba `-Djava.library.path=...` al lanzar `Gradle Test Executor 1` (`ClassNotFoundException: Files`). En PowerShell se resolvió por sesión con `$env:Path = $env:Path.Replace('"', '')` antes de correr `.\gradlew.bat`. Conviene quitar esa comilla de las variables de entorno de Windows en algún momento.
3. **Finales de línea al crear archivos nuevos en Windows:** `git` avisó LF→CRLF en `PdfPlano.kt` y `rutas_archivos.xml` por `core.autocrlf`; `gradlew` sigue en `100755` con LF garantizado por `.gitattributes`.
