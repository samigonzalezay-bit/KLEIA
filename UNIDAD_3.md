# Unidad 3 · Optimización de código

**Conceptos.** Un líder empieza un bloque básico: entrada, destino de salto o instrucción posterior a un terminador. El CFG expresa sucesores; la condición `IF_FALSE` tiene aristas falsa y verdadera. La viveza se calcula hacia atrás; definiciones explícitas alcanzables se combinan hacia delante. Un arco de retorno a su dominador induce un ciclo natural.

**Implementación.** `FlujoControl` crea entradas separadas para principal y funciones, analiza datos y busca ciclos e incrementos reconocibles. `Optimizador.entradas` intersecta hechos entre predecesores; `transferir` invalida hechos por escritura y barreras (llamadas y operaciones opacas). `reescribir`, `inalcanzable`, `muerto` y `moverInvariantes` aplican las opciones de U3. `GeneradorCodigo.conMirilla` elimina recargas idénticas tras almacenar AX y saltos a la etiqueta siguiente; no cambia banderas.

```java
if(h==null)h=new Hechos(out.get(e.origen));else h.unir(out.get(e.origen));
```

**Demostración.** Abre `examples/unidad3/optimizaciones.kleia` y pulsa **Optimizar**. Busca plegado de `2 + 3 * 4`, identidad `a + 0`, rama inalcanzable y reducción `x*2 → x+x` en el ciclo. Marca/desmarca una técnica y compara la reducción reportada. El programa con `2` muestra el prompt `n:`, luego `20`, `4` y `2`. En **Líderes y bloques** consulta IN/OUT; en el grafo sigue ramas y retornos.

**Preguntas:** ¿Por qué no se usa `0 % d → 0`? `d = 0` debe seguir dando error. ¿Por qué no se mueve cualquier expresión que parece invariante? Podría fallar o cambiar cuándo sucede el error si el ciclo se ejecuta cero veces. Aquí se mueven sólo copias de literales escalares aptos a un preencabezado seguro. ¿La reducción de instrucciones demuestra mejora de tiempo? No. ¿Hay PRE/SSA o eliminación de escrituras a memoria? No; se reutilizan resultados disponibles y se eliminan copias muertas a temporales escalares.

**Visualizador.** En **Comparar grafos** ambos CFG tienen zoom y desplazamiento independientes. Selecciona un nodo para inspeccionar su intervalo de TAC. Las ramas falsas y verdaderas se distinguen por etiqueta y color; el ámbar señala bloques de ciclos naturales y el gris, bloques inalcanzables. **Transformaciones** reproduce los eventos del optimizador con el antes, el después y la condición que permite el cambio. Para ciclos anidados y un CFG con funciones, usa `examples/unidad4/integrador_8086.kleia`; cada función se analiza con su propia entrada.
