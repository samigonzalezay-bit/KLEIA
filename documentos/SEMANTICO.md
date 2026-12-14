# Analisis semantico de KLEIA 1.3

Esta fase comprueba significado estatico: que los nombres existan, que los tipos sean compatibles, que el flujo permita usar los valores y que los modelos declarados respeten sus componentes. No interpreta ni ejecuta las instrucciones.

## Recorrido real

1. Analizador.analizar reconoce todos los tokens con KleiaTokenManager.
2. Kleia.Programa comprueba la sintaxis completa hasta EOF.
3. Solo si ambas fases son correctas, SintaxisSemantica construye un arbol interno de instrucciones y expresiones a partir de los tokens.
4. AnalizadorSemantico recopila signaturas de funciones y nombres globales, recorre instrucciones en orden y comprueba los cuerpos de las funciones.
5. Cada bloque crea un ambito hijo. El estado de inicializacion se copia y se combina al analizar controles.
6. Se calculan dependencias de lectura de globales entre funciones, incluidas llamadas transitivas y recursivas. Se comprueba que las globales requeridas estuvieran inicializadas en las llamadas del programa principal.
7. La interfaz o consola presenta errores, avisos y tablas.

El arbol semantico es interno; no es una visualizacion ni un AST exportado. Su constructor acompana la gramatica JavaCC existente y requiere mantener ambas descripciones sincronizadas si se cambia el lenguaje. Las pruebas incluyen todas las construcciones actuales.

## Nombres y ambitos

- Se detectan variables, constantes y parametros duplicados en el mismo ambito.
- Un bloque puede ocultar una variable de un ambito superior; bloques hermanos mantienen declaraciones independientes.
- Una variable local deja de estar disponible al salir de su bloque.
- Los parametros y la variable de para cada se registran con su tipo.
- No se redefinen funciones nativas ni se usan nombres de funciones como variables.
- Las funciones de usuario admiten llamadas antes de su definicion y recursion. No se admite sobrecarga por signatura.
- Los nombres de estados y no terminales se registran dentro del modelo; no se introducen como variables globales.

## Inicializacion y flujo

- La declaracion sin inicializador es valida; leer la variable antes de asignarle un valor es un error.
- La expresion inicial se analiza antes de introducir el nombre nuevo, evitando autorreferencias sin declaracion.
- Una asignacion directa inicializa la variable. Asignar un indice requiere que la coleccion exista previamente.
- Al unir ramas, solo se consideran inicializadas las variables con valor en todas las rutas que continuan.
- Las condiciones constantes pueden seleccionar una rama para el estado de inicializacion.
- Un mientras que puede ejecutarse cero veces no garantiza la inicializacion de su cuerpo.
- repetir con una cantidad constante positiva considera sus rutas de salida, incluidos romper y continuar.
- Un mientras cuya condicion es constante e invariable verdadera solo continua despues de una ruta romper.
- Un segun con defecto, o con ambos casos logicos, considera todas sus rutas.
- El cortocircuito conserva la comprobacion de tipos y nombres, sin exigir inicializacion de una lectura que no se ejecutara.
- Las instrucciones posteriores a una terminacion se senalan como inalcanzables.

La comprobacion es conservadora: no resuelve propiedades matematicas arbitrarias de condiciones ni garantiza que un ciclo termine. No acredita en el llamador inicializaciones realizadas dentro de otra funcion. Si una global va a utilizarse despues de una llamada, inicializala directamente en el programa principal; los efectos de escritura interprocedimentales quedan pendientes de una extension del analisis de flujo. La escritura directa de una global dentro de una funcion si cuenta para lecturas posteriores en esa misma funcion.

## Tipos y expresiones

