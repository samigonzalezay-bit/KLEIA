import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.*;
import javax.imageio.ImageIO;

/** Verifica componentes reales de Swing sin crear una ventana nativa. */
public class InterfazPrueba {
    private static VentanaKleia vista;private static JPanel root;private static File carpeta;
    private static Object campo(String name)throws Exception{Field f=VentanaKleia.class.getDeclaredField(name);f.setAccessible(true);return f.get(vista);}
    private static void accion(String name)throws Exception{Method m=VentanaKleia.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(vista);}
    private static void disponer(Container p){p.doLayout();for(Component c:p.getComponents())if(c instanceof Container)disponer((Container)c);}
    private static void capturar(String name,int w,int h)throws Exception{
        root.setSize(w,h);disponer(root);
        for(Component c:componentes(root))if(c instanceof JSplitPane){JSplitPane s=(JSplitPane)c;s.setDividerLocation(s.getOrientation()==JSplitPane.HORIZONTAL_SPLIT?0.49:0.73);}
        disponer(root);BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);root.printAll(g);disponer(root);root.printAll(g);g.dispose();ImageIO.write(img,"png",new File(carpeta,name+".png"));
    }
    private static java.util.List<Component> componentes(Container p){java.util.List<Component> r=new java.util.ArrayList<>();for(Component c:p.getComponents()){r.add(c);if(c instanceof Container)r.addAll(componentes((Container)c));}return r;}
    private static void exigir(boolean b,String detalle){if(!b)throw new AssertionError(detalle);}
    public static void main(String[] args)throws Exception{
        carpeta=new File(args.length>0?args[0]:"tests/vistas");if(!carpeta.exists()&&!carpeta.mkdirs())throw new java.io.IOException("No se pudo crear carpeta de vistas");
        SwingUtilities.invokeAndWait(()->{try{EstiloKleia.configurar();vista=new VentanaKleia();root=new JPanel(new BorderLayout());root.add(vista.menus(),BorderLayout.NORTH);root.add(vista);capturar("inicio",1280,830);}catch(Exception e){throw new RuntimeException(e);}});
        SwingUtilities.invokeAndWait(()->{try{
            EditorKleia editor=(EditorKleia)campo("codigo");editor.setText("programa Ejemplo {\n    entero cantidad = 10;\n    cadena mensaje = \"Total\";\n    mostrar(mensaje);\n}\n");editor.colorear();accion("ejecutarLexico");exigir(componentes((Container)((JTabbedPane)campo("navegacion")).getSelectedComponent()).stream().anyMatch(c->c instanceof JTable&&((JTable)c).getRowCount()>0),"tokens");capturar("tokens",1280,830);
            accion("ejecutarSemantico");exigir(((JTextArea)campo("salida")).getText().contains("CORRECTO"),"semantico valido");accion("mostrarPartes");exigir(((JTextArea)campo("partes")).getText().contains("DECLARACION"),"partes del programa");capturar("semantico",1280,830);
            editor.setText("programa ErrorTipos {\n    entero edad = \"veinte\";\n    logico activo = 1;\n    real valor = 3;\n}\n");editor.colorear();accion("ejecutarSemantico");exigir(((JTextArea)campo("salida")).getText().contains("ERRORES"),"diagnostico error");capturar("error",1280,830);
            editor.setText("programa P {}\n");exigir(campo("ultimoInforme")==null,"invalidacion al editar");accion("mostrarTablaFunc");exigir(componentes((Container)((JTabbedPane)campo("tablas")).getSelectedComponent()).stream().anyMatch(c->c instanceof JTable&&((JTable)c).getRowCount()>0)&&campo("ultimoInforme")==null,"funciones fijas consultables sin analizar");capturar("compacta",1060,680);
            editor.setText("programa P { entero n=2 }\n");accion("ejecutarSemantico");exigir(((JTextArea)campo("salida")).getText().contains("sintácticos"),"bloqueo por sintaxis");
            editor.setText("programa P { simbolo n='ab'; }\n");accion("ejecutarSemantico");exigir(((JTextArea)campo("salida")).getText().contains("léxicos"),"bloqueo por lexico");
            for(Component c:componentes(root))if(c instanceof JButton){JButton b=(JButton)c;if(b.getText().equals("Nuevo")){b.doClick();exigir(editor.getText().contains("programa Nuevo"),"boton nuevo");}}
            editor.setText("programa P { entero n=2; }\n");accion("ejecutarSemantico");editor.colorear();exigir(campo("ultimoInforme")!=null,"el resaltado no invalida el analisis");
            String antes=editor.getText();editor.reiniciarHistorial();editor.getDocument().insertString(editor.getDocument().getLength()," ",null);editor.colorear();editor.getActionMap().get("deshacer").actionPerformed(new java.awt.event.ActionEvent(editor,0,"deshacer"));exigir(editor.getText().equals(antes),"deshacer omite ediciones de color");
            String larga="programa P { cadena s=\""+"a".repeat(65535)+"\"; }";editor.setText(larga);editor.colorear();exigir(editor.getText().equals(larga),"resaltado de literal largo conserva el texto");
            System.out.println("OK: componentes, botones, tokens, semantico correcto/error, bloqueo de fases, cache, resaltado, deshacer, literal largo y tamano compacto.");
        }catch(Exception e){throw new RuntimeException(e);}});
        SwingUtilities.invokeAndWait(()->{try{((javax.swing.Timer)campo("colorTimer")).stop();}catch(Exception e){throw new RuntimeException(e);}});
    }
}
