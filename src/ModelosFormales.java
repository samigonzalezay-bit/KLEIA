import java.util.*;

/** Operaciones reales sobre modelos declarativos, independientes de Swing.
 * Las operaciones se habilitan solo despues de las tres fases de analisis. */
public final class ModelosFormales {
    public static final class Evaluacion {
        public final boolean aceptada;
        public final List<String> recorrido;
        Evaluacion(boolean a,List<String> r){aceptada=a;recorrido=Collections.unmodifiableList(r);}
        public String toString(){return (aceptada?"CADENA ACEPTADA":"CADENA RECHAZADA")+"\n"+String.join("\n",recorrido);}
    }
    public static final class Automata {
        public final Set<String> alfabeto=new LinkedHashSet<>(),estados=new LinkedHashSet<>(),finales=new LinkedHashSet<>();
        public String inicial;
        public boolean determinista;
        final Map<String,Map<String,Set<String>>> transiciones=new LinkedHashMap<>();
        void agregar(String o,String s,String d){estados.add(o);estados.add(d);transiciones.computeIfAbsent(o,k->new LinkedHashMap<>()).computeIfAbsent(s,k->new LinkedHashSet<>()).add(d);}
        Set<String> destinos(String o,String s){return transiciones.getOrDefault(o,Collections.emptyMap()).getOrDefault(s,Collections.emptySet());}
        Set<String> cierre(Collection<String> entrada){Set<String> r=new LinkedHashSet<>(entrada);Deque<String> q=new ArrayDeque<>(entrada);while(!q.isEmpty())for(String d:destinos(q.remove(),""))if(r.add(d))q.add(d);return r;}
        public Evaluacion evaluar(String cadena){
            comprobarCancelacion();limitarCadena(cadena);List<String> pasos=new ArrayList<>();Set<String> actuales=cierre(Collections.singleton(inicial));pasos.add("Inicio: "+actuales);
            for(String s:simbolos(cadena)){
                if(!alfabeto.contains(s)){pasos.add("Simbolo fuera del alfabeto: "+s);return new Evaluacion(false,pasos);}
                Set<String> sig=new LinkedHashSet<>();for(String q:actuales)sig.addAll(destinos(q,s));actuales=cierre(sig);pasos.add("con '"+s+"': "+actuales);
            }
            return new Evaluacion(!Collections.disjoint(actuales,finales),pasos);
        }
        public Automata determinizar(){
            Automata d=new Automata();d.determinista=true;d.alfabeto.addAll(alfabeto);
            Map<Set<String>,String> ids=new LinkedHashMap<>();Deque<Set<String>> pendientes=new ArrayDeque<>();
            Set<String> inicio=cierre(Collections.singleton(inicial));ids.put(inicio,"d0");pendientes.add(inicio);d.inicial="d0";
            while(!pendientes.isEmpty()){
                comprobarCancelacion();
                Set<String> grupo=pendientes.remove();String id=ids.get(grupo);d.estados.add(id);if(!Collections.disjoint(grupo,finales))d.finales.add(id);
                for(String s:alfabeto){Set<String> sig=new LinkedHashSet<>();for(String q:grupo)sig.addAll(destinos(q,s));sig=cierre(sig);
                    if(!ids.containsKey(sig)){if(ids.size()>=2048)throw new IllegalArgumentException("Determinizacion excede el limite de 2048 estados.");ids.put(sig,"d"+ids.size());pendientes.add(sig);}
                    d.agregar(id,s,ids.get(sig));
                }
            }return d;
        }
        public Automata minimizar(){
            Automata d=determinizar();List<Set<String>> grupos=new ArrayList<>();Set<String> no=new LinkedHashSet<>(d.estados);no.removeAll(d.finales);
            if(!no.isEmpty())grupos.add(no);if(!d.finales.isEmpty())grupos.add(new LinkedHashSet<>(d.finales));
            boolean cambio=true;
            while(cambio){comprobarCancelacion();List<Set<String>> nuevos=new ArrayList<>();for(Set<String> g:grupos){Map<List<Integer>,Set<String>> partes=new LinkedHashMap<>();for(String q:g){List<Integer> firma=new ArrayList<>();for(String s:d.alfabeto)firma.add(grupo(grupos,d.destinos(q,s).iterator().next()));partes.computeIfAbsent(firma,k->new LinkedHashSet<>()).add(q);}nuevos.addAll(partes.values());}cambio=nuevos.size()!=grupos.size();grupos=nuevos;}
            Automata m=new Automata();m.determinista=true;m.alfabeto.addAll(d.alfabeto);m.inicial="m"+grupo(grupos,d.inicial);
            for(int k=0;k<grupos.size();k++){String id="m"+k,q=grupos.get(k).iterator().next();m.estados.add(id);if(!Collections.disjoint(grupos.get(k),d.finales))m.finales.add(id);for(String s:d.alfabeto)m.agregar(id,s,"m"+grupo(grupos,d.destinos(q,s).iterator().next()));}return m;
        }
        private int grupo(List<Set<String>> grupos,String q){for(int k=0;k<grupos.size();k++)if(grupos.get(k).contains(q))return k;throw new IllegalStateException("Estado sin particion");}
        public String toString(){StringBuilder s=new StringBuilder(determinista?"AFD\n":"AFND\n");s.append("Alfabeto: ").append(alfabeto).append("\nEstados: ").append(estados).append("\nInicial: ").append(inicial).append("\nFinales: ").append(finales).append("\nTransiciones:\n");for(String q:estados)for(Map.Entry<String,Set<String>> e:transiciones.getOrDefault(q,Collections.emptyMap()).entrySet())s.append(q).append(" con ").append(e.getKey().isEmpty()?"epsilon":"'"+e.getKey()+"'").append(" -> ").append(e.getValue()).append('\n');return s.toString();}
    }
    public static final class Modelo {
        public final String nombre,tipo;
        final SintaxisSemantica.Modelo datos;
        public final Automata automata;
        Modelo(SintaxisSemantica.Nodo n,Set<String> alfabeto){nombre=n.nombre;tipo=n.tipo.nombre;datos=n.modelo;automata=tipo.equals("gramatica")?null:tipo.equals("er")?new Regex(datos.patron).compilar():crear(datos,tipo.equals("afd"));if(automata!=null){automata.alfabeto.clear();automata.alfabeto.addAll(alfabeto);}}
        public Evaluacion evaluar(String cadena){return automata==null?reconocer(datos,cadena):automata.evaluar(cadena);}
        public String descripcion(){return automata==null?"Gramatica "+nombre+"\nNo terminales: "+imagenes(datos.estados)+"\nTerminales: "+imagenes(datos.terminales)+"\nInicial: "+datos.inicial.image:automata.toString();}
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
        if(!i.sintaxisCorrecta||i.semantico==null||!i.semantico.correcto)throw new IllegalArgumentException("Corrige las tres fases antes de operar modelos.");
        List<Modelo> r=new ArrayList<>();Map<String,Set<String>> alfabetos=new HashMap<>();Set<String> constantes=new HashSet<>();
        Set<String> funcionesUsuario=new HashSet<>();SintaxisSemantica.Nodo programa=new SintaxisSemantica(i.tokens).programa();for(SintaxisSemantica.Nodo n:programa.hijos)if(n.clase.equals("funcion"))funcionesUsuario.add(n.nombre);
        for(SintaxisSemantica.Nodo n:programa.hijos){
            if(!n.clase.equals("funcion")&&cambiaAlfabetos(n,funcionesUsuario))alfabetos.keySet().retainAll(constantes);
            if(n.clase.equals("declaracion")&&n.tipo.nombre.equals("alfabeto")){Set<String> a=n.hijos.isEmpty()?null:alfabeto(n.hijos.get(0),alfabetos);if(a!=null)alfabetos.put(n.nombre,a);if(n.constante)constantes.add(n.nombre);}
            if(n.clase.equals("asignacion")&&n.hijos.get(0).clase.equals("id")){String id=n.hijos.get(0).nombre;Set<String> a=alfabeto(n.hijos.get(1),alfabetos);alfabetos.remove(id);if(a!=null)alfabetos.put(id,a);}
            if(n.clase.equals("modelo")){
                Set<String> a=n.modelo.alfabeto==null?Collections.emptySet():alfabetos.get(n.modelo.alfabeto.image);
                if(a==null)throw new IllegalArgumentException("El modelo "+n.nombre+" tiene un alfabeto dinamico. El laboratorio requiere un alfabeto literal o una combinacion conocida de alfabetos.");
                r.add(new Modelo(n,a));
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
        Regex(List<Token> ts){this.ts=ts;if(ts.size()>512)throw new IllegalArgumentException("ER demasiado grande para operar (512 tokens).");}
        String nuevo(){String q="r"+(estado++);a.estados.add(q);return q;}
        String actual(){return pos>=ts.size()?"":ts.get(pos).image;}
        boolean aceptar(String s){if(actual().equals(s)){pos++;return true;}return false;}
        Automata compilar(){String[] f=alternativa();a.inicial=f[0];a.finales.add(f[1]);return a;}
        String[] alternativa(){String[] f=concat();while(aceptar("|")){String[] g=concat();String ini=nuevo(),fin=nuevo();a.agregar(ini,"",f[0]);a.agregar(ini,"",g[0]);a.agregar(f[1],"",fin);a.agregar(g[1],"",fin);f=new String[]{ini,fin};}return f;}
        String[] concat(){String[] f=cierre();while(!actual().isEmpty()&&!actual().equals("|")&&!actual().equals(")")){String[] g=cierre();a.agregar(f[1],"",g[0]);f=new String[]{f[0],g[1]};}return f;}
        String[] cierre(){String[] f;if(aceptar("(")){f=alternativa();if(!aceptar(")"))throw new IllegalArgumentException("ER sin cierre");}else{String s=ts.get(pos++).image;String ini=nuevo(),fin=nuevo();if(!s.equals("vacio")){s=s.equals("epsilon")?"":literal(s);if(!s.isEmpty())a.alfabeto.add(s);a.agregar(ini,s,fin);}f=new String[]{ini,fin};}if(aceptar("*")){String ini=nuevo(),fin=nuevo();a.agregar(ini,"",f[0]);a.agregar(ini,"",fin);a.agregar(f[1],"",f[0]);a.agregar(f[1],"",fin);f=new String[]{ini,fin};}return f;}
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
    private static Evaluacion reconocer(SintaxisSemantica.Modelo m,String cadena){
        limitarCadena(cadena);List<String> entrada=simbolos(cadena);List<Regla> rs=new ArrayList<>();rs.add(new Regla("@inicio",Arrays.asList(m.inicial.image)));
        Set<String> nts=new HashSet<>(imagenes(m.estados));
        for(SintaxisSemantica.Produccion p:m.producciones)for(List<Token> alt:p.alternativas){List<String> der=new ArrayList<>();for(Token t:alt)if(!t.image.equals("epsilon"))der.add(t.image);rs.add(new Regla(p.izquierda.image,der));}
        List<Set<Item>> chart=new ArrayList<>();for(int k=0;k<=entrada.size();k++)chart.add(new LinkedHashSet<>());chart.get(0).add(new Item(0,0,0));long trabajo=0;
        for(int k=0;k<=entrada.size();k++){
            Set<Item> c=chart.get(k);boolean cambio=true;
            while(cambio){int antes=c.size();for(Item item:new ArrayList<>(c)){
                comprobarCancelacion();
                if(++trabajo>1000000)throw new IllegalArgumentException("Reconocimiento excede el limite de trabajo; no se concluye aceptacion/rechazo.");
                Regla r=rs.get(item.regla);
                if(item.punto==r.der.size()){
                    for(Item previo:new ArrayList<>(chart.get(item.origen))){if(++trabajo>1000000)throw new IllegalArgumentException("Reconocimiento excede el limite de trabajo; resultado no concluyente.");Regla rp=rs.get(previo.regla);if(previo.punto<rp.der.size()&&rp.der.get(previo.punto).equals(r.izq))c.add(new Item(previo.regla,previo.punto+1,previo.origen));}
                }else{
                    String s=r.der.get(item.punto);
                    if(nts.contains(s)){for(int j=1;j<rs.size();j++){if(++trabajo>1000000)throw new IllegalArgumentException("Reconocimiento excede el limite de trabajo; resultado no concluyente.");if(rs.get(j).izq.equals(s))c.add(new Item(j,0,k));}}
                    else if(k<entrada.size()&&literal(s).equals(entrada.get(k)))chart.get(k+1).add(new Item(item.regla,item.punto+1,item.origen));
                }
            }cambio=c.size()!=antes;}
        }
        List<String> detalle=new ArrayList<>();for(int k=0;k<chart.size();k++)detalle.add("Posicion "+k+": "+chart.get(k).size()+" items Earley");return new Evaluacion(chart.get(entrada.size()).contains(new Item(0,1,0)),detalle);
    }
    static List<String> simbolos(String s){List<String> r=new ArrayList<>();s.codePoints().forEach(cp->r.add(new String(Character.toChars(cp))));return r;}
    static void comprobarCancelacion(){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException("Operacion cancelada");}
    static List<String> imagenes(List<Token> ts){List<String> r=new ArrayList<>();for(Token t:ts)r.add(t.image);return r;}
    static void limitarCadena(String s){if(s.codePointCount(0,s.length())>256)throw new IllegalArgumentException("Maximo 256 simbolos por cadena.");}
    static String literal(String s){
        if(s.length()<2)return s;String x=s.substring(1,s.length()-1);StringBuilder r=new StringBuilder();
        for(int k=0;k<x.length();k++){char c=x.charAt(k);if(c=='\\'){char e=x.charAt(++k);switch(e){case 'n':c='\n';break;case 't':c='\t';break;case 'r':c='\r';break;case 'u':r.append((char)Integer.parseInt(x.substring(k+1,k+5),16));k+=4;continue;default:c=e;}}r.append(c);}return r.toString();
    }
}
