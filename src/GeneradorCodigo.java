import java.util.*;

/**
 * Generador de codigo objeto para Intel 8086 (16 bits, DOS, sintaxis MASM/TASM).
 * Traduce el codigo de tres direcciones de KLEIA a un programa .ASM real.
 * No interpreta el IR: cada cuadruplo se convierte en instrucciones 8086.
 */
public final class GeneradorCodigo {
    public static final class Resultado {
        public final String programa;
        public final String asm;
        public final List<String> errores;
        public final List<String> avisos;
        Resultado(String p,String a,List<String> e,List<String> av){
            programa=p;asm=a;errores=Collections.unmodifiableList(new ArrayList<>(e));avisos=Collections.unmodifiableList(new ArrayList<>(av));
        }
        public boolean correcto(){return errores.isEmpty();}
    }

    private static final int CAP_STR=256;
    private static final int MAX_PARAMS=8;

    public static Resultado generar(CodigoIntermedio.Resultado ir,String programa){
        if(ir==null) throw new IllegalArgumentException("No hay codigo intermedio para traducir.");
        Gen g=new Gen(programa,ir.instrucciones);
        return g.generar();
    }

    private static final class FuncionInfo {
        final String nombre,retorno;
        final List<String> params=new ArrayList<>(),tipos=new ArrayList<>();
        FuncionInfo(String n,String r){nombre=n;retorno=r;}
    }
    private static final class Param {
        final String valor,tipo;
        Param(String v,String t){valor=v;tipo=t;}
    }
    private static final class Literal {
        final String texto,etiqueta;
        Literal(String t,String e){texto=t;etiqueta=e;}
    }

    private static final class Gen {
        final String programa;
        final List<CodigoIntermedio.Instruccion> codigo;
        final List<String> errores=new ArrayList<>(),avisos=new ArrayList<>();
        final Map<String,String> tipos=new LinkedHashMap<>();
        final Map<String,FuncionInfo> funciones=new LinkedHashMap<>();
        final Map<String,String> etiquetas=new LinkedHashMap<>();
        final Map<String,Literal> literales=new LinkedHashMap<>();
        final Set<String> destinos=new LinkedHashSet<>();
        final List<String> ordenVariables=new ArrayList<>();
        final List<Param> params=new ArrayList<>();
        String funcionActual;
        int numeroVar,numeroLit,numeroEtiqueta;
        boolean usaStrings,usaEntrada,usaNumeroATexto,usaTextoANumero;

        Gen(String p,List<CodigoIntermedio.Instruccion> c){programa=p==null||p.isEmpty()?"Programa":p;codigo=Collections.unmodifiableList(new ArrayList<>(c));}

        Resultado generar(){
            recolectarSimbolos();
            inferirTipos();
            validarTipos();
            String asm=emitir();
            return new Resultado(programa,asm,errores,avisos);
        }

        // ------------------------------------------------------------------
        // 1. Tabla de simbolos del IR: declaraciones, parametros y funciones.
        // ------------------------------------------------------------------
        void recolectarSimbolos(){
            FuncionInfo actual=null;
            for(CodigoIntermedio.Instruccion i:codigo){
                switch(i.op){
                    case "DECLARE": case "CONST":
                        registrarTipo(i.a,i.b);
                        destinos.add(i.a);
                        break;
                    case "PARAM_DEF":
                        registrarTipo(i.resultado,i.b);
                        destinos.add(i.resultado);
                        if(actual!=null){actual.params.add(i.resultado);actual.tipos.add(i.b);}
                        break;
                    case "FUNC_BEGIN":
                        actual=new FuncionInfo(i.a,i.b);
                        funciones.put(i.a,actual);
                        break;
                    case "FUNC_END":
                        actual=null;
                        break;
                    case "LABEL": case "GOTO": case "IF_FALSE": case "HALT":
                    case "PROGRAM": case "PARAM": case "RETURN":
                        break;
                    default:
                        if(!i.resultado.isEmpty()){destinos.add(i.resultado);}
                        break;
                }
            }
            // Los temporales tambien pueden aparecer como destino de COPY/operaciones.
            for(CodigoIntermedio.Instruccion i:codigo){
                if(!i.resultado.isEmpty()&&!i.op.equals("LABEL")&&!i.op.equals("GOTO")&&!i.op.equals("IF_FALSE")&&!i.op.equals("PROGRAM"))destinos.add(i.resultado);
            }
            for(String v:destinos)if(!tipos.containsKey(v))tipos.put(v,null);
        }

        void registrarTipo(String variable,String tipo){
            if(variable==null||variable.isEmpty())return;
            if(tipo==null)return;
            tipos.put(variable,tipo);
            if(!ordenVariables.contains(variable))ordenVariables.add(variable);
        }

