import java.nio.charset.Charset;
import java.util.*;

/** Baja modelos declarativos a funciones TAC ordinarias y tablas DS. */
final class Reconocimiento8086 {
    static final int MAX_CADENA_GLC=24, MAX_NT=32, MAX_REGLAS=128, MAX_TRABAJO=30000;
    private static final int LADO=MAX_CADENA_GLC+1;
    private static final Charset DOS=Charset.forName("IBM437");
    private final CodigoIntermedio.Generador g;
    private final boolean ejercicio;
    private final Map<SintaxisSemantica.Modelo,ModelosFormales.Modelo> resueltos=new IdentityHashMap<>();
    private final Map<String,String> limites=new LinkedHashMap<>();
    private final Set<SintaxisSemantica.Nodo> alfabetos=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<String> estaticos=new HashSet<>();
    private final Map<String,Modelo> modelos=new LinkedHashMap<>(), conversiones=new HashMap<>();
    private final List<Rutina> rutinas=new ArrayList<>();

    private static final class Modelo {
        final String nombre;
        final ModelosFormales.Automata automata;
        final SintaxisSemantica.Modelo gramatica;
        final Rutina rutina;
        Modelo(String nombre,ModelosFormales.Automata a,SintaxisSemantica.Modelo gr,Rutina r){this.nombre=nombre;automata=a;gramatica=gr;rutina=r;}
    }

    Reconocimiento8086(CodigoIntermedio.Generador g,Analizador.Informe i){
        this.g=g;
        for(var m:ModelosFormales.cargar(i,limites))resueltos.put(m.datos,m);
        Set<String> usados=new HashSet<>();
        for(var m:resueltos.values())if(m.datos.alfabeto!=null)usados.add(m.datos.alfabeto.image);
        for(var n:i.arbol.hijos)if(n.clase.equals("declaracion")&&n.constante&&n.tipo.nombre.equals("alfabeto")&&usados.contains(n.nombre)
            &&n.hijos.size()==1&&n.hijos.get(0).clase.equals("conjunto_literal")&&n.hijos.get(0).hijos.stream().allMatch(t->t.clase.equals("literal")))alfabetos.add(n);
        ejercicio=i.arbol.hijos.stream().allMatch(n->n.clase.equals("modelo")||alfabetos.contains(n));
    }

    boolean alfabeto(SintaxisSemantica.Nodo n){
        if(!alfabetos.contains(n))return false;
        estaticos.add(g.declarar(n.nombre));
        g.emit("FORMAL_STATIC",n.nombre,"Alfabeto de compilación","",n);
        return true;
    }

    boolean modelo(SintaxisSemantica.Nodo n){
        var m=resueltos.get(n.modelo);
        if(m==null||m.datos.alfabeto!=null&&!estaticos.contains(g.id(m.datos.alfabeto.image))){
            error(n,limites.getOrDefault(n.nombre,n.nombre+": se requiere un modelo global y un alfabeto literal constante para 8086."));
            return false; // Se conserva también el IR general que describe la declaración.
        }
        String clave=g.declarar(n.nombre);estaticos.add(clave);
        modelos.put(clave,crear(n,m.nombre,m.automata,m.automata==null?m.datos:null));
        return true;
    }

    private Modelo crear(SintaxisSemantica.Nodo n,String nombre,ModelosFormales.Automata a,SintaxisSemantica.Modelo gr){
        Rutina r=null;
        try{
            if(rutinas.size()>=12)throw new IllegalArgumentException("máximo de 12 reconocedores por programa");
            r=new Rutina(n,nombre,"@reconocer_"+rutinas.size());
            if(gr==null)r.dfa(a.determinista?a:a.determinizar());else r.glc(gr);
            rutinas.add(r);
            g.emit("FORMAL_STATIC",nombre,(gr!=null?"Carta de intervalos":a.determinista?"Tabla AFD":"Subconjuntos con clausura épsilon")+" → "+r.fn,"",n);
        }catch(IllegalArgumentException ex){r=null;error(n,nombre+": "+ex.getMessage());}
        return new Modelo(nombre,a,gr,r);
    }

    void usoNoEscalar(SintaxisSemantica.Nodo n){
        if(estaticos.contains(g.id(n.nombre)))error(n,"uso dinámico de «"+n.nombre+"» no disponible; utiliza reconocimiento o conversiones declarativas directas");
    }

