import java.util.*;
import java.nio.file.*;

/** Contrasta el algoritmo Java con dos binarios DOS; cada binario se enlaza una sola vez. */
public final class PruebaReconocimiento8086 {
    private static int aprobadas;
    private static void exigir(boolean ok,String texto){if(!ok)throw new AssertionError(texto);aprobadas++;}
    private static String fuente(String archivo)throws Exception{return Analizador.leer("examples/redisenio/"+archivo+".kleia");}
    private static Analizador.Informe analizar(String fuente){var i=Analizador.analizar(fuente);exigir(i.semantico!=null&&i.semantico.correcto,i.mensaje+" "+(i.semantico==null?"":i.semantico.errores));return i;}
    private static String montar(String fuente){int corte=fuente.indexOf("    explicar(");if(corte<0)corte=fuente.indexOf("    mostrar(");return corte<0?fuente:fuente.substring(0,corte)+"}\n";}
    private static Toolchain8086.Resultado enlazar(CodigoIntermedio.Resultado ir,String nombre){
        var a=GeneradorCodigo.generar(ir,nombre);exigir(a.correcto(),a.errores.toString());
        var r=Toolchain8086.compilar(a.asm,a.programa);exigir(r.correcto,r.resumen());return r;
    }
    private static void caso(String fuente,boolean glc,String... entradas)throws Exception{
        var i=analizar(fuente);var m=ModelosFormales.cargar(i).get(0);var ir=CodigoIntermedio.generar8086(i);
        exigir(ir.tresDirecciones().contains("LOAD_INDEX")&&ir.tripletas().contains("IF_FALSE")&&ir.cuadruplos().contains("DATA_WORDS"),"TAC de "+m.nombre);
        var opt=Optimizador.optimizar(ir,EnumSet.allOf(Optimizador.Tecnica.class));
        exigir(opt.flujoOriginal.bloques.size()>5&&!opt.flujoOriginal.ciclos.isEmpty(),"CFG del reconocedor");
        for(var version:List.of(ir,opt.optimizado)){
            var exe=enlazar(version,i.arbol.nombre);byte[] bytes=Files.readAllBytes(Path.of(exe.exe));
            for(String s:entradas){
                var r=Toolchain8086.repetir(exe,s+"\n",20);boolean java=m.evaluar(s).aceptada;
                exigir(r.correcto&&r.salida.lines().anyMatch(x->x.equals(java?"ACEPTADA":"RECHAZADA")),m.nombre+" / "+s+" / Java="+java+" / "+r.resumen());
                System.out.println(m.nombre+" | "+(version==ir?"original":"optimizado")+" | «"+s+"» | "+(java?"ACEPTADA":"RECHAZADA")+" | DOS="+r.codigoSalida);
            }
            exigir(Arrays.equals(bytes,Files.readAllBytes(Path.of(exe.exe))),"el EXE cambió");
            if(glc){var r=Toolchain8086.repetir(exe,"a".repeat(25)+"\n",20);exigir(r.codigoSalida==8&&!r.correcto&&!r.salida.contains("RECHAZADA"),r.resumen());}
        }
    }
    public static void main(String[] args)throws Exception{
        caso(fuente("afd_dos"),false,"101","110","","102");
        caso(montar(fuente("afnd")),false,"01","1","","0001");
        caso(montar(fuente("er")),false,"001","110","","1");
        caso(fuente("gramatica_dos"),true,"aabb","aab","","ab","ax");
        var i=analizar(fuente("multiples").replace("real z = (y - 1) / 4;","mostrar(y);"));
        var ir=CodigoIntermedio.generar8086(i);var opt=Optimizador.optimizar(ir,EnumSet.allOf(Optimizador.Tecnica.class));
        for(var v:List.of(ir,opt.optimizado)){
            var r=Toolchain8086.repetir(enlazar(v,"Multiples"),"",20);
            exigir(r.correcto&&r.salida.replace("\r","").equals("11\nACEPTADA\nRECHAZADA\nACEPTADA\nverdadero\nverdadero\nverdadero\nverdadero\n"),r.resumen());
        }
        System.out.println("RESULTADO: "+aprobadas+" comprobaciones aprobadas.");
    }
}
