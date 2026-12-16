# KLEIA 1.4: asistente, laboratorio e intermedio

## Dos formas de entrada, una sola validacion

El asistente genera el mismo KLEIA que se puede escribir en el editor. No omite fases:
JavaCC tokeniza y reconoce el programa, el semantico comprueba nombres, tipos, flujo
y componentes de los modelos. Un error en cualquier fase bloquea laboratorio e IR.
No se reemplaza trabajo sin guardar sin pedir confirmacion.

El asistente captura AFD, AFND, ER y gramaticas; las transiciones y producciones se
introducen una por linea con un ejemplo visible. No es un editor grafico de nodos.
Las dos rutas llegan al boton **Operar modelos** y al boton **Codigo intermedio**.

## Operaciones implementadas realmente

- **AFD/AFND:** reconocimiento por conjuntos de estados, con cierre epsilon antes y
  despues de consumir cada simbolo. Un simbolo ajeno al alfabeto rechaza la cadena.
  Se presenta el recorrido, incluido el conjunto vacio si no hay transicion.
- **ER:** construccion de Thompson, con concatenacion, alternativa, estrella,
  epsilon y lenguaje vacio. No se traduce a una expresion regular de Java.
- **AFND a AFD:** construccion por subconjuntos. Incluye el subconjunto vacio
  como sumidero cuando corresponde y completa el alfabeto declarado.
- **Minimizacion:** primero se obtiene el AFD alcanzable y completo; luego se
  refinan particiones de estados finales/no finales hasta estabilizarlas.
- **Gramaticas:** reconocimiento Earley, incluyendo epsilon, recursion izquierda,
  ambiguedad y ciclos. Se informa la cantidad de items por posicion. No se confunde
  una derivacion no encontrada por limite de profundidad con rechazo.
- **Generacion (ER/gramatica):** enumera candidatas por longitud y las reconoce.
  El parametro es longitud maxima en simbolos, no numero de resultados.
- **Ver transiciones:** muestra una tabla textual, no dibuja un grafo grafico.

Los simbolos se consumen como puntos de codigo Unicode, no como unidades UTF-16.
`reconocerGramatica(gramatica, cadena) -> logico` se agrega a las funciones nativas
para representar la comprobacion de cadenas de gramaticas tambien en el codigo generado.

### Alcance importante

El laboratorio opera **declaraciones de modelos**, no interpreta el resto del programa.
Los alfabetos deben ser literales o combinaciones conocidas mediante union,
interseccion y diferencia. Si dependen de entrada, llamadas de usuario o modificaciones
que no se interpretan, la operacion se bloquea explicitamente en vez de inventar valores.
Los modelos obtenidos con `crearAFD`, `crearAFND` o funciones de usuario no se cargan
como declaraciones del laboratorio. Sus llamadas si tienen IR.

La ejecucion general de `mostrar`, `leer`, ciclos o funciones de usuario en un programa
KLEIA sigue pendiente. Escribir una llamada nativa permite analizarla y generar su IR;
para realizar una operacion real se usa el laboratorio o `--modelo=... --operacion=...`.

### Limites explicitos

- Cadena: hasta 256 simbolos.
- ER operable: hasta 512 tokens.
- Determinizacion: hasta 2048 subconjuntos.
- Earley: hasta 1 000 000 pasos de trabajo. Si se exceden, se informa resultado
  no concluyente; nunca se presenta como cadena rechazada.
- Generacion: longitud 0 a 12, hasta 10 000 candidatas y 1000 resultados.
  Si se alcanza un tope, el listado se marca **parcial**, no exhaustivo.

## Codigo intermedio

`CodigoIntermedio.generar` exige un informe completamente valido y recorre el arbol
interno, no hace sustituciones de texto. No modifica la gramatica ni las clases generadas
por JavaCC. Las cuatro salidas provienen de la misma lista de instrucciones:

