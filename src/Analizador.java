import java.io.StringReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** API de las tres fases. El semantico solo se inicia con sintaxis correcta. */
public final class Analizador {
    public static final class Informe {
        public final List<Token> tokens = new ArrayList<>();
        public final List<String> reglas = new ArrayList<>();
        public final List<String> partes = new ArrayList<>();
        public boolean lexicoCorrecto;
        public boolean sintaxisCorrecta;
        public String mensaje;
        public String mensajeLexico = "";
        public String mensajeSintaxis = "";
        public AnalizadorSemantico.ResultadoSemantico semantico;
        SintaxisSemantica.Nodo arbol;
    }
    private static final Map<Integer,String> NOMBRES = new HashMap<>();
    static {
        for (Field f : KleiaConstants.class.getFields()) {
            if (f.getType() == int.class && !f.getName().equals("DEFAULT")
                    && !f.getName().equals("COMENTARIO")) {
                try { NOMBRES.put(f.getInt(null), f.getName()); }
                catch (IllegalAccessException e) { throw new ExceptionInInitializerError(e); }
            }
        }
    }
    public static void main(String[] args) throws Exception {
        boolean menu = false;
        for (String arg : args) if (arg.equals("--menu")) menu = true;
        if (menu) { menu(); return; }
        if (args.length == 0) { VentanaKleia.abrir(); return; }
        boolean tokens = false, reglas = false, soloSintaxis = false, tablas = false, partes = false;
        boolean tac=false,tripletas=false,cuadruplos=false,indirectas=false;
        String modelo=null,operacion="evaluar",cadena="";int longitud=4;
        String archivo = null;
        for (String arg : args) {
            if (arg.equals("--tokens")) tokens = true;
            else if (arg.equals("--reglas")) reglas = true;
            else if (arg.equals("--solo-sintaxis")) soloSintaxis = true;
            else if (arg.equals("--tablas")) tablas = true;
            else if (arg.equals("--partes")) partes = true;
            else if (arg.equals("--tac")) tac=true;
            else if (arg.equals("--tripletas")) tripletas=true;
            else if (arg.equals("--cuadruplos")) cuadruplos=true;
            else if (arg.equals("--indirectas")) indirectas=true;
            else if (arg.startsWith("--modelo=")) modelo=arg.substring(9);
            else if (arg.startsWith("--operacion=")) operacion=arg.substring(12);
            else if (arg.startsWith("--cadena=")) cadena=arg.substring(9);
            else if (arg.startsWith("--longitud=")) {try{longitud=Integer.parseInt(arg.substring(11));}catch(NumberFormatException ex){System.err.println("Longitud no valida.");System.exit(2);return;}}
            else if (arg.startsWith("--")) {System.err.println("Opcion desconocida: "+arg);System.exit(2);return;}
            else if (archivo == null) archivo = arg;
            else { System.err.println("Uso: java -jar KLEIA.jar [--tokens] [--reglas] [--tablas] [--partes] [--solo-sintaxis] archivo.kleia"); System.exit(2); }
        }
        if (archivo == null) { System.err.println("Indica el archivo .kleia"); System.exit(2); }
        Informe i;
        try { i = analizar(leer(archivo)); }
        catch (java.io.IOException e) { System.err.println("No se pudo leer: "+archivo); System.exit(2); return; }
        if (tokens) {
            System.out.println("LINEA\tCOLUMNA\tTOKEN\tLEXEMA");
            for (Token t : i.tokens) System.out.printf("%d\t%d\t%s\t%s%n",t.beginLine,t.beginColumn,nombre(t),visible(t.image));
        }
        System.out.println(i.mensaje);
        if (reglas) for (String r : i.reglas) System.out.println(r);
        if (partes) for (String p : i.partes) System.out.println("PARTE\t"+p);
        if (i.semantico != null && !soloSintaxis) {
            System.out.println(i.semantico.correcto ? "ANALISIS SEMANTICO CORRECTO" : "ANALISIS SEMANTICO RECHAZADO");
            for (String e : i.semantico.errores) System.out.println(e);
            for (String a : i.semantico.avisos) System.out.println("AVISO: " + a);
            if (tablas) {
                for (AnalizadorSemantico.Simbolo s : i.semantico.tablaFija)
                    System.out.println("FIJA\t"+s.nombre+"\t"+s.tipo+"\t"+s.categoria);
                for (AnalizadorSemantico.Simbolo s : i.semantico.tablaId)
                    System.out.println("SIMBOLO\t"+s.nombre+"\t"+s.tipo+"\t"+s.categoria+"\t"+s.ambito+"\t"+s.linea);
                for (AnalizadorSemantico.Simbolo s : i.semantico.tablaModelo)
                    System.out.println("MODELO\t"+s.nombre+"\t"+s.tipo+"\t"+s.categoria+"\t"+s.ambito+"\t"+s.linea+"\t"+s.infoExtra);
                for (AnalizadorSemantico.Simbolo s : i.semantico.tablaFunc)
                    System.out.println("FUNCION_FIJA\t"+s.nombre+"\t"+s.tipo+"\t"+s.infoExtra);
                for (AnalizadorSemantico.Simbolo s : i.semantico.tablaFuncUsuario)
                    System.out.println("FUNCION_USUARIO\t"+s.nombre+"\t"+s.tipo+"\t"+s.ambito+"\t"+s.linea+"\t"+s.infoExtra);
                for (AnalizadorSemantico.Simbolo s : i.semantico.tablaUso)
                    System.out.println("USO_FUNCION\t"+s.nombre+"\t"+s.tipo+"\t"+s.categoria+"\t"+s.ambito+"\t"+s.linea);
            }
        }
        if(tac||tripletas||cuadruplos||indirectas||modelo!=null){
            try{
                CodigoIntermedio.Resultado ir;
                if(modelo!=null){OperacionesModelo.Resultado r=OperacionesModelo.ejecutar(leer(archivo),modelo,nombreOperacion(operacion),cadena,longitud);System.out.println(r.salida);ir=r.intermedio;}
                else ir=CodigoIntermedio.generar(i);
                if(tac)System.out.println("TRES DIRECCIONES\n"+ir.tresDirecciones());if(tripletas)System.out.println("TRIPLETAS\n"+ir.tablaTripletas());if(cuadruplos)System.out.println("CUADRUPLOS\n"+ir.tablaCuadruplos());if(indirectas)System.out.println("TRIPLETAS INDIRECTAS\n"+ir.tablaTripletasIndirectas());
            }catch(IllegalArgumentException ex){System.err.println("Operacion bloqueada: "+ex.getMessage());System.exit(1);return;}
        }
        if (!i.sintaxisCorrecta || !soloSintaxis && i.semantico != null && !i.semantico.correcto) System.exit(1);
    }

