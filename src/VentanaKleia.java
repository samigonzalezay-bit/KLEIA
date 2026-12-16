import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.Element;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.EnumSet;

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
    private CodigoIntermedio.Resultado ultimoOptimizado;
    private final JCheckBox formatoOptimizado=new JCheckBox("IR optimizado");
    private final JTabbedPane navegacion=new JTabbedPane();
    private final java.util.Map<String,JPanel> paginas=new java.util.LinkedHashMap<>();
    private final java.util.Map<String,JTabbedPane> grupos=new java.util.LinkedHashMap<>();
    private final java.util.Map<String,JLabel> indicadores=new java.util.LinkedHashMap<>();
    private JComponent panelIR;
    private final JTextArea entradaDOS=new JTextArea(5,28);
    private final EnumSet<Optimizador.Tecnica> tecnicas=EnumSet.allOf(Optimizador.Tecnica.class);
    private final JCheckBoxMenuItem usarOptimizado=new JCheckBoxMenuItem("Generar desde el IR optimizado");
    private final JCheckBoxMenuItem usarMirilla=new JCheckBoxMenuItem("Aplicar mirilla ASM");
    private SwingWorker<?,?> trabajo;
    private final java.util.Map<String,GeneradorCodigo.Ubicacion> ubicaciones=new java.util.HashMap<>();
    private final EditorKleia.Numeros numeros = new EditorKleia.Numeros(codigo);
    private final DefaultTableModel modeloTabla = new DefaultTableModel(
        new Object[]{"Línea", "Columna", "Token", "Lexema"},0) {
        private static final long serialVersionUID=1L;
        @Override public boolean isCellEditable(int fila,int col){return false;}
    };
    private final JTable tabla=new JTable(modeloTabla);
    private final JComboBox<String> categorias=new JComboBox<>(new String[]{"Identificadores","Modelos","Funciones del usuario","Funciones utilizadas","Errores y avisos"});
    private final JTextArea estadoTablas=VistasCompilador.texto("");
    private JTabbedPane tablas;
    private final JTabbedPane resultados=new JTabbedPane();
    private JSplitPane divisionConsola;
    private JButton alternarConsola;
    private int alturaConsola=120;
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
        salida.setText("Abre un archivo, escribe tu programa o usa el asistente.\nCompilar prepara las vistas. Correr también ejecuta cuando el destino 8086 lo permite.");
    }
    JMenuBar menus(){return menuPrincipal;}
    private void configurarEditor(){
        colorTimer.setRepeats(false);
        codigo.setText("programa Ejemplo {\n    entero cantidad = 10;\n    cadena mensaje = \"Total\";\n    mostrar(mensaje);\n}\n");
        salida.setEditable(false);salida.setLineWrap(true);salida.setWrapStyleWord(true);salida.setFont(new Font("Monospaced",Font.PLAIN,13));salida.setBackground(EstiloKleia.NAVY);salida.setForeground(new Color(207,219,236));salida.setMargin(new Insets(13,18,16,18));salida.setCaretColor(Color.WHITE);
        reglas.setEditable(false);reglas.setFont(new Font("Monospaced",Font.PLAIN,13));reglas.setBackground(EstiloKleia.PANEL);reglas.setForeground(EstiloKleia.TEXTO);reglas.setMargin(new Insets(12,15,12,15));
        partes.setEditable(false);partes.setFont(new Font("Monospaced",Font.PLAIN,13));partes.setBackground(EstiloKleia.PANEL);partes.setForeground(EstiloKleia.TEXTO);partes.setMargin(new Insets(12,15,12,15));
        codigo.getDocument().addDocumentListener(new DocumentListener(){
            private void cambio(){if(trabajo!=null){trabajo.cancel(true);trabajo=null;}limpiarResultados("Código modificado. Compila o corre para actualizar.");modificado=true;actualizarNombre();actualizarEstado("Código modificado.");colorTimer.restart();numeros.revalidate();numeros.repaint();}
            public void insertUpdate(DocumentEvent e){cambio();}public void removeUpdate(DocumentEvent e){cambio();}public void changedUpdate(DocumentEvent e){}
        });
        codigo.addCaretListener(e->{Element root=codigo.getDocument().getDefaultRootElement();int line=root.getElementIndex(e.getDot());int col=e.getDot()-root.getElement(line).getStartOffset();posicion.setText("Ln "+(line+1)+", Col "+(col+1));numeros.repaint();});
        modeloTabla.addTableModelListener(e->registros.setText(modeloTabla.getRowCount()+" registros"));
        EstiloKleia.tabla(tabla);tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        atajo("control N",this::nuevoArchivo);atajo("control O",this::abrirArchivo);atajo("control S",this::guardarArchivo);atajo("F5",()->conAnalisis(this::ejecutarSemantico));
    }
    private void atajo(String tecla,Runnable tarea){String id="kleia."+tecla;getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(tecla),id);getActionMap().put(id,new AbstractAction(){private static final long serialVersionUID=1L;public void actionPerformed(java.awt.event.ActionEvent e){tarea.run();}});}
    private void configurarMenu(){
        menuPrincipal=new JMenuBar();menuPrincipal.setBackground(EstiloKleia.PANEL);menuPrincipal.setBorder(BorderFactory.createEmptyBorder(3,12,3,12));
        JMenu archivo=menu("Archivo"),edicion=menu("Edición"),compilar=menu("Compilar"),ts=menu("Tablas");
        item(archivo,"Nuevo","control N",this::nuevoArchivo);item(archivo,"Abrir","control O",this::abrirArchivo);item(archivo,"Guardar","control S",this::guardarArchivo);
        item(archivo,"Guardar como","control shift S",()->guardar(true));
        item(edicion,"Deshacer",null,()->editar("deshacer"));item(edicion,"Rehacer",null,()->editar("rehacer"));
        item(edicion,"Copiar",null,codigo::copy);item(edicion,"Cortar",null,codigo::cut);item(edicion,"Pegar",null,codigo::paste);item(edicion,"Seleccionar todo",null,codigo::selectAll);
        item(edicion,"Buscar y reemplazar","control F",this::buscar);
        item(compilar,"Compilar","F6",()->compilarVista("Compilar",null));
        item(compilar,"A. Léxico","alt 1",()->conAnalisis(this::ejecutarLexico));item(compilar,"A. Sintáctico","alt 2",()->conAnalisis(this::ejecutarSintactico));item(compilar,"A. Semántico","F5",()->conAnalisis(this::ejecutarSemantico));item(compilar,"Partes del programa",null,()->conAnalisis(this::mostrarPartes));
        item(compilar,"Cancelar proceso actual","shift ESCAPE",this::cancelarTrabajo);
        item(ts,"Fija",null,this::mostrarTablaFija);item(ts,"Id",null,()->conAnalisis(this::mostrarTablaId));item(ts,"Modelos",null,()->conAnalisis(this::mostrarTablaModelo));item(ts,"Func. Fijas",null,this::mostrarTablaFunc);item(ts,"Func. Usuario",null,()->conAnalisis(this::mostrarTablaFuncUsuario));item(ts,"Func. Uso",null,()->conAnalisis(this::mostrarTablaUso));
        menuPrincipal.add(archivo);menuPrincipal.add(edicion);menuPrincipal.add(compilar);
        JMenu modelos=menu("Modelos"),u1=menu("Semántica"),ir=menu("Intermedio"),u3=menu("Optimización"),u4=menu("Intel 8086"),ayuda=menu("Ayuda"),vistas=menu("Vistas y opciones");
        item(modelos,"Asistente por opciones",null,this::abrirAsistente);item(modelos,"Operar modelos del editor",null,this::abrirLaboratorio);
        for(int k=0;k<4;k++){final int f=k;item(ir,formatoIR.getItemAt(k),null,()->{formatoIR.setSelectedIndex(f);compilarVista("Intermedio",null);});}
        item(u1,"Tabla de símbolos",null,()->conAnalisis(this::mostrarTablaId));
        item(u1,"Árbol de expresiones y notaciones",null,this::mostrarExpresiones);
        item(u1,"Ámbitos, usos y memoria",null,()->compilarVista("Ámbitos",null));
        item(u3,"Líderes, bloques y grafo",null,()->compilarVista("Flujo",null));
        item(u3,"Optimizar",null,()->compilarVista("Optimización",null));
        JMenu opciones=menu("Técnicas activas");
        for(var t:Optimizador.Tecnica.values()){
            JCheckBoxMenuItem m=new JCheckBoxMenuItem(t.titulo,true);
            m.addActionListener(e->{if(m.isSelected())tecnicas.add(t);else tecnicas.remove(t);});opciones.add(m);
        }
        u3.add(opciones);
        item(u4,"Ensamblador, memoria y registros",null,()->compilarVista("Ensamblador",null));
        item(u4,"Entrada y salida",null,()->{seleccionar("Entrada DOS");resultados.setSelectedIndex(1);mostrarConsola(true);});
        item(u4,"Ensamblar (.OBJ)",null,()->compilarVista("Ensamblador",Toolchain8086.Etapa.ENSAMBLAR));
        item(u4,"Enlazar (.EXE)",null,()->compilarVista("Ensamblador",Toolchain8086.Etapa.ENLAZAR));
        item(u4,"Ejecutar (flujo completo)",null,this::correr);
        u4.add(usarOptimizado);u4.add(usarMirilla);
        item(ayuda,"Documentación y ejemplos",null,this::ayuda);
        for(JMenu m:new JMenu[]{ts,modelos,u1,ir,u3,u4,ayuda})vistas.add(m);
        menuPrincipal.add(vistas);
    }
    private JMenu menu(String text){JMenu m=new JMenu(text);m.setForeground(EstiloKleia.TEXTO);m.setFont(EstiloKleia.fuente(12,true));m.setBorder(BorderFactory.createEmptyBorder(5,12,5,12));return m;}
    private void item(JMenu m,String text,String shortcut,Runnable r){JMenuItem it=new JMenuItem(text);it.setBorder(BorderFactory.createEmptyBorder(9,12,9,18));it.setForeground(EstiloKleia.TEXTO);if(shortcut!=null)it.setAccelerator(KeyStroke.getKeyStroke(shortcut));it.addActionListener(e->r.run());m.add(it);}
    private void construirLayout(){
        JPanel superior=new JPanel(new BorderLayout());superior.setOpaque(false);superior.add(cabecera(),BorderLayout.NORTH);superior.add(herramientas(),BorderLayout.CENTER);add(superior,BorderLayout.NORTH);
        JScrollPane editor=EstiloKleia.scroll(codigo,EstiloKleia.NAVY);editor.setRowHeaderView(numeros);
        JPanel editorPanel=new JPanel(new BorderLayout());editorPanel.setBackground(EstiloKleia.PANEL);editorPanel.add(tituloPanel("CÓDIGO FUENTE",nombreArchivo),BorderLayout.NORTH);editorPanel.add(editor,BorderLayout.CENTER);
        editorPanel.setMinimumSize(new Dimension(320,230));
        EstiloKleia.pestanas(resultados);resultados.addTab("Diagnóstico y salida",EstiloKleia.scroll(salida,EstiloKleia.NAVY));
        intermedio.setEditable(false);intermedio.setFont(new Font("Monospaced",Font.PLAIN,12));intermedio.setMargin(new Insets(12,15,12,15));
        JPanel exportacion=new JPanel(new BorderLayout(4,4)), controlesIR=new JPanel(new FlowLayout(FlowLayout.LEFT));panelIR=exportacion;
        controlesIR.add(formatoIR);
        formatoOptimizado.setEnabled(false);formatoOptimizado.addActionListener(e->mostrarIntermedio());controlesIR.add(formatoOptimizado);
        controlesIR.add(EstiloKleia.boton("Copiar","tabla",EstiloKleia.AZUL,false,()->copiarTexto(exportableIR())));
        controlesIR.add(EstiloKleia.boton("Exportar","guardar",EstiloKleia.AZUL,false,()->guardarTexto(exportableIR(),"intermedio.txt")));
        exportacion.add(controlesIR,BorderLayout.NORTH);exportacion.add(new JScrollPane(intermedio));
        JPanel consolaDOS=new JPanel(new BorderLayout(6,6));
        consolaDOS.add(new JLabel("Entrada DOS: escribe una respuesta por línea antes de Correr."),BorderLayout.NORTH);
        consolaDOS.add(new JScrollPane(entradaDOS));
        consolaDOS.add(EstiloKleia.boton("Ejecutar con esta entrada","play",EstiloKleia.VIOLETA,true,this::correr),BorderLayout.SOUTH);
        resultados.addTab("Entrada DOS",consolaDOS);
        formatoIR.addActionListener(e->{if(ultimoIntermedio!=null)mostrarIntermedio();});
        grupo("Editor","Editor","Asistente","Ayuda");
        grupo("Análisis","Léxico","Sintáctico","Semántico","Tablas");
        grupo("Simulación","Ejercicios","Operar modelos");
        for(String nombre:new String[]{"Código intermedio","Optimización","Ensamblador"})navegacion.addTab(nombre,pagina(nombre));
        grupo("Ensamblador","Ensamblador","Memoria y registros","Entrada DOS");
        EstiloKleia.pestanas(navegacion,true);
        publicar("Editor",editorPanel);publicar("Tablas",crearTablas());limpiarResultados("Compila o corre el programa para ver los resultados.");
        JTextArea entradaCompartida=new JTextArea();entradaCompartida.setDocument(entradaDOS.getDocument());
        JPanel entradaPanel=new JPanel(new BorderLayout());entradaPanel.add(new JLabel("Una respuesta por línea. Para una cadena vacía, deja una línea en blanco con Intro."),BorderLayout.NORTH);entradaPanel.add(EstiloKleia.scroll(entradaCompartida,EstiloKleia.NAVY));publicar("Entrada DOS",entradaPanel);
        JPanel consola=new JPanel(new BorderLayout());consola.setBackground(EstiloKleia.PANEL);
        JPanel acciones=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));acciones.add(diagnosticoEstado);
        alternarConsola=DiagramaKleia.boton("Contraer consola",()->mostrarConsola(!resultados.isVisible()));acciones.add(alternarConsola);
        JPanel titulo=tituloPanel("CONSOLA",acciones);titulo.setBorder(BorderFactory.createEmptyBorder(2,14,2,8));
        consola.add(titulo,BorderLayout.NORTH);consola.add(resultados,BorderLayout.CENTER);
        JComponent marcoConsola=EstiloKleia.superficie(consola);navegacion.setMinimumSize(new Dimension(0,210));
        divisionConsola=EstiloKleia.division(JSplitPane.VERTICAL_SPLIT,navegacion,marcoConsola,1);
        mostrarConsola(false);
        alternarConsola.setToolTipText("Arrastra el divisor para cambiar la altura de la consola");
        resultados.addChangeListener(e->{if(resultados.getSelectedIndex()==1&&resultados.isVisible())mostrarConsola(true);});
        JPanel centro=new JPanel(new BorderLayout());centro.setOpaque(false);centro.setBorder(BorderFactory.createEmptyBorder(0,12,8,12));centro.add(divisionConsola);add(centro,BorderLayout.CENTER);
        JPanel pie=new JPanel(new BorderLayout());pie.setBackground(EstiloKleia.PANEL);pie.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1,0,0,0,EstiloKleia.BORDE),BorderFactory.createEmptyBorder(9,20,9,20)));
        pie.add(estado,BorderLayout.WEST);JPanel datos=new JPanel(new FlowLayout(FlowLayout.RIGHT,20,0));datos.setOpaque(false);datos.add(posicion);datos.add(EstiloKleia.etiqueta("UTF-8  ·  KLEIA 1.4",12,EstiloKleia.MUTED,false));pie.add(datos,BorderLayout.EAST);add(pie,BorderLayout.SOUTH);
    }
    private void mostrarConsola(boolean mostrar){
        JComponent marco=(JComponent)divisionConsola.getBottomComponent();
        if(!mostrar&&resultados.isVisible()&&marco.getHeight()>=95)alturaConsola=marco.getHeight();
        alternarConsola.setText(mostrar?"Contraer consola":"Expandir consola");
        int minima=mostrar?95:Math.max(32,alternarConsola.getPreferredSize().height+9);
        int deseada=mostrar?Math.max(alturaConsola,resultados.getSelectedIndex()==1?168:95):minima;
        if(mostrar&&resultados.isVisible())deseada=Math.max(deseada,marco.getHeight());
        resultados.setVisible(mostrar);marco.setMinimumSize(new Dimension(0,minima));marco.setPreferredSize(new Dimension(0,deseada));
        divisionConsola.setDividerSize(mostrar?9:0);
        int espacio=divisionConsola.getHeight()-divisionConsola.getDividerSize();
        if(espacio>0)divisionConsola.setDividerLocation(Math.max(0,Math.min(espacio-minima,Math.max(navegacion.getMinimumSize().height,espacio-deseada))));
        divisionConsola.revalidate();
    }
    private JPanel cabecera(){
        JPanel p=new JPanel(new BorderLayout(16,0));p.setBackground(EstiloKleia.NAVY);p.setBorder(BorderFactory.createEmptyBorder(5,20,5,20));
        JLabel logo=new JLabel(new EstiloKleia.Icono("logo",new Color(173,164,255),38));p.add(logo,BorderLayout.WEST);
        JPanel identidad=new JPanel();identidad.setOpaque(false);identidad.setLayout(new BoxLayout(identidad,BoxLayout.Y_AXIS));identidad.add(EstiloKleia.etiqueta("KLEIA",26,Color.WHITE,true));identidad.add(Box.createVerticalStrut(3));identidad.add(EstiloKleia.etiqueta("Analizador de lenguajes formales",12,new Color(168,184,207),false));p.add(identidad,BorderLayout.CENTER);
        JPanel derecha=new JPanel();derecha.setOpaque(false);derecha.setLayout(new BoxLayout(derecha,BoxLayout.Y_AXIS));JLabel curso=EstiloKleia.etiqueta("LENGUAJES Y AUTÓMATAS II",11,new Color(182,193,219),true);curso.setAlignmentX(RIGHT_ALIGNMENT);derecha.add(curso);derecha.add(Box.createVerticalStrut(8));JLabel version=EstiloKleia.etiqueta("Léxico · Sintáctico · Semántico",12,new Color(173,164,255),false);version.setAlignmentX(RIGHT_ALIGNMENT);derecha.add(version);p.add(derecha,BorderLayout.EAST);return p;
    }
    private JPanel herramientas(){
        JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));p.setOpaque(false);p.setBorder(BorderFactory.createEmptyBorder(9,18,9,18));
        JButton nuevo=EstiloKleia.boton("Nuevo","nuevo",EstiloKleia.AZUL,false,this::nuevoArchivo),abrir=EstiloKleia.boton("Abrir","abrir",EstiloKleia.AZUL,false,this::abrirArchivo),guardar=EstiloKleia.boton("Guardar","guardar",EstiloKleia.AZUL,false,this::guardarArchivo);
        nuevo.setToolTipText("Nuevo programa · Ctrl+N");abrir.setToolTipText("Abrir archivo · Ctrl+O");guardar.setToolTipText("Guardar archivo · Ctrl+S");p.add(nuevo);p.add(abrir);p.add(guardar);
        p.add(EstiloKleia.boton("Asistente","nuevo",EstiloKleia.AZUL,false,this::abrirAsistente));p.add(EstiloKleia.boton("Ayuda","check",EstiloKleia.AZUL,false,this::ayuda));
        p.add(EstiloKleia.boton("Correr","play",EstiloKleia.VIOLETA,true,this::correr));
        JPanel nuevas=new JPanel(new FlowLayout(FlowLayout.LEFT,12,2));nuevas.setOpaque(false);nuevas.setBorder(BorderFactory.createEmptyBorder(0,8,2,8));
        for(String nombre:new String[]{"TOKENS","SÍMBOLOS","ERRORES","MODELOS","EXPRESIONES","ANÁLISIS","EJECUCIÓN"}){
            JPanel card=new JPanel(new BorderLayout(5,0));card.setOpaque(false);
            card.add(EstiloKleia.etiqueta(nombre,10,EstiloKleia.MUTED,true),BorderLayout.WEST);JLabel valor=EstiloKleia.etiqueta("—",11,EstiloKleia.AZUL,true);card.add(valor);indicadores.put(nombre,valor);nuevas.add(card);
        }
        JPanel contenedor=new JPanel(new BorderLayout());contenedor.setOpaque(false);contenedor.add(p,BorderLayout.NORTH);contenedor.add(nuevas,BorderLayout.SOUTH);return contenedor;
    }
    private JPanel tituloPanel(String title,JComponent extra){JPanel p=new JPanel(new BorderLayout());p.setBackground(EstiloKleia.PANEL);p.setBorder(BorderFactory.createEmptyBorder(8,14,8,14));p.add(EstiloKleia.etiqueta(title,12,EstiloKleia.AZUL,true),BorderLayout.WEST);p.add(extra,BorderLayout.EAST);return p;}
    private void actualizarNombre(){nombreArchivo.setText((archivoActual==null?"Sin guardar":archivoActual.getName())+(modificado?" *":""));nombreArchivo.setToolTipText(archivoActual==null?"Programa nuevo":archivoActual.getAbsolutePath());}
    private void actualizarEstado(String texto){
        estado.setText(texto);String lower=texto.toLowerCase(java.util.Locale.ROOT);boolean error=lower.contains("error")||lower.contains("corrige"),correcto=lower.contains("correcto"),aviso=correcto&&(lower.contains("semantico")||lower.contains("semántico"))&&ultimoSemantico!=null&&!ultimoSemantico.avisos.isEmpty();
        Color color=error?EstiloKleia.ROJO:aviso?EstiloKleia.AMBAR:correcto?EstiloKleia.VERDE:EstiloKleia.AZUL;estado.setForeground(color);estado.setIcon(new Punto(color));estado.setIconTextGap(8);
        diagnosticoEstado.setText(texto);diagnosticoEstado.setForeground(color);
        salida.setForeground(error?new Color(255,158,177):aviso?new Color(246,209,143):correcto?new Color(132,226,190):new Color(207,219,236));
    }
    private static final class Punto implements Icon {final Color color;Punto(Color c){color=c;}public int getIconWidth(){return 8;}public int getIconHeight(){return 8;}public void paintIcon(Component c,Graphics g,int x,int y){g.setColor(color);g.fillOval(x,y,8,8);}}
    // ACCIONES DE ARCHIVO
    private void nuevoArchivo() {
        if(!confirmarReemplazo())return;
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
        seleccionar("Editor");codigo.requestFocusInWindow();
    }

    private void abrirArchivo() {
        JFileChooser selector = new JFileChooser(new File("examples"));
        if (selector.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            cargarArchivo(selector.getSelectedFile());
        }
    }
    private void cargarArchivo(File archivo){
            if(!confirmarReemplazo())return;
            try {
                String texto=Analizador.leer(archivo.getAbsolutePath());
                codigo.setText(texto);archivoActual=archivo;
                modificado = false;
                actualizarNombre();
                codigo.reiniciarHistorial();
                salida.setText("");
                reglas.setText("");
                partes.setText("");
                modeloTabla.setRowCount(0);
                actualizarEstado("Archivo cargado: " + archivoActual.getName());
                seleccionar("Editor");codigo.requestFocusInWindow();
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Error al abrir", JOptionPane.ERROR_MESSAGE);
            }
    }

    private void guardarArchivo() {guardar(false);}
    private boolean guardar(boolean como) {
        File destino=archivoActual;
        if (como||destino==null) {
            JFileChooser selector = new JFileChooser(new File("examples"));
            if(destino!=null)selector.setSelectedFile(destino);
            if (selector.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                destino=selector.getSelectedFile();
                if(!destino.getName().contains("."))destino=new File(destino.getParentFile(),destino.getName()+".kleia");
                if(destino.exists()&&JOptionPane.showConfirmDialog(this,"¿Sobrescribir "+destino.getName()+"?","Guardar programa",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return false;
            } else {
                return false;
            }
        }
        try {
            escribirPrograma(destino);
            return true;
        } catch (java.io.IOException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Error al guardar", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }
    private void escribirPrograma(File destino)throws java.io.IOException{
            Files.writeString(destino.toPath(),codigo.getText(),StandardCharsets.UTF_8);
            archivoActual=destino;
            modificado = false;
            actualizarNombre();
            actualizarEstado("Archivo guardado: " + archivoActual.getName());
    }
    private boolean confirmarReemplazo(){
        if(!modificado||GraphicsEnvironment.isHeadless())return true;
        Object[] opciones={"Guardar","Descartar","Cancelar"};
        int r=JOptionPane.showOptionDialog(this,"El programa tiene cambios sin guardar.","Conservar tu trabajo",JOptionPane.DEFAULT_OPTION,JOptionPane.WARNING_MESSAGE,null,opciones,opciones[0]);
        return r==1||r==0&&guardar(false);
    }
    private void editar(String accion){seleccionar("Editor");codigo.getActionMap().get(accion).actionPerformed(new java.awt.event.ActionEvent(codigo,0,accion));codigo.requestFocusInWindow();}
    private void buscar(){
        seleccionar("Editor");JTextField patron=new JTextField(20),sustituto=new JTextField(20);JLabel mensaje=new JLabel("Búsqueda literal, distingue mayúsculas.");
        JPanel p=new JPanel(new GridLayout(0,2,6,6));p.add(new JLabel("Buscar"));p.add(patron);p.add(new JLabel("Reemplazar con"));p.add(sustituto);
        Runnable siguiente=()->{String s=patron.getText(),texto=codigo.getText();if(s.isEmpty())return;int i=texto.indexOf(s,codigo.getSelectionEnd());if(i<0)i=texto.indexOf(s);if(i<0){mensaje.setText("No se encontraron coincidencias.");return;}codigo.select(i,i+s.length());mensaje.setText("Coincidencia encontrada.");};
        p.add(EstiloKleia.boton("Buscar siguiente","lexico",EstiloKleia.AZUL,false,siguiente));
        p.add(EstiloKleia.boton("Reemplazar","check",EstiloKleia.AZUL,false,()->{if(patron.getText().isEmpty())return;if(patron.getText().equals(codigo.getSelectedText()))codigo.replaceSelection(sustituto.getText());siguiente.run();}));
        p.add(EstiloKleia.boton("Reemplazar todo","check",EstiloKleia.AZUL,false,()->{String s=patron.getText(),antes=codigo.getText();if(!s.isEmpty()&&antes.contains(s)){codigo.selectAll();codigo.replaceSelection(antes.replace(s,sustituto.getText()));mensaje.setText("Se reemplazaron las coincidencias.");}}));JPanel contenido=new JPanel(new BorderLayout(6,6));contenido.add(p);contenido.add(mensaje,BorderLayout.SOUTH);
        JDialog d=new JDialog(SwingUtilities.getWindowAncestor(this),"Buscar y reemplazar",Dialog.ModalityType.MODELESS);d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);d.setContentPane(contenido);d.pack();d.setLocationRelativeTo(this);d.setVisible(true);patron.addActionListener(e->siguiente.run());
    }

    // ACCIONES DE COMPILACION
    private CodigoIntermedio.Resultado irVisible(){return formatoOptimizado.isSelected()&&ultimoOptimizado!=null?ultimoOptimizado:ultimoIntermedio;}
    private void mostrarIntermedio(){var r=irVisible();intermedio.setText(r==null?"":LaboratorioModelos.formatear(r,formatoIR.getSelectedIndex()));intermedio.setCaretPosition(0);}
    private String exportableIR(){
        var r=irVisible();if(r==null)return "";
        switch(formatoIR.getSelectedIndex()){
            case 1:return r.tripletas();
            case 2:return r.cuadruplos();
            case 3:return r.tripletasIndirectas();
            default:return r.tresDirecciones();
        }
    }
    private void copiarTexto(String texto){if(!texto.isEmpty())Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(texto),null);}
    private void guardarTexto(String texto,String nombre){
        if(texto.isEmpty())return;
        JFileChooser f=new JFileChooser();f.setSelectedFile(new File(nombre));
        if(f.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        File destino=f.getSelectedFile();
        if(destino.exists()&&JOptionPane.showConfirmDialog(this,"¿Sobrescribir "+destino.getName()+"?","Exportar",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        try{Files.writeString(destino.toPath(),texto,StandardCharsets.UTF_8);actualizarEstado("Archivo exportado: "+destino.getName());}
        catch(java.io.IOException ex){salida.setText(ex.getMessage());actualizarEstado("Error al exportar.");}
    }
    private JPanel pagina(String nombre){return paginas.computeIfAbsent(nombre,k->{JPanel p=new JPanel(new BorderLayout());p.setBorder(BorderFactory.createLineBorder(EstiloKleia.BORDE));return p;});}
    private void grupo(String nombre,String... vistas){
        JTabbedPane t=new JTabbedPane();EstiloKleia.pestanas(t);
        for(String v:vistas){grupos.put(v,t);t.addTab(v.equals(nombre)?v.equals("Editor")?"Código fuente":"ASM y ejecución":v,pagina(v));}
        int i=navegacion.indexOfTab(nombre);if(i<0)navegacion.addTab(nombre,t);else navegacion.setComponentAt(i,t);
    }
    private void publicar(String nombre,Component c){JPanel p=pagina(nombre);p.removeAll();p.add(c);p.revalidate();p.repaint();}
    void seleccionar(String nombre){
        if(grupos.containsKey(nombre)){var t=grupos.get(nombre);navegacion.setSelectedComponent(t);t.setSelectedComponent(pagina(nombre));}
        else {int i=navegacion.indexOfTab(nombre);if(i>=0)navegacion.setSelectedIndex(i);}
    }
    private static JComponent mensaje(String texto){JTextArea t=VistasCompilador.texto(texto);t.setLineWrap(true);t.setWrapStyleWord(true);return new JScrollPane(t);}
    private void limpiarResultados(String aviso){
        ultimoInforme=null;ultimoSemantico=null;ultimoIntermedio=null;ultimoOptimizado=null;ubicaciones.clear();formatoOptimizado.setEnabled(false);formatoOptimizado.setSelected(false);intermedio.setText(aviso);
        modeloTabla.setRowCount(0);reglas.setText("");partes.setText("");salida.setText(aviso);codigo.getHighlighter().removeAllHighlights();
        for(String k:paginas.keySet())if(!java.util.Set.of("Editor","Tablas","Ayuda","Asistente","Entrada DOS").contains(k))publicar(k,mensaje(aviso));
        indicadores.values().forEach(e->e.setText("—"));
        estadoTablas.setText(aviso);
    }
    private void cancelarTrabajo(){
        if(trabajo==null)return;trabajo.cancel(true);trabajo=null;
        limpiarResultados("Proceso cancelado. Compila o corre para obtener una nueva instantánea.");
        indicadores.get("EJECUCIÓN").setText("Cancelada");actualizarEstado("Proceso cancelado.");
    }
    private void ayuda(){
        if(pagina("Ayuda").getComponentCount()==0){
            JTabbedPane t=new JTabbedPane();EstiloKleia.pestanas(t);
            java.nio.file.Path raiz;try{raiz=Toolchain8086.raizProyecto();}catch(Exception ex){raiz=java.nio.file.Path.of(".").toAbsolutePath();}var docs=new String[]{"documentos/REDISENIO_KLEIA.md","MANUAL_USUARIO.md","MANUAL_TECNICO.md","grammar/gramatica.ebnf.txt","GUIA_EXPOSICION.md","documentos/SEMANTICO.md","documentos/INTERMEDIO_Y_MODELOS.md","UNIDAD_1.md","UNIDAD_2.md","UNIDAD_3.md","UNIDAD_4.md"};
            var titulos=new String[]{"Inicio","Usuario","Técnico","Sintaxis","Guía","Semántica","IR y modelos","Unidad 1","Unidad 2","Unidad 3","Unidad 4"};
            for(int i=0;i<docs.length;i++)try{t.addTab(titulos[i],mensaje(Files.readString(raiz.resolve(docs[i]))));}catch(java.io.IOException e){t.addTab(titulos[i],mensaje("No se encontró "+docs[i]));}
            t.addTab("Ejemplos",ejemplos(raiz.resolve("examples")));publicar("Ayuda",t);
        }seleccionar("Ayuda");
    }
    private JComponent ejemplos(java.nio.file.Path dir){
        DefaultListModel<java.nio.file.Path> m=new DefaultListModel<>();try(var paths=Files.walk(dir)){paths.filter(p->p.toString().endsWith(".kleia")).sorted().map(dir::relativize).forEach(m::addElement);}catch(java.io.IOException ex){return mensaje("No se pudieron leer los ejemplos: "+ex.getMessage());}
        JList<java.nio.file.Path> lista=new JList<>(m);JTextArea preview=VistasCompilador.texto("");lista.addListSelectionListener(e->{var p=lista.getSelectedValue();if(p!=null)try{preview.setText(Analizador.leer(dir.resolve(p).toString()));preview.setCaretPosition(0);}catch(java.io.IOException ex){preview.setText(ex.getMessage());}});
        JPanel p=new JPanel(new BorderLayout());p.add(VistasModelos.division(new JScrollPane(lista),new JScrollPane(preview),.3));p.add(EstiloKleia.boton("Abrir en el editor","abrir",EstiloKleia.AZUL,false,()->{if(lista.getSelectedValue()!=null)cargarArchivo(dir.resolve(lista.getSelectedValue()).toFile());}),BorderLayout.SOUTH);return p;
    }
    private void mostrarExpresiones(){compilarVista("Expresiones",null);}
    /** Flujo completo: TAC -> ASM 8086 -> OBJ -> EXE -> ejecucion en DOSBox. */
    private void correr(){compilarVista("Correr",Toolchain8086.Etapa.EJECUTAR);}
    private static final class Compilacion {
        Analizador.Informe informe;CodigoIntermedio.Resultado ir;Optimizador.Resultado opt;
        GeneradorCodigo.Resultado asm;Toolchain8086.Resultado ejecutado;
        java.util.List<ModelosFormales.Modelo> modelos=java.util.List.of();
        java.util.Map<String,String> limites=new java.util.LinkedHashMap<>();
        java.util.Map<String,java.util.List<CasosModelo>> casos=java.util.Map.of();
        String fallo;
    }
    private void compilarVista(String vista,Toolchain8086.Etapa etapa){
        if(trabajo!=null)trabajo.cancel(true);
        limpiarResultados("Procesando…");resultados.setSelectedIndex(0);
        String fuente=codigo.getText(),entrada=entradaDOS.getText();
        int cursor=codigo.getCaretPosition();Element linea=codigo.getDocument().getDefaultRootElement();
        int ln=linea.getElementIndex(cursor)+1,col=cursor-linea.getElement(ln-1).getStartOffset()+1;
        boolean optimizar=usarOptimizado.isSelected(),mirilla=usarMirilla.isSelected();int formato=formatoIR.getSelectedIndex();var seleccion=tecnicas.clone();
        if(etapa!=null)indicadores.get("EJECUCIÓN").setText("En curso");
        actualizarEstado("Procesando "+vista+"…");salida.setText("Fases en curso. Se detendrán si una fase requerida falla.\n");
        trabajo=new SwingWorker<Compilacion,Void>(){
            @Override protected Compilacion doInBackground(){
                Compilacion c=new Compilacion();c.informe=Analizador.analizar(fuente);
                if(c.informe.semantico==null||!c.informe.semantico.correcto||isCancelled())return c;
                try{
                    c.modelos=ModelosFormales.cargar(c.informe,c.limites);
                    c.casos=CasosModelo.preparar(c.informe,c.modelos);
                     c.ir=CodigoIntermedio.generar8086(c.informe);
                    c.opt=Optimizador.optimizar(c.ir,seleccion);
                    if(isCancelled())return c;
                    c.asm=GeneradorCodigo.generar(optimizar?c.opt.optimizado:c.ir,c.informe.arbol.nombre);
                    if(mirilla)c.asm=GeneradorCodigo.conMirilla(c.asm);
                    if(etapa!=null&&c.asm.correcto()&&!isCancelled())c.ejecutado=Toolchain8086.procesar(c.asm.asm,c.asm.programa,entrada,20,etapa);
                }catch(RuntimeException ex){c.fallo=VistasModelos.mensaje(ex);}
                return c;
            }
            @Override protected void done(){
                if(trabajo!=this)return;trabajo=null;
                try{
                    Compilacion c=get();aplicarInforme(c.informe);
                    boolean valido=c.informe.semantico!=null&&c.informe.semantico.correcto;
                    String pendiente=valido?"No disponible para este programa.":"Fase bloqueada por errores del análisis previo.";
                     for(String k:new String[]{"Ejercicios","Código intermedio","Optimización","Ensamblador","Memoria y registros"})publicar(k,mensaje(pendiente));
                    publicar("Operar modelos",mensaje(pendiente));
                    indicadores.get("EJECUCIÓN").setText(etapa==null?"Sin solicitar":!valido?"Bloqueada":c.ejecutado!=null?(c.ejecutado.correcto?"Correcta":"Con errores"):c.asm!=null&&!c.asm.correcto()?"No compatible":"No completada");
                    if(!valido){
                        tablaDinamica(4);salida.setText(c.informe.mensaje+(ultimoSemantico==null?"":"\n"+String.join("\n",ultimoSemantico.errores))+
                            "\nModelos, IR, optimización y 8086: fases no completadas.");actualizarEstado("Hay errores: fases dependientes bloqueadas.");return;
                    }
                     publicar("Ejercicios",VistasModelos.ejercicios(c.modelos,c.limites,c.casos,c.informe,ln,col));
                    if(!c.modelos.isEmpty())publicar("Operar modelos",new LaboratorioModelos(fuente,VentanaKleia.this::usarCodigoGenerado,c.modelos));
                    else publicar("Operar modelos",mensaje("No hay modelos declarativos disponibles para operar."));
                    if(c.opt!=null){ultimoOptimizado=c.opt.optimizado;formatoOptimizado.setEnabled(true);publicar("Optimización",VistasCompilador.optimizacion(c.opt));}
                    if(c.ir!=null){
                        ultimoIntermedio=c.ir;mostrarIntermedio();JTabbedPane ir=new JTabbedPane();EstiloKleia.pestanas(ir);
                        ir.addTab("Representaciones",VistasCodigo.intermedio(fuente,c.informe,c.ir,formato));ir.addTab("Copiar y exportar",panelIR);
                        if(c.opt!=null){ir.addTab("Bloques básicos",mensaje(c.opt.flujoOriginal.reporte()));ir.addTab("Grafo de flujo",VistasCompilador.grafo(c.opt.flujoOriginal));}
                         if(vista.equals("Flujo")&&ir.getTabCount()>2)ir.setSelectedIndex(3);
                         ir.addTab("Notaciones y expresiones",VistasCompilador.expresiones(c.informe,ln,col));
                        publicar("Código intermedio",ir);
                    }
                    if(c.asm!=null){
                        ubicaciones.clear();
                        for(var i:c.ir.instrucciones)if(java.util.Set.of("DECLARE","CONST","PARAM_DEF").contains(i.op)){
                            var u=c.asm.ubicaciones.get(i.op.equals("PARAM_DEF")?i.resultado:i.a);
                            if(u!=null)ubicaciones.put(i.linea+":"+i.columna,u);
                        }
                        publicar("Memoria y registros",VistasCompilador.memoriaRegistros(c.asm));
                         if(c.asm.correcto())publicar("Ensamblador",VistasCodigo.ensamblador(fuente,c.informe,optimizar?c.opt.optimizado:c.ir,c.asm,entradaDOS.getDocument(),c.ejecutado,etapa,()->copiarTexto(c.asm.asm),()->guardarTexto(c.asm.asm,c.asm.programa+".asm")));
                        else publicar("Ensamblador",mensaje("No compatible con Intel 8086. Las simulaciones de modelos se consultan en sus pestañas.\n\n"+String.join("\n",c.asm.errores)));
                     }
                     var sem=(JTabbedPane)VistasCompilador.ambitos(c.informe,c.asm,fuente);var diag=pagina("Semántico").getComponent(0);sem.addTab("Diagnóstico semántico",diag);publicar("Semántico",sem);
                    actualizarTabla();
                     if("Correr".equals(vista)&&c.ejecutado!=null)seleccionar("Ensamblador");
                     else if(!"Correr".equals(vista))seleccionar(vista.equals("Compilar")||vista.equals("Ámbitos")?"Semántico":vista.equals("Expresiones")?"Ejercicios":vista.equals("Intermedio")||vista.equals("Flujo")?"Código intermedio":vista);
                    boolean ok=c.ejecutado==null||c.ejecutado.correcto;
                    salida.setText("Léxico, sintaxis y semántica correctos.\n"+
                        (c.ir==null?"IR: no generado.\n":"IR original: "+c.ir.instrucciones.size()+" instrucciones.\n")+
                        (c.asm==null?"8086: no generado.\n":!c.asm.correcto()?"No compatible con 8086:\n"+String.join("\n",c.asm.errores)+"\n":"ASM generado desde IR "+(optimizar?"optimizado":"original")+".\n"+String.join("\n",c.asm.avisos)+"\n")+
                        (c.ejecutado==null?"Herramientas 8086: no ejecutadas.":(ok?"Etapa correcta: ":"Error en la etapa: ")+etapa+"\n"+c.ejecutado.resumen())+
                        (ultimoSemantico.avisos.isEmpty()?"":"\n\nAvisos:\n"+String.join("\n",ultimoSemantico.avisos))+(c.fallo==null?"":"\nNo se completó una fase posterior: "+c.fallo));
                    salida.setCaretPosition(0);actualizarEstado(c.fallo!=null?"Error en una fase posterior.":!ok?"Error en herramientas 8086.":c.asm!=null&&!c.asm.correcto()?"Análisis correcto · 8086 no compatible.":"Proceso correcto.");
                }catch(Exception ex){salida.setText("Error del compilador: "+ex);actualizarEstado("Error del compilador.");}
            }
        };
        trabajo.execute();
    }
    private void abrirAsistente(){if(pagina("Asistente").getComponentCount()==0)publicar("Asistente",new AsistenteModelos(this::usarCodigoGenerado));seleccionar("Asistente");}
    private void abrirLaboratorio(){if(ultimoInforme!=null&&ultimoIntermedio!=null)seleccionar("Operar modelos");else compilarVista("Operar modelos",null);}
    private boolean usarCodigoGenerado(String texto){
        if(!confirmarReemplazo())return false;
        codigo.setText(texto);archivoActual=null;modificado=true;actualizarNombre();seleccionar("Editor");conAnalisis(this::ejecutarSemantico);return true;
    }
    private void procesarAnalisisBase() {
        if(ultimoInforme==null)aplicarInforme(Analizador.analizar(codigo.getText()));
    }
    private void conAnalisis(Runnable vista){
        if(trabajo!=null){trabajo.cancel(true);trabajo=null;}
        if(ultimoInforme!=null){vista.run();return;}
        String fuente=codigo.getText();actualizarEstado("Analizando código…");
        trabajo=new SwingWorker<Analizador.Informe,Void>(){
            @Override protected Analizador.Informe doInBackground(){return Analizador.analizar(fuente);}
            @Override protected void done(){
                if(trabajo!=this)return;trabajo=null;
                try{aplicarInforme(get());vista.run();}
                catch(Exception ex){salida.setText("Error del analizador: "+ex);actualizarEstado("Error del analizador.");}
            }
        };
        trabajo.execute();
    }
    private void aplicarInforme(Analizador.Informe informe) {
        ultimoInforme = informe;
        ultimoSemantico = ultimoInforme.semantico;
        reglas.setText(String.join("\n", ultimoInforme.reglas));
        reglas.setCaretPosition(0);
        partes.setText(String.join("\n", ultimoInforme.partes));
        partes.setCaretPosition(0);
        indicadores.get("TOKENS").setText(""+informe.tokens.stream().filter(t->t.kind!=KleiaConstants.EOF).count());
        indicadores.get("SÍMBOLOS").setText(ultimoSemantico==null?"—":""+(ultimoSemantico.tablaId.size()+ultimoSemantico.tablaFuncUsuario.size()));
        indicadores.get("MODELOS").setText(ultimoSemantico==null?"—":""+ultimoSemantico.tablaModelo.size());
        indicadores.get("EXPRESIONES").setText(informe.arbol==null?"—":""+ExpresionesKleia.listar(informe).size());
        int errores=ultimoSemantico==null?1:ultimoSemantico.errores.size();
        indicadores.get("ERRORES").setText(""+errores);indicadores.get("ANÁLISIS").setText(errores==0?"Correcto":"Con errores");
        publicar("Léxico",vistaTokens());
        JTabbedPane sint=new JTabbedPane();EstiloKleia.pestanas(sint);
        sint.addTab("Reglas reconocidas",new JScrollPane(reglas));sint.addTab("Partes del programa",new JScrollPane(partes));
        sint.addTab("Árbol del programa",informe.arbol==null?mensaje("No se construyó un árbol: el programa no superó léxico y sintaxis."):VistasCompilador.arbolPrograma(informe));publicar("Sintáctico",sint);
        publicar("Semántico",mensaje(ultimoSemantico==null?"Análisis semántico bloqueado.\n"+informe.mensaje:ultimoSemantico.correcto?"Comprobación estática correcta. Consulta Tablas para ver símbolos y funciones.\n"+String.join("\n",ultimoSemantico.avisos):String.join("\n",ultimoSemantico.errores)));
        estadoTablas.setText(" "+(ultimoSemantico==null?"No se completó la fase semántica.":"Tablas de la fuente analizada."));actualizarTabla();
        for(var d:diagnosticos())if(d[0].equals("Error")&&d[2] instanceof Integer)marcar((Integer)d[2],d[3] instanceof Integer?(Integer)d[3]:1,false);
    }

    private void ejecutarLexico() {
        procesarAnalisisBase();
        seleccionar("Léxico");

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
        seleccionar("Sintáctico");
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

        seleccionar("Semántico");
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
        seleccionar("Sintáctico");((JTabbedPane)paginas.get("Sintáctico").getComponent(0)).setSelectedIndex(1);
        actualizarEstado("Partes del programa delimitadas.");
    }

    // ACCIONES DE TABLAS DE SIMBOLOS (T.S.)
    private JComponent vistaTokens(){
        var tokens=ultimoInforme.tokens;JTable t=tablaNueva("Línea","Columna","Token","Lexema","Código");
        var m=(DefaultTableModel)t.getModel();for(Token tok:tokens)m.addRow(new Object[]{tok.beginLine,tok.beginColumn,Analizador.nombre(tok),Analizador.visible(tok.image),tok.kind});
        t.getColumnModel().getColumn(3).setPreferredWidth(310);
        JTextArea fuente=VistasCompilador.texto(codigo.getText()),paso=VistasCompilador.texto("Reconocimiento léxico · Selecciona un token o recorre la secuencia reconocida.");paso.setRows(2);
        t.getSelectionModel().addListSelectionListener(e->{if(e.getValueIsAdjusting()||t.getSelectedRow()<0)return;int i=t.convertRowIndexToModel(t.getSelectedRow());Token tok=tokens.get(i);VistasCodigo.marcar(fuente,tok.beginLine,tok.beginColumn,tok.endLine,tok.endColumn);paso.setText("Token #"+(i+1)+": "+Analizador.nombre(tok)+" · código "+tok.kind+" · "+Analizador.visible(tok.image));});
        var rep=new ReproductorPasos(i->{int j=i<0?-1:t.convertRowIndexToView(i);if(j<0){t.clearSelection();fuente.getHighlighter().removeAllHighlights();paso.setText("Selecciona un token o recorre la secuencia reconocida.");}else{t.setRowSelectionInterval(j,j);t.scrollRectToVisible(t.getCellRect(j,0,true));}});rep.cargar(tokens.size());
        JPanel p=new JPanel(new BorderLayout());p.add(rep,BorderLayout.NORTH);p.add(VistasModelos.division(new JScrollPane(fuente),EstiloKleia.consulta(t),.43));p.add(new JScrollPane(paso),BorderLayout.SOUTH);return p;
    }
    private static JTable tablaNueva(String... nombres){return new JTable(new DefaultTableModel(nombres,0){@Override public boolean isCellEditable(int f,int c){return false;}});}
    private JComponent crearTablas(){
        tablas=new JTabbedPane();EstiloKleia.pestanas(tablas);
        var fijas=AnalizadorSemantico.catalogoFijo();JTable t=tablaNueva("Palabra Reservada","Tipo","Categoría","Token","Código","Grupo de consulta");var m=(DefaultTableModel)t.getModel();
        for(var s:fijas.tablaFija){int k=java.util.Arrays.asList(KleiaConstants.tokenImage).indexOf("\""+s.nombre+"\"");m.addRow(new Object[]{s.nombre,s.tipo,s.categoria,Analizador.nombre(k),k,grupoToken(k,s.nombre)});}
        tablas.addTab("Fijas · Palabras y signos",EstiloKleia.consulta(t));
        JTable catalogo=tablaNueva("Código","Token","Definición JavaCC");var cm=(DefaultTableModel)catalogo.getModel();for(int k=0;k<KleiaConstants.tokenImage.length;k++)cm.addRow(new Object[]{k,Analizador.nombre(k),KleiaConstants.tokenImage[k]});
        tablas.addTab("Fijas · Catálogo léxico",EstiloKleia.consulta(catalogo));
        JTable nativas=tablaNueva("Función","Tipo Retorno","Parámetros","Ámbito");var nm=(DefaultTableModel)nativas.getModel();for(var s:fijas.tablaFunc)nm.addRow(new Object[]{s.nombre,s.tipo,s.infoExtra,s.ambito});
        tablas.addTab("Fijas · Funciones",EstiloKleia.consulta(nativas));
        JPanel dinamicas=new JPanel(new BorderLayout());JPanel selector=new JPanel(new FlowLayout(FlowLayout.LEFT));selector.add(categorias);selector.add(registros);dinamicas.add(selector,BorderLayout.NORTH);dinamicas.add(EstiloKleia.consulta(tabla));estadoTablas.setRows(1);dinamicas.add(estadoTablas,BorderLayout.SOUTH);tablas.addTab("Dinámicas · Programa",dinamicas);
        categorias.addActionListener(e->actualizarTabla());tabla.addMouseListener(new java.awt.event.MouseAdapter(){@Override public void mouseClicked(java.awt.event.MouseEvent e){if(e.getClickCount()==2&&categorias.getSelectedIndex()==4&&tabla.getSelectedRow()>=0){int i=tabla.convertRowIndexToModel(tabla.getSelectedRow());Object l=modeloTabla.getValueAt(i,2),c=modeloTabla.getValueAt(i,3);if(l instanceof Integer)marcar((Integer)l,c instanceof Integer?(Integer)c:1,true);}}});return tablas;
    }
    private static String grupoToken(int k,String lexema){
        if(SintaxisSemantica.esTipo(lexema))return "Tipo";
        switch(k){
            case KleiaConstants.MAS:case KleiaConstants.MENOS:case KleiaConstants.POR:case KleiaConstants.DIVIDIR:case KleiaConstants.MODULO:return "Operador aritmético";
            case KleiaConstants.IGUAL:case KleiaConstants.DISTINTO:case KleiaConstants.MENOR:case KleiaConstants.MAYOR:case KleiaConstants.MENOR_IGUAL:case KleiaConstants.MAYOR_IGUAL:return "Operador relacional";
            case KleiaConstants.Y:case KleiaConstants.O:case KleiaConstants.NO:return "Operador lógico";
            case KleiaConstants.ASIGNAR:return "Asignación";
            case KleiaConstants.PAR_IZQ:case KleiaConstants.PAR_DER:case KleiaConstants.LLAVE_IZQ:case KleiaConstants.LLAVE_DER:case KleiaConstants.COR_IZQ:case KleiaConstants.COR_DER:case KleiaConstants.COMA:case KleiaConstants.PUNTO_COMA:case KleiaConstants.DOS_PUNTOS:case KleiaConstants.PUNTO:return "Delimitador";
            default:return lexema.matches("[a-z_]+")?"Palabra reservada":"Signo";
        }
    }
    private java.util.List<Object[]> diagnosticos(){
        var filas=new java.util.ArrayList<Object[]>();if(ultimoInforme==null)return filas;
        if(!ultimoInforme.lexicoCorrecto)agregarDiagnostico(filas,"Error","Léxico",ultimoInforme.mensajeLexico);
        else if(!ultimoInforme.sintaxisCorrecta)agregarDiagnostico(filas,"Error","Sintáctico",ultimoInforme.mensajeSintaxis);
        if(ultimoSemantico!=null){for(String s:ultimoSemantico.errores)agregarDiagnostico(filas,"Error","Semántico",s);for(String s:ultimoSemantico.avisos)agregarDiagnostico(filas,"Aviso","Semántico",s);}return filas;
    }
    private static final java.util.regex.Pattern POSICION=java.util.regex.Pattern.compile("l[ií]ne[a ]+\\s*(\\d+)(?:,\\s*colum(?:na|n)\\s*(\\d+))?",java.util.regex.Pattern.CASE_INSENSITIVE);
    private static void agregarDiagnostico(java.util.List<Object[]> filas,String nivel,String fase,String texto){
        var pos=POSICION.matcher(texto.replaceAll("(?i)\\bline\\s+","linea "));boolean localizado=pos.find();filas.add(new Object[]{nivel,fase,localizado?Integer.valueOf(pos.group(1)):"—",localizado&&pos.group(2)!=null?Integer.valueOf(pos.group(2)):"—",texto});
    }
    private void marcar(int linea,int col,boolean navegar){
        try{var elemento=codigo.getDocument().getDefaultRootElement().getElement(linea-1);if(elemento==null)return;int fin=Math.min(codigo.getDocument().getLength(),elemento.getEndOffset()),inicio=Math.min(fin,elemento.getStartOffset()+Math.max(0,col-1));
            codigo.getHighlighter().addHighlight(inicio,Math.min(inicio+1,fin),new javax.swing.text.DefaultHighlighter.DefaultHighlightPainter(new Color(133,42,66)));if(navegar){seleccionar("Editor");codigo.setCaretPosition(inicio);codigo.requestFocusInWindow();}
        }catch(javax.swing.text.BadLocationException ignored){}
    }
    private void columnas(String... titulos){
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        modeloTabla.setDataVector(new Object[][]{},titulos);
        for(int k=0;k<titulos.length;k++)tabla.getColumnModel().getColumn(k).setPreferredWidth(Math.max(105,titulos[k].length()*8+20));
    }
    private void mostrarTablaFija(){seleccionar("Tablas");tablas.setSelectedIndex(0);}
    private void mostrarTablaFunc(){seleccionar("Tablas");tablas.setSelectedIndex(2);}
    private void tablaDinamica(int indice){categorias.setSelectedIndex(indice);seleccionar("Tablas");tablas.setSelectedIndex(3);}
    private void mostrarTablaId(){tablaDinamica(0);}
    private void mostrarTablaModelo(){tablaDinamica(1);}
    private void mostrarTablaFuncUsuario(){tablaDinamica(2);}
    private void mostrarTablaUso(){tablaDinamica(3);}
    private void actualizarTabla(){
        if(categorias.getSelectedIndex()==4){columnas("Nivel","Fase","Línea","Columna","Descripción (doble clic para ir al código)");tabla.getColumnModel().getColumn(4).setPreferredWidth(680);diagnosticos().forEach(modeloTabla::addRow);return;}
        if(ultimoSemantico==null){modeloTabla.setRowCount(0);return;}
        switch(categorias.getSelectedIndex()){case 0:llenarId();break;case 1:llenarModelo();break;case 2:llenarFunciones();break;default:llenarUso();}
    }
    private void llenarId() {
        columnas("Identificador", "Tipo", "Categoría", "Ámbito", "Nivel", "Valor inicial inferido", "Clase", "Línea", "Columna", "Bytes 8086", "Dirección relativa", "Desplazamiento");
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] ancho={110,120,100,140,45,175,115,50,70,80,120,108};
        for(int j=0;j<ancho.length;j++)tabla.getColumnModel().getColumn(j).setPreferredWidth(ancho[j]);
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaId) {
            var u=ubicaciones.get(s.linea+":"+s.columna);
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.nivel, s.valorInicial, u==null?s.almacenamiento:u.clase,
                s.linea,s.columna==0?"—":s.columna,u==null?"—":u.bytes,u==null?"—":u.direccion,u==null?"—":u.desplazamiento});
        }
    }
    private void llenarFunciones() {
        columnas("Función", "Tipo Retorno", "Ámbito", "Línea", "Parámetros");
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaFuncUsuario) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.ambito, s.linea, s.infoExtra});
        }
    }

    private void llenarModelo() {
        columnas("Modelo", "Tipo", "Categoría", "Ámbito", "Línea", "Info");
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaModelo) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea, s.infoExtra});
        }
    }

    private void llenarUso() {
        columnas("Función", "Tipo Retorno", "Categoría", "Ámbito", "Línea");
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaUso) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea});
        }
    }

    public static void abrir(){
        SwingUtilities.invokeLater(()->{
            EstiloKleia.configurar();VentanaKleia vista=new VentanaKleia();
            JFrame frame=new JFrame("KLEIA | Léxico, sintáctico y semántico");frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);frame.setIconImage(EstiloKleia.iconoAplicacion());frame.setJMenuBar(vista.menus());frame.setContentPane(vista);
            frame.addWindowListener(new java.awt.event.WindowAdapter(){@Override public void windowClosing(java.awt.event.WindowEvent e){if(vista.confirmarReemplazo()){if(vista.trabajo!=null)vista.trabajo.cancel(true);frame.dispose();}}});
            Rectangle pantalla=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(1024,pantalla.width),Math.min(640,pantalla.height)));
            int ancho=Math.min(1320,pantalla.width),alto=Math.min(860,pantalla.height);
            frame.setBounds(pantalla.x+(pantalla.width-ancho)/2,pantalla.y+(pantalla.height-alto)/2,ancho,alto);
            frame.setVisible(true);vista.codigo.requestFocusInWindow();
        });
    }
}
