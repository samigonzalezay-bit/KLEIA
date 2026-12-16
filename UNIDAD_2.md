# Unidad 2 · Código intermedio

**Conceptos.** TAC descompone expresiones en operaciones sobre temporales. Un cuádruplo contiene operación, dos argumentos y destino; una tripleta referencia por índice el resultado implícito de otra fila. Una tripleta indirecta añade una tabla de punteros. Los bucles y condiciones no ejecutan los índices necesariamente en orden.

**Implementación.** `CodigoIntermedio.Generador.stmt` baja condiciones, saltos, ciclos, funciones, parámetros y retornos; `expr` captura el operando izquierdo y los argumentos antes de llamadas que puedan cambiar variables. `Resultado.filasTripletas` reconstruye índices de valores de definición única y destinos de etiquetas de la lista actual. Los temporales redefinidos por varias ramas conservan su nombre mediante `STORE`.

```java
else if(op.equals("IF_FALSE")) b=ref(i.resultado,etiquetas);
else if(op.equals("PARAM_DEF")) b=i.resultado+": "+i.b;
```

**Demostración.** Abre `examples/unidad2/flujo_llamadas.kleia`, genera **Código intermedio** y cambia entre las cuatro vistas. Busca `IF_FALSE` y sus `LABEL`; en tripletas el destino aparece como `(índice)`, y en indirectas ese índice navega al almacén. Sigue `PARAM` → `CALL` → `PARAM_DEF` y `RETURN`. Con entrada `3` el ejecutable muestra `6`; con `12`, `0`. Las filas indican la línea fuente.

**Preguntas:** ¿Por qué un `&&` genera saltos? Para no evaluar el segundo operando si el primero es falso. ¿Por qué el puntero `p7` no significa que siempre se ejecuta la fila 7? Es una posición estática; los saltos alteran el recorrido. ¿Se pueden mover filas arbitrariamente? No: hay que preservar dependencias, destinos y efectos; los índices se regeneran al renderizar el IR transformado.

**Visualizador.** Selecciona `a * 2` en la fuente: se resaltan en las cuatro pestañas las instrucciones emitidas para ese fragmento, aunque otras sentencias estén en la misma línea. Al seleccionar una fila, se resalta el rango del nodo emisor. Si un fragmento no emite TAC, puede no tener fila propia. El reproductor indica primeras escrituras de temporales, definición de etiquetas y destinos de salto siguiendo el orden estático de emisión.
