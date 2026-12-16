import java.util.*;

/** Transformaciones conservadoras sobre TAC. No ejecuta llamadas ni pliega operaciones reales. */
final class Optimizador {
    enum Tecnica {
        CONSTANTES("Propagación de constantes"), COPIAS("Propagación de copias"), PLEGADO("Plegado"),
        ALGEBRA("Identidades algebraicas"), COMUNES("Subexpresiones comunes"), GLOBAL("Flujo entre bloques"),
        INALCANZABLE("Ramas e instrucciones inalcanzables"), MUERTO("Temporales muertos"),
        FUERZA("Reducción de fuerza en ciclos"), INVARIANTE("Movimiento de constantes invariantes");
        final String titulo; Tecnica(String t){titulo=t;}
    }
    static final class Resultado {
        final CodigoIntermedio.Resultado original, optimizado;
        final FlujoControl flujoOriginal, flujoOptimizado;
        final List<String> cambios;
        final List<Transformacion> pasos;
        Resultado(CodigoIntermedio.Resultado o,CodigoIntermedio.Resultado n,FlujoControl f, List<String> c,List<Transformacion> pasos){
            original=o;optimizado=n;flujoOriginal=f;flujoOptimizado=new FlujoControl(n);cambios=List.copyOf(c);this.pasos=List.copyOf(pasos);
        }
        String reporte(){
            int a=original.instrucciones.size(), b=optimizado.instrucciones.size();
            return String.format(Locale.ROOT,"Instrucciones antes: %d%nInstrucciones después: %d%nReducción de instrucciones: %.2f%%%n%n",a,b,a==0?0:100.0*(a-b)/a)
                +(cambios.isEmpty()?"No se aplicaron transformaciones.":String.join("\n",cambios));
        }
    }
    static final class Transformacion {
        final int indice;final String antes,despues,motivo;
        Transformacion(int i,String a,String d,String m){indice=i;antes=a;despues=d;motivo=m;}
    }
    private static final Set<String> CALCULOS=Set.of("+","-","*","%","==","!=","<","<=",">",">=","UNARY_+","UNARY_-","UNARY_!");
    private static final Set<String> PASO=Set.of("COPY","PARAM","RETURN","IF_FALSE","CHECK_NONNEG","/");
    private static final Set<String> CONTROL=Set.of("PROGRAM","LABEL","GOTO","HALT","FUNC_BEGIN","FUNC_END","PARAM_DEF","DECLARE","CONST");
    private static final Set<String> META=Set.of("LABEL","FUNC_BEGIN","FUNC_END","PARAM_DEF","DECLARE","CONST","ARRAY_INIT","DATA_WORDS","FORMAL_STATIC","FORMAL_ERROR","PROGRAM","HALT");
    private final EnumSet<Tecnica> activas;
    private final List<String> cambios=new ArrayList<>();
    private final List<Transformacion> pasos=new ArrayList<>();
    private Map<CodigoIntermedio.Instruccion,Integer> origen;
    private Map<String,String> tipos;