        // ------------------------------------------------------------------
        // 2. Propagacion de tipos por el TAC (necesaria para elegir DW/DB).
        // ------------------------------------------------------------------
        void inferirTipos(){
            for(int ronda=0;ronda<codigo.size()+2;ronda++){
                boolean cambio=false;
                for(CodigoIntermedio.Instruccion i:codigo){
                    String t=tipoResultado(i);
                    if(t!=null&&!t.equals("?")&&!t.equals("error")){
                        String anterior=tipos.get(i.resultado);
                        if(anterior==null){tipos.put(i.resultado,t);cambio=true;}
                    }
                }
                if(!cambio)break;
            }
            for(String v:destinos){
                if(tipos.get(v)==null)tipos.put(v,"?");
                if(!ordenVariables.contains(v))ordenVariables.add(v);
            }
        }

        String tipoResultado(CodigoIntermedio.Instruccion i){
            String r=i.resultado;
            if(r==null||r.isEmpty())return null;
            switch(i.op){
                case "COPY":
                    return tipoDe(i.a);
                case "+":
                    if(esTexto(tipoDe(i.a))||esTexto(tipoDe(i.b)))return "cadena";
                    return combinarNumero(tipoDe(i.a),tipoDe(i.b));
                case "-": case "*":
                    return combinarNumero(tipoDe(i.a),tipoDe(i.b));
                case "/":
                    return "real";
                case "%": return "entero";
                case "==": case "!=": case "<": case "<=": case ">": case ">=": case "HAS_NEXT":
                    return "logico";
                case "UNARY_!": return "logico";
                case "UNARY_+": case "UNARY_-": return tipoDe(i.a);
                case "CALL":
                    return tipoRetorno(i.a);
                case "CALL_METHOD": return "?";
                case "ITER": return "?";
                case "NEXT": return "?";
                case "NEW_LIST": return "lista<>";
                case "NEW_SET": return "conjunto<>";
                case "NEW_MAP": return "mapa<,>";
                case "PAIR": return "?";
                case "LOAD_INDEX": return "?";
                case "GET_PROPERTY": return "?";
                case "REF": case "INDEX_ADDR": return "?";
                case "CREAR_ER": return "er";
                case "CREAR_AFD": return "afd";
                case "CREAR_AFND": return "afnd";
                case "CREAR_GRAMATICA": return "gramatica";
                default: return null;
            }
        }

        String combinarNumero(String a,String b){
            if("real".equals(a)||"real".equals(b))return "real";
            if("entero".equals(a)||"entero".equals(b))return "entero";
            return "?";
        }

        String tipoRetorno(String nombre){
            FuncionInfo f=funciones.get(nombre);
            if(f!=null)return f.retorno;
            if(nombre==null)return "?";
            switch(nombre){
                case "mostrar": case "explicar": case "dibujar": return "vacio";
                case "aCadena": return "cadena";
                case "aEntero": return "entero";
                case "aReal": return "real";
                case "longitud": return "entero";
                case "leer": return "cadena";
                case "leerEntero": return "entero";
                case "leerReal": return "real";
                case "leerLogico": return "logico";
                case "leerAlfabeto": return "alfabeto";
                case "leerEstados": case "leerFinales": return "conjunto<estado>";
                case "evaluar": return "resultado";
                case "coincideCon": return "logico";
                case "reconocerGramatica": return "logico";
                case "perteneceAlAlfabeto": return "logico";
                case "generar": return "lista<cadena>";
                case "aAFD": return "afd";
                case "aAFND": return "afnd";
                case "minimizar": return "afd";
                case "union": case "interseccion": case "diferencia": return "conjunto<>";
                case "crearAFD": return "afd";
                case "crearAFND": return "afnd";
                case "leerTransiciones": case "leerTransicionesAFND": return "mapa<,>";
                default: return "?";
            }
        }

        String tipoDe(String v){
            if(v==null)return "vacio";
            String t=tipos.get(v);
            if(t!=null&&!t.equals("?"))return t;
            String literal=tipoLiteral(v);
            if(!literal.equals("?"))return literal;
            if(t!=null)return t;
            return "?";
        }

        String tipoLiteral(String v){
            if(v==null||v.isEmpty())return "vacio";
            if(v.equals("verdadero")||v.equals("falso"))return "logico";
            if(v.startsWith("\"")&&v.endsWith("\""))return "cadena";
            if(v.startsWith("'")&&v.endsWith("'"))return "simbolo";
            if(v.matches("[+-]?[0-9]+"))return "entero";
            if(v.matches("[+-]?[0-9]+\\.[0-9]+"))return "real";
            return "?";
        }

        boolean esTexto(String t){return "cadena".equals(t);}
        boolean esNumero(String t){return "entero".equals(t)||"logico".equals(t)||"simbolo".equals(t);}