    public static String nombre(Token t) { return nombre(t.kind); }
    static String nombre(int codigo) { return NOMBRES.getOrDefault(codigo, "TOKEN_"+codigo); }
    public static String visible(String s) {
        return s.replace("\\", "\\\\").replace("\t", "\\t")
            .replace("\r", "\\r").replace("\n", "\\n");
    }
    public static String leer(String archivo) throws java.io.IOException {
        String texto = new String(Files.readAllBytes(Paths.get(archivo)), StandardCharsets.UTF_8);
        return texto.startsWith("\uFEFF") ? texto.substring(1) : texto;
    }
    public static Informe analizar(String codigo) {
        Informe i = new Informe();
        if (codigo.startsWith("\uFEFF")) codigo = codigo.substring(1);
        KleiaTokenManager lexer = new KleiaTokenManager(new SimpleCharStream(new StringReader(codigo)));
        try {
            Token t;
            do { t = lexer.getNextToken(); i.tokens.add(t); } while (t.kind != KleiaConstants.EOF);
            i.lexicoCorrecto = true;
        } catch (IllegalArgumentException | TokenMgrError e) {
            i.mensajeLexico = "ANALISIS LEXICO RECHAZADO\n" + e.getMessage()
                + "\nCorrige el literal o comentario indicado. No se inicia el analisis sintactico.";
            i.mensaje = i.mensajeLexico;
            return i;
        }
        i.mensajeLexico = "ANALISIS LEXICO CORRECTO";
        Kleia parser = new Kleia(new StringReader(codigo));
        try {
            parser.Programa();
            i.sintaxisCorrecta = true;
            i.mensajeSintaxis = "ANALISIS SINTACTICO CORRECTO\n"
                + "Se reconocio un programa completo hasta EOF.\n"
                + "Se completo el reconocimiento sintactico.";
            i.mensaje = i.mensajeLexico + "\n" + i.mensajeSintaxis;
        } catch (ParseException e) {
            Token t = e.currentToken.next;
            java.util.LinkedHashSet<String> esperados = new java.util.LinkedHashSet<>();
            for (int[] sec : e.expectedTokenSequences) {
                if (sec.length > 0) esperados.add(KleiaConstants.tokenImage[sec[0]]);
            }
            i.mensajeSintaxis = "ANALISIS SINTACTICO RECHAZADO\n"
                + "Linea " + t.beginLine + ", columna " + t.beginColumn
                + ": se encontro " + (t.kind==0 ? "fin de archivo" : visible(t.image))
                + ".\nSe esperaba: " + String.join(", ", esperados) + ".";
            i.mensaje = i.mensajeLexico + "\n" + i.mensajeSintaxis;
        }
        i.reglas.addAll(parser.reglas);
        if (i.sintaxisCorrecta) {
            SintaxisSemantica tree = new SintaxisSemantica(i.tokens);
            SintaxisSemantica.Nodo raiz = tree.programa();
            i.arbol = raiz;
            i.partes.add(tree.rango(raiz, i.tokens));
            for (SintaxisSemantica.Nodo n : raiz.hijos) i.partes.add(tree.rango(n, i.tokens));
        }
        if (i.sintaxisCorrecta) i.semantico = AnalizadorSemantico.analizar(i.arbol);
        return i;
    }
    // ---------- MENU INTERACTIVO ----------
    public static void menu() throws Exception {
        java.util.Scanner sc = new java.util.Scanner(System.in);
        boolean salir = false;
        while (!salir) {
            System.out.println("\n=== KLEIA | Menu principal ===");
            System.out.println("1) Analizar programa completo");
            System.out.println("2) Analisis lexico");
            System.out.println("3) Analisis sintactico");
            System.out.println("4) Analisis semantico");
            System.out.println("5) Ver tablas (fijas, identificadores, modelos, funciones fijas, usuario y uso)");
            System.out.println("6) Definir un modelo formal (ER, AFD, AFND o gramatica)");
            System.out.println("7) Ayuda");
            System.out.println("8) Salir");
            System.out.println("9) Generar las cuatro representaciones de codigo intermedio");
            System.out.println("10) Operar un modelo del archivo (cadenas, conversiones y generacion)");
            System.out.print("Elige una opcion: ");
            String op = sc.nextLine().trim();
            if (op.equals("1")) menuAnalizar(sc, true, true, true);
            else if (op.equals("2")) menuAnalizar(sc, true, false, false);
            else if (op.equals("3")) menuAnalizar(sc, false, true, false);
            else if (op.equals("4")) menuAnalizar(sc, false, false, true);
            else if (op.equals("5")) menuTablas(sc);
            else if (op.equals("6")) menuModelos(sc);
            else if (op.equals("7")) menuAyuda();
            else if (op.equals("8")) salir = true;
            else if (op.equals("9")||op.equals("10")) {
                try{System.out.print("Ruta .kleia: ");String codigo=leer(sc.nextLine().trim());CodigoIntermedio.Resultado ir;
                    if(op.equals("10")){System.out.print("Modelo: ");String nombre=sc.nextLine().trim();System.out.print("Operacion (validar, evaluar, transiciones, afnd, afd, minimizar, generar): ");String accion=nombreOperacion(sc.nextLine().trim());System.out.print("Cadena (vacia = epsilon): ");String entrada=sc.nextLine();int max=4;if(accion.equals("Generar cadenas")){System.out.print("Longitud maxima (0-12): ");max=Integer.parseInt(sc.nextLine().trim());}OperacionesModelo.Resultado r=OperacionesModelo.ejecutar(codigo,nombre,accion,entrada,max);System.out.println(r.salida);ir=r.intermedio;}
                    else ir=CodigoIntermedio.generar(analizar(codigo));
                    System.out.println(ir.tresDirecciones());System.out.println(ir.tablaTripletas());System.out.println(ir.tablaCuadruplos());System.out.println(ir.tablaTripletasIndirectas());
                }catch(java.io.IOException|IllegalArgumentException ex){System.out.println("No se pudo completar: "+ex.getMessage());}
            }
            else System.out.println("Opcion no reconocida.");
        }
        sc.close();
    }

