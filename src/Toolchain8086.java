import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Cadena de herramientas 8086 incluida en tools/8086:
 * JWasm (MASM compatible) -> .OBJ OMF, JWlink -> .EXE DOS y DOSBox para ejecutar.
 * Todo el proceso es automatico y devuelve la salida real del programa.
 */
public final class Toolchain8086 {
    public static final class Resultado {
        public boolean correcto;
        public String asm="",obj="",exe="",salida="",detalle="";
        public int codigoSalida=-1;
        boolean estadoDOSDisponible;
        public final List<String> errores=new ArrayList<>();
        public String resumen(){
            StringBuilder s=new StringBuilder();
            if(!asm.isEmpty())s.append("ASM: ").append(asm).append('\n');
            if(!obj.isEmpty())s.append("OBJ: ").append(obj).append('\n');
            if(!exe.isEmpty())s.append("EXE: ").append(exe).append('\n');
            if(!salida.isEmpty())s.append("\n--- SALIDA DEL PROGRAMA ---\n").append(salida);
            if(!detalle.isEmpty())s.append("\n--- HERRAMIENTAS ---\n").append(detalle);
            for(String e:errores)s.append("\nERROR: ").append(e);
            return s.toString();
        }
    }

    private static final String ASM="JWasm.exe",LINK="JWlink.exe",DOSBOX="DOSBox.exe";
    private static final Charset DOS=Charset.forName("IBM437");
    enum Etapa { ENSAMBLAR, ENLAZAR, EJECUTAR }

    private Toolchain8086(){}

    public static Resultado ejecutar(String fuenteAsm,String nombre,String entrada,int timeoutSegundos){
        return procesar(fuenteAsm,nombre,entrada,timeoutSegundos,Etapa.EJECUTAR);
    }
    static Resultado procesar(String fuenteAsm,String nombre,String entrada,int timeoutSegundos,Etapa etapa){
        Resultado r=new Resultado();
        try{
            if(fuenteAsm.isBlank())throw new IllegalArgumentException("No se generó ensamblador válido.");
            Path raiz=raizProyecto();
            Path jwasm=herramienta(raiz,"jwasm",ASM);
            String base=limpiarNombre(nombre);
            Path artefactos=Files.createDirectories(raiz.resolve("build").resolve("8086"));
            Path dir=Files.createTempDirectory(artefactos,base+"_");
            Path asm=dir.resolve(base+".asm");
            Path obj=dir.resolve(base+".obj");
            Path exe=dir.resolve(base+".exe");
            Path log=dir.resolve("herramientas.log");
            Files.writeString(asm,fuenteAsm,StandardCharsets.US_ASCII);
            r.asm=asm.toString();

            // 1) Ensamblado: .ASM -> .OBJ (OMF de 16 bits).
            List<String> cmdAsm=Arrays.asList(jwasm.toString(),"-q","-omf","-Fo"+obj.toString(),asm.toString());
            int e1=ejecutarProceso(cmdAsm,raiz,log,30);
            String log1=leer(log);
            if(e1!=0||!Files.exists(obj)){
                r.correcto=false;r.codigoSalida=e1;
                r.errores.add("JWasm no pudo ensamblar el archivo .ASM.");
                r.detalle="JWasm (codigo "+e1+")\n"+log1;
                return r;
            }
            r.obj=obj.toString();r.detalle="JWasm: correcto";
            if(etapa==Etapa.ENSAMBLAR){r.correcto=true;return r;}

            // 2) Enlazado: .OBJ -> .EXE DOS.
            Path jwlink=herramienta(raiz,"jwlink",LINK);
            List<String> cmdLink=Arrays.asList(jwlink.toString(),"format","dos","file",comillas(obj.toString()),"name",comillas(exe.toString()));
            int e2=ejecutarProceso(cmdLink,raiz,log,30);
            String log2=leer(log);
            if(e2!=0||!Files.exists(exe)){
                r.correcto=false;r.codigoSalida=e2;
                r.errores.add("JWlink no pudo enlazar el archivo .OBJ.");
                r.detalle="JWlink (codigo "+e2+")\n"+log2;
                return r;
            }
            r.exe=exe.toString();r.detalle+="\nJWlink: correcto";
            if(etapa==Etapa.ENLAZAR){r.correcto=true;return r;}

            return ejecutarEnDOS(raiz,dir,base,entrada,timeoutSegundos,r);
        }catch(Exception ex){
            r.correcto=false;r.errores.add(ex.getMessage()==null?ex.toString():ex.getMessage());
            r.detalle+="\nNo se pudo completar el flujo .ASM → .OBJ → .EXE → ejecución.";
            return r;
        }
    }