        void validarTipos(){
            for(Map.Entry<String,String> e:tipos.entrySet()){
                String v=e.getKey(),t=e.getValue();
                if(t==null||t.equals("?")||t.equals("vacio"))continue;
                if(t.equals("real")){
                    error("La variable o temporal "+v+" es de tipo real. El generador 8086 de 16 bits implementa enteros, logicos, simbolos y cadenas.");
                }else if(t.startsWith("arreglo")||t.startsWith("lista")||t.startsWith("conjunto")||t.startsWith("mapa")||t.startsWith("pila")||t.startsWith("cola")||t.equals("alfabeto")){
                    error("La variable "+v+" usa el tipo "+t+"; las colecciones no se traducen a 8086 en esta entrega.");
                }else if(t.equals("er")||t.equals("afd")||t.equals("afnd")||t.equals("gramatica")||t.equals("resultado")||t.equals("estado")){
                    error("La variable "+v+" usa el tipo "+t+"; los modelos formales no se traducen a 8086.");
                }else if(!t.equals("entero")&&!t.equals("logico")&&!t.equals("simbolo")&&!t.equals("cadena")){
                    error("No se pudo determinar el tipo 8086 de "+v+" ("+t+").");
                }
            }
            String funcion=null;
            for(CodigoIntermedio.Instruccion i:codigo){
                if(i.op.equals("FUNC_BEGIN"))funcion=i.a;
                else if(i.op.equals("FUNC_END"))funcion=null;
                else if(i.op.equals("CALL")&&funcion!=null&&funcion.equals(i.a))
                    error("La recursion de "+funcion+" (linea "+i.linea+") no esta soportada por el convenio de llamadas 8086 de esta entrega.");
                switch(i.op){
                    case "STORE_INDEX": case "LOAD_INDEX": case "INDEX_ADDR": case "REF":
                    case "GET_PROPERTY": case "NEW_LIST": case "NEW_SET": case "NEW_MAP":
                    case "INSERT": case "PAIR": case "ITER": case "HAS_NEXT": case "NEXT":
                    case "CALL_METHOD": case "MODEL_VALIDATE": case "CREAR_ER": case "CREAR_AFD":
                    case "CREAR_AFND": case "CREAR_GRAMATICA":
                        error("La operacion IR "+i.op+" (linea "+i.linea+") no tiene traduccion 8086 en esta entrega.");
                        break;
                    default:
                        break;
                }
            }
        }

        void error(String s){if(!errores.contains(s))errores.add(s);}
        void aviso(String s){if(!avisos.contains(s))avisos.add(s);}

        // ------------------------------------------------------------------
        // 3. Emision del ensamblador.
        // ------------------------------------------------------------------
        String emitir(){
            StringBuilder d=new StringBuilder();
            d.append("; KLEIA 1.4 - codigo objeto Intel 8086 (16 bits, DOS)\n");
            d.append("; Programa: ").append(programa).append("\n");
            d.append("; Generado desde TAC; no se ejecuta el IR.\n\n");
            d.append(".MODEL SMALL\n.STACK 200h\n.DATA\n\n");
            for(String v:ordenVariables){
                String t=tipos.get(v);
                if(t==null||t.equals("?")||t.equals("vacio")||t.equals("real"))continue;
                if(t.equals("cadena")){
                    d.append(etiquetaVar(v)).append(" DB ").append(CAP_STR).append(" DUP(0)\n");
                }else{
                    d.append(etiquetaVar(v)).append(" DW 0\n");
                }
            }
            d.append("\n; Parametros de llamada\n");
            for(int k=0;k<MAX_PARAMS;k++)d.append("P").append(k).append(" DB ").append(CAP_STR).append(" DUP(0)\n");
            d.append("LINEBUF DB ").append(CAP_STR).append(" DUP(0)\n");
            d.append("INBUF DB 126,0,126 DUP(0)\n");
            // Los literales se descubren al emitir; se reservan al final en una segunda pasada.
            StringBuilder cuerpo=new StringBuilder();
            cuerpo.append(".CODE\nstart:\n");
            cuerpo.append("    mov ax,@data\n    mov ds,ax\n\n");
            for(CodigoIntermedio.Instruccion i:codigo)emitirInstruccion(cuerpo,i);
            if(errores.isEmpty())cuerpo.append("\n    mov ax,4C00h\n    int 21h\n");
            cuerpo.append("\n").append(runtime());
            cuerpo.append("\nEND start\n");
            if(!literales.isEmpty()){
                d.append("\n; Cadenas y simbolos literales\n");
                for(Literal l:literales.values()){
                    d.append(l.etiqueta).append(" DB ");
                    byte[] bs=bytesLiteral(l.texto);
                    for(int k=0;k<bs.length;k++){
                        if(k>0)d.append(',');
                        d.append(bs[k]&0xFF);
                    }
                    if(bs.length>0)d.append(',');
                    d.append("0\n");
                }
            }
            return d.toString()+cuerpo;
        }

        String etiquetaVar(String v){
            String e=etiquetas.get(v);
            if(e==null){e="V"+(numeroVar++);etiquetas.put(v,e);}
            return e;
        }

        String etiquetaLiteral(String texto){
            Literal l=literales.get(texto);
            if(l==null){l=new Literal(texto,"S"+(numeroLit++));literales.put(texto,l);}
            return l.etiqueta;
        }

        String etiquetaFuncion(String nombre){return "fn_"+nombre;}
        String etiquetaFinFuncion(String nombre){return "fn_"+nombre+"_end";}
        String nuevaEtiqueta(){return "C"+(numeroEtiqueta++);}