- Tipos basicos: entero, real, logico, simbolo y cadena.
- Tipos de dominio: alfabeto, estado, er, afd, afnd, gramatica y resultado.
- Colecciones con tipos anidados: arreglo, lista, conjunto, mapa, pila y cola.
- No hay conversiones implicitas entre entero y real ni entre otros tipos diferentes.
- +, -, * y / exigen numeros compatibles; / produce real. % exige enteros.
- + concatena dos cadenas; para incluir otro valor debe utilizarse aCadena.
- &&, || y ! exigen logicos.
- Las comparaciones de orden exigen numeros del mismo tipo.
- La igualdad acepta valores basicos compatibles y estados; se rechazan comparaciones de modelos completos.
- Cuando se conocen los automatas de origen, se rechaza comparar estados de modelos diferentes.
- Se comprueban enteros de 32 bits, incluido -2147483648, desbordamientos constantes, reales no finitos y literales reales que se pierden a cero por subdesbordamiento.
- Se detecta division/residuo entre cero cuando el divisor se conoce estaticamente.
- Se verifica el limite de cadenas al concatenar valores conocidos.
- aEntero, aReal y aCadena tienen contratos concretos; se comprueba formato y rango de conversiones conocidas.

La evaluacion de valores conocidos sirve para diagnosticar errores estaticos; no ejecuta el programa. Las llamadas a funciones de usuario invalidan el contenido conocido de globales modificables para evitar concluir resultados a partir de valores que podrian haber cambiado.

## Colecciones y acceso

- Se verifica homogeneidad de elementos, claves y valores, incluso en literales anidados.
- Los literales vacios toman su tipo del contexto de declaracion, asignacion, argumento o retorno. Un literal vacio sin contexto suficiente se rechaza.
- Las claves de mapa son basicas o estado; se detectan claves repetidas en mapas literales.
- Los indices de lista, arreglo y cadena son enteros; se detectan indices negativos o fuera de un tamano conocido.
- Las cadenas se indexan por caracteres Unicode y no se modifican por indice.
- Los mapas admiten asignar claves nuevas. Se comprueba el tipo de clave y se detecta la consulta de una clave ausente cuando se conoce el mapa.
- Las propiedades de modelos y resultados son de solo lectura.
- Una constante protege tambien los indices y metodos que modifican su contenido. Asignar su valor a otra variable respeta la copia prevista en el lenguaje.
- Los constructores pila() y cola() requieren contexto generico y cero argumentos.
- Se comprueban existencia de metodos, cantidad de argumentos y tipos.
- Se detecta consultar o extraer de pilas y colas vacias cuando su contenido es conocido.
- para cada comprueba el tipo iterable y evita modificar su estructura mediante los metodos de adicion o eliminacion durante el recorrido.

## Funciones y control

- Cada argumento debe corresponder al tipo del parametro y la cantidad debe coincidir.
- Los parametros genericos conservan sus tipos completos.
- Se comprueban tipos de retornos, retornar sin valor, retorno indebido en vacio y rutas normales sin retorno.
- No se permite retornar fuera de una funcion ni romper/continuar fuera de un ciclo.
- si y mientras requieren logico. repetir requiere entero no negativo cuando se conoce su valor.
- Los casos de segun deben coincidir con el tipo del selector y no repetir valores.
- Las funciones nativas de entrada, conversion, conjuntos, ER, automatas, gramaticas y construccion tienen contratos de entrada/salida.
- mostrar, dibujar y explicar producen vacio, que no puede usarse como un valor ordinario.

## Modelos formales

### Expresiones regulares

Se exige una referencia de tipo alfabeto. Si sus simbolos son conocidos, cada literal del patron debe pertenecer a ese alfabeto. epsilon y vacio no se tratan como simbolos del alfabeto.

### AFD y AFND

- Estados no vacios, nombres sin repetir, inicial y finales pertenecientes al conjunto.
- Origenes y destinos de transiciones declarados.
- Simbolos pertenecientes al alfabeto conocido.
- AFD: no se repite un par estado/simbolo y debe existir una transicion para cada combinacion.
- AFND: admite epsilon y destinos vacios. Las reglas repetidas se senalan como aviso de union de destinos; no son una simulacion.
- Las propiedades como Modelo.q0 se validan contra los estados de un modelo conocido.
- Se informa sobre estados inalcanzables o finales que no pueden alcanzarse.
- crearAFD y crearAFND comprueban los cinco tipos y, cuando sus componentes son conocidos, pertenencia del inicial/finales, origenes/destinos, simbolos y completitud AFD.
- Las claves interiores del mapa AFND son cadenas de un simbolo o la cadena vacia para epsilon.

