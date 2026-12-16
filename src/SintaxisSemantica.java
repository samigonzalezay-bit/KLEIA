import java.util.*;

/** Arbol interno para comprobar semantica. Solo recibe tokens ya aceptados por JavaCC. */
final class SintaxisSemantica {
    static final class Tipo {
        final String nombre; final List<Tipo> args;
        Tipo(String nombre, Tipo... args) { this.nombre=nombre; this.args=Arrays.asList(args); }
        @Override public String toString() { return nombre+(args.isEmpty()?"":"<"+join(args)+">"); }
        private String join(List<Tipo> xs) { List<String> ss=new ArrayList<>(); for(Tipo x:xs)ss.add(x.toString()); return String.join(", ",ss); }
        @Override public boolean equals(Object o) { return o instanceof Tipo && nombre.equals(((Tipo)o).nombre) && args.equals(((Tipo)o).args); }
        @Override public int hashCode() { return Objects.hash(nombre,args); }
    }
    static final class Nodo {
        final String clase; final Token token; String nombre=""; Tipo tipo;
        final List<Nodo> hijos=new ArrayList<>(); final List<Nodo> parametros=new ArrayList<>();
        Modelo modelo; boolean constante;
        Token identificador;
        int inicio=-1; int fin=-1; // indices de token que abarcan el nodo [inicio, fin)
        Nodo(String c,Token t) { clase=c; token=t; }
        Nodo add(Nodo n) { hijos.add(n); return this; }
    }
    static final class Transicion {
        Token origen, simbolo; final List<Token> destinos=new ArrayList<>();
    }
    static final class Produccion {
        Token izquierda; final List<List<Token>> alternativas=new ArrayList<>();
    }
    static final class Modelo {
        Token alfabeto, inicial; final List<Token> estados=new ArrayList<>(), finales=new ArrayList<>(), terminales=new ArrayList<>(), patron=new ArrayList<>();
        final List<Transicion> transiciones=new ArrayList<>(); final List<Produccion> producciones=new ArrayList<>();
    }
    private final List<Token> ts; private int i;
    SintaxisSemantica(List<Token> tokens) { ts=tokens; }
    private Token actual() { return ts.get(Math.min(i,ts.size()-1)); }
    private String texto() { return actual().image; }
    private Token take() { Token t=actual(); i++; return t; }
    private boolean es(String s) { return texto().equals(s); }
    private boolean acepta(String s) { if(es(s)){take(); return true;} return false; }
    private Token exigir(String s) { if(!es(s))throw new IllegalStateException("Se esperaba "+s+" en linea "+actual().beginLine); return take(); }
    private static final Set<String> TIPOS=Set.of("entero","real","logico","simbolo","cadena","alfabeto","estado","er","afd","afnd","gramatica","resultado","arreglo","lista","conjunto","mapa","pila","cola");
    private boolean tipoInicio() { return TIPOS.contains(texto()); }
    static boolean esTipo(String nombre){return TIPOS.contains(nombre)||nombre.equals("vacio");}
    Tipo tipo() {
        String n=take().image;
        if(acepta("<")){ Tipo a=tipo(); if(acepta(",")){Tipo b=tipo(); exigir(">");return new Tipo(n,a,b);} exigir(">");return new Tipo(n,a); }
        return new Tipo(n);
    }
    Nodo programa() {
        Nodo n=new Nodo("programa",exigir("programa")); n.nombre=take().image; exigir("{");
        n.inicio=0;
        while(!es("}")) {
            int i0=i;
            Nodo e;
            if(es("funcion"))e=funcion();
            else if(Arrays.asList("er","afd","afnd","gramatica").contains(texto()) && i+2<ts.size() && ts.get(i+2).image.equals("{")) e=modelo();
            else e=sentencia();
            e.inicio=i0; e.fin=i; // i queda en la posicion del token que sigue al final del elemento
            n.add(e);
        }
        exigir("}"); n.fin=i; return n;
    }
    /** Tipo de elemento segun su posicion: declaracion, modelo formal o instruccion. */
    String categoria(Nodo n){
        if(n.clase.equals("funcion"))return "FUNCION";
        if(n.clase.equals("modelo"))return "MODELO";
        if(n.clase.equals("declaracion")||n.clase.equals("asignacion"))return "DECLARACION";
        if(n.clase.equals("si")||n.clase.equals("mientras")||n.clase.equals("repetir")||n.clase.equals("para")||n.clase.equals("segun")||n.clase.equals("retornar")||n.clase.equals("romper")||n.clase.equals("continuar")||n.clase.equals("llamada"))return "INSTRUCCION";
        return n.clase;
    }
    /** Rango legible del elemento dentro del programa: nombre [inicio-fu fin] clase. */
    String rango(Nodo n,java.util.List<Token> ts){
        int idx = n.fin>0 ? n.fin-1 : Math.min(n.fin<0?ts.size()-1:n.fin, ts.size()-1);
        Token a=n.token, b=ts.get(Math.min(idx,ts.size()-1));
        String categoria=categoria(n);
        return n.nombre+" ["+a.beginLine+":"+a.beginColumn+" - "+b.beginLine+":"+b.beginColumn+"] "
            +categoria+(categoria.equals(n.clase)?"":" ("+n.clase+")");
    }
    private Nodo funcion() {
        Nodo n=new Nodo("funcion",take()); n.identificador=take();n.nombre=n.identificador.image; exigir("(");
        if(!es(")"))do {int inicio=i;Token t=actual(); Nodo p=new Nodo("parametro",t); p.tipo=tipo();p.identificador=take();p.nombre=p.identificador.image;n.parametros.add(rangoExpr(p,inicio));}while(acepta(","));
        exigir(")");exigir("->");n.tipo=tipo();n.add(bloque());return n;
    }
    private Nodo bloque() { int inicio=i;Nodo b=new Nodo("bloque",exigir("{"));while(!es("}"))b.add(sentencia());exigir("}");return rangoExpr(b,inicio); }
    private Nodo sentencia() {
        int inicio=i;return rangoExpr(sentenciaInterna(),inicio);
    }
    private Nodo sentenciaInterna() {
        Token t=actual();
        if(es("constante") || (tipoInicio() && !(es("pila")||es("cola")) ) || (tipoInicio() && i+1<ts.size() && ts.get(i+1).image.equals("<"))) {
            Nodo n=new Nodo("declaracion",t);n.constante=acepta("constante"); n.tipo=tipo();n.identificador=take();n.nombre=n.identificador.image;
            if(acepta("="))n.add(expr());exigir(";");return n;
        }
        if(acepta("si")){Nodo n=new Nodo("si",t);exigir("(");n.add(expr());exigir(")");n.add(bloque());if(acepta("sino"))n.add(bloque());return n;}
        if(acepta("mientras")||acepta("repetir")){Nodo n=new Nodo(t.image,t);exigir("(");n.add(expr());exigir(")");n.add(bloque());return n;}
        if(acepta("para")){Nodo n=new Nodo("para",t);exigir("cada");n.identificador=take();n.nombre=n.identificador.image;exigir("en");n.add(expr());n.add(bloque());return n;}
        if(acepta("segun")){
            Nodo n=new Nodo("segun",t);exigir("(");n.add(expr());exigir(")");exigir("{");
            while(acepta("caso")){int inicio=i-1;Nodo c=new Nodo("caso",ts.get(inicio));c.add(expr());c.add(bloque());n.add(rangoExpr(c,inicio));}
            if(acepta("defecto")){int inicio=i-1;n.add(rangoExpr(new Nodo("defecto",ts.get(inicio)).add(bloque()),inicio));}exigir("}");return n;
        }
        if(acepta("retornar")){Nodo n=new Nodo("retornar",t);if(!es(";"))n.add(expr());exigir(";");return n;}
        if(acepta("romper")||acepta("continuar")){exigir(";");return new Nodo(t.image,t);}
        Nodo e=expr();
        if(acepta("=")){Nodo n=new Nodo("asignacion",t).add(e).add(expr());exigir(";");return n;}
        exigir(";");return new Nodo("llamada",t).add(e);
    }
    private Nodo rangoExpr(Nodo n,int inicio){n.inicio=inicio;n.fin=i;return n;}
    private Nodo expr(){return binario(0);}
    private static final String[][] OPS={{"||"},{"&&"},{"==","!=","<","<=",">",">="},{"+","-"},{"*","/","%"}};
    private Nodo binario(int nivel) {
        if(nivel==OPS.length)return unaria();
        int inicio=i;Nodo n=binario(nivel+1);
        while(Arrays.asList(OPS[nivel]).contains(texto())) {Token op=take(); Nodo b=new Nodo("binaria",op);b.nombre=op.image;b.add(n).add(binario(nivel+1));n=rangoExpr(b,inicio);}
        return n;
    }
    private Nodo unaria() {
        int inicio=i;
        if(es("!")||es("+")||es("-")){Token op=take();Nodo n=new Nodo("unaria",op);n.nombre=op.image;return rangoExpr(n.add(unaria()),inicio);}
        Nodo n=rangoExpr(primaria(),inicio);
        while(true){
            if(acepta("(")){Nodo c=new Nodo("call",n.token).add(n);if(!es(")"))do{c.add(expr());}while(acepta(","));exigir(")");n=c;}
            else if(acepta("[")){Nodo x=new Nodo("indice",n.token).add(n).add(expr());exigir("]");n=x;}
            else if(acepta(".")){Token id=take();Nodo x=new Nodo("propiedad",id).add(n);x.nombre=id.image;n=x;}
            else break;
            rangoExpr(n,inicio);
        }
        return n;
    }
    private Nodo primaria() {
        Token t=take();
        if(t.image.equals("(")){Nodo n=expr();exigir(")");return n;}
        if(t.image.equals("[")){Nodo n=new Nodo("lista_literal",t);if(!es("]"))do{n.add(expr());}while(acepta(","));exigir("]");return n;}
        if(t.image.equals("{")){
            Nodo n=new Nodo("conjunto_literal",t);
            if(!es("}")){n.add(expr());if(acepta(":")){n.nombre="mapa";n.add(expr());while(acepta(",")){n.add(expr());exigir(":");n.add(expr());}}
                else while(acepta(","))n.add(expr());}
            exigir("}");return n;
        }
        if(t.kind==KleiaConstants.ID || t.image.equals("pila") || t.image.equals("cola")){Nodo n=new Nodo("id",t);n.nombre=t.image;return n;}
        return new Nodo("literal",t);
    }
    private List<Token> conjunto(){exigir("{");List<Token> r=new ArrayList<>();if(!es("}"))do{r.add(take());}while(acepta(","));exigir("}");return r;}
    private Nodo modelo() {
        Token t=take();Nodo n=new Nodo("modelo",t);n.tipo=new Tipo(t.image);n.identificador=take();n.nombre=n.identificador.image;Modelo m=new Modelo();n.modelo=m;exigir("{");
        if(t.image.equals("gramatica")){
            exigir("terminales");exigir(":");m.terminales.addAll(conjunto());exigir(";");
            exigir("no_terminales");exigir(":");m.estados.addAll(conjunto());exigir(";");
            exigir("inicio");exigir(":");m.inicial=take();exigir(";");exigir("producciones");exigir("{");
            while(!es("}")){Produccion p=new Produccion();p.izquierda=take();exigir("->");do{List<Token> a=new ArrayList<>();while(!es("|")&&!es(";"))a.add(take());p.alternativas.add(a);}while(acepta("|"));exigir(";");m.producciones.add(p);}exigir("}");
        }else{
            exigir("alfabeto");exigir(":");m.alfabeto=take();exigir(";");
            if(t.image.equals("er")){exigir("patron");exigir(":");while(!es(";"))m.patron.add(take());exigir(";");}
            else{
                exigir("estados");exigir(":");m.estados.addAll(conjunto());exigir(";");
                exigir("inicial");exigir(":");m.inicial=take();exigir(";");
                exigir("finales");exigir(":");m.finales.addAll(conjunto());exigir(";");exigir("transiciones");exigir("{");
                while(!es("}")){Transicion tr=new Transicion();tr.origen=take();exigir("con");tr.simbolo=take();exigir("->");if(es("{"))tr.destinos.addAll(conjunto());else tr.destinos.add(take());exigir(";");m.transiciones.add(tr);}exigir("}");
            }
        }
        exigir("}");return n;
    }
}
