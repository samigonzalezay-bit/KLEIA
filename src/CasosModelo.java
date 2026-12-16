import java.util.*;

/** Pruebas declaradas con modelo y cadena literales. No interpreta el flujo del programa. */
final class CasosModelo {
    final String cadena, detalle;
    final ModelosFormales.Evaluacion evaluacion;
    CasosModelo(String cadena,ModelosFormales.Evaluacion evaluacion,String detalle){this.cadena=cadena;this.evaluacion=evaluacion;this.detalle=detalle;}
    @Override public String toString(){return cadena.isEmpty()?"ε (cadena vacía)":Analizador.visible(cadena);}

    static Map<String,List<CasosModelo>> preparar(Analizador.Informe inf,List<ModelosFormales.Modelo> modelos){
        Map<String,LinkedHashSet<String>> entradas=new LinkedHashMap<>();
        var sem=inf.semantico;Set<Token> referenciasLocales=Collections.newSetFromMap(new IdentityHashMap<>());
        for(var ref:sem.referencias)if(!ref.declaracion.ambito.equals("global"))referenciasLocales.add(ref.token);
        Set<String> nativas=new HashSet<>();for(var s:sem.tablaFunc)nativas.add(s.nombre);
        for(var m:modelos)entradas.put(m.nombre,new LinkedHashSet<>());
        var pendientes=new ArrayDeque<SintaxisSemantica.Nodo>();pendientes.push(inf.arbol);
        while(!pendientes.isEmpty()){
            var n=pendientes.pop();
            if(n.clase.equals("call")&&n.hijos.size()==3){var f=n.hijos.get(0);var a=n.hijos.get(1);var c=n.hijos.get(2);
                if(f.clase.equals("id")&&nativas.contains(f.nombre)&&Set.of("evaluar","coincideCon","reconocerGramatica").contains(f.nombre)&&a.clase.equals("id")&&!referenciasLocales.contains(a.token)&&c.clase.equals("literal")&&c.token.kind==KleiaConstants.LIT_CADENA&&entradas.containsKey(a.nombre))entradas.get(a.nombre).add(ModelosFormales.literal(c.token.image));
            }
            for(int j=n.hijos.size()-1;j>=0;j--)pendientes.push(n.hijos.get(j));
        }
        Map<String,List<CasosModelo>> r=new LinkedHashMap<>();int presupuesto=48;
        for(var m:modelos){var cadenas=entradas.get(m.nombre);if(cadenas.isEmpty())cadenas.add("");var casos=new ArrayList<CasosModelo>();int porModelo=0;
            for(String c:cadenas){ModelosFormales.comprobarCancelacion();boolean preparar=porModelo++<8&&presupuesto-- >0;try{casos.add(preparar?new CasosModelo(c,m.evaluarVisual(c),null):new CasosModelo(c,null,"Vista no precalculada por el límite de preparación; puedes evaluar esta cadena manualmente."));}catch(IllegalArgumentException ex){casos.add(new CasosModelo(c,null,ex.getMessage()));}}
            r.put(m.nombre,List.copyOf(casos));
        }return r;
    }
}