    String expresion(SintaxisSemantica.Nodo n){
        var h=n.hijos;
        if(n.clase.equals("id")){usoNoEscalar(n);return null;}
        if(n.clase.equals("propiedad")&&n.nombre.equals("aceptada"))return evaluarDirecto(h.get(0));
        if(!n.clase.equals("call")||!h.get(0).clase.equals("id"))return null;
        String f=h.get(0).nombre;
        if(f.equals("explicar")&&h.size()==2){String v=evaluarDirecto(h.get(1));if(v!=null)return llamada("@decision",v,n);}
        if(Set.of("coincideCon","reconocerGramatica").contains(f)&&h.size()==3){
            Modelo m=referencia(h.get(1));if(m!=null)return reconocer(m,g.expr(h.get(2)),n);
        }
        return null;
    }

    private String evaluarDirecto(SintaxisSemantica.Nodo n){
        if(n.clase.equals("call")&&n.hijos.size()==3&&n.hijos.get(0).clase.equals("id")&&n.hijos.get(0).nombre.equals("evaluar")){
            Modelo m=referencia(n.hijos.get(1));if(m!=null)return reconocer(m,g.expr(n.hijos.get(2)),n);
        }
        return null;
    }

    private Modelo referencia(SintaxisSemantica.Nodo n){
        if(n.clase.equals("id"))return modelos.get(g.id(n.nombre));
        if(!n.clase.equals("call")||n.hijos.size()!=2||!n.hijos.get(0).clase.equals("id"))return null;
        String f=n.hijos.get(0).nombre;if(!Set.of("aAFD","aAFND","minimizar").contains(f))return null;
        Modelo origen=referencia(n.hijos.get(1));if(origen==null||origen.automata==null||origen.rutina==null)return null;
        // Thompson ya es AFND. Las otras conversiones se materializan una sola vez.
        if(f.equals("aAFND"))return origen;
        return conversiones.computeIfAbsent(f+":"+origen.rutina.fn,k->{
            String nombre=f+"("+origen.nombre+")";
            try{return crear(n,nombre,f.equals("minimizar")?origen.automata.minimizar():origen.automata.determinizar(),null);}
            catch(IllegalArgumentException ex){error(n,nombre+": "+ex.getMessage());return origen;}
        });
    }

    private String llamada(String f,String v,SintaxisSemantica.Nodo n){g.emit("PARAM",v,"","",n);return g.calc("CALL",f,"1",n);}
    private String reconocer(Modelo m,String v,SintaxisSemantica.Nodo n){return m.rutina==null?"falso":llamada(m.rutina.fn,v,n);}
    private void error(SintaxisSemantica.Nodo n,String texto){g.emit("FORMAL_ERROR",texto,"","",n);}

    void ejercicio(SintaxisSemantica.Nodo n){
        if(!ejercicio)return;
        for(Modelo m:modelos.values()){
            String entrada=llamada("leer","\"Cadena para "+m.nombre+":\"",n);
            llamada("@decision",reconocer(m,entrada,n),n);
        }
    }
    void rutinas(){for(Rutina r:rutinas)r.emitir();}

    private static int byteDOS(String s){
        if(s.isEmpty()||!DOS.newEncoder().canEncode(s)||s.getBytes(DOS).length!=1||s.charAt(0)==0)
            throw new IllegalArgumentException("símbolo no representable como byte CP437 no nulo: "+Analizador.visible(s));
        return s.getBytes(DOS)[0]&255;
    }

    private final class Rutina {
        final SintaxisSemantica.Nodo fuente;
        final String fn, nombre, entrada;
        final Map<String,int[]> tablas=new LinkedHashMap<>();
        int inicial, columnas, nt, reglas;
        String mapa,transicion,finales,producciones,carta;
        Rutina(SintaxisSemantica.Nodo n,String nom,String f){fuente=n;fn=f;nombre=nom;entrada=fn+"$cadena";}

