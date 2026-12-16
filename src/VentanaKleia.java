import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.Element;
import java.awt.*;
import java.awt.geom.Point2D;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

/**
 * Vista Swing de KLEIA restaurada al diseno limpio y claro (commit 398321b),
 * conectada al pipeline completo actual (U1-U4: Lexico, Sintactico, Semantico,
 * IR/TAC, Optimizador/CFG, ASM 8086 con marcos BP/SP y modelos formales,
 * JWasm -> JWlink -> DOSBox headless) + seccion Resultado Final / Ejecucion
 * con consola de salida real y visor visual de automatas.
 */
public final class VentanaKleia extends JPanel {
    private static final long serialVersionUID = 1L;

    private final EditorKleia codigo = new EditorKleia();
    private final EditorKleia.Numeros numeros = new EditorKleia.Numeros(codigo);
    private final JTextArea salida = new JTextArea();
    private final JTextArea reglas = new JTextArea();
    private final JTextArea partes = new JTextArea();
    private final JTextArea intermedio = new JTextArea();
    private final JTextArea asmArea = new JTextArea();

    // Seccion "Resultado Final / Ejecucion"
    private final JTextArea consolaReal = new JTextArea();
    private final JTextField entradaRapidaDOS = new JTextField();
    private final JLabel badgeEjecucion = EstiloKleia.etiqueta("Pendiente de ejecutar", 11, EstiloKleia.AZUL, true);
    private final JLabel metaEjecucion = EstiloKleia.etiqueta("Pulsa Correr para ensamblar (.OBJ), enlazar (.EXE) y ejecutar en DOSBox.", 12, EstiloKleia.MUTED, false);
    private final JPanel contenedorResultadoFinal = new JPanel(new BorderLayout());
    private JPanel tarjetaConsolaReal;

    private final JComboBox<String> formatoIR = new JComboBox<>(new String[]{"Tres direcciones", "Tripletas", "Cuadruplos", "Tripletas indirectas"});
    private final JCheckBox verOptimizado = new JCheckBox("Ver IR optimizado");
    private final EnumSet<Optimizador.Tecnica> tecnicas = EnumSet.allOf(Optimizador.Tecnica.class);
    private final JCheckBoxMenuItem usarOptimizado = new JCheckBoxMenuItem("Generar ASM desde IR optimizado", false);
    private final JCheckBoxMenuItem usarMirilla = new JCheckBoxMenuItem("Aplicar mirilla ASM", false);

    private final DefaultTableModel modeloTabla = new DefaultTableModel(
            new Object[]{"Línea", "Columna", "Token", "Lexema"}, 0) {
        private static final long serialVersionUID = 1L;
        @Override public boolean isCellEditable(int fila, int col) { return false; }
    };
    private final JTable tabla = new JTable(modeloTabla);
    private final JTabbedPane resultados = new JTabbedPane();

    private final JLabel estado = EstiloKleia.etiqueta("Listo para analizar", 12, EstiloKleia.MUTED, false);
    private final JLabel posicion = EstiloKleia.etiqueta("Ln 1, Col 1", 12, EstiloKleia.MUTED, false);
    private final JLabel nombreArchivo = EstiloKleia.etiqueta("Sin guardar", 12, EstiloKleia.MUTED, false);
    private final JLabel registros = EstiloKleia.etiqueta("0 registros", 12, EstiloKleia.MUTED, false);
    private final JLabel diagnosticoEstado = EstiloKleia.etiqueta("Sin análisis", 11, EstiloKleia.AZUL, true);
    private final javax.swing.Timer colorTimer = new javax.swing.Timer(140, e -> codigo.colorear());

    private JMenuBar menuPrincipal;
    private File archivoActual;
    private boolean modificado;

    private Analizador.Informe ultimoInforme;
    private AnalizadorSemantico.ResultadoSemantico ultimoSemantico;
    private CodigoIntermedio.Resultado ultimoIntermedio;
    private Optimizador.Resultado ultimoOptimizador;
    private GeneradorCodigo.Resultado ultimoAsm;
    private Toolchain8086.Resultado ultimaEjecucion;
    private List<ModelosFormales.Modelo> ultimosModelos = List.of();
    private SwingWorker<?, ?> trabajo;

    private static final int TAB_TABLA = 0;
    private static final int TAB_REGLAS = 1;
    private static final int TAB_PARTES = 2;
    private static final int TAB_INTERMEDIO = 3;
    private static final int TAB_ASM = 4;
    private static final int TAB_RESULTADO_FINAL = 5;

    VentanaKleia() {
        super(new BorderLayout());
        setBackground(EstiloKleia.FONDO);
        configurarEditor();
        configurarMenu();
        construirLayout();
        codigo.colorear();
        codigo.reiniciarHistorial();
        salida.setText("Abre un archivo o escribe tu programa KLEIA.\nSelecciona una fase para revisar el código. F5 analiza Semántico y Correr compila y ejecuta en 8086/DOSBox.");
    }

    JMenuBar menus() { return menuPrincipal; }

    private void configurarEditor() {
        colorTimer.setRepeats(false);
        codigo.setText("programa Ejemplo {\n    entero cantidad = 10;\n    cadena mensaje = \"Total\";\n    mostrar(mensaje);\n}\n");

        salida.setEditable(false);
        salida.setLineWrap(true);
        salida.setWrapStyleWord(true);
        salida.setFont(new Font("Monospaced", Font.PLAIN, 13));
        salida.setBackground(EstiloKleia.NAVY);
        salida.setForeground(new Color(207, 219, 236));
        salida.setMargin(new Insets(13, 18, 16, 18));
        salida.setCaretColor(Color.WHITE);

        for (JTextArea area : new JTextArea[]{reglas, partes, intermedio, asmArea}) {
            area.setEditable(false);
            area.setFont(new Font("Monospaced", Font.PLAIN, 12));
            area.setBackground(Color.WHITE);
            area.setForeground(EstiloKleia.TEXTO);
            area.setMargin(new Insets(12, 15, 12, 15));
        }

        consolaReal.setEditable(false);
        consolaReal.setLineWrap(false);
        consolaReal.setFont(new Font("Monospaced", Font.PLAIN, 13));
        consolaReal.setBackground(EstiloKleia.NAVY);
        consolaReal.setForeground(new Color(224, 247, 236));
        consolaReal.setMargin(new Insets(12, 16, 12, 16));
        consolaReal.setCaretColor(Color.WHITE);
        consolaReal.setText("Aún no se ha ejecutado el programa.\nPulsa el botón «Correr» para compilar a 8086 y ver aquí la salida real de DOSBox.");

        codigo.getDocument().addDocumentListener(new DocumentListener() {
            private void cambio() {
                if (trabajo != null) { trabajo.cancel(true); trabajo = null; }
                ultimoInforme = null;
                ultimoSemantico = null;
                ultimoIntermedio = null;
                ultimoOptimizador = null;
                ultimoAsm = null;
                ultimaEjecucion = null;
                ultimosModelos = List.of();
                verOptimizado.setEnabled(false);
                verOptimizado.setSelected(false);
                intermedio.setText("");
                asmArea.setText("");
                modeloTabla.setRowCount(0);
                reglas.setText("");
                partes.setText("");
                salida.setText("");
                codigo.getHighlighter().removeAllHighlights();
                reiniciarVistaResultadoFinal();
                modificado = true;
                actualizarNombre();
                actualizarEstado("Código modificado. Vuelve a analizar.");
                colorTimer.restart();
                numeros.revalidate();
                numeros.repaint();
            }
            public void insertUpdate(DocumentEvent e) { cambio(); }
            public void removeUpdate(DocumentEvent e) { cambio(); }
            public void changedUpdate(DocumentEvent e) {}
        });

        codigo.addCaretListener(e -> {
            Element root = codigo.getDocument().getDefaultRootElement();
            int line = root.getElementIndex(e.getDot());
            int col = e.getDot() - root.getElement(line).getStartOffset();
            posicion.setText("Ln " + (line + 1) + ", Col " + (col + 1));
            numeros.repaint();
        });

        modeloTabla.addTableModelListener(e -> registros.setText(modeloTabla.getRowCount() + " registros"));
        EstiloKleia.tabla(tabla);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);

