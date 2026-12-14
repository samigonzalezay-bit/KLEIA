import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.Element;
import java.awt.*;
import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;

/** Vista Swing de KLEIA. Las acciones usan la misma API de analisis de la version 1.3. */
public final class VentanaKleia extends JPanel {
    private static final long serialVersionUID = 1L;
    private final EditorKleia codigo = new EditorKleia();
    private final JTextArea salida = new JTextArea();
    private final JTextArea reglas = new JTextArea();
    private final JTextArea partes = new JTextArea();
    private final JTextArea intermedio = new JTextArea();
    private final JComboBox<String> formatoIR = new JComboBox<>(new String[]{"Tres direcciones", "Tripletas", "Cuadruplos", "Tripletas indirectas"});
    private CodigoIntermedio.Resultado ultimoIntermedio;
    private final EditorKleia.Numeros numeros = new EditorKleia.Numeros(codigo);
    private final DefaultTableModel modeloTabla = new DefaultTableModel(
        new Object[]{"Línea", "Columna", "Token", "Lexema"},0) {
        private static final long serialVersionUID=1L;
        @Override public boolean isCellEditable(int fila,int col){return false;}
    };
    private final JTable tabla=new JTable(modeloTabla);
    private final JTabbedPane resultados=new JTabbedPane();
    private final JLabel estado=EstiloKleia.etiqueta("Listo para analizar",12,EstiloKleia.MUTED,false);
    private final JLabel posicion=EstiloKleia.etiqueta("Ln 1, Col 1",12,EstiloKleia.MUTED,false);
    private final JLabel nombreArchivo=EstiloKleia.etiqueta("Sin guardar",12,EstiloKleia.MUTED,false);
    private final JLabel registros=EstiloKleia.etiqueta("0 registros",12,EstiloKleia.MUTED,false);
    private final JLabel diagnosticoEstado=EstiloKleia.etiqueta("Sin análisis",11,EstiloKleia.AZUL,true);
    private final javax.swing.Timer colorTimer=new javax.swing.Timer(140,e->codigo.colorear());
    private JMenuBar menuPrincipal;
    private File archivoActual;
    private boolean modificado;
    private Analizador.Informe ultimoInforme;
    private AnalizadorSemantico.ResultadoSemantico ultimoSemantico;

