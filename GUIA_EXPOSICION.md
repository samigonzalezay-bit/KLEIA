# Guía de exposición · KLEIA 1.4

**Preparación:** reconstruye y abre `build/KLEIA.jar` como indica el README. Ten disponible el directorio `tools/8086`. Prueba Correr con la entrada `4` del integrador antes de exponer.

1. **1–3 min: semántica.** Abre `examples/unidad1/arbol_ambitos.kleia`. Muestra los dos `x`, selecciona `1 + 2 * (3 - 4)` en el árbol y pide a alguien que prediga el postorden. Contrasta con `examples/error_semantico_tipos.kleia`.
2. **3–5 min: IR.** Abre `examples/unidad2/flujo_llamadas.kleia`, sigue los índices desde `IF_FALSE` hasta `LABEL` y desde `PARAM` a `CALL`. Alterna TAC y tripletas indirectas. Exporta un reporte si se requiere evidencia.
3. **5–9 min: optimización.** Usa `examples/unidad3/optimizaciones.kleia`. Pasa de un líder a su bloque, señala la arista de retorno y muestra las entradas/salidas de flujo. En la comparativa escoge una transformación y explica por qué preserva efectos. Desactiva el plegado y repite. Muestra el conteo que aparece en pantalla.
4. **9–13 min: 8086.** Con `examples/unidad4/integrador_8086.kleia`, localiza IR/ASM, BP+2 y el resultado en AX. Corre con `4` en ambos modos; localiza ASM, OBJ y EXE. Muestra por separado `examples/laboratorio_modelos.kleia`: se analiza y opera en Java y no tiene traducción DOS.

**Preguntas de cierre:** ¿Se mide rendimiento? No, se cuentan instrucciones. ¿Se simulan registros? No, se documenta la asignación estática. ¿Cuándo se detiene la cadena? Cuando falla una fase previa o el programa queda fuera del perfil DOS.
