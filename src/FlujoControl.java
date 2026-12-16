import java.util.*;

/** CFG intraprocedimental. Las funciones tienen entrada propia, sin caída desde HALT. */
final class FlujoControl {
    static final class Arista {
        final Bloque origen,destino; final String clase;
        Arista(Bloque o,Bloque d,String c){origen=o;destino=d;clase=c;}
    }
    static final class Bloque {
        final int numero, inicio, fin; // fin exclusivo
        final List<Arista> salidas=new ArrayList<>(), entradas=new ArrayList<>();
        final Set<String> vivasIn=new TreeSet<>(), vivasOut=new TreeSet<>();
        final Set<Integer> defsIn=new TreeSet<>(), defsOut=new TreeSet<>();
        final Set<Bloque> dominadores=new LinkedHashSet<>();
        boolean entrada, alcanzable;
        Bloque(int n,int i,int f){numero=n;inicio=i;fin=f;}
        @Override public String toString(){return "B"+numero;}
    }
    static final class Ciclo {
        final Bloque cabecera, cola; final Set<Bloque> cuerpo=new LinkedHashSet<>();
        final Map<String,String> induccion=new TreeMap<>();
        Ciclo(Bloque h,Bloque c){cabecera=h;cola=c;}
    }
    final List<CodigoIntermedio.Instruccion> ir;
    final List<Bloque> bloques=new ArrayList<>();
    final List<Ciclo> ciclos=new ArrayList<>();
    final Map<String,Integer> etiquetas=new HashMap<>();
    private final Set<String> variablesPrincipal=new HashSet<>();
    private final Bloque[] porIndice;

