import javax.swing.*;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Componentes visuales ligeros que conservan los comportamientos de Swing. */
final class EstiloKleia {
    static final Color FONDO=new Color(9,16,33),PANEL=new Color(16,28,51),BORDE=new Color(54,87,163),TEXTO=new Color(225,235,253),MUTED=new Color(165,185,216),AZUL=new Color(108,222,250),VIOLETA=new Color(80,77,211),NAVY=new Color(11,20,38),VERDE=new Color(116,230,178),ROJO=new Color(255,146,167),AMBAR=new Color(255,207,127),ALTERNA=new Color(21,36,64),SELECCION=new Color(36,66,119);
    static Font fuente(int size,boolean bold){return new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size);}
    static void configurar(){
        try{UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());}catch(Exception ex){/* Se utiliza el tema disponible. */}
        for(String key:new String[]{"Label.font","Button.font","Menu.font","MenuItem.font","Table.font","TableHeader.font","TabbedPane.font","ComboBox.font","OptionPane.messageFont"})UIManager.put(key,fuente(13,false));
        for(String k:new String[]{"Panel","Button","MenuBar","Menu","MenuItem","CheckBoxMenuItem","PopupMenu","ScrollPane","Viewport","SplitPane","Label","TabbedPane","ComboBox","CheckBox","TextArea","TextField","TextPane","FormattedTextField","Tree","List","Table","TableHeader","OptionPane","Spinner","ScrollBar"}){UIManager.put(k+".background",PANEL);UIManager.put(k+".foreground",TEXTO);UIManager.put(k+".selectionBackground",SELECCION);UIManager.put(k+".selectionForeground",TEXTO);UIManager.put(k+".caretForeground",AZUL);}
        UIManager.put("control",PANEL);UIManager.put("text",TEXTO);UIManager.put("nimbusBase",FONDO);UIManager.put("Tree.textForeground",TEXTO);UIManager.put("Tree.textBackground",PANEL);UIManager.put("TitledBorder.titleColor",MUTED);UIManager.put("ScrollBar.width",12);
        UIManager.put("ScrollBar.track",NAVY);UIManager.put("ScrollBar.trackHighlight",ALTERNA);
        UIManager.put("ScrollBar.thumb",SELECCION);UIManager.put("ScrollBar.thumbDarkShadow",FONDO);
        UIManager.put("ScrollBar.thumbHighlight",BORDE);UIManager.put("ScrollBar.thumbShadow",SELECCION);
        UIManager.put("ScrollBar.gradient",java.util.List.of(0f,0f,SELECCION,SELECCION,SELECCION));
        UIManager.put("controlShadow",SELECCION);UIManager.put("controlDkShadow",FONDO);
        UIManager.put("controlHighlight",BORDE);UIManager.put("controlLtHighlight",ALTERNA);
        UIManager.put("controlText",TEXTO);UIManager.put("Button.gradient",java.util.List.of(0f,0f,PANEL,PANEL,PANEL));
        UIManager.put("ComboBox.buttonBackground",PANEL);UIManager.put("ComboBox.disabledForeground",MUTED);
        UIManager.put("ScrollBarUI",BarraOscura.class.getName());
        for(String[] par:new String[][]{{"openButtonText","Abrir"},{"saveButtonText","Guardar"},{"cancelButtonText","Cancelar"},{"fileNameLabelText","Nombre del archivo:"},{"filesOfTypeLabelText","Tipo de archivo:"},{"lookInLabelText","Buscar en:"},{"saveInLabelText","Guardar en:"},{"openDialogTitleText","Abrir programa"},{"saveDialogTitleText","Guardar programa"}})UIManager.put("FileChooser."+par[0],par[1]);
    }
    static JLabel etiqueta(String text,int size,Color color,boolean bold){JLabel l=new JLabel(text);l.setFont(fuente(size,bold));l.setForeground(color);return l;}
    static JScrollPane scroll(JComponent view,Color background){JScrollPane s=new JScrollPane(view);s.setBorder(BorderFactory.createEmptyBorder());s.getViewport().setBackground(background==Color.WHITE?PANEL:background);s.setBackground(PANEL);s.getVerticalScrollBar().setUnitIncrement(20);return s;}
    static JScrollPane detalle(JTextArea texto,int filas){
        JScrollPane s=scroll(texto,PANEL);
        s.setPreferredSize(new Dimension(0,filas*texto.getFontMetrics(texto.getFont()).getHeight()+8));
        return s;
    }
    public static final class BarraOscura extends javax.swing.plaf.basic.BasicScrollBarUI {
        public static javax.swing.plaf.ComponentUI createUI(JComponent c){return new BarraOscura();}
        private JButton flecha(int sentido){return new javax.swing.plaf.basic.BasicArrowButton(sentido,NAVY,BORDE,MUTED,NAVY);}
        @Override protected JButton createDecreaseButton(int sentido){return flecha(sentido);}
        @Override protected JButton createIncreaseButton(int sentido){return flecha(sentido);}
        @Override protected void paintTrack(Graphics g,JComponent c,Rectangle r){g.setColor(NAVY);g.fillRect(r.x,r.y,r.width,r.height);}
        @Override protected void paintThumb(Graphics g,JComponent c,Rectangle r){if(!r.isEmpty()&&c.isEnabled()){g.setColor(isThumbRollover()?BORDE:SELECCION);g.fillRoundRect(r.x+1,r.y+1,r.width-2,r.height-2,7,7);}}
    }
    static JSplitPane division(int sentido,Component a,Component b,double peso){
        JSplitPane s=new JSplitPane(sentido,a,b){
            @Override public void doLayout(){
                int espacio=(getOrientation()==VERTICAL_SPLIT?getHeight():getWidth())-getDividerSize();
                if(getDividerLocation()<0&&espacio>0){
                    boolean vertical=getOrientation()==VERTICAL_SPLIT;
                    Dimension minA=getLeftComponent().getMinimumSize(),minB=getRightComponent().getMinimumSize();
                    Dimension prefB=getRightComponent().getPreferredSize();
                    int inicio=peso==1?espacio-(vertical?prefB.height:prefB.width):(int)Math.round(espacio*peso);
                    setDividerLocation(Math.max(0,Math.min(espacio-(vertical?minB.height:minB.width),Math.max(vertical?minA.height:minA.width,inicio))));
                }
                super.doLayout();
            }
        };
        s.setUI(new BasicSplitPaneUI(){
            @Override public BasicSplitPaneDivider createDefaultDivider(){return new BasicSplitPaneDivider(this){
                @Override public void paint(Graphics g){
                    g.setColor(FONDO);g.fillRect(0,0,getWidth(),getHeight());g.setColor(BORDE);
                    int x=getWidth()/2,y=getHeight()/2;
                    if(sentido==JSplitPane.VERTICAL_SPLIT)g.fillRoundRect(x-18,y-2,36,4,4,4);
                    else g.fillRoundRect(x-2,y-18,4,36,4,4);
                    super.paint(g);
                }
            };}
        });
        s.setBorder(BorderFactory.createEmptyBorder());s.setBackground(FONDO);
        s.setDividerSize(9);s.setResizeWeight(peso);s.setContinuousLayout(true);return s;
    }
    static JButton boton(String text,String icon,Color accent,boolean primary,Runnable action){Boton b=new Boton(text,icon,accent,primary);b.addActionListener(e->action.run());return b;}
    static JPanel superficie(JComponent component){JPanel p=new JPanel(new BorderLayout());p.setOpaque(false);p.setBorder(BorderFactory.createLineBorder(BORDE));p.add(component);return p;}
    static void tabla(JTable table){
        table.setBackground(PANEL);table.setForeground(TEXTO);table.setFont(fuente(12,false));table.setRowHeight(29);table.setShowVerticalLines(false);table.setShowHorizontalLines(true);table.setGridColor(BORDE.darker());table.setIntercellSpacing(new Dimension(0,1));table.setSelectionBackground(SELECCION);table.setSelectionForeground(AZUL);table.setFillsViewportHeight(true);table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setBackground(ALTERNA);table.getTableHeader().setForeground(MUTED);table.getTableHeader().setFont(fuente(12,true));table.getTableHeader().setBorder(BorderFactory.createMatteBorder(0,0,1,0,BORDE));
        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer(){
            private static final long serialVersionUID=1L;
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focus,int row,int col){super.getTableCellRendererComponent(t,value,selected,false,row,col);setBorder(BorderFactory.createEmptyBorder(0,10,0,10));setBackground(selected?SELECCION:row%2==0?PANEL:ALTERNA);setForeground(selected?AZUL:TEXTO);String name=t.getColumnName(col);setHorizontalAlignment(name.equals("Línea")||name.equals("Columna")?SwingConstants.CENTER:SwingConstants.LEFT);setFont(name.equals("Lexema")||name.equals("Token")?new Font("Monospaced",Font.PLAIN,12):fuente(12,false));setToolTipText(value==null?null:"<html>"+value.toString().replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</html>");return this;}
        });
    }
    static JComponent consulta(JTable t){
        tabla(t);t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);t.setAutoCreateRowSorter(true);for(int j=0;j<t.getColumnCount();j++)if(t.getColumnModel().getColumn(j).getPreferredWidth()==75)t.getColumnModel().getColumn(j).setPreferredWidth(j==t.getColumnCount()-1?260:150);
        var filtro=new JTextField(19);Runnable filtrar=()->{var orden=(javax.swing.table.TableRowSorter<?>)t.getRowSorter();orden.setRowFilter(filtro.getText().isEmpty()?null:RowFilter.regexFilter("(?iu)"+java.util.regex.Pattern.quote(filtro.getText())));};
        VistasModelos.alEditar(filtro,filtrar);t.getModel().addTableModelListener(e->{if(e.getFirstRow()==javax.swing.event.TableModelEvent.HEADER_ROW)SwingUtilities.invokeLater(filtrar);});
        JPanel p=new JPanel(new BorderLayout()),cab=new JPanel(new FlowLayout(FlowLayout.LEFT));cab.add(new JLabel("Filtrar"));cab.add(filtro);cab.add(boton("Copiar selección","tabla",AZUL,false,()->{if(t.getSelectedRowCount()==0)return;StringBuilder b=new StringBuilder();for(int i:t.getSelectedRows()){for(int j=0;j<t.getColumnCount();j++){if(j!=0)b.append('\t');b.append(t.getValueAt(i,j));}b.append('\n');}Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(b.toString()),null);}));p.add(cab,BorderLayout.NORTH);p.add(new JScrollPane(t));return p;
    }
    static void pestanas(JTabbedPane p){pestanas(p,false);}
    static void pestanas(JTabbedPane p,boolean compactas){p.setFont(fuente(12,true));p.setForeground(MUTED);p.setBackground(PANEL);p.setUI(new BasicTabbedPaneUI(){
        @Override protected void installDefaults(){super.installDefaults();tabInsets=new Insets(6,compactas?6:10,6,compactas?6:10);contentBorderInsets=new Insets(0,0,0,0);tabAreaInsets=new Insets(0,0,0,0);selectedTabPadInsets=new Insets(0,0,0,0);}
        @Override protected void paintTabBackground(Graphics g,int placement,int index,int x,int y,int w,int h,boolean selected){g.setColor(PANEL);g.fillRect(x,y,w,h);if(selected){g.setColor(AZUL);g.fillRect(x+8,y+h-3,w-16,3);}}
        @Override protected void paintTabBorder(Graphics g,int placement,int index,int x,int y,int w,int h,boolean selected){}
        @Override protected void paintContentBorder(Graphics g,int placement,int selected){}
        @Override protected void paintFocusIndicator(Graphics g,int placement,Rectangle[] rects,int index,Rectangle icon,Rectangle text,boolean selected){}
    });}
    static final class Boton extends JButton {
        private static final long serialVersionUID=1L;final Color accent;final boolean primary;
        Boton(String text,String icon,Color color,boolean primary){super(text,new Icono(icon,primary?Color.WHITE:color,16));accent=color;this.primary=primary;setFont(fuente(12,true));setForeground(primary?Color.WHITE:TEXTO);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);setOpaque(false);setBorder(BorderFactory.createEmptyBorder(10,13,10,13));setIconTextGap(8);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));setRolloverEnabled(true);}
        @Override protected void paintComponent(Graphics g){Graphics2D gg=(Graphics2D)g.create();gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);Color bg=primary?accent:PANEL;if(getModel().isPressed())bg=primary?accent.darker():SELECCION;else if(getModel().isRollover())bg=primary?accent.brighter():ALTERNA;gg.setColor(bg);gg.fillRoundRect(0,0,getWidth()-1,getHeight()-1,10,10);gg.setColor(primary?bg:BORDE);gg.drawRoundRect(0,0,getWidth()-1,getHeight()-1,10,10);if(isFocusOwner()){gg.setColor(primary?Color.WHITE:accent);gg.drawRoundRect(3,3,getWidth()-7,getHeight()-7,7,7);}gg.dispose();super.paintComponent(g);}
    }
    static final class Icono implements Icon {
        final String tipo;final Color color;final int tam;
        Icono(String tipo,Color color,int tam){this.tipo=tipo;this.color=color;this.tam=tam;}
        public int getIconWidth(){return tam;}public int getIconHeight(){return tam;}
        public void paintIcon(Component c,Graphics g,int x,int y){Graphics2D gg=(Graphics2D)g.create();gg.translate(x,y);gg.scale(tam/18.0,tam/18.0);gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);gg.setColor(color);gg.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            switch(tipo){
            case "abrir":gg.draw(new RoundRectangle2D.Double(1,5,16,11,2,2));gg.drawLine(2,5,2,2);gg.drawLine(2,2,7,2);gg.drawLine(7,2,10,5);break;
            case "guardar":gg.drawRoundRect(2,1,14,16,2,2);gg.drawRect(5,1,7,5);gg.drawRect(5,11,8,6);break;
            case "nuevo":gg.drawRoundRect(4,1,11,16,1,1);gg.drawLine(7,9,12,9);gg.drawLine(9,6,9,12);break;
            case "play":Path2D tri=new Path2D.Double();tri.moveTo(5,3);tri.lineTo(14,9);tri.lineTo(5,15);tri.closePath();gg.fill(tri);break;
            case "pausa":gg.fillRect(5,3,3,12);gg.fillRect(10,3,3,12);break;
            case "anterior":case "inicio":gg.drawLine(12,3,6,9);gg.drawLine(6,9,12,15);if(tipo.equals("inicio"))gg.drawLine(3,3,3,15);break;
            case "siguiente":case "fin":gg.drawLine(5,3,11,9);gg.drawLine(11,9,5,15);if(tipo.equals("fin"))gg.drawLine(14,3,14,15);break;
            case "reiniciar":gg.drawArc(3,3,12,12,140,285);gg.drawLine(3,3,3,8);gg.drawLine(3,8,8,8);break;
            case "lexico":gg.drawLine(2,5,16,5);gg.drawLine(2,9,12,9);gg.drawLine(2,13,16,13);break;
            case "sintactico":gg.drawRect(7,1,4,4);gg.drawLine(9,5,9,10);gg.drawLine(3,10,15,10);gg.drawLine(3,10,3,13);gg.drawLine(15,10,15,13);gg.drawRect(1,13,4,4);gg.drawRect(13,13,4,4);break;
            case "check":gg.drawOval(1,1,16,16);gg.drawLine(5,9,8,12);gg.drawLine(8,12,13,6);break;
            case "tabla":gg.drawRoundRect(1,2,16,14,2,2);gg.drawLine(1,7,17,7);gg.drawLine(7,2,7,16);break;
            case "logo":gg.drawLine(6,4,2,9);gg.drawLine(2,9,6,14);gg.drawLine(12,4,16,9);gg.drawLine(16,9,12,14);gg.drawLine(10,2,8,16);break;
            default:gg.drawRoundRect(3,3,11,12,2,2);gg.drawLine(6,1,16,1);gg.drawLine(16,1,16,12);
            }gg.dispose();}
    }
    static BufferedImage iconoAplicacion(){BufferedImage image=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);Graphics2D g=image.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(VIOLETA);g.fillRoundRect(0,0,64,64,18,18);new Icono("logo",Color.WHITE,42).paintIcon(null,g,11,11);g.dispose();return image;}
}
