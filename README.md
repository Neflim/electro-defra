<p align="center">
  <img src="docs/icono.png" alt="Electro Defra" width="120" height="120" />
</p>

<h1 align="center">Electro Defra</h1>

<p align="center">
  App de Android para relevar instalaciones eléctricas: dibujás el plano de la casa con
  rectángulos, marcás tomas, luces y térmicas, y te avisa cuando un circuito se pasa de bocas.
  Sin cuentas ni internet: todo queda en el celular.
</p>

## Instalar

1. Desde el celular, entrá a **Releases** y bajá `electro-defra.apk` del release más nuevo.
2. Abrilo. Android te va a pedir permiso para instalar apps desde el navegador: aceptalo.

## Cómo se usa

1. **Nueva obra:** el nombre (por ejemplo, el de la casa), dirección, datos del cliente (nombre y
   teléfono) y el estado (**Relevada**, **Presupuestada**, **En curso** o **Terminada**). En la
   lista de obras podés filtrar por estado, y al pasar una obra a **Presupuestada** la app te ofrece
   generar el PDF de presupuesto en el momento.
2. **Plano:** tocá **Ambiente** y aparece un rectángulo. Arrastralo para moverlo y arrastrá
   cualquiera de las 4 esquinas para cambiarle el tamaño (se acomoda de a 25 cm y las paredes se
   enganchan automáticamente a los bordes de otros ambientes). Con el lápiz le ponés nombre, medidas
   exactas y **altura de techo** (opcional), podés sumar **puertas** en cualquiera de sus paredes, y
   con **Duplicar** lo copiás con sus puntos, puertas y cables al lado. Con dos dedos acercás y
   alejás. Arriba a la derecha tenés **Ver distancias** (prende o apaga a la vez las cotas a paredes
   y alturas desde el piso de todos los puntos del plano), **Fondo transparente** (atenúa los
   ambientes para resaltar el cableado), **Foto de fondo** (para calcar un plano en papel calibrando
   escala con dos puntos y opacidad), **Deshacer** (hasta los últimos 30 cambios) y **Encuadrar**.
3. **Circuito de cada ambiente:** tocá el ambiente y elegí el circuito. Los puntos que pongas
   adentro van a ese circuito.
4. **Puntos, nombres, cableado y cotas:** elegí un tipo en la barra de abajo (térmica, luz, toma,
   llave…) y tocá el plano para ir poniéndolos (podés activar **Numerar: Sí** para que se numeren
   solos como `Luz 1`, `Luz 2`…). Al tocar un punto podés ponerle un **nombre visible en el plano y
   en el PDF** (con atajo `+ Luz 1`), ver sus **cotas automáticas** (distancia a las paredes más
   cercanas, a la esquina y a la puerta), cargar su **altura desde el piso** (con atajos rápidos
   `0,3 m`, `1,1 m`, `2,1 m`, calculando sola la distancia al techo) y sacarle o adjuntar fotos. Con
   la herramienta **Cable** unís dos cajas y elegís los **colores reales de conductores** (negro,
   verde/amarillo tierra, azul, rojo, blanco, violeta, amarillo y marrón). Al tocar un cable podés
   doblarlo para seguir las paredes (atajos **Recto**, **En L 1**, **En L 2**, **+ Quiebre**, o
   arrastrando los puntos azules y el `+` del tramo con enganche magnético a paredes y ángulos de
   90°); la distancia se recalcula sola a lo largo del recorrido o podés cargarla a mano.
5. **Circuitos:** cuántas bocas lleva cada uno contra su límite, en verde, ámbar (lleno) o rojo
   (se pasó). Podés elegir el **tipo de circuito** (**Luces**, **Tomas**, **Especial** o sin tipo),
   que sugiere límite de bocas y amperaje de la térmica (todo editable), y asignarlo a un disyuntor.
   Además muestra **avisos** automáticos (toma en circuito de luces, luz en circuito de tomas, toma
   especial en circuito común, térmica alta para el tipo o incoherencias con el disyuntor) que se
   pueden ignorar por obra.
