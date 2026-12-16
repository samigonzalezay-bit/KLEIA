# KLEIA · Panel integrado y simulaciones

## Inicio rápido

En Windows, desde la raíz del proyecto, con JDK 11 o posterior:

```powershell
.\reconstruir.bat
.\abrir.bat build\KLEIA-redisenio.jar
```

El JAR nuevo se genera en `build/KLEIA-redisenio.jar`. El JAR de raíz era un cambio previo del equipo y se conserva. También se puede elegir un destino de compilación explícito. Se necesitan los directorios `tools/`, `examples/` y la documentación para las herramientas DOS y Ayuda; el compilador no necesita JavaCC durante la ejecución. `analizar.bat` usa el JAR recién construido si está presente. `abrir.bat KLEIA.jar` permite abrir explícitamente el artefacto anterior.

1. Abre un `.kleia`, escribe uno en el **Editor** o usa el **Asistente**. Guarda en UTF-8. Para las expresiones del asistente, escribe declaraciones, asignaciones y expresiones (una por línea); agrega declaraciones para proporcionar valores a las variables.
2. **Compilar** prepara todas las vistas sin usar herramientas DOS. **Correr** prepara las mismas vistas y, si el destino es compatible, ejecuta JWasm → JWlink → DOSBox. Escribe las respuestas, una por línea, en **Consola → Entrada DOS** antes de correr. Si hay errores, abre **Tablas → Dinámicas** y haz doble clic en un diagnóstico con línea conocida.
3. Usa las pestañas para pasar de la fuente a resultados y simulaciones. La consola inferior se puede redimensionar. Editar invalida los resultados de la fuente anterior. **Compilar → Cancelar proceso actual** cancela el trabajo activo.
4. **Tablas fijas** está disponible sin compilar: palabras, signos, códigos de JavaCC y funciones nativas. **Dinámicas** muestra los identificadores, modelos, funciones y diagnósticos de la fuente analizada. Los tokens del programa se consultan en **Léxico**. Selecciona filas antes de pulsar **Copiar selección** en las tablas que ofrecen ese botón.
5. Usa **Iniciar**, **Anterior**, **Siguiente paso**, **Reproducir/Pausar/Continuar**, **Reiniciar**, **Finalizar** y el selector de velocidad. El cian indica el nodo o la transición activos. Pulsa **Ajustar** para encuadrar, gira la rueda para acercarte y arrastra para desplazar. Los diagramas admiten exportación PNG.

## Inventario y cobertura

| Área | Punto de partida | Resultado del trabajo |
|---|---|---|
| Sintaxis y léxico | Gramática JavaCC, lexer, CLI, tokens por posición y partes del programa | Se conservan reglas, códigos, CLI y archivos `.kleia`. Se añadió el selector/recorrido léxico enlazado al fuente, el AST de programa integrado y diagnósticos navegables. |
| Semántica (unidad 1) | Comprobador y AST compartido; tipos, compatibilidad, funciones, parámetros, ámbitos, referencias, advertencias y símbolos. El visualizador tenía un árbol de carpetas para ámbitos y recorridos de expresiones | Se conservan las vistas y se añade el gráfico de ámbitos, el recorrido de declaraciones y el valor numérico deducido por el comprobador. El postorden muestra operandos antes del operador. |
| Tablas | Palabras/signos, funciones nativas y tablas del programa, ligadas a las acciones de análisis | Catálogo fijo independiente del análisis, a partir del lexer y las firmas del comprobador. Columnas originales conservadas; códigos y grupos de consulta añadidos. Tablas con filtros y copia en las vistas principales. |
| Modelos | Asistente para cuatro modelos; operaciones Java de validación, evaluación, conversión, minimización y generación; visualizador de recorridos AFD/AFND, árbol ER estático y un testigo Earley | Selección por modelo y caso literal, formulario aritmético, construcción de Thompson por fragmentos, trazas de subconjuntos y particiones, derivaciones izquierda/derecha y segundo árbol cuando la búsqueda acotada lo encuentra. |
| Intermedio (unidad 2) | TAC, tripletas, cuádruplos e indirectas; correspondencia con fuente y emisión reproducible | Las cuatro vistas, exportación y reproductor se integran automáticamente. Los bloques y el CFG se pueden consultar en la misma sección. |
| Optimización (unidad 3) | Pasadas conservadoras configurables, bitácora de transformaciones y CFG antes/después | Los algoritmos se conservan. Se añade la tabla de cambios y la navegación por bloques con su TAC. Las métricas son de instrucciones, no de tiempo de ejecución. |
| Generación (unidad 4) | ASM Intel 8086 real, memoria y uso de registros, JWasm/JWlink/DOSBox, I/O y artefactos | Flujo preservado; recorrido de la emisión TAC ↔ ASM, mapa de segmentos, tabla de ubicaciones y vista explícita de uso estático de registros. |
| Editor, GUI y entrega | Swing, resaltado, numeración, deshacer/rehacer; ventanas de resultados, documentación, ejemplos y scripts | Panel de una ventana con estados reales, asistente y Ayuda integrados, guardado con otro nombre, búsqueda/reemplazo y protección ante cambios sin guardar. |

