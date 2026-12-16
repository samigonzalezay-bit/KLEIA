# KLEIA 1.4

**Versión del panel integrado:** ejecuta `reconstruir.bat` y después `abrir.bat`. El nuevo JAR se genera en `build/KLEIA-redisenio.jar`. El [informe del rediseño](documentos/REDISENIO_KLEIA.md) contiene la guía actual de las pestañas, simulaciones, ejemplos, pruebas y limitaciones. Las secciones históricas de este README describen también la distribución y los accesos de entregas anteriores.

Compilador didáctico de Lenguajes y Autómatas II (Instituto Tecnológico de Tepic), en Java, JavaCC 7.0.13 y Swing. Incluye análisis léxico, sintáctico y semántico, vistas del AST y de la tabla de símbolos, cuatro representaciones de IR, optimización y generación y ejecución real para un subconjunto Intel 8086/DOS.
La interfaz conserva los menus Archivo, Compilar y T.S. de la version adaptada.
Esta version comprueba el programa y genera codigo intermedio para todas sus construcciones.
Ademas incluye un laboratorio que opera modelos declarativos: reconoce cadenas en ER,
AFD, AFND y gramaticas, convierte ER a AFND, determiniza, minimiza y enumera cadenas.
No es un interprete general del programa: el laboratorio no ejecuta sus ciclos,
funciones de usuario ni entradas/salidas. Lee los modelos declarados y sus alfabetos conocidos.

## Inicio rápido desde el código fuente (Windows)

Instala un **JDK 11 o posterior** y comprueba `java -version` y `javac -version`. JavaCC, JWasm, JWlink y DOSBox vienen en `tools/`; Python 3 sólo se usa para las pruebas. Abre PowerShell en la raíz:

```powershell
.\reconstruir.bat build\KLEIA.jar
.\abrir.bat build\KLEIA.jar
```

1. **Abrir** → `examples/unidad4/integrador_8086.kleia`; usa **Semántico** y después **U1 → Árbol de expresiones**. **Nuevo**, **Abrir** y **Guardar** administran el texto; **Léxico** y **Sintáctico** muestran los resultados de sus fases.
2. **Código intermedio** → elige TAC, tripletas, cuádruplos o indirectas. **Copiar** y **Exportar** usan el formato seleccionado.
3. **Optimizar** → compara código, líderes, bloques, grafos y cambios. En **U3 → Técnicas activas** elige las pasadas que quieres probar. La reducción corresponde a instrucciones, no a tiempo de ejecución.
4. **U4 → Entrada y salida** → escribe `4` como entrada. **Correr** genera ASM, ensambla, enlaza y ejecuta; el diagnóstico muestra `Factorial: 24` y las rutas de los artefactos. **U4** también permite elegir IR optimizado y mirilla, ver/guardar ASM, inspeccionar memoria/registros y detener la cadena en OBJ o EXE.
5. **Asistente** construye modelos formales editables. **Operar modelos** los evalúa en el laboratorio Java. Usa `examples/laboratorio_modelos.kleia`; sigue siendo válido aunque no se traduzca a DOS. **Ayuda** abre el manual local.

**Límites 8086:** enteros con signo de 16 bits (`−32768…32767`, con errores al desbordar), texto CP437 de hasta 255 bytes, pila de 512 bytes y arreglos de escalares estáticos en el programa principal. No se traduce `real` (incluida `/`), colecciones dinámicas ni modelos formales. Véase [Unidad 4](UNIDAD_4.md). El analizador del lenguaje conserva enteros de 32 bits, Unicode y modelos. Si Windows mantiene bloqueado el JAR de raíz por una ventana abierta, usa el JAR alternativo de `build`.

[Manual de usuario](MANUAL_USUARIO.md) · [Manual técnico](MANUAL_TECNICO.md) · [Guía de exposición](GUIA_EXPOSICION.md) · [Pruebas](REPORTE_PRUEBAS.md) · [Matriz de cumplimiento](MATRIZ_CUMPLIMIENTO.md)

## Nuevo: opciones y codigo intermedio

Se conserva el editor, los colores y los paneles existentes. Hay una segunda fila de botones:

1. **Asistente**: elige AFD, AFND, ER o Gramatica y captura sus parametros. Incluye ejemplos
   iniciales. `Generar y validar` muestra el codigo y el diagnostico de las tres fases.
   `Usar en editor` solo permite trasladar codigo valido y pide confirmacion si hay cambios sin guardar.
2. **Operar modelos**: trabaja sobre los modelos del editor, vengan de codigo escrito o del
   asistente. Permite validar, probar una cadena (vacia = epsilon), ver transiciones, convertir,
   determinizar, minimizar y generar cadenas, segun el tipo de modelo. La pestaña de intermedio
   incluye tambien la operacion solicitada. `Llevar codigo al editor` conserva esa operacion como KLEIA editable.
3. **Codigo intermedio**: analiza todo el programa antes de generar. En la pestaña Intermedio
   se eligen tres direcciones, tripletas, cuadruplos o tripletas indirectas. Tambien estan en el menu
   Codigo intermedio. Editar el programa invalida todas las vistas anteriores.