    VentanaKleia(){
        super(new BorderLayout());setBackground(EstiloKleia.FONDO);
        configurarEditor();configurarMenu();construirLayout();
        codigo.colorear();codigo.reiniciarHistorial();
        salida.setText("Abre un archivo o escribe tu programa KLEIA.\nSelecciona una fase para revisar el código. F5 inicia el análisis completo.");
    }
    JMenuBar menus(){return menuPrincipal;}
    private void configurarEditor(){
        colorTimer.setRepeats(false);
        codigo.setText("programa Ejemplo {\n    entero cantidad = 10;\n    cadena mensaje = \"Total\";\n    mostrar(mensaje);\n}\n");
        salida.setEditable(false);salida.setLineWrap(true);salida.setWrapStyleWord(true);salida.setFont(new Font("Monospaced",Font.PLAIN,13));salida.setBackground(EstiloKleia.NAVY);salida.setForeground(new Color(207,219,236));salida.setMargin(new Insets(13,18,16,18));salida.setCaretColor(Color.WHITE);
        reglas.setEditable(false);reglas.setFont(new Font("Monospaced",Font.PLAIN,13));reglas.setBackground(Color.WHITE);reglas.setForeground(EstiloKleia.TEXTO);reglas.setMargin(new Insets(12,15,12,15));
        partes.setEditable(false);partes.setFont(new Font("Monospaced",Font.PLAIN,13));partes.setBackground(Color.WHITE);partes.setForeground(EstiloKleia.TEXTO);partes.setMargin(new Insets(12,15,12,15));
        codigo.getDocument().addDocumentListener(new DocumentListener(){
            private void cambio(){ultimoInforme=null;ultimoSemantico=null;ultimoIntermedio=null;intermedio.setText("");modeloTabla.setRowCount(0);reglas.setText("");partes.setText("");salida.setText("");modificado=true;actualizarNombre();actualizarEstado("Código modificado. Vuelve a analizar.");colorTimer.restart();numeros.revalidate();numeros.repaint();}
            public void insertUpdate(DocumentEvent e){cambio();}public void removeUpdate(DocumentEvent e){cambio();}public void changedUpdate(DocumentEvent e){}
        });
        codigo.addCaretListener(e->{Element root=codigo.getDocument().getDefaultRootElement();int line=root.getElementIndex(e.getDot());int col=e.getDot()-root.getElement(line).getStartOffset();posicion.setText("Ln "+(line+1)+", Col "+(col+1));numeros.repaint();});
        modeloTabla.addTableModelListener(e->registros.setText(modeloTabla.getRowCount()+" registros"));
        EstiloKleia.tabla(tabla);tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        atajo("control N",this::nuevoArchivo);atajo("control O",this::abrirArchivo);atajo("control S",this::guardarArchivo);atajo("F5",this::ejecutarSemantico);
    }
    private void atajo(String tecla,Runnable tarea){String id="kleia."+tecla;getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(tecla),id);getActionMap().put(id,new AbstractAction(){private static final long serialVersionUID=1L;public void actionPerformed(java.awt.event.ActionEvent e){tarea.run();}});}
    private void configurarMenu(){
        menuPrincipal=new JMenuBar();menuPrincipal.setBackground(Color.WHITE);menuPrincipal.setBorder(BorderFactory.createEmptyBorder(3,12,3,12));
        JMenu archivo=menu("Archivo"),compilar=menu("Compilar"),ts=menu("T.S.");
        item(archivo,"Nuevo","control N",this::nuevoArchivo);item(archivo,"Abrir","control O",this::abrirArchivo);item(archivo,"Guardar","control S",this::guardarArchivo);
        item(compilar,"A. Léxico","alt 1",this::ejecutarLexico);item(compilar,"A. Sintáctico","alt 2",this::ejecutarSintactico);item(compilar,"A. Semántico","F5",this::ejecutarSemantico);item(compilar,"Partes del programa",null,this::mostrarPartes);
        item(ts,"Fija",null,this::mostrarTablaFija);item(ts,"Id",null,this::mostrarTablaId);item(ts,"Modelos",null,this::mostrarTablaModelo);item(ts,"Func. Fijas",null,this::mostrarTablaFunc);item(ts,"Func. Usuario",null,this::mostrarTablaFuncUsuario);item(ts,"Func. Uso",null,this::mostrarTablaUso);
        menuPrincipal.add(archivo);menuPrincipal.add(compilar);menuPrincipal.add(ts);
        JMenu modelos=menu("Modelos"),ir=menu("Código intermedio");
        item(modelos,"Asistente por opciones",null,this::abrirAsistente);item(modelos,"Operar modelos del editor",null,this::abrirLaboratorio);
        for(int k=0;k<4;k++){final int f=k;item(ir,formatoIR.getItemAt(k),null,()->{formatoIR.setSelectedIndex(f);generarIntermedio();});}
        menuPrincipal.add(modelos);menuPrincipal.add(ir);
    }
    private JMenu menu(String text){JMenu m=new JMenu(text);m.setForeground(EstiloKleia.TEXTO);m.setFont(EstiloKleia.fuente(12,true));m.setBorder(BorderFactory.createEmptyBorder(5,12,5,12));return m;}
    private void item(JMenu m,String text,String shortcut,Runnable r){JMenuItem it=new JMenuItem(text);it.setBorder(BorderFactory.createEmptyBorder(9,12,9,18));it.setForeground(EstiloKleia.TEXTO);if(shortcut!=null)it.setAccelerator(KeyStroke.getKeyStroke(shortcut));it.addActionListener(e->r.run());m.add(it);}
    private void construirLayout(){
        JPanel superior=new JPanel(new BorderLayout());superior.setOpaque(false);superior.add(cabecera(),BorderLayout.NORTH);superior.add(herramientas(),BorderLayout.CENTER);add(superior,BorderLayout.NORTH);
        JScrollPane editor=EstiloKleia.scroll(codigo,EstiloKleia.NAVY);editor.setRowHeaderView(numeros);
        JPanel editorPanel=new JPanel(new BorderLayout());editorPanel.setBackground(Color.WHITE);editorPanel.add(tituloPanel("Código fuente",nombreArchivo),BorderLayout.NORTH);editorPanel.add(editor,BorderLayout.CENTER);
        editorPanel.setMinimumSize(new Dimension(320,230));
        JScrollPane tablaScroll=EstiloKleia.scroll(tabla,Color.WHITE);tablaScroll.setColumnHeaderView(tabla.getTableHeader());
        resultados.addTab("Tabla / Símbolos",tablaScroll);resultados.addTab("Reglas reconocidas",EstiloKleia.scroll(reglas,Color.WHITE));resultados.addTab("Partes del programa",EstiloKleia.scroll(partes,Color.WHITE));EstiloKleia.pestanas(resultados);
        intermedio.setEditable(false);intermedio.setFont(new Font("Monospaced",Font.PLAIN,12));intermedio.setBackground(Color.WHITE);intermedio.setMargin(new Insets(12,15,12,15));
        JPanel panelIR=new JPanel(new BorderLayout(4,4));panelIR.add(formatoIR,BorderLayout.NORTH);panelIR.add(EstiloKleia.scroll(intermedio,Color.WHITE));resultados.addTab("Intermedio",panelIR);
        formatoIR.addActionListener(e->{if(ultimoIntermedio!=null)mostrarIntermedio();});
        JPanel panelResultados=new JPanel(new BorderLayout());panelResultados.setBackground(Color.WHITE);
        JPanel cabResultados=new JPanel(new BorderLayout());cabResultados.setBackground(Color.WHITE);cabResultados.add(tituloPanel("Resultados",registros),BorderLayout.NORTH);
        JPanel opciones=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));opciones.setBackground(Color.WHITE);opciones.setBorder(BorderFactory.createEmptyBorder(0,8,6,8));
        opciones.add(EstiloKleia.boton("Tokens","lexico",EstiloKleia.AZUL,false,this::mostrarTablaTokens));opciones.add(EstiloKleia.boton("Id","tabla",EstiloKleia.AZUL,false,this::mostrarTablaId));opciones.add(EstiloKleia.boton("F. Fijas","sintactico",EstiloKleia.AZUL,false,this::mostrarTablaFunc));opciones.add(EstiloKleia.boton("F. Uso","sintactico",EstiloKleia.AZUL,false,this::mostrarTablaUso));opciones.add(EstiloKleia.boton("Fija","tabla",EstiloKleia.AZUL,false,this::mostrarTablaFija));
        cabResultados.add(opciones,BorderLayout.CENTER);panelResultados.add(cabResultados,BorderLayout.NORTH);panelResultados.add(resultados,BorderLayout.CENTER);panelResultados.setMinimumSize(new Dimension(400,230));
        JSplitPane horizontal=division(JSplitPane.HORIZONTAL_SPLIT,EstiloKleia.superficie(editorPanel),EstiloKleia.superficie(panelResultados),0.49);
        JPanel consola=new JPanel(new BorderLayout());consola.setBackground(Color.WHITE);diagnosticoEstado.setOpaque(true);diagnosticoEstado.setBackground(new Color(235,239,253));diagnosticoEstado.setBorder(BorderFactory.createEmptyBorder(5,9,5,9));consola.add(tituloPanel("Diagnóstico",diagnosticoEstado),BorderLayout.NORTH);consola.add(EstiloKleia.scroll(salida,EstiloKleia.NAVY),BorderLayout.CENTER);consola.setMinimumSize(new Dimension(300,115));
        JSplitPane vertical=division(JSplitPane.VERTICAL_SPLIT,horizontal,EstiloKleia.superficie(consola),0.75);
        JPanel centro=new JPanel(new BorderLayout());centro.setOpaque(false);centro.setBorder(BorderFactory.createEmptyBorder(0,18,14,18));centro.add(vertical);add(centro,BorderLayout.CENTER);
        JPanel pie=new JPanel(new BorderLayout());pie.setBackground(Color.WHITE);pie.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1,0,0,0,EstiloKleia.BORDE),BorderFactory.createEmptyBorder(9,20,9,20)));
        pie.add(estado,BorderLayout.WEST);JPanel datos=new JPanel(new FlowLayout(FlowLayout.RIGHT,20,0));datos.setOpaque(false);datos.add(posicion);datos.add(EstiloKleia.etiqueta("UTF-8  ·  KLEIA 1.4",12,EstiloKleia.MUTED,false));pie.add(datos,BorderLayout.EAST);add(pie,BorderLayout.SOUTH);
    }
    private JPanel cabecera(){
        JPanel p=new JPanel(new BorderLayout(16,0));p.setBackground(EstiloKleia.NAVY);p.setBorder(BorderFactory.createEmptyBorder(18,24,18,24));
        JLabel logo=new JLabel(new EstiloKleia.Icono("logo",new Color(173,164,255),38));p.add(logo,BorderLayout.WEST);
        JPanel identidad=new JPanel();identidad.setOpaque(false);identidad.setLayout(new BoxLayout(identidad,BoxLayout.Y_AXIS));identidad.add(EstiloKleia.etiqueta("KLEIA",26,Color.WHITE,true));identidad.add(Box.createVerticalStrut(3));identidad.add(EstiloKleia.etiqueta("Analizador de lenguajes formales",12,new Color(168,184,207),false));p.add(identidad,BorderLayout.CENTER);
        JPanel derecha=new JPanel();derecha.setOpaque(false);derecha.setLayout(new BoxLayout(derecha,BoxLayout.Y_AXIS));JLabel curso=EstiloKleia.etiqueta("LENGUAJES Y AUTÓMATAS II",11,new Color(182,193,219),true);curso.setAlignmentX(RIGHT_ALIGNMENT);derecha.add(curso);derecha.add(Box.createVerticalStrut(8));JLabel version=EstiloKleia.etiqueta("Léxico · Sintáctico · Semántico",12,new Color(173,164,255),false);version.setAlignmentX(RIGHT_ALIGNMENT);derecha.add(version);p.add(derecha,BorderLayout.EAST);return p;
    }
    private JPanel herramientas(){
        JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));p.setOpaque(false);p.setBorder(BorderFactory.createEmptyBorder(14,18,14,18));
        JButton nuevo=EstiloKleia.boton("Nuevo","nuevo",EstiloKleia.AZUL,false,this::nuevoArchivo),abrir=EstiloKleia.boton("Abrir","abrir",EstiloKleia.AZUL,false,this::abrirArchivo),guardar=EstiloKleia.boton("Guardar","guardar",EstiloKleia.AZUL,false,this::guardarArchivo);
        nuevo.setToolTipText("Nuevo programa · Ctrl+N");abrir.setToolTipText("Abrir archivo · Ctrl+O");guardar.setToolTipText("Guardar archivo · Ctrl+S");p.add(nuevo);p.add(abrir);p.add(guardar);p.add(Box.createHorizontalStrut(12));
        JButton lex=EstiloKleia.boton("Léxico","lexico",EstiloKleia.AZUL,false,this::ejecutarLexico),sint=EstiloKleia.boton("Sintáctico","sintactico",EstiloKleia.AZUL,false,this::ejecutarSintactico),sem=EstiloKleia.boton("Semántico","play",EstiloKleia.VIOLETA,true,this::ejecutarSemantico);
        lex.setToolTipText("Reconocer tokens · Alt+1");sint.setToolTipText("Comprobar estructura · Alt+2");sem.setToolTipText("Analizar las tres fases · F5");p.add(lex);p.add(sint);p.add(sem);
        JPanel nuevas=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));nuevas.setOpaque(false);nuevas.setBorder(BorderFactory.createEmptyBorder(0,18,12,18));
        nuevas.add(EstiloKleia.boton("Asistente","nuevo",EstiloKleia.VIOLETA,false,this::abrirAsistente));nuevas.add(EstiloKleia.boton("Operar modelos","play",EstiloKleia.AZUL,false,this::abrirLaboratorio));nuevas.add(EstiloKleia.boton("Código intermedio","tabla",EstiloKleia.AZUL,false,this::generarIntermedio));nuevas.add(EstiloKleia.boton("Correr","play",EstiloKleia.VIOLETA,true,this::correr));
        JPanel contenedor=new JPanel(new BorderLayout());contenedor.setOpaque(false);contenedor.add(p,BorderLayout.NORTH);contenedor.add(nuevas,BorderLayout.SOUTH);return contenedor;
    }
    private JPanel tituloPanel(String title,JComponent extra){JPanel p=new JPanel(new BorderLayout());p.setBackground(Color.WHITE);p.setBorder(BorderFactory.createEmptyBorder(12,15,12,15));p.add(EstiloKleia.etiqueta(title,13,EstiloKleia.TEXTO,true),BorderLayout.WEST);p.add(extra,BorderLayout.EAST);return p;}
    private JSplitPane division(int orientation,JComponent first,JComponent second,double weight){JSplitPane s=new JSplitPane(orientation,first,second);s.setBorder(BorderFactory.createEmptyBorder());s.setDividerSize(12);s.setResizeWeight(weight);s.setContinuousLayout(true);s.setBackground(EstiloKleia.FONDO);return s;}
    private void actualizarNombre(){nombreArchivo.setText((archivoActual==null?"Sin guardar":archivoActual.getName())+(modificado?" *":""));nombreArchivo.setToolTipText(archivoActual==null?"Programa nuevo":archivoActual.getAbsolutePath());}
    private void actualizarEstado(String texto){
        estado.setText(texto);String lower=texto.toLowerCase(java.util.Locale.ROOT);boolean error=lower.contains("error")||lower.contains("corrige"),correcto=lower.contains("correcto"),aviso=correcto&&(lower.contains("semantico")||lower.contains("semántico"))&&ultimoSemantico!=null&&!ultimoSemantico.avisos.isEmpty();
        Color color=error?EstiloKleia.ROJO:aviso?EstiloKleia.AMBAR:correcto?EstiloKleia.VERDE:EstiloKleia.AZUL;estado.setForeground(color);estado.setIcon(new Punto(color));estado.setIconTextGap(8);
        diagnosticoEstado.setText(error?"Rechazado":aviso?"Correcto con avisos":correcto?"Correcto":"Sin análisis");diagnosticoEstado.setForeground(color);diagnosticoEstado.setBackground(error?new Color(253,234,238):aviso?new Color(255,244,220):correcto?new Color(229,246,238):new Color(235,239,253));
        salida.setForeground(error?new Color(255,158,177):aviso?new Color(246,209,143):correcto?new Color(132,226,190):new Color(207,219,236));
    }
    private static final class Punto implements Icon {final Color color;Punto(Color c){color=c;}public int getIconWidth(){return 8;}public int getIconHeight(){return 8;}public void paintIcon(Component c,Graphics g,int x,int y){g.setColor(color);g.fillOval(x,y,8,8);}}
    // ACCIONES DE ARCHIVO
    private void nuevoArchivo() {
        codigo.setText("programa Nuevo {\n\n}\n");
        archivoActual = null;
        modificado = false;
        actualizarNombre();
        codigo.reiniciarHistorial();
        salida.setText("");
        reglas.setText("");
        partes.setText("");
        modeloTabla.setRowCount(0);
        actualizarEstado("Nuevo archivo creado.");
    }

    private void abrirArchivo() {
        JFileChooser selector = new JFileChooser(new File("examples"));
        if (selector.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                archivoActual = selector.getSelectedFile();
                codigo.setText(Analizador.leer(archivoActual.getAbsolutePath()));
                modificado = false;
                actualizarNombre();
                codigo.reiniciarHistorial();
                salida.setText("");
                reglas.setText("");
                partes.setText("");
                modeloTabla.setRowCount(0);
                actualizarEstado("Archivo cargado: " + archivoActual.getName());
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Error al abrir", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void guardarArchivo() {
        if (archivoActual == null) {
            JFileChooser selector = new JFileChooser(new File("examples"));
            if (selector.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                archivoActual = selector.getSelectedFile();
                if (!archivoActual.getName().contains(".")) archivoActual = new File(archivoActual.getParentFile(), archivoActual.getName()+".kleia");
            } else {
                return;
            }
        }
        try (FileWriter fw = new FileWriter(archivoActual, StandardCharsets.UTF_8)) {
            fw.write(codigo.getText());
            modificado = false;
            actualizarNombre();
            actualizarEstado("Archivo guardado: " + archivoActual.getName());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Error al guardar", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ACCIONES DE COMPILACION
    private void generarIntermedio(){
        procesarAnalisisBase();ultimoIntermedio=null;intermedio.setText("");
        try{ultimoIntermedio=CodigoIntermedio.generar(ultimoInforme);mostrarIntermedio();resultados.setSelectedIndex(3);salida.setText("CODIGO INTERMEDIO GENERADO\nLexico, sintaxis y semantica correctos.\nLas cuatro vistas representan el mismo programa; no son una ejecucion.\nLas llamadas nativas y los modelos se conservan como primitivas de IR.");actualizarEstado("Codigo intermedio correcto.");}
        catch(IllegalArgumentException ex){salida.setText(ex.getMessage()+"\n"+ultimoInforme.mensaje+(ultimoSemantico==null?"":"\n"+String.join("\n",ultimoSemantico.errores)));actualizarEstado("Hay errores: generacion bloqueada.");}
    }
    private void mostrarIntermedio(){intermedio.setText(LaboratorioModelos.formatear(ultimoIntermedio,formatoIR.getSelectedIndex()));intermedio.setCaretPosition(0);}
    private String nombrePrograma(){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\bprograma\\s+([A-Za-z][A-Za-z0-9_]*)").matcher(codigo.getText());
        return m.find()?m.group(1):"KLEIA";
    }
    /** Flujo completo: TAC -> ASM 8086 -> OBJ -> EXE -> ejecucion en DOSBox. */
    private void correr(){
        procesarAnalisisBase();
        if(!ultimoInforme.lexicoCorrecto||!ultimoInforme.sintaxisCorrecta||ultimoSemantico==null||!ultimoSemantico.correcto){
            salida.setText("No se puede ejecutar: corrige lexico, sintaxis y semantica.\n"+ultimoInforme.mensaje+
                (ultimoSemantico==null?"":"\n"+String.join("\n",ultimoSemantico.errores)));
            actualizarEstado("Hay errores: ejecucion bloqueada.");
            return;
        }
        try{
            ultimoIntermedio=CodigoIntermedio.generar(ultimoInforme);
            final GeneradorCodigo.Resultado generado=GeneradorCodigo.generar(ultimoIntermedio,nombrePrograma());
            mostrarIntermedio();resultados.setSelectedIndex(3);
            if(!generado.correcto()){
                salida.setText("GENERACION 8086 BLOQUEADA\n"+String.join("\n",generado.errores)+
                    (generado.avisos.isEmpty()?"":"\n"+String.join("\n",generado.avisos)));
                actualizarEstado("Hay errores en la generacion 8086.");
                return;
            }
            final String nombre=nombrePrograma();
            salida.setText("CODIGO 8086 GENERADO\nTraduccion TAC -> ensamblador completada.\nEnsamblando con JWasm y enlazando con JWlink...\nEjecutando el .EXE en DOSBox...");
            actualizarEstado("Ejecucion en curso.");
            new SwingWorker<Toolchain8086.Resultado,Void>(){
                @Override protected Toolchain8086.Resultado doInBackground(){return Toolchain8086.ejecutar(generado.asm,nombre,"",20);}
                @Override protected void done(){
                    try{
                        Toolchain8086.Resultado r=get();
                        salida.setText((r.correcto?"FLUJO .ASM -> .OBJ -> .EXE -> EJECUCION CORRECTA\n":"ERROR EN EL FLUJO .ASM -> .OBJ -> .EXE -> EJECUCION\n")+r.resumen());
                        salida.setCaretPosition(0);
                        actualizarEstado(r.correcto?"Ejecucion correcta: programa correcto.":"Error de ensamblado, enlazado o ejecucion.");
                    }catch(Exception ex){
                        salida.setText("ERROR AL EJECUTAR\n"+(ex.getMessage()==null?ex.toString():ex.getMessage()));
                        actualizarEstado("Error de ejecucion.");
                    }
                }
            }.execute();
        }catch(IllegalArgumentException ex){
            salida.setText("No se puede ejecutar: "+ex.getMessage());
            actualizarEstado("Hay errores: ejecucion bloqueada.");
        }
    }
    private void abrirAsistente(){dialogo("KLEIA | Asistente por opciones",new AsistenteModelos(this::usarCodigoGenerado));}
    private void abrirLaboratorio(){
        try{dialogo("KLEIA | Laboratorio de modelos",new LaboratorioModelos(codigo.getText(),this::usarCodigoGenerado));}
        catch(IllegalArgumentException ex){ejecutarSemantico();salida.append("\n"+ex.getMessage());}
    }
    private boolean usarCodigoGenerado(String texto){
        if(modificado&&JOptionPane.showConfirmDialog(this,"Se reemplazara el contenido actual. ¿Continuar?", "Conservar tu trabajo",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return false;
        codigo.setText(texto);archivoActual=null;modificado=true;actualizarNombre();ejecutarSemantico();return true;
    }
    private void dialogo(String titulo,JPanel contenido){
        JDialog d=new JDialog(SwingUtilities.getWindowAncestor(this),titulo,Dialog.ModalityType.APPLICATION_MODAL);d.setContentPane(contenido);d.pack();Dimension pantalla=Toolkit.getDefaultToolkit().getScreenSize();d.setSize(Math.min(d.getWidth(),pantalla.width-60),Math.min(d.getHeight(),pantalla.height-80));d.setLocationRelativeTo(this);d.setVisible(true);
    }
    private void procesarAnalisisBase() {
        ultimoInforme = Analizador.analizar(codigo.getText());
        ultimoSemantico = ultimoInforme.semantico;
        reglas.setText(String.join("\n", ultimoInforme.reglas));
        reglas.setCaretPosition(0);
        partes.setText(String.join("\n", ultimoInforme.partes));
        partes.setCaretPosition(0);
    }

    private void ejecutarLexico() {
        procesarAnalisisBase();
        mostrarTablaTokens();
        resultados.setSelectedIndex(0);

        if (ultimoInforme.lexicoCorrecto) {
            salida.setText("ANÁLISIS LÉXICO CORRECTO\nSe reconocieron " + ultimoInforme.tokens.size() + " tokens sin errores léxicos.");
            actualizarEstado("Léxico correcto.");
        } else {
            salida.setText("ERROR LÉXICO:\n" + ultimoInforme.mensaje);
            actualizarEstado("Error léxico detectado.");
        }
        salida.setCaretPosition(0);
    }

    private void ejecutarSintactico() {
        procesarAnalisisBase();
        mostrarTablaTokens();
        reglas.setText(String.join("\n", ultimoInforme.reglas));
        reglas.setCaretPosition(0);

        if (ultimoInforme.sintaxisCorrecta) {
            salida.setText("ANÁLISIS SINTÁCTICO CORRECTO\nEl programa respeta la gramática formal de KLEIA.\n\n" + ultimoInforme.mensaje);
            actualizarEstado("Sintáctico correcto.");
        } else {
            salida.setText("ERROR SINTÁCTICO:\n" + ultimoInforme.mensaje);
            actualizarEstado("Error sintáctico detectado.");
        }
        salida.setCaretPosition(0);
    }

    private void ejecutarSemantico() {
        procesarAnalisisBase();
        

        if (!ultimoInforme.lexicoCorrecto) {
            salida.setText("No se puede realizar el análisis semántico debido a errores léxicos previos:\n" + ultimoInforme.mensaje);
            actualizarEstado("Error léxico.");
            return;
        }

        if (!ultimoInforme.sintaxisCorrecta) {
            salida.setText("No se puede realizar el análisis semántico debido a errores sintácticos previos:\n" + ultimoInforme.mensaje);
            actualizarEstado("Error sintáctico.");
            return;
        }

        mostrarTablaId();
        StringBuilder diagnostico = new StringBuilder(ultimoSemantico.correcto
                ? "ANALISIS SEMANTICO CORRECTO\nComprobaciones estaticas completadas. No se ejecuta KLEIA.\n"
                : "ERRORES SEMANTICOS ENCONTRADOS (" + ultimoSemantico.errores.size() + "):\n");
        for (String e : ultimoSemantico.errores) diagnostico.append(e).append("\n");
        if (!ultimoSemantico.avisos.isEmpty()) diagnostico.append("\nAVISOS Y COMPROBACIONES PENDIENTES PARA EJECUCION\n");
        for (String a : ultimoSemantico.avisos) diagnostico.append(a).append("\n");
        salida.setText(diagnostico.toString());
        actualizarEstado(ultimoSemantico.correcto ? "Semantico correcto." : "Hay errores semanticos.");
        salida.setCaretPosition(0);
    }

    private void mostrarPartes() {
        if (ultimoInforme == null) procesarAnalisisBase();
        if (ultimoInforme.partes.isEmpty()) {
            salida.setText("No se pudieron delimitar las partes: corrige el lexico y la sintaxis.\n" + ultimoInforme.mensaje);
            actualizarEstado("Hay un error para corregir.");
            return;
        }
        resultados.setSelectedIndex(2);
        actualizarEstado("Partes del programa delimitadas.");
    }

    // ACCIONES DE TABLAS DE SIMBOLOS (T.S.)
    private void mostrarTablaTokens() {
        if (ultimoInforme == null) procesarAnalisisBase();
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Línea", "Columna", "Token", "Lexema"});
        tabla.getColumnModel().getColumn(0).setPreferredWidth(50);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(60);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(140);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(220);

        for (Token t : ultimoInforme.tokens) {
            modeloTabla.addRow(new Object[]{t.beginLine, t.beginColumn, Analizador.nombre(t), Analizador.visible(t.image)});
        }
        resultados.setTitleAt(0, "Tokens");
    }

    private boolean prepararTablas() {
        if (ultimoInforme == null) procesarAnalisisBase();
        if (ultimoSemantico == null) { salida.setText("Corrige primero el lexico y la sintaxis.\n"+ultimoInforme.mensaje); actualizarEstado("Hay un error para corregir."); return false; }
        return true;
    }

    private void mostrarTablaFija() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Palabra Reservada", "Tipo", "Categoría"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaFija) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria});
        }
        resultados.setTitleAt(0, "T.S. Fija");
        resultados.setSelectedIndex(0);
    }

    private void mostrarTablaId() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Identificador", "Tipo", "Categoría", "Ámbito", "Línea"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaId) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea});
        }
        resultados.setTitleAt(0, "T.S. Identificadores");
        resultados.setSelectedIndex(0);
    }

    private void mostrarTablaFunc() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Función", "Tipo Retorno", "Parámetros", "Ámbito"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaFunc) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.infoExtra, s.ambito});
        }
        resultados.setTitleAt(0, "T.S. Funciones Fijas");
        resultados.setSelectedIndex(0);
    }

    private void mostrarTablaFuncUsuario() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Función", "Tipo Retorno", "Ámbito", "Línea", "Parámetros"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaFuncUsuario) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.ambito, s.linea, s.infoExtra});
        }
        resultados.setTitleAt(0, "T.S. Funciones del Usuario");
        resultados.setSelectedIndex(0);
    }

    private void mostrarTablaModelo() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Modelo", "Tipo", "Categoría", "Ámbito", "Línea", "Info"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaModelo) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea, s.infoExtra});
        }
        resultados.setTitleAt(0, "T.S. Modelos");
        resultados.setSelectedIndex(0);
    }

    private void mostrarTablaUso() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Función", "Tipo Retorno", "Categoría", "Ámbito", "Línea"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaUso) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea});
        }
        resultados.setTitleAt(0, "T.S. Funciones del Programa");
        resultados.setSelectedIndex(0);
    }

    public static void abrir(){
        SwingUtilities.invokeLater(()->{
            EstiloKleia.configurar();VentanaKleia vista=new VentanaKleia();
            JFrame frame=new JFrame("KLEIA | Léxico, sintáctico y semántico");frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);frame.setIconImage(EstiloKleia.iconoAplicacion());frame.setJMenuBar(vista.menus());frame.setContentPane(vista);
            Dimension pantalla=Toolkit.getDefaultToolkit().getScreenSize();frame.setMinimumSize(new Dimension(Math.min(1060,pantalla.width-40),Math.min(680,pantalla.height-50)));frame.setSize(Math.min(1280,pantalla.width-60),Math.min(860,pantalla.height-70));frame.setLocationRelativeTo(null);frame.setVisible(true);vista.codigo.requestFocusInWindow();
        });
    }
}
