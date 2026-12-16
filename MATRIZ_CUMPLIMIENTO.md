# Matriz de cumplimiento

**V:** implementada y verificada. **I:** implementada, sin prueba automatizada específica. **P:** cobertura parcial. **—:** pendiente/no definido para el destino.

| Unidad | Funcionalidad | Estado | Evidencia o límite |
|---|---|---|---|
| 1 | Lexer, JavaCC, tipos primitivos/estructurados, conversiones, alcance, funciones, parámetros y retornos | V | `pruebas.py`, `semantico.py` |
| 1 | Árbol y notaciones de expresiones, selección y recorridos | V | `PruebaArbol`, `PruebaVistas` |
| 1 | Metadatos de símbolos; ubicaciones al generar ASM | V | `PruebaArbol`, `PruebaCompilador8086`; ubicación física sólo cuando aplicable |
| 1 | Árbol Java2D tipado, recorridos animados, ámbitos navegables y enlaces declaración–uso | V | `PruebaLaboratorioVisual`, `PruebaVistas`; los desplazamientos proceden del backend compatible. El alcance dinámico se explica como contraste, no se ejecuta |
| 2 | TAC, cuádruplos, tripletas e indirectas, origen y referencias | V | `NuevasPruebas`, `PruebaOptimizacion`; el orden indirecto representa la lista actual, no una traza |
| 2 | Copiar/exportar la representación activa | I | Controles Swing; portapapeles y diálogo no cubiertos automáticamente |
| 3 | Líderes, bloques, sucesores, CFG; ciclos y patrones de inducción | V/P | CFG y ciclos probados; reconocimiento conservador de incrementos, sin recurrencias generales |
| 3 | Plegado, propagación de constantes y copias, identidades, CSE, inalcanzables y código muerto | V | `PruebaOptimizacion`; escalares y copias muertas, no eliminación general de escrituras |
| 3 | Análisis global y reuso entre bloques | V/P | Hechos por intersección y reporte intraprocedimental; no SSA/PRE ni análisis de alias global |
| 3 | LICM, reducción de fuerza, mirilla | V/P | Movimiento de copias invariantes; `x*2 → x+x`; recargas y saltos triviales en mirilla; sin optimizador de ciclos general |
| 3 | Controles, comparativa y métrica | V | `PruebaVistas`, `PruebaOptimizacion`; conteo de instrucciones, no rendimiento |
| 4 | ASM, OBJ, EXE y DOSBox | V | `PruebaCompilador8086`, `PruebaCorrerUI` |
| 4 | Aritmética, relaciones, lógica, cadenas y E/S | V | Perfil de 16 bits con rango comprobado; texto CP437 de hasta 255 bytes; no retorno de cadena |
| 4 | Marcos, parámetros, recursión directa y mutua, límites de pila | V | `PruebaCompilador8086`; cadenas locales estáticas en funciones no reentrantes |
| 4 | Arreglos y comprobación de índices | V/P | Arreglos escalares estáticos, con inicialización literal; sin copia integral, parámetros ni heap |
| 4 | Tamaños, desplazamientos, segmentos y asignación de registros | V/P | Datos de compilación, no depurador ni visualización de registros en vivo |
| 4 | Reales, colecciones dinámicas en DOS | — | Diagnósticos; sí admitidos en otras fases según el tipo |
| 4 | Modelos formales como reconocedores 8086 (AFD, AFND, ER, GLC) | V/P | `PruebaReconocimiento8086`: TAC con tablas `DATA_WORDS`, un EXE reutilizado, original/optimizado iguales al evaluador Java; límites de cadena/trabajo en GLC devuelven DOS=8. No cubre operaciones ni mutación en DOS |
| 4 | Registros/estructuras de usuario y heap | — | Estructuras de usuario no definidas en la gramática; tampoco hay asignación dinámica en DOS |
| UI | Ventana nativa, flujo completo y acciones nuevas | V/P | Ventana y acciones principales probadas; edición cancela tareas de IR/optimización/8086. Algunos análisis y renderizados de Swing aún son sincrónicos |
| Modelos | AFD/AFND, clausuras ε, ER–Thompson, determinización y minimización comparables | V | `PruebaLaboratorioVisual`: traza reversible, procedencia, edición y render PNG; grupos de aristas comparten flecha |
| Modelos | Producciones, derivación izquierda, evaluación y generación | V/P | Earley y testigos comprobados en gramáticas balanceada y ambigua; se conserva un testigo, no todo el bosque |
| 2 | Correspondencia fuente–IR y navegación por orden de emisión | V | `PruebaLaboratorioVisual`; la emisión es estática y los fragmentos sin operaciones pueden no tener fila propia |
| 3 | Comparación de CFG, selección de bloque y eventos de transformación | V | `PruebaLaboratorioVisual`; motivos registrados al aplicar cada pasada |
| 4 | Correspondencia fuente–TAC–ASM, segmentos, consola y artefactos | V/P | Rangos incluso con mirilla, consola real y artefactos comprobados; diálogo de exportación no automatizado |
| 4 | Paso de CPU y valores reales de registros/banderas | — | Investigación en [Unidad 4](UNIDAD_4.md); no disponible con la cadena distribuida |