    /** Montaje independiente para reusar los mismos bytes del EXE sin modificar artefactos previos. */
    static Resultado repetir(Resultado anterior,String entrada,int timeoutSegundos){
        Resultado r=new Resultado();r.asm=anterior.asm;r.obj=anterior.obj;r.exe=anterior.exe;
        try{
            if(r.exe.isEmpty())throw new IllegalArgumentException("No hay un EXE enlazado.");
            Path exe=Path.of(r.exe),raiz=raizProyecto();
            Path dir=Files.createTempDirectory(raiz.resolve("build/8086"),"repetir_");
            Files.copy(exe,dir.resolve(exe.getFileName()));
            r.detalle="EXE reutilizado; no se ensambló ni se enlazó de nuevo.";
            return ejecutarEnDOS(raiz,dir,exe.getFileName().toString().replaceFirst("\\.exe$",""),entrada,timeoutSegundos,r);
        }catch(Exception ex){r.errores.add(ex.getMessage()==null?ex.toString():ex.getMessage());return r;}
    }

    private static Resultado ejecutarEnDOS(Path raiz,Path dir,String base,String entrada,int timeoutSegundos,Resultado r)throws Exception{
            Path conf=dir.resolve("dosbox.conf"),in=dir.resolve("entrada.txt");

            // 3) Ejecucion real en DOSBox, con entrada y salida redirigidas.
            Path dosbox=herramienta(raiz,"dosbox",DOSBOX);
            String datos=(entrada==null?"":entrada).replace("\r\n","\n").replace('\r','\n');
            if(!datos.isEmpty()&&!datos.endsWith("\n"))datos+="\n";
            if(!DOS.newEncoder().canEncode(datos))throw new IllegalArgumentException("La entrada contiene caracteres fuera de CP437.");
            Files.writeString(in,datos.replace("\n","\r\n"),DOS);
            StringBuilder lote=new StringBuilder("@echo off\r\n").append(base).append(".exe < entrada.txt > salida.txt\r\n");
            lote.append("if errorlevel 9 goto FIN\r\n");
            for(int k=8;k>=1;k--)lote.append("if errorlevel ").append(k).append(" goto E").append(k).append("\r\n");
            for(int k=0;k<=8;k++)lote.append(":E").append(k).append("\r\necho ").append(k).append(">status.txt\r\ngoto FIN\r\n");
            Files.writeString(dir.resolve("RUN.BAT"),lote.append(":FIN\r\n").toString(),StandardCharsets.US_ASCII);
            String cfg="[sdl]\nfullscreen=false\n\n[autoexec]\n"
                +"mount c "+comillas(dir.toString())+"\n"
                +"c:\n"
                +"call RUN.BAT\n"
                +"exit\n";
            Files.write(conf,cfg.getBytes(StandardCharsets.ISO_8859_1));
            Path doslog=dir.resolve("dosbox.log");
            List<String> cmdDos=Arrays.asList(dosbox.toString(),"-conf",conf.toString(),"-noconsole");
            Map<String,String> env=new HashMap<>();
            env.put("SDL_VIDEODRIVER","dummy");
            env.put("SDL_AUDIODRIVER","dummy");
            int e3=ejecutarProceso(cmdDos,dir,doslog,Math.max(5,timeoutSegundos),env);
            String log3=leer(doslog);

            Path real=buscarIgnorandoMayusculas(dir,"salida.txt");
            if(real!=null){
                r.salida=Files.readString(real,DOS);
            }
            Path estado=buscarIgnorandoMayusculas(dir,"status.txt");
            String codigo=estado==null?"":leer(estado);
            r.codigoSalida=e3!=0?e3:codigo.matches("[0-8]")?Integer.parseInt(codigo):-1;
            r.estadoDOSDisponible=e3==0&&codigo.matches("[0-8]");
            r.correcto=e3==0&&real!=null&&r.codigoSalida==0;
            if(e3!=0)r.errores.add("DOSBox termino con codigo "+e3+".");
            if(real==null)r.errores.add("El programa no genero salida (revisa el ejecutable o un posible cuelgue).");
            if(r.codigoSalida<0)r.errores.add("El programa no devolvió un estado DOS verificable.");
            if(e3==0&&r.codigoSalida>0)r.errores.add(List.of("","Entero fuera del rango 8086.","Residuo con divisor cero.","Pila insuficiente.","Entrada inválida o agotada.","Cadena superior a 255 bytes.","Índice de arreglo fuera de rango.","repetir requiere una cantidad no negativa.","Reconocimiento inconcluso: se superó el límite de longitud o trabajo del reconocedor de gramáticas.").get(r.codigoSalida));
            r.detalle+="\nDOSBox: codigo "+e3+
                (log3.isEmpty()?"":("\n"+log3));
            return r;
    }