        void emitirInstruccion(StringBuilder b,CodigoIntermedio.Instruccion i){
            switch(i.op){
                case "PROGRAM": b.append("; programa ").append(i.a).append("\n");break;
                case "DECLARE": case "CONST": case "PARAM_DEF": break;
                case "LABEL":
                    b.append(etiquetaCodigo(i.resultado)).append(":\n");break;
                case "GOTO":
                    b.append("    jmp ").append(etiquetaCodigo(i.resultado)).append("\n");break;
                case "IF_FALSE": {
                    String t=tipoDe(i.a);
                    if("cadena".equals(t)){
                        error("La condicion de la linea "+i.linea+" es una cadena; se esperaba logico.");
                        break;
                    }
                    cargarAX(b,i.a);
                    b.append("    test ax,ax\n");
                    b.append("    jz ").append(etiquetaCodigo(i.resultado)).append("\n");
                    break;
                }
                case "COPY": asignar(b,i.resultado,i.a,i.linea);break;
                case "+": case "-": case "*": case "%": operar(b,i);break;
                case "/":
                    error("La division real (linea "+i.linea+") no se traduce al 8086 de 16 bits. Usa enteros y el operador % o adapta el programa.");
                    break;
                case "==": case "!=": case "<": case "<=": case ">": case ">=": comparar(b,i);break;
                case "UNARY_!": unaria(b,i,"!");break;
                case "UNARY_-": unaria(b,i,"-");break;
                case "UNARY_+": unaria(b,i,"+");break;
                case "PARAM": guardarParametro(b,i.a,tipoDe(i.a),i.linea);break;
                case "CALL": llamada(b,i);break;
                case "FUNC_BEGIN":
                    funcionActual=i.a;b.append("\n; ---- funcion ").append(i.a).append(" ----\n");break;
                case "FUNC_END":
                    b.append(etiquetaFinFuncion(i.a)).append(":\n    ret\n");funcionActual=null;break;
                case "RETURN": {
                    if(i.a!=null&&!i.a.isEmpty()){
                        String t=tipoDe(i.a);
                        if("cadena".equals(t)){
                            error("El retorno de cadenas de usuario (linea "+i.linea+") no esta soportado por el convenio 8086 de esta entrega.");
                        }else{
                            cargarAX(b,i.a);
                        }
                    }else{
                        b.append("    xor ax,ax\n");
                    }
                    if(funcionActual!=null)b.append("    jmp ").append(etiquetaFinFuncion(funcionActual)).append("\n");
                    break;
                }
                case "HALT":
                    b.append("\n; fin del programa\n    mov ax,4C00h\n    int 21h\n");break;
                default:
                    // Las operaciones no soportadas ya se informaron en validarTipos().
                    break;
            }
        }

        String etiquetaCodigo(String l){
            if(l==null||l.isEmpty())return "L0";
            return l.startsWith("fn_")?l:"L_"+l;
        }

        void asignar(StringBuilder b,String destino,String fuente,int linea){
            String td=tipoDe(destino),tf=tipoDe(fuente);
            if("cadena".equals(td)){
                if("cadena".equals(tf)||esLiteralTexto(fuente)){
                    cargarSI(b,fuente);
                    b.append("    lea di,[").append(etiquetaVar(destino)).append("]\n");
                    b.append("    call strcpy\n");
                }else{
                    error("Asignacion incompatible en linea "+linea+": "+td+" = "+tf+".");
                }
            }else if(esNumero(td)){
                if(esNumero(tf)||esLiteralNumero(fuente)){
                    cargarAX(b,fuente);
                    b.append("    mov [").append(etiquetaVar(destino)).append("],ax\n");
                }else{
                    error("Asignacion incompatible en linea "+linea+": "+td+" = "+tf+".");
                }
            }else if("?".equals(td)){
                error("No se pudo determinar el tipo destino "+destino+" en linea "+linea+".");
            }
        }

        void operar(StringBuilder b,CodigoIntermedio.Instruccion i){
            String ta=tipoDe(i.a),tb=tipoDe(i.b),tr=tipoDe(i.resultado);
            if("cadena".equals(tr)||"cadena".equals(ta)||"cadena".equals(tb)){
                if(i.op.equals("+")&&"cadena".equals(tr)){
                    cargarSI(b,i.a);
                    b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n    call strcpy\n");
                    cargarSI(b,i.b);
                    b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n    call strcat\n");
                }else{
                    error("Operacion de cadena no soportada en linea "+i.linea+": "+i.op+".");
                }
                return;
            }
            if(!esNumero(ta)||!esNumero(tb)||!esNumero(tr)){
                error("Operacion "+i.op+" con tipos no numericos en linea "+i.linea+" ("+ta+", "+tb+").");
                return;
            }
            cargarAX(b,i.a);
            cargarBX(b,i.b);
            switch(i.op){
                case "+": b.append("    add ax,bx\n");break;
                case "-": b.append("    sub ax,bx\n");break;
                case "*": b.append("    imul bx\n");break;
                case "%":
                    b.append("    cwd\n    idiv bx\n    mov ax,dx\n");break;
                default: error("Operador aritmetico no soportado: "+i.op);return;
            }
            b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
        }

