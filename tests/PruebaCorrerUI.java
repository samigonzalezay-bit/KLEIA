import javax.swing.*;
import java.awt.*;
import java.lang.reflect.*;

/** Comprueba que el boton Correr existe y que su accion completa el flujo hasta DOSBox. */
public final class PruebaCorrerUI {
    public static void main(String[] args) throws Exception {
        final VentanaKleia[] v=new VentanaKleia[1];
        SwingUtilities.invokeAndWait(()->{EstiloKleia.configurar();v[0]=new VentanaKleia();});
        Field codigo=VentanaKleia.class.getDeclaredField("codigo");codigo.setAccessible(true);
        EditorKleia editor=(EditorKleia)codigo.get(v[0]);
        SwingUtilities.invokeAndWait(()->editor.setText("programa Boton8086 {\n    entero a = 8;\n    entero b = 9;\n    mostrar(\"Producto: \" + aCadena(a*b));\n}\n"));
        boolean encontrado=false;
        for(Component c:componentes(v[0]))if(c instanceof JButton&&"Correr".equals(((JButton)c).getText()))encontrado=true;
        if(!encontrado)throw new AssertionError("No existe el boton Correr");
        Method correr=VentanaKleia.class.getDeclaredMethod("correr");correr.setAccessible(true);
        SwingUtilities.invokeAndWait(()->{try{correr.invoke(v[0]);}catch(Exception e){throw new RuntimeException(e);}});
        Field salida=VentanaKleia.class.getDeclaredField("salida");salida.setAccessible(true);
        JTextArea area=(JTextArea)salida.get(v[0]);
        long fin=System.currentTimeMillis()+25000;
        while(System.currentTimeMillis()<fin&&!area.getText().contains("SALIDA DEL PROGRAMA"))Thread.sleep(200);
        String texto=area.getText();
        System.out.println(texto);
        if(!texto.contains("Producto: 72"))throw new AssertionError("La ejecucion desde el boton no produjo el resultado esperado");
        System.out.println("OK: boton Correr -> ASM -> OBJ -> EXE -> DOSBox -> salida en KLEIA.");
    }
    static java.util.List<Component> componentes(java.awt.Container p){java.util.List<Component> r=new java.util.ArrayList<>();for(Component c:p.getComponents()){r.add(c);if(c instanceof java.awt.Container)r.addAll(componentes((java.awt.Container)c));}return r;}
}
