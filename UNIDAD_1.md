# Unidad 1 · Análisis semántico

**Conceptos.** El lexer separa tokens y posiciones; la gramática determina agrupaciones; el analizador semántico resuelve nombres y tipos. Un ámbito léxico consulta la cadena de bloques escritos, uno dinámico consultaría la cadena de llamadores. En KLEIA no hay promoción implícita entre `entero` y `real`; usa `aReal`, `aEntero` y `aCadena` donde estén admitidas. `/` devuelve real, `%` requiere enteros. Las funciones permiten llamadas adelantadas, validan firma y retorno; los tipos estructurados conservan tipos de elementos.

**Implementación.** El comprobador anota por identidad los nodos del AST que evaluó, registra la jerarquía efectiva y enlaza cada referencia con el símbolo resuelto. `VistasCompilador.expresiones` dibuja el árbol Java2D, permite seleccionar una expresión y anima las visitas. En inorden, los binarios tienen el operador entre sus hijos; `notacion` conserva la agrupación con paréntesis. **Ámbitos, usos y memoria** usa un `JTree` para navegar declaraciones, parámetros y referencias; la segunda pestaña consulta el backend 8086 para mostrar los desplazamientos cuando el destino es compatible.

```java
SintaxisSemantica.Nodo raiz = tree.programa();
i.arbol = raiz;
```

**Demostración.** Abre `examples/unidad1/arbol_ambitos.kleia` y selecciona `1 + 2 * (3 - 4)` en **U1**. La raíz es `+`, el hijo izquierdo es `1` y el derecho es `*`; preorden `+ 1 * 2 - 3 4`, postorden `1 2 3 4 - * +`, infija `(1 + (2 * (3 - 4)))`. En la tabla, el `x` global tiene inicialización conocida `-1` y el `x` de `si` depende de ejecución. Introduce `6`: el bloque imprime `6` y `ver()` devuelve el global `-1`. Prueba también `examples/error_semantico_ambitos.kleia` y `examples/error_semantico_tipos.kleia`.

**Preguntas:** ¿Por qué `ver()` no toma el `x` del bloque llamador? Porque la función se escribió en el ámbito global. ¿Es `valorInicial` una lectura de memoria? No: una inferencia al analizar el inicializador. ¿Cuándo aparece un desplazamiento? Tras una generación 8086 compatible; una ubicación lógica de KLEIA no determina por sí sola el layout del destino.