    static void menuAyuda() {
        System.out.println("Opciones del menu KLEIA:");
        System.out.println("1-4) Ejecutar el analisis completo, solo lexico, solo sintactico o semantico sobre un archivo .kleia.");
        System.out.println("5) Mostrar las tablas separadas: fijas, identificadores, modelos, funciones nativas, funciones del usuario y funciones usadas.");
        System.out.println("6) Definir un modelo formal (ER, AFD, AFND o gramatica) respondiendo a las preguntas del menu.");
        System.out.println("8) Salir.");
        System.out.println("9-10) Codigo intermedio u operaciones reales sobre modelos declarativos validados.");
    }
    static String nombreOperacion(String s){switch(s){case "validar":return "Validar modelo";case "evaluar":return "Probar cadena";case "transiciones":return "Ver transiciones";case "afnd":return "Convertir a AFND";case "afd":return "Determinizar";case "minimizar":return "Minimizar";case "generar":return "Generar cadenas";default:throw new IllegalArgumentException("Operacion desconocida: "+s);}}

    static void menuAnalizar(java.util.Scanner sc, boolean verLexico, boolean verSintactico, boolean verSemantico) throws Exception {
        System.out.print("Ruta del archivo .kleia a analizar: ");
        String archivo = sc.nextLine().trim();
        if (archivo.isEmpty()) { System.out.println("No se indico archivo. Regresa al menu."); return; }
        Informe i;
        try { i = analizar(leer(archivo)); } catch (java.io.IOException e) { System.out.println("No se pudo leer: "+archivo); return; }
        if (verLexico) {
            System.out.println(i.mensajeLexico);
            if (!i.lexicoCorrecto) return;
        }
        if (verSintactico) {
            if (!i.lexicoCorrecto) {
                System.out.println(i.mensajeLexico);
                System.out.println("No se puede analizar la sintaxis: corrige primero el lexico.");
                return;
            }
            System.out.println(i.mensajeSintaxis);
            if (!i.sintaxisCorrecta) return;
        }
        if (verSemantico) {
            if (!i.lexicoCorrecto) {
                System.out.println(i.mensajeLexico);
                System.out.println("No se puede analizar el semantico: corrige primero el lexico.");
                return;
            }
            if (!i.sintaxisCorrecta) {
                System.out.println(i.mensajeSintaxis);
                System.out.println("No se puede analizar el semantico: corrige primero la sintaxis.");
                return;
            }
            AnalizadorSemantico.ResultadoSemantico r = i.semantico;
            System.out.println(r.correcto ? "ANALISIS SEMANTICO CORRECTO" : "ERRORES SEMANTICOS ENCONTRADOS ("+r.errores.size()+"):");
            for (String e : r.errores) System.out.println(e);
            for (String a : r.avisos) System.out.println("AVISO: "+a);
        }
    }

