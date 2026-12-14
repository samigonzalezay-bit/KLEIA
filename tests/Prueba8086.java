import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Prueba de integracion de las fases finales: analisis -> T.S. -> TAC -> ASM -> OBJ/EXE -> ejecucion. */
public final class Prueba8086 {
    public static void main(String[] args) throws Exception {
        if(args.length<1){System.err.println("Uso: Prueba8086 archivo.kleia [entrada] [--solo-asm]");System.exit(2);}
        String archivo=args[0];
        String entrada=args.length>1?args[1]:"";
        boolean soloAsm=args.length>2&&args[2].equals("--solo-asm");
        String codigo=new String(Files.readAllBytes(Paths.get(archivo)),StandardCharsets.UTF_8);
        Analizador.Informe i=Analizador.analizar(codigo);
        System.out.println(i.mensaje);
        if(i.semantico==null||!i.semantico.correcto){
            System.out.println("SEMANTICA RECHAZADA");
            if(i.semantico!=null)for(String e:i.semantico.errores)System.out.println(e);
            System.exit(1);
        }
        System.out.println("TABLA DE SIMBOLOS (IDENTIFICADORES)");
        for(AnalizadorSemantico.Simbolo s:i.semantico.tablaId)
            System.out.println(s.nombre+"\t"+s.tipo+"\t"+s.categoria+"\t"+s.ambito+"\t"+s.linea);
        CodigoIntermedio.Resultado ir=CodigoIntermedio.generar(i);
        System.out.println("\nCODIGO INTERMEDIO (CUADRUPLOS)");
        System.out.println(ir.tablaCuadruplos());
        String nombre=archivo.replace('\\','/');
        nombre=nombre.substring(nombre.lastIndexOf('/')+1).replace(".kleia","");
        GeneradorCodigo.Resultado asm=GeneradorCodigo.generar(ir,nombre);
        System.out.println("\nGENERACION 8086: "+(asm.correcto()?"CORRECTA":"CON ERRORES"));
        for(String e:asm.errores)System.out.println("ERROR: "+e);
        if(!asm.correcto())System.exit(1);
        if(soloAsm){
            System.out.println("\n"+asm.asm);
            return;
        }
        Toolchain8086.Resultado r=Toolchain8086.ejecutar(asm.asm,nombre,entrada,20);
        System.out.println("\n"+r.resumen());
        System.out.println("\nRESULTADO FINAL: "+(r.correcto?"CORRECTO":"FALLIDO"));
        if(!r.correcto)System.exit(1);
    }
}