## Qué representa cada simulación

- **AFD/AFND:** traza del evaluador Java. El paso incluye el símbolo, el conjunto anterior, los destinos, la clausura ε y el resultado al terminar. La clausura usa un conjunto de visitados para evitar ciclos. Se pueden editar las cadenas y revisar el historial del recorrido.
- **ER:** árbol del patrón y AFND de Thompson. La pestaña de construcción reproduce estados y aristas registrados al emitir cada literal, concatenación, unión o cierre. En **Operar modelos**, determinizar registra los destinos directos y sus clausuras; minimizar registra el refinamiento de los grupos alcanzables. Se conservan los diagramas de ambos modelos y la procedencia.
- **Gramáticas:** Earley decide pertenencia y registra inserciones por predicción, escaneo y completado; la vista también expande los nodos del testigo real en orden izquierdo o derecho. Un recorrido auxiliar acotado por la izquierda busca otro árbol distinto. Encontrar dos prueba ambigüedad para esa cadena. Encontrar solo uno no demuestra unicidad. Un límite de Earley indica resultado inconcluso; no se presenta como rechazo.
- **Aritmética:** el AST fija precedencia y agrupación. Las notaciones se derivan de él. Los valores que se muestran provienen del análisis estático; si el comprobador no deduce un valor no se sustituye por un dato inventado. Las asignaciones y las expresiones se vinculan al TAC por ubicación en la fuente.
- **Programa completo:** los reproductores de tokens, símbolos, bloques, IR, cambios, ASM y ubicaciones recorren datos registrados o resultados ordenados del compilador. No equivalen a una traza de instrucciones ejecutadas. La salida DOS, el estado y los artefactos sí corresponden a la ejecución real.

## Programas para comprobarlo

Todos se pueden abrir desde **Ayuda → Ejemplos**.

| Archivo | Resultado o comprobación |
|---|---|
| `examples/redisenio/afd.kleia` | `101` aceptada y `10` rechazada; alternar casos en Autómatas. |
| `examples/redisenio/afnd.kleia` | `01` aceptada, dos estados activos tras `0` y ciclo ε; usar **Operar modelos → Determinizar**. |
| `examples/redisenio/er.kleia` | `001` aceptada; reproducir **Construcción de Thompson**. |
| `examples/redisenio/gramatica.kleia` | `0011` y ε aceptadas; `0101` rechazada. |
| `examples/redisenio/aritmetica.kleia` | Precedencia y asignación; los valores impresos en DOSBox son `11` y `20`. |
| `examples/redisenio/multiples.kleia` | Cinco modelos y varias expresiones, casos por modelo, dos árboles para `000` en `Ambigua`; IR válido y backend no compatible. |
| `examples/unidad1/arbol_ambitos.kleia` | Ámbitos, usos y expresiones. |
| `examples/unidad2/flujo_llamadas.kleia` | Fuente ↔ TAC, temporales, bloques y CFG. |
| `examples/unidad3/optimizaciones.kleia` | Bitácora y comparación de pasadas. |
| `examples/unidad4/integrador_8086.kleia` | Programa completo, entrada `4`, salida `Factorial: 24`; mapa de memoria y archivos ASM/OBJ/EXE. |
| `examples/modelos_visuales.kleia` | Conversiones y minimización; el AFD minimizado elimina `sobrante`. |

