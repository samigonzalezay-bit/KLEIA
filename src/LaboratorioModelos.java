import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.function.Predicate;

/** Laboratorio acotado de modelos: no interpreta otras instrucciones del editor. */
public final class LaboratorioModelos extends JPanel {
    private static final long serialVersionUID=1L;
    private final JComboBox<String> modelos=new JComboBox<>(),operacion=new JComboBox<>(OperacionesModelo.OPCIONES);
    private final JTextField cadena=new JTextField("101",18);
    private final JSpinner longitud=new JSpinner(new SpinnerNumberModel(4,0,12,1));
    private final JTextArea salida=new JTextArea(18,65),ir=new JTextArea(18,65);
    private final JComboBox<String> formato=new JComboBox<>(new String[]{"Tres direcciones","Tripletas","Cuadruplos","Tripletas indirectas"});
    private OperacionesModelo.Resultado ultimo;
    private SwingWorker<OperacionesModelo.Resultado,Void> tarea;
    public LaboratorioModelos(String codigo,Predicate<String> usar){
        this(codigo,usar,ModelosFormales.cargar(Analizador.analizar(codigo)));
    }
    LaboratorioModelos(String codigo,Predicate<String> usar,List<ModelosFormales.Modelo> ms){
        super(new BorderLayout(6,6));setBackground(EstiloKleia.FONDO);setBorder(BorderFactory.createEmptyBorder(6,10,6,10));
        for(ModelosFormales.Modelo m:ms)modelos.addItem(m.nombre);
        if(ms.isEmpty())throw new IllegalArgumentException("No hay modelos declarativos. Crea uno con el asistente o escribe su declaracion.");
        JPanel controles=new JPanel(new GridLayout(0,4,8,4));controles.setOpaque(false);controles.add(new JLabel("Modelo del programa"));controles.add(modelos);controles.add(new JLabel("Operación"));controles.add(operacion);controles.add(new JLabel("Cadena (vacía = ε)"));controles.add(cadena);controles.add(new JLabel("Longitud máxima para generar"));controles.add(longitud);add(controles,BorderLayout.NORTH);
        salida.setEditable(false);ir.setEditable(false);for(JTextArea a:new JTextArea[]{salida,ir})a.setFont(new Font("Monospaced",Font.PLAIN,12));
        JTabbedPane tabs=new JTabbedPane();tabs.addTab("Resultado real",EstiloKleia.scroll(salida,Color.WHITE));
        JPanel codigoIR=new JPanel(new BorderLayout(4,4));codigoIR.add(formato,BorderLayout.NORTH);codigoIR.add(EstiloKleia.scroll(ir,Color.WHITE));tabs.addTab("Codigo intermedio",codigoIR);EstiloKleia.pestanas(tabs);add(tabs);
        Runnable invalidar=()->{ultimo=null;ir.setText("");if(tabs.getTabCount()>2)tabs.removeTabAt(2);salida.setText("Parámetros modificados. Realiza la operación para actualizar el resultado.");};
        modelos.addActionListener(e->invalidar.run());operacion.addActionListener(e->invalidar.run());longitud.addChangeListener(e->invalidar.run());VistasModelos.alEditar(cadena,invalidar);
        JPanel botones=new JPanel(new FlowLayout(FlowLayout.LEFT));botones.setOpaque(false);
        JButton ejecutar=EstiloKleia.boton("Realizar operacion","play",EstiloKleia.VIOLETA,true,()->{});
        ejecutar.addActionListener(e->{
            invalidar.run();salida.setText("Procesando... Puedes cancelar sin bloquear la ventana.");tabs.setSelectedIndex(0);
            String nombre=(String)modelos.getSelectedItem(),accion=(String)operacion.getSelectedItem(),entrada=cadena.getText();int max=(Integer)longitud.getValue();
            ejecutar.setEnabled(false);modelos.setEnabled(false);operacion.setEnabled(false);cadena.setEnabled(false);longitud.setEnabled(false);
            tarea=new SwingWorker<OperacionesModelo.Resultado,Void>(){
                protected OperacionesModelo.Resultado doInBackground(){return OperacionesModelo.ejecutar(codigo,nombre,accion,entrada,max);}
                protected void done(){
                    try{ultimo=get();salida.setText(ultimo.salida);salida.setForeground(EstiloKleia.TEXTO);mostrarIR();tabs.addTab("Visualizador",VistasModelos.mostrar(ultimo));if(!ultimo.operacion.equals("Generar cadenas"))tabs.setSelectedIndex(2);}
                    catch(java.util.concurrent.CancellationException ex){salida.setText("Operacion cancelada; no hay resultado concluyente.");}
                    catch(Exception ex){Throwable causa=ex.getCause()==null?ex:ex.getCause();salida.setText("No se pudo completar: "+causa.getMessage());salida.setForeground(EstiloKleia.ROJO);}
                    finally{ejecutar.setEnabled(true);modelos.setEnabled(true);operacion.setEnabled(true);cadena.setEnabled(true);longitud.setEnabled(true);salida.setCaretPosition(0);}
                }
            };tarea.execute();
        });botones.add(ejecutar);
        botones.add(EstiloKleia.boton("Cancelar","nuevo",EstiloKleia.AZUL,false,()->{if(tarea!=null)tarea.cancel(true);}));
        addHierarchyListener(e->{if((e.getChangeFlags()&java.awt.event.HierarchyEvent.SHOWING_CHANGED)!=0&&!isShowing()&&tarea!=null)tarea.cancel(true);});
        botones.add(EstiloKleia.boton("Llevar codigo al editor","abrir",EstiloKleia.AZUL,false,()->{if(ultimo!=null&&usar.test(ultimo.codigo)){Window w=SwingUtilities.getWindowAncestor(this);if(w instanceof JDialog)w.dispose();}}));
        add(botones,BorderLayout.SOUTH);formato.addActionListener(e->mostrarIR());salida.setText("Elige una operacion.\nSe opera el modelo declarado, no las otras instrucciones del programa.\nLos alfabetos deben conocerse estaticamente.\nLimites: 256 simbolos de entrada, 2048 estados al determinizar.\nGeneracion: longitud 0-12, hasta 10000 candidatas / 1000 resultados; se avisa si es parcial.");
    }
    private void mostrarIR(){if(ultimo==null)return;ir.setText(formatear(ultimo.intermedio,formato.getSelectedIndex()));ir.setCaretPosition(0);}
    static String formatear(CodigoIntermedio.Resultado r,int f){switch(f){case 1:return r.tablaTripletas();case 2:return r.tablaCuadruplos();case 3:return r.tablaTripletasIndirectas();default:return r.tresDirecciones();}}
}
