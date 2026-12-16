import java.util.*;

/** Servicio compartido por las dos rutas de entrada y la consola. */
public final class OperacionesModelo {
    public static final String[] OPCIONES={"Validar modelo","Probar cadena","Ver transiciones","Convertir a AFND","Determinizar","Minimizar","Generar cadenas"};
    public static final class Resultado {
        public final String codigo,salida;
        public final CodigoIntermedio.Resultado intermedio;
        final ModelosFormales.Modelo modelo;
        final ModelosFormales.Automata original,transformado;
        final ModelosFormales.Evaluacion evaluacion;
        final String cadena, operacion;
        Resultado(String c,String s,CodigoIntermedio.Resultado ir,ModelosFormales.Modelo m,ModelosFormales.Automata original,ModelosFormales.Automata transformado,ModelosFormales.Evaluacion e,String cadena,String operacion){codigo=c;salida=s;intermedio=ir;modelo=m;this.original=original;this.transformado=transformado;evaluacion=e;this.cadena=cadena;this.operacion=operacion;}
    }
    public static Resultado ejecutar(String codigo,String nombre,String operacion,String cadena,int longitud){
        if(codigo.startsWith("\uFEFF"))codigo=codigo.substring(1);
        codigo=codigo.replace("\r\n","\n").replace('\r','\n');
        Analizador.Informe i=Analizador.analizar(codigo);ModelosFormales.Modelo modelo=null;
        var limites=new LinkedHashMap<String,String>();
        for(ModelosFormales.Modelo m:ModelosFormales.cargar(i,limites))if(m.nombre.equals(nombre))modelo=m;
        if(modelo==null)throw new IllegalArgumentException(limites.getOrDefault(nombre,"Modelo declarativo no encontrado: "+nombre));
        String llamada="",salida;
        ModelosFormales.Automata original=modelo.automata, transformado=null;
        ModelosFormales.Evaluacion evaluacion=null;
        switch(operacion){
            case "Validar modelo":salida="MODELO VALIDADO: "+nombre+"\n"+modelo.descripcion();break;
            case "Probar cadena":
                llamada=modelo.tipo.equals("gramatica")?"mostrar(reconocerGramatica("+nombre+", "+citar(cadena)+"));":modelo.tipo.equals("er")?"mostrar(coincideCon("+nombre+", "+citar(cadena)+"));":"explicar(evaluar("+nombre+", "+citar(cadena)+"));";
                evaluacion=modelo.evaluarVisual(cadena);salida=evaluacion.toString();break;
            case "Ver transiciones":
                if(modelo.automata==null)throw new IllegalArgumentException("Una gramatica no tiene tabla de transiciones de automata.");
                llamada=modelo.tipo.equals("er")?"dibujar(aAFND("+nombre+"));":"dibujar("+nombre+");";salida=modelo.automata.toString();break;
            case "Convertir a AFND":
                if(!modelo.tipo.equals("er"))throw new IllegalArgumentException("Convertir a AFND requiere una ER.");
                llamada="dibujar(aAFND("+nombre+"));";salida=modelo.automata.toString();break;
            case "Determinizar":
                if(modelo.automata==null||modelo.tipo.equals("afd"))throw new IllegalArgumentException("Determinizar requiere una ER o AFND.");
                llamada="dibujar(aAFD("+(modelo.tipo.equals("er")?"aAFND("+nombre+")":nombre)+"));";transformado=original.determinizar(true);salida=transformado.toString();break;
            case "Minimizar":
                if(modelo.automata==null)throw new IllegalArgumentException("Minimizar requiere ER, AFD o AFND.");
                String afd=modelo.tipo.equals("afd")?nombre:"aAFD("+(modelo.tipo.equals("er")?"aAFND("+nombre+")":nombre)+")";
                llamada="dibujar(minimizar("+afd+"));";if(!original.determinista)original=original.determinizar(true);transformado=original.minimizar(true);salida=transformado.toString();break;
            case "Generar cadenas":
                if(!modelo.tipo.equals("gramatica")&&!modelo.tipo.equals("er"))throw new IllegalArgumentException("Generar cadenas requiere una ER o gramatica.");
                llamada="mostrar(generar("+nombre+", "+longitud+"));";salida=modelo.generar(longitud);break;
            default:throw new IllegalArgumentException("Operacion no reconocida: "+operacion);
        }
        // Insertar antes de la llave final REAL, no buscar texto (puede haber comentarios).
        String generado=codigo;
        if(!llamada.isEmpty()){
            Token fin=i.tokens.get(i.tokens.size()-2);String[] lineas=codigo.split("\n",-1);int offset=0;
            for(int k=1;k<fin.beginLine;k++)offset+=lineas[k-1].length()+1;
            offset+=fin.beginColumn-1;
            generado=codigo.substring(0,offset)+"\n    "+llamada+"\n"+codigo.substring(offset);
        }
        Analizador.Informe completo=Analizador.analizar(generado);
        CodigoIntermedio.Resultado ir=CodigoIntermedio.generar(completo);
        return new Resultado(generado,salida,ir,modelo,original,transformado,evaluacion,cadena,operacion);
    }
    static String citar(String s){if(s.indexOf('\r')>=0)throw new IllegalArgumentException("El lenguaje no admite retorno de carro dentro de un literal; utiliza salto de linea (\\n).");return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\t","\\t")+"\"";}
}