        void comparar(StringBuilder b,CodigoIntermedio.Instruccion i){
            String ta=tipoDe(i.a),tb=tipoDe(i.b);
            String salto;
            switch(i.op){
                case "==": salto="jne";break;
                case "!=": salto="je";break;
                case "<": salto="jge";break;
                case "<=": salto="jg";break;
                case ">": salto="jle";break;
                case ">=": salto="jl";break;
                default: error("Comparacion no soportada: "+i.op);return;
            }
            String fin=nuevaEtiqueta();
            if("cadena".equals(ta)||"cadena".equals(tb)){
                if(!i.op.equals("==")&&!i.op.equals("!=")){
                    error("Solo == y != se admiten para cadenas en 8086 (linea "+i.linea+").");
                    return;
                }
                cargarSI(b,i.a);
                cargarDI(b,i.b);
                b.append("    call strcmp\n    or ax,ax\n");
                b.append("    ").append(salto).append(" ").append(fin).append("\n");
                b.append("    mov ax,1\n    jmp ").append(fin).append("_fin\n");
                b.append(fin).append(":\n    xor ax,ax\n").append(fin).append("_fin:\n");
            }else{
                if(!esNumero(ta)||!esNumero(tb)){
                    error("Comparacion con tipos no numericos en linea "+i.linea+".\n");
                    return;
                }
                cargarAX(b,i.a);
                cargarBX(b,i.b);
                b.append("    cmp ax,bx\n");
                b.append("    ").append(salto).append(" ").append(fin).append("\n");
                b.append("    mov ax,1\n    jmp ").append(fin).append("_fin\n");
                b.append(fin).append(":\n    xor ax,ax\n").append(fin).append("_fin:\n");
            }
            b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
        }

        void unaria(StringBuilder b,CodigoIntermedio.Instruccion i,String op){
            cargarAX(b,i.a);
            if(op.equals("!"))b.append("    xor ax,1\n");
            else if(op.equals("-"))b.append("    neg ax\n");
            b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
        }

        void guardarParametro(StringBuilder b,String valor,String tipo,int linea){
            int k=params.size();
            if(k>=MAX_PARAMS){error("La llamada de la linea "+linea+" supera "+MAX_PARAMS+" parametros.");return;}
            String slot="P"+k;
            if("cadena".equals(tipo)||esLiteralTexto(valor)){
                cargarSI(b,valor);
                b.append("    lea di,[").append(slot).append("]\n    call strcpy\n");
            }else if(esNumero(tipo)||esLiteralNumero(valor)){
                cargarAX(b,valor);
                b.append("    mov word ptr [").append(slot).append("],ax\n");
            }else{
                error("No se puede pasar el parametro "+valor+" (linea "+linea+", tipo "+tipo+").");
            }
            params.add(new Param(valor,tipo));
        }

        void llamada(StringBuilder b,CodigoIntermedio.Instruccion i){
            String nombre=i.a;
            int cantidad=0;
            try{cantidad=Integer.parseInt(i.b);}catch(Exception ex){cantidad=params.size();}
            if(cantidad<0||cantidad>params.size())cantidad=params.size();
            List<Param> args=new ArrayList<>(params.subList(params.size()-cantidad,params.size()));
            FuncionInfo f=funciones.get(nombre);
            if(f!=null){
                if(cantidad!=f.params.size()){
                    error("La funcion "+nombre+" espera "+f.params.size()+" parametros y recibe "+cantidad+" (linea "+i.linea+").");
                }else{
                    for(int k=0;k<cantidad;k++){
                        String tipo=f.tipos.get(k);
                        if("cadena".equals(tipo)){
                            b.append("    lea si,[P").append(k).append("]\n");
                            b.append("    lea di,[").append(etiquetaVar(f.params.get(k))).append("]\n    call strcpy\n");
                        }else{
                            b.append("    mov ax,word ptr [P").append(k).append("]\n");
                            b.append("    mov [").append(etiquetaVar(f.params.get(k))).append("],ax\n");
                        }
                    }
                    b.append("    call ").append(etiquetaFuncion(nombre)).append("\n");
                    if(!i.resultado.isEmpty()){
                        if("cadena".equals(tipoDe(i.resultado))){
                            error("El retorno de cadena de "+nombre+" no esta soportado en 8086 (linea "+i.linea+").");
                        }else{
                            b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
                        }
                    }
                }
                params.clear();
                return;
            }
            nativa(b,i,nombre,args);
            params.clear();
        }