    /** Solo genera .OBJ y .EXE, sin ejecutar (usado por las pruebas). */
    public static Resultado compilar(String fuenteAsm,String nombre){
        return procesar(fuenteAsm,nombre,"",20,Etapa.ENLAZAR);
    }

    // ------------------------------------------------------------------
    // Localizacion de herramientas y procesos.
    // ------------------------------------------------------------------
    static Path raizProyecto() throws Exception {
        String prop=System.getProperty("kleia.home");
        if(prop!=null&&!prop.isEmpty()){
            Path p=Paths.get(prop).toAbsolutePath().normalize();
            if(Files.exists(p.resolve("tools").resolve("8086")))return p;
        }
        Path actual=Paths.get("").toAbsolutePath().normalize();
        for(Path p=actual;p!=null;p=p.getParent()){
            if(Files.exists(p.resolve("tools").resolve("8086").resolve("jwasm").resolve(ASM)))return p;
        }
        try{
            Path cs=Paths.get(Toolchain8086.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path p=Files.isDirectory(cs)?cs:cs.getParent();
            for(Path q=p;q!=null;q=q.getParent())
                if(Files.exists(q.resolve("tools").resolve("8086").resolve("jwasm").resolve(ASM)))return q;
        }catch(Exception ignored){}
        throw new IllegalStateException("No se encontro tools/8086. Ejecuta KLEIA desde la carpeta del proyecto o define -Dkleia.home.");
    }

    static Path herramienta(Path raiz,String carpeta,String exe) throws Exception {
        Path p=raiz.resolve("tools").resolve("8086").resolve(carpeta).resolve(exe);
        if(!Files.exists(p))throw new IllegalStateException("Falta la herramienta "+p+".");
        return p;
    }

    static String limpiarNombre(String n){
        if(n==null||n.trim().isEmpty())return "programa";
        String s=n.trim().replaceAll("[^A-Za-z0-9_]","_");
        if(s.isEmpty())s="programa";
        if(Character.isDigit(s.charAt(0)))s="p_"+s;
        // DOS usa nombres 8.3: el ejecutable debe poder invocarse desde el shell de DOSBox.
        return s.length()>8?s.substring(0,8):s;
    }

    static String comillas(String s){return s.indexOf(' ')>=0?("\""+s+"\""):s;}

    static int ejecutarProceso(List<String> cmd,Path dir,Path log,int timeoutSegundos) throws Exception {
        return ejecutarProceso(cmd,dir,log,timeoutSegundos,Collections.emptyMap());
    }

    static int ejecutarProceso(List<String> cmd,Path dir,Path log,int timeoutSegundos,Map<String,String> env) throws Exception {
        ProcessBuilder pb=new ProcessBuilder(cmd);
        pb.directory(dir.toFile());
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.to(log.toFile()));
        pb.environment().putAll(env);
        Process p=pb.start();
        boolean termino;
        try{termino=p.waitFor(Math.max(1,timeoutSegundos),TimeUnit.SECONDS);}
        catch(InterruptedException ex){p.destroyForcibly();Thread.currentThread().interrupt();throw ex;}
        if(!termino){
            p.destroyForcibly();
            p.waitFor(5,TimeUnit.SECONDS);
            return 124;
        }
        return p.exitValue();
    }

    static String leer(Path p){
        try{
            if(!Files.exists(p))return "";
            byte[] b=Files.readAllBytes(p);
            return new String(b,StandardCharsets.ISO_8859_1).trim();
        }catch(Exception ex){return "";}
    }

    static Path buscarIgnorandoMayusculas(Path dir,String nombre){
        try(DirectoryStream<Path> ds=Files.newDirectoryStream(dir)){
            for(Path p:ds)if(p.getFileName().toString().equalsIgnoreCase(nombre))return p;
        }catch(Exception ignored){}
        return null;
    }
}