Para probar rapidamente las cuatro clases de modelos, abre `examples/laboratorio_modelos.kleia`.
Las operaciones largas se realizan sin bloquear la ventana y tienen boton Cancelar.

Las tres fases son obligatorias para operar o generar IR, incluso con `--solo-sintaxis`.
Los avisos no son errores, pero los alfabetos dinamicos no se operan como si fueran conocidos.
Lee `documentos/INTERMEDIO_Y_MODELOS.md` para contratos, algoritmos y limites.

```powershell
java -jar KLEIA.jar --tac --tripletas --cuadruplos --indirectas examples\integrador.kleia
java -jar KLEIA.jar --modelo=FinalUno --operacion=evaluar --cadena=101 --cuadruplos examples\todas_las_construcciones.kleia
java -jar KLEIA.jar --modelo=TerminaEnUno --operacion=minimizar examples\todas_las_construcciones.kleia
java -jar KLEIA.jar --modelo=Pares --operacion=generar --longitud=4 examples\todas_las_construcciones.kleia
```

El menu de consola `--menu` agrega las opciones 9 (las cuatro representaciones) y 10 (operaciones reales).

## Abrir en Windows

1. Extrae todo el ZIP en una carpeta nueva para evitar mezclar clases anteriores.
2. Entra a `KLEIA_Analizador_Completo/KLEIA_Analizador`.
3. Comprueba `java -version`. Se requiere Java 11 o superior; Java 25 funciona.
4. Haz doble clic en `abrir.bat`.
5. Usa Archivo > Abrir para cargar `examples/integrador.kleia`.
6. Usa Compilar > A. Semantico para revisar las tres fases y presentar el diagnostico semantico.

Desde PowerShell, dentro de la carpeta que contiene abrir.bat:

```powershell
.\abrir.bat
```

Tambien puedes ejecutar directamente:

```powershell
java "-Dfile.encoding=UTF-8" -jar .\KLEIA.jar
```

Para lanzar la versión reconstruida en una ruta alternativa:

```powershell
java "-Dfile.encoding=UTF-8" -jar .\build\KLEIA.jar
```

## Estilo de la interfaz

Se conserva la distribucion del editor a la izquierda, resultados a la derecha y diagnostico debajo, junto con los menus originales.

- Tema claro con cabecera azul oscuro y acentos violeta.
- Editor oscuro con palabras reservadas, cadenas, numeros, funciones y comentarios en distintos colores.
- Numeros de linea y posicion actual del cursor.
- Botones directos de Nuevo, Abrir, Guardar y las tres fases.
- Acceso directo a Tokens, Id, F. Fijas, F. Uso y Fija; el menu T.S. incluye tambien Modelos y Func. Usuario.
- Pestana Partes del programa con el nombre, rango de lineas/columnas y categoria de cada elemento.
- Filas alternadas y texto completo de celdas al colocar el cursor sobre ellas.
- Diagnosticos verdes, rojos o ambar segun su estado.
- Archivo modificado marcado con asterisco.
- Ctrl+N, Ctrl+O, Ctrl+S, F5, Ctrl+Z y Ctrl+Y.

El resaltado es visual y admite codigo incompleto mientras escribes; la validacion la realizan los analizadores.

Vista de referencia: documentos/Interfaz.png.

## Usar la ventana

- Archivo > Nuevo, Abrir y Guardar administran el codigo. Al guardar un archivo nuevo, escribe la extension .kleia.
- Compilar > A. Lexico muestra tokens y posiciones.
- Compilar > A. Sintactico muestra el reconocimiento de la gramatica.
- Compilar > A. Semantico muestra errores y avisos de la comprobacion estatica.
- Compilar > Partes del programa muestra donde empieza y termina cada declaracion, funcion, modelo formal o instruccion.
- T.S. > Fija muestra palabras y signos fijos; Id muestra variables, parametros, iteradores y simbolos internos de los modelos; Modelos muestra ER, AFD, AFND y gramaticas; Func. Fijas muestra las funciones nativas; Func. Usuario muestra las funciones declaradas por el programa; Func. Uso muestra las funciones que utiliza el programa.
- Al editar el texto, se invalidan los resultados anteriores. Las tablas se calculan de nuevo para el contenido actual.
- El semantico solo se inicia si el lexico y el sintactico son correctos.
- Los avisos informativos no convierten un programa en rechazado. Los errores si lo hacen.

## Consola

Todos estos comandos se ejecutan desde la carpeta del proyecto:

```powershell
.\analizar.bat
.\analizar.bat examples\semantico_correcto.kleia
java "-Dfile.encoding=UTF-8" -jar KLEIA.jar --tokens --reglas --tablas --partes examples\integrador.kleia
java "-Dfile.encoding=UTF-8" -jar KLEIA.jar examples\error_semantico_tipos.kleia
java "-Dfile.encoding=UTF-8" -jar KLEIA.jar --solo-sintaxis examples\error_semantico_tipos.kleia
java "-Dfile.encoding=UTF-8" -jar KLEIA.jar --menu
```