        void nativa(StringBuilder b,CodigoIntermedio.Instruccion i,String nombre,List<Param> args){
            switch(nombre){
                case "mostrar": {
                    if(args.size()!=1){error("mostrar espera un argumento (linea "+i.linea+").");return;}
                    Param p=args.get(0);
                    if(esTexto(p.tipo)||esLiteralTexto(p.valor)){
                        cargarSI(b,p.valor);
                        b.append("    call print_str\n");
                    }else if("logico".equals(p.tipo)){
                        cargarAX(b,p.valor);
                        String falso=nuevaEtiqueta(),fin=nuevaEtiqueta();
                        b.append("    test ax,ax\n    jz ").append(falso).append("\n");
                        b.append("    lea si,[").append(etiquetaLiteral("verdadero")).append("]\n    call print_str\n");
                        b.append("    jmp ").append(fin).append("\n").append(falso).append(":\n");
                        b.append("    lea si,[").append(etiquetaLiteral("falso")).append("]\n    call print_str\n");
                        b.append(fin).append(":\n");
                    }else if("simbolo".equals(p.tipo)){
                        cargarAX(b,p.valor);
                        b.append("    mov dl,al\n    mov ah,02h\n    int 21h\n");
                    }else if(esNumero(p.tipo)){
                        cargarAX(b,p.valor);
                        b.append("    lea di,[LINEBUF]\n    call int_to_str\n");
                        b.append("    lea si,[LINEBUF]\n    call print_str\n");
                    }else{
                        error("mostrar no soporta el tipo "+p.tipo+" (linea "+i.linea+").");
                        return;
                    }
                    b.append("    call print_nl\n");
                    break;
                }
                case "aCadena": {
                    if(args.size()!=1){error("aCadena espera un argumento (linea "+i.linea+").");return;}
                    if(i.resultado.isEmpty())return;
                    Param p=args.get(0);
                    b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n");
                    if("cadena".equals(p.tipo)||esLiteralTexto(p.valor)){
                        cargarSI(b,p.valor);
                        b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n    call strcpy\n");
                    }else if("logico".equals(p.tipo)){
                        cargarAX(b,p.valor);
                        String falso=nuevaEtiqueta(),fin=nuevaEtiqueta();
                        b.append("    test ax,ax\n    jz ").append(falso).append("\n");
                        b.append("    lea si,[").append(etiquetaLiteral("verdadero")).append("]\n");
                        b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n    call strcpy\n");
                        b.append("    jmp ").append(fin).append("\n").append(falso).append(":\n");
                        b.append("    lea si,[").append(etiquetaLiteral("falso")).append("]\n");
                        b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n    call strcpy\n");
                        b.append(fin).append(":\n");
                    }else if("simbolo".equals(p.tipo)){
                        cargarAX(b,p.valor);
                        b.append("    mov [").append(etiquetaVar(i.resultado)).append("],al\n");
                        b.append("    mov byte ptr [").append(etiquetaVar(i.resultado)).append("+1],0\n");
                    }else if(esNumero(p.tipo)){
                        cargarAX(b,p.valor);
                        b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n    call int_to_str\n");
                    }else{
                        error("aCadena no soporta el tipo "+p.tipo+" (linea "+i.linea+").");
                    }
                    break;
                }
                case "aEntero": {
                    if(args.size()!=1){error("aEntero espera un argumento (linea "+i.linea+").");return;}
                    Param p=args.get(0);
                    if(esTexto(p.tipo)||esLiteralTexto(p.valor)){
                        cargarSI(b,p.valor);
                        b.append("    call str_to_int\n");
                    }else if(esNumero(p.tipo)){
                        cargarAX(b,p.valor);
                    }else{
                        error("aEntero no soporta el tipo "+p.tipo+" (linea "+i.linea+").");
                        return;
                    }
                    if(!i.resultado.isEmpty())b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
                    break;
                }
                case "longitud": {
                    if(args.size()!=1){error("longitud espera un argumento (linea "+i.linea+").");return;}
                    Param p=args.get(0);
                    if(!(esTexto(p.tipo)||esLiteralTexto(p.valor))){error("longitud exige cadena (linea "+i.linea+").");return;}
                    cargarSI(b,p.valor);
                    b.append("    call strlen\n");
                    if(!i.resultado.isEmpty())b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
                    break;
                }
                case "leer": {
                    if(args.size()>0&&(esTexto(args.get(0).tipo)||esLiteralTexto(args.get(0).valor))){
                        cargarSI(b,args.get(0).valor);
                        b.append("    call print_str\n    call print_nl\n");
                    }
                    b.append("    lea di,[").append(etiquetaVar(i.resultado)).append("]\n    call read_line\n");
                    break;
                }
                case "leerEntero": {
                    if(args.size()>0&&(esTexto(args.get(0).tipo)||esLiteralTexto(args.get(0).valor))){
                        cargarSI(b,args.get(0).valor);
                        b.append("    call print_str\n    call print_nl\n");
                    }
                    b.append("    lea di,[LINEBUF]\n    call read_line\n");
                    b.append("    lea si,[LINEBUF]\n    call str_to_int\n");
                    if(!i.resultado.isEmpty())b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
                    break;
                }
                case "leerLogico": {
                    if(args.size()>0&&(esTexto(args.get(0).tipo)||esLiteralTexto(args.get(0).valor))){
                        cargarSI(b,args.get(0).valor);
                        b.append("    call print_str\n    call print_nl\n");
                    }
                    b.append("    lea di,[LINEBUF]\n    call read_line\n");
                    b.append("    mov al,[LINEBUF]\n    and al,0DFh\n");
                    String falso=nuevaEtiqueta(),fin=nuevaEtiqueta();
                    b.append("    cmp al,'V'\n    je ").append(fin).append("\n");
                    b.append("    cmp al,'1'\n    je ").append(fin).append("\n");
                    b.append("    xor ax,ax\n    jmp ").append(falso).append("\n");
                    b.append(fin).append(":\n    mov ax,1\n").append(falso).append(":\n");
                    if(!i.resultado.isEmpty())b.append("    mov [").append(etiquetaVar(i.resultado)).append("],ax\n");
                    break;
                }
                case "aReal": case "leerReal":
                    error("La funcion "+nombre+" usa reales y no se traduce al 8086 de 16 bits (linea "+i.linea+").");
                    break;
                default:
                    error("La funcion nativa "+nombre+" no tiene traduccion 8086 (linea "+i.linea+").");
                    break;
            }
        }

