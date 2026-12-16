import java.util.*;

public final class PruebaOptimizacion {
    static CodigoIntermedio.Resultado ir(String codigo){
        var i=Analizador.analizar("programa P {"+codigo+"}");
        if(i.semantico==null||!i.semantico.correcto)throw new AssertionError(i.mensaje+" "+(i.semantico==null?"":i.semantico.errores));
        return CodigoIntermedio.generar(i);
    }
    static void exigir(boolean ok,String mensaje){if(!ok)throw new AssertionError(mensaje);}
    static boolean tiene(Optimizador.Resultado r,String texto){return r.cambios.stream().anyMatch(x->x.contains(texto));}
    static Optimizador.Resultado opt(CodigoIntermedio.Resultado ir,Optimizador.Tecnica... ts){return Optimizador.optimizar(ir,ts.length==0?Set.of():EnumSet.copyOf(Arrays.asList(ts)));}
    public static void main(String[] args){
        var a=ir("entero x = (2 + 3) * 4; si (verdadero) { mostrar(x); } sino { mostrar(0); }");
        var r=Optimizador.optimizar(a,EnumSet.allOf(Optimizador.Tecnica.class));
        exigir(r.optimizado.instrucciones.size()<a.instrucciones.size(),"reducción real");
        for(String t:List.of("Plegado","Constantes disponibles","copia escalar","sin camino"))exigir(tiene(r,t),t);
        exigir(opt(a).optimizado.instrucciones.equals(a.instrucciones),"técnicas desactivadas");
        for(var b:r.flujoOriginal.bloques)for(var e:b.salidas)exigir(e.destino.entradas.contains(e),"aristas simétricas");
        exigir(a.tripletas().matches("(?s).*IF_FALSE\\t[^\\t]+\\t\\([0-9]+\\).*"),"destino de tripleta");
        var global=ir("entero x=7; logico c=leerLogico(\"c\"); x=7; si(c){ mostrar(0); x=7; } mostrar(x);");
        var g=opt(global,Optimizador.Tecnica.CONSTANTES,Optimizador.Tecnica.GLOBAL);
        exigir(g.optimizado.cuadruplos().contains("PARAM\t7\t"),"hecho en todos los predecesores");
        var ciclos=ir("entero n=leerEntero(\"n\"); mientras(n>0){ repetir(2){mostrar(n*2);} n=n-1; }");
        var c=opt(ciclos,Optimizador.Tecnica.COPIAS,Optimizador.Tecnica.FUERZA,Optimizador.Tecnica.INVARIANTE);
        exigir(c.flujoOriginal.ciclos.size()==2,"ciclos anidados");
        exigir(tiene(c,"Reducción de fuerza"),"reducción de fuerza");
        var mov=opt(ir("entero n=leerEntero(\"n\"); mientras(n>0){ mostrar(123); n=n-1; }"),Optimizador.Tecnica.INVARIANTE);
        exigir(tiene(mov,"preencabezado"),"movimiento de constante");
        exigir(mov.optimizado.tripletas().matches("(?s).*PARAM\\t\\([0-9]+\\).*"),"referencias regeneradas tras mover instrucciones");
        var induccion=opt(ir("entero n=leerEntero(\"n\"); mientras(n>0){ n=n-1; }"));
        exigir(induccion.flujoOriginal.ciclos.get(0).induccion.containsValue("- 1"),"patrón de inducción");
        var comun=opt(ir("entero n=leerEntero(\"n\"); entero a=n+1; entero b=n+1; entero c=b+0; mostrar(c);"),Optimizador.Tecnica.COPIAS,Optimizador.Tecnica.COMUNES,Optimizador.Tecnica.ALGEBRA);
        for(String t:List.of("Copia disponible","Expresión ya calculada","Identidad algebraica"))exigir(tiene(comun,t),t);
        var entre=opt(ir("entero n=leerEntero(\"n\"); logico b=leerLogico(\"b\"); entero a=n+1; si(b){ entero local=0; } entero c=n+1; mostrar(c);"),
            Optimizador.Tecnica.COPIAS,Optimizador.Tecnica.COMUNES,Optimizador.Tecnica.GLOBAL);
        exigir(tiene(entre,"Expresión ya calculada"),"expresión disponible al cruzar la unión");
        var riesgo=Optimizador.optimizar(ir("entero n=leerEntero(\"n\"); entero x=1%n; mostrar(x); entero a=32767+1; mostrar(a);"),EnumSet.allOf(Optimizador.Tecnica.class));
        exigir(riesgo.optimizado.instrucciones.stream().anyMatch(i->i.op.equals("%")),"preserva residuo dinámico");
        exigir(riesgo.optimizado.instrucciones.stream().anyMatch(i->i.op.equals("+")&&i.a.equals("32767")),"preserva error del rango del destino");
        System.out.println("CFG, análisis y optimización: OK");
    }
}
