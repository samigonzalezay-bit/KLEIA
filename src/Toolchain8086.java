import java.io.File;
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
        public int codigoSalida;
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

    private Toolchain8086(){}

    public static Resultado ejecutar(String fuenteAsm,String nombre,String entrada,int timeoutSegundos){
        Resultado r=new Resultado();
        try{
            Path raiz=raizProyecto();
            Path jwasm=herramienta(raiz,"jwasm",ASM);
            Path jwlink=herramienta(raiz,"jwlink",LINK);
            Path dosbox=herramienta(raiz,"dosbox",DOSBOX);
            String base=limpiarNombre(nombre);
            Path dir=raiz.resolve("build").resolve("8086").resolve(base+"_"+System.currentTimeMillis());
            Files.createDirectories(dir);
            Path asm=dir.resolve(base+".asm");
            Path obj=dir.resolve(base+".obj");
            Path exe=dir.resolve(base+".exe");
            Path log=dir.resolve("herramientas.log");
            Path conf=dir.resolve("dosbox.conf");
            Path in=dir.resolve("entrada.txt");
            Path out=dir.resolve("salida.txt");
            Files.write(asm,fuenteAsm.getBytes(StandardCharsets.US_ASCII));
            String datos=entrada==null?"":entrada;
            // La entrada de DOS debe terminar en salto de linea; si no, la lectura
            // por consola se queda esperando un Enter que nunca llega.
            if(!datos.isEmpty()&&!datos.endsWith("\n")&&!datos.endsWith("\r"))datos=datos+"\r\n";
            Files.write(in,datos.getBytes(StandardCharsets.ISO_8859_1));
            r.asm=asm.toString();r.obj=obj.toString();r.exe=exe.toString();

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

            // 2) Enlazado: .OBJ -> .EXE DOS.
            List<String> cmdLink=Arrays.asList(jwlink.toString(),"format","dos","file",comillas(obj.toString()),"name",comillas(exe.toString()));
            int e2=ejecutarProceso(cmdLink,raiz,log,30);
            String log2=leer(log);
            if(e2!=0||!Files.exists(exe)){
                r.correcto=false;r.codigoSalida=e2;
                r.errores.add("JWlink no pudo enlazar el archivo .OBJ.");
                r.detalle="JWlink (codigo "+e2+")\n"+log2;
                return r;
            }

            // 3) Ejecucion real en DOSBox, con entrada y salida redirigidas.
            Files.deleteIfExists(out);
            String cfg="[sdl]\nfullscreen=false\n\n[autoexec]\n"
                +"mount c "+comillas(dir.toString())+"\n"
                +"c:\n"
                +base+".exe < entrada.txt > salida.txt\n"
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
                r.salida=new String(Files.readAllBytes(real),StandardCharsets.ISO_8859_1);
            }
            String bajo=r.salida.toLowerCase(Locale.ROOT);
            boolean errorDos=bajo.contains("illegal command")||bajo.contains("bad command")||bajo.contains("file not found");
            r.correcto=e3==0&&real!=null&&!errorDos;
            r.codigoSalida=e3;
            if(e3!=0)r.errores.add("DOSBox termino con codigo "+e3+".");
            if(real==null)r.errores.add("El programa no genero salida (revisa el ejecutable o un posible cuelgue).");
            if(errorDos)r.errores.add("DOSBox no pudo invocar el ejecutable generado.");
            r.detalle="JWasm: correcto\nJWlink: correcto\nDOSBox: codigo "+e3+
                (log3.isEmpty()?"":("\n"+log3));
            return r;
        }catch(Exception ex){
            r.correcto=false;r.errores.add(ex.getMessage()==null?ex.toString():ex.getMessage());
            r.detalle="No se pudo completar el flujo .ASM -> .OBJ -> .EXE -> ejecucion.";
            return r;
        }
    }

    /** Solo genera .OBJ y .EXE, sin ejecutar (usado por las pruebas). */
    public static Resultado compilar(String fuenteAsm,String nombre){
        Resultado r=new Resultado();
        try{
            Path raiz=raizProyecto();
            Path jwasm=herramienta(raiz,"jwasm",ASM);
            Path jwlink=herramienta(raiz,"jwlink",LINK);
            String base=limpiarNombre(nombre);
            Path dir=raiz.resolve("build").resolve("8086").resolve(base+"_"+System.currentTimeMillis());
            Files.createDirectories(dir);
            Path asm=dir.resolve(base+".asm"),obj=dir.resolve(base+".obj"),exe=dir.resolve(base+".exe"),log=dir.resolve("herramientas.log");
            Files.write(asm,fuenteAsm.getBytes(StandardCharsets.US_ASCII));
            r.asm=asm.toString();r.obj=obj.toString();r.exe=exe.toString();
            int e1=ejecutarProceso(Arrays.asList(jwasm.toString(),"-q","-omf","-Fo"+obj.toString(),asm.toString()),raiz,log,30);
            if(e1!=0||!Files.exists(obj)){r.errores.add("Fallo JWasm.");r.detalle=leer(log);return r;}
            int e2=ejecutarProceso(Arrays.asList(jwlink.toString(),"format","dos","file",comillas(obj.toString()),"name",comillas(exe.toString())),raiz,log,30);
            if(e2!=0||!Files.exists(exe)){r.errores.add("Fallo JWlink.");r.detalle=leer(log);return r;}
            r.correcto=true;
            return r;
        }catch(Exception ex){
            r.errores.add(ex.getMessage()==null?ex.toString():ex.getMessage());
            return r;
        }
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
        boolean termino=p.waitFor(Math.max(1,timeoutSegundos),TimeUnit.SECONDS);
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