1. **Tres direcciones:** asignaciones, temporales, operadores, etiquetas y saltos.
2. **Cuadruplos:** indice, operador, argumento 1, argumento 2, resultado y linea fuente.
3. **Tripletas:** indice, operador y dos argumentos. Los valores temporales de una
   sola definicion se referencian con `(indice)`. STORE escribe variables o ranuras
   temporales mutables; no se ocultan asignaciones en un campo de resultado extra. Los saltos referencian el índice de `LABEL` y `PARAM_DEF` conserva el destino y el tipo en su segundo argumento.
4. **Tripletas indirectas:** almacen de tripletas y tabla separada `pN -> (N)`.
   La tabla de punteros conserva el orden estático del IR de entrada; una rama o ciclo determina el orden real durante la ejecución. Se puede regenerar la representación sobre el IR optimizado.

Las etiquetas de salto son simbolicas y estan definidas en LABEL. Los nombres de variables
incluyen un sufijo de ambito; `$tN` identifica temporales internos y no colisiona con KLEIA.
La numeracion de tripletas/cuadruplos comienza en cero.

Se cubren declaraciones, constantes, operadores, cortocircuito, indices, propiedades,
literales de colecciones/mapas, llamadas y metodos, funciones y parametros, retornos,
si/sino, mientras, repetir, para cada, segun, romper y continuar. `repetir` evalua su
cantidad una vez y `continuar` pasa por el incremento; las funciones quedan despues de
HALT y las llamadas usan etiquetas `fn_nombre`. Se captura el operando izquierdo y los
argumentos antes de llamadas posteriores que puedan cambiar globales.

Las colecciones, modelos y nativas son **primitivas de IR**, no codigo maquina:
NEW_LIST/SET/MAP, INSERT, PAIR, INDEX_ADDR, LOAD_INDEX, STORE_INDEX,
GET_PROPERTY, ITER/HAS_NEXT/NEXT, PARAM/CALL/CALL_METHOD y NEW_MODEL,
MODEL_ALPHABET/SYMBOL/TERMINAL/INITIAL/FINAL, TRANSITION/TARGET,
PRODUCTION/SYMBOL, REGEX_TOKEN y MODEL_VALIDATE. En particular se conserva cada
transicion, destino, alternativa y token de ER; no se descarta un modelo como comentario.
COPY representa transferencia de valor segun el contrato de copia de KLEIA.
El backend que ejecute estas primitivas aun no existe. No se anuncia un ejecutable.
REF captura la referencia del receptor o coleccion antes de evaluar indices/argumentos;
no crea una copia que impida la modificacion solicitada por un metodo.
El laboratorio realiza operaciones largas en un SwingWorker y permite cancelarlas.

## Consola

Flags independientes: `--tac`, `--tripletas`, `--cuadruplos`, `--indirectas`.
Pueden combinarse. Para operaciones:

```
--modelo=Nombre --operacion=validar|evaluar|transiciones|afnd|afd|minimizar|generar
--cadena=101 --longitud=4
```

Con `--modelo` se genera tambien el codigo de la operacion y su IR (si se solicita).
Una cadena rechazada es un resultado normal de reconocimiento, no un fallo del analizador.
Una declaracion invalida o una operacion no aplicable termina con codigo 1.

## Pruebas reproducibles

```
javac -encoding UTF-8 --release 11 -d build src\*.java
jar cfe KLEIA.jar Analizador -C build .
python tests\pruebas.py
python tests\semantico.py
python tests\nuevas.py
```

La nueva bateria comprueba bloqueos por fase, equivalencia de automatas antes/despues
de conversion y minimizacion, epsilon/vacio/Unicode, gramaticas recursivas, generacion,
el asistente, las acciones Swing y la invalidacion al editar. Una VM **solo de pruebas**
interpreta programas escalares en las cuatro representaciones para contrastar precedencia,
ambitos, saltos, cortocircuito, ciclos, llamadas anidadas y recursion. No forma parte del
interprete del producto. Los ejemplos integradores comprueban cobertura de todas las
construcciones al generar IR. Se renderizan componentes Swing reales en modo headless;
esto no reemplaza una prueba manual de ventanas nativas.
