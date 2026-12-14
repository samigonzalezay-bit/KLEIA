import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Captura por opciones. Produce KLEIA editable y pasa por el mismo compilador. */
public final class AsistenteModelos extends JPanel {
    private static final long serialVersionUID=1L;
    private final JComboBox<String> tipo=new JComboBox<>(new String[]{"AFD","AFND","ER","Gramatica"});
    private final Map<String,JTextField> campos=new LinkedHashMap<>();
    private final JTextArea reglas=new JTextArea(7,42),vista=new JTextArea(12,48),diagnostico=new JTextArea(5,48);
    private final Predicate<String> usar;
    private String ultimoCodigo;
    public AsistenteModelos(Predicate<String> usar){
        super(new BorderLayout(10,10));this.usar=usar;setBackground(EstiloKleia.FONDO);setBorder(BorderFactory.createEmptyBorder(16,16,16,16));
        JPanel formulario=new JPanel(new GridLayout(0,2,8,6));formulario.setOpaque(false);formulario.add(new JLabel("Modelo"));formulario.add(tipo);
        campo(formulario,"Nombre","Modelo");campo(formulario,"Alfabeto / terminales","0, 1");campo(formulario,"Estados / no terminales","q0, q1");campo(formulario,"Inicial","q0");campo(formulario,"Finales","q1");
        JPanel captura=new JPanel(new BorderLayout(8,8));captura.setOpaque(false);captura.add(formulario,BorderLayout.NORTH);
        JPanel detalle=new JPanel(new BorderLayout(4,4));detalle.setOpaque(false);detalle.add(new JLabel("Transiciones, producciones o patron (una regla por linea)"),BorderLayout.NORTH);reglas.setFont(new Font("Monospaced",Font.PLAIN,13));detalle.add(EstiloKleia.scroll(reglas,Color.WHITE));captura.add(detalle);
        JLabel ayuda=new JLabel("AFD: q0 con '0' -> q1;  |  AFND: q0 con epsilon -> {q1};");ayuda.setForeground(EstiloKleia.MUTED);captura.add(ayuda,BorderLayout.SOUTH);
        vista.setEditable(false);vista.setFont(new Font("Monospaced",Font.PLAIN,12));diagnostico.setEditable(false);diagnostico.setLineWrap(true);diagnostico.setWrapStyleWord(true);
        JTabbedPane salida=new JTabbedPane();salida.addTab("Codigo generado",EstiloKleia.scroll(vista,Color.WHITE));salida.addTab("Validacion",EstiloKleia.scroll(diagnostico,Color.WHITE));EstiloKleia.pestanas(salida);
        JSplitPane split=new JSplitPane(JSplitPane.VERTICAL_SPLIT,captura,salida);split.setResizeWeight(.50);split.setBorder(null);add(split);
        JPanel botones=new JPanel(new FlowLayout(FlowLayout.LEFT));botones.setOpaque(false);
        botones.add(EstiloKleia.boton("Generar y validar","play",EstiloKleia.VIOLETA,true,()->{validar();salida.setSelectedIndex(1);}));
        botones.add(EstiloKleia.boton("Usar en editor","abrir",EstiloKleia.AZUL,false,()->{if(validar()&&usar.test(ultimoCodigo)){Window w=SwingUtilities.getWindowAncestor(this);if(w instanceof JDialog)w.dispose();}}));
        add(botones,BorderLayout.SOUTH);tipo.addActionListener(e->ejemplo());ejemplo();setPreferredSize(new Dimension(720,660));
    }
    private void campo(JPanel p,String nombre,String valor){p.add(new JLabel(nombre));JTextField c=new JTextField(valor);campos.put(nombre,c);p.add(c);}
    private String valor(String n){return campos.get(n).getText().trim();}
    private void ejemplo(){
        String t=(String)tipo.getSelectedItem();boolean g=t.equals("Gramatica"),er=t.equals("ER");
        campos.get("Estados / no terminales").setEnabled(!er);campos.get("Inicial").setEnabled(!er);campos.get("Finales").setEnabled(!er&&!g);
        campos.get("Estados / no terminales").setText(g?"S":"q0, q1");campos.get("Inicial").setText(g?"S":"q0");
        reglas.setText(g?"S -> '0' S '1' | epsilon;":er?"('0' | '1')* '1'":t.equals("AFND")?"q0 con '0' -> {q0};\nq0 con '1' -> {q0, q1};":"q0 con '0' -> q0;\nq0 con '1' -> q1;\nq1 con '0' -> q0;\nq1 con '1' -> q1;");
    }
    public static String generar(String tipo,String nombre,String simbolos,String estados,String inicial,String finales,String reglas){
        StringBuilder detalle=new StringBuilder();
        if(tipo.equals("ER"))detalle.append("patron: ").append(reglas.trim().replaceAll(";+$","")).append(";\n");
        else {
            detalle.append(tipo.equals("Gramatica")?"no_terminales: {":"estados: {").append(estados).append("};\n").append(tipo.equals("Gramatica")?"inicio: ":"inicial: ").append(inicial).append(";\n");
            if(!tipo.equals("Gramatica"))detalle.append("finales: {").append(Analizador.conjuntoFinales(finales)).append("};\n");
            detalle.append(tipo.equals("Gramatica")?"producciones {\n":"transiciones {\n");
            for(String linea:reglas.split("\\R"))if(!linea.trim().isEmpty())detalle.append(tipo.equals("AFND")?Analizador.transicionAFND(linea):Analizador.conPuntoYComa(linea)).append('\n');detalle.append("}\n");
        }
        String cabecera=tipo.equals("Gramatica")?"gramatica "+nombre+" {\nterminales: {"+Analizador.listaSimbolos(simbolos)+"};\n":"constante alfabeto AlfabetoModelo = {"+Analizador.listaSimbolos(simbolos)+"};\n"+tipo.toLowerCase(java.util.Locale.ROOT)+" "+nombre+" {\nalfabeto: AlfabetoModelo;\n";
        return "programa Generado {\n"+cabecera+detalle+"}\n}\n";
    }
    private boolean validar(){
        ultimoCodigo=generar((String)tipo.getSelectedItem(),valor("Nombre"),valor("Alfabeto / terminales"),valor("Estados / no terminales"),valor("Inicial"),valor("Finales"),reglas.getText());vista.setText(ultimoCodigo);
        Analizador.Informe i=Analizador.analizar(ultimoCodigo);StringBuilder d=new StringBuilder(i.mensaje).append('\n');boolean ok=i.semantico!=null&&i.semantico.correcto;
        if(i.semantico!=null){d.append(ok?"MODELO VALIDADO\n":"ERRORES SEMANTICOS\n");for(String e:i.semantico.errores)d.append(e).append('\n');for(String a:i.semantico.avisos)d.append("AVISO: ").append(a).append('\n');}
        diagnostico.setText(d.toString());diagnostico.setForeground(ok?EstiloKleia.VERDE:EstiloKleia.ROJO);return ok;
    }
}