    FlujoControl(CodigoIntermedio.Resultado r){
        ir=r.instrucciones;porIndice=new Bloque[ir.size()];
        if(ir.isEmpty())return;
        SortedSet<Integer> lideres=new TreeSet<>();lideres.add(0);
        boolean principal=true;
        for(int k=0;k<ir.size();k++){
            var i=ir.get(k);
            if(i.op.equals("FUNC_BEGIN"))principal=false;
            if(principal&&(i.op.equals("DECLARE")||i.op.equals("CONST")))variablesPrincipal.add(i.a);
            if(i.op.equals("LABEL")){etiquetas.put(i.resultado,k);lideres.add(k);}
            if(terminador(i.op)&&k+1<ir.size())lideres.add(k+1);
        }
        List<Integer> ls=new ArrayList<>(lideres);ls.add(ir.size());
        for(int j=0;j+1<ls.size();j++){
            Bloque b=new Bloque(j+1,ls.get(j),ls.get(j+1));bloques.add(b);
            Arrays.fill(porIndice,b.inicio,b.fin,b);
            var i=ir.get(b.inicio);
            b.entrada=j==0||(i.op.equals("LABEL")&&i.resultado.startsWith("fn_"));
        }
        for(Bloque b: bloques){
            var i=ir.get(b.fin-1);
            if(i.op.equals("GOTO")||i.op.equals("IF_FALSE")){
                Integer d=etiquetas.get(i.resultado);
                if(d==null)throw new IllegalArgumentException("Etiqueta IR inexistente: "+i.resultado);
                arista(b,porIndice[d],i.op.equals("GOTO")?"salto":"falsa");
            }
            if((!terminador(i.op)||i.op.equals("IF_FALSE"))&&b.fin<ir.size()&&!porIndice[b.fin].entrada)
                arista(b,porIndice[b.fin],i.op.equals("IF_FALSE")?"verdadera":"siguiente");
        }
        Deque<Bloque> pendientes=new ArrayDeque<>();
        for(Bloque b:bloques)if(b.entrada){b.alcanzable=true;pendientes.add(b);}
        while(!pendientes.isEmpty())for(Arista a:pendientes.remove().salidas)if(!a.destino.alcanzable){a.destino.alcanzable=true;pendientes.add(a.destino);}
        analizarDatos(); detectarCiclos();
    }
    private static void arista(Bloque o,Bloque d,String c){Arista a=new Arista(o,d,c);o.salidas.add(a);d.entradas.add(a);}
    private static boolean terminador(String op){return Set.of("IF_FALSE","GOTO","HALT","RETURN","FUNC_END").contains(op);}
    static boolean variable(String v){return v.matches("(?:[A-Za-z][A-Za-z0-9_]*\\$[0-9]+|\\$t[0-9]+)");}
    static String def(CodigoIntermedio.Instruccion i){return variable(i.resultado)?i.resultado:"";}
    static Set<String> usos(CodigoIntermedio.Instruccion i){
        Set<String> r=new HashSet<>();
        if(!Set.of("DECLARE","CONST").contains(i.op)&&variable(i.a))r.add(i.a);
        if(variable(i.b))r.add(i.b);
        return r;
    }
    private void analizarDatos(){
        Map<String,Set<Integer>> definiciones=new HashMap<>();
        for(int k=0;k<ir.size();k++)if(!def(ir.get(k)).isEmpty())definiciones.computeIfAbsent(def(ir.get(k)),v->new HashSet<>()).add(k);
        boolean cambio;
        do{
            cambio=false;
            for(int j=bloques.size()-1;j>=0;j--){
                Bloque b=bloques.get(j);
                Set<String> out=new HashSet<>();for(Arista a:b.salidas)out.addAll(a.destino.vivasIn);
                Set<String> in=new HashSet<>(out);
                for(int k=b.fin-1;k>=b.inicio;k--){
                    var i=ir.get(k);in.remove(def(i));in.addAll(usos(i));
                    if(i.op.startsWith("CALL")||i.op.equals("RETURN")||i.op.equals("FUNC_END"))in.addAll(variablesPrincipal);
                }
                cambio|=actualizar(b.vivasIn,in)|actualizar(b.vivasOut,out);
            }
            for(Bloque b:bloques)if(b.alcanzable){
                Set<Integer> in=new HashSet<>();for(Arista a:b.entradas)if(a.origen.alcanzable)in.addAll(a.origen.defsOut);
                Set<Integer> out=new HashSet<>(in);
                for(int k=b.inicio;k<b.fin;k++){
                    var i=ir.get(k);String d=def(i);
                    // Una llamada puede escribir un global, pero no se sabe que lo haga en todas sus rutas.
                    // Se conservan las definiciones explícitas que aún podrían alcanzar la instrucción.
                    if(i.op.equals("DECLARE")||i.op.equals("CONST"))out.removeAll(definiciones.getOrDefault(i.a,Set.of()));
                    if(!d.isEmpty()){out.removeAll(definiciones.get(d));out.add(k);}
                }
                cambio|=actualizar(b.defsIn,in)|actualizar(b.defsOut,out);
            }
        }while(cambio);
    }
    private static <T> boolean actualizar(Set<T> a,Set<T> b){if(a.equals(b))return false;a.clear();a.addAll(b);return true;}
    private void detectarCiclos(){
        Set<Bloque> vivos=new LinkedHashSet<>();for(Bloque b:bloques)if(b.alcanzable)vivos.add(b);
        for(Bloque b:vivos){if(b.entrada)b.dominadores.add(b);else b.dominadores.addAll(vivos);}
        boolean cambio;
        do{
            cambio=false;
            for(Bloque b:vivos)if(!b.entrada){
                Set<Bloque> dom=new LinkedHashSet<>(vivos);
                for(Arista a:b.entradas)if(a.origen.alcanzable)dom.retainAll(a.origen.dominadores);
                dom.add(b);cambio|=actualizar(b.dominadores,dom);
            }
        }while(cambio);
        for(Bloque b:vivos)for(Arista a:b.salidas)if(b.dominadores.contains(a.destino)){
            Ciclo c=new Ciclo(a.destino,b);c.cuerpo.add(c.cabecera);
            Deque<Bloque> q=new ArrayDeque<>();if(c.cuerpo.add(b))q.add(b);
            while(!q.isEmpty())for(Arista e:q.remove().entradas)if(e.origen.alcanzable&&c.cuerpo.add(e.origen))q.add(e.origen);
            induccion(c);
            ciclos.add(c);
        }
    }
    private void induccion(Ciclo c){
        Map<String,Integer> defs=new HashMap<>();Set<String> repetidas=new HashSet<>();
        for(Bloque b:c.cuerpo)for(int k=b.inicio;k<b.fin;k++){
            var i=ir.get(k);
            // Una llamada puede redefinir variables globales. No anunciar una inducción en ese caso.
            if(i.op.startsWith("CALL"))return;
            String d=def(i);if(!d.isEmpty()&&defs.put(d,k)!=null)repetidas.add(d);
        }
        for(Bloque b:c.cuerpo)if(c.cola.dominadores.contains(b))for(int k=b.inicio;k<b.fin;k++){
            var i=ir.get(k);String d=def(i);if(d.isEmpty()||!i.op.equals("COPY")||repetidas.contains(d))continue;
            int j=defs.getOrDefault(i.a,-1);
            if(j<b.inicio||j>=k||repetidas.contains(i.a))continue;
            var incremento=ir.get(j);
            if(!Set.of("+","-").contains(incremento.op)||!incremento.b.matches("-?[0-9]+"))continue;
            String base=incremento.a;
            if(!base.equals(d)){
                int snap=defs.getOrDefault(base,-1);
                if(snap<b.inicio||snap>=j||repetidas.contains(base)||!ir.get(snap).op.equals("COPY")||!ir.get(snap).a.equals(d))continue;
            }
            c.induccion.put(d,incremento.op+" "+incremento.b);
        }
    }
    String reporte(){
        StringBuilder s=new StringBuilder("Líderes, rangos inclusivos y análisis intraprocedimental (índices IR)\nLas llamadas pueden observar globales; sus definiciones internas no se enumeran aquí.\n");
        for(Bloque b:bloques){
            s.append("\n").append(b).append(": ").append(b.inicio).append(".. ").append(b.fin-1)
             .append(b.entrada?" [entrada]":"").append(!b.alcanzable?" [inalcanzable]":"")
             .append(b.salidas.isEmpty()?" [salida: "+ir.get(b.fin-1).op+"]":"").append('\n');
            for(int k=b.inicio;k<b.fin;k++){var i=ir.get(k);s.append(k).append(": ").append(i.op).append(' ').append(i.a).append(' ').append(i.b).append(" → ").append(i.resultado).append(" [L").append(i.linea).append("]\n");}
            s.append("Vivas IN/OUT: ").append(b.vivasIn).append(" / ").append(b.vivasOut).append('\n');
            s.append("Definiciones explícitas IN/OUT: ").append(b.defsIn).append(" / ").append(b.defsOut).append('\n');
        }
        for(Ciclo c:ciclos)s.append("\nCiclo natural ").append(c.cola).append(" → ").append(c.cabecera).append(": ").append(c.cuerpo)
            .append("; patrones de inducción demostrables: ").append(c.induccion);
        return s.toString();
    }
}
