import java.util.*;
import java.math.*;

/** Comprobador estatico de KLEIA. No ejecuta instrucciones ni simula modelos. */
public final class AnalizadorSemantico {
    public static class Simbolo {
        public String nombre,tipo,categoria,ambito,infoExtra; public int linea;
        public int columna, nivel;
        public String almacenamiento="—", valorInicial="—";
        Simbolo(String n,String t,String c,String a,int l,String e){nombre=n;tipo=t;categoria=c;ambito=a;linea=l;infoExtra=e;}
    }
    public static class ResultadoSemantico {
        public boolean correcto=true;
        public final List<String> errores=new ArrayList<>(), avisos=new ArrayList<>();
        public final List<Simbolo> tablaFija=new ArrayList<>(), tablaId=new ArrayList<>(), tablaFunc=new ArrayList<>(), tablaFuncUsuario=new ArrayList<>();
        public final List<Simbolo> tablaModelo=new ArrayList<>(), tablaUso=new ArrayList<>();
        final Map<SintaxisSemantica.Nodo,String> tiposExpresion=new IdentityHashMap<>();
        final Map<SintaxisSemantica.Nodo,String> valoresNumericos=new IdentityHashMap<>();
        final Map<String,String> clasificacionesGramatica=new LinkedHashMap<>();
        final Map<String,String> padresAmbito=new LinkedHashMap<>();
        final List<Referencia> referencias=new ArrayList<>();
    }
    static final class Referencia {
        final Token token;final Simbolo declaracion;final String ambito,modo;
        Referencia(Token t,Simbolo d,String a,String m){token=t;declaracion=d;ambito=a;modo=m;}
        public String toString(){return modo+" en "+token.beginLine+":"+token.beginColumn+" · "+ambito;}
    }
    private static final SintaxisSemantica.Tipo ERROR=new SintaxisSemantica.Tipo("error"), DESCONOCIDO=new SintaxisSemantica.Tipo("?"), VACIO=new SintaxisSemantica.Tipo("vacio"), ENTERO=new SintaxisSemantica.Tipo("entero"), REAL=new SintaxisSemantica.Tipo("real"), LOGICO=new SintaxisSemantica.Tipo("logico"), CADENA=new SintaxisSemantica.Tipo("cadena"), SIMBOLO=new SintaxisSemantica.Tipo("simbolo"), ESTADO=new SintaxisSemantica.Tipo("estado"), ALFABETO=new SintaxisSemantica.Tipo("alfabeto");
    private static final Object NO_VALOR=new Object();
    private static final class Valor {
        final SintaxisSemantica.Tipo tipo; final Object dato;
        Valor(SintaxisSemantica.Tipo t){this(t,NO_VALOR);} Valor(SintaxisSemantica.Tipo t,Object v){tipo=t;dato=v;}
        boolean conocido(){return dato!=NO_VALOR;}
    }
    private static final class Id extends Simbolo {
        final SintaxisSemantica.Tipo t; final boolean fijo,global;
        Id(String n,SintaxisSemantica.Tipo t,String c,String a,int l,boolean fijo,boolean global){super(n,t.toString(),c,a,l,"-");this.t=t;this.fijo=fijo;this.global=global;}
    }
    private static final class Ambito {
        final Ambito padre; final String nombre; final Map<String,Id> ids=new LinkedHashMap<>();
        final int nivel;
        Ambito(Ambito p,String n){padre=p;nombre=n;nivel=p==null?0:p.nivel+1;}
        Id buscar(String n){Id s=ids.get(n);return s!=null?s:padre==null?null:padre.buscar(n);}
    }
    private static final class Flujo {
        Map<Id,Valor> valores=new LinkedHashMap<>(); final Set<Id> escritos=new HashSet<>(); boolean vivo=true;
        Flujo copia(){Flujo f=new Flujo();f.valores.putAll(valores);f.escritos.addAll(escritos);f.vivo=vivo;return f;}
    }
    private static final class Funcion {
        String nombre; SintaxisSemantica.Tipo retorno; List<SintaxisSemantica.Tipo> tipos=new ArrayList<>(); SintaxisSemantica.Nodo nodo; Simbolo simbolo;
        final Set<Id> requiere=new LinkedHashSet<>(); final Set<Funcion> llamadas=new LinkedHashSet<>();
        Funcion(String n,SintaxisSemantica.Tipo r){nombre=n;retorno=r;}
    }
    private static final class Contexto {
        Funcion funcion; int ciclos; boolean soloTipos;
        final Set<Id> recorridos=new LinkedHashSet<>();
        List<Flujo> salidas,continuaciones;
        Contexto copia(){Contexto c=new Contexto();c.funcion=funcion;c.ciclos=ciclos;c.soloTipos=soloTipos;c.recorridos.addAll(recorridos);c.salidas=salidas;c.continuaciones=continuaciones;return c;}
    }
    private static final class LlamadaGlobal {
        final Funcion funcion; final SintaxisSemantica.Nodo nodo; final Set<Id> inicializados;
        LlamadaGlobal(Funcion f,SintaxisSemantica.Nodo n,Flujo flujo){funcion=f;nodo=n;inicializados=new HashSet<>(flujo.valores.keySet());}
    }
    private static final class ModeloInfo {
        final String nombre; final Set<String> estados=new LinkedHashSet<>();
        ModeloInfo(String t,String n){nombre=n;}
    }
    private static final class EstadoInfo {
        final String modelo,nombre; EstadoInfo(String m,String n){modelo=m;nombre=n;}
        @Override public boolean equals(Object o){return o instanceof EstadoInfo && modelo.equals(((EstadoInfo)o).modelo)&&nombre.equals(((EstadoInfo)o).nombre);}
        @Override public int hashCode(){return Objects.hash(modelo,nombre);}
    }
    private static final class ResultadoInfo {
        final SintaxisSemantica.Tipo recorrido; ResultadoInfo(SintaxisSemantica.Tipo t){recorrido=t;}
    }
    private static final class Comprobador {
        final ResultadoSemantico res=new ResultadoSemantico();
        final Map<String,Funcion> funciones=new LinkedHashMap<>(); final Map<String,Id> catalogo=new LinkedHashMap<>();
        final Map<SintaxisSemantica.Nodo,Id> globales=new IdentityHashMap<>(); final List<LlamadaGlobal> llamadasGlobales=new ArrayList<>();
        final Set<String> mensajes=new HashSet<>(); int numeroAmbito;
        final Set<SintaxisSemantica.Nodo> sinValorEstable=Collections.newSetFromMap(new IdentityHashMap<>());
        Comprobador(){reservadas();nativas();}
        void error(Token t,String codigo,String texto){String m="[Línea "+t.beginLine+", columna "+t.beginColumn+"] "+codigo+": "+texto;if(mensajes.add(m))res.errores.add(m);res.correcto=false;}
        void aviso(Token t,String texto){String m="[Línea "+t.beginLine+"] "+texto;if(mensajes.add(m))res.avisos.add(m);}
        void reservadas(){for(String s:KleiaConstants.tokenImage)if(s.startsWith("\"") && s.length()>2){String v=s.substring(1,s.length()-1);res.tablaFija.add(new Simbolo(v,"token fijo","PALABRA_O_SIGNO","-",0,"-"));}}
        void nativa(String nombre,SintaxisSemantica.Tipo r,SintaxisSemantica.Tipo... args){Funcion f=new Funcion(nombre,r);f.tipos.addAll(Arrays.asList(args));funciones.put(nombre,f);res.tablaFunc.add(new Simbolo(nombre,r.toString(),"NATIVA","global",0,f.tipos.toString()));}
        SintaxisSemantica.Tipo t(String n,SintaxisSemantica.Tipo... a){return new SintaxisSemantica.Tipo(n,a);}
        void nativas(){
            for(String n:new String[]{"leer","leerEntero","leerReal","leerLogico","leerAlfabeto","leerEstados"})nativa(n,n.equals("leer")?CADENA:n.equals("leerEntero")?ENTERO:n.equals("leerReal")?REAL:n.equals("leerLogico")?LOGICO:n.equals("leerAlfabeto")?ALFABETO:t("conjunto",ESTADO),CADENA);
            nativa("mostrar",VACIO,t("cualquier valor"));nativa("longitud",ENTERO,t("cadena o coleccion"));
            nativa("aEntero",ENTERO,t("entero, real o cadena"));nativa("aReal",REAL,t("entero, real o cadena"));nativa("aCadena",CADENA,t("basico o estado"));
            nativa("evaluar",t("resultado"),t("afd o afnd"),CADENA);nativa("coincideCon",LOGICO,t("er"),CADENA);nativa("generar",t("lista",CADENA),t("er o gramatica"),ENTERO);
            nativa("reconocerGramatica",LOGICO,t("gramatica"),CADENA);
            nativa("aAFND",t("afnd"),t("er"));nativa("aAFD",t("afd"),t("afnd"));nativa("minimizar",t("afd"),t("afd"));nativa("dibujar",VACIO,t("afd o afnd"));nativa("explicar",VACIO,t("resultado"));
            for(String n:new String[]{"union","interseccion","diferencia"})nativa(n,t("mismo conjunto"),t("conjunto o alfabeto"),t("mismo tipo"));
            nativa("perteneceAlAlfabeto",LOGICO,CADENA,ALFABETO);
            nativa("leerEstado",ESTADO,CADENA,t("conjunto",ESTADO));nativa("leerFinales",t("conjunto",ESTADO),CADENA,t("conjunto",ESTADO));
            SintaxisSemantica.Tipo afdMap=t("mapa",ESTADO,t("mapa",SIMBOLO,ESTADO)),afndMap=t("mapa",ESTADO,t("mapa",CADENA,t("conjunto",ESTADO)));
            nativa("leerTransiciones",afdMap,ALFABETO,t("conjunto",ESTADO));nativa("leerTransicionesAFND",afndMap,ALFABETO,t("conjunto",ESTADO));
            nativa("crearAFD",t("afd"),ALFABETO,t("conjunto",ESTADO),ESTADO,t("conjunto",ESTADO),afdMap);
            nativa("crearAFND",t("afnd"),ALFABETO,t("conjunto",ESTADO),ESTADO,t("conjunto",ESTADO),afndMap);
        }
        boolean basico(SintaxisSemantica.Tipo t){return Arrays.asList("entero","real","logico","simbolo","cadena").contains(t.nombre);}
        boolean numero(SintaxisSemantica.Tipo t){return t.equals(ENTERO)||t.equals(REAL);}
        boolean coleccion(SintaxisSemantica.Tipo t){return Arrays.asList("arreglo","lista","conjunto","mapa","pila","cola","alfabeto").contains(t.nombre);}
        boolean comparable(SintaxisSemantica.Tipo t){return basico(t)||t.equals(ESTADO);}
        boolean compatible(SintaxisSemantica.Tipo a,SintaxisSemantica.Tipo b){
            if(a.equals(ERROR)||b.equals(ERROR)||a.equals(DESCONOCIDO)||b.equals(DESCONOCIDO))return true;
            if(!a.nombre.equals(b.nombre)||a.args.size()!=b.args.size())return false;
            for(int i=0;i<a.args.size();i++)if(!compatible(a.args.get(i),b.args.get(i)))return false;return true;
        }
        void exigirTipo(Token tok,SintaxisSemantica.Tipo esperado,SintaxisSemantica.Tipo real,String donde){if(!compatible(esperado,real))error(tok,"TIPO",donde+": se esperaba "+esperado+" y se obtuvo "+real+". Usa una conversion explicita si corresponde.");}
        void validarTipo(SintaxisSemantica.Tipo tp,Token tok){if(tp.nombre.equals("mapa")&&!comparable(tp.args.get(0)))error(tok,"CLAVE", "La clave de mapa debe ser basica o estado.");for(SintaxisSemantica.Tipo a:tp.args)validarTipo(a,tok);}
        void ejecutar(SintaxisSemantica.Nodo programa){
            // Se recopilan signaturas y nombres globales; las instrucciones conservan su orden.
            for(SintaxisSemantica.Nodo n:programa.hijos){
                if(n.clase.equals("funcion")){
                    if(funciones.containsKey(n.nombre)||catalogo.containsKey(n.nombre)){error(n.token,"DUPLICADO","Funcion o nombre global repetido: "+n.nombre);continue;}
                    Funcion f=new Funcion(n.nombre,n.tipo);f.nodo=n;for(SintaxisSemantica.Nodo p:n.parametros){f.tipos.add(p.tipo);validarTipo(p.tipo,p.token);}validarTipo(n.tipo,n.token);funciones.put(n.nombre,f);
                    List<String> ps=new ArrayList<>();for(SintaxisSemantica.Nodo p:n.parametros)ps.add(p.tipo+" "+p.nombre);
                    Token pos=n.identificador==null?n.token:n.identificador;
                    fnSimbolo(f,new Simbolo(n.nombre,n.tipo.toString(),"FUNCION","global",pos.beginLine,"("+String.join(", ",ps)+")"),pos.beginColumn);
                }else if(n.clase.equals("declaracion")||n.clase.equals("modelo")){
                    Id s=new Id(n.nombre,n.tipo,n.clase.equals("modelo")?"MODELO":n.constante?"CONSTANTE":"VARIABLE","global",n.token.beginLine,n.constante,true);
                    globales.put(n,s);if(catalogo.containsKey(n.nombre)||funciones.containsKey(n.nombre))error(n.token,"DUPLICADO","Nombre global repetido o reservado para funcion: "+n.nombre);else catalogo.put(n.nombre,s);
                    if(n.clase.equals("modelo"))res.tablaModelo.add(new Simbolo(n.nombre,n.tipo.toString(),"MODELO","global",n.token.beginLine,n.tipo.nombre));
                }
            }
            Ambito principal=new Ambito(null,"global");Flujo flujo=new Flujo();Contexto ctx=new Contexto();
            for(SintaxisSemantica.Nodo n:programa.hijos)if(!n.clase.equals("funcion"))sentencia(n,principal,flujo,ctx);
            Ambito entornoFunciones=new Ambito(null,"global");entornoFunciones.ids.putAll(catalogo);
            for(Funcion fn:funciones.values())if(fn.nodo!=null){
                Contexto fc=new Contexto();fc.funcion=fn;Ambito fa=ambito(entornoFunciones,fn.nombre);Flujo ff=new Flujo();
                for(Id s:catalogo.values())ff.valores.put(s,s.fijo&&flujo.valores.containsKey(s)?flujo.valores.get(s):new Valor(s.t));
                for(SintaxisSemantica.Nodo p:fn.nodo.parametros){Id id=declarar(p,fa,false,"PARAMETRO",null);ff.valores.put(id,new Valor(p.tipo));}
                bloque(fn.nodo.hijos.get(0),fa,ff,fc,false);
                if(!fn.retorno.equals(VACIO)&&ff.vivo)error(fn.nodo.token,"RETORNO","La funcion "+fn.nombre+" puede terminar sin retornar "+fn.retorno+".");
            }
            boolean cambio;do{cambio=false;for(Funcion f:funciones.values())for(Funcion llamada:f.llamadas)if(f.requiere.addAll(llamada.requiere))cambio=true;}while(cambio);
            for(LlamadaGlobal c:llamadasGlobales)for(Id id:c.funcion.requiere)if(!c.inicializados.contains(id))error(c.nodo.token,"GLOBAL_SIN_VALOR","La llamada a "+c.funcion.nombre+" puede leer "+id.nombre+" antes de su inicializacion.");
        }
        Id declarar(SintaxisSemantica.Nodo n,Ambito a,boolean fijo,String cat,Id preparado){
            validarTipo(n.tipo,n.token);
            if(a.ids.containsKey(n.nombre))error(n.token,"DUPLICADO","El nombre "+n.nombre+" ya existe en el ambito "+a.nombre+".");
            if(funciones.containsKey(n.nombre))error(n.token,"NOMBRE_FUNCION","No se puede usar "+n.nombre+" como variable; es una funcion.");
            Id id=preparado!=null?preparado:new Id(n.nombre,n.tipo,cat,a.nombre,n.token.beginLine,fijo,a.padre==null);
            Token posicion=n.identificador==null?n.token:n.identificador;
            id.linea=posicion.beginLine;id.columna=posicion.beginColumn;id.nivel=a.nivel;
            id.almacenamiento=id.global?"Global":cat.equals("PARAMETRO")?"Parámetro":"Local léxico";
            if(cat.equals("PARAMETRO"))id.valorInicial="Depende de ejecución";
            a.ids.put(n.nombre,id);res.tablaId.add(id);return id;
        }
        void fnSimbolo(Funcion f,Simbolo s,int col){s.columna=col;f.simbolo=s;res.tablaFuncUsuario.add(s);}
        Ambito ambito(Ambito padre,String nombre){res.padresAmbito.put(nombre,padre.nombre);return new Ambito(padre,nombre);}
        void bloque(SintaxisSemantica.Nodo n,Ambito padre,Flujo f,Contexto c,boolean nuevo){Ambito a=nuevo?ambito(padre,padre.nombre+"/bloque"+(++numeroAmbito)):padre;for(SintaxisSemantica.Nodo s:n.hijos){if(!f.vivo)aviso(s.token,"Instruccion inalcanzable.");sentencia(s,a,f,c);}}
        Flujo unir(List<Flujo> fs,Flujo base){
            List<Flujo> vivos=new ArrayList<>();for(Flujo f:fs)if(f.vivo)vivos.add(f);
            if(vivos.isEmpty()){Flujo r=base.copia();r.vivo=false;return r;}
            Flujo r=vivos.get(0).copia();for(Flujo x:vivos)r.escritos.retainAll(x.escritos);for(Flujo f:vivos)for(Id id:new ArrayList<>(r.valores.keySet())){if(!f.valores.containsKey(id))r.valores.remove(id);else if(!Objects.equals(r.valores.get(id).dato,f.valores.get(id).dato))r.valores.put(id,new Valor(id.t));}return r;
        }
        void copiar(Flujo destino,Flujo fuente){destino.valores=fuente.valores;destino.escritos.clear();destino.escritos.addAll(fuente.escritos);destino.vivo=fuente.vivo;}
        void sentencia(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c){
            switch(n.clase){
            case "declaracion":{
                Valor v=n.hijos.isEmpty()?null:expr(n.hijos.get(0),a,f,c,n.tipo);
                Id s=declarar(n,a,n.constante,n.constante?"CONSTANTE":"VARIABLE",globales.get(n));
                s.valorInicial=v==null?"Sin inicializador":!v.conocido()||!basico(v.tipo)?"Depende de ejecución":v.dato instanceof String?"Conocido: \""+Analizador.visible((String)v.dato)+"\"":v.dato instanceof Boolean?Boolean.TRUE.equals(v.dato)?"Conocido: verdadero":"Conocido: falso":"Conocido: "+v.dato;
                if(v!=null){exigirTipo(n.token,n.tipo,v.tipo,"Inicializacion de "+n.nombre);f.valores.put(s,new Valor(n.tipo,v.dato));}break;
            }
            case "modelo":{Id id=declarar(n,a,false,"MODELO",globales.get(n));if(!n.tipo.nombre.equals("er"))res.padresAmbito.put(a.nombre+"/"+n.nombre,a.nombre);ModeloInfo mi=comprobarModelo(n,a,f,c);f.valores.put(id,new Valor(n.tipo,mi));break;}
            case "asignacion":{
                SintaxisSemantica.Nodo dst=n.hijos.get(0);Id raiz=raiz(dst,a);Valor izq=destino(dst,a,f,c);Valor der=expr(n.hijos.get(1),a,f,c,izq.tipo);
                exigirTipo(n.token,izq.tipo,der.tipo,"Asignacion");if(raiz!=null&&raiz.fijo)error(dst.token,"CONSTANTE","No se puede modificar "+raiz.nombre+" ni su contenido.");
                if(dst.clase.equals("id")&&raiz!=null){f.valores.put(raiz,new Valor(raiz.t,der.dato));f.escritos.add(raiz);}
                else if(raiz!=null)f.valores.put(raiz,new Valor(raiz.t));break;
            }
            case "llamada":expr(n.hijos.get(0),a,f,c,null);break;
            case "si":{
                Valor v=expr(n.hijos.get(0),a,f,c,LOGICO);exigirTipo(n.token,LOGICO,v.tipo,"Condicion si");Flujo x=f.copia(),y=f.copia();
                bloque(n.hijos.get(1),a,x,c,true);if(n.hijos.size()>2)bloque(n.hijos.get(2),a,y,c,true);
                copiar(f,Boolean.TRUE.equals(v.dato)?x:Boolean.FALSE.equals(v.dato)?y:unir(Arrays.asList(x,y),f));break;
            }
            case "mientras":case "repetir":case "para":{
                SintaxisSemantica.Tipo esperado=n.clase.equals("mientras")?LOGICO:n.clase.equals("repetir")?ENTERO:null;
                Valor v=expr(n.hijos.get(0),a,f,c,esperado);if(esperado!=null)exigirTipo(n.token,esperado,v.tipo,n.clase);
                if(n.clase.equals("repetir")&&v.dato instanceof BigInteger&&((BigInteger)v.dato).signum()<0)error(n.token,"CANTIDAD","repetir exige un entero no negativo.");
                Contexto cc=c.copia();cc.ciclos++;cc.salidas=new ArrayList<>();cc.continuaciones=new ArrayList<>();Flujo cuerpo=f.copia();Ambito ca=ambito(a,a.nombre+"/ciclo"+(++numeroAmbito));
                if(n.clase.equals("para")){
                    SintaxisSemantica.Tipo elemento=v.tipo.equals(CADENA)?SIMBOLO:v.tipo.equals(ALFABETO)?SIMBOLO:Arrays.asList("arreglo","lista","conjunto").contains(v.tipo.nombre)?v.tipo.args.get(0):ERROR;
                    if(elemento.equals(ERROR)&&!v.tipo.equals(ERROR))error(n.token,"RECORRIDO","para cada admite cadena, arreglo, lista, conjunto o alfabeto.");
                    SintaxisSemantica.Nodo iter=new SintaxisSemantica.Nodo("parametro",n.token);iter.identificador=n.identificador;iter.nombre=n.nombre;iter.tipo=elemento;Id id=declarar(iter,ca,false,"ITERADOR",null);id.valorInicial="Depende de ejecución";cuerpo.valores.put(id,new Valor(elemento));
                    Id r=raiz(n.hijos.get(0),a);if(r!=null)cc.recorridos.add(r);
                }
                invalidarModificadas(n.hijos.get(1),a,cuerpo);bloque(n.hijos.get(1),ca,cuerpo,cc,false);
                List<Flujo> sal=new ArrayList<>(cc.salidas);sal.addAll(cc.continuaciones);if(cuerpo.vivo)sal.add(cuerpo);
                boolean alMenosUna=n.clase.equals("repetir")&&v.dato instanceof BigInteger&&((BigInteger)v.dato).signum()>0;
                if(n.clase.equals("mientras")&&Boolean.TRUE.equals(v.dato)&&invariante(n.hijos.get(0),a)){copiar(f,unir(cc.salidas,f));}
                else if(alMenosUna)copiar(f,unir(sal,f));
                else{sal.add(f.copia());copiar(f,unir(sal,f));}
                break;
            }
            case "segun":{
                Valor selector=expr(n.hijos.get(0),a,f,c,null);if(!comparable(selector.tipo)&&!selector.tipo.equals(ERROR))error(n.token,"SELECCION","segun exige un valor basico o estado.");
                Set<Object> casos=new HashSet<>();List<Flujo> ramas=new ArrayList<>();boolean defecto=false;
                for(int j=1;j<n.hijos.size();j++){SintaxisSemantica.Nodo caso=n.hijos.get(j);Flujo rama=f.copia();if(caso.clase.equals("caso")){Valor v=expr(caso.hijos.get(0),a,f,c,selector.tipo);exigirTipo(caso.token,selector.tipo,v.tipo,"caso");if(v.conocido()&&!casos.add(v.dato))error(caso.token,"CASO_DUPLICADO","Valor de caso repetido.");bloque(caso.hijos.get(1),a,rama,c,true);}else{defecto=true;bloque(caso.hijos.get(0),a,rama,c,true);}ramas.add(rama);}
                if(!defecto&&!(selector.tipo.equals(LOGICO)&&casos.contains(Boolean.TRUE)&&casos.contains(Boolean.FALSE)))ramas.add(f.copia());copiar(f,unir(ramas,f));break;
            }
            case "retornar":{
                if(c.funcion==null){error(n.token,"CONTEXTO","retornar solo puede aparecer en una funcion.");if(!n.hijos.isEmpty())expr(n.hijos.get(0),a,f,c,null);}
                else if(n.hijos.isEmpty()){if(!c.funcion.retorno.equals(VACIO))error(n.token,"RETORNO","Se requiere un valor de tipo "+c.funcion.retorno+".");}
                else{Valor v=expr(n.hijos.get(0),a,f,c,c.funcion.retorno);if(c.funcion.retorno.equals(VACIO))error(n.token,"RETORNO","Una funcion vacio no retorna un valor.");else exigirTipo(n.token,c.funcion.retorno,v.tipo,"retornar");}
                f.vivo=false;break;
            }
            case "romper":case "continuar":
                if(c.ciclos==0)error(n.token,"CONTEXTO",n.clase+" solo puede aparecer dentro de un ciclo.");
                else{Flujo salida=f.copia();salida.vivo=true;(n.clase.equals("romper")?c.salidas:c.continuaciones).add(salida);}f.vivo=false;break;
            default:throw new IllegalStateException("Sentencia no soportada: "+n.clase);
            }
        }
        boolean invariante(SintaxisSemantica.Nodo n,Ambito a){
            if(n.clase.equals("call")||n.clase.equals("propiedad")||n.clase.equals("indice"))return false;
            if(n.clase.equals("id")){Id id=a.buscar(n.nombre);return id!=null&&id.fijo;}
            for(SintaxisSemantica.Nodo h:n.hijos)if(!invariante(h,a))return false;return true;
        }
        void invalidarModificadas(SintaxisSemantica.Nodo n,Ambito a,Flujo f){
            if(n.clase.equals("asignacion")){Id id=raiz(n.hijos.get(0),a);if(id!=null&&f.valores.containsKey(id)&&!id.fijo)f.valores.put(id,new Valor(id.t));}
            if(n.clase.equals("call")&&n.hijos.get(0).clase.equals("propiedad")){Id id=raiz(n.hijos.get(0).hijos.get(0),a);if(id!=null&&f.valores.containsKey(id)&&!id.fijo)f.valores.put(id,new Valor(id.t));}
            for(SintaxisSemantica.Nodo h:n.hijos)invalidarModificadas(h,a,f);
        }
        Id raiz(SintaxisSemantica.Nodo n,Ambito a){if(n.clase.equals("id"))return a.buscar(n.nombre);if(n.clase.equals("indice")||n.clase.equals("propiedad"))return raiz(n.hijos.get(0),a);return null;}
        Valor destino(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c){
            if(n.clase.equals("id")){Id id=a.buscar(n.nombre);if(id==null){error(n.token,"NO_DECLARADO","Variable no declarada: "+n.nombre);return new Valor(ERROR);}res.referencias.add(new Referencia(n.token,id,a.nombre,"Escritura"));res.tiposExpresion.put(n,id.tipo);return new Valor(id.t);}
            if(n.clase.equals("indice")){Valor base=expr(n.hijos.get(0),a,f,c,null);Valor indice=expr(n.hijos.get(1),a,f,c,null);if(base.tipo.equals(CADENA))error(n.token,"INMUTABLE","No se puede modificar una cadena por indice.");Valor v=indice(n,base,indice,true);res.tiposExpresion.put(n,v.tipo.toString());return v;}
            error(n.token,"DESTINO","Las propiedades de modelos y resultados son de solo lectura.");return expr(n,a,f,c,null);
        }
        Valor expr(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c,SintaxisSemantica.Tipo esperado){
            Valor v=exprInterna(n,a,f,c,esperado);res.tiposExpresion.put(n,v.tipo.toString());
            if(!c.soloTipos&&!sinValorEstable.contains(n)&&numero(v.tipo)){
                String valor=v.conocido()?v.dato.toString():null;String anterior=res.valoresNumericos.get(n);
                if(valor==null||anterior!=null&&!anterior.equals(valor)){sinValorEstable.add(n);res.valoresNumericos.remove(n);}else res.valoresNumericos.put(n,valor);
            }
            return v;
        }
        Valor exprInterna(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c,SintaxisSemantica.Tipo esperado){
            switch(n.clase){
            case "id":{
                Id id=a.buscar(n.nombre);if(id==null){error(n.token,"NO_DECLARADO","Identificador no declarado: "+n.nombre);return new Valor(ERROR);}
                res.referencias.add(new Referencia(n.token,id,a.nombre,"Lectura"));
                if(c.funcion!=null&&id.global&&!f.escritos.contains(id)&&!c.soloTipos&&f.vivo)c.funcion.requiere.add(id);
                if(!f.valores.containsKey(id)){if(!c.soloTipos&&f.vivo)error(n.token,"SIN_VALOR","La variable "+n.nombre+" puede usarse antes de recibir un valor.");return new Valor(id.t);}
                return f.valores.get(id);
            }
            case "literal":return literal(n.token);
            case "unaria":{
                if(n.nombre.equals("-")&&n.hijos.get(0).clase.equals("literal")&&n.hijos.get(0).token.kind==KleiaConstants.NUM_ENTERO){res.tiposExpresion.put(n.hijos.get(0),"entero");BigInteger x=new BigInteger(n.hijos.get(0).token.image).negate();rango(n.token,ENTERO,x);return new Valor(ENTERO,x);}
                Valor v=expr(n.hijos.get(0),a,f,c,null);
                if(n.nombre.equals("!")){exigirTipo(n.token,LOGICO,v.tipo,"Negacion");return new Valor(LOGICO,v.dato instanceof Boolean?!((Boolean)v.dato):NO_VALOR);}
                if(!numero(v.tipo)&&!v.tipo.equals(ERROR))error(n.token,"OPERADOR","El signo unario requiere un numero.");
                Object dato=v.dato;if(n.nombre.equals("-")&&dato instanceof BigInteger)dato=((BigInteger)dato).negate();else if(n.nombre.equals("-")&&dato instanceof Double)dato=-((Double)dato);
                rango(n.token,v.tipo,dato);return new Valor(v.tipo,dato);
            }
            case "binaria":return binaria(n,a,f,c);
            case "indice":return indice(n,expr(n.hijos.get(0),a,f,c,null),expr(n.hijos.get(1),a,f,c,null),false);
            case "propiedad":return propiedad(n,expr(n.hijos.get(0),a,f,c,null));
            case "call":return llamada(n,a,f,c,esperado);
            case "lista_literal":case "conjunto_literal":return literalColeccion(n,a,f,c,esperado);
            default:throw new IllegalStateException("Expresion no soportada: "+n.clase);
            }
        }
        Valor literal(Token tok){
            if(tok.kind==KleiaConstants.NUM_ENTERO){BigInteger v=new BigInteger(tok.image);rango(tok,ENTERO,v);return new Valor(ENTERO,v);}
            if(tok.kind==KleiaConstants.NUM_REAL){double v=Double.parseDouble(tok.image);if(v==0.0&&new BigDecimal(tok.image).signum()!=0)error(tok,"RANGO","El literal real es demasiado pequeno para representarse sin perderlo a cero.");rango(tok,REAL,v);return new Valor(REAL,v);}
            if(tok.kind==KleiaConstants.VERDADERO||tok.kind==KleiaConstants.FALSO)return new Valor(LOGICO,tok.image.equals("verdadero"));
            return new Valor(tok.kind==KleiaConstants.LIT_SIMBOLO?SIMBOLO:CADENA,decodificar(tok.image));
        }
        void rango(Token tok,SintaxisSemantica.Tipo tp,Object v){
            if(tp.equals(ENTERO)&&v instanceof BigInteger&&(((BigInteger)v).compareTo(BigInteger.valueOf(Integer.MIN_VALUE))<0||((BigInteger)v).compareTo(BigInteger.valueOf(Integer.MAX_VALUE))>0))error(tok,"RANGO","El entero queda fuera de -2147483648 a 2147483647.");
            if(tp.equals(REAL)&&v instanceof Double&&!Double.isFinite((Double)v))error(tok,"RANGO","El real debe ser finito.");
            if(tp.equals(CADENA)&&v instanceof String&&((String)v).codePointCount(0,((String)v).length())>65535)error(tok,"RANGO","La cadena supera 65535 caracteres.");
        }
        Valor binaria(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c){
            Valor x=expr(n.hijos.get(0),a,f,c,null),y;
            boolean corto=(n.nombre.equals("&&")&&Boolean.FALSE.equals(x.dato))||(n.nombre.equals("||")&&Boolean.TRUE.equals(x.dato));
            // Se verifican tipos/nombres en ramas cortocircuitadas; no se exige inicializacion en ellas.
            Flujo derecho=f;Contexto cd=c;
            if(corto){cd=c.copia();cd.soloTipos=true;derecho=f.copia();for(Ambito aa=a;aa!=null;aa=aa.padre)for(Id id:aa.ids.values())derecho.valores.putIfAbsent(id,new Valor(id.t));}
            y=expr(n.hijos.get(1),a,derecho,cd,null);String op=n.nombre;
            if(x.tipo.equals(ERROR)||y.tipo.equals(ERROR))return new Valor(ERROR);
            if(op.equals("&&")||op.equals("||")){exigirTipo(n.token,LOGICO,x.tipo,"Operador "+op);exigirTipo(n.token,LOGICO,y.tipo,"Operador "+op);Object v=corto?x.dato:x.dato instanceof Boolean&&y.dato instanceof Boolean?(op.equals("&&")?(Boolean)x.dato&&(Boolean)y.dato:(Boolean)x.dato||(Boolean)y.dato):NO_VALOR;return new Valor(LOGICO,v);}
            if(Arrays.asList("==","!=","<","<=",">",">=").contains(op)){
                exigirTipo(n.token,x.tipo,y.tipo,"Comparacion");boolean igualdad=op.equals("==")||op.equals("!=");if(!(igualdad?comparable(x.tipo):numero(x.tipo)))error(n.token,"OPERADOR","Comparacion no permitida para "+x.tipo+".");
                if(x.dato instanceof EstadoInfo&&y.dato instanceof EstadoInfo&&!((EstadoInfo)x.dato).modelo.equals(((EstadoInfo)y.dato).modelo))error(n.token,"ESTADO","No se comparan estados de automatas diferentes.");
                Object v=NO_VALOR;if(x.conocido()&&y.conocido()){
                    if(igualdad)v=op.equals("==")==Objects.equals(x.dato,y.dato);
                    else if(x.dato instanceof Number&&y.dato instanceof Number){int cmp=x.dato instanceof BigInteger&&y.dato instanceof BigInteger?((BigInteger)x.dato).compareTo((BigInteger)y.dato):Double.compare(((Number)x.dato).doubleValue(),((Number)y.dato).doubleValue());v=op.equals("<")?cmp<0:op.equals("<=")?cmp<=0:op.equals(">")?cmp>0:cmp>=0;}
                }return new Valor(LOGICO,v);
            }
            if(op.equals("+")&&x.tipo.equals(CADENA)&&y.tipo.equals(CADENA)){Object v=x.dato instanceof String&&y.dato instanceof String?(String)x.dato+(String)y.dato:NO_VALOR;rango(n.token,CADENA,v);return new Valor(CADENA,v);}
            if(!numero(x.tipo)||!numero(y.tipo)){error(n.token,"OPERADOR","El operador "+op+" requiere numeros compatibles; para concatenar, usa dos cadenas.");return new Valor(ERROR);}
            exigirTipo(n.token,x.tipo,y.tipo,"Operacion "+op);if(op.equals("%")){exigirTipo(n.token,ENTERO,x.tipo,"Residuo");exigirTipo(n.token,ENTERO,y.tipo,"Residuo");}
            SintaxisSemantica.Tipo resultado=op.equals("/")?REAL:x.tipo;Object v=NO_VALOR;
            boolean cero=y.dato instanceof BigInteger&&((BigInteger)y.dato).signum()==0||y.dato instanceof Double&&((Double)y.dato)==0.0;
            if((op.equals("/")||op.equals("%"))&&cero){if(!c.soloTipos)error(n.token,"DIVISION_CERO","Division o residuo entre cero detectable estaticamente.");return new Valor(resultado);}
            if(x.dato instanceof BigInteger&&y.dato instanceof BigInteger&&!op.equals("/")){
                BigInteger u=(BigInteger)x.dato,w=(BigInteger)y.dato;v=op.equals("+")?u.add(w):op.equals("-")?u.subtract(w):op.equals("*")?u.multiply(w):u.remainder(w);
            }else if(x.dato instanceof Number&&y.dato instanceof Number){double u=((Number)x.dato).doubleValue(),w=((Number)y.dato).doubleValue();v=op.equals("+")?u+w:op.equals("-")?u-w:op.equals("*")?u*w:op.equals("/")?u/w:u%w;}
            rango(n.token,resultado,v);return new Valor(resultado,v);
        }
        Valor literalColeccion(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c,SintaxisSemantica.Tipo esperado){
            boolean mapa=n.nombre.equals("mapa"),vacia=n.hijos.isEmpty();String forma=n.clase.equals("lista_literal")?"lista":mapa?"mapa":"conjunto";
            SintaxisSemantica.Tipo tp=esperado;
            boolean contexto=tp!=null&&(forma.equals("lista")&&(tp.nombre.equals("lista")||tp.nombre.equals("arreglo"))||forma.equals("conjunto")&&(tp.nombre.equals("conjunto")||tp.equals(ALFABETO)||vacia&&tp.nombre.equals("mapa"))||forma.equals("mapa")&&tp.nombre.equals("mapa"));
            if(!contexto)tp=null;
            if(vacia){if(tp==null)error(n.token,"TIPO_VACIO","No se puede inferir el tipo de una coleccion vacia en este contexto.");return new Valor(tp!=null?tp:ERROR,tp!=null&&tp.nombre.equals("mapa")?new LinkedHashMap<>():new ArrayList<>());}
            SintaxisSemantica.Tipo kt=tp!=null?(tp.equals(ALFABETO)?SIMBOLO:tp.args.get(0)):null,vt=tp!=null&&mapa?tp.args.get(1):null;
            List<Object> valores=new ArrayList<>();Map<Object,Object> entradas=new LinkedHashMap<>();boolean conocidos=true;
            for(int j=0;j<n.hijos.size();j+=mapa?2:1){Valor v=expr(n.hijos.get(j),a,f,c,kt);if(kt==null)kt=v.tipo;else exigirTipo(n.hijos.get(j).token,kt,v.tipo,"Elemento de coleccion");conocidos&=v.conocido();
                if(mapa){Valor w=expr(n.hijos.get(j+1),a,f,c,vt);if(vt==null)vt=w.tipo;else exigirTipo(n.hijos.get(j+1).token,vt,w.tipo,"Valor del mapa");conocidos&=w.conocido();if(v.conocido()&&entradas.containsKey(v.dato))error(n.hijos.get(j).token,"CLAVE_DUPLICADA","Clave repetida en literal de mapa.");entradas.put(v.dato,w.dato);}
                else if(forma.equals("lista")||!valores.contains(v.dato))valores.add(v.dato);
            }
            if(tp==null)tp=mapa?t("mapa",kt,vt):t(forma,kt);validarTipo(tp,n.token);return new Valor(tp,conocidos?(mapa?entradas:valores):NO_VALOR);
        }
        Valor indice(SintaxisSemantica.Nodo n,Valor base,Valor ix,boolean escritura){
            SintaxisSemantica.Tipo tp=base.tipo;if(tp.equals(ERROR))return new Valor(ERROR);
            if(tp.nombre.equals("mapa")){exigirTipo(n.token,tp.args.get(0),ix.tipo,"Clave de mapa");Object v=NO_VALOR;if(base.dato instanceof Map&&ix.conocido()){Map<?,?> m=(Map<?,?>)base.dato;if(!m.containsKey(ix.dato)&&!escritura)error(n.token,"CLAVE_AUSENTE","La clave no existe en el mapa literal conocido.");else if(m.containsKey(ix.dato))v=m.get(ix.dato);}return new Valor(tp.args.get(1),v);}
            if(!(tp.equals(CADENA)||tp.nombre.equals("lista")||tp.nombre.equals("arreglo"))){error(n.token,"INDICE","El tipo "+tp+" no permite acceso por indice.");return new Valor(ERROR);}
            exigirTipo(n.token,ENTERO,ix.tipo,"Indice");Object v=NO_VALOR;
            if(ix.dato instanceof BigInteger){BigInteger z=(BigInteger)ix.dato;int tam=base.dato instanceof List?((List<?>)base.dato).size():base.dato instanceof String?((String)base.dato).codePointCount(0,((String)base.dato).length()):-1;
                if(z.signum()<0||tam>=0&&z.compareTo(BigInteger.valueOf(tam))>=0)error(n.token,"INDICE_RANGO","Indice fuera de rango.");
                else if(tam>=0){int k=z.intValue();if(base.dato instanceof List)v=((List<?>)base.dato).get(k);else{String s=(String)base.dato;v=new String(Character.toChars(s.codePointAt(s.offsetByCodePoints(0,k))));}}
            }return new Valor(tp.equals(CADENA)?SIMBOLO:tp.args.get(0),v);
        }
        Valor propiedad(SintaxisSemantica.Nodo n,Valor base){
            if(base.tipo.equals(ERROR))return new Valor(ERROR);
            if(base.tipo.nombre.equals("resultado")){
                if(n.nombre.equals("aceptada"))return new Valor(LOGICO);
                if(n.nombre.equals("recorrido")){if(base.dato instanceof ResultadoInfo)return new Valor(((ResultadoInfo)base.dato).recorrido);aviso(n.token,"El tipo de recorrido depende del AFD o AFND evaluado; su elemento queda pendiente hasta ejecucion.");return new Valor(t("lista",DESCONOCIDO));}
            }
            if(base.tipo.nombre.equals("afd")||base.tipo.nombre.equals("afnd")){
                if(base.dato instanceof ModeloInfo){ModeloInfo m=(ModeloInfo)base.dato;if(!m.estados.contains(n.nombre))error(n.token,"ESTADO","El estado "+n.nombre+" no pertenece a "+m.nombre+".");return new Valor(ESTADO,new EstadoInfo(m.nombre,n.nombre));}
                aviso(n.token,"No se puede comprobar la pertenencia de "+n.nombre+" a un automata cuyo contenido se obtiene en ejecucion.");return new Valor(ESTADO);
            }
            error(n.token,"PROPIEDAD","Propiedad "+n.nombre+" inexistente para "+base.tipo+".");return new Valor(ERROR);
        }
        Valor llamada(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c,SintaxisSemantica.Tipo esperado){
            SintaxisSemantica.Nodo callee=n.hijos.get(0);
            if(callee.clase.equals("propiedad"))return metodo(n,callee,a,f,c);
            if(!callee.clase.equals("id")){expr(callee,a,f,c,null);for(int j=1;j<n.hijos.size();j++)expr(n.hijos.get(j),a,f,c,null);error(n.token,"LLAMADA","Solo se pueden llamar funciones o metodos.");return new Valor(ERROR);}
            String nombre=callee.nombre;
            if(nombre.equals("pila")||nombre.equals("cola")){
                for(int j=1;j<n.hijos.size();j++)expr(n.hijos.get(j),a,f,c,null);
                if(n.hijos.size()!=1)error(n.token,"ARGUMENTOS",nombre+"() no recibe argumentos.");
                if(esperado==null||!esperado.nombre.equals(nombre)){error(n.token,"CONSTRUCTOR","El constructor vacio "+nombre+"() necesita un tipo contextual "+nombre+"<T>.");return new Valor(ERROR);}return new Valor(esperado,new ArrayList<>());
            }
            Funcion fn=funciones.get(nombre);
            if(fn!=null){res.tiposExpresion.put(n.hijos.get(0),"función → "+fn.retorno);if(fn.simbolo!=null)res.referencias.add(new Referencia(n.hijos.get(0).token,fn.simbolo,a.nombre,"Llamada"));res.tablaUso.add(new Simbolo(nombre,fn.retorno.toString(),fn.nodo!=null?"FUNCION_USUARIO":"NATIVA","global",n.token.beginLine,fn.tipos.toString()));}
            if(fn==null){for(int j=1;j<n.hijos.size();j++)expr(n.hijos.get(j),a,f,c,null);error(n.token,"FUNCION","Funcion no definida: "+nombre);return new Valor(ERROR);}
            if(a.buscar(nombre)!=null)error(n.token,"LLAMADA","El identificador "+nombre+" designa una variable, no una funcion.");
            List<Valor> vs=new ArrayList<>();for(int j=1;j<n.hijos.size();j++){
                SintaxisSemantica.Tipo contexto=j-1<fn.tipos.size()&&(fn.nodo!=null||tipoConcreto(fn.tipos.get(j-1)))?fn.tipos.get(j-1):null;
                if(Arrays.asList("union","interseccion","diferencia").contains(nombre)) {
                    if(esperado!=null&&(esperado.equals(ALFABETO)||esperado.nombre.equals("conjunto")))contexto=esperado;
                    else if(!vs.isEmpty()&&(vs.get(0).tipo.equals(ALFABETO)||vs.get(0).tipo.nombre.equals("conjunto")))contexto=vs.get(0).tipo;
                }
                vs.add(expr(n.hijos.get(j),a,f,c,contexto));
            }
            if(vs.size()!=fn.tipos.size()){error(n.token,"ARGUMENTOS",nombre+" espera "+fn.tipos.size()+" argumentos y recibio "+vs.size()+".");return new Valor(fn.retorno);}
            if(fn.nodo!=null){for(int j=0;j<vs.size();j++)exigirTipo(n.hijos.get(j+1).token,fn.tipos.get(j),vs.get(j).tipo,"Argumento "+(j+1)+" de "+nombre);if(c.funcion!=null&&!c.soloTipos&&f.vivo)c.funcion.llamadas.add(fn);else if(f.vivo&&!c.soloTipos)llamadasGlobales.add(new LlamadaGlobal(fn,n,f));if(!c.soloTipos)for(Id id:new ArrayList<>(f.valores.keySet()))if(id.global&&!id.fijo)f.valores.put(id,new Valor(id.t));return new Valor(fn.retorno);}
            switch(nombre){
            case "mostrar":if(vs.get(0).tipo.equals(VACIO))error(n.token,"VACIO","mostrar necesita un valor.");break;
            case "longitud":if(!(vs.get(0).tipo.equals(CADENA)||coleccion(vs.get(0).tipo)||vs.get(0).tipo.equals(ERROR)))error(n.token,"TIPO","longitud exige cadena o coleccion.");if(vs.get(0).dato instanceof String)return new Valor(ENTERO,BigInteger.valueOf(((String)vs.get(0).dato).codePointCount(0,((String)vs.get(0).dato).length())));if(vs.get(0).dato instanceof Collection)return new Valor(ENTERO,BigInteger.valueOf(((Collection<?>)vs.get(0).dato).size()));if(vs.get(0).dato instanceof Map)return new Valor(ENTERO,BigInteger.valueOf(((Map<?,?>)vs.get(0).dato).size()));break;
            case "aEntero":case "aReal":case "aCadena":return convertir(n,nombre,vs.get(0));
            case "evaluar":case "dibujar":permitir(n,vs.get(0),"afd","afnd");if(nombre.equals("evaluar")){exigirTipo(n.token,CADENA,vs.get(1).tipo,"Entrada de evaluar");return new Valor(t("resultado"),new ResultadoInfo(t("lista",vs.get(0).tipo.nombre.equals("afnd")?t("conjunto",ESTADO):ESTADO)));}break;
            case "generar":permitir(n,vs.get(0),"er","gramatica");exigirTipo(n.token,ENTERO,vs.get(1).tipo,"Limite de generar");if(vs.get(1).dato instanceof BigInteger&&((BigInteger)vs.get(1).dato).signum()<0)error(n.token,"LIMITE","generar exige un limite no negativo.");break;
            case "union":case "interseccion":case "diferencia":{
                permitir(n,vs.get(0),"alfabeto","conjunto");permitir(n,vs.get(1),"alfabeto","conjunto");exigirTipo(n.token,vs.get(0).tipo,vs.get(1).tipo,nombre);
                Object v=NO_VALOR;if(vs.get(0).dato instanceof List&&vs.get(1).dato instanceof List){LinkedHashSet<Object> conjunto=new LinkedHashSet<>((List<?>)vs.get(0).dato);if(nombre.equals("union"))conjunto.addAll((List<?>)vs.get(1).dato);else if(nombre.equals("interseccion"))conjunto.retainAll((List<?>)vs.get(1).dato);else conjunto.removeAll((List<?>)vs.get(1).dato);v=new ArrayList<>(conjunto);}return new Valor(vs.get(0).tipo,v);
            }
            default:
                for(int j=0;j<vs.size();j++)exigirTipo(n.hijos.get(j+1).token,fn.tipos.get(j),vs.get(j).tipo,"Argumento "+(j+1)+" de "+nombre);
                if(nombre.equals("crearAFD")||nombre.equals("crearAFND"))return construirAutomata(n,vs,nombre.equals("crearAFND"));
                if(nombre.equals("leerEstado")&&vs.get(1).dato instanceof List&&((List<?>)vs.get(1).dato).isEmpty())error(n.token,"ESTADOS_VACIOS","leerEstado no puede seleccionar un estado de un conjunto vacio.");
            }
            return new Valor(fn.retorno);
        }
        Valor construirAutomata(SintaxisSemantica.Nodo n,List<Valor> vs,boolean noDeterminista){
            Valor alpha=vs.get(0),qs=vs.get(1),inicio=vs.get(2),finales=vs.get(3),trans=vs.get(4);
            if(qs.dato instanceof List&&((List<?>)qs.dato).isEmpty())error(n.token,"AUTOMATA","crearAFD/crearAFND necesita estados no vacios.");
            if(!(alpha.dato instanceof List&&qs.dato instanceof List&&inicio.conocido()&&finales.dato instanceof List&&trans.dato instanceof Map)){
                aviso(n.token,"El automata construido usa datos dinamicos: se verificaron tipos; pertenencia y transiciones requieren validacion en ejecucion.");return new Valor(t(noDeterminista?"afnd":"afd"));
            }
            Set<Object> estados=new LinkedHashSet<>((List<?>)qs.dato);Set<String> sigma=new LinkedHashSet<>();for(Object s:(List<?>)alpha.dato)sigma.add(String.valueOf(s));
            if(!estados.contains(inicio.dato))error(n.token,"PERTENENCIA","El estado inicial del constructor no pertenece a Q.");
            for(Object x:(List<?>)finales.dato)if(!estados.contains(x))error(n.token,"PERTENENCIA","Un estado final del constructor no pertenece a Q.");
            Map<?,?> matriz=(Map<?,?>)trans.dato;
            for(Object q:matriz.keySet()){
                if(!estados.contains(q))error(n.token,"PERTENENCIA","Un origen del mapa de transiciones no pertenece a Q.");
                Object fila=matriz.get(q);if(!(fila instanceof Map))continue;
                for(Map.Entry<?,?> e:((Map<?,?>)fila).entrySet()){
                    String s=String.valueOf(e.getKey());if(!(noDeterminista&&s.isEmpty())&&!sigma.contains(s))error(n.token,"PERTENENCIA","La clave de una transicion no pertenece al alfabeto.");
                    if(noDeterminista&&s.codePointCount(0,s.length())>1)error(n.token,"TRANSICION","Una clave AFND debe ser un simbolo o cadena vacia para epsilon.");
                    if(noDeterminista){if(e.getValue() instanceof List)for(Object d:(List<?>)e.getValue())if(!estados.contains(d))error(n.token,"PERTENENCIA","Un destino AFND no pertenece a Q.");}
                    else if(!estados.contains(e.getValue()))error(n.token,"PERTENENCIA","Un destino AFD no pertenece a Q.");
                }
            }
            if(!noDeterminista)for(Object q:estados)for(String simbolo:sigma){Object fila=matriz.get(q);if(!(fila instanceof Map)||!((Map<?,?>)fila).containsKey(simbolo))error(n.token,"AFD_INCOMPLETO","El mapa del constructor no tiene todas las transiciones estado/simbolo.");}
            ModeloInfo info=new ModeloInfo(noDeterminista?"afnd":"afd","construido@"+n.token.beginLine+":"+n.token.beginColumn);for(Object q:estados)if(q instanceof EstadoInfo)info.estados.add(((EstadoInfo)q).nombre);return new Valor(t(noDeterminista?"afnd":"afd"),info);
        }
        boolean tipoConcreto(SintaxisSemantica.Tipo tp){return basico(tp)||coleccion(tp)||Arrays.asList("estado","afd","afnd","er","gramatica","resultado").contains(tp.nombre);}
        void permitir(SintaxisSemantica.Nodo n,Valor v,String... nombres){if(!Arrays.asList(nombres).contains(v.tipo.nombre)&&!v.tipo.equals(ERROR))error(n.token,"TIPO","Se esperaba "+String.join(" o ",nombres)+" y se obtuvo "+v.tipo+".");}
        Valor convertir(SintaxisSemantica.Nodo n,String nombre,Valor v){
            SintaxisSemantica.Tipo destino=nombre.equals("aEntero")?ENTERO:nombre.equals("aReal")?REAL:CADENA;
            if(nombre.equals("aCadena")){if(!basico(v.tipo)&&!v.tipo.equals(ESTADO)&&!v.tipo.equals(ERROR))error(n.token,"CONVERSION","aCadena exige un tipo basico o estado.");Object dato=NO_VALOR;if(v.conocido()&&!(v.dato instanceof EstadoInfo)){dato=v.dato instanceof Boolean?((Boolean)v.dato?"verdadero":"falso"):String.valueOf(v.dato);}rango(n.token,CADENA,dato);return new Valor(CADENA,dato);}
            permitir(n,v,"entero","real","cadena");Object dato=NO_VALOR;
            if(v.conocido())try{
                if(v.dato instanceof String&&!((String)v.dato).matches("[+-]?[0-9]+(\\.[0-9]+)?"))throw new NumberFormatException();
                if(destino.equals(ENTERO)){if(v.dato instanceof String&&!((String)v.dato).matches("[+-]?[0-9]+"))throw new NumberFormatException();BigDecimal dec=new BigDecimal(v.dato.toString());dato=dec.toBigInteger();}
                else dato=Double.parseDouble(v.dato.toString());
                rango(n.token,destino,dato);
            }catch(NumberFormatException ex){error(n.token,"CONVERSION","El valor constante no tiene un formato valido para "+nombre+".");}
            return new Valor(destino,dato);
        }
        Valor metodo(SintaxisSemantica.Nodo n,SintaxisSemantica.Nodo callee,Ambito a,Flujo f,Contexto c){
            Valor base=expr(callee.hijos.get(0),a,f,c,null);String nombre=callee.nombre;SintaxisSemantica.Tipo tp=base.tipo;Id root=raiz(callee.hijos.get(0),a);
            SintaxisSemantica.Tipo elem=tp.equals(ALFABETO)?SIMBOLO:tp.args.isEmpty()?ERROR:tp.args.get(0);List<SintaxisSemantica.Tipo> ps=new ArrayList<>();SintaxisSemantica.Tipo retorno=VACIO;boolean existe=true,modifica=false,extrae=false,indiceLista=false;
            switch(tp.nombre){
            case "lista":if(nombre.equals("agregar")){ps.add(elem);modifica=true;}else if(nombre.equals("eliminarEn")){ps.add(ENTERO);modifica=true;indiceLista=true;}else existe=false;break;
            case "conjunto":if(nombre.equals("agregar")||nombre.equals("eliminar")){ps.add(elem);modifica=true;}else if(nombre.equals("contiene")){ps.add(elem);retorno=LOGICO;}else existe=false;break;
            case "alfabeto":if(nombre.equals("contiene")){ps.add(SIMBOLO);retorno=LOGICO;}else existe=false;break;
            case "mapa":if(nombre.equals("contieneClave")){ps.add(elem);retorno=LOGICO;}else if(nombre.equals("eliminar")){ps.add(elem);modifica=true;}else existe=false;break;
            case "pila":if(nombre.equals("apilar")){ps.add(elem);modifica=true;}else if(nombre.equals("desapilar")){retorno=elem;modifica=true;extrae=true;}else if(nombre.equals("cima")){retorno=elem;extrae=true;}else if(nombre.equals("estaVacia"))retorno=LOGICO;else existe=false;break;
            case "cola":if(nombre.equals("encolar")){ps.add(elem);modifica=true;}else if(nombre.equals("desencolar")){retorno=elem;modifica=true;extrae=true;}else if(nombre.equals("frente")){retorno=elem;extrae=true;}else if(nombre.equals("estaVacia"))retorno=LOGICO;else existe=false;break;
            default:existe=false;
            }
            List<Valor> vs=new ArrayList<>();for(int j=1;j<n.hijos.size();j++)vs.add(expr(n.hijos.get(j),a,f,c,j-1<ps.size()?ps.get(j-1):null));
            if(!existe){if(!tp.equals(ERROR))error(callee.token,"METODO","El metodo "+nombre+" no existe para "+tp+".");return new Valor(ERROR);}
            if(vs.size()!=ps.size())error(n.token,"ARGUMENTOS",nombre+" espera "+ps.size()+" argumentos.");else for(int j=0;j<ps.size();j++)exigirTipo(n.hijos.get(j+1).token,ps.get(j),vs.get(j).tipo,"Argumento de "+nombre);
            if(modifica&&root!=null){if(root.fijo)error(n.token,"CONSTANTE","No se puede modificar el contenido de "+root.nombre+".");if(c.recorridos.contains(root))error(n.token,"RECORRIDO","No se modifica la estructura de "+root.nombre+" durante para cada.");}
            if(extrae&&base.dato instanceof List&&((List<?>)base.dato).isEmpty())error(n.token,"COLECCION_VACIA","No se puede consultar o extraer de una "+tp.nombre+" vacia.");
            if(indiceLista&&vs.size()==1)indice(n,base,vs.get(0),false);
            // Actualiza solo el contenido estaticamente conocido de una variable directa.
            Object dato=NO_VALOR;
            if(base.dato instanceof List && vs.size()==ps.size()){
                List<Object> lista=new ArrayList<>((List<?>)base.dato);boolean contenidoConocido=true;for(Valor arg:vs)contenidoConocido &= arg.conocido();
                if(extrae&&!lista.isEmpty()){int idx=tp.nombre.equals("pila")?lista.size()-1:0;dato=lista.get(idx);if(modifica)lista.remove(idx);}
                if(nombre.equals("estaVacia"))dato=lista.isEmpty();
                if((nombre.equals("agregar")||nombre.equals("apilar")||nombre.equals("encolar"))&&vs.size()==1&&vs.get(0).conocido()){if(!tp.nombre.equals("conjunto")||!lista.contains(vs.get(0).dato))lista.add(vs.get(0).dato);}
                else if(nombre.equals("eliminar")&&vs.size()==1&&vs.get(0).conocido())lista.remove(vs.get(0).dato);
                else if(nombre.equals("eliminarEn")&&vs.size()==1&&vs.get(0).dato instanceof BigInteger){BigInteger ix=(BigInteger)vs.get(0).dato;if(ix.signum()>=0&&ix.compareTo(BigInteger.valueOf(lista.size()))<0)lista.remove(ix.intValue());}
                if(modifica&&root!=null&&callee.hijos.get(0).clase.equals("id"))f.valores.put(root,new Valor(tp,contenidoConocido?lista:NO_VALOR));else if(modifica&&root!=null)f.valores.put(root,new Valor(root.t));
            }else if(modifica&&root!=null)f.valores.put(root,new Valor(root.t));
            return new Valor(retorno,dato);
        }
        Set<String> unicos(List<Token> ts,boolean literal,String campo){Set<String> s=new LinkedHashSet<>();for(Token tok:ts){String v=literal?decodificar(tok.image):tok.image;if(!s.add(v))error(tok,"MODELO_DUPLICADO","Elemento repetido en "+campo+": "+v);}return s;}
        void pertenece(Token tok,Set<String> conjunto,String campo,boolean literal){String v=literal?decodificar(tok.image):tok.image;if(!conjunto.contains(v))error(tok,"PERTENENCIA",v+" no esta declarado en "+campo+".");}
        ModeloInfo comprobarModelo(SintaxisSemantica.Nodo n,Ambito a,Flujo f,Contexto c){
            SintaxisSemantica.Modelo m=n.modelo;ModeloInfo info=new ModeloInfo(n.tipo.nombre,n.nombre);
            if(n.tipo.nombre.equals("gramatica")){
                Set<String> term=unicos(m.terminales,true,"terminales"),nt=unicos(m.estados,false,"no_terminales");if(nt.isEmpty())error(n.token,"GRAMATICA","Se necesita al menos un no terminal.");pertenece(m.inicial,nt,"no_terminales",false);
                for(Token q:m.estados)res.tablaId.add(new Simbolo(q.image,"no_terminal","SIMBOLO_GRAMATICA",a.nombre+"/"+n.nombre,q.beginLine,"-"));
                Set<String> izquierdas=new HashSet<>(),reglas=new HashSet<>();
                Map<String,List<List<Token>>> alternativas=new LinkedHashMap<>();
                for(SintaxisSemantica.Produccion prod:m.producciones){pertenece(prod.izquierda,nt,"no_terminales",false);izquierdas.add(prod.izquierda.image);alternativas.computeIfAbsent(prod.izquierda.image,k->new ArrayList<>()).addAll(prod.alternativas);
                    for(List<Token> alt:prod.alternativas){StringBuilder clave=new StringBuilder(prod.izquierda.image+"->");for(Token tok:alt){clave.append(tok.image).append(' ');if(tok.kind==KleiaConstants.ID)pertenece(tok,nt,"no_terminales",false);else if(tok.kind==KleiaConstants.LIT_SIMBOLO)pertenece(tok,term,"terminales",true);}if(!reglas.add(clave.toString()))aviso(prod.izquierda,"Produccion duplicada.");}}
                for(String x:nt)if(!izquierdas.contains(x))aviso(n.token,"El no terminal "+x+" no tiene producciones.");
                Set<String> productivos=new HashSet<>();boolean cambio;do{cambio=false;for(Map.Entry<String,List<List<Token>>> e:alternativas.entrySet())for(List<Token> alt:e.getValue()){boolean ok=true;for(Token tok:alt)if(tok.kind==KleiaConstants.ID&&!productivos.contains(tok.image))ok=false;if(ok&&productivos.add(e.getKey()))cambio=true;}}while(cambio);
                if(!productivos.contains(m.inicial.image))aviso(n.token,"El simbolo inicial no puede derivar una cadena terminal; el lenguaje generado es vacio.");
                Set<String> alcanzables=new HashSet<>();alcanzables.add(m.inicial.image);do{cambio=false;for(String x:new ArrayList<>(alcanzables))for(List<Token> alt:alternativas.getOrDefault(x,Collections.emptyList()))for(Token tok:alt)if(tok.kind==KleiaConstants.ID&&alcanzables.add(tok.image))cambio=true;}while(cambio);
                for(String x:nt)if(!alcanzables.contains(x))aviso(n.token,"No terminal inalcanzable: "+x);
                boolean derecha=true,izquierda=true;for(SintaxisSemantica.Produccion p:m.producciones)for(List<Token> alt:p.alternativas){int pos=-1,count=0;for(int j=0;j<alt.size();j++)if(alt.get(j).kind==KleiaConstants.ID){count++;pos=j;}if(count>1){derecha=false;izquierda=false;}else if(count==1){if(pos!=alt.size()-1)derecha=false;if(pos!=0)izquierda=false;}}
                 String clasificacion=derecha||izquierda?"regular por su forma lineal consistente.":"libre de contexto; no tiene forma regular lineal consistente.";
                 res.clasificacionesGramatica.put(n.nombre,clasificacion);aviso(n.token,"Gramatica "+n.nombre+": "+clasificacion);return info;
            }
            SintaxisSemantica.Nodo ref=new SintaxisSemantica.Nodo("id",m.alfabeto);ref.nombre=m.alfabeto.image;Valor alpha=expr(ref,a,f,c,ALFABETO);exigirTipo(m.alfabeto,ALFABETO,alpha.tipo,"Alfabeto del modelo");
            Set<String> sigma=null;if(alpha.dato instanceof List){sigma=new LinkedHashSet<>();for(Object x:(List<?>)alpha.dato)sigma.add(String.valueOf(x));}
            if(n.tipo.nombre.equals("er")){if(sigma!=null)for(Token tok:m.patron)if(tok.kind==KleiaConstants.LIT_SIMBOLO)pertenece(tok,sigma,"alfabeto del patron",true);else{}if(sigma==null)aviso(n.token,"La pertenencia de simbolos del patron depende del alfabeto obtenido en ejecucion.");return info;}
            Set<String> estados=unicos(m.estados,false,"estados"),finales=unicos(m.finales,false,"finales");info.estados.addAll(estados);for(Token q:m.estados)res.tablaId.add(new Simbolo(q.image,"estado","ESTADO_MODELO",a.nombre+"/"+n.nombre,q.beginLine,"-"));if(estados.isEmpty())error(n.token,"AUTOMATA","El conjunto de estados no puede estar vacio.");pertenece(m.inicial,estados,"estados",false);for(Token tok:m.finales)pertenece(tok,estados,"estados",false);
            Set<String> pares=new HashSet<>();Map<String,Set<String>> grafo=new HashMap<>();
            for(SintaxisSemantica.Transicion tr:m.transiciones){pertenece(tr.origen,estados,"estados",false);String simbolo=tr.simbolo.kind==KleiaConstants.EPSILON?"<epsilon>":decodificar(tr.simbolo.image);if(sigma!=null&&tr.simbolo.kind!=KleiaConstants.EPSILON)pertenece(tr.simbolo,sigma,"alfabeto",true);
                String par=tr.origen.image+"\u0000"+simbolo;if(!pares.add(par)){if(n.tipo.nombre.equals("afd"))error(tr.origen,"DETERMINISMO","Se repite una transicion para el mismo estado y simbolo.");else aviso(tr.origen,"Transicion AFND repetida; sus destinos se interpretan como union.");}
                unicos(tr.destinos,false,"destinos");for(Token d:tr.destinos){pertenece(d,estados,"estados",false);grafo.computeIfAbsent(tr.origen.image,k->new HashSet<>()).add(d.image);}
            }
            if(n.tipo.nombre.equals("afd")&&sigma!=null)for(String q:estados)for(String simbolo:sigma)if(!pares.contains(q+"\u0000"+simbolo))error(n.token,"AFD_INCOMPLETO","Falta transicion desde "+q+" con '"+simbolo+"'.");
            if(sigma==null)aviso(n.token,"El alfabeto es dinamico: pertenencia de simbolos y completitud quedan pendientes para ejecucion.");
            Set<String> alcanzables=new HashSet<>();alcanzables.add(m.inicial.image);boolean cambio;do{cambio=false;for(String q:new ArrayList<>(alcanzables))if(alcanzables.addAll(grafo.getOrDefault(q,Collections.emptySet())))cambio=true;}while(cambio);
            for(String q:estados)if(!alcanzables.contains(q))aviso(n.token,"Estado inalcanzable en "+n.nombre+": "+q);if(Collections.disjoint(alcanzables,finales))aviso(n.token,"Ningun estado final es alcanzable en "+n.nombre+".");return info;
        }
    }
    static String decodificar(String literal){String s=literal.substring(1,literal.length()-1);StringBuilder b=new StringBuilder();for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c=='\\'){c=s.charAt(++i);b.append(c=='n'?'\n':c=='t'?'\t':c);}else b.append(c);}return b.toString();}
    public static ResultadoSemantico analizar(List<Token> tokens){
        Comprobador c=new Comprobador();if(tokens==null||tokens.isEmpty()){c.res.correcto=false;c.res.errores.add("No hay un programa para comprobar.");return c.res;}
        try{c.ejecutar(new SintaxisSemantica(tokens).programa());}
        catch(IllegalStateException|IndexOutOfBoundsException ex){c.res.correcto=false;c.res.errores.add("SEMANTICO_INTERNO: no se pudo construir el arbol. Ejecuta primero el analisis lexico y sintactico. "+ex.getMessage());}
        ordenarTablas(c.res);
        return c.res;
    }
    static ResultadoSemantico analizar(SintaxisSemantica.Nodo raiz){
        Comprobador c=new Comprobador();c.ejecutar(raiz);ordenarTablas(c.res);return c.res;
    }
    /** Tablas ordenadas por linea y nombre para presentacion consistente. */
    static ResultadoSemantico catalogoFijo(){var r=new Comprobador().res;ordenarTablas(r);return r;}
    static void ordenarTablas(ResultadoSemantico r){
        java.util.Collections.sort(r.tablaFija,(a,b)->a.nombre.compareToIgnoreCase(b.nombre));
        java.util.Collections.sort(r.tablaId,(a,b)->a.linea!=b.linea?a.linea-b.linea:a.nombre.compareToIgnoreCase(b.nombre));
        java.util.Collections.sort(r.tablaFunc,(a,b)->a.nombre.compareToIgnoreCase(b.nombre));
        java.util.Collections.sort(r.tablaFuncUsuario,(a,b)->a.linea!=b.linea?a.linea-b.linea:a.nombre.compareToIgnoreCase(b.nombre));
        java.util.Collections.sort(r.tablaModelo,(a,b)->a.linea!=b.linea?a.linea-b.linea:a.nombre.compareToIgnoreCase(b.nombre));
        java.util.Collections.sort(r.tablaUso,(a,b)->a.linea!=b.linea?a.linea-b.linea:a.nombre.compareToIgnoreCase(b.nombre));
    }
}