## Arquitectura y archivos

Se mantuvo Java/Swing para reutilizar el compilador, componentes Java2D, trabajadores asíncronos y herramientas DOS sin dependencias nuevas. `Analizador` coordina JavaCC y el comprobador; el AST se comparte con IR y con las vistas. `VentanaKleia` publica el resultado de una instantánea capturada en **Compilar** o **Correr**. Un trabajador cancelado o reemplazado no publica una instantánea antigua. Las operaciones evaluadas por separado también se ejecutan fuera del hilo de interfaz. Las vistas de cada modelo se montan al seleccionarlo; las cadenas literales y sus trazas acotadas se preparan en segundo plano.

- **Fuentes cambiadas en esta etapa:** `Analizador.java`, `AnalizadorSemantico.java`, `SintaxisSemantica.java`, `ModelosFormales.java`, `OperacionesModelo.java`, `LaboratorioModelos.java`, `AsistenteModelos.java`, `VentanaKleia.java`, `EstiloKleia.java`, `EditorKleia.java`, `DiagramaKleia.java`, `ReproductorPasos.java`, `VistasModelos.java`, `VistasCompilador.java` y `VistasCodigo.java`, en `src/`.
- **Fuente nueva:** `src/CasosModelo.java` prepara casos declarativos mediante el AST y los evaluadores existentes.
- **Construcción y ejecución:** `reconstruir.bat`, `abrir.bat`, `analizar.bat`; artefacto local `build/KLEIA-redisenio.jar`. Se conservaron los binarios de JWasm, JWlink y DOSBox.
- **Pruebas:** nueva `tests/PruebaPanelIntegrado.java`; se adaptaron `InterfazPrueba.java`, `NuevasPruebas.java`, `PruebaVistas.java` y `PruebaLaboratorioVisual.java` al panel y se conservaron sus verificaciones de compilador. Las pruebas del compilador DOS y su comparación original/optimizado no se modificaron.
- **Ejemplos y documentación:** seis programas nuevos en `examples/redisenio/`; este informe y una referencia desde el README y el manual. Los documentos académicos `UNIDAD_1.md` a `UNIDAD_4.md` siguen accesibles desde Ayuda.

## Verificación real en Windows

| Prueba | Antes | Después |
|---|---:|---:|
| `tests/pruebas.py` | 45/45 | 45/45 |
| `tests/semantico.py` | 174/174 | 174/174 |
| `tests/nuevas.py` | 588 comprobaciones + 14 casos CLI | 588 comprobaciones + 14 casos CLI |
| `PruebaCompilador8086` | 17 pares original/optimizado ejecutados | 17 pares ejecutados; salidas y estados iguales en los casos probados |
| `PruebaReconocimiento8086` | No existía para modelos | 79 comprobaciones: AFD, AFND, ER, GLC y programa con varios modelos se bajan a TAC con tablas en DS, se enlazan una vez y se reejecutan en DOSBox; original/optimizado coinciden con el evaluador Java; el límite de cadena en GLC devuelve DOS=8 |
| `PruebaGraficos1366` | Fallaba el lienzo (70 px) y la consola | 25 capturas Robot a 1366×768; todos los lienzos ≥95 px y resaltados cian visibles |
| `PruebaArbol`, `PruebaOptimizacion`, `PruebaLaboratorioVisual`, `PruebaCorrerUI`, `verificar_interfaz.bat` | Correctas | Correctas; Correr devuelve `Producto: 72`, y el integrador visual comprueba `Factorial: 120` |
| `PruebaVistas` | Correcta en modo headless | Correcta; se probó también la apertura de la ventana nativa |
| `PruebaPanelIntegrado` | No existía | Correcta; comprueba casos precalculados, selección, ida/retroceso Thompson, segundo árbol, precedencia, archivos UTF-8, incompatibilidad e invalidación |

### Correcciones de la última iteración

