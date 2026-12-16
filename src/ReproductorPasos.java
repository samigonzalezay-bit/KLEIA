import java.awt.FlowLayout;
import java.util.function.IntConsumer;
import javax.swing.*;

/** Navegación reutilizable; índice −1 significa recorrido aún no iniciado. */
final class ReproductorPasos extends JPanel {
    private final JLabel estado=new JLabel();
    private final JButton iniciar,anterior,siguiente,reproducir,reiniciar,finalizar;
    private final Timer reloj;
    private final IntConsumer mostrar;
    private int indice=-1,total;
    ReproductorPasos(IntConsumer mostrar){
        super(new FlowLayout(FlowLayout.LEFT,5,2));this.mostrar=mostrar;reloj=new Timer(650,e->avanzar());
        iniciar=DiagramaKleia.boton("Iniciar",()->{reloj.stop();ir(0);});
        anterior=DiagramaKleia.boton("Anterior",()->{reloj.stop();ir(indice-1);});
        siguiente=DiagramaKleia.boton("Siguiente paso",()->{reloj.stop();avanzar();});
        reproducir=DiagramaKleia.boton("Reproducir",()->{if(reloj.isRunning())reloj.stop();else{if(indice<0||indice==total-1)ir(0);if(indice<total-1)reloj.start();}controles();});
        reiniciar=DiagramaKleia.boton("Reiniciar",()->{reloj.stop();ir(-1);});
        finalizar=DiagramaKleia.boton("Finalizar",()->{reloj.stop();ir(total-1);});
        JButton[] botones={iniciar,anterior,siguiente,reproducir,reiniciar,finalizar};
        String[] ayuda={"Ir al primer paso","Paso anterior","Siguiente paso","Reproducir, pausar o continuar","Volver al estado inicial","Ir al último paso"};
        String[] iconos={"inicio","anterior","siguiente","play","reiniciar","fin"};
        for(int i=0;i<botones.length;i++){botones[i].setIcon(new EstiloKleia.Icono(iconos[i],EstiloKleia.AZUL,12));botones[i].setToolTipText(ayuda[i]);}
        JComboBox<String> velocidad=new JComboBox<>(new String[]{"0,5×","1×","2×","4×"});velocidad.setSelectedIndex(1);velocidad.setToolTipText("Velocidad de reproducción");velocidad.addActionListener(e->{int ms=new int[]{1300,650,325,160}[velocidad.getSelectedIndex()];reloj.setDelay(ms);reloj.setInitialDelay(ms);});
        add(iniciar);add(anterior);add(siguiente);add(reproducir);add(reiniciar);add(finalizar);add(velocidad);add(estado);controles();
        addHierarchyListener(e->{if(!isShowing()){reloj.stop();controles();}});
    }
    void cargar(int cantidad){reloj.stop();total=cantidad;ir(-1);}
    void ir(int k){indice=Math.max(-1,Math.min(k,total-1));if(indice==total-1)reloj.stop();mostrar.accept(indice);controles();}
    private void avanzar(){ir(indice+1);}
    private void controles(){iniciar.setEnabled(total>0);reproducir.setEnabled(total>0);anterior.setEnabled(indice>=0);reiniciar.setEnabled(indice>=0);siguiente.setEnabled(indice<total-1);finalizar.setEnabled(indice<total-1);reproducir.setText(reloj.isRunning()?"Pausar":indice>=0&&indice<total-1?"Continuar":"Reproducir");reproducir.setIcon(new EstiloKleia.Icono(reloj.isRunning()?"pausa":"play",EstiloKleia.AZUL,12));estado.setText((indice+1)+" / "+total);}
}