        void cargarAX(StringBuilder b,String v){
            if(v==null)return;
            if(v.equals("verdadero")){b.append("    mov ax,1\n");return;}
            if(v.equals("falso")){b.append("    xor ax,ax\n");return;}
            if(v.matches("[+-]?[0-9]+")){b.append("    mov ax,").append(v).append("\n");return;}
            if(v.startsWith("'")&&v.endsWith("'")){b.append("    mov ax,").append(codigoSimbolo(v)).append("\n");return;}
            if(v.startsWith("\"")){error("Se intento usar una cadena como numero: "+v);return;}
            b.append("    mov ax,[").append(etiquetaVar(v)).append("]\n");
        }

        void cargarBX(StringBuilder b,String v){
            if(v==null)return;
            if(v.equals("verdadero")){b.append("    mov bx,1\n");return;}
            if(v.equals("falso")){b.append("    xor bx,bx\n");return;}
            if(v.matches("[+-]?[0-9]+")){b.append("    mov bx,").append(v).append("\n");return;}
            if(v.startsWith("'")&&v.endsWith("'")){b.append("    mov bx,").append(codigoSimbolo(v)).append("\n");return;}
            b.append("    mov bx,[").append(etiquetaVar(v)).append("]\n");
        }

        void cargarSI(StringBuilder b,String v){
            if(v==null){b.append("    lea si,[LINEBUF]\n");return;}
            if(v.startsWith("\"")){b.append("    lea si,[").append(etiquetaLiteral(v)).append("]\n");return;}
            b.append("    lea si,[").append(etiquetaVar(v)).append("]\n");
        }

        void cargarDI(StringBuilder b,String v){
            if(v==null){b.append("    lea di,[LINEBUF]\n");return;}
            if(v.startsWith("\"")){b.append("    lea di,[").append(etiquetaLiteral(v)).append("]\n");return;}
            b.append("    lea di,[").append(etiquetaVar(v)).append("]\n");
        }

        boolean esLiteralTexto(String v){return v!=null&&v.startsWith("\"");}
        boolean esLiteralNumero(String v){return v!=null&&(v.matches("[+-]?[0-9]+")||v.equals("verdadero")||v.equals("falso")||(v.startsWith("'")&&v.endsWith("'")));}

        int codigoSimbolo(String v){
            String s=decodificar(v);
            if(s.isEmpty())return 0;
            int cp=s.codePointAt(0);
            if(cp>255){error("El simbolo "+v+" no cabe en un byte DOS.");return 63;}
            return cp;
        }

        byte[] bytesLiteral(String v){
            String s=decodificar(v);
            byte[] out=new byte[s.length()];
            for(int k=0;k<s.length();k++)out[k]=(byte)(s.charAt(k)&0xFF);
            return out;
        }

        String decodificar(String literal){
            if(literal==null||literal.length()<2)return "";
            String s=literal.substring(1,literal.length()-1);
            StringBuilder b=new StringBuilder();
            for(int k=0;k<s.length();k++){
                char c=s.charAt(k);
                if(c=='\\'&&k+1<s.length()){
                    char e=s.charAt(++k);
                    if(e=='n')b.append('\n');
                    else if(e=='t')b.append('\t');
                    else if(e=='r')b.append('\r');
                    else b.append(e);
                }else b.append(c);
            }
            return b.toString();
        }