### Gramaticas como datos

- Terminales y no terminales sin duplicados; al menos un no terminal.
- Inicial y lados izquierdos declarados como no terminales.
- Todos los simbolos de las alternativas deben estar declarados.
- Se avisa de reglas repetidas, no terminales sin producciones, no terminales inalcanzables y simbolo inicial no productivo.
- Se clasifica la forma de las producciones como regular lineal consistente o libre de contexto sin esa forma. Es una clasificacion de la forma escrita; no decide si una gramatica arbitraria de contexto libre tiene un lenguaje equivalente regular.

## Propiedades y datos dinamicos

resultado.aceptada es logico. El recorrido de evaluar(afd,...) es lista<estado>; el de evaluar(afnd,...) es lista<conjunto<estado>>. Si un resultado viene de un parametro o funcion sin informacion de origen, se informa que el elemento del recorrido necesita refinamiento o comprobacion posterior.

Cuando un alfabeto, estado o matriz se obtiene con leer o por una funcion, sus contenidos no se conocen durante el analisis. Se comprueban los tipos y se emite un aviso cuando la pertenencia o completitud del modelo depende de esos contenidos. Esas comprobaciones deben hacerse durante la futura ejecucion.

Tambien dependen de ejecucion los indices, divisores, limites y conversiones cuyo valor no es conocido. Un analisis correcto no garantiza que todas las operaciones de un programa arbitrario puedan ejecutarse sin error.

## Presentacion de tablas y partes

El resultado semantico conserva seis tablas separadas y ordenadas:

- `tablaFija`: palabras reservadas y signos del lenguaje.
- `tablaId`: variables, parametros, iteradores y simbolos internos de los modelos.
- `tablaModelo`: ER, AFD, AFND y gramaticas declaradas.
- `tablaFunc`: contratos de las funciones nativas.
- `tablaFuncUsuario`: funciones declaradas por el usuario, con sus parametros y linea.
- `tablaUso`: funciones que utiliza el programa, con su linea y ambito de llamada.

La consola las muestra con `--tablas` y el menu interactivo con la opcion 5. La interfaz las presenta en T.S. > Fija, Id, Modelos, Func. Fijas, Func. Usuario y Func. Uso.

La delimitacion de partes usa el arbol interno y registra, para cada elemento de primer nivel, su nombre, linea/columna inicial, linea/columna final y categoria: DECLARACION, FUNCION, MODELO o INSTRUCCION. Se consulta con `--partes`, en Compilar > Partes del programa y en la pestana Partes del programa.

El menu `--menu` permite analizar un archivo por fases, consultar las tablas o generar un modelo formal. Para ER, AFD, AFND y gramaticas solicita los parametros necesarios y normaliza simbolos, punto y coma y destinos del AFND antes de analizar el programa generado.

## Lo que sigue pendiente

Actualizacion 1.4: ya se genera IR en las cuatro representaciones y el laboratorio opera
modelos declarativos conocidos (incluido reconocimiento de gramaticas con Earley).
Consulta `INTERMEDIO_Y_MODELOS.md`. La lista historica siguiente se refiere al interprete
general del programa, que sigue sin implementarse; no a las operaciones del laboratorio.

- Interpretar instrucciones KLEIA o generar codigo intermedio/ejecutable.
- Implementar lecturas/salidas del lenguaje, evaluar cadenas en AFD/AFND, convertir ER a AFND, determinizar, minimizar y generar cadenas.
- Comprobaciones de contenido dinamico, efectos de inicializacion entre llamadas y refinamiento general del origen de estados/resultados.
- Mostrar o exportar el arbol interno si se desea como herramienta didactica.

Estas tareas son distintas de las comprobaciones estaticas implementadas y no se incluyen como funciones ejecutadas en esta entrega.
