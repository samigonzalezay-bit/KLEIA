# Plan de implementación — KLEIA 1.4

1. **Completada: línea base.** Windows, JDK 21 con `--release 11`, Python 3.12. Pruebas existentes: 45/45 léxico-sintácticas, 174/174 semánticas, 587 comprobaciones adicionales y CLI. `Prueba8086` produjo ASM, OBJ y EXE y DOSBox imprimió `Resultado: 37` y `Aritmetica correcta`.
2. **Verificada: Unidad 1.** AST compartido en `Analizador`, posiciones y tipos en `SintaxisSemantica`/`AnalizadorSemantico`, notaciones en `ExpresionesKleia`; `PruebaArbol` pasa.
3. **Verificada: Unidad 2.** `CodigoIntermedio` conserva tipos de parámetros y muestra referencias numéricas a saltos en tripletas. Se añade ubicación fuente y exportación. Suites `nuevas.py` y `PruebaOptimizacion` cubren las representaciones.
4. **Verificada con alcance conservador: Unidad 3.** Nuevos `FlujoControl`, `Optimizador`, `PruebaOptimizacion`. Incluye CFG, análisis intraprocedimental, pasadas escalares, movimiento de copias invariantes y reducción de fuerza limitada. Pendientes: análisis interprocedimental/alias, optimización general de ciclos, PRE/SSA.
5. **Verificada en el perfil DOS: Unidad 4.** `GeneradorCodigo`, `Toolchain8086` y `PruebaCompilador8086`: rango 16 bits controlado, marcos escalares y recursión, arreglos estáticos, E/S y estado DOS. Pendientes: reales, heap, colecciones/modelos en DOS, retorno de cadenas y arreglos dinámicos.
6. **Verificada: Swing.** `VentanaKleia`, `VistasCompilador`, `PruebaVistas`, `PruebaCorrerUI`. Apertura nativa y flujo hasta DOSBox. Los análisis disparados desde los controles principales usan `SwingWorker`; quedan el renderizado de tablas grandes y parte de los asistentes anteriores en el EDT.
7. **Verificada: regresión integral.** Original y optimizado con las mismas entradas. Se corrigió `examples/COMPLETO.kleia`. Bloqueado sólo el reemplazo del JAR raíz por procesos activos; el alternativo `build/KLEIA.jar` se reconstruyó y probó.
8. **Completada: documentación y exposición.** Manuales, unidades, guía, matriz y reporte; ejemplos por unidad, sin mover los existentes.

La gramática vive en `grammar/Kleia.jj`; los documentos de diseño y reglas en `documentos/`. Las fuentes JavaCC generadas y el JAR ya están versionados. El optimizador no existía en la línea base; el IR y el laboratorio de modelos sí. La arquitectura 8086 inicial asigna incluso los locales a datos estáticos y sólo rechaza recursión directa.