        String tabla(String id,int[] datos){String t=fn+"$"+id;tablas.put(t,datos);return t;}
        void dfa(ModelosFormales.Automata a){
            var estados=new ArrayList<>(a.estados);var alfabeto=new ArrayList<>(a.alfabeto);
            columnas=Math.max(1,alfabeto.size());
            if(estados.size()>2048||estados.size()*columnas>8192)throw new IllegalArgumentException("tabla AFD: máximo de 2048 estados y 8192 celdas");
            var indices=new HashMap<String,Integer>();for(int k=0;k<estados.size();k++)indices.put(estados.get(k),k);
            int[] mapaBytes=new int[256], movimientos=new int[estados.size()*columnas], aceptacion=new int[estados.size()];
            Arrays.fill(mapaBytes,-1);Arrays.fill(movimientos,-1);
            for(int k=0;k<alfabeto.size();k++)mapaBytes[byteDOS(alfabeto.get(k))]=k;
            inicial=indices.get(a.inicial);
            for(int q=0;q<estados.size();q++){
                String estado=estados.get(q);aceptacion[q]=a.finales.contains(estado)?1:0;
                for(int s=0;s<alfabeto.size();s++)for(String d:a.destinos(estado,alfabeto.get(s)))movimientos[q*columnas+s]=indices.get(d);
            }
            mapa=tabla("alfabeto",mapaBytes);transicion=tabla("transiciones",movimientos);finales=tabla("finales",aceptacion);
        }

        void glc(SintaxisSemantica.Modelo gr){
            Map<String,Integer> ids=new LinkedHashMap<>();for(Token t:gr.estados)ids.put(t.image,ids.size());
            inicial=ids.get(gr.inicial.image);nt=ids.size();
            List<Integer> datos=new ArrayList<>();Map<Integer,Integer> auxiliares=new HashMap<>();
            for(Token terminal:gr.terminales)byteDOS(ModelosFormales.literal(terminal.image));
            for(var p:gr.producciones)for(var alternativa:p.alternativas){
                var alt=new ArrayList<Token>();for(Token t:alternativa)if(!t.image.equals("epsilon"))alt.add(t);
                int izq=ids.get(p.izquierda.image);
                if(alt.isEmpty())regla(datos,0,izq,0,0);
                else if(alt.size()==1){String t=alt.get(0).image;regla(datos,t.startsWith("'")?1:2,izq,t.startsWith("'")?byteDOS(ModelosFormales.literal(t)):ids.get(t),0);}
                else{
                    int[] rhs=new int[alt.size()];
                    for(int k=0;k<rhs.length;k++){
                        String t=alt.get(k).image;
                        if(t.startsWith("'")){
                            int b=byteDOS(ModelosFormales.literal(t));
                            rhs[k]=auxiliares.computeIfAbsent(b,x->{int a=nuevoNT();regla(datos,1,a,x,0);return a;});
                        }else rhs[k]=ids.get(t);
                    }
                    for(int k=0;k<rhs.length-2;k++){int sig=nuevoNT();regla(datos,3,izq,rhs[k],sig);izq=sig;}
                    regla(datos,3,izq,rhs[rhs.length-2],rhs[rhs.length-1]);
                }
            }
            if(nt>MAX_NT)throw new IllegalArgumentException("máximo de "+MAX_NT+" no terminales, incluidos auxiliares");
            producciones=tabla("producciones",datos.stream().mapToInt(Integer::intValue).toArray());carta=fn+"$carta";
        }
        int nuevoNT(){if(nt>=MAX_NT)throw new IllegalArgumentException("máximo de "+MAX_NT+" no terminales, incluidos auxiliares");return nt++;}
        void regla(List<Integer> t,int k,int a,int b,int c){if(++reglas>MAX_REGLAS)throw new IllegalArgumentException("máximo de "+MAX_REGLAS+" reglas tras binarizar");Collections.addAll(t,k,a,b,c);}

        void emitir(){
            for(var t:tablas.entrySet()){
                op("CONST",t.getKey(),"arreglo<entero>","");
                StringJoiner datos=new StringJoiner(",");for(int x:t.getValue())datos.add(num(x));op("DATA_WORDS",t.getKey(),datos.toString(),"");
            }
            if(carta!=null){op("DECLARE",carta,"arreglo<entero>","");op("ARRAY_INIT",carta,num(LADO*LADO*nt),"");}
            marca("fn_"+fn);op("FUNC_BEGIN",fn,"logico","");op("PARAM_DEF","0","cadena",entrada);
            if(carta==null)emitirDfa();else emitirGlc();
            op("FUNC_END",fn,"","");
        }
        void emitirDfa(){
            String q=g.tmp(),i=g.tmp(),bucle=g.label(),termina=g.label(),rechazo=g.label();
            poner(q,num(inicial));poner(i,"0");marca(bucle);
            String b=calc("STRING_BYTE",entrada,i);si(calc("!=",b,"0"),termina);
            String s=leer(mapa,b);si(calc(">=",s,"0"),rechazo);
            poner(q,leer(transicion,calc("+",calc("*",q,num(columnas)),s)));
            si(calc(">=",q,"0"),rechazo);inc(i,"1");salto(bucle);
            marca(termina);ret(calc("!=",leer(finales,q),"0"));marca(rechazo);ret("falso");
        }