    static void menuTablas(java.util.Scanner sc) throws Exception {
        System.out.print("Ruta del archivo .kleia: ");
        String archivo = sc.nextLine().trim();
        if (archivo.isEmpty()) { System.out.println("No se indico archivo. Regresa al menu."); return; }
        Informe i = analizar(leer(archivo));
        AnalizadorSemantico.ResultadoSemantico r = i.semantico;
        if (r == null) { System.out.println("Corrige el lexico y el sintactico antes de ver tablas."); return; }
        System.out.println("--- TABLA FIJA (palabras y signos) ---");
        for (AnalizadorSemantico.Simbolo s : r.tablaFija) System.out.println(s.nombre+"\t"+s.tipo+"\t"+s.categoria);
        System.out.println("--- IDENTIFICADORES USADOS EN EL PROGRAMA ---");
        for (AnalizadorSemantico.Simbolo s : r.tablaId) System.out.println(s.nombre+"\t"+s.tipo+"\t"+s.categoria+"\t"+s.ambito+"\t"+s.linea);
        System.out.println("--- MODELOS FORMALES ---");
        for (AnalizadorSemantico.Simbolo s : r.tablaModelo) System.out.println(s.nombre+"\t"+s.tipo+"\t"+s.categoria+"\t"+s.ambito+"\t"+s.linea+"\t"+s.infoExtra);
        System.out.println("--- FUNCIONES FIJAS (nativas) ---");
        for (AnalizadorSemantico.Simbolo s : r.tablaFunc) System.out.println(s.nombre+"\t"+s.tipo+"\t"+s.infoExtra);
        System.out.println("--- FUNCIONES DEFINIDAS POR EL USUARIO ---");
        for (AnalizadorSemantico.Simbolo s : r.tablaFuncUsuario) System.out.println(s.nombre+"\t"+s.tipo+"\t"+s.ambito+"\t"+s.linea+"\t"+s.infoExtra);
        System.out.println("--- FUNCIONES QUE UTILIZA EL PROGRAMA ---");
        for (AnalizadorSemantico.Simbolo s : r.tablaUso) System.out.println(s.nombre+"\t"+s.tipo+"\t"+s.categoria+"\t"+s.ambito+"\t"+s.linea);
    }

