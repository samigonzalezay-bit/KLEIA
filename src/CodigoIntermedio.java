import java.util.*;

/** Codigo intermedio en TAC (three-address code) con cuadruplos estandar
 * (operador, arg1, arg2, resultado). No ejecuta el programa: las primitivas
 * de colecciones y modelos se emiten como operaciones compactas de IR, no como
 * micro-instrucciones atomizadas. */
public final class CodigoIntermedio {
    public static final class Instruccion {
        public final String op, a, b, resultado;
        public final int linea, columna;
        final int inicio,fin;
        Instruccion(String op, String a, String b, String r, int linea) {
            this(op,a,b,r,linea,0);
        }
        Instruccion(String op, String a, String b, String r, int linea,int columna) {
            this(op,a,b,r,linea,columna,-1,-1);
        }
        Instruccion(String op,String a,String b,String r,int linea,int columna,int inicio,int fin){
            this.op=op; this.a=a; this.b=b; resultado=r; this.linea=linea;this.columna=columna;this.inicio=inicio;this.fin=fin;
        }
    }
    public static final class Resultado {
        public final List<Instruccion> instrucciones;
        final Resultado base;
        Resultado(List<Instruccion> xs) { this(xs,null); }
        Resultado(List<Instruccion> xs,Resultado base) { instrucciones=List.copyOf(xs);this.base=base; }
        public String tresDirecciones() {
            StringBuilder s=new StringBuilder("# Codigo de tres direcciones (IR, no ejecucion)\n");
            for(int k=0;k<instrucciones.size();k++) {
                Instruccion i=instrucciones.get(k);
                String text;
                if(i.op.equals("LABEL")) text=i.resultado+":";
                else if(i.op.equals("GOTO")) text="goto "+i.resultado;
                else if(i.op.equals("IF_FALSE")) text="ifFalse "+i.a+" goto "+i.resultado;
                else if(i.op.equals("COPY")) text=i.resultado+" = "+i.a;
                else if(Arrays.asList("+","-","*","/","%","==","!=","<","<=",">",">=").contains(i.op)) text=i.resultado+" = "+i.a+" "+i.op+" "+i.b;
                else text=(i.resultado.isEmpty()?"":i.resultado+" = ")+i.op+" "+i.a+(i.b.isEmpty()?"":", "+i.b);
                s.append(k).append("\t").append(text.trim()).append("\t; L").append(i.linea).append("\n");
            }
            return s.toString();
        }
        public String cuadruplos() {
            StringBuilder s=new StringBuilder("#\tOperador\tArg1\tArg2\tResultado\tLinea\n");
            for(int k=0;k<instrucciones.size();k++) { Instruccion i=instrucciones.get(k);s.append(k).append('\t').append(i.op).append('\t').append(i.a).append('\t').append(i.b).append('\t').append(i.resultado).append('\t').append(i.linea).append('\n'); }
            return s.toString();
        }
        public String tripletas() {
            StringBuilder s=new StringBuilder("#\tOperador\tArg1\tArg2\tLinea\n");
            for(String[] f:filasTripletas())s.append(String.join("\t",f)).append('\n');
            return s.toString();
        }
        /** Filas de tripletas ya calculadas: indice, operador, argumento 1 y argumento 2. */
        List<String[]> filasTripletas() {
            List<String[]> filas=new ArrayList<>();
            Map<String,Integer> defs=new HashMap<>();
            Map<String,Integer> escrituras=new HashMap<>();
            Map<String,Integer> etiquetas=new HashMap<>();
            for(int k=0;k<instrucciones.size();k++){
                Instruccion i=instrucciones.get(k);
                if(i.resultado.startsWith("$t"))escrituras.merge(i.resultado,1,Integer::sum);
                if(i.op.equals("LABEL"))etiquetas.put(i.resultado,k);
            }
            for(int k=0;k<instrucciones.size();k++) {
                Instruccion i=instrucciones.get(k);
                String a=ref(i.a,defs), b=ref(i.b,defs), op=i.op;
                if(!i.resultado.isEmpty()&&(!i.resultado.startsWith("$t")||escrituras.getOrDefault(i.resultado,0)>1)) {
                    // Destinos de escritura/salto no son valores calculados.
                    if(op.equals("COPY")) {b=i.resultado;op="STORE";}
                    else if(op.equals("LABEL")) a=i.resultado;
                    else if(op.equals("GOTO")) a=ref(i.resultado,etiquetas);
                    else if(op.equals("IF_FALSE")) b=ref(i.resultado,etiquetas);
                    else if(op.equals("PARAM_DEF")) b=i.resultado+": "+i.b;
                }
                filas.add(new String[]{String.valueOf(k),op,a,b,String.valueOf(i.linea)});
                if(i.resultado.startsWith("$t")&&escrituras.get(i.resultado)==1) defs.put(i.resultado,k);
            }
            return filas;
        }
        private String ref(String v,Map<String,Integer> defs) { return defs.containsKey(v)?"("+defs.get(v)+")":v; }
        public String tripletasIndirectas() {
            StringBuilder s=new StringBuilder("TABLA DE PUNTEROS (orden estático; los saltos gobiernan el flujo)\nPuntero\tTripleta\n");
            for(int k=0;k<instrucciones.size();k++)s.append("p").append(k).append("\t(").append(k).append(")\n");
            return s.append("\nALMACEN DE TRIPLETAS\n").append(tripletas()).toString();
        }
        /** Sentencias TAC legibles; representacion por defecto del resultado intermedio. */
        @Override public String toString() { return tresDirecciones(); }
        /** Reporte tabular alineado en columnas, util para consola e interfaz. */
        public String generarReporte() { return tablaCuadruplos(); }
        /** Cuadruplos presentados como tabla alineada con columnas identificadas. */
        public String tablaCuadruplos() {
            List<String[]> filas=new ArrayList<>();
            for(int k=0;k<instrucciones.size();k++){Instruccion i=instrucciones.get(k);filas.add(new String[]{String.valueOf(k),i.op,i.a,i.b,i.resultado,String.valueOf(i.linea)});}
            return tabla(new String[]{"#","Operador","Arg1","Arg2","Resultado","Linea"},filas);
        }
        /** Tripletas presentadas como tabla alineada con columnas identificadas. */
        public String tablaTripletas() { return tabla(new String[]{"#","Operador","Arg1","Arg2","Linea"},filasTripletas()); }
        /** Tripletas indirectas con tabla de punteros y almacen de tripletas, ambos alineados. */
        public String tablaTripletasIndirectas() {
            List<String[]> punteros=new ArrayList<>();
            for(int k=0;k<instrucciones.size();k++)punteros.add(new String[]{"p"+k,"("+k+")"});
            return "TABLA DE PUNTEROS (orden estático; los saltos gobiernan el flujo)\n"+tabla(new String[]{"Puntero","Tripleta"},punteros)+"\nALMACEN DE TRIPLETAS\n"+tablaTripletas();
        }
        // ---- Render de tablas alineadas ----
        private static final int ANCHO_MAX=42;
        private static String[] envolver(String v,int ancho){
            if(v==null)v="";
            if(v.isEmpty())return new String[]{""};
            List<String> lineas=new ArrayList<>();int i=0;
            while(i<v.length()){
                if(v.length()-i<=ancho){lineas.add(v.substring(i));break;}
                int corte=v.lastIndexOf(' ',i+ancho);
                int fin=corte>i?corte:i+ancho;
                lineas.add(v.substring(i,fin).trim());
                i=fin;while(i<v.length()&&v.charAt(i)==' ')i++;
            }
            return lineas.toArray(new String[0]);
        }
        private static String rellenar(String v,int ancho){StringBuilder sb=new StringBuilder(v);while(sb.length()<ancho)sb.append(' ');return sb.toString();}
        private static String borde(int[] anchos,char izq,char medio,char der){
            StringBuilder sb=new StringBuilder().append(izq);
            for(int c=0;c<anchos.length;c++){for(int k=0;k<anchos[c];k++)sb.append('─');sb.append(c==anchos.length-1?der:medio);}
            return sb.append('\n').toString();
        }
        private static String filaTabla(String[] celdas,int[] anchos){
            String[][] env=new String[celdas.length][];int lineas=1;
            for(int c=0;c<celdas.length;c++){env[c]=envolver(celdas[c]==null?"":celdas[c],anchos[c]);lineas=Math.max(lineas,env[c].length);}
            StringBuilder sb=new StringBuilder();
            for(int ln=0;ln<lineas;ln++){sb.append('│');for(int c=0;c<celdas.length;c++){String v=ln<env[c].length?env[c][ln]:"";sb.append(rellenar(v,anchos[c])).append('│');}sb.append('\n');}
            return sb.toString();
        }
        private static String tabla(String[] cabecera,List<String[]> filas){
            int cols=cabecera.length;int[] anchos=new int[cols];
            for(int c=0;c<cols;c++){int ancho=cabecera[c].length();for(String[] f:filas)ancho=Math.max(ancho,f[c]==null?0:f[c].length());anchos[c]=Math.min(Math.max(ancho,1),ANCHO_MAX);}
            StringBuilder sb=new StringBuilder();
            sb.append(borde(anchos,'┌','┬','┐'));
            sb.append(filaTabla(cabecera,anchos));
            sb.append(borde(anchos,'├','┼','┤'));
            for(String[] f:filas)sb.append(filaTabla(f,anchos));
            sb.append(borde(anchos,'└','┴','┘'));
            return sb.toString();
        }
    }
    public static Resultado generar(Analizador.Informe informe) {
        return generar(informe,false);
    }
    /** TAC de destino, incluyendo los reconocedores y sus datos estáticos. */
    public static Resultado generar8086(Analizador.Informe informe) {
        return generar(informe,true);
    }
    private static Resultado generar(Analizador.Informe informe,boolean destino8086) {
        if(!informe.lexicoCorrecto||!informe.sintaxisCorrecta||informe.semantico==null||!informe.semantico.correcto)
            throw new IllegalArgumentException("Corrige lexico, sintaxis y semantica antes de generar codigo intermedio.");
        Generador g=new Generador();
        if(destino8086&&informe.arbol.hijos.stream().anyMatch(n->n.clase.equals("modelo"))) {
            g.formales=new Reconocimiento8086(g, informe);
        }
        g.programa(informe.arbol);return new Resultado(g.codigo);
    }
    static final class Generador {
        final List<Instruccion> codigo=new ArrayList<>();
        final Deque<Map<String,String>> ambitos=new ArrayDeque<>();
        final Deque<String[]> ciclos=new ArrayDeque<>();
        int temp,etiqueta,simbolo;
        Reconocimiento8086 formales;
        Generador(){ambitos.push(new LinkedHashMap<>());}
        String tmp(){return "$t"+(++temp);}
        String label(){return "L"+(++etiqueta);}
        void emit(String op,String a,String b,String r,SintaxisSemantica.Nodo n){
            Token t=n.identificador!=null&&Set.of("DECLARE","CONST","PARAM_DEF").contains(op)?n.identificador:n.token;
            codigo.add(new Instruccion(op,a,b,r,t.beginLine,t.beginColumn,n.inicio,n.fin));
        }
        String calc(String op,String a,String b,SintaxisSemantica.Nodo n){String r=tmp();emit(op,a,b,r,n);return r;}
        String declarar(String n){String r=n+"$"+(++simbolo);ambitos.peek().put(n,r);return r;}
        String id(String n){for(Map<String,String> a:ambitos)if(a.containsKey(n))return a.get(n);return n;}
        void marca(String l,SintaxisSemantica.Nodo n){emit("LABEL","","",l,n);}
        void salto(String l,SintaxisSemantica.Nodo n){emit("GOTO","","",l,n);}
        void programa(SintaxisSemantica.Nodo n){
            emit("PROGRAM",n.nombre,"","",n);
            for(SintaxisSemantica.Nodo h:n.hijos)if(!h.clase.equals("funcion"))stmt(h);
            if(formales!=null)formales.ejercicio(n);
            emit("HALT","","","",n);
            for(SintaxisSemantica.Nodo h:n.hijos)if(h.clase.equals("funcion"))stmt(h);
            if(formales!=null)formales.rutinas();
        }
        void bloque(SintaxisSemantica.Nodo n){ambitos.push(new LinkedHashMap<>());for(SintaxisSemantica.Nodo h:n.hijos)stmt(h);ambitos.pop();}
        void stmt(SintaxisSemantica.Nodo n){
            List<SintaxisSemantica.Nodo> h=n.hijos;
            switch(n.clase){
                case "bloque":bloque(n);break;
                case "declaracion": {
                    if(formales!=null&&formales.alfabeto(n))break;
                    if(n.tipo.nombre.equals("arreglo")&&!h.isEmpty()&&h.get(0).clase.equals("lista_literal")){
                        List<String> valores=new ArrayList<>();
                        for(SintaxisSemantica.Nodo e:h.get(0).hijos)valores.add(calc("COPY",expr(e),"",e));
                        String d=declarar(n.nombre);
                        emit(n.constante?"CONST":"DECLARE",d,n.tipo.toString(),"",n);
                        emit("ARRAY_INIT",d,String.valueOf(valores.size()),"",n);
                        for(int k=0;k<valores.size();k++){
                            String ref=calc("REF",d,"",n), addr=calc("INDEX_ADDR",ref,String.valueOf(k),n);
                            emit("STORE_INDEX",addr,valores.get(k),"",n);
                        }
                        break;
                    }
                    String compacto=h.isEmpty()?null:literalConjunto(h.get(0));
                    String v=(h.isEmpty()||compacto!=null)?null:expr(h.get(0));
                    String d=declarar(n.nombre);
                    emit(n.constante?"CONST":"DECLARE",d,n.tipo.toString(),"",n);
                    if(compacto!=null)emit("COPY",compacto,"",d,n);
                    else if(v!=null)emit("COPY",v,"",d,n);
                    break;
                }
                case "asignacion": {
                    SintaxisSemantica.Nodo iz=h.get(0);
                    if(iz.clase.equals("indice")){String a=calc("REF",expr(iz.hijos.get(0)),"",n),b=expr(iz.hijos.get(1));String addr=calc("INDEX_ADDR",a,b,n);emit("STORE_INDEX",addr,expr(h.get(1)),"",n);}
                    else {if(formales!=null)formales.usoNoEscalar(iz);emit("COPY",expr(h.get(1)),"",id(iz.nombre),n);}break;
                }
                case "llamada":expr(h.get(0));break;
                case "si": {
                    String no=label(),fin=label();emit("IF_FALSE",expr(h.get(0)),"",no,n);bloque(h.get(1));salto(fin,n);marca(no,n);if(h.size()>2)bloque(h.get(2));marca(fin,n);break;
                }
                case "mientras": {
                    String ini=label(),fin=label();marca(ini,n);emit("IF_FALSE",expr(h.get(0)),"",fin,n);ciclos.push(new String[]{fin,ini});bloque(h.get(1));ciclos.pop();salto(ini,n);marca(fin,n);break;
                }
                case "repetir": {
                    String limite=calc("COPY",expr(h.get(0)),"",n),contador=tmp();emit("COPY","0","",contador,n);
                    emit("CHECK_NONNEG",limite,"","",n);
                    String ini=label(),paso=label(),fin=label();marca(ini,n);emit("IF_FALSE",calc("<",contador,limite,n),"",fin,n);
                    ciclos.push(new String[]{fin,paso});bloque(h.get(1));ciclos.pop();marca(paso,n);emit("COPY",calc("+",contador,"1",n),"",contador,n);salto(ini,n);marca(fin,n);break;
                }
                case "para": {
                    String iter=calc("ITER",expr(h.get(0)),"",n),ini=label(),fin=label();ambitos.push(new LinkedHashMap<>());String v=declarar(n.nombre);
                    marca(ini,n);emit("IF_FALSE",calc("HAS_NEXT",iter,"",n),"",fin,n);emit("COPY",calc("NEXT",iter,"",n),"",v,n);
                    ciclos.push(new String[]{fin,ini});bloque(h.get(1));ciclos.pop();salto(ini,n);marca(fin,n);ambitos.pop();break;
                }
                case "segun": {
                    String valor=calc("COPY",expr(h.get(0)),"",n),fin=label();
                    for(int k=1;k<h.size();k++){SintaxisSemantica.Nodo c=h.get(k);if(c.clase.equals("defecto"))bloque(c.hijos.get(0));else{String sig=label();emit("IF_FALSE",calc("==",valor,expr(c.hijos.get(0)),n),"",sig,n);bloque(c.hijos.get(1));salto(fin,n);marca(sig,n);}}
                    marca(fin,n);break;
                }
                case "romper":salto(ciclos.peek()[0],n);break;
                case "continuar":salto(ciclos.peek()[1],n);break;
                case "retornar":emit("RETURN",h.isEmpty()?"":expr(h.get(0)),"","",n);break;
                case "funcion": {
                    marca("fn_"+n.nombre,n);emit("FUNC_BEGIN",n.nombre,n.tipo.toString(),"",n);ambitos.push(new LinkedHashMap<>());
                    for(int k=0;k<n.parametros.size();k++){SintaxisSemantica.Nodo p=n.parametros.get(k);emit("PARAM_DEF",String.valueOf(k),p.tipo.toString(),declarar(p.nombre),p);}
                    bloque(h.get(0));if(n.tipo.nombre.equals("vacio"))emit("RETURN","","","",n);ambitos.pop();emit("FUNC_END",n.nombre,"","",n);break;
                }
                case "modelo":modelo(n);break;
                default:throw new IllegalStateException("Instruccion sin IR: "+n.clase);
            }
        }
        String expr(SintaxisSemantica.Nodo n){
            List<SintaxisSemantica.Nodo> h=n.hijos;
            if(formales!=null){String traducida=formales.expresion(n);if(traducida!=null)return traducida;}
            switch(n.clase){
                case "id":return id(n.nombre);
                case "literal":return n.token.image;
                case "unaria":
                    if(n.nombre.equals("-")&&h.get(0).clase.equals("literal")&&h.get(0).token.kind==KleiaConstants.NUM_ENTERO)
                        return "-"+h.get(0).token.image;
                    return calc("UNARY_"+n.nombre,expr(h.get(0)),"",n);
                case "binaria":
                    if(n.nombre.equals("&&")||n.nombre.equals("||")){
                        String r=tmp(),otro=label(),fin=label();String a=expr(h.get(0));
                        emit("IF_FALSE",a,"",otro,n);
                        emit("COPY",n.nombre.equals("||")?"verdadero":expr(h.get(1)),"",r,n);salto(fin,n);marca(otro,n);
                        emit("COPY",n.nombre.equals("&&")?"falso":expr(h.get(1)),"",r,n);marca(fin,n);return r;
                    }
                    String izq=calc("COPY",expr(h.get(0)),"",n);
                    return calc(n.nombre,izq,expr(h.get(1)),n);
                case "indice":return calc("LOAD_INDEX",calc("REF",expr(h.get(0)),"",n),expr(h.get(1)),n);
                case "propiedad":return calc("GET_PROPERTY",expr(h.get(0)),n.nombre,n);
                case "call": {
                    SintaxisSemantica.Nodo f=h.get(0);String nombre;String receptor=null;
                    if(f.clase.equals("propiedad")){receptor=calc("REF",expr(f.hijos.get(0)),"",n);nombre=f.nombre;}else nombre=f.nombre;
                    List<String> args=new ArrayList<>();if(receptor!=null)args.add(receptor);
                    for(int k=1;k<h.size();k++)args.add(calc("COPY",expr(h.get(k)),"",n));
                    for(String a:args)emit("PARAM",a,"","",n);
                    return calc(receptor==null?"CALL":"CALL_METHOD",nombre,String.valueOf(args.size()),n);
                }
                case "lista_literal": {
                    String r=calc("NEW_LIST","","",n);
                    for(SintaxisSemantica.Nodo e:h)emit("INSERT",r,expr(e),"",n);
                    return r;
                }
                case "conjunto_literal": {
                    if(n.nombre.equals("mapa")){
                        String r=calc("NEW_MAP","","",n);
                        for(int k=0;k<h.size();k++){
                            String a=calc("COPY",expr(h.get(k)),"",h.get(k));
                            String par=calc("PAIR",a,expr(h.get(++k)),n);emit("INSERT",r,par,"",n);
                        }
                        return r;
                    }
                    String compacto=literalConjunto(n);
                    if(compacto!=null)return calc("NEW_SET",compacto,"",n);
                    String r=calc("NEW_SET","","",n);
                    for(SintaxisSemantica.Nodo e:h)emit("INSERT",r,expr(e),"",n);
                    return r;
                }
                default:throw new IllegalStateException("Expresion sin IR: "+n.clase);
            }
        }
        /** Representacion compacta de un conjunto literal de la forma {'0', '1'}, o null si no es literal puro. */
        String literalConjunto(SintaxisSemantica.Nodo n){
            if(n.clase.equals("conjunto_literal")&&!n.nombre.equals("mapa")){
                StringBuilder sb=new StringBuilder("{");
                for(int k=0;k<n.hijos.size();k++){
                    SintaxisSemantica.Nodo e=n.hijos.get(k);
                    if(!e.clase.equals("literal"))return null;
                    if(k>0)sb.append(", ");
                    sb.append(e.token.image);
                }
                return sb.append("}").toString();
            }
            return null;
        }
        /** Patron de una ER consolidado en una unica cadena limpia. */
        String patronTexto(List<Token> ts){
            StringBuilder sb=new StringBuilder();
            for(int k=0;k<ts.size();k++){
                String img=ts.get(k).image;
                if(k>0){String prev=ts.get(k-1).image;if(!(img.equals(")")||img.equals("*")||prev.equals("(")))sb.append(' ');}
                sb.append(img);
            }
            return sb.toString();
        }
        /** Conjunto de identificadores o simbolos en notacion compacta {a, b}. */
        String conjuntoTokens(List<Token> ts){
            StringBuilder sb=new StringBuilder("{");
            for(int k=0;k<ts.size();k++){if(k>0)sb.append(", ");sb.append(ts.get(k).image);}
            return sb.append("}").toString();
        }
        /** Configuracion compacta de un automata: estados, alfabeto, inicial, finales y transiciones. */
        String configAutomata(SintaxisSemantica.Modelo m){
            StringBuilder sb=new StringBuilder("{estados:").append(conjuntoTokens(m.estados)).append("; alfabeto:").append(id(m.alfabeto.image)).append("; inicial:").append(m.inicial.image).append("; finales:").append(conjuntoTokens(m.finales)).append("; transiciones:{");
            for(int k=0;k<m.transiciones.size();k++){
                SintaxisSemantica.Transicion t=m.transiciones.get(k);
                if(k>0)sb.append("; ");
                sb.append(t.origen.image).append(" -").append(t.simbolo.image).append("-> ").append(t.destinos.size()==1?t.destinos.get(0).image:conjuntoTokens(t.destinos));
            }
            return sb.append("}}").toString();
        }
        /** Definicion agrupada de una gramatica: terminales, no terminales, inicio y producciones. */
        String configGramatica(SintaxisSemantica.Modelo m){
            StringBuilder sb=new StringBuilder("{terminales:").append(conjuntoTokens(m.terminales)).append("; no_terminales:").append(conjuntoTokens(m.estados)).append("; inicio:").append(m.inicial.image).append("; producciones:{");
            for(int k=0;k<m.producciones.size();k++){
                SintaxisSemantica.Produccion p=m.producciones.get(k);
                if(k>0)sb.append("; ");
                sb.append(p.izquierda.image).append(" -> ");
                for(int j=0;j<p.alternativas.size();j++){
                    if(j>0)sb.append(" | ");
                    List<Token> alt=p.alternativas.get(j);
                    if(alt.isEmpty())sb.append("epsilon");
                    else for(int i=0;i<alt.size();i++){if(i>0)sb.append(' ');sb.append(alt.get(i).image);}
                }
            }
            return sb.append("}}").toString();
        }
        /** Declaracion de un modelo formal como un unico cuadruplo de creacion compacta. */
        void modelo(SintaxisSemantica.Nodo n){
            if(formales!=null&&formales.modelo(n))return;
            SintaxisSemantica.Modelo m=n.modelo;String d=declarar(n.nombre);String tipo=n.tipo.nombre;String r;
            if(tipo.equals("er")) r=calc("CREAR_ER",patronTexto(m.patron),id(m.alfabeto.image),n);
            else if(tipo.equals("gramatica")) r=calc("CREAR_GRAMATICA",configGramatica(m),"",n);
            else r=calc("CREAR_"+tipo.toUpperCase(Locale.ROOT),configAutomata(m),"",n);
            emit("MODEL_VALIDATE",r,"","",n);
            emit("COPY",r,"",d,n);
        }
    }
}