Por defecto se revisan las tres fases. `--solo-sintaxis` permite aceptar/rechazar por lexico y sintaxis al estudiar esas fases, aunque un programa tenga errores semanticos. `--tokens`, `--reglas`, `--tablas` y `--partes` agregan sus resultados a la salida. `--menu` abre un asistente interactivo para analizar un archivo por fases, consultar las tablas o generar un modelo formal (ER, AFD, AFND o gramatica) pidiendo alfabeto, estados, transiciones y demas parametros.

Codigo de salida: 0 significa aceptado en el modo elegido; 1 significa rechazo del analisis; 2 significa argumentos o archivo incorrectos.

## Cambios principales

- Se analiza un arbol interno de expresiones e instrucciones, en lugar de revisar solo el primer token de una asignacion.
- Los ambitos tienen una relacion padre/hijo: se conserva el ambito de funcion al salir de un si o ciclo.
- Se comprueban nombres, inicializacion, constantes, operadores, parametros, retornos, colecciones y metodos.
- Las signaturas de funciones se recopilan antes del recorrido, permitiendo llamadas adelantadas y recursion.
- La validacion de modelos distingue nombres internos de estados/no terminales de variables del programa.
- El AFD exige una transicion por cada estado y simbolo cuando el alfabeto es conocido.
- Los mensajes incluyen categoria, linea y columna. Los avisos identifican restricciones dependientes de datos de ejecucion.
- Se respeta el contrato de la propuesta: no se convierte entero a real implicitamente. Usa aReal, aEntero o aCadena.
- La division produce real; el residuo exige enteros.
- El ejemplo todas_las_construcciones.kleia fue corregido para consultar la cima antes de extraer el unico elemento de la pila.
- Las tablas se presentan separadas y ordenadas: fijas, identificadores, modelos, funciones nativas, funciones del usuario y funciones usadas por el programa.
- La consola y la interfaz delimitan cada parte del programa con su rango y categoria, y el menu interactivo genera modelos formales solicitando sus parametros.

Lee `documentos/SEMANTICO.md` para el detalle de reglas, arquitectura y limites.
Los documentos Word de diseno conservan la version 1.1 como antecedente: sus afirmaciones sobre fases aun no implementadas describen esa entrega anterior. Este README, SEMANTICO.md y las fuentes describen el comportamiento actual.

## Reconstruir

Necesitas un JDK 11 o superior con java, javac y jar en PATH:

```powershell
.\reconstruir.bat
```

El script regenera JavaCC en un directorio de compilación, compila las fuentes a bytecode Java 11 y empaqueta el JAR. Acepta una ruta opcional (por ejemplo `build\KLEIA.jar`). Conserva los artefactos DOS de ejecuciones previas. JavaCC no se necesita en el classpath al ejecutar la aplicación.

Fuentes propias:

- `src/Analizador.java`: coordinacion, API y consola.
- `src/VentanaKleia.java`: interfaz Swing.
- `src/EstiloKleia.java`: colores, botones, iconos y tablas.
- `src/EditorKleia.java`: resaltado visual, numeracion y deshacer.
- `src/SintaxisSemantica.java`: construccion del arbol interno desde tokens validados.
- `src/AnalizadorSemantico.java`: tablas, tipos, flujo y modelos.

Fuentes generadas: Kleia.java, KleiaTokenManager.java, KleiaConstants.java, Token.java, SimpleCharStream.java, ParseException.java y TokenMgrError.java. Regenerarlas sobrescribe esas clases.

## Pruebas

Para repetir las pruebas necesitas Python 3 y Java:

```powershell
python tests\pruebas.py
python tests\semantico.py
python tests\nuevas.py
```

Con un JDK tambien puedes ejecutar `tests\verificar_interfaz.bat` para comprobar los componentes Swing sin abrir una ventana y generar vistas en tests/vistas.

Las primeras verifican léxico y sintaxis; las segundas verifican semántica y sus bloqueos. Define `$env:KLEIA_JAR='build/KLEIA.jar'` para usar el JAR alternativo. [Reporte de pruebas](REPORTE_PRUEBAS.md) incluye la prueba diferencial de ejecutables DOS.

La interfaz se compilo y sus componentes reales de Swing se renderizaron para revisar colores, tablas y tamanos. Tambien se verificaron acciones, invalidacion de resultados, resaltado, deshacer y literales largos. Esta comprobacion no reemplaza una prueba de la ventana nativa en Windows.

## Referencias

Las reglas pertenecen al proyecto KLEIA. La construccion con JavaCC sigue el enfoque del capitulo 5 de Java a tope: Traductores y compiladores con Lex/Yacc, JFlex/Cup y JavaCC, Sergio Galvez Rojas y Miguel Angel Mora Mata, edicion electronica 2005.

JavaCC incluido: 7.0.13. Licencia: tools/LICENSE-JavaCC.txt.
Documentacion oficial: https://javacc.github.io/javacc/documentation/grammar.html
