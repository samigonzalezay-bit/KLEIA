import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Regresión en escritorio real: mide lienzos y captura los píxeles visibles, no la exportación PNG. */
public final class PruebaGraficos1366 {
    static Robot robot;
    static JFrame frame;
    static VentanaKleia v;
    static JTabbedPane nav;
    static EditorKleia editor;
    static Path destino;
    static final int CIAN=EstiloKleia.AZUL.getRGB();
    static void edt(PruebaPanelIntegrado.Accion a)throws Exception{PruebaPanelIntegrado.edt(a);robot.waitForIdle();}
    static void exigir(boolean ok,String m){PruebaPanelIntegrado.exigir(ok,m);}
    static <T extends Component> java.util.List<T> visibles(Container c,Class<T> tipo){
        return PruebaPanelIntegrado.buscar(c,tipo).stream().filter(Component::isShowing).collect(java.util.stream.Collectors.toList());
    }
    static JButton boton(String s){return visibles(v,JButton.class).stream().filter(b->s.equals(b.getText())).findFirst().orElseThrow(()->new AssertionError(s));}
    static void clic(String s)throws Exception{edt(()->{var b=boton(s);exigir(b.isEnabled(),s+" desactivado");b.doClick(0);});}
    static void tab(String s)throws Exception{edt(()->{var t=visibles(v,JTabbedPane.class).stream().filter(p->p.indexOfTab(s)>=0).findFirst().orElseThrow(()->new AssertionError(s));t.setSelectedIndex(t.indexOfTab(s));});}
    static void compilar(String fuente)throws Exception{edt(()->{editor.setText(fuente);NuevasPruebas.pulsar(v,"Compilar");});PruebaVistas.esperar(v);robot.waitForIdle();}
    static void vista(String s)throws Exception{edt(()->v.seleccionar(s));}
    static void ejercicio(String s)throws Exception{vista("Ejercicios");edt(()->PruebaPanelIntegrado.ejercicio((Container)nav.getSelectedComponent(),s));}
    static int contar(BufferedImage img, Color c){return contar(img,c,110);}
    /** Cuenta píxeles cercanos al color: el lienzo es vectorial con antialias, no colores planos. */
    static int contar(BufferedImage img, Color c, int tolerancia){int n=0,tr=c.getRed(),tg=c.getGreen(),tb=c.getBlue();
        for(int y=0;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++){int px=img.getRGB(x,y);int dr=Math.abs(((px>>16)&255)-tr),dg=Math.abs(((px>>8)&255)-tg),db=Math.abs((px&255)-tb);if(dr+dg+db<=tolerancia)n++;}return n;}
    static java.util.List<DiagramaKleia> examinar(String nombre,int cantidad,boolean resaltado)throws Exception{
        @SuppressWarnings("unchecked") java.util.List<DiagramaKleia>[] ds=new java.util.List[1];
        edt(()->ds[0]=visibles(v,DiagramaKleia.class));exigir(ds[0].size()==cantidad,nombre+": cantidad de diagramas");
        for(var d:ds[0]){
            edt(()->exigir(d.getVisibleRect().equals(new Rectangle(d.getSize()))&&d.getHeight()>=95&&d.getWidth()>=240,nombre+": lienzo recortado/pequeño: "+d.getSize()));
            var p=d.getLocationOnScreen();var im=robot.createScreenCapture(new Rectangle(p,d.getSize()));
            exigir(contar(im,EstiloKleia.NAVY)>im.getWidth()*im.getHeight()/2&&contar(im,EstiloKleia.TEXTO)>8,nombre+": no se pintaron etiquetas sobre el lienzo");
            if(resaltado)exigir(contar(im,EstiloKleia.AZUL)>12,nombre+": resaltado cian no visible");
            System.out.println(nombre+": "+d.getWidth()+"×"+d.getHeight()+", píxeles cian="+contar(im,EstiloKleia.AZUL));
        }
        captura(nombre);return ds[0];
    }
    static void captura(String nombre)throws Exception{
        robot.mouseMove(2,2);robot.waitForIdle();Toolkit.getDefaultToolkit().sync();Thread.sleep(110);
        guardarCaptura(frame.getBounds(),nombre);
    }
    static void guardarCaptura(Rectangle rect,String nombre)throws Exception{
        BufferedImage img=robot.createScreenCapture(rect);
        exigir(contar(img,EstiloKleia.NAVY)+contar(img,EstiloKleia.PANEL)>img.getWidth()*img.getHeight()/3,"La ventana KLEIA no está en primer plano: "+nombre);
        ImageIO.write(img,"png",destino.resolve(nombre+".png").toFile());
    }
    static void pestanasCompletas()throws Exception{edt(()->{for(int i=0;i<nav.getTabCount();i++)exigir(new Rectangle(nav.getSize()).contains(nav.getBoundsAt(i)),"Pestaña recortada: "+nav.getTitleAt(i));});}
    static void arrastrar(JSplitPane s,int delta)throws Exception{
        Point p=s.getLocationOnScreen();int x=p.x+s.getWidth()/2,y=p.y+s.getDividerLocation()+s.getDividerSize()/2;
        robot.mouseMove(x,y);robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);for(int i=1;i<=8;i++)robot.mouseMove(x,y+i*delta/8);robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);robot.waitForIdle();
    }
    public static void main(String[] args)throws Exception{
        destino=Path.of(args.length>0?args[0]:"build/evidencias-1366");Files.createDirectories(destino);
        robot=new Robot();robot.setAutoDelay(20);
        System.out.println("Pantalla: "+Toolkit.getDefaultToolkit().getScreenSize());
        exigir(Toolkit.getDefaultToolkit().getScreenSize().equals(new Dimension(1366,768)),"La evidencia requiere escritorio de 1366 × 768");
        VentanaKleia.abrir();edt(()->{frame=Arrays.stream(Frame.getFrames()).filter(f->f.isShowing()&&f instanceof JFrame).map(f->(JFrame)f).findFirst().orElseThrow();v=(VentanaKleia)frame.getContentPane();nav=PruebaPanelIntegrado.campo(v,"navegacion",JTabbedPane.class);editor=PruebaPanelIntegrado.campo(v,"codigo",EditorKleia.class);frame.setAlwaysOnTop(true);frame.toFront();});
        try{
             exigir(nav.getTabCount()==6,"seis secciones principales");clic("Asistente");pestanasCompletas();captura("01-asistente-superior");
             clic("Expandir consola");
             JScrollPane form=visibles(v,JScrollPane.class).stream().filter(s->"Campos del asistente".equals(s.getName())).findFirst().orElseThrow();
             if(!form.getVerticalScrollBar().isShowing())arrastrar(PruebaPanelIntegrado.campo(v,"divisionConsola",JSplitPane.class),-130);
             exigir(form.getVerticalScrollBar().isShowing(),"formulario sin barra vertical");Point fm=form.getLocationOnScreen();robot.mouseMove(fm.x+70,fm.y+60);robot.mouseWheel(20);robot.waitForIdle();
            exigir(form.getViewport().getViewPosition().y>0,"la rueda no desplaza el formulario");
            exigir(visibles(form,JTextArea.class).stream().anyMatch(t->t.getVisibleRect().height>=60),"el editor de transiciones no quedó accesible");
             clic("Generar y validar");captura("02-asistente-transiciones");clic("Contraer consola");
            var fuente=Analizador.leer("examples/redisenio/multiples.kleia").replace("UltimoUno","TerminaEnUno");
             compilar(fuente);ejercicio("TerminaEnUno");pestanasCompletas();
            var d=examinar("03-afd-sin-iniciar",1,false).get(0);int k=0;
            for(String estado:java.util.List.of("q0","q1","q0","q1")){
                clic(k==0?"Iniciar":"Siguiente paso");
                int paso=k++;edt(()->{exigir(d.activos.size()==1&&d.activos.iterator().next().texto.equals(estado),"estado "+estado);exigir(d.recorridas.size()==(paso==0?0:1),"transición del paso "+paso);if(paso>0){var e=d.recorridas.iterator().next();exigir(e.b.texto.equals(estado)&&e.a.texto.equals(estado.equals("q0")?"q1":"q0")&&e.texto.equals(estado.equals("q0")?"0":"1"),"flecha dirigida y símbolo del paso "+paso);}});
                examinar("04-afd-paso-"+paso+"-"+estado,1,true);
            }
            exigir(PruebaPanelIntegrado.dice(nav.getSelectedComponent() instanceof Container?(Container)nav.getSelectedComponent():v,"Cadena aceptada"),"resultado aceptado para 101");
             clic("Mostrar historial y tablas");tab("Historial");exigir(PruebaPanelIntegrado.dice((Container)nav.getSelectedComponent(),"Inicio: [q0]"),"historial AFD");captura("04b-historial");clic("Ocultar historial y tablas");
             var ampliar=boton("Ampliar");SwingUtilities.invokeLater(()->ampliar.doClick(0));robot.waitForIdle();
             var ampliado=Arrays.stream(Window.getWindows()).filter(w->w instanceof JDialog&&w.isShowing()).findFirst().orElseThrow();
             try{exigir(d.isShowing()&&d.getHeight()>450,"el mismo lienzo se amplió");guardarCaptura(ampliado.getBounds(),"04c-ampliada");}finally{edt(ampliado::dispose);}
             JSplitPane s=PruebaPanelIntegrado.campo(v,"divisionConsola",JSplitPane.class);clic("Expandir consola");arrastrar(s,100);int original=s.getBottomComponent().getHeight();
            arrastrar(s,-80);exigir(s.getBottomComponent().getHeight()>=original+60,"ampliación por arrastre");captura("05-consola-ampliada");
            arrastrar(s,45);int reducida=s.getBottomComponent().getHeight();exigir(reducida<original+60,"reducción por arrastre");
            clic("Contraer consola");exigir(s.getBottomComponent().getHeight()<45,"consola contraída");examinar("06-consola-contraida",1,true);
             clic("Expandir consola");exigir(Math.abs(s.getBottomComponent().getHeight()-reducida)<=2,"restaurar altura");clic("Contraer consola");
             ejercicio("Ramas");clic("Siguiente paso");clic("Siguiente paso");examinar("07-afnd",1,true);
             ejercicio("Patron");examinar("08-er-arbol-y-automata",2,false);tab("Construcción de Thompson");clic("Iniciar");clic("Siguiente paso");examinar("09-thompson",2,true);
             ejercicio("Balance");clic("Iniciar");clic("Siguiente paso");examinar("10-gramatica",1,true);
            tab("Reconocimiento Earley");clic("Iniciar");captura("11-tabla-earley");
            tab("Operar modelos");edt(()->visibles((Container)nav.getSelectedComponent(),JComboBox.class).get(1).setSelectedItem("Minimizar"));clic("Realizar operacion");
            for(int i=0;i<100&&!boton("Realizar operacion").isEnabled();i++){Thread.sleep(40);robot.waitForIdle();}
            examinar("12-laboratorio-comparacion",2,false);
            compilar("programa Visual {\n entero x = (2 + 3) * 4;\n mientras (x > 0) { x = x - 1; }\n mostrar(x);\n}");
             ejercicio("*");clic("Iniciar");clic("Siguiente paso");examinar("13-aritmetica",1,true);
             vista("Sintáctico");tab("Árbol del programa");examinar("14-arbol-sintactico",1,false);
             vista("Semántico");tab("Árbol de ámbitos");examinar("15-ambitos",1,false);
            tab("Código intermedio");tab("Grafo de flujo");clic("Iniciar");clic("Siguiente paso");examinar("16-grafo-flujo",1,true);
            tab("Optimización");tab("Comparar grafos");examinar("17-grafos-optimizacion",2,false);
             vista("Memoria y registros");tab("Mapa de segmentos");examinar("18-memoria",1,false);
             edt(()->frame.setExtendedState(JFrame.MAXIMIZED_BOTH));pestanasCompletas();guardarCaptura(new Rectangle(Toolkit.getDefaultToolkit().getScreenSize()).intersection(frame.getBounds()),"19-maximizada");
             edt(()->{frame.setExtendedState(JFrame.NORMAL);frame.setBounds(45,38,1090,650);});pestanasCompletas();captura("20-restaurada");
            System.out.println("OK: regresión gráfica con JFrame y capturas Robot en "+destino);
        }finally{edt(frame::dispose);}
    }
}