        // ------------------------------------------------------------------
        // 4. Rutinas de apoyo en ensamblador (E/S y cadenas, INT 21h).
        // ------------------------------------------------------------------
        String runtime(){
            return
            "; ---- rutinas de apoyo DOS/8086 ----\n"+
            "print_str:\n"+
            "    push ax\n    push dx\n    push si\n"+
            "ps_loop:\n"+
            "    lodsb\n    or al,al\n    jz ps_done\n"+
            "    mov dl,al\n    mov ah,02h\n    int 21h\n    jmp ps_loop\n"+
            "ps_done:\n"+
            "    pop si\n    pop dx\n    pop ax\n    ret\n\n"+
            "print_nl:\n"+
            "    push ax\n    push dx\n"+
            "    mov dl,13\n    mov ah,02h\n    int 21h\n"+
            "    mov dl,10\n    mov ah,02h\n    int 21h\n"+
            "    pop dx\n    pop ax\n    ret\n\n"+
            "strcpy:\n"+
            "    push ax\n"+
            "sc_loop:\n"+
            "    mov al,[si]\n    mov [di],al\n    inc si\n    inc di\n    or al,al\n    jnz sc_loop\n"+
            "    pop ax\n    ret\n\n"+
            "strcat:\n"+
            "    push ax\n    push si\n    push di\n"+
            "scat_find:\n"+
            "    mov al,[di]\n    or al,al\n    jz scat_copy\n    inc di\n    jmp scat_find\n"+
            "scat_copy:\n"+
            "    mov al,[si]\n    mov [di],al\n    inc si\n    inc di\n    or al,al\n    jnz scat_copy\n"+
            "    pop di\n    pop si\n    pop ax\n    ret\n\n"+
            "strcmp:\n"+
            "    push bx\n"+
            "scmp_loop:\n"+
            "    mov al,[si]\n    mov bl,[di]\n    cmp al,bl\n    jne scmp_diff\n"+
            "    or al,al\n    jz scmp_equal\n    inc si\n    inc di\n    jmp scmp_loop\n"+
            "scmp_diff:\n"+
            "    mov ax,1\n    jmp scmp_done\n"+
            "scmp_equal:\n"+
            "    xor ax,ax\n"+
            "scmp_done:\n"+
            "    pop bx\n    ret\n\n"+
            "strlen:\n"+
            "    xor ax,ax\n"+
            "sl_loop:\n"+
            "    cmp byte ptr [si],0\n    je sl_done\n"+
            "    inc ax\n    inc si\n    jmp sl_loop\n"+
            "sl_done:\n"+
            "    ret\n\n"+
            "int_to_str:\n"+
            "    push ax\n    push bx\n    push cx\n    push dx\n    push si\n"+
            "    mov si,di\n"+
            "    mov bx,ax\n"+
            "    or bx,bx\n    jns its_pos\n"+
            "    mov byte ptr [di],'-'\n    inc di\n    neg ax\n"+
            "its_pos:\n"+
            "    xor cx,cx\n    mov bx,10\n"+
            "its_div:\n"+
            "    xor dx,dx\n    div bx\n    push dx\n    inc cx\n"+
            "    or ax,ax\n    jnz its_div\n"+
            "its_pop:\n"+
            "    pop dx\n    add dl,'0'\n    mov [di],dl\n    inc di\n    loop its_pop\n"+
            "    mov byte ptr [di],0\n"+
            "    pop si\n    pop dx\n    pop cx\n    pop bx\n    pop ax\n    ret\n\n"+
            "str_to_int:\n"+
            "    push bx\n    push cx\n    push dx\n    push si\n"+
            "    xor bx,bx\n    xor ax,ax\n"+
            "sti_skip:\n"+
            "    mov cl,[si]\n"+
            "    cmp cl,' '\n    je sti_next\n"+
            "    cmp cl,9\n    je sti_next\n"+
            "    jmp sti_sign\n"+
            "sti_next:\n"+
            "    inc si\n    jmp sti_skip\n"+
            "sti_sign:\n"+
            "    cmp cl,'-'\n    jne sti_plus\n"+
            "    mov bx,1\n    inc si\n    jmp sti_digits\n"+
            "sti_plus:\n"+
            "    cmp cl,'+'\n    jne sti_digits\n"+
            "    inc si\n"+
            "sti_digits:\n"+
            "    mov cl,[si]\n"+
            "    cmp cl,'0'\n    jb sti_end\n"+
            "    cmp cl,'9'\n    ja sti_end\n"+
            "    sub cl,'0'\n"+
            "    xor ch,ch\n"+
            "    mov dx,10\n    mul dx\n"+
            "    mov dl,cl\n    xor dh,dh\n    add ax,dx\n"+
            "    inc si\n    jmp sti_digits\n"+
            "sti_end:\n"+
            "    or bx,bx\n    jz sti_done\n"+
            "    neg ax\n"+
            "sti_done:\n"+
            "    pop si\n    pop dx\n    pop cx\n    pop bx\n    ret\n\n"+
            "read_line:\n"+
            "    push ax\n    push cx\n    push dx\n    push si\n    push di\n"+
            "    mov dx,OFFSET INBUF\n"+
            "    mov byte ptr [INBUF],126\n"+
            "    mov byte ptr [INBUF+1],0\n"+
            "    mov ah,0Ah\n    int 21h\n"+
            "    mov dl,13\n    mov ah,02h\n    int 21h\n"+
            "    mov dl,10\n    mov ah,02h\n    int 21h\n"+
            "    mov cl,[INBUF+1]\n    xor ch,ch\n"+
            "    lea si,[INBUF+2]\n"+
            "    jcxz rl_end\n"+
            "rl_copy:\n"+
            "    mov al,[si]\n    mov [di],al\n    inc si\n    inc di\n    loop rl_copy\n"+
            "rl_end:\n"+
            "    mov byte ptr [di],0\n"+
            "    pop di\n    pop si\n    pop dx\n    pop cx\n    pop ax\n    ret\n";
        }
    }
}