6. **Tablero:** agregás los disyuntores con su amperaje y ves debajo sus térmicas en orden. Arrastrá
   desde los puntos de la derecha para reordenarlas, tocá el lápiz para cambiar amperaje o
   disyuntor, o tocá una térmica para resaltar sus ambientes en el plano. El tablero también sale en
   el PDF.
7. **Resumen:** lo que hay en cada ambiente, en toda la obra, el **presupuesto estimado** (mano de
   obra por día, materiales valorizados, `%` de ajuste y fecha de validez, con **PDF de presupuesto**
   aparte del plano y **Compartir presupuesto en texto** listo para mandar por WhatsApp), la **lista
   automática de materiales** (puntos + térmicas + disyuntores + caño y cable si cargaste el largo
   aproximado de cada circuito, lista para compartir) y una lista buscable de los puntos con nota o
   foto (al tocar uno saltás directo al plano con ese punto elegido y centrado). **Exportar plano en
   PDF** genera un PDF con el dibujo (incluyendo puertas y cableado a color con distancias entre
   cajas), los puntos, la leyenda, los circuitos, el tablero, el resumen por ambiente y (si lo
   activás) la **planilla de ubicación y medidas por caja** y las fotos al final; **Compartir
   resumen en texto** lo manda como texto por WhatsApp o donde quieras.
8. **Ajustes:** elegís el tema de la app (**Automático**, **Oscuro** o **Claro**, ideal al sol en
   obra), editás los tipos de punto junto con los **materiales que lleva cada punto**, cargás los
   **precios** (valor por día de trabajo y precio de cada material), hacés copias de seguridad y
   podés **buscar e instalar actualizaciones** directo desde GitHub Releases (tus obras siguen
   100 % en el celular; solo usa internet si buscás actualizaciones).

### Cómo cuenta

- Cada circuito tiene su **límite de bocas**: arranca en 15 y se cambia en cada uno.
- Suman las luces, las tomas y las tomas especiales. Las térmicas y las llaves se dibujan pero no
  suman. En **Ajustes → Tipos de punto** cambiás eso, los colores y las letras, o agregás tipos.
- Un ambiente adentro de otro (la cocina dentro del sector 2) toma el circuito del de afuera,
  salvo que le elijas uno propio.
- A un punto suelto se le puede elegir otro circuito (por ejemplo, la toma de la heladera). En el
  plano se marca con un puntito blanco.
- Si movés un ambiente, se lleva sus puntos y los ambientes que tiene adentro.

## Dónde están los datos

En la carpeta privada de la app: `datos.json`, los fondos de plano en `fondos/` y las fotos de los
puntos en `fotos/`. Antes del primer cambio de cada día se guarda una copia aparte. En
**Ajustes → Copia de seguridad** podés guardar una copia completa en `.zip` (obras, fotos y fondos,
por ejemplo en Drive) y restaurarla en otro teléfono; también acepta copias viejas en `.json`.

## Compilar

```sh
./gradlew testDebugUnitTest assembleRelease
```

Cada push a `main` compila, corre las pruebas y publica un release nuevo con el APK
(`.github/workflows/release.yml`).

### Clave de firma

Android solo actualiza una app si la versión nueva está firmada con la misma clave que la
anterior. Sin una clave propia, cada release se firma con una temporal y para actualizar hay que
desinstalar.

Se puede usar la misma clave que Cuentas Claras. En GitHub: **Settings → Secrets and variables →
Actions → New repository secret**:

| Nombre | Valor |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | el mismo que en Cuentas Claras |
| `ANDROID_KEYSTORE_PASSWORD` | el mismo que en Cuentas Claras |
| `ANDROID_KEY_ALIAS` | `cuentasclaras` (si hiciste una clave nueva con otro alias, ese alias) |

## Créditos

- Diseño igual al de [Cuentas Claras](https://github.com/Neflim/cuentas-claras) y la
  [Mezcladora](https://github.com/Neflim/mezcladora).
- Íconos de [Lucide](https://lucide.dev) (licencia ISC).
- Hecha con ayuda de Claude.
