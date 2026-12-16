import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** Captura por opciones. Produce KLEIA editable y pasa por el mismo compilador. */
public final class AsistenteModelos extends JPanel {
    private static final long serialVersionUID=1L;
    private final JComboBox<String> tipo=new JComboBox<>(new String[]{"AFD","AFND","Expresión regular","Gramática","Expresión aritmética"});
    private final Map<String,JTextField> campos=new LinkedHashMap<>();
    private final Map<String,JLabel> etiquetas=new LinkedHashMap<>();
    private final JLabel instrucciones=new JLabel();
    private final JTextField cadena=new JTextField();
    private final JTextArea reglas=new JTextArea(7,42),vista=new JTextArea(12,48),diagnostico=new JTextArea(5,48);
    private final Predicate<String> usar;
    private String ultimoCodigo;
    public AsistenteModelos(Predicate<String> usar){
        super(new BorderLayout(6,6));this.usar=usar;setBackground(EstiloKleia.FONDO);setBorder(BorderFactory.createEmptyBorder(8,12,8,12));
        JPanel formulario=new JPanel(new GridBagLayout());formulario.setOpaque(false);fila(formulario,new JLabel("Modelo"),tipo);
        campo(formulario,"Nombre","Modelo");campo(formulario,"Alfabeto / terminales","0, 1");campo(formulario,"Estados / no terminales","q0, q1");campo(formulario,"Inicial","q0");campo(formulario,"Finales","q1");etiquetas.put("Cadena",new JLabel("Cadena de prueba"));fila(formulario,etiquetas.get("Cadena"),cadena);
        JPanel captura=new FormularioDesplazable();captura.setBorder(BorderFactory.createEmptyBorder(4,6,4,8));captura.add(formulario,BorderLayout.NORTH);
        JPanel detalle=new JPanel(new BorderLayout(4,4));detalle.setOpaque(false);detalle.add(instrucciones,BorderLayout.NORTH);reglas.setFont(new Font("Monospaced",Font.PLAIN,13));detalle.add(EstiloKleia.scroll(reglas,Color.WHITE));captura.add(detalle,BorderLayout.SOUTH);
        reglas.addFocusListener(new java.awt.event.FocusAdapter(){@Override public void focusGained(java.awt.event.FocusEvent e){captura.scrollRectToVisible(detalle.getBounds());}});
        vista.setEditable(false);vista.setFont(new Font("Monospaced",Font.PLAIN,12));diagnostico.setEditable(false);diagnostico.setLineWrap(true);diagnostico.setWrapStyleWord(true);
        JTabbedPane salida=new JTabbedPane();salida.addTab("Código generado",EstiloKleia.scroll(vista,Color.WHITE));salida.addTab("Validación",EstiloKleia.scroll(diagnostico,Color.WHITE));EstiloKleia.pestanas(salida);
        JScrollPane desplazamiento=EstiloKleia.scroll(captura,EstiloKleia.PANEL);desplazamiento.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);desplazamiento.setName("Campos del asistente");
        JSplitPane split=VistasModelos.division(JSplitPane.VERTICAL_SPLIT,desplazamiento,salida,.73);desplazamiento.setMinimumSize(new Dimension(0,70));salida.setMinimumSize(new Dimension(0,55));add(split);
        JPanel botones=new JPanel(new FlowLayout(FlowLayout.LEFT));botones.setOpaque(false);
        botones.add(EstiloKleia.boton("Generar y validar","play",EstiloKleia.VIOLETA,true,()->{validar();salida.setSelectedIndex(1);}));
        botones.add(EstiloKleia.boton("Usar en editor","abrir",EstiloKleia.AZUL,false,()->{if(validar()&&usar.test(ultimoCodigo)){Window w=SwingUtilities.getWindowAncestor(this);if(w instanceof JDialog)w.dispose();}}));
        add(botones,BorderLayout.SOUTH);tipo.addActionListener(e->ejemplo());ejemplo();
    }
    private static void fila(JPanel p,JLabel l,JComponent c){
        int y=p.getComponentCount()/2;GridBagConstraints g=new GridBagConstraints();g.gridy=y;g.gridx=0;g.anchor=GridBagConstraints.WEST;g.insets=new Insets(2,0,2,10);p.add(l,g);
        g.gridx=1;g.weightx=1;g.fill=GridBagConstraints.HORIZONTAL;g.insets=new Insets(2,0,2,0);p.add(c,g);l.setLabelFor(c);
        c.addFocusListener(new java.awt.event.FocusAdapter(){@Override public void focusGained(java.awt.event.FocusEvent e){p.scrollRectToVisible(c.getBounds());}});
    }
    private static final class FormularioDesplazable extends JPanel implements Scrollable {
        FormularioDesplazable(){super(new BorderLayout(0,6));}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int orientacion,int direccion){return 20;}
        public int getScrollableBlockIncrement(Rectangle r,int orientacion,int direccion){return Math.max(20,r.height-20);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    private void campo(JPanel p,String nombre,String valor){JLabel l=new JLabel(nombre);etiquetas.put(nombre,l);JTextField c=new JTextField(valor);campos.put(nombre,c);fila(p,l,c);}
    private String valor(String n){return campos.get(n).getText().trim();}
    private void ejemplo(){
        String t=clase();boolean g=t.equals("Gramatica"),er=t.equals("ER"),arit=t.equals("Aritmética");
        visible("Estados / no terminales",!er&&!arit);visible("Inicial",!er&&!arit);visible("Finales",!er&&!g&&!arit);visible("Alfabeto / terminales",!arit);visible("Nombre",!arit);cadena.setVisible(!arit);etiquetas.get("Cadena").setVisible(!arit);
        etiquetas.get("Estados / no terminales").setText(g?"No terminales":"Estados");etiquetas.get("Alfabeto / terminales").setText(g?"Terminales":"Alfabeto");etiquetas.get("Inicial").setText(g?"Símbolo inicial":"Estado inicial");
        instrucciones.setText(arit?"Escribe declaraciones, asignaciones o expresiones (una por línea).":g?"Producciones: S -> '0' S '1' | epsilon;":er?"Patrón ER en sintaxis KLEIA":t.equals("AFND")?"Transiciones: q0 con epsilon -> {q1};":"Transiciones: q0 con '0' -> q1;");
        campos.get("Estados / no terminales").setText(g?"S":"q0, q1");campos.get("Inicial").setText(g?"S":"q0");
        reglas.setText(arit?"entero x = 5;\nx = x + 3 * 2;\nx":g?"S -> '0' S '1' | epsilon;":er?"('0' | '1')* '1'":t.equals("AFND")?"q0 con epsilon -> {q1};\nq0 con '0' -> {q0, q1};":"q0 con '0' -> q0;\nq0 con '1' -> q1;\nq1 con '0' -> q0;\nq1 con '1' -> q1;");
    }
    private void visible(String n,boolean v){campos.get(n).setEnabled(v);etiquetas.get(n).setVisible(v);campos.get(n).setVisible(v);}
    private String clase(){switch(tipo.getSelectedIndex()){case 0:return "AFD";case 1:return "AFND";case 2:return "ER";case 3:return "Gramatica";default:return "Aritmética";}}
    static String generarAritmetica(String lineas){
        StringBuilder cuerpo=new StringBuilder("programa Ejercicio {\n");
        for(String l:lineas.split("\\R")){String s=l.strip();if(s.isEmpty())continue;
            if(s.startsWith("//")){cuerpo.append("    ").append(s).append('\n');continue;}
            s=s.replaceFirst(";\\s*$","");boolean sentencia=s.matches("(?:constante\\s+|entero\\s+|real\\s+|logico\\s+|cadena\\s+|simbolo\\s+).*|[A-Za-z][A-Za-z0-9_]*\\s*=(?!=).*")||s.matches("mostrar\\s*\\(.*\\)");
            cuerpo.append("    ").append(sentencia?s:"mostrar("+s+")").append(";\n");
        }return cuerpo.append("}\n").toString();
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
        String t=clase();boolean arit=t.equals("Aritmética");
        ultimoCodigo=arit?generarAritmetica(reglas.getText()):generar(t,valor("Nombre"),valor("Alfabeto / terminales"),valor("Estados / no terminales"),valor("Inicial"),valor("Finales"),reglas.getText());
        if(!arit&&!cadena.getText().isEmpty()){String n=valor("Nombre"),c=OperacionesModelo.citar(cadena.getText());String llamada=t.equals("Gramatica")?"mostrar(reconocerGramatica("+n+", "+c+"));":t.equals("ER")?"mostrar(coincideCon("+n+", "+c+"));":"explicar(evaluar("+n+", "+c+"));";int fin=ultimoCodigo.lastIndexOf('}');ultimoCodigo=ultimoCodigo.substring(0,fin)+"    "+llamada+"\n}\n";}
        vista.setText(ultimoCodigo);
        Analizador.Informe i=Analizador.analizar(ultimoCodigo);StringBuilder d=new StringBuilder(i.mensaje).append('\n');boolean ok=i.semantico!=null&&i.semantico.correcto;
        if(i.semantico!=null){d.append(ok?"CÓDIGO VALIDADO · Usa en el editor y pulsa Compilar o Correr para ver los resultados.\n":"ERRORES SEMÁNTICOS\n");for(String e:i.semantico.errores)d.append(e).append('\n');for(String a:i.semantico.avisos)d.append("AVISO: ").append(a).append('\n');}
        diagnostico.setText(d.toString());diagnostico.setForeground(ok?EstiloKleia.VERDE:EstiloKleia.ROJO);return ok;
    }
}
