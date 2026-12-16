import java.util.*;
import java.util.stream.Collectors;

/** Presentación del AST compartido; no reinterpreta el texto ni evalúa expresiones. */
final class ExpresionesKleia {
    static List<SintaxisSemantica.Nodo> listar(Analizador.Informe informe) {
        List<SintaxisSemantica.Nodo> resultado=new ArrayList<>();
        if(informe.arbol!=null) recorrer(informe.arbol,resultado);
        return resultado;
    }
    private static void recorrer(SintaxisSemantica.Nodo n,List<SintaxisSemantica.Nodo> resultado) {
        switch(n.clase){
            case "binaria": case "unaria": case "id": case "literal": case "call":
            case "indice": case "propiedad": case "lista_literal": case "conjunto_literal":
                resultado.add(n);break;
            default: break;
        }
        for(SintaxisSemantica.Nodo h:n.hijos) recorrer(h,resultado);
    }
    static String etiqueta(SintaxisSemantica.Nodo n) {
        switch(n.clase){
            case "call": return "llamada";
            case "indice": return "[]";
            case "lista_literal":return "lista";
            case "conjunto_literal":return n.nombre.equals("mapa")?"mapa":"conjunto";
            case "unaria":return n.nombre+" (unario)";
            default:return n.nombre.isEmpty()?n.token.image:n.nombre;
        }
    }
    static String recorrido(SintaxisSemantica.Nodo n,int orden) {
        return orden(n,orden).stream().map(ExpresionesKleia::etiqueta).collect(Collectors.joining(" "));
    }
    static List<SintaxisSemantica.Nodo> orden(SintaxisSemantica.Nodo n,int orden){List<SintaxisSemantica.Nodo> r=new ArrayList<>();recorrido(n,orden,r);return r;}
    private static void recorrido(SintaxisSemantica.Nodo n,int orden,List<SintaxisSemantica.Nodo> nodos){
        int posicion=orden==0?0:orden==2?n.hijos.size():n.clase.equals("binaria")?1:0;
        for(int k=0;k<=n.hijos.size();k++){
            if(k==posicion)nodos.add(n);
            if(k<n.hijos.size())recorrido(n.hijos.get(k),orden,nodos);
        }
    }
    static String notacion(SintaxisSemantica.Nodo n,int orden){
        List<String> h=n.hijos.stream().map(x->notacion(x,orden)).collect(Collectors.toList());
        String op=etiqueta(n);
        if(orden!=1){
            if(h.isEmpty()&&!n.clase.endsWith("_literal"))return op;
            String operador=n.clase.equals("unaria")?"unario"+n.nombre:op;
            if(orden==0)h.add(0,operador);else h.add(operador);
            return "("+String.join(" ",h)+")";
        }
        switch(n.clase){
            case "binaria":return "("+h.get(0)+" "+op+" "+h.get(1)+")";
            case "unaria":return "("+n.nombre+h.get(0)+")";
            case "call":return h.get(0)+"("+String.join(", ",h.subList(1,h.size()))+")";
            case "indice":return h.get(0)+"["+h.get(1)+"]";
            case "propiedad":return h.get(0)+"."+op;
            case "lista_literal":return "["+String.join(", ",h)+"]";
            case "conjunto_literal":
                if(n.nombre.equals("mapa")){
                    List<String> pares=new ArrayList<>();
                    for(int k=0;k<h.size();k+=2)pares.add(h.get(k)+": "+h.get(k+1));
                    h=pares;
                }
                return "{"+String.join(", ",h)+"}";
            default:return op;
        }
    }
}
