import java.awt.*;
import java.lang.reflect.*;
import javax.swing.*;

public final class PruebaVistas {
    static Object campo(VentanaKleia v,String nombre)throws Exception{
        Field f=VentanaKleia.class.getDeclaredField(nombre);f.setAccessible(true);return f.get(v);
    }
    static void exigir(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void invocar(VentanaKleia v,String metodo){
        try{var m=VentanaKleia.class.getDeclaredMethod(metodo);m.setAccessible(true);m.invoke(v);}
        catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    static void esperar(VentanaKleia v)throws Exception{
        long limite=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        boolean[] ocupado={true};
        while(ocupado[0]&&System.nanoTime()<limite){
            SwingUtilities.invokeAndWait(()->{try{ocupado[0]=campo(v,"trabajo")!=null;}catch(Exception ex){throw new AssertionError(ex);}});
            if(ocupado[0])Thread.sleep(30);
        }
        exigir(!ocupado[0],"el trabajador no terminó");
    }
    public static void main(String[] args)throws Exception{
        VentanaKleia[] vista=new VentanaKleia[1];
        SwingUtilities.invokeAndWait(()->{EstiloKleia.configurar();vista[0]=new VentanaKleia();});
        VentanaKleia v=vista[0];var editor=(EditorKleia)campo(v,"codigo");JTabbedPane navegacion=(JTabbedPane)campo(v,"navegacion");
        SwingUtilities.invokeAndWait(()->{editor.setText("programa V { entero x=(2+3)*4; mostrar(x); }");invocar(v,"mostrarExpresiones");});
        esperar(v);
        SwingUtilities.invokeAndWait(()->{
            exigir(navegacion.getTitleAt(navegacion.getSelectedIndex()).equals("Simulación"),"vista integrada del AST");
            navegacion.setSelectedIndex(navegacion.indexOfTab("Optimización"));
        });
        esperar(v);
        SwingUtilities.invokeAndWait(()->{
            var panel=(JPanel)navegacion.getSelectedComponent();JTabbedPane tabs=(JTabbedPane)panel.getComponent(0);
            exigir(tabs.indexOfTab("Grafo optimizado")>=0&&tabs.indexOfTab("Comparativa")>=0,"vista de optimización");
            editor.setText("programa Nuevo { }");exigir(panel.getComponent(0) instanceof JScrollPane,"invalidación al editar sin quitar navegación");
        });
        if(!GraphicsEnvironment.isHeadless()){
            VentanaKleia.abrir();
            SwingUtilities.invokeAndWait(()->{
                boolean abierta=false;
                for(Frame f:Frame.getFrames())if(f.isShowing()&&f.getTitle().startsWith("KLEIA")){abierta=true;f.dispose();}
                exigir(abierta,"la ventana nativa no abrió");
            });
            System.out.println("Vistas Swing y JFrame nativo: OK");
        }else System.out.println("Vistas Swing: OK (JFrame omitido en modo headless)");
    }
}