    static void menuModelos(java.util.Scanner sc) {
        System.out.println("Elige el tipo de modelo formal:");
        System.out.println("1) ER (expresion regular)");
        System.out.println("2) AFD");
        System.out.println("3) AFND");
        System.out.println("4) Gramatica");
        System.out.print("Tipo (1-4): ");
        String tipo = sc.nextLine().trim();
        String codigo;
        if (tipo.equals("1")) codigo = generarER(sc);
        else if (tipo.equals("2")) codigo = generarAFD(sc);
        else if (tipo.equals("3")) codigo = generarAFND(sc);
        else if (tipo.equals("4")) codigo = generarGramatica(sc);
        else { System.out.println("Tipo no reconocido."); return; }
        System.out.println("\n--- Programa KLEIA generado ---");
        System.out.println(codigo.trim());
        Informe i = analizar(codigo);
        System.out.println(i.mensaje);
        if (i.semantico != null) {
            System.out.println(i.semantico.correcto ? "ANALISIS SEMANTICO CORRECTO" : "ERRORES SEMANTICOS:");
            for (String e : i.semantico.errores) System.out.println(e);
            for (String a : i.semantico.avisos) System.out.println("AVISO: "+a);
        }
    }

    static String generarER(java.util.Scanner sc) {
        System.out.print("Nombre del modelo: "); String mn = sc.nextLine().trim();
        System.out.print("Nombre del alfabeto: "); String an = sc.nextLine().trim();
        System.out.print("Simbolos del alfabeto (caracteres separados por coma, ej. a, b): "); String syms = sc.nextLine().trim();
        System.out.print("Patron (ej. 'a' 'b'* | epsilon | vacio): "); String pat = sc.nextLine().trim();
        if (pat.isEmpty()) pat = "vacio";
        return "programa Generado {\n    constante alfabeto " + an + " = {" + listaSimbolos(syms) + "};\n    er " + mn + " {\n        alfabeto: " + an + ";\n        patron: " + pat + ";\n    }\n}\n";
    }

    static String generarAFD(java.util.Scanner sc) {
        System.out.print("Nombre del modelo: "); String mn = sc.nextLine().trim();
        System.out.print("Nombre del alfabeto: "); String an = sc.nextLine().trim();
        System.out.print("Simbolos del alfabeto (caracteres separados por coma, ej. a, b): "); String syms = sc.nextLine().trim();
        System.out.print("Estados (separados por coma, ej. q0, q1): "); String estados = sc.nextLine().trim();
        System.out.print("Estado inicial: "); String ini = sc.nextLine().trim();
        System.out.print("Estados finales (separados por coma, o 'vacio' para ninguno): "); String fin = sc.nextLine().trim();
        StringBuilder tr = new StringBuilder("        transiciones {\n");
        String line;
        System.out.println("Transiciones (forma: q0 con 'a' -> q1; linea vacia para terminar):");
        while (!(line = sc.nextLine().trim()).isEmpty()) tr.append("            ").append(conPuntoYComa(line)).append("\n");
        tr.append("        }\n");
        return "programa Generado {\n    constante alfabeto " + an + " = {" + listaSimbolos(syms) + "};\n    afd " + mn + " {\n        alfabeto: " + an + ";\n        estados: {" + estados + "};\n        inicial: " + ini + ";\n        finales: {" + conjuntoFinales(fin) + "};\n" + tr + "    }\n}\n";
    }