        atajo("control N", this::nuevoArchivo);
        atajo("control O", this::abrirArchivo);
        atajo("control S", this::guardarArchivo);
        atajo("F5", this::ejecutarSemantico);
        atajo("F9", this::correr);
    }

    private void atajo(String tecla, Runnable tarea) {
        String id = "kleia." + tecla;
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(tecla), id);
        getActionMap().put(id, new AbstractAction() {
            private static final long serialVersionUID = 1L;
            public void actionPerformed(java.awt.event.ActionEvent e) { tarea.run(); }
        });
    }

    private void configurarMenu() {
        menuPrincipal = new JMenuBar();
        menuPrincipal.setBackground(Color.WHITE);
        menuPrincipal.setBorder(BorderFactory.createEmptyBorder(3, 12, 3, 12));

        JMenu archivo = menu("Archivo"), compilar = menu("Compilar"), ts = menu("T.S.");
        item(archivo, "Nuevo", "control N", this::nuevoArchivo);
        item(archivo, "Abrir", "control O", this::abrirArchivo);
        item(archivo, "Guardar", "control S", this::guardarArchivo);
        item(archivo, "Guardar como...", "control shift S", () -> guardar(true));

        item(compilar, "A. Léxico", "alt 1", this::ejecutarLexico);
        item(compilar, "A. Sintáctico", "alt 2", this::ejecutarSintactico);
        item(compilar, "A. Semántico", "F5", this::ejecutarSemantico);
        item(compilar, "Partes del programa", null, this::mostrarPartes);
        compilar.addSeparator();
        item(compilar, "Árbol de expresiones y ámbitos (U1)", null, this::abrirDialogoU1);

        item(ts, "Fija", null, this::mostrarTablaFija);
        item(ts, "Id", null, this::mostrarTablaId);
        item(ts, "Modelos", null, this::mostrarTablaModelo);
        item(ts, "Func. Fijas", null, this::mostrarTablaFunc);
        item(ts, "Func. Usuario", null, this::mostrarTablaFuncUsuario);
        item(ts, "Func. Uso", null, this::mostrarTablaUso);

        menuPrincipal.add(archivo);
        menuPrincipal.add(compilar);
        menuPrincipal.add(ts);

        JMenu modelos = menu("Modelos"), ir = menu("Código intermedio"), opt = menu("Optimización"), m8086 = menu("8086 / Ejecutar");
        item(modelos, "Asistente por opciones", null, this::abrirAsistente);
        item(modelos, "Operar modelos del editor", null, this::abrirLaboratorio);
        item(modelos, "Ver diagrama de autómata", null, this::verAutomataDeclarado);

        for (int k = 0; k < 4; k++) {
            final int f = k;
            item(ir, formatoIR.getItemAt(k), null, () -> {
                formatoIR.setSelectedIndex(f);
                generarIntermedio();
            });
        }
        ir.addSeparator();
        item(ir, "Sincronización Fuente ↔ TAC (U2)", null, this::abrirDialogoU2);

        item(opt, "Optimizar y ver en pestaña Intermedio", null, this::ejecutarOptimizacion);
        item(opt, "Comparador visual CFG y bitácora (U3)", null, this::abrirDialogoU3);
        JMenu subTecnicas = menu("Técnicas activas");
        for (Optimizador.Tecnica t : Optimizador.Tecnica.values()) {
            JCheckBoxMenuItem cb = new JCheckBoxMenuItem(t.titulo, true);
            cb.addActionListener(e -> {
                if (cb.isSelected()) tecnicas.add(t); else tecnicas.remove(t);
            });
            subTecnicas.add(cb);
        }
        opt.add(subTecnicas);

        item(m8086, "Correr (.ASM → .OBJ → .EXE → DOSBox)", "F9", this::correr);
        item(m8086, "Generar sólo ensamblador 8086 (.ASM)", null, this::generarAsmVista);
        item(m8086, "Mapa de segmentos, pila BP y registros (U4)", null, this::abrirDialogoU4);
        m8086.addSeparator();
        m8086.add(usarOptimizado);
        m8086.add(usarMirilla);

        menuPrincipal.add(modelos);
        menuPrincipal.add(ir);
        menuPrincipal.add(opt);
        menuPrincipal.add(m8086);
    }

    private JMenu menu(String text) {
        JMenu m = new JMenu(text);
        m.setForeground(EstiloKleia.TEXTO);
        m.setFont(EstiloKleia.fuente(12, true));
        m.setBorder(BorderFactory.createEmptyBorder(5, 12, 5, 12));
        return m;
    }

    private void item(JMenu m, String text, String shortcut, Runnable r) {
        JMenuItem it = new JMenuItem(text);
        it.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 18));
        it.setForeground(EstiloKleia.TEXTO);
        if (shortcut != null) it.setAccelerator(KeyStroke.getKeyStroke(shortcut));
        it.addActionListener(e -> r.run());
        m.add(it);
    }

    private void construirLayout() {
        JPanel superior = new JPanel(new BorderLayout());
        superior.setOpaque(false);
        superior.add(cabecera(), BorderLayout.NORTH);
        superior.add(herramientas(), BorderLayout.CENTER);
        add(superior, BorderLayout.NORTH);

        // Panel izquierdo: Editor de codigo fuente siempre visible (diseno limpio 398321b)
        JScrollPane editor = EstiloKleia.scroll(codigo, EstiloKleia.NAVY);
        editor.setRowHeaderView(numeros);
        JPanel editorPanel = new JPanel(new BorderLayout());
        editorPanel.setBackground(Color.WHITE);
        editorPanel.add(tituloPanel("Código fuente", nombreArchivo), BorderLayout.NORTH);
        editorPanel.add(editor, BorderLayout.CENTER);
        editorPanel.setMinimumSize(new Dimension(320, 230));

        // Pestana 0: Tabla / Simbolos
        JScrollPane tablaScroll = EstiloKleia.scroll(tabla, Color.WHITE);
        tablaScroll.setColumnHeaderView(tabla.getTableHeader());
        resultados.addTab("Símbolos", tablaScroll);

        // Pestanas 1 y 2: Reglas y Partes
        resultados.addTab("Reglas", EstiloKleia.scroll(reglas, Color.WHITE));
        resultados.addTab("Partes", EstiloKleia.scroll(partes, Color.WHITE));

        // Pestana 3: Codigo Intermedio (+ opcion IR optimizado y CFG)
        JPanel panelIR = new JPanel(new BorderLayout(4, 4));
        panelIR.setBackground(Color.WHITE);
        JPanel barraIR = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        barraIR.setBackground(Color.WHITE);
        barraIR.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, EstiloKleia.BORDE));
        barraIR.add(EstiloKleia.etiqueta("Representación:", 12, EstiloKleia.MUTED, true));
        barraIR.add(formatoIR);
        verOptimizado.setBackground(Color.WHITE);
        verOptimizado.setForeground(EstiloKleia.TEXTO);
        verOptimizado.setEnabled(false);
        verOptimizado.addActionListener(e -> mostrarIntermedio());
        barraIR.add(verOptimizado);
        barraIR.add(DiagramaKleia.boton("Ver CFG / Optimizador", this::abrirDialogoU3));
        panelIR.add(barraIR, BorderLayout.NORTH);
        panelIR.add(EstiloKleia.scroll(intermedio, Color.WHITE), BorderLayout.CENTER);
        resultados.addTab("Intermedio", panelIR);
        formatoIR.addActionListener(e -> { if (ultimoIntermedio != null) mostrarIntermedio(); });

        // Pestana 4: Ensamblador Intel 8086
        JPanel panelAsm = new JPanel(new BorderLayout(4, 4));
        panelAsm.setBackground(Color.WHITE);
        JPanel barraAsm = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        barraAsm.setBackground(Color.WHITE);
        barraAsm.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, EstiloKleia.BORDE));
        barraAsm.add(DiagramaKleia.boton("Copiar ASM", () -> copiarTexto(asmArea.getText())));
        barraAsm.add(DiagramaKleia.boton("Guardar .ASM", () -> {
            if (ultimoAsm != null && ultimoAsm.correcto()) guardarTexto(ultimoAsm.asm, ultimoAsm.programa + ".asm");
        }));
        barraAsm.add(DiagramaKleia.boton("Segmentos y Pila BP", this::abrirDialogoU4));
        panelAsm.add(barraAsm, BorderLayout.NORTH);
        panelAsm.add(EstiloKleia.scroll(asmArea, Color.WHITE), BorderLayout.CENTER);
        resultados.addTab("ASM 8086", panelAsm);

        // Pestana 5: Resultado Final / Ejecucion (Consola real DOSBox + Visor de Automata)
        resultados.addTab("Resultado Final", construirPanelResultadoFinal());
        EstiloKleia.pestanas(resultados, true);

        // Panel derecho: Resultados
        JPanel panelResultados = new JPanel(new BorderLayout());
        panelResultados.setBackground(Color.WHITE);
        JPanel cabResultados = new JPanel(new BorderLayout());
        cabResultados.setBackground(Color.WHITE);
        cabResultados.add(tituloPanel("Resultados", registros), BorderLayout.NORTH);
        JPanel opciones = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        opciones.setBackground(Color.WHITE);
        opciones.setBorder(BorderFactory.createEmptyBorder(0, 8, 6, 8));
        opciones.add(EstiloKleia.boton("Tokens", "lexico", EstiloKleia.AZUL, false, this::mostrarTablaTokens));
        opciones.add(EstiloKleia.boton("Id", "tabla", EstiloKleia.AZUL, false, this::mostrarTablaId));
        opciones.add(EstiloKleia.boton("Modelos", "sintactico", EstiloKleia.AZUL, false, this::mostrarTablaModelo));
        opciones.add(EstiloKleia.boton("F. Fijas", "sintactico", EstiloKleia.AZUL, false, this::mostrarTablaFunc));
        opciones.add(EstiloKleia.boton("F. Uso", "sintactico", EstiloKleia.AZUL, false, this::mostrarTablaUso));
        opciones.add(EstiloKleia.boton("Fija", "tabla", EstiloKleia.AZUL, false, this::mostrarTablaFija));
        cabResultados.add(opciones, BorderLayout.CENTER);
        panelResultados.add(cabResultados, BorderLayout.NORTH);
        panelResultados.add(resultados, BorderLayout.CENTER);
        panelResultados.setMinimumSize(new Dimension(420, 230));

        JSplitPane horizontal = division(JSplitPane.HORIZONTAL_SPLIT,
                EstiloKleia.superficie(editorPanel),
                EstiloKleia.superficie(panelResultados), 0.46);

        // Panel inferior: Diagnostico
        JPanel consola = new JPanel(new BorderLayout());
        consola.setBackground(Color.WHITE);
        diagnosticoEstado.setOpaque(true);
        diagnosticoEstado.setBackground(new Color(235, 239, 253));
        diagnosticoEstado.setBorder(BorderFactory.createEmptyBorder(5, 9, 5, 9));
        consola.add(tituloPanel("Diagnóstico", diagnosticoEstado), BorderLayout.NORTH);
        consola.add(EstiloKleia.scroll(salida, EstiloKleia.NAVY), BorderLayout.CENTER);
        consola.setMinimumSize(new Dimension(300, 110));

        JSplitPane vertical = division(JSplitPane.VERTICAL_SPLIT, horizontal, EstiloKleia.superficie(consola), 0.78);
        JPanel centro = new JPanel(new BorderLayout());
        centro.setOpaque(false);
        centro.setBorder(BorderFactory.createEmptyBorder(0, 18, 14, 18));
        centro.add(vertical);
        add(centro, BorderLayout.CENTER);

        // Pie de ventana
        JPanel pie = new JPanel(new BorderLayout());
        pie.setBackground(Color.WHITE);
        pie.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, EstiloKleia.BORDE),
                BorderFactory.createEmptyBorder(9, 20, 9, 20)));
        pie.add(estado, BorderLayout.WEST);
        JPanel datos = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 0));
        datos.setOpaque(false);
        datos.add(posicion);
        datos.add(EstiloKleia.etiqueta("UTF-8  ·  KLEIA 1.4", 12, EstiloKleia.MUTED, false));
        pie.add(datos, BorderLayout.EAST);
        add(pie, BorderLayout.SOUTH);
    }

    private JPanel construirPanelResultadoFinal() {
        JPanel raiz = new JPanel(new BorderLayout(0, 6));
        raiz.setBackground(Color.WHITE);
        raiz.setBorder(BorderFactory.createEmptyBorder(6, 10, 8, 10));

        // Barra superior compacta en una sola fila: estado de ejecucion + entrada DOS opcional
        JPanel barraSuperior = new JPanel(new BorderLayout(8, 0));
        barraSuperior.setBackground(new Color(247, 249, 253));
        barraSuperior.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(EstiloKleia.BORDE),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)));

        badgeEjecucion.setOpaque(true);
        badgeEjecucion.setBackground(new Color(235, 239, 253));
        badgeEjecucion.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
        JPanel lineaEstado = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        lineaEstado.setOpaque(false);
        lineaEstado.add(EstiloKleia.etiqueta("Ejecución 8086:", 12, EstiloKleia.TEXTO, true));
        lineaEstado.add(badgeEjecucion);
        lineaEstado.add(metaEjecucion);

        JPanel barraEntrada = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        barraEntrada.setOpaque(false);
        JLabel lblIn = EstiloKleia.etiqueta("Entrada DOS:", 11, EstiloKleia.MUTED, true);
        entradaRapidaDOS.setColumns(11);
        entradaRapidaDOS.setToolTipText("Opcional: valores para leer() / leerEntero(). Para varias líneas separa con |");
        entradaRapidaDOS.addActionListener(e -> correr());
        JButton btnReejecutar = DiagramaKleia.boton("▶ Ejecutar", this::correr);
        barraEntrada.add(lblIn);
        barraEntrada.add(entradaRapidaDOS);
        barraEntrada.add(btnReejecutar);

        barraSuperior.add(lineaEstado, BorderLayout.WEST);
        barraSuperior.add(barraEntrada, BorderLayout.EAST);
        raiz.add(barraSuperior, BorderLayout.NORTH);

        // Tarjeta de consola de salida real de DOSBox
        tarjetaConsolaReal = new JPanel(new BorderLayout());
        tarjetaConsolaReal.setBackground(Color.WHITE);
        tarjetaConsolaReal.setBorder(BorderFactory.createLineBorder(EstiloKleia.BORDE));
        JPanel cabConsola = new JPanel(new BorderLayout());
        cabConsola.setBackground(new Color(247, 249, 253));
        cabConsola.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, EstiloKleia.BORDE),
                BorderFactory.createEmptyBorder(5, 10, 5, 10)));
        cabConsola.add(EstiloKleia.etiqueta("Salida DOSBox (.EXE)", 12, EstiloKleia.TEXTO, true), BorderLayout.CENTER);
        JButton btnCopiarSalida = DiagramaKleia.boton("Copiar", () -> copiarTexto(consolaReal.getText()));
        cabConsola.add(btnCopiarSalida, BorderLayout.EAST);
        tarjetaConsolaReal.add(cabConsola, BorderLayout.NORTH);
        tarjetaConsolaReal.add(EstiloKleia.scroll(consolaReal, EstiloKleia.NAVY), BorderLayout.CENTER);

        contenedorResultadoFinal.setBackground(Color.WHITE);
        contenedorResultadoFinal.add(tarjetaConsolaReal, BorderLayout.CENTER);
        raiz.add(contenedorResultadoFinal, BorderLayout.CENTER);
        return raiz;
    }

    private void reiniciarVistaResultadoFinal() {
        badgeEjecucion.setText("Pendiente");
        badgeEjecucion.setForeground(EstiloKleia.AZUL);
        badgeEjecucion.setBackground(new Color(235, 239, 253));
        metaEjecucion.setText("Pulsa Correr para ejecutar en DOSBox.");
        consolaReal.setForeground(new Color(207, 219, 236));
        consolaReal.setText("Aún no se ha ejecutado el programa.\nPulsa «Correr» para compilar a 8086 y ver aquí la salida real de DOSBox.");
        contenedorResultadoFinal.removeAll();
        contenedorResultadoFinal.add(tarjetaConsolaReal, BorderLayout.CENTER);
        contenedorResultadoFinal.revalidate();
        contenedorResultadoFinal.repaint();
    }

    /** Actualiza el contenedor de Resultado Final con la consola real y, si hay automatas declarados, su dibujo visual lado a lado. */
    private void actualizarLayoutResultadoFinal(List<ModelosFormales.Modelo> modelos) {
        List<ModelosFormales.Modelo> automatas = new ArrayList<>();
        if (modelos != null) {
            for (ModelosFormales.Modelo m : modelos) {
                if (m.automata != null) automatas.add(m);
            }
        }
        contenedorResultadoFinal.removeAll();
        if (automatas.isEmpty()) {
            contenedorResultadoFinal.add(tarjetaConsolaReal, BorderLayout.CENTER);
        } else {
            JComponent panelAutomata = construirVisorAutomatas(automatas);
            tarjetaConsolaReal.setMinimumSize(new Dimension(170, 120));
            panelAutomata.setMinimumSize(new Dimension(240, 160));
            JSplitPane split = EstiloKleia.division(JSplitPane.HORIZONTAL_SPLIT, tarjetaConsolaReal, panelAutomata, 0.36);
            contenedorResultadoFinal.add(split, BorderLayout.CENTER);
        }
        contenedorResultadoFinal.revalidate();
        contenedorResultadoFinal.repaint();
    }

    /** Visor visual ligero en Java2D para automatas declarados en el codigo fuente (AFD, AFND o ER -> Thompson). */
    private JComponent construirVisorAutomatas(List<ModelosFormales.Modelo> automatas) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createLineBorder(EstiloKleia.BORDE));

        JPanel cabecera = new JPanel(new BorderLayout(6, 0));
        cabecera.setBackground(new Color(247, 249, 253));
        cabecera.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, EstiloKleia.BORDE),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));

        JLabel tituloModelo = EstiloKleia.etiqueta("", 12, EstiloKleia.VIOLETA, true);
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        izq.setOpaque(false);

        JComboBox<String> selector = new JComboBox<>();
        for (ModelosFormales.Modelo m : automatas) {
            selector.addItem(m.tipo.toUpperCase(Locale.ROOT) + " · " + m.nombre);
        }
        if (automatas.size() > 1) {
            izq.add(EstiloKleia.etiqueta("Autómata:", 12, EstiloKleia.VIOLETA, true));
            izq.add(selector);
        } else {
            izq.add(tituloModelo);
        }
        cabecera.add(izq, BorderLayout.CENTER);

        JPanel lienzoSlot = new JPanel(new BorderLayout());
        lienzoSlot.setBackground(Color.WHITE);
        DiagramaKleia[] actual = new DiagramaKleia[1];

        JPanel controlesZoom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
        controlesZoom.setOpaque(false);
        controlesZoom.add(DiagramaKleia.boton("−", () -> { if (actual[0] != null) actual[0].alejar(); }));
        controlesZoom.add(DiagramaKleia.boton("+", () -> { if (actual[0] != null) actual[0].acercar(); }));
        controlesZoom.add(DiagramaKleia.boton("Ajustar", () -> { if (actual[0] != null) actual[0].ajustarVista(); }));
        controlesZoom.add(DiagramaKleia.boton("PNG", () -> { if (actual[0] != null) actual[0].exportarPNG(); }));
        controlesZoom.add(DiagramaKleia.boton("Ampliar", () -> { if (actual[0] != null) actual[0].ampliarVista(lienzoSlot); }));
        cabecera.add(controlesZoom, BorderLayout.EAST);

        JLabel pieLeyenda = EstiloKleia.etiqueta("", 11, EstiloKleia.MUTED, false);
        pieLeyenda.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, EstiloKleia.BORDE),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        pieLeyenda.setOpaque(true);
        pieLeyenda.setBackground(new Color(250, 251, 254));

        Runnable renderizar = () -> {
            int idx = Math.max(0, selector.getSelectedIndex());
            ModelosFormales.Modelo m = automatas.get(idx);
            ModelosFormales.Automata a = m.automata;
            String sigma = a.alfabeto.stream()
                    .map(VentanaKleia::simboloVisible)
                    .collect(java.util.stream.Collectors.joining(", ", "{", "}"));
            tituloModelo.setText("Autómata · " + m.tipo.toUpperCase(Locale.ROOT) + " " + m.nombre);
            pieLeyenda.setText("Σ = " + sigma + "  ·  Inicial: " + a.inicial
                    + "  ·  Aceptación (◎): " + a.finales + "  ·  Rueda: zoom / Arrastrar: mover");

            DiagramaKleia lienzo = dibujarAutomataLimpio(a);
            actual[0] = lienzo;
            lienzoSlot.removeAll();
            lienzoSlot.add(lienzo, BorderLayout.CENTER);
            lienzoSlot.revalidate();
            lienzoSlot.repaint();
        };
        selector.addActionListener(e -> renderizar.run());
        renderizar.run();

        card.add(cabecera, BorderLayout.NORTH);
        card.add(lienzoSlot, BorderLayout.CENTER);
        card.add(pieLeyenda, BorderLayout.SOUTH);
        return card;
    }

    /** Diseno horizontal/circular estilo libro de texto para dibujar el automata con claridad. */
    private static DiagramaKleia dibujarAutomataLimpio(ModelosFormales.Automata a) {
        DiagramaKleia d = new DiagramaKleia();
        List<String> orden = ordenarEstadosDesdeInicial(a);
        int n = orden.size();

        int diametro = 58;
        for (String q : orden) {
            diametro = Math.max(diametro, d.getFontMetrics(d.getFont()).stringWidth(q) + 26);
        }

        Map<String, DiagramaKleia.Nodo> nodos = new LinkedHashMap<>();
        Map<String, Integer> indice = new HashMap<>();
        if (n <= 4) {
            double pasoX = Math.max(195, diametro + 135);
            for (int k = 0; k < n; k++) {
                String q = orden.get(k);
                DiagramaKleia.Nodo nodo = new DiagramaKleia.Nodo(
                        k * pasoX, 0, diametro, diametro, q,
                        true, q.equals(a.inicial), a.finales.contains(q), EstiloKleia.VIOLETA);
                nodos.put(q, nodo);
                indice.put(q, k);
                d.nodos.add(nodo);
            }
        } else {
            double radio = Math.max(145, n * (diametro + 38) / (2 * Math.PI));
            for (int k = 0; k < n; k++) {
                String q = orden.get(k);
                double angulo = Math.PI - (2 * Math.PI * k) / n;
                double px = radio * Math.cos(angulo);
                double py = -radio * Math.sin(angulo);
                DiagramaKleia.Nodo nodo = new DiagramaKleia.Nodo(
                        px, py, diametro, diametro, q,
                        true, q.equals(a.inicial), a.finales.contains(q), EstiloKleia.VIOLETA);
                nodos.put(q, nodo);
                indice.put(q, k);
                d.nodos.add(nodo);
            }
        }

        // Agrupar simbolos entre cada par (origen, destino)
        Map<String, Map<String, List<String>>> pares = new LinkedHashMap<>();
        a.transiciones.forEach((orig, mapaSim) ->
                mapaSim.forEach((sim, destinos) ->
                        destinos.forEach(dest ->
                                pares.computeIfAbsent(orig, k -> new LinkedHashMap<>())
                                        .computeIfAbsent(dest, k -> new ArrayList<>())
                                        .add(simboloVisible(sim)))));

        pares.forEach((orig, destinos) -> destinos.forEach((dest, simbolos) -> {
            DiagramaKleia.Nodo na = nodos.get(orig);
            DiagramaKleia.Nodo nb = nodos.get(dest);
            if (na == null || nb == null) return;
            String etiqueta = String.join(", ", simbolos);
            if (na == nb) {
                d.aristas.add(new DiagramaKleia.Arista(na, nb, etiqueta, EstiloKleia.VIOLETA, null));
                return;
            }
            boolean bidireccional = pares.containsKey(dest) && pares.get(dest).containsKey(orig);
            int ia = indice.getOrDefault(orig, 0), ib = indice.getOrDefault(dest, 0);
            Point2D via = null;
            if (n <= 4) {
                int salto = Math.abs(ib - ia);
                if (bidireccional || salto > 1) {
                    double dir = ib > ia ? -1.0 : 1.0;
                    double altura = salto == 1 ? 58 : (64 + (salto - 1) * 32);
                    via = new Point2D.Double((na.x + nb.x) / 2.0, (na.y + nb.y) / 2.0 + dir * altura);
                }
            } else if (bidireccional) {
                double dx = nb.x - na.x, dy = nb.y - na.y;
                double len = Math.max(1.0, Math.hypot(dx, dy));
                double nx = -dy / len, ny = dx / len;
                via = new Point2D.Double((na.x + nb.x) / 2.0 + nx * 44, (na.y + nb.y) / 2.0 + ny * 44);
            }
            d.aristas.add(new DiagramaKleia.Arista(na, nb, etiqueta, EstiloKleia.VIOLETA, via));
        }));

        d.cerrarDiseno();
        return d;
    }

    private static List<String> ordenarEstadosDesdeInicial(ModelosFormales.Automata a) {
        LinkedHashSet<String> visitados = new LinkedHashSet<>();
        Deque<String> cola = new ArrayDeque<>();
        if (a.inicial != null && a.estados.contains(a.inicial)) {
            visitados.add(a.inicial);
            cola.add(a.inicial);
        }
        while (!cola.isEmpty()) {
            String actual = cola.removeFirst();
            Map<String, Set<String>> sal = a.transiciones.get(actual);
            if (sal != null) {
                for (Set<String> ds : sal.values()) {
                    for (String dst : ds) {
                        if (a.estados.contains(dst) && visitados.add(dst)) cola.addLast(dst);
                    }
                }
            }
        }
        visitados.addAll(a.estados);
        return new ArrayList<>(visitados);
    }

    private static String simboloVisible(String s) {
        return s == null || s.isEmpty() ? "ε" : Analizador.visible(s);
    }

    private JPanel cabecera() {
        JPanel p = new JPanel(new BorderLayout(16, 0));
        p.setBackground(EstiloKleia.NAVY);
        p.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));
        JLabel logo = new JLabel(new EstiloKleia.Icono("logo", new Color(173, 164, 255), 38));
        p.add(logo, BorderLayout.WEST);

        JPanel identidad = new JPanel();
        identidad.setOpaque(false);
        identidad.setLayout(new BoxLayout(identidad, BoxLayout.Y_AXIS));
        identidad.add(EstiloKleia.etiqueta("KLEIA", 26, Color.WHITE, true));
        identidad.add(Box.createVerticalStrut(3));
        identidad.add(EstiloKleia.etiqueta("Analizador y compilador de lenguajes formales", 12, new Color(168, 184, 207), false));
        p.add(identidad, BorderLayout.CENTER);

        JPanel derecha = new JPanel();
        derecha.setOpaque(false);
        derecha.setLayout(new BoxLayout(derecha, BoxLayout.Y_AXIS));
        JLabel curso = EstiloKleia.etiqueta("LENGUAJES Y AUTÓMATAS II", 11, new Color(182, 193, 219), true);
        curso.setAlignmentX(RIGHT_ALIGNMENT);
        derecha.add(curso);
        derecha.add(Box.createVerticalStrut(8));
        JLabel version = EstiloKleia.etiqueta("Léxico · Sintáctico · Semántico · IR · 8086", 12, new Color(173, 164, 255), false);
        version.setAlignmentX(RIGHT_ALIGNMENT);
        derecha.add(version);
        p.add(derecha, BorderLayout.EAST);
        return p;
    }

    private JPanel herramientas() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(12, 18, 10, 18));

        JButton nuevo = EstiloKleia.boton("Nuevo", "nuevo", EstiloKleia.AZUL, false, this::nuevoArchivo);
        JButton abrir = EstiloKleia.boton("Abrir", "abrir", EstiloKleia.AZUL, false, this::abrirArchivo);
        JButton guardar = EstiloKleia.boton("Guardar", "guardar", EstiloKleia.AZUL, false, this::guardarArchivo);
        nuevo.setToolTipText("Nuevo programa · Ctrl+N");
        abrir.setToolTipText("Abrir archivo · Ctrl+O");
        guardar.setToolTipText("Guardar archivo · Ctrl+S");
        p.add(nuevo);
        p.add(abrir);
        p.add(guardar);
        p.add(Box.createHorizontalStrut(12));

        JButton lex = EstiloKleia.boton("Léxico", "lexico", EstiloKleia.AZUL, false, this::ejecutarLexico);
        JButton sint = EstiloKleia.boton("Sintáctico", "sintactico", EstiloKleia.AZUL, false, this::ejecutarSintactico);
        JButton sem = EstiloKleia.boton("Semántico", "play", EstiloKleia.VIOLETA, true, this::ejecutarSemantico);
        lex.setToolTipText("Reconocer tokens · Alt+1");
        sint.setToolTipText("Comprobar estructura · Alt+2");
        sem.setToolTipText("Analizar las tres fases · F5");
        p.add(lex);
        p.add(sint);
        p.add(sem);

        JPanel nuevas = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        nuevas.setOpaque(false);
        nuevas.setBorder(BorderFactory.createEmptyBorder(0, 18, 12, 18));
        nuevas.add(EstiloKleia.boton("Asistente", "nuevo", EstiloKleia.VIOLETA, false, this::abrirAsistente));
        nuevas.add(EstiloKleia.boton("Operar modelos", "play", EstiloKleia.AZUL, false, this::abrirLaboratorio));
        nuevas.add(EstiloKleia.boton("Código intermedio", "tabla", EstiloKleia.AZUL, false, this::generarIntermedio));
        nuevas.add(EstiloKleia.boton("Optimizar", "check", EstiloKleia.AZUL, false, this::ejecutarOptimizacion));
        nuevas.add(EstiloKleia.boton("ASM 8086", "lexico", EstiloKleia.AZUL, false, this::generarAsmVista));
        JButton btnCorrer = EstiloKleia.boton("Correr", "play", EstiloKleia.VIOLETA, true, this::correr);
        btnCorrer.setToolTipText("Compilar a ASM 8086, ensamblar (JWasm), enlazar (JWlink) y ejecutar en DOSBox · F9");
        nuevas.add(btnCorrer);

        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setOpaque(false);
        contenedor.add(p, BorderLayout.NORTH);
        contenedor.add(nuevas, BorderLayout.SOUTH);
        return contenedor;
    }

    private JPanel tituloPanel(String title, JComponent extra) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createEmptyBorder(11, 15, 11, 15));
        p.add(EstiloKleia.etiqueta(title, 13, EstiloKleia.TEXTO, true), BorderLayout.WEST);
        p.add(extra, BorderLayout.EAST);
        return p;
    }

    private JSplitPane division(int orientation, JComponent first, JComponent second, double weight) {
        JSplitPane s = new JSplitPane(orientation, first, second);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setDividerSize(12);
        s.setResizeWeight(weight);
        s.setContinuousLayout(true);
        s.setBackground(EstiloKleia.FONDO);
        return s;
    }

    private void actualizarNombre() {
        nombreArchivo.setText((archivoActual == null ? "Sin guardar" : archivoActual.getName()) + (modificado ? " *" : ""));
        nombreArchivo.setToolTipText(archivoActual == null ? "Programa nuevo" : archivoActual.getAbsolutePath());
    }

    private void actualizarEstado(String texto) {
        estado.setText(texto);
        String lower = texto.toLowerCase(Locale.ROOT);
        boolean error = lower.contains("error") || lower.contains("corrige") || lower.contains("bloquead");
        boolean correcto = !error && lower.contains("correcto");
        boolean aviso = correcto && (lower.contains("semantico") || lower.contains("semántico"))
                && ultimoSemantico != null && !ultimoSemantico.avisos.isEmpty();

        Color color = error ? EstiloKleia.ROJO : aviso ? EstiloKleia.AMBAR : correcto ? EstiloKleia.VERDE : EstiloKleia.AZUL;
        estado.setForeground(color);
        estado.setIcon(new Punto(color));
        estado.setIconTextGap(8);

        diagnosticoEstado.setText(error ? "Rechazado" : aviso ? "Correcto con avisos" : correcto ? "Correcto" : "Sin análisis");
        diagnosticoEstado.setForeground(color);
        diagnosticoEstado.setBackground(error ? new Color(253, 234, 238)
                : aviso ? new Color(255, 244, 220)
                : correcto ? new Color(229, 246, 238)
                : new Color(235, 239, 253));

        salida.setForeground(error ? new Color(255, 158, 177)
                : aviso ? new Color(246, 209, 143)
                : correcto ? new Color(132, 226, 190)
                : new Color(207, 219, 236));
    }

    private static final class Punto implements Icon {
        final Color color;
        Punto(Color c) { color = c; }
        public int getIconWidth() { return 8; }
        public int getIconHeight() { return 8; }
        public void paintIcon(Component c, Graphics g, int x, int y) {
            g.setColor(color);
            g.fillOval(x, y, 8, 8);
        }
    }

    // ---------------- ACCIONES DE ARCHIVO ----------------
    private boolean confirmarReemplazo() {
        if (!modificado || GraphicsEnvironment.isHeadless()) return true;
        Object[] opciones = {"Guardar", "Descartar", "Cancelar"};
        int r = JOptionPane.showOptionDialog(this, "El programa tiene cambios sin guardar.",
                "Conservar tu trabajo", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, opciones, opciones[0]);
        return r == 1 || (r == 0 && guardar(false));
    }

    private void nuevoArchivo() {
        if (!confirmarReemplazo()) return;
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
        if (!confirmarReemplazo()) return;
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

    private void guardarArchivo() { guardar(false); }

    private boolean guardar(boolean como) {
        File destino = archivoActual;
        if (como || destino == null) {
            JFileChooser selector = new JFileChooser(new File("examples"));
            if (destino != null) selector.setSelectedFile(destino);
            if (selector.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                destino = selector.getSelectedFile();
                if (!destino.getName().contains(".")) {
                    destino = new File(destino.getParentFile(), destino.getName() + ".kleia");
                }
            } else {
                return false;
            }
        }
        try {
            Files.writeString(destino.toPath(), codigo.getText(), StandardCharsets.UTF_8);
            archivoActual = destino;
            modificado = false;
            actualizarNombre();
            actualizarEstado("Archivo guardado: " + archivoActual.getName());
            return true;
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Error al guardar", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    // ---------------- ANALISIS Y PIPELINE ----------------
    private void procesarAnalisisBase() {
        ultimoInforme = Analizador.analizar(codigo.getText());
        ultimoSemantico = ultimoInforme.semantico;
        reglas.setText(String.join("\n", ultimoInforme.reglas));
        reglas.setCaretPosition(0);
        partes.setText(String.join("\n", ultimoInforme.partes));
        partes.setCaretPosition(0);
        if (ultimoSemantico != null && ultimoSemantico.correcto) {
            try {
                ultimosModelos = ModelosFormales.cargar(ultimoInforme);
                actualizarLayoutResultadoFinal(ultimosModelos);
            } catch (RuntimeException ignored) {
                ultimosModelos = List.of();
            }
        } else {
            ultimosModelos = List.of();
        }
    }

    private boolean prepararPipelineIntermedio() {
        procesarAnalisisBase();
        if (!ultimoInforme.lexicoCorrecto || !ultimoInforme.sintaxisCorrecta
                || ultimoSemantico == null || !ultimoSemantico.correcto) {
            salida.setText("Corrige léxico, sintaxis y semántica antes de continuar.\n"
                    + ultimoInforme.mensaje
                    + (ultimoSemantico == null ? "" : "\n" + String.join("\n", ultimoSemantico.errores)));
            actualizarEstado("Hay errores: fase bloqueada.");
            return false;
        }
        ultimoIntermedio = CodigoIntermedio.generar8086(ultimoInforme);
        ultimoOptimizador = Optimizador.optimizar(ultimoIntermedio, tecnicas);
        verOptimizado.setEnabled(true);
        mostrarIntermedio();
        return true;
    }

    private CodigoIntermedio.Resultado irSeleccionado() {
        if (verOptimizado.isSelected() && ultimoOptimizador != null) return ultimoOptimizador.optimizado;
        return ultimoIntermedio;
    }

    private void mostrarIntermedio() {
        CodigoIntermedio.Resultado r = irSeleccionado();
        if (r == null) { intermedio.setText(""); return; }
        intermedio.setText(LaboratorioModelos.formatear(r, formatoIR.getSelectedIndex()));
        intermedio.setCaretPosition(0);
    }

    private void generarIntermedio() {
        if (!prepararPipelineIntermedio()) return;
        verOptimizado.setSelected(false);
        mostrarIntermedio();
        resultados.setSelectedIndex(TAB_INTERMEDIO);
        salida.setText("CÓDIGO INTERMEDIO GENERADO\nLéxico, sintaxis y semántica correctos.\n"
                + "Instrucciones TAC: " + ultimoIntermedio.instrucciones.size()
                + " (optimizado disponible: " + ultimoOptimizador.optimizado.instrucciones.size() + ").");
        salida.setCaretPosition(0);
        actualizarEstado("Codigo intermedio correcto.");
    }

    private void ejecutarOptimizacion() {
        if (!prepararPipelineIntermedio()) return;
        verOptimizado.setSelected(true);
        mostrarIntermedio();
        resultados.setSelectedIndex(TAB_INTERMEDIO);
        salida.setText("OPTIMIZACIÓN DE CÓDIGO COMPLETADA\n" + ultimoOptimizador.reporte());
        salida.setCaretPosition(0);
        actualizarEstado("Optimizacion correcta.");
    }

    private String nombrePrograma() {
        if (ultimoInforme != null && ultimoInforme.arbol != null && !ultimoInforme.arbol.nombre.isEmpty()) {
            return ultimoInforme.arbol.nombre;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\bprograma\\s+([A-Za-z][A-Za-z0-9_]*)")
                .matcher(codigo.getText());
        return m.find() ? m.group(1) : "KLEIA";
    }

    private boolean prepararAsm() {
        if (!prepararPipelineIntermedio()) return false;
        CodigoIntermedio.Resultado fuenteIR = usarOptimizado.isSelected() && ultimoOptimizador != null
                ? ultimoOptimizador.optimizado : ultimoIntermedio;
        GeneradorCodigo.Resultado gen = GeneradorCodigo.generar(fuenteIR, nombrePrograma());
        if (usarMirilla.isSelected()) gen = GeneradorCodigo.conMirilla(gen);
        ultimoAsm = gen;
        if (!gen.correcto()) {
            asmArea.setText("; No compatible con Intel 8086:\n; " + String.join("\n; ", gen.errores));
            asmArea.setCaretPosition(0);
            salida.setText("GENERACIÓN 8086 BLOQUEADA\n" + String.join("\n", gen.errores)
                    + (gen.avisos.isEmpty() ? "" : "\n" + String.join("\n", gen.avisos)));
            salida.setCaretPosition(0);
            actualizarEstado("Error en la generacion 8086.");
            return false;
        }
        asmArea.setText(gen.asm);
        asmArea.setCaretPosition(0);
        return true;
    }

    private void generarAsmVista() {
        if (!prepararAsm()) return;
        resultados.setSelectedIndex(TAB_ASM);
        salida.setText("ENSAMBLADOR INTEL 8086 GENERADO\nPrograma: " + ultimoAsm.programa
                + "\nFuente IR: " + (usarOptimizado.isSelected() ? "Optimizado" : "Original")
                + (ultimoAsm.avisos.isEmpty() ? "" : "\n" + String.join("\n", ultimoAsm.avisos)));
        salida.setCaretPosition(0);
        actualizarEstado("Codigo 8086 generado correctamente.");
    }

    private String resolverEntradaDOS(Analizador.Informe inf) {
        String raw = entradaRapidaDOS.getText();
        if (raw != null && !raw.isEmpty()) {
            return raw.replace("\\n", "\n").replace("|", "\n");
        }
        // Si el programa solo declara alfabetos y modelos sin instrucciones imperativas,
        // Reconocimiento8086 genera prompts interactivos (leer) para cada modelo:
        // enviar una linea vacia (epsilon) por modelo permite ejecutarlo sin fallo EOF.
        if (inf != null && inf.arbol != null) {
            long cantModelos = inf.arbol.hijos.stream().filter(n -> n.clase.equals("modelo")).count();
            boolean soloDeclarativo = cantModelos > 0 && inf.arbol.hijos.stream().allMatch(n ->
                    n.clase.equals("modelo") || (n.clase.equals("declaracion") && n.constante && n.tipo.nombre.equals("alfabeto")));
            if (soloDeclarativo) {
                return "\n".repeat((int) cantModelos);
            }
        }
        return "";
    }

    /** Flujo completo: Analisis -> TAC -> ASM 8086 -> JWasm (.OBJ) -> JWlink (.EXE) -> DOSBox + Visor de Automata. */
    private void correr() {
        if (trabajo != null) { trabajo.cancel(true); trabajo = null; }
        if (!prepararAsm()) {
            // Si el programa tiene errores 8086 pero define un automata valido, igual lo renderizamos en Resultado Final
            if (!ultimosModelos.isEmpty()) {
                actualizarLayoutResultadoFinal(ultimosModelos);
                badgeEjecucion.setText("No ejecutable en 8086");
                badgeEjecucion.setForeground(EstiloKleia.AMBAR);
                badgeEjecucion.setBackground(new Color(255, 244, 220));
                metaEjecucion.setText("El modelo fue validado y dibujado abajo; revisa Diagnóstico para detalles 8086.");
                consolaReal.setForeground(new Color(246, 209, 143));
                consolaReal.setText(ultimoAsm == null ? "Fase previa con errores." : String.join("\n", ultimoAsm.errores));
                resultados.setSelectedIndex(TAB_RESULTADO_FINAL);
            }
            return;
        }

        final GeneradorCodigo.Resultado generado = ultimoAsm;
        final String nombre = generado.programa;
        final String datosEntrada = resolverEntradaDOS(ultimoInforme);
        final List<ModelosFormales.Modelo> modelosSnapshot = new ArrayList<>(ultimosModelos);

        actualizarLayoutResultadoFinal(modelosSnapshot);
        resultados.setSelectedIndex(TAB_RESULTADO_FINAL);

        badgeEjecucion.setText("Ejecutando en DOSBox...");
        badgeEjecucion.setForeground(EstiloKleia.AZUL);
        badgeEjecucion.setBackground(new Color(235, 239, 253));
        metaEjecucion.setText("Ensamblando con JWasm (.OBJ) → Enlazando con JWlink (.EXE) → Ejecutando en DOSBox...");
        consolaReal.setForeground(new Color(207, 219, 236));
        consolaReal.setText("Ejecutando " + Toolchain8086.limpiarNombre(nombre) + ".exe en DOSBox...");

        salida.setText("CÓDIGO 8086 GENERADO\nTraducción TAC -> ensamblador completada.\nEnsamblando con JWasm y enlazando con JWlink...\nEjecutando el .EXE en DOSBox...");
        actualizarEstado("Ejecución en curso.");

        SwingWorker<Toolchain8086.Resultado, Void> worker = new SwingWorker<>() {
            @Override protected Toolchain8086.Resultado doInBackground() {
                return Toolchain8086.ejecutar(generado.asm, nombre, datosEntrada, 20);
            }
            @Override protected void done() {
                if (trabajo == this) trabajo = null;
                if (isCancelled()) return;
                try {
                    Toolchain8086.Resultado r = get();
                    ultimaEjecucion = r;
                    String salidaLimpia = r.salida == null ? "" : r.salida.replace("\r\n", "\n").replace('\r', '\n');

                    if (r.correcto) {
                        badgeEjecucion.setText("✓ Correcta (DOS=" + r.codigoSalida + ")");
                        badgeEjecucion.setForeground(EstiloKleia.VERDE);
                        badgeEjecucion.setBackground(new Color(229, 246, 238));
                        String exeName = r.exe.isEmpty() ? nombre + ".exe" : new File(r.exe).getName();
                        metaEjecucion.setText(exeName);
                        consolaReal.setForeground(new Color(224, 247, 236));
                        consolaReal.setText(salidaLimpia.isEmpty()
                                ? "(El programa finalizó correctamente en DOSBox sin imprimir texto en consola)"
                                : salidaLimpia);
                    } else {
                        badgeEjecucion.setText("Error en ejecución" + (r.estadoDOSDisponible ? " · DOS=" + r.codigoSalida : ""));
                        badgeEjecucion.setForeground(EstiloKleia.ROJO);
                        badgeEjecucion.setBackground(new Color(253, 234, 238));
                        metaEjecucion.setText(r.errores.isEmpty() ? "Fallo en herramientas 8086." : r.errores.get(0));
                        consolaReal.setForeground(new Color(255, 168, 184));
                        StringBuilder errTxt = new StringBuilder();
                        if (!salidaLimpia.isEmpty()) errTxt.append(salidaLimpia).append("\n");
                        for (String e : r.errores) errTxt.append("[ERROR DOS] ").append(e).append("\n");
                        if (r.codigoSalida == 4) {
                            errTxt.append("\nSugerencia: escribe los datos de entrada en «Entrada DOS (stdin)» arriba y pulsa Ejecutar.");
                        }
                        consolaReal.setText(errTxt.toString().trim());
                    }
                    consolaReal.setCaretPosition(0);

                    salida.setText((r.correcto
                            ? "FLUJO .ASM -> .OBJ -> .EXE -> EJECUCION CORRECTA\n"
                            : "ERROR EN EL FLUJO .ASM -> .OBJ -> .EXE -> EJECUCION\n") + r.resumen());
                    salida.setCaretPosition(0);
                    actualizarEstado(r.correcto
                            ? "Ejecucion correcta: programa correcto."
                            : "Error de ensamblado, enlazado o ejecucion.");
                } catch (Exception ex) {
                    badgeEjecucion.setText("Fallo al ejecutar");
                    badgeEjecucion.setForeground(EstiloKleia.ROJO);
                    badgeEjecucion.setBackground(new Color(253, 234, 238));
                    String msg = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                    consolaReal.setForeground(new Color(255, 168, 184));
                    consolaReal.setText("ERROR AL EJECUTAR:\n" + msg);
                    salida.setText("ERROR AL EJECUTAR\n" + msg);
                    actualizarEstado("Error de ejecucion.");
                }
            }
        };
        trabajo = worker;
        worker.execute();
    }

    private void verAutomataDeclarado() {
        procesarAnalisisBase();
        if (!ultimoInforme.lexicoCorrecto || !ultimoInforme.sintaxisCorrecta
                || ultimoSemantico == null || !ultimoSemantico.correcto) {
            ejecutarSemantico();
            return;
        }
        boolean hayAutomata = ultimosModelos.stream().anyMatch(m -> m.automata != null);
        if (!hayAutomata) {
            JOptionPane.showMessageDialog(this,
                    "El programa actual no declara ningún autómata (afd, afnd o er).",
                    "Visor de Autómata", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        actualizarLayoutResultadoFinal(ultimosModelos);
        resultados.setSelectedIndex(TAB_RESULTADO_FINAL);
        actualizarEstado("Autómata renderizado correctamente.");
    }

    // ---------------- DIALOGOS Y VISTAS AVANZADAS U1-U4 ----------------
    private void abrirAsistente() {
        dialogo("KLEIA | Asistente por opciones", new AsistenteModelos(this::usarCodigoGenerado));
    }

    private void abrirLaboratorio() {
        try {
            dialogo("KLEIA | Laboratorio de modelos", new LaboratorioModelos(codigo.getText(), this::usarCodigoGenerado));
        } catch (IllegalArgumentException ex) {
            ejecutarSemantico();
            salida.append("\n" + ex.getMessage());
        }
    }

    private void abrirDialogoU1() {
        procesarAnalisisBase();
        if (ultimoSemantico == null || !ultimoSemantico.correcto) { ejecutarSemantico(); return; }
        JTabbedPane tabs = new JTabbedPane();
        EstiloKleia.pestanas(tabs);
        tabs.addTab("Árbol de expresiones", VistasCompilador.expresiones(ultimoInforme, 1, 1));
        tabs.addTab("Ámbitos y referencias", VistasCompilador.ambitos(ultimoInforme, ultimoAsm, codigo.getText()));
        tabs.addTab("Árbol del programa", VistasCompilador.arbolPrograma(ultimoInforme));
        dialogo("KLEIA | Unidad 1 · Árboles y Ámbitos", envolverDialogo(tabs, 980, 640));
    }

    private void abrirDialogoU2() {
        if (!prepararPipelineIntermedio()) return;
        JComponent vista = VistasCodigo.intermedio(codigo.getText(), ultimoInforme, irSeleccionado(), formatoIR.getSelectedIndex());
        dialogo("KLEIA | Unidad 2 · Sincronización Fuente ↔ Código Intermedio", envolverDialogo(vista, 1020, 640));
    }

    private void abrirDialogoU3() {
        if (!prepararPipelineIntermedio()) return;
        JComponent vista = VistasCompilador.optimizacion(ultimoOptimizador);
        dialogo("KLEIA | Unidad 3 · Bloques Básicos, CFG y Optimización", envolverDialogo(vista, 1040, 660));
    }

    private void abrirDialogoU4() {
        if (!prepararAsm()) return;
        JTabbedPane tabs = new JTabbedPane();
        EstiloKleia.pestanas(tabs);
        tabs.addTab("Fuente ↔ TAC ↔ ASM", VistasCodigo.ensamblador(
                codigo.getText(), ultimoInforme,
                usarOptimizado.isSelected() && ultimoOptimizador != null ? ultimoOptimizador.optimizado : ultimoIntermedio,
                ultimoAsm, entradaRapidaDOS.getText(), ultimaEjecucion,
                ultimaEjecucion == null ? null : Toolchain8086.Etapa.EJECUTAR,
                () -> copiarTexto(ultimoAsm.asm),
                () -> guardarTexto(ultimoAsm.asm, ultimoAsm.programa + ".asm")));
        tabs.addTab("Ubicaciones y Registros", VistasCompilador.memoriaRegistros(ultimoAsm));
        dialogo("KLEIA | Unidad 4 · Ensamblador 8086, Segmentos y Marcos BP", envolverDialogo(tabs, 1060, 660));
    }

    private static JPanel envolverDialogo(JComponent c, int w, int h) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Color.WHITE);
        p.setPreferredSize(new Dimension(w, h));
        p.add(c, BorderLayout.CENTER);
        return p;
    }

    private boolean usarCodigoGenerado(String texto) {
        if (!confirmarReemplazo()) return false;
        codigo.setText(texto);
        archivoActual = null;
        modificado = true;
        actualizarNombre();
        ejecutarSemantico();
        return true;
    }

    private void dialogo(String titulo, JPanel contenido) {
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), titulo, Dialog.ModalityType.APPLICATION_MODAL);
        d.setContentPane(contenido);
        d.pack();
        Dimension pantalla = Toolkit.getDefaultToolkit().getScreenSize();
        d.setSize(Math.min(d.getWidth(), pantalla.width - 60), Math.min(d.getHeight(), pantalla.height - 80));
        d.setLocationRelativeTo(this);
        d.setVisible(true);
    }

    private void copiarTexto(String texto) {
        if (texto != null && !texto.isEmpty()) {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new java.awt.datatransfer.StringSelection(texto), null);
        }
    }

    private void guardarTexto(String texto, String nombreSugerido) {
        if (texto == null || texto.isEmpty()) return;
        JFileChooser f = new JFileChooser();
        f.setSelectedFile(new File(nombreSugerido));
        if (f.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            Files.writeString(f.getSelectedFile().toPath(), texto, StandardCharsets.UTF_8);
            actualizarEstado("Archivo exportado: " + f.getSelectedFile().getName());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error al exportar", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ---------------- FASES CLASICAS (LEXICO, SINTACTICO, SEMANTICO) ----------------
    private void ejecutarLexico() {
        procesarAnalisisBase();
        mostrarTablaTokens();
        resultados.setSelectedIndex(TAB_TABLA);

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
            resultados.setSelectedIndex(TAB_REGLAS);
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
                ? "ANALISIS SEMANTICO CORRECTO\nComprobaciones estaticas completadas.\n"
                : "ERRORES SEMANTICOS ENCONTRADOS (" + ultimoSemantico.errores.size() + "):\n");
        for (String e : ultimoSemantico.errores) diagnostico.append(e).append("\n");
        if (!ultimoSemantico.avisos.isEmpty()) {
            diagnostico.append("\nAVISOS Y COMPROBACIONES PENDIENTES PARA EJECUCION\n");
        }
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
        resultados.setSelectedIndex(TAB_PARTES);
        actualizarEstado("Partes del programa delimitadas.");
    }

    // ---------------- TABLAS DE SIMBOLOS (T.S.) ----------------
    private void mostrarTablaTokens() {
        if (ultimoInforme == null) procesarAnalisisBase();
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Línea", "Columna", "Token", "Lexema"});
        tabla.getColumnModel().getColumn(0).setPreferredWidth(55);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(65);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(140);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(220);

        for (Token t : ultimoInforme.tokens) {
            modeloTabla.addRow(new Object[]{t.beginLine, t.beginColumn, Analizador.nombre(t), Analizador.visible(t.image)});
        }
        resultados.setTitleAt(TAB_TABLA, "Tokens");
        resultados.setSelectedIndex(TAB_TABLA);
    }

    private boolean prepararTablas() {
        if (ultimoInforme == null) procesarAnalisisBase();
        if (ultimoSemantico == null) {
            salida.setText("Corrige primero el lexico y la sintaxis.\n" + ultimoInforme.mensaje);
            actualizarEstado("Hay un error para corregir.");
            return false;
        }
        return true;
    }

    private void mostrarTablaFija() {
        List<AnalizadorSemantico.Simbolo> lista = ultimoSemantico != null
                ? ultimoSemantico.tablaFija : AnalizadorSemantico.catalogoFijo().tablaFija;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Palabra Reservada", "Tipo", "Categoría"});
        for (AnalizadorSemantico.Simbolo s : lista) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria});
        }
        resultados.setTitleAt(TAB_TABLA, "T.S. Fija");
        resultados.setSelectedIndex(TAB_TABLA);
    }

    private void mostrarTablaId() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Identificador", "Tipo", "Categoría", "Ámbito", "Línea"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaId) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea});
        }
        resultados.setTitleAt(TAB_TABLA, "T.S. Identificadores");
        resultados.setSelectedIndex(TAB_TABLA);
    }

    private void mostrarTablaFunc() {
        List<AnalizadorSemantico.Simbolo> lista = ultimoSemantico != null
                ? ultimoSemantico.tablaFunc : AnalizadorSemantico.catalogoFijo().tablaFunc;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Función", "Tipo Retorno", "Parámetros", "Ámbito"});
        for (AnalizadorSemantico.Simbolo s : lista) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.infoExtra, s.ambito});
        }
        resultados.setTitleAt(TAB_TABLA, "T.S. Funciones Fijas");
        resultados.setSelectedIndex(TAB_TABLA);
    }

    private void mostrarTablaFuncUsuario() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Función", "Tipo Retorno", "Ámbito", "Línea", "Parámetros"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaFuncUsuario) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.ambito, s.linea, s.infoExtra});
        }
        resultados.setTitleAt(TAB_TABLA, "T.S. Funciones del Usuario");
        resultados.setSelectedIndex(TAB_TABLA);
    }

    private void mostrarTablaModelo() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Modelo", "Tipo", "Categoría", "Ámbito", "Línea", "Info"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaModelo) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea, s.infoExtra});
        }
        resultados.setTitleAt(TAB_TABLA, "T.S. Modelos");
        resultados.setSelectedIndex(TAB_TABLA);
    }

    private void mostrarTablaUso() {
        if (!prepararTablas()) return;
        modeloTabla.setDataVector(new Object[][]{}, new Object[]{"Función", "Tipo Retorno", "Categoría", "Ámbito", "Línea"});
        for (AnalizadorSemantico.Simbolo s : ultimoSemantico.tablaUso) {
            modeloTabla.addRow(new Object[]{s.nombre, s.tipo, s.categoria, s.ambito, s.linea});
        }
        resultados.setTitleAt(TAB_TABLA, "T.S. Funciones del Programa");
        resultados.setSelectedIndex(TAB_TABLA);
    }

    public static void abrir() {
        SwingUtilities.invokeLater(() -> {
            EstiloKleia.configurar();
            VentanaKleia vista = new VentanaKleia();
            JFrame frame = new JFrame("KLEIA | Léxico, sintáctico, semántico y 8086");
            frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
            frame.setIconImage(EstiloKleia.iconoAplicacion());
            frame.setJMenuBar(vista.menus());
            frame.setContentPane(vista);
            frame.addWindowListener(new java.awt.event.WindowAdapter() {
                @Override public void windowClosing(java.awt.event.WindowEvent e) {
                    if (vista.confirmarReemplazo()) {
                        if (vista.trabajo != null) vista.trabajo.cancel(true);
                        frame.dispose();
                    }
                }
            });
            Rectangle pantalla = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(1060, pantalla.width - 40), Math.min(680, pantalla.height - 50)));
            int ancho = Math.min(1300, pantalla.width - 40), alto = Math.min(860, pantalla.height - 50);
            frame.setBounds(pantalla.x + (pantalla.width - ancho) / 2, pantalla.y + (pantalla.height - alto) / 2, ancho, alto);
            frame.setVisible(true);
            vista.codigo.requestFocusInWindow();
        });
    }
}
