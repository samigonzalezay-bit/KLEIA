import java.util.*;

/** Operaciones reales sobre modelos declarativos, independientes de Swing.
 * Las operaciones se habilitan solo despues de las tres fases de analisis. */
public final class ModelosFormales {
    public static final class Evaluacion {
        public final boolean aceptada;
        public final List<String> recorrido;
        final List<PasoAutomata> pasos;
        final Derivacion derivacion, alternativa;
        final List<PasoEarley> pasosEarley;
        Evaluacion(boolean a,List<String> r){this(a,r,List.of(),null);}
        Evaluacion(boolean a,List<String> r,List<PasoAutomata> p,Derivacion d){this(a,r,p,d,null);}
        Evaluacion(boolean a,List<String> r,List<PasoAutomata> p,Derivacion d,Derivacion otra){this(a,r,p,d,otra,List.of());}
        Evaluacion(boolean a,List<String> r,List<PasoAutomata> p,Derivacion d,Derivacion otra,List<PasoEarley> e){aceptada=a;recorrido=List.copyOf(r);pasos=List.copyOf(p);derivacion=d;alternativa=otra;pasosEarley=List.copyOf(e);}
        public String toString(){return (aceptada?"CADENA ACEPTADA":"CADENA RECHAZADA")+"\n"+String.join("\n",recorrido);}
    }
    static final class PasoEarley {
        final int posicion,origen;final String operacion,item;
        PasoEarley(int p,int o,String a,String i){posicion=p;origen=o;operacion=a;item=i;}
    }
    static final class Transito {
        final String origen,simbolo,destino;
        Transito(String o,String s,String d){origen=o;simbolo=s;destino=d;}
        @Override public boolean equals(Object o){if(!(o instanceof Transito))return false;Transito t=(Transito)o;return origen.equals(t.origen)&&simbolo.equals(t.simbolo)&&destino.equals(t.destino);}
        @Override public int hashCode(){return Objects.hash(origen,simbolo,destino);}
    }
    static final class PasoAutomata {
        final Set<String> semillas,activos;final Set<Transito> aristas;final String detalle;
        PasoAutomata(Set<String> s,Set<String> a,Set<Transito> t,String d){semillas=Collections.unmodifiableSet(new LinkedHashSet<>(s));activos=Collections.unmodifiableSet(new LinkedHashSet<>(a));aristas=Set.copyOf(t);detalle=d;}
    }
    static final class Derivacion {
        final String simbolo;final boolean produccion;final List<Derivacion> hijos;
        Derivacion(String s,boolean p,List<Derivacion> h){simbolo=s;produccion=p;hijos=List.copyOf(h);}
    }
    static final class PasoThompson {
        final Derivacion operador;final String inicio,fin;final List<String> estados;final List<Transito> aristas;
        PasoThompson(Derivacion o,String i,String f,List<String> e,List<Transito> a){operador=o;inicio=i;fin=f;estados=List.copyOf(e);aristas=List.copyOf(a);}
    }
    static final class PasoConversion {
        final String origen,simbolo,destino;final Set<String> grupo,directos,cierre;final boolean nuevo;
        PasoConversion(String o,Set<String> g,String s,Set<String> dir,Set<String> c,String d,boolean n){origen=o;grupo=Set.copyOf(g);simbolo=s;directos=Set.copyOf(dir);cierre=Set.copyOf(c);destino=d;nuevo=n;}
    }
    public static final class Automata {
        public final Set<String> alfabeto=new LinkedHashSet<>(),estados=new LinkedHashSet<>(),finales=new LinkedHashSet<>();
        public String inicial;
        public boolean determinista;
        final Map<String,Set<String>> procedencia=new LinkedHashMap<>();
        final List<PasoConversion> subconjuntos=new ArrayList<>();
        final List<List<Set<String>>> particiones=new ArrayList<>();
        final Map<String,Map<String,Set<String>>> transiciones=new LinkedHashMap<>();
        void agregar(String o,String s,String d){estados.add(o);estados.add(d);transiciones.computeIfAbsent(o,k->new LinkedHashMap<>()).computeIfAbsent(s,k->new LinkedHashSet<>()).add(d);}
        Set<String> destinos(String o,String s){return transiciones.getOrDefault(o,Collections.emptyMap()).getOrDefault(s,Collections.emptySet());}
        Set<String> cierre(Collection<String> entrada){return cierre(entrada,null);}
        private Set<String> cierre(Collection<String> entrada,Set<Transito> aristas){Set<String> r=new LinkedHashSet<>(entrada);Deque<String> q=new ArrayDeque<>(entrada);while(!q.isEmpty()){String o=q.remove();for(String d:destinos(o,"")){if(aristas!=null)aristas.add(new Transito(o,"",d));if(r.add(d))q.add(d);}}return r;}
        public Evaluacion evaluar(String cadena){return evaluar(cadena,false);}
        Evaluacion evaluar(String cadena,boolean visual){
            comprobarCancelacion();limitarCadena(cadena);List<String> pasos=new ArrayList<>();List<PasoAutomata> traza=new ArrayList<>();
            Set<String> inicio=Set.of(inicial);Set<Transito> aristas=visual?new LinkedHashSet<>():null;Set<String> actuales=cierre(inicio,aristas);pasos.add("Inicio: "+actuales);
            if(visual)traza.add(new PasoAutomata(inicio,actuales,aristas,"Inicio"));
            for(String s:simbolos(cadena)){
                comprobarCancelacion();
                if(!alfabeto.contains(s)){String detalle="Símbolo fuera del alfabeto: "+Analizador.visible(s);pasos.add(detalle);if(visual)traza.add(new PasoAutomata(Set.of(),Set.of(),Set.of(),detalle));return new Evaluacion(false,pasos,traza,null);}
                aristas=visual?new LinkedHashSet<>():null;Set<String> sig=new LinkedHashSet<>();for(String q:actuales)for(String d:destinos(q,s)){sig.add(d);if(visual)aristas.add(new Transito(q,s,d));}
                actuales=cierre(sig,aristas);String detalle="con '"+Analizador.visible(s)+"'";pasos.add(detalle+": "+actuales);if(visual)traza.add(new PasoAutomata(sig,actuales,aristas,detalle));
            }
            return new Evaluacion(!Collections.disjoint(actuales,finales),pasos,traza,null);
        }
        public Automata determinizar(){return determinizar(false);}
        Automata determinizar(boolean visual){
            Automata d=new Automata();d.determinista=true;d.alfabeto.addAll(alfabeto);
            Map<Set<String>,String> ids=new LinkedHashMap<>();Deque<Set<String>> pendientes=new ArrayDeque<>();
            Set<String> inicio=cierre(Collections.singleton(inicial));ids.put(inicio,"d0");pendientes.add(inicio);d.inicial="d0";
            if(visual)d.subconjuntos.add(new PasoConversion("",Set.of(inicial),"",Set.of(inicial),inicio,"d0",true));
            while(!pendientes.isEmpty()){
                comprobarCancelacion();
                Set<String> grupo=pendientes.remove();String id=ids.get(grupo);d.estados.add(id);d.procedencia.put(id,Set.copyOf(grupo));if(!Collections.disjoint(grupo,finales))d.finales.add(id);
                for(String s:alfabeto){Set<String> directos=new LinkedHashSet<>();for(String q:grupo)directos.addAll(destinos(q,s));Set<String> sig=cierre(directos);
                    boolean nuevo=!ids.containsKey(sig);if(nuevo){if(ids.size()>=2048)throw new IllegalArgumentException("Determinizacion excede el limite de 2048 estados.");ids.put(sig,"d"+ids.size());pendientes.add(sig);}
                    d.agregar(id,s,ids.get(sig));
                    if(visual&&d.subconjuntos.size()<4096)d.subconjuntos.add(new PasoConversion(id,grupo,s,directos,sig,ids.get(sig),nuevo));
                }
            }return d;
        }
        public Automata minimizar(){return minimizar(false);}
        Automata minimizar(boolean visual){
            Automata d=determinista&&completo()?this:determinizar(visual);Set<String> alcanzables=new LinkedHashSet<>(Set.of(d.inicial));Deque<String> cola=new ArrayDeque<>(alcanzables);
            while(!cola.isEmpty()){String q=cola.remove();for(String s:d.alfabeto)for(String dest:d.destinos(q,s))if(alcanzables.add(dest))cola.add(dest);}
            List<Set<String>> grupos=new ArrayList<>();Set<String> no=new LinkedHashSet<>(alcanzables),si=new LinkedHashSet<>(alcanzables);no.removeAll(d.finales);si.retainAll(d.finales);
            if(!no.isEmpty())grupos.add(no);if(!si.isEmpty())grupos.add(si);
            Automata m=new Automata();if(visual)m.particiones.add(List.copyOf(grupos));
            boolean cambio=true;
            while(cambio){comprobarCancelacion();List<Set<String>> nuevos=new ArrayList<>();for(Set<String> g:grupos){Map<List<Integer>,Set<String>> partes=new LinkedHashMap<>();for(String q:g){List<Integer> firma=new ArrayList<>();for(String s:d.alfabeto)firma.add(grupo(grupos,d.destinos(q,s).iterator().next()));partes.computeIfAbsent(firma,k->new LinkedHashSet<>()).add(q);}nuevos.addAll(partes.values());}cambio=nuevos.size()!=grupos.size();grupos=nuevos;if(visual&&m.particiones.size()<128)m.particiones.add(List.copyOf(grupos));}
            m.determinista=true;m.alfabeto.addAll(d.alfabeto);m.inicial="m"+grupo(grupos,d.inicial);
            for(int k=0;k<grupos.size();k++){String id="m"+k,q=grupos.get(k).iterator().next();m.estados.add(id);m.procedencia.put(id,Set.copyOf(grupos.get(k)));if(!Collections.disjoint(grupos.get(k),d.finales))m.finales.add(id);for(String s:d.alfabeto)m.agregar(id,s,"m"+grupo(grupos,d.destinos(q,s).iterator().next()));}return m;
        }
        private boolean completo(){for(String q:estados){if(!destinos(q,"").isEmpty())return false;for(String s:alfabeto)if(destinos(q,s).size()!=1)return false;}return true;}
        private int grupo(List<Set<String>> grupos,String q){for(int k=0;k<grupos.size();k++)if(grupos.get(k).contains(q))return k;throw new IllegalStateException("Estado sin particion");}
        public String toString(){StringBuilder s=new StringBuilder(determinista?"AFD\n":"AFND\n");s.append("Alfabeto: ").append(alfabeto).append("\nEstados: ").append(estados).append("\nInicial: ").append(inicial).append("\nFinales: ").append(finales).append("\nTransiciones:\n");for(String q:estados)for(Map.Entry<String,Set<String>> e:transiciones.getOrDefault(q,Collections.emptyMap()).entrySet())s.append(q).append(" con ").append(e.getKey().isEmpty()?"epsilon":"'"+e.getKey()+"'").append(" -> ").append(e.getValue()).append('\n');return s.toString();}
    }
    public static final class Modelo {
        public final String nombre,tipo;
        final SintaxisSemantica.Modelo datos;
        public final Automata automata;
        final Derivacion arbolEr;
        final List<PasoThompson> thompson;
        final String clasificacion;
        Modelo(SintaxisSemantica.Nodo n,Set<String> alfabeto,String clasificacion){
            nombre=n.nombre;tipo=n.tipo.nombre;datos=n.modelo;
            this.clasificacion=clasificacion;
            if(tipo.equals("er")){Regex regex=new Regex(datos.patron);automata=regex.compilar();arbolEr=regex.arbol;thompson=List.copyOf(regex.pasos);}
            else{automata=tipo.equals("gramatica")?null:crear(datos,tipo.equals("afd"));arbolEr=null;thompson=List.of();}
            if(automata!=null){automata.alfabeto.clear();automata.alfabeto.addAll(alfabeto);}
        }
        public Evaluacion evaluar(String cadena){return automata==null?reconocer(datos,cadena):automata.evaluar(cadena);}
        Evaluacion evaluarVisual(String cadena){
            if(automata!=null)return automata.evaluar(cadena,true);
            var r=reconocer(datos,cadena,true);if(r.derivacion==null)return r;
            var otra=buscarAlternativa(datos,cadena,r.derivacion);
            if(otra!=null)return new Evaluacion(true,r.recorrido,r.pasos,r.derivacion,otra,r.pasosEarley);
            return r;
        }
        public String descripcion(){return automata==null?"Gramática "+nombre+"\nNo terminales: "+imagenes(datos.estados)+"\nTerminales: "+imagenes(datos.terminales)+"\nInicial: "+datos.inicial.image+(clasificacion==null?"":"\nClasificación: "+clasificacion):automata.toString();}
        /** Enumeracion exhaustiva acotada por longitud, no por profundidad de derivacion. */
        public String generar(int longitud){
            if(longitud<0||longitud>12)throw new IllegalArgumentException("Longitud maxima permitida: 0 a 12.");
            List<String> alfabeto=automata!=null?new ArrayList<>(automata.alfabeto):new ArrayList<>();if(automata==null)for(Token t:datos.terminales)alfabeto.add(literal(t.image));
            Deque<String> cola=new ArrayDeque<>();cola.add("");StringBuilder r=new StringBuilder("Cadenas aceptadas de longitud 0 a "+longitud+":\n");int intentos=0,encontradas=0;
            while(!cola.isEmpty()){
                comprobarCancelacion();
                if(++intentos>10000||encontradas>=1000)return r.append("LIMITE ALCANZADO: enumeracion parcial (10000 candidatas / 1000 resultados).\n").toString();
                String c=cola.remove();if(evaluar(c).aceptada){r.append(c.isEmpty()?"epsilon":c).append('\n');encontradas++;}
                if(c.codePointCount(0,c.length())<longitud){for(String s:alfabeto){if(cola.size()>=10000)return r.append("LIMITE ALCANZADO: enumeracion parcial.\n").toString();cola.add(c+s);}}
            }
            return r.append("Enumeracion completa: ").append(encontradas).append(" cadenas.\n").toString();
        }
    }
    public static List<Modelo> cargar(Analizador.Informe i){
        return cargar(i,null);
    }
    static List<Modelo> cargar(Analizador.Informe i,Map<String,String> limites){
        if(!i.sintaxisCorrecta||i.semantico==null||!i.semantico.correcto)throw new IllegalArgumentException("Corrige las tres fases antes de operar modelos.");
        List<Modelo> r=new ArrayList<>();Map<String,Set<String>> alfabetos=new HashMap<>();Set<String> constantes=new HashSet<>();
        Set<String> funcionesUsuario=new HashSet<>();SintaxisSemantica.Nodo programa=i.arbol;for(SintaxisSemantica.Nodo n:programa.hijos)if(n.clase.equals("funcion"))funcionesUsuario.add(n.nombre);
        for(SintaxisSemantica.Nodo n:programa.hijos){
            if(!n.clase.equals("funcion")&&cambiaAlfabetos(n,funcionesUsuario))alfabetos.keySet().retainAll(constantes);
            if(n.clase.equals("declaracion")&&n.tipo.nombre.equals("alfabeto")){Set<String> a=n.hijos.isEmpty()?null:alfabeto(n.hijos.get(0),alfabetos);if(a!=null)alfabetos.put(n.nombre,a);if(n.constante)constantes.add(n.nombre);}
            if(n.clase.equals("asignacion")&&n.hijos.get(0).clase.equals("id")){String id=n.hijos.get(0).nombre;Set<String> a=alfabeto(n.hijos.get(1),alfabetos);alfabetos.remove(id);if(a!=null)alfabetos.put(id,a);}
            if(n.clase.equals("modelo")){
                Set<String> a=n.modelo.alfabeto==null?Collections.emptySet():alfabetos.get(n.modelo.alfabeto.image);
                comprobarCancelacion();
                try{if(a==null)throw new IllegalArgumentException("El modelo "+n.nombre+" tiene un alfabeto dinamico. El laboratorio requiere un alfabeto literal o una combinacion conocida de alfabetos.");r.add(new Modelo(n,a,i.semantico.clasificacionesGramatica.get(n.nombre)));}
                catch(IllegalArgumentException ex){if(limites==null)throw ex;limites.put(n.nombre,ex.getMessage());}
            }
        }return r;
    }
    private static boolean cambiaAlfabetos(SintaxisSemantica.Nodo n,Set<String> funciones){
        if(Arrays.asList("si","segun","mientras","repetir","para").contains(n.clase))return true;
        if(n.clase.equals("call")){SintaxisSemantica.Nodo f=n.hijos.get(0);if(f.clase.equals("id")&&funciones.contains(f.nombre))return true;if(f.clase.equals("propiedad")&&Arrays.asList("agregar","eliminar").contains(f.nombre))return true;}
        for(SintaxisSemantica.Nodo h:n.hijos)if(cambiaAlfabetos(h,funciones))return true;return false;
    }
    private static Set<String> alfabeto(SintaxisSemantica.Nodo n,Map<String,Set<String>> conocidos){
        if(n.clase.equals("id"))return conocidos.containsKey(n.nombre)?new LinkedHashSet<>(conocidos.get(n.nombre)):null;
        if(n.clase.equals("conjunto_literal")){Set<String> r=new LinkedHashSet<>();for(SintaxisSemantica.Nodo h:n.hijos){if(!h.clase.equals("literal")||!h.token.image.startsWith("'"))return null;r.add(literal(h.token.image));}return r;}
        if(n.clase.equals("call")&&n.hijos.size()==3){String f=n.hijos.get(0).nombre;Set<String> a=alfabeto(n.hijos.get(1),conocidos),b=alfabeto(n.hijos.get(2),conocidos);if(a==null||b==null)return null;if(f.equals("union"))a.addAll(b);else if(f.equals("interseccion"))a.retainAll(b);else if(f.equals("diferencia"))a.removeAll(b);else return null;return a;}
        return null;
    }
    private static Automata crear(SintaxisSemantica.Modelo m,boolean afd){
        Automata a=new Automata();a.determinista=afd;a.inicial=m.inicial.image;for(Token t:m.estados)a.estados.add(t.image);for(Token t:m.finales)a.finales.add(t.image);
        // La pertenencia al alfabeto declarado ya la valida el semantico.
        for(SintaxisSemantica.Transicion t:m.transiciones){String s=t.simbolo.image.equals("epsilon")?"":literal(t.simbolo.image);if(!s.isEmpty())a.alfabeto.add(s);for(Token d:t.destinos)a.agregar(t.origen.image,s,d.image);}return a;
    }
    private static final class Regex {
        final List<Token> ts;int pos,estado;final Automata a=new Automata();
        Derivacion arbol;
        final List<String> nuevos=new ArrayList<>();final List<Transito> enlaces=new ArrayList<>();final List<PasoThompson> pasos=new ArrayList<>();
        static final class Fragmento {
            final String ini,fin;final Derivacion raiz;
            Fragmento(String i,String f,String op,Fragmento... hijos){ini=i;fin=f;List<Derivacion> ramas=new ArrayList<>();for(Fragmento h:hijos)ramas.add(h.raiz);raiz=new Derivacion(op,!ramas.isEmpty(),ramas);}
        }
        Regex(List<Token> ts){this.ts=ts;if(ts.size()>512)throw new IllegalArgumentException("ER demasiado grande para operar (512 tokens).");}
        String nuevo(){String q="r"+(estado++);a.estados.add(q);nuevos.add(q);return q;}
        void conectar(String o,String s,String d){a.agregar(o,s,d);enlaces.add(new Transito(o,s,d));}
        Fragmento registrar(Fragmento f){pasos.add(new PasoThompson(f.raiz,f.ini,f.fin,nuevos,enlaces));nuevos.clear();enlaces.clear();return f;}
        String actual(){return pos>=ts.size()?"":ts.get(pos).image;}
        boolean aceptar(String s){if(actual().equals(s)){pos++;return true;}return false;}
        Automata compilar(){Fragmento f=alternativa();a.inicial=f.ini;a.finales.add(f.fin);arbol=f.raiz;return a;}
        Fragmento alternativa(){Fragmento f=concat();while(aceptar("|")){Fragmento g=concat();String ini=nuevo(),fin=nuevo();conectar(ini,"",f.ini);conectar(ini,"",g.ini);conectar(f.fin,"",fin);conectar(g.fin,"",fin);f=registrar(new Fragmento(ini,fin,"| · alternativa",f,g));}return f;}
        Fragmento concat(){Fragmento f=cierre();while(!actual().isEmpty()&&!actual().equals("|")&&!actual().equals(")")){Fragmento g=cierre();conectar(f.fin,"",g.ini);f=registrar(new Fragmento(f.ini,g.fin,"· concatenación",f,g));}return f;}
        Fragmento cierre(){Fragmento f;if(aceptar("(")){f=alternativa();if(!aceptar(")"))throw new IllegalArgumentException("ER sin cierre");}else{String token=ts.get(pos++).image;String ini=nuevo(),fin=nuevo();if(!token.equals("vacio")){String s=token.equals("epsilon")?"":literal(token);if(!s.isEmpty())a.alfabeto.add(s);conectar(ini,s,fin);}f=registrar(new Fragmento(ini,fin,token));}if(aceptar("*")){String ini=nuevo(),fin=nuevo();conectar(ini,"",f.ini);conectar(ini,"",fin);conectar(f.fin,"",f.ini);conectar(f.fin,"",fin);f=registrar(new Fragmento(ini,fin,"* · cierre de Kleene",f));}return f;}
    }
    private static final class Regla {
        final String izq;final List<String> der;
        Regla(String i,List<String> d){izq=i;der=d;}
    }
    private static final class Item {
        final int regla,punto,origen;
        Item(int r,int p,int o){regla=r;punto=p;origen=o;}
        public boolean equals(Object o){if(!(o instanceof Item))return false;Item x=(Item)o;return regla==x.regla&&punto==x.punto&&origen==x.origen;}
        public int hashCode(){return Objects.hash(regla,punto,origen);}
    }
    /** Earley: admite epsilon, recursion izquierda, ambiguedad y ciclos. */
    private static Evaluacion reconocer(SintaxisSemantica.Modelo m,String cadena){return reconocer(m,cadena,false);}
    private static Evaluacion reconocer(SintaxisSemantica.Modelo m,String cadena,boolean visual){
        limitarCadena(cadena);List<String> entrada=simbolos(cadena);List<Regla> rs=new ArrayList<>();rs.add(new Regla("@inicio",Arrays.asList(m.inicial.image)));
        Set<String> nts=new HashSet<>(imagenes(m.estados));
        for(SintaxisSemantica.Produccion p:m.producciones)for(List<Token> alt:p.alternativas){List<String> der=new ArrayList<>();for(Token t:alt)if(!t.image.equals("epsilon"))der.add(t.image);rs.add(new Regla(p.izquierda.image,der));}
        List<Set<Item>> chart=new ArrayList<>();for(int k=0;k<=entrada.size();k++)chart.add(new LinkedHashSet<>());chart.get(0).add(new Item(0,0,0));long trabajo=0;
        List<PasoEarley> traza=new ArrayList<>();if(visual)registrarEarley(traza,rs,new Item(0,0,0),0,"Inicio");
        List<Map<Item,List<Derivacion>>> pruebas=new ArrayList<>();if(visual)for(int k=0;k<chart.size();k++)pruebas.add(new HashMap<>());
        for(int k=0;k<=entrada.size();k++){
            Set<Item> c=chart.get(k);boolean cambio=true;
            while(cambio){int antes=c.size();for(Item item:new ArrayList<>(c)){
                comprobarCancelacion();
                if(++trabajo>1000000)throw new IllegalArgumentException("Reconocimiento excede el limite de trabajo; no se concluye aceptacion/rechazo.");
                Regla r=rs.get(item.regla);
                if(item.punto==r.der.size()){
                    for(Item previo:new ArrayList<>(chart.get(item.origen))){if(++trabajo>1000000)throw new IllegalArgumentException("Reconocimiento excede el limite de trabajo; resultado no concluyente.");Regla rp=rs.get(previo.regla);if(previo.punto<rp.der.size()&&rp.der.get(previo.punto).equals(r.izq)){
                        Item siguiente=new Item(previo.regla,previo.punto+1,previo.origen);
                         if(c.add(siguiente)&&visual){guardar(pruebas.get(k),siguiente,pruebas.get(item.origen).getOrDefault(previo,List.of()),new Derivacion(r.izq,true,pruebas.get(k).getOrDefault(item,List.of())));registrarEarley(traza,rs,siguiente,k,"Completar "+r.izq);}
                    }}
                }else{
                    String s=r.der.get(item.punto);
                     if(nts.contains(s)){for(int j=1;j<rs.size();j++){if(++trabajo>1000000)throw new IllegalArgumentException("Reconocimiento excede el limite de trabajo; resultado no concluyente.");if(rs.get(j).izq.equals(s)){Item previsto=new Item(j,0,k);if(c.add(previsto)&&visual)registrarEarley(traza,rs,previsto,k,"Predecir "+s);}}}
                    else if(k<entrada.size()&&literal(s).equals(entrada.get(k))){Item siguiente=new Item(item.regla,item.punto+1,item.origen);
                         if(chart.get(k+1).add(siguiente)&&visual){guardar(pruebas.get(k+1),siguiente,pruebas.get(k).getOrDefault(item,List.of()),new Derivacion(s,false,List.of()));registrarEarley(traza,rs,siguiente,k+1,"Escanear "+s);}}
                }
            }cambio=c.size()!=antes;}
        }
        List<String> detalle=new ArrayList<>();for(int k=0;k<chart.size();k++)detalle.add("Posicion "+k+": "+chart.get(k).size()+" items Earley");
        Item fin=new Item(0,1,0);boolean acepta=chart.get(entrada.size()).contains(fin);
        return new Evaluacion(acepta,detalle,List.of(),acepta&&visual?pruebas.get(entrada.size()).get(fin).get(0):null,null,traza);
    }
    private static void registrarEarley(List<PasoEarley> traza,List<Regla> reglas,Item i,int posicion,String fase){
        if(traza.size()>=768)return;
        Regla r=reglas.get(i.regla);StringBuilder item=new StringBuilder(r.izq).append(" → ");
        for(int k=0;k<=r.der.size()&&item.length()<240;k++){if(k==i.punto)item.append("• ");if(k<r.der.size())item.append(r.der.get(k)).append(' ');}
        String texto=item.length()<=240?item.toString():item.substring(0,240)+"…";
        traza.add(new PasoEarley(posicion,i.origen,fase,texto));
    }
    private static final class Forma {
        final List<String> simbolos;final Forma anterior;final List<String> produccion;final int profundidad;
        Forma(List<String> s,Forma a,List<String> p){simbolos=s;anterior=a;produccion=p;profundidad=a==null?0:a.profundidad+1;}
    }
    /** Búsqueda auxiliar: Earley decide pertenencia; aquí solo se busca evidencia de un segundo árbol. */
    private static Derivacion buscarAlternativa(SintaxisSemantica.Modelo m,String cadena,Derivacion primera){
        Map<String,Set<List<String>>> reglas=new LinkedHashMap<>();
        for(var p:m.producciones)for(var a:p.alternativas){var s=imagenes(a);s.removeIf("epsilon"::equals);reglas.computeIfAbsent(p.izquierda.image,k->new LinkedHashSet<>()).add(s);}
        List<String> entrada=simbolos(cadena);if(entrada.size()>48)return null;
        Deque<Forma> cola=new ArrayDeque<>();cola.add(new Forma(List.of(m.inicial.image),null,null));int trabajo=0;
        while(!cola.isEmpty()&&trabajo<6500){comprobarCancelacion();Forma f=cola.remove();trabajo++;int primero=-1,terminales=0;boolean descartar=false;
            for(int j=0;j<f.simbolos.size();j++){String s=f.simbolos.get(j);if(reglas.containsKey(s)){if(primero<0)primero=j;}
                else if(terminales++==entrada.size()||primero<0&&!literal(s).equals(entrada.get(terminales-1))){descartar=true;break;}}
            if(descartar)continue;
            if(primero<0){if(terminales==entrada.size()){
                Deque<List<String>> pasos=new ArrayDeque<>();for(Forma x=f;x.anterior!=null;x=x.anterior)pasos.push(x.produccion);
                var d=reconstruir(m.inicial.image,pasos,reglas.keySet());if(distintas(primera,d))return d;
            }continue;}
            if(f.profundidad>=40)continue;
            for(var p:reglas.get(f.simbolos.get(primero))){if(++trabajo>=6500||cola.size()>=2500)break;if(f.simbolos.size()-1+p.size()>64)continue;
                List<String> s=new ArrayList<>(f.simbolos);s.remove(primero);s.addAll(primero,p);cola.add(new Forma(s,f,p));}
        }return null;
    }
    private static Derivacion reconstruir(String s,Deque<List<String>> pasos,Set<String> nt){
        if(!nt.contains(s))return new Derivacion(s,false,List.of());List<Derivacion> ramas=new ArrayList<>();for(String h:pasos.pop())ramas.add(reconstruir(h,pasos,nt));return new Derivacion(s,true,ramas);
    }
    private static boolean distintas(Derivacion a,Derivacion b){
        Deque<Derivacion> izq=new ArrayDeque<>(List.of(a)),der=new ArrayDeque<>(List.of(b));int nodos=0;
        while(!izq.isEmpty()&&++nodos<=3000){Derivacion x=izq.pop(),y=der.pop();if(x==y)continue;
            if(x.produccion!=y.produccion||!x.simbolo.equals(y.simbolo)||x.hijos.size()!=y.hijos.size())return true;
            for(int k=x.hijos.size()-1;k>=0;k--){izq.push(x.hijos.get(k));der.push(y.hijos.get(k));}
        }return false;
    }
    private static void guardar(Map<Item,List<Derivacion>> m,Item i,List<Derivacion> prev,Derivacion hijo){List<Derivacion> r=new ArrayList<>(prev);r.add(hijo);m.put(i,r);}
    static List<String> simbolos(String s){List<String> r=new ArrayList<>();s.codePoints().forEach(cp->r.add(new String(Character.toChars(cp))));return r;}
    static void comprobarCancelacion(){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException("Operacion cancelada");}
    static List<String> imagenes(List<Token> ts){List<String> r=new ArrayList<>();for(Token t:ts)r.add(t.image);return r;}
    static void limitarCadena(String s){if(s.codePointCount(0,s.length())>256)throw new IllegalArgumentException("Maximo 256 simbolos por cadena.");}
    static String literal(String s){
        if(s.length()<2)return s;String x=s.substring(1,s.length()-1);StringBuilder r=new StringBuilder();
        for(int k=0;k<x.length();k++){char c=x.charAt(k);if(c=='\\'){char e=x.charAt(++k);switch(e){case 'n':c='\n';break;case 't':c='\t';break;case 'r':c='\r';break;case 'u':r.append((char)Integer.parseInt(x.substring(k+1,k+5),16));k+=4;continue;default:c=e;}}r.append(c);}return r.toString();
    }
}