    static String generarAFND(java.util.Scanner sc) {
        System.out.print("Nombre del modelo: "); String mn = sc.nextLine().trim();
        System.out.print("Nombre del alfabeto: "); String an = sc.nextLine().trim();
        System.out.print("Simbolos del alfabeto (caracteres separados por coma, ej. a, b): "); String syms = sc.nextLine().trim();
        System.out.print("Estados (separados por coma, ej. q0, q1): "); String estados = sc.nextLine().trim();
        System.out.print("Estado inicial: "); String ini = sc.nextLine().trim();
        System.out.print("Estados finales (separados por coma, o 'vacio' para ninguno): "); String fin = sc.nextLine().trim();
        StringBuilder tr = new StringBuilder("        transiciones {\n");
        String line;
        System.out.println("Transiciones (forma: q0 con 'a' -> q0, q1; usa epsilon para el vacio; linea vacia para terminar):");
        while (!(line = sc.nextLine().trim()).isEmpty()) tr.append("            ").append(transicionAFND(line)).append("\n");
        tr.append("        }\n");
        return "programa Generado {\n    constante alfabeto " + an + " = {" + listaSimbolos(syms) + "};\n    afnd " + mn + " {\n        alfabeto: " + an + ";\n        estados: {" + estados + "};\n        inicial: " + ini + ";\n        finales: {" + conjuntoFinales(fin) + "};\n" + tr + "    }\n}\n";
    }

    static String generarGramatica(java.util.Scanner sc) {
        System.out.print("Nombre de la gramatica: "); String gn = sc.nextLine().trim();
        System.out.print("Terminales (simbolos entre comillas, separados por coma, ej. 'a', 'b'): "); String term = sc.nextLine().trim();
        System.out.print("No terminales (separados por coma, ej. S): "); String nts = sc.nextLine().trim();
        System.out.print("Inicio: "); String ini = sc.nextLine().trim();
        System.out.println("Producciones (forma: S -> 'a' A | epsilon; linea vacia para terminar):");
        StringBuilder prod = new StringBuilder("        producciones {\n");
        String line;
        while (!(line = sc.nextLine().trim()).isEmpty()) prod.append("            ").append(conPuntoYComa(line)).append("\n");
        prod.append("        }\n");
        return "programa Generado {\n    gramatica " + gn + " {\n        terminales: {" + listaSimbolos(term) + "};\n        no_terminales: {" + nts + "};\n        inicio: " + ini + ";\n" + prod + "    }\n}\n";
    }

    /** Convierte "a, b" en "'a', 'b'" para que sean simbolos y no identificadores. */
    static String listaSimbolos(String texto) {
        StringBuilder r = new StringBuilder();
        for (String s : texto.split(",")) {
            s = s.trim();
            if (s.isEmpty()) continue;
            if (r.length() > 0) r.append(", ");
            r.append(literalSimbolo(s));
        }
        return r.toString();
    }

    static String literalSimbolo(String s) {
        s = s.trim();
        if (s.length() >= 2 && ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\"")))) return s;
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    static String conPuntoYComa(String linea) {
        linea = linea.trim();
        return linea.endsWith(";") ? linea : linea + ";";
    }

    static String conjuntoFinales(String fin) {
        fin = fin.trim();
        return fin.isEmpty() || fin.equalsIgnoreCase("vacio") ? "" : fin;
    }

    static String transicionAFND(String linea) {
        linea = linea.trim();
        int p = linea.indexOf("->");
        if (p < 0) return conPuntoYComa(linea);
        String izquierda = linea.substring(0, p).trim();
        String derecha = linea.substring(p + 2).trim();
        if (derecha.endsWith(";")) derecha = derecha.substring(0, derecha.length() - 1).trim();
        if (!derecha.startsWith("{")) derecha = "{" + derecha + "}";
        return izquierda + " -> " + derecha + ";";
    }
}