- **Lienzos de diagrama:** el bloque de simulación del autómata pasó a una sola fila (entrada, reproducción y acciones); la leyenda se movió a la barra de herramientas y el detalle de paso a dos líneas. Así el lienzo conserva altura real incluso con el selector de modelo y de caso.
- **Resaltado y etiquetas:** el trazo cian activo y el tamaño tipográfico se ajustan a la escala del lienzo, de modo que el recorrido y las etiquetas siguen siendo visibles aunque el diagrama se ajuste a un espacio pequeño.
- **Consola:** la contracción calcula el espacio después de fijar el divisor, por lo que la barra colapsada queda por debajo de 45 px; expandir/contraer por arrastre y por botón conserva la altura previa.
- **Comparaciones del laboratorio:** original y resultado se dibujan en modo compacto (diagrama, zoom, exportar, ampliar y reproducción), sin duplicar el detalle textual; la simulación completa sigue en **Simulación → Ejercicios**.
- **Memoria:** el mapa de segmentos ocupa el 45 % del alto para que el lienzo sea legible; el detalle sigue desplazable.
- **Backend formal 8086:** `Reconocimiento8086` baja AFD, AFND, ER (Thompson→determinizar) y gramáticas (reconocimiento por intervalos) a funciones TAC y tablas `DATA_WORDS`, con guardas de límite y código DOS 8 para cadenas que exceden el presupuesto. Se conserva el flujo JWasm → JWlink → DOSBox para expresiones y programas completos.

Además se analizaron los seis ejemplos nuevos y se ejecutó `aritmetica.kleia` en DOSBox. Las capturas generadas por las pruebas quedan en `build/evidencias-kleia/` y `tests/vistas/`.

```powershell
.\reconstruir.bat build\KLEIA-formal.jar
$env:KLEIA_JAR = 'build/KLEIA-formal.jar'
python tests/pruebas.py
python tests/semantico.py
python tests/nuevas.py
.\tests\verificar_interfaz.bat
javac -encoding UTF-8 --release 11 -cp build/KLEIA-formal.jar -d build tests/*.java
java -cp 'build/KLEIA-formal.jar;build' PruebaPanelIntegrado
java -cp 'build/KLEIA-formal.jar;build' PruebaReconocimiento8086
java '-Djava.awt.headless=true' -cp 'build/KLEIA-formal.jar;build' PruebaLaboratorioVisual
java '-Djava.awt.headless=true' -cp 'build/KLEIA-formal.jar;build' PruebaCorrerUI
java -cp 'build/KLEIA-formal.jar;build' PruebaCompilador8086
java -cp 'build/KLEIA-formal.jar;build' PruebaVistas
java -cp 'build/KLEIA-formal.jar;build' PruebaGraficos1366 build/evidencias-formal-1366
```

## Alcance pendiente

- KLEIA conserva el evaluador Java para **modelos declarativos**, no un intérprete general. La vista de casos toma referencias directas a modelos declarados con cadenas literales y las evalúa como ejercicios, aunque aparezcan dentro de un bloque. No simula el flujo de funciones ni la mutación de modelos. Los constructores y alfabetos dependientes de ejecución no producen un diagrama estático ficticio. El procesamiento automático precalcula hasta ocho cadenas por modelo y 48 en total; las demás se pueden probar manualmente.
- En DOSBox se captura la entrada previa, salida y código de estado. No hay depurador integrado para registros, variables en ejecución o traza de CPU. Siguen vigentes los límites de tipos y rangos especificados en `UNIDAD_4.md`. Los artefactos y la equivalencia comprobada son de los casos ejecutados, no una prueba formal universal.
- Se conservan los límites del laboratorio (256 símbolos por cadena, 2048 estados al determinizar, 512 tokens ER y 1 000 000 de operaciones de reconocimiento Earley). Para un segundo árbol se buscan hasta 40 expansiones por camino, hasta 6500 unidades de trabajo y cadenas de hasta 48 símbolos. No se prueba ausencia de ambigüedad. La traza de Earley muestra hasta las primeras 768 inserciones; el límite de visualización no cambia el resultado de reconocimiento.
- No se automatizaron los diálogos nativos de confirmación, el selector de destino, el portapapeles ni todos los gestos y velocidades. Las operaciones de archivo se probaron en el panel con archivos temporales; para validar confirmaciones manualmente, edita sin guardar y prueba **Nuevo**, **Abrir**, **Usar en editor** y cerrar; **Cancelar** debe conservar el texto.
