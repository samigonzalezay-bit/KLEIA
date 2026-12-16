# Reporte de pruebas

Entorno: Windows, JDK 21.0.1 (destino Java 11), JavaCC 7.0.13 y Python 3.12.10. JWasm, JWlink y DOSBox son los binarios del repositorio. No se probó en un 8086 físico ni en otro sistema operativo. Las ejecuciones DOS comprobaron el archivo de estado y la salida real, no valores simulados.

| Suite | Resultado |
|---|---|
| `tests/pruebas.py` | 45/45 casos léxico-sintácticos |
| `tests/semantico.py` | 174/174 casos semánticos |
| `tests/nuevas.py` | 588 comprobaciones y 14 casos CLI |
| `PruebaArbol` y `PruebaOptimizacion` | AST compartido, recorridos, símbolos, referencias, CFG, flujo y pasadas conservadoras |
| `PruebaCompilador8086` | 17 pares (34 ejecuciones): salidas y estados DOS idénticos en original y optimizado. También valida archivos ASM/OBJ/EXE, etapas separadas, incompatibilidades y marcos |
| `PruebaReconocimiento8086` | 79 comprobaciones: AFD, AFND, ER, gramática y programa con varios modelos generan ASM, se enlazan una vez y se reejecutan en DOSBox con el mismo EXE. Original y optimizado coinciden con el evaluador Java; el exceso de cadena en GLC devuelve DOS=8 sin reportar un rechazo falso |
| `PruebaGraficos1366` | 25 capturas Robot en escritorio real 1366×768: lienzos con altura útil (≥95 px), relieve de diagramas, consola expandible/contraíble, comparación del laboratorio, memoria, árboles, CFG, minimizada y restaurada |
| `PruebaPanelIntegrado` | Casos precalculados, selección, ida/retroceso Thompson, segundo árbol, precedencia, archivos UTF-8, incompatibilidad e invalidación |
| `PruebaVistas`, `verificar_interfaz.bat`, `PruebaCorrerUI` | JFrame visible, vistas y botones, invalidación, regresión de Swing y salida real `Producto: 72` |
| `PruebaLaboratorioVisual` | Traza AFND con ε y ramas simultáneas; minimización y subconjuntos, testigos ambiguo y balanceado, edición de estado y precedencia de expresiones, render PNG, TAC por columna, ámbitos y recursión, ciclos anidados, transformaciones trazables, delimitación real del ASM con mirilla y `Factorial: 120` en DOSBox |

Se corrigió `examples/COMPLETO.kleia`: la concatenación final requería `aCadena`. Se conservan los ejemplos `error_*` y las rutas originales. Los ejemplos nuevos están en `examples/unidad1` … `examples/unidad4`.

Barrido de cobertura 8086 (generación de ASM, sin ejecutar): de los ejemplos compatibles, 19 generan ensamblador correctamente (`afd`, `afd_dos`, `afnd`, `er`, `gramatica`, `gramatica_dos`, `aritmetica`, `modelos_visuales`, `laboratorio_modelos`, `unidad1..4`, `prueba_*`); los 5 restantes (`multiples`, `COMPLETO`, `integrador`, `semantico_correcto`, `todas_las_construcciones`) usan reales, colecciones o modelos dinámicos y se reportan como no traducibles a 8086 en esta entrega, según la matriz.

## Repetir desde PowerShell

```powershell
.\reconstruir.bat build\KLEIA-formal.jar
$env:KLEIA_JAR = 'build/KLEIA-formal.jar'
python tests/pruebas.py
python tests/semantico.py
python tests/nuevas.py
javac -encoding UTF-8 --release 11 -cp build/KLEIA-formal.jar -d build tests/*.java
java -cp 'build/KLEIA-formal.jar;build' PruebaArbol
java -cp 'build/KLEIA-formal.jar;build' PruebaOptimizacion
java -cp 'build/KLEIA-formal.jar;build' PruebaPanelIntegrado
java -cp 'build/KLEIA-formal.jar;build' PruebaCompilador8086
java -cp 'build/KLEIA-formal.jar;build' PruebaReconocimiento8086
java -cp 'build/KLEIA-formal.jar;build' PruebaVistas
java -cp 'build/KLEIA-formal.jar;build' PruebaGraficos1366 build/evidencias-formal-1366
java '-Djava.awt.headless=true' -cp 'build/KLEIA-formal.jar;build' PruebaCorrerUI
java '-Djava.awt.headless=true' -cp 'build/KLEIA-formal.jar;build' PruebaLaboratorioVisual
.\tests\verificar_interfaz.bat
```

`PruebaGraficos1366` exige un escritorio real de 1366×768 (usa `Robot` y captura píxeles); no se ejecuta en modo headless.

En entorno *headless* `PruebaVistas` comprueba los componentes, pero omite mostrar el JFrame. La prueba con ventana nativa se ejecutó sin esa opción: verificó una ventana especializada visible y redimensionable. La comparación DOS es una prueba finita de regresión, no una demostración formal de equivalencia para cualquier programa. Se probó el render de PNG en memoria; los diálogos de exportación, maximización y portapapeles no se automatizaron.
