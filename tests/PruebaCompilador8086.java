import java.nio.file.*;
import java.util.*;

/** Verificación diferencial con los dos binarios DOS, mismos datos y estado de proceso. */
public final class PruebaCompilador8086 {
    static int casos;
    static void comprobar(CodigoIntermedio.Resultado ir,String entrada,int estado,String esperado){
        var opt=Optimizador.optimizar(ir,EnumSet.allOf(Optimizador.Tecnica.class));
        var a=GeneradorCodigo.generar(ir,"Prueba");var b=GeneradorCodigo.conMirilla(GeneradorCodigo.generar(opt.optimizado,"Prueba"));
        exigir(a.correcto()&&b.correcto(),a.errores+" / "+b.errores);
        exigir(a.asm.startsWith("; KLEIA")&&a.asm.contains(".8086\n"),"directiva de CPU");
        var x=Toolchain8086.ejecutar(a.asm,a.programa,entrada,8);
        var y=Toolchain8086.ejecutar(b.asm,b.programa,entrada,8);
        exigir(x.codigoSalida==estado&&y.codigoSalida==estado,x.resumen()+"\n---\n"+y.resumen());
        exigir(x.correcto==(estado==0)&&y.correcto==(estado==0),"estado real incorrecto");
        exigir(x.salida.equals(y.salida)&&x.salida.replace("\r\n","\n").equals(esperado),"salidas: "+x.salida+" / "+y.salida);
        for(var artefacto:List.of(x.asm,x.obj,x.exe,y.asm,y.obj,y.exe))exigir(Files.isRegularFile(Path.of(artefacto)),"falta artefacto");
        casos++;
    }
    static void comprobar(String codigo,String entrada,int estado,String esperado){comprobar(PruebaOptimizacion.ir(codigo),entrada,estado,esperado);}
    public static void main(String[] args)throws Exception{
        var informe=Analizador.analizar(Analizador.leer("examples/unidad4/integrador_8086.kleia"));
        var ir=CodigoIntermedio.generar(informe);
        comprobar(ir,"4",0,"n (0 a 7):\nFactorial: 24\n14\n24\n3\n14\n24\n3\nverdadero\n!\n");
        comprobar(ir,"8",0,"n (0 a 7):\nFuera de dominio\n");
        comprobar("funcion par(entero n)->logico { si(n==0){retornar verdadero;} retornar impar(n-1); } funcion impar(entero n)->logico { si(n==0){retornar falso;} retornar par(n-1); } mostrar(par(10)); mostrar(impar(10));","",0,"verdadero\nfalso\n");
        comprobar("entero n=leerEntero(\"n\"); mostrar(n%-1); mostrar(n);","-32768",0,"n\n0\n-32768\n");
        comprobar("entero n=leerEntero(\"n\"); mostrar(n+1);","32767",1,"n\n");
        comprobar("entero n=leerEntero(\"n\"); mostrar(1%n);","0",2,"n\n");
        comprobar("entero n=leerEntero(\"n\"); repetir(n){mostrar(0);}","-1",7,"n\n");
        comprobar("entero n=leerEntero(\"n\"); mostrar(n);","123abc",4,"n\n");
        comprobar("cadena n=leer(\"n\"); mostrar(aEntero(n));","12 ",4,"n\n");
        comprobar("entero n=leerEntero(\"n\"); mostrar(n);","",4,"n\n");
        comprobar("arreglo<entero> a=[4,5]; entero i=leerEntero(\"índice\"); mostrar(a[i]);","2",6,"índice\n");
        comprobar("si (falso) { arreglo<entero> a=[4,5]; mostrar(a[1]); } mostrar(1);","",0,"1\n");
        comprobar("logico b=leerLogico(\"b\"); cadena s=leer(\"s\"); mostrar(b); mostrar(s);","1\nñ",0,"b\ns\nverdadero\nñ\n");
        comprobar("funcion f(entero x)->entero { retornar f(x+1); } mostrar(f(0));","",3,"");
        comprobar("funcion f(entero x)->entero { entero a=2+3; si(x==0){retornar a;} retornar f(x-1); } mostrar(f(20));","",3,"");
        comprobar("cadena a=leer(\"a\"); mostrar(a+a);","x".repeat(128),5,"a\n");
        comprobar("entero x=leerEntero(\"x\"); funcion avanzar()->entero { x=x+1; retornar x; } mostrar(x+avanzar()); mostrar(x);","5",0,"x\n11\n6\n");
        for(String no:List.of("entero z=32768;","real z=1.5;","lista<entero> z=[1];","arreglo<entero> z=[1]; arreglo<entero> y=z;")){
            var r=GeneradorCodigo.generar(PruebaOptimizacion.ir(no),"Incompatible");exigir(!r.correcto()&&r.asm.isEmpty(),no);
        }
        var asm=GeneradorCodigo.generar(ir,"Integrador");
        exigir(asm.memoria.contains("BP+2")&&asm.memoria.contains("BP-")&&asm.memoria.contains("arreglo<entero>"),"memoria auténtica");
        var obj=Toolchain8086.procesar(asm.asm,asm.programa,"",8,Toolchain8086.Etapa.ENSAMBLAR);
        exigir(obj.correcto&&!obj.obj.isEmpty()&&obj.exe.isEmpty(),obj.resumen());
        var exe=Toolchain8086.compilar(asm.asm,asm.programa);
        exigir(exe.correcto&&Files.size(Path.of(exe.exe))>0,exe.resumen());
        System.out.println("8086: "+casos+" pares ejecutados; diagnósticos, memoria, ASM, OBJ y EXE verificados.");
    }
    static void exigir(boolean b,String s){if(!b)throw new AssertionError(s);}
}