    private Optimizador(Set<Tecnica> t){activas=EnumSet.noneOf(Tecnica.class);activas.addAll(t);}
    static Resultado optimizar(CodigoIntermedio.Resultado ir,Set<Tecnica> tecnicas){return new Optimizador(tecnicas).procesar(ir);}
    private Resultado procesar(CodigoIntermedio.Resultado original){
        var flujo=new FlujoControl(original);
        origen=new IdentityHashMap<>();for(int k=0;k<original.instrucciones.size();k++)origen.put(original.instrucciones.get(k),k);
        CodigoIntermedio.Resultado ir=original;
        // Las pasadas se alimentan entre sí. El límite no afecta la validez, sólo oportunidades.
        for(int ronda=0;ronda<8&&!activas.isEmpty();ronda++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            var f=ronda==0?flujo:new FlujoControl(ir);int antes=cambios.size();
            tipos=tipos(f.ir);ir=reescribir(f);
            if(activa(Tecnica.INALCANZABLE))ir=inalcanzable(new FlujoControl(ir));
            if(activa(Tecnica.MUERTO))ir=muerto(new FlujoControl(ir));
            if(cambios.size()==antes)break;
        }
        if(activa(Tecnica.INVARIANTE)) ir=moverInvariantes(new FlujoControl(ir));
        return new Resultado(original,new CodigoIntermedio.Resultado(ir.instrucciones,original.base==null?original:original.base),flujo,cambios,pasos);
    }
    private boolean activa(Tecnica t){return activas.contains(t);}
    private static boolean temp(String v){return v.startsWith("$t");}
    private static Integer entero(String v){try{return Integer.valueOf(v);}catch(NumberFormatException ex){return null;}}
    private static boolean cabe(long v){return v>=-32768&&v<=32767;}
    private static String literal(String v){
        if(v.equals("verdadero")||v.equals("falso"))return "logico";
        Integer x=entero(v);return x!=null&&cabe(x)?"entero":"";
    }
    private String tipo(String v){return tipos.getOrDefault(v,literal(v));}
    private static Map<String,String> tipos(List<CodigoIntermedio.Instruccion> ir){
        Map<String,String> ts=new HashMap<>(), fn=new HashMap<>();
        for(var i:ir){
            if(i.op.equals("CONST")||i.op.equals("DECLARE"))ts.put(i.a,i.b);
            if(i.op.equals("PARAM_DEF"))ts.put(i.resultado,i.b);
            if(i.op.equals("FUNC_BEGIN"))fn.put(i.a,i.b);
        }
        boolean cambio;
        do{
            cambio=false;
            for(var i:ir)if(temp(i.resultado)&&!ts.containsKey(i.resultado)){
                String a=ts.getOrDefault(i.a,literal(i.a)), b=ts.getOrDefault(i.b,literal(i.b)), t="";
                switch(i.op){
                    case "COPY":t=a;break;
                    case "==":case "!=":case "<":case "<=":case ">":case ">=":case "UNARY_!":t="logico";break;
                    case "UNARY_+":case "UNARY_-":if(a.equals("entero"))t=a;break;
                    case "+":case "-":case "*":case "%":if(a.equals("entero")&&b.equals(a))t=a;break;
                    case "CALL":t=fn.getOrDefault(i.a,Set.of("leerEntero","aEntero","longitud").contains(i.a)?"entero":i.a.equals("leerLogico")?"logico":"");break;
                    default:break;
                }
                if(!t.isEmpty()){ts.put(i.resultado,t);cambio=true;}
            }
        }while(cambio);
        return ts;
    }
    private static final class Clave {
        final String op,a,b;
        Clave(String o,String x,String y){op=o;a=x;b=y;}
        @Override public int hashCode(){return Objects.hash(op,a,b);}
        @Override public boolean equals(Object o){if(!(o instanceof Clave))return false;Clave c=(Clave)o;return op.equals(c.op)&&a.equals(c.a)&&b.equals(c.b);}
    }
    private static final class Hechos {
        final Map<String,String> copia=new HashMap<>(); final Map<Clave,String> expresion=new HashMap<>();
        Hechos(){}
        Hechos(Hechos h){copia.putAll(h.copia);expresion.putAll(h.expresion);}
        void unir(Hechos h){copia.entrySet().retainAll(h.copia.entrySet());expresion.entrySet().retainAll(h.expresion.entrySet());}
        @Override public boolean equals(Object o){return o instanceof Hechos&&copia.equals(((Hechos)o).copia)&&expresion.equals(((Hechos)o).expresion);}
        @Override public int hashCode(){return Objects.hash(copia,expresion);}
    }
    private boolean escalar(String v){return Set.of("entero","logico").contains(tipo(v));}
    private boolean operacionEscalar(CodigoIntermedio.Instruccion i){
        return CALCULOS.contains(i.op)&&escalar(i.a)&&(i.b.isEmpty()||escalar(i.b));
    }
    private void transferir(Hechos h,CodigoIntermedio.Instruccion i){
        if(!CALCULOS.contains(i.op)&&!PASO.contains(i.op)&&!CONTROL.contains(i.op)){
            h.copia.clear();h.expresion.clear();
        }
        String d=i.op.equals("DECLARE")||i.op.equals("CONST")?i.a:FlujoControl.def(i);
        if(d.isEmpty())return;
        h.copia.remove(d);h.copia.values().removeIf(d::equals);
        h.expresion.entrySet().removeIf(e->d.equals(e.getKey().a)||d.equals(e.getKey().b)||d.equals(e.getValue()));
        if(i.op.equals("COPY")&&!d.equals(i.a)&&escalar(d)&&tipo(d).equals(tipo(i.a)))h.copia.put(d,i.a);
        if(operacionEscalar(i)&&!d.equals(i.a)&&!d.equals(i.b))h.expresion.put(new Clave(i.op,i.a,i.b),d);
    }
    private Map<FlujoControl.Bloque,Hechos> entradas(FlujoControl f){
        Map<FlujoControl.Bloque,Hechos> in=new HashMap<>(),out=new HashMap<>();
        if(!activa(Tecnica.GLOBAL))return in;
        boolean cambio;
        do{
            cambio=false;
            for(var b:f.bloques)if(b.alcanzable){
                Hechos h=b.entrada?new Hechos():null;
                for(var e:b.entradas)if(out.containsKey(e.origen)){
                    if(h==null)h=new Hechos(out.get(e.origen));else h.unir(out.get(e.origen));
                }
                if(h==null)continue;
                in.put(b,new Hechos(h));for(int k=b.inicio;k<b.fin;k++)transferir(h,f.ir.get(k));
                cambio|=!h.equals(out.put(b,h));
            }
        }while(cambio);
        return in;
    }
    private String resolver(String v,Hechos h){
        Set<String> vistos=new HashSet<>();String x=v;
        while(h.copia.containsKey(x)&&vistos.add(x))x=h.copia.get(x);
        if(!literal(x).isEmpty())return activa(Tecnica.CONSTANTES)?x:v;
        return activa(Tecnica.COPIAS)?x:v;
    }
    private CodigoIntermedio.Resultado reescribir(FlujoControl f){
        var entradas=entradas(f);List<CodigoIntermedio.Instruccion> xs=new ArrayList<>();
        Set<FlujoControl.Bloque> ciclos=new HashSet<>();for(var c:f.ciclos)ciclos.addAll(c.cuerpo);
        for(var bloque:f.bloques){
            Hechos h=entradas.getOrDefault(bloque,new Hechos());
            for(int k=bloque.inicio;k<bloque.fin;k++){
                var i=f.ir.get(k);var n=i;
                if(bloque.alcanzable){
                    // Transformaciones consultan hechos del IR de entrada, nunca hechos especulativos.
                    if(CALCULOS.contains(i.op)||PASO.contains(i.op)){
                        String a=resolver(i.a,h),b=resolver(i.b,h);
                        if(!a.equals(i.a)||!b.equals(i.b))n=cambiar(i,i.op,a,b,i.resultado,
                            (!a.equals(i.a)&&!literal(a).isEmpty()||!b.equals(i.b)&&!literal(b).isEmpty())?"Constantes disponibles":"Copia disponible sin redefinición intermedia");
                    }
                    if(activa(Tecnica.INALCANZABLE)&&n.op.equals("IF_FALSE")){
                        if(n.a.equals("falso"))n=cambiar(n,"GOTO","","",n.resultado,"Condición falsa conocida");
                        else if(n.a.equals("verdadero")){registrar(n,"elim. salto: condición verdadera conocida");n=null;}
                    }
                    if(n!=null&&operacionEscalar(n)){
                        String valor=activa(Tecnica.PLEGADO)?plegar(n):null;
                        if(valor!=null)n=cambiar(n,"COPY",valor,"",n.resultado,"Plegado sin desbordamiento ni error");
                        else if(activa(Tecnica.ALGEBRA)&&(valor=identidad(n))!=null)n=cambiar(n,"COPY",valor,"",n.resultado,"Identidad algebraica entera");
                        else if(activa(Tecnica.COMUNES)&&(valor=h.expresion.get(new Clave(n.op,n.a,n.b)))!=null&&!valor.equals(n.resultado))
                            n=cambiar(n,"COPY",valor,"",n.resultado,"Expresión ya calculada con los mismos operandos");
                        else if(activa(Tecnica.FUERZA)&&ciclos.contains(bloque)&&n.op.equals("*")&&tipo(n.a).equals("entero")&&tipo(n.b).equals("entero")&&(n.b.equals("2")||n.a.equals("2"))){
                            String x=n.b.equals("2")?n.a:n.b;
                            n=cambiar(n,"+",x,x,n.resultado,"Reducción de fuerza: x*2 → x+x, mismo rango y error");
                        }
                    }
                }
                transferir(h,i);if(n!=null)xs.add(n);
            }
        }
        return new CodigoIntermedio.Resultado(xs);
    }
    private static String plegar(CodigoIntermedio.Instruccion i){
        Integer a=entero(i.a),b=entero(i.b);
        if(i.op.equals("UNARY_!")&&!literal(i.a).isEmpty()&&literal(i.a).equals("logico"))return bool(i.a.equals("falso"));
        if(a==null||!cabe(a))return null;
        if(i.op.equals("UNARY_+"))return i.a;
        if(i.op.equals("UNARY_-"))return cabe(-(long)a)?String.valueOf(-a):null;
        if(b==null||!cabe(b))return null;
        long v;
        switch(i.op){
            case "+":v=(long)a+b;break;
            case "-":v=(long)a-b;break;
            case "*":v=(long)a*b;break;
            case "%":if(b==0)return null;v=a%b;break;
            case "==":return bool(a.equals(b));case "!=":return bool(!a.equals(b));
            case "<":return bool(a<b);case "<=":return bool(a<=b);case ">":return bool(a>b);case ">=":return bool(a>=b);
            default:return null;
        }
        return cabe(v)?String.valueOf(v):null;
    }
    private static String bool(boolean b){return b?"verdadero":"falso";}
    private String identidad(CodigoIntermedio.Instruccion i){
        if(!tipo(i.a).equals("entero"))return null;
        switch(i.op){
            case "UNARY_+":return i.a;
            case "+":if(i.a.equals("0"))return i.b; // cae al caso de cero derecho
            case "-":return i.b.equals("0")?i.a:null;
            case "*":return i.b.equals("1")?i.a:i.a.equals("1")?i.b:null;
            default:return null;
        }
    }
    private CodigoIntermedio.Resultado inalcanzable(FlujoControl f){
        List<CodigoIntermedio.Instruccion> xs=new ArrayList<>();
        for(var b:f.bloques)for(int k=b.inicio;k<b.fin;k++){
            var i=f.ir.get(k);
            if(!b.alcanzable&&!META.contains(i.op))registrar(i,"elim. bloque "+b+" sin camino desde su entrada");
            else if(i.op.equals("GOTO")&&Objects.equals(f.etiquetas.get(i.resultado),k+1))registrar(i,"elim. salto a la instrucción siguiente");
            else xs.add(i);
        }
        return new CodigoIntermedio.Resultado(xs);
    }
    private CodigoIntermedio.Resultado muerto(FlujoControl f){
        boolean[] borrar=new boolean[f.ir.size()];
        for(var b:f.bloques){
            Set<String> vivas=new HashSet<>(b.vivasOut);
            for(int k=b.fin-1;k>=b.inicio;k--){
                var i=f.ir.get(k);String d=FlujoControl.def(i);
                if(i.op.equals("COPY")&&temp(d)&&escalar(i.a)&&(d.equals(i.a)||!vivas.contains(d))){
                    borrar[k]=true;registrar(i,"elim. copia escalar a temporal sin uso o autorreferente");
                }else{vivas.remove(d);vivas.addAll(FlujoControl.usos(i));}
            }
        }
        List<CodigoIntermedio.Instruccion> xs=new ArrayList<>();for(int k=0;k<borrar.length;k++)if(!borrar[k])xs.add(f.ir.get(k));
        return new CodigoIntermedio.Resultado(xs);
    }
    private CodigoIntermedio.Resultado moverInvariantes(FlujoControl f){
        Map<String,Integer> defs=new HashMap<>();Map<String,Set<FlujoControl.Bloque>> usos=new HashMap<>();
        for(var b:f.bloques)for(int k=b.inicio;k<b.fin;k++){
            var i=f.ir.get(k);defs.merge(FlujoControl.def(i),1,Integer::sum);
            for(String u:FlujoControl.usos(i))usos.computeIfAbsent(u,x->new HashSet<>()).add(b);
        }
        List<List<CodigoIntermedio.Instruccion>> antes=new ArrayList<>();for(int k=0;k<=f.ir.size();k++)antes.add(new ArrayList<>());
        Set<Integer> movidos=new HashSet<>();
        for(var c:f.ciclos){
            var externos=new LinkedHashSet<FlujoControl.Bloque>();
            for(var e:c.cabecera.entradas)if(!c.cuerpo.contains(e.origen))externos.add(e.origen);
            if(c.cabecera.entrada||externos.size()!=1)continue;
            var p=externos.iterator().next();if(p.salidas.size()!=1||!p.alcanzable||p.dominadores.contains(c.cabecera))continue;
            int pos=f.ir.get(p.fin-1).op.equals("GOTO")?p.fin-1:p.fin;
            for(var b:c.cuerpo)for(int k=b.inicio;k<b.fin;k++){
                var i=f.ir.get(k);String d=FlujoControl.def(i);
                var lectores=usos.getOrDefault(d,Set.of());
                if(i.op.equals("COPY")&&temp(d)&&!literal(i.a).isEmpty()&&defs.get(d)==1&&!lectores.isEmpty()&&c.cuerpo.containsAll(lectores)&&movidos.add(k)){
                    antes.get(pos).add(i);registrar(i,"movida al preencabezado "+p+": literal invariante sin efectos ni errores");
                }
            }
        }
        var xs=new ArrayList<CodigoIntermedio.Instruccion>();
        for(int k=0;k<=f.ir.size();k++){xs.addAll(antes.get(k));if(k<f.ir.size()&&!movidos.contains(k))xs.add(f.ir.get(k));}
        return new CodigoIntermedio.Resultado(xs);
    }
    private CodigoIntermedio.Instruccion cambiar(CodigoIntermedio.Instruccion i,String op,String a,String b,String d,String motivo){
        var n=new CodigoIntermedio.Instruccion(op,a,b,d,i.linea,i.columna,i.inicio,i.fin);origen.put(n,origen.get(i));
        cambios.add("IR original #"+origen.get(i)+" (L"+i.linea+"): "+texto(i)+" — mod. "+motivo+" → "+texto(n));pasos.add(new Transformacion(origen.get(i),texto(i),texto(n),motivo));return n;
    }
    private void registrar(CodigoIntermedio.Instruccion i,String motivo){cambios.add("IR original #"+origen.get(i)+" (L"+i.linea+"): "+texto(i)+" — "+motivo);pasos.add(new Transformacion(origen.get(i),texto(i),motivo.startsWith("movida")?texto(i)+" (reubicada)":"∅ · instrucción eliminada",motivo));}
    private static String texto(CodigoIntermedio.Instruccion i){return "("+i.op+", "+i.a+", "+i.b+", "+i.resultado+")";}
}
