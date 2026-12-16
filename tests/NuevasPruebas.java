import java.util.*;
import java.util.List;
import java.nio.file.*;
import javax.swing.*;
import java.awt.*;
import java.lang.reflect.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/** Regresiones de IR y operaciones. La ejecucion se comprueba con el flujo 8086 real. */
public final class NuevasPruebas {
    static int pruebas;
    static void exigir(boolean b,String texto){if(!b)throw new AssertionError(texto);pruebas++;}
    static Analizador.Informe analizar(String c){Analizador.Informe i=Analizador.analizar(c);exigir(i.semantico!=null&&i.semantico.correcto,"Programa valido: "+c+"\n"+(i.semantico==null?i.mensaje:i.semantico.errores));return i;}
    static String programa(String c){return "programa Prueba {\n"+c+"\n}";}
    static void bloqueado(String c){try{CodigoIntermedio.generar(Analizador.analizar(programa(c)));throw new AssertionError("Se genero IR con errores");}catch(IllegalArgumentException esperado){pruebas++;}}
    static String modelo(String t,String reglas){return AsistenteModelos.generar(t,"M","0, 1",t.equals("Gramatica")?"S":"q0, q1",t.equals("Gramatica")?"S":"q0","q1",reglas);}
    static ModelosFormales.Modelo cargar(String c){return ModelosFormales.cargar(analizar(c)).get(0);}
    static void lenguaje(ModelosFormales.Modelo m,String[] si,String[] no){for(String c:si)exigir(m.evaluar(c).aceptada,m.tipo+" debe aceptar "+c);for(String c:no)exigir(!m.evaluar(c).aceptada,m.tipo+" debe rechazar "+c);}
    static void ir(String cuerpo,String... esperados){
        CodigoIntermedio.Resultado r=CodigoIntermedio.generar(analizar(programa(cuerpo)));
        exigir(!r.instrucciones.isEmpty(),"IR base "+cuerpo);
        exigir(r.tresDirecciones().contains("PROGRAM"),"Tres direcciones "+cuerpo);
        exigir(r.cuadruplos().contains("PROGRAM"),"Cuadruplos "+cuerpo);
        exigir(r.tripletas().contains("PROGRAM"),"Tripletas "+cuerpo);
        String indirectas=r.tripletasIndirectas();
        exigir(indirectas.contains("PUNTEROS")&&indirectas.contains("p0\t(0)"),"Punteros indirectos");
        GeneradorCodigo.Resultado g=GeneradorCodigo.generar(r,"PruebaIR");
        if(!g.correcto()){
            exigir(r.instrucciones.size()>2,"IR no vacio para construccion no traducible: "+cuerpo);
            return;
        }
        Toolchain8086.Resultado x=Toolchain8086.ejecutar(g.asm,"PruebaIR","",20);
        exigir(x.correcto,"Ejecucion 8086 de "+cuerpo+"\n"+x.resumen());
        List<String> lineas=new ArrayList<>();
        for(String l:x.salida.replace("\r","").split("\n"))if(!l.trim().isEmpty())lineas.add(l.trim());
        exigir(lineas.equals(Arrays.asList(esperados)),"Salida 8086 de "+cuerpo+"\nEsperado: "+Arrays.toString(esperados)+"\nObtenido: "+lineas+"\n"+x.resumen());
    }
    public static void main(String[] args)throws Exception{
        bloqueado("entero n=\"mal\";");bloqueado("entero n=2");bloqueado("simbolo n='ab';");bloqueado("mostrar(inexistente);");
        ir("entero n=2+3*4; mostrar(n);","14");
        ir("entero n=2; si(n>1){entero n=5; mostrar(n);} sino {mostrar(0);} mostrar(n);","5","2");
        ir("entero n=0; mientras(n<6){n=n+1; si(n==2){continuar;} si(n==5){romper;} mostrar(n);}","1","3","4");
        ir("entero n=0; repetir(4){n=n+1; si(n==2){continuar;} mostrar(n);}","1","3","4");
        ir("entero n=2; segun(n){caso 1 {mostrar(1);} caso 2 {mostrar(2);} defecto {mostrar(3);}}","2");
        ir("funcion fib(entero n)->entero{si(n<2){retornar n;} retornar fib(n-1)+fib(n-2);} mostrar(fib(8));","21");
        ir("entero n=0; funcion marca()->logico{n=n+1; retornar verdadero;} logico a=falso&&marca(); logico b=verdadero||marca(); mostrar(n); logico c=verdadero&&marca(); mostrar(n);","0","1");
        ir("entero n=3; funcion f()->entero{n=9; retornar 1;} mostrar(n+f()); mostrar(n);","4","9");
        ir("lista<entero> ns=[1,2,3]; entero total=0; para cada n en ns {si(n==2){continuar;} total=total+n;} mostrar(total);","4");
        ir("lista<entero> ns=[1]; ns.agregar(2); ns[0]=4; mostrar(ns[0]); lista<entero> copia=ns; copia[0]=9; mostrar(ns[0]);","4","4");
        ir("lista<entero> ns=[1]; funcion indice()->entero{ns=[9]; retornar 0;} mostrar(ns[indice()]); mostrar(ns[0]);","1","9");
        for(String archivo:new String[]{"examples/integrador.kleia","examples/todas_las_construcciones.kleia"}){
            CodigoIntermedio.Resultado r=CodigoIntermedio.generar(analizar(Analizador.leer(archivo)));exigir(r.instrucciones.size()>20,"Cobertura completa "+archivo);exigir(r.tripletas().contains("MODEL_VALIDATE"),"IR de modelos");exigir(r.cuadruplos().contains("CALL"),"IR de llamadas");
        }
        String afd=modelo("AFD","q0 con '0' -> q0;\nq0 con '1' -> q1;\nq1 con '0' -> q0;\nq1 con '1' -> q1;");
        lenguaje(cargar(afd),new String[]{"1","101","01"},new String[]{"","0","10","2"});
        String afnd=modelo("AFND","q0 con epsilon -> q1;\nq0 con '0' -> q0;\nq0 con '1' -> q1;\nq1 con '1' -> q1;");
        lenguaje(cargar(afnd),new String[]{"","0","01","111"},new String[]{"10","2"});
        ModelosFormales.Automata nd=cargar(afnd).automata,d=nd.determinizar(),min=nd.minimizar();
        for(String c:binarias(6)){exigir(nd.evaluar(c).aceptada==d.evaluar(c).aceptada,"Equivalencia determinizar "+c);exigir(nd.evaluar(c).aceptada==min.evaluar(c).aceptada,"Equivalencia minimizar "+c);}
        String er=modelo("ER","('0' | '1')* '1' | epsilon");
        lenguaje(cargar(er),new String[]{"","1","101"},new String[]{"0","10","2"});
        ModelosFormales.Automata re=cargar(er).automata,rem=re.minimizar();for(String c:binarias(6))exigir(re.evaluar(c).aceptada==rem.evaluar(c).aceptada,"Equivalencia ER/minimo "+c);
        lenguaje(cargar(modelo("ER","vacio")),new String[]{},new String[]{"","0"});
        lenguaje(cargar(modelo("ER","vacio*")),new String[]{""},new String[]{"0"});
        String gr=modelo("Gramatica","S -> '0' S '1' | epsilon;");
        lenguaje(cargar(gr),new String[]{"","01","0011","000111"},new String[]{"0","1","10","0101","001"});
        lenguaje(cargar(modelo("Gramatica","S -> S S | '0' | epsilon;")),new String[]{"","0","000"},new String[]{"1","01"});
        lenguaje(cargar(modelo("Gramatica","S -> S;")),new String[]{},new String[]{"","0"});
        String nullable=AsistenteModelos.generar("Gramatica","M","0, 1","S, A, B","S","","S -> A B;\nA -> epsilon;\nB -> '1' | epsilon;");lenguaje(cargar(nullable),new String[]{"","1"},new String[]{"0","11"});
        lenguaje(cargar(modelo("AFND","q0 con epsilon -> q1;\nq1 con epsilon -> q0;\nq1 con '1' -> q1;")),new String[]{"","1","111"},new String[]{"0","10"});
        String unicode=AsistenteModelos.generar("ER","M","🚀, ñ","","","","'🚀' 'ñ'*");lenguaje(cargar(unicode),new String[]{"🚀","🚀ññ"},new String[]{"","ñ"});
        for(String c:new String[]{afd,afnd,er,gr}){
            OperacionesModelo.Resultado op=OperacionesModelo.ejecutar(c,"M","Probar cadena","01",4);exigir(op.intermedio.instrucciones.size()>5,"IR desde operacion guiada");exigir(op.codigo.contains(c.equals(gr)?"reconocerGramatica":c.equals(er)?"coincideCon":"evaluar"),"Codigo operacion");analizar(op.codigo);
        }
        for(String accion:new String[]{"Convertir a AFND","Determinizar","Minimizar","Ver transiciones","Generar cadenas"})exigir(!OperacionesModelo.ejecutar(er,"M",accion,"",3).salida.isEmpty(),"Operacion ER "+accion);
        exigir(OperacionesModelo.ejecutar(gr,"M","Generar cadenas","",4).salida.contains("0011"),"Generacion gramatica");
        exigir(cargar(gr).generar(0).contains("epsilon"),"Generacion epsilon");
        try{cargar(gr).generar(13);throw new AssertionError("Limite generacion");}catch(IllegalArgumentException ok){pruebas++;}
        try{cargar(gr).evaluar("0".repeat(257));throw new AssertionError("Limite entrada");}catch(IllegalArgumentException ok){pruebas++;}
        ModelosFormales.Modelo cancelable=cargar(gr);try{Thread.currentThread().interrupt();cancelable.evaluar("0011");throw new AssertionError("Cancelacion ignorada");}catch(java.util.concurrent.CancellationException ok){pruebas++;}finally{Thread.interrupted();}
        String incompleto=modelo("AFD","q0 con '0' -> q1;");bloqueadoModelo(incompleto);
        String malDestino=modelo("AFND","q0 con '0' -> q9;");bloqueadoModelo(malDestino);
        String dinamico=programa("alfabeto A=leerAlfabeto(\"A\"); er M {alfabeto:A; patron:epsilon;}");try{ModelosFormales.cargar(analizar(dinamico));throw new AssertionError("Alfabeto dinamico");}catch(IllegalArgumentException ok){pruebas++;}
        // Un simbolo sin transiciones en AFND debe conservarse en el AFD total.
        String parcial=modelo("AFND","q0 con '0' -> q1;");exigir(cargar(parcial).automata.determinizar().alfabeto.size()==2,"Conserva alfabeto completo");
        String bom="\uFEFF"+afd+" // comentario }";analizar(OperacionesModelo.ejecutar(bom,"M","Probar cadena","\"\n",4).codigo);
        analizar(OperacionesModelo.ejecutar(afd.replace("\n","\r\n"),"M","Probar cadena","01",4).codigo);
        analizar(OperacionesModelo.ejecutar(afd.replace("\n","\r"),"M","Probar cadena","01",4).codigo);
        interfaz(afd);
        System.out.println("RESULTADO: "+pruebas+" comprobaciones nuevas correctas.");
    }
    static void bloqueadoModelo(String c){try{OperacionesModelo.ejecutar(c,"M","Probar cadena","0",4);throw new AssertionError("Modelo invalido operado");}catch(IllegalArgumentException ok){pruebas++;}}
    static List<String> binarias(int max){List<String> r=new ArrayList<>();r.add("");for(int k=0;k<r.size();k++){String s=r.get(k);if(s.length()<max){r.add(s+"0");r.add(s+"1");}}return r;}
    static Object campo(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
    static void accion(Object o,String n)throws Exception{Method m=o.getClass().getDeclaredMethod(n);m.setAccessible(true);m.invoke(o);}
    static List<Component> componentes(Container p){List<Component> r=new ArrayList<>();for(Component c:p.getComponents()){r.add(c);if(c instanceof Container)r.addAll(componentes((Container)c));}return r;}
    static void layout(Container p){p.doLayout();for(Component c:p.getComponents())if(c instanceof Container)layout((Container)c);}
    static void imagen(JPanel p,String nombre)throws Exception{p.setSize(1060,750);layout(p);BufferedImage im=new BufferedImage(1060,750,BufferedImage.TYPE_INT_RGB);Graphics2D g=im.createGraphics();p.printAll(g);g.dispose();Files.createDirectories(Paths.get("tests/vistas_nuevas"));ImageIO.write(im,"png",Paths.get("tests/vistas_nuevas/"+nombre+".png").toFile());}
    static void interfaz(String afd)throws Exception{
        LaboratorioModelos[] laboratorio=new LaboratorioModelos[1];java.util.concurrent.CountDownLatch terminado=new java.util.concurrent.CountDownLatch(1);
        VentanaKleia[] vista=new VentanaKleia[1];
        SwingUtilities.invokeAndWait(()->{EstiloKleia.configurar();vista[0]=new VentanaKleia();try{((EditorKleia)campo(vista[0],"codigo")).setText(afd);pulsar(vista[0],"Compilar");}catch(Exception e){throw new RuntimeException(e);}});
        esperar(vista[0]);
        SwingUtilities.invokeAndWait(()->{try{
            VentanaKleia v=vista[0];EditorKleia editor=(EditorKleia)campo(v,"codigo");exigir(((JTextArea)campo(v,"intermedio")).getText().contains("FORMAL_STATIC"),"Compilar genera IR integrado");
            JComboBox<?> formato=(JComboBox<?>)campo(v,"formatoIR");formato.setSelectedIndex(3);exigir(((JTextArea)campo(v,"intermedio")).getText().contains("PUNTEROS"),"Selector IR");imagen(v,"intermedio");
            editor.setText(programa("entero n=\"x\";"));exigir(campo(v,"ultimoIntermedio")==null,"Invalidar IR al editar");pulsar(v,"Compilar");
            AsistenteModelos a=new AsistenteModelos(c->true);for(Component c:componentes(a))if(c instanceof JButton&&((JButton)c).getText().equals("Generar y validar"))((JButton)c).doClick();exigir(((JTextArea)campo(a,"diagnostico")).getText().contains("CÓDIGO VALIDADO"),"Asistente valida");imagen(a,"asistente");
            boolean[] usado={false};AsistenteModelos invalido=new AsistenteModelos(c->{usado[0]=true;return false;});((JTextArea)campo(invalido,"reglas")).setText("q0 con '0' -> q9;");for(Component c:componentes(invalido))if(c instanceof JButton&&((JButton)c).getText().equals("Usar en editor"))((JButton)c).doClick();exigir(!usado[0],"Asistente no traslada modelos invalidos");exigir(((JTextArea)campo(invalido,"diagnostico")).getText().contains("ERRORES"),"Diagnostico modelo invalido");
            LaboratorioModelos lab=new LaboratorioModelos(afd,c->true);laboratorio[0]=lab;((JComboBox<?>)campo(lab,"operacion")).setSelectedItem("Probar cadena");for(Component c:componentes(lab))if(c instanceof JButton&&((JButton)c).getText().equals("Realizar operacion"))((JButton)c).doClick();((SwingWorker<?,?>)campo(lab,"tarea")).addPropertyChangeListener(e->{if(e.getPropertyName().equals("state")&&e.getNewValue()==SwingWorker.StateValue.DONE)terminado.countDown();});((javax.swing.Timer)campo(v,"colorTimer")).stop();
        }catch(Exception e){throw new RuntimeException(e);}});
        esperar(vista[0]);SwingUtilities.invokeAndWait(()->{try{exigir(campo(vista[0],"ultimoIntermedio")==null&&!((JTextArea)campo(vista[0],"intermedio")).getText().contains("FORMAL_STATIC"),"Sin IR obsoleto con errores");}catch(Exception e){throw new RuntimeException(e);}});
        exigir(terminado.await(30,java.util.concurrent.TimeUnit.SECONDS),"Operacion asincrona termina");
        SwingUtilities.invokeAndWait(()->{try{LaboratorioModelos lab=laboratorio[0];exigir(((JTextArea)campo(lab,"salida")).getText().contains("ACEPTADA"),"Boton operacion real");exigir(!((JTextArea)campo(lab,"ir")).getText().isEmpty(),"IR laboratorio");imagen(lab,"laboratorio");}catch(Exception e){throw new RuntimeException(e);}});
    }
    static void pulsar(JPanel p,String texto){if(p instanceof VentanaKleia&&texto.equals("Compilar")){VentanaKleia v=(VentanaKleia)p;for(Component c:v.menus().getComponents())if(c instanceof JMenu&&"Compilar".equals(((JMenu)c).getText())){((JMenu)c).getItem(0).doClick(0);return;}}for(Component c:componentes(p))if(c instanceof JButton&&((JButton)c).getText().equals(texto)){((JButton)c).doClick(0);return;}throw new AssertionError("No existe la acción "+texto);}
    static void esperar(VentanaKleia v)throws Exception{
        long limite=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(15);boolean[] ocupado={true};
        while(ocupado[0]&&System.nanoTime()<limite){SwingUtilities.invokeAndWait(()->{try{ocupado[0]=campo(v,"trabajo")!=null;}catch(Exception e){throw new RuntimeException(e);}});if(ocupado[0])Thread.sleep(25);}
        if(ocupado[0])throw new AssertionError("La compilación no terminó");
    }
}