        void emitirGlc(){
            op("PARAM",entrada,"","");String n=calc("CALL","longitud","1");
            op("FORMAL_GUARD",calc("<=",n,num(MAX_CADENA_GLC)),"","");op("ARRAY_CLEAR",carta,"","");
            String len=g.tmp(),i=g.tmp(),k=g.tmp(),r=g.tmp(),cambio=g.tmp(),trabajo=g.tmp();
            String lLen=g.label(),lI=g.label(),lRonda=g.label(),lRegla=g.label(),sigRegla=g.label(),sigI=g.label(),sigLen=g.label(),fin=g.label(),marca=g.label();
            poner(trabajo,num(MAX_TRABAJO));poner(len,"0");marca(lLen);si(calc("<=",len,n),fin);
            poner(i,"0");marca(lI);String j=calc("+",i,len);si(calc("<=",j,n),sigLen);
            marca(lRonda);poner(cambio,"0");poner(r,"0");marca(lRegla);si(calc("<",r,num(reglas*4)),sigI);consumir(trabajo);
            String tipo=leer(producciones,r), a=leer(producciones,calc("+",r,"1"));
            String objetivo=celda(i,j,a);si(calc("==",leer(carta,objetivo),"0"),sigRegla);
            String terminal=g.label(),unitaria=g.label(),binaria=g.label();
            si(calc("==",tipo,"0"),terminal);si(calc("==",len,"0"),sigRegla);salto(marca);
            marca(terminal);String b=leer(producciones,calc("+",r,"2"));
            si(calc("==",tipo,"1"),unitaria);si(calc("==",len,"1"),sigRegla);
            si(calc("==",calc("STRING_BYTE",entrada,i),b),sigRegla);salto(marca);
            marca(unitaria);si(calc("==",tipo,"2"),binaria);si(calc("!=",leer(carta,celda(i,j,b)),"0"),sigRegla);salto(marca);
            marca(binaria);String c=leer(producciones,calc("+",r,"3"));poner(k,i);
            String lK=g.label(),sigK=g.label();marca(lK);si(calc("<=",k,j),sigRegla);consumir(trabajo);
            si(calc("!=",leer(carta,celda(i,k,b)),"0"),sigK);si(calc("!=",leer(carta,celda(k,j,c)),"0"),sigK);salto(marca);
            marca(sigK);inc(k,"1");salto(lK);
            marca(marca);op("STORE_INDEX",calc("INDEX_ADDR",calc("REF",carta,""),objetivo),"1","");poner(cambio,"1");
            marca(sigRegla);inc(r,"4");salto(lRegla);
            marca(sigI);String avanza=g.label();si(calc("!=",cambio,"0"),avanza);salto(lRonda);
            marca(avanza);inc(i,"1");salto(lI);marca(sigLen);inc(len,"1");salto(lLen);
            marca(fin);ret(calc("!=",leer(carta,celda("0",n,num(inicial))),"0"));
        }
        void consumir(String v){poner(v,calc("-",v,"1"));op("FORMAL_GUARD",calc(">=",v,"0"),"","");}
        String celda(String i,String j,String s){return calc("+",calc("*",calc("+",calc("*",i,num(LADO)),j),num(nt)),s);}
        String leer(String t,String i){return calc("LOAD_INDEX",calc("REF",t,""),i);}
        void op(String o,String a,String b,String d){g.emit(o,a,b,d,fuente);}
        String calc(String o,String a,String b){return g.calc(o,a,b,fuente);}
        void poner(String d,String a){op("COPY",a,"",d);}
        void inc(String d,String x){poner(d,calc("+",d,x));}
        void si(String cond,String falso){op("IF_FALSE",cond,"",falso);}
        void marca(String e){g.marca(e,fuente);}
        void salto(String e){g.salto(e,fuente);}
        void ret(String v){op("RETURN",v,"","");}
    }

    private static String num(int n){return Integer.toString(n);}
}
