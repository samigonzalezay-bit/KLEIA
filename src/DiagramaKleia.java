import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Lienzo vectorial compartido. Las coordenadas del modelo no dependen del zoom. */
final class DiagramaKleia extends JComponent {
    static final Color NORMAL = EstiloKleia.VIOLETA, ACTIVO = EstiloKleia.AZUL;
    static final class Nodo {
        final double x,y,w,h; final String texto; final boolean circulo,inicial,acepta;
        final Color color;
        Nodo(double x,double y,double w,double h,String texto,boolean circulo,boolean inicial,boolean acepta,Color color){
            this.x=x;this.y=y;this.w=w;this.h=h;this.texto=texto;this.circulo=circulo;this.inicial=inicial;this.acepta=acepta;this.color=color;
        }
        Shape forma(double margen){return circulo?new Ellipse2D.Double(x-w/2+margen,y-h/2+margen,w-2*margen,h-2*margen)
            :new RoundRectangle2D.Double(x-w/2+margen,y-h/2+margen,w-2*margen,h-2*margen,14,14);}
        Point2D borde(double tx,double ty){
            double dx=tx-x,dy=ty-y;
            double f=circulo?Math.hypot(dx/(w/2),dy/(h/2)):Math.max(Math.abs(dx)/(w/2),Math.abs(dy)/(h/2));
            return new Point2D.Double(x+dx/f,y+dy/f);
        }
    }
    static final class Arista {
        final Nodo a,b;final String texto;final Color color;final Point2D via;
        Arista(Nodo a,Nodo b,String texto,Color color,Point2D via){this.a=a;this.b=b;this.texto=texto;this.color=color;this.via=via;}
    }
    final List<Nodo> nodos=new ArrayList<>();final List<Arista> aristas=new ArrayList<>();
    Set<Nodo> activos=Set.of();Set<Arista> recorridas=Set.of();Set<Nodo> visibles;Set<Arista> aristasVisibles;
    private Rectangle2D limites=new Rectangle2D.Double(0,0,100,100);
    private double zoom=1,x,y;private boolean auto=true;private Point inicio,anterior;
    private Consumer<Nodo> seleccion=n->{};
    DiagramaKleia(){
        setPreferredSize(new Dimension(480,260));
        setFont(EstiloKleia.fuente(12,true));setOpaque(true);setBackground(new Color(250,252,255));setToolTipText("");
        MouseAdapter m=new MouseAdapter(){
            public void mousePressed(MouseEvent e){inicio=anterior=e.getPoint();}
            public void mouseDragged(MouseEvent e){if(anterior==null)return;auto=false;x+=e.getX()-anterior.x;y+=e.getY()-anterior.y;anterior=e.getPoint();repaint();}
            public void mouseReleased(MouseEvent e){if(inicio!=null&&inicio.distance(e.getPoint())<4){Nodo n=en(e);if(n!=null)seleccion.accept(n);}inicio=anterior=null;}
            public void mouseWheelMoved(MouseWheelEvent e){zoom(Math.pow(1.13,-e.getPreciseWheelRotation()),e.getX(),e.getY());}
        };addMouseListener(m);addMouseMotionListener(m);addMouseWheelListener(m);
        addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){if(auto)ajustar();}});
    }
    void alSeleccionar(Consumer<Nodo> c){seleccion=c;}
    private Nodo en(MouseEvent e){double px=(e.getX()-x)/zoom,py=(e.getY()-y)/zoom;for(Nodo n:nodos)if((visibles==null||visibles.contains(n))&&n.forma(0).contains(px,py))return n;return null;}
    @Override public String getToolTipText(MouseEvent e){Nodo n=en(e);return n==null?null:n.texto.replace('\n',' ');}
    void cerrarDiseno(){
        Rectangle2D r=null;for(Nodo n:nodos){Rectangle2D b=new Rectangle2D.Double(n.x-n.w/2-40,n.y-n.h/2-58,n.w+80,n.h+88);r=r==null?b:r.createUnion(b);}
        if(r!=null)for(Arista a:aristas){double w=a.texto.isEmpty()?18:getFontMetrics(getFont()).stringWidth(a.texto)/2.0+12;
            if(a.via!=null){r=r.createUnion(new Rectangle2D.Double(a.via.getX()-w,a.via.getY()-22,w*2,44));double centro=(a.a.x+2*a.via.getX()+a.b.x)/4;r=r.createUnion(new Rectangle2D.Double(centro-w,a.via.getY()-22,w*2,44));}
            else if(a.a==a.b)r=r.createUnion(new Rectangle2D.Double(a.a.x-w,a.a.y-a.a.h/2-58,w*2,44));}
        limites=r==null?new Rectangle2D.Double(0,0,100,100):r;ajustar();
    }
    void acercar(){zoom(1.28,getWidth()/2.0,getHeight()/2.0);}
    void alejar(){zoom(1/1.28,getWidth()/2.0,getHeight()/2.0);}
    void ajustarVista(){ajustar();}
    void exportarPNG(){exportar();}
    void ampliarVista(JPanel origen){ampliar(origen);}
    private void ajustar(){auto=true;encuadrar();repaint();}
    private void encuadrar(){if(getWidth()<=0||getHeight()<=0)return;zoom=Math.min(1.25,Math.min(getWidth()/limites.getWidth(),getHeight()/limites.getHeight()));x=getWidth()/2.0-zoom*limites.getCenterX();y=getHeight()/2.0-zoom*limites.getCenterY();}
    void seguir(Nodo n){if(!auto)enfocar(n);}
    private void zoom(double f,double px,double py){auto=false;double z=Math.max(Math.min(.035,zoom),Math.min(5,zoom*f));x=px-(px-x)*z/zoom;y=py-(py-y)*z/zoom;zoom=z;repaint();}
    void enfocar(Nodo n){if(n==null||getWidth()==0)return;if(zoom*n.w<35||n.x*zoom+x<30||n.x*zoom+x>getWidth()-30||n.y*zoom+y<30||n.y*zoom+y>getHeight()-30){auto=false;zoom=Math.max(zoom,.65);x=getWidth()/2.0-n.x*zoom;y=getHeight()/2.0-n.y*zoom;}repaint();}
    JComponent panel(String leyenda){return panel(leyenda,false);}
    JComponent panel(String leyenda,boolean compacto){
        JPanel p=new JPanel(new BorderLayout());JPanel herramientas=herramientas();
        JButton ampliar=boton("Ampliar",()->ampliar(p));ampliar.setToolTipText("Abrir este diagrama interactivo en una vista más grande");herramientas.add(ampliar);
        if(compacto){setToolTipText(leyenda);}
        else{JLabel l=new JLabel(leyenda);l.setToolTipText(leyenda);l.setFont(getFont().deriveFont(Font.PLAIN));l.setForeground(EstiloKleia.MUTED);l.setBorder(BorderFactory.createEmptyBorder(0,12,0,4));herramientas.add(l);}
        p.add(compacto?herramientas:barra(herramientas),BorderLayout.NORTH);p.add(this);return p;
    }
    private JPanel herramientas(){
        JPanel herramientas=new JPanel(new FlowLayout(FlowLayout.LEFT,5,1));herramientas.setBackground(EstiloKleia.PANEL);
        herramientas.add(boton("−",()->zoom(1/1.3,getWidth()/2.0,getHeight()/2.0)));
        herramientas.add(boton("+",()->zoom(1.3,getWidth()/2.0,getHeight()/2.0)));
        herramientas.add(boton("Ajustar",this::ajustar));herramientas.add(boton("Exportar PNG",this::exportar));
        herramientas.add(new JLabel("Rueda: zoom · Arrastrar: desplazar"));return herramientas;
    }
    private void ampliar(JPanel origen){
        if(GraphicsEnvironment.isHeadless())return;
        Window ventana=SwingUtilities.getWindowAncestor(origen);if(ventana==null)return;
        JDialog dialogo=new JDialog(ventana,"Diagrama ampliado · KLEIA",Dialog.ModalityType.APPLICATION_MODAL);
        dialogo.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel comandos=herramientas();comandos.add(boton("Volver",dialogo::dispose));dialogo.add(barra(comandos),BorderLayout.NORTH);
        dialogo.getRootPane().registerKeyboardAction(e->dialogo.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        double z=zoom,px=x,py=y;boolean ajuste=auto;
        dialogo.add(this);dialogo.setSize(Math.max(480,ventana.getWidth()-32),Math.max(320,ventana.getHeight()-32));dialogo.setLocationRelativeTo(ventana);
        try{ajustar();dialogo.setVisible(true);}finally{origen.add(this);zoom=z;x=px;y=py;auto=ajuste;origen.revalidate();origen.repaint();}
    }
    static JScrollPane barra(JComponent c){JScrollPane s=new JScrollPane(c,ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);s.setBorder(null);s.setMinimumSize(new Dimension(0,c.getPreferredSize().height));s.setPreferredSize(new Dimension(0,c.getPreferredSize().height+s.getHorizontalScrollBar().getPreferredSize().height));s.getHorizontalScrollBar().setUnitIncrement(32);return s;}
    BufferedImage imagen(){
        double s=Math.min(2,Math.min(4500/limites.getWidth(),4500/limites.getHeight()));
        BufferedImage i=new BufferedImage((int)Math.ceil(s*limites.getWidth()),(int)Math.ceil(s*limites.getHeight()),BufferedImage.TYPE_INT_RGB);
        Graphics2D g=i.createGraphics();g.setColor(getBackground());g.fillRect(0,0,i.getWidth(),i.getHeight());g.scale(s,s);g.translate(-limites.getX(),-limites.getY());dibujar(g);g.dispose();return i;
    }
    private void exportar(){
        JFileChooser f=new JFileChooser();f.setSelectedFile(new java.io.File("diagrama.png"));if(f.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        java.io.File destino=f.getSelectedFile();if(!destino.getName().toLowerCase(Locale.ROOT).endsWith(".png"))destino=new java.io.File(destino.getPath()+".png");
        if(destino.exists()&&JOptionPane.showConfirmDialog(this,"¿Sobrescribir "+destino.getName()+"?","Exportar",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        try{ImageIO.write(imagen(),"png",destino);}catch(java.io.IOException ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Exportar",JOptionPane.ERROR_MESSAGE);}
    }
    static JButton boton(String texto,Runnable r){JButton b=new JButton(texto);b.setBackground(Color.WHITE);b.setForeground(EstiloKleia.TEXTO);b.setFocusPainted(false);b.setMargin(new Insets(2,8,2,8));b.addActionListener(e->r.run());return b;}
    @Override protected void paintComponent(Graphics g){if(auto)encuadrar();Graphics2D a=(Graphics2D)g.create();a.setColor(getBackground());a.fillRect(0,0,getWidth(),getHeight());a.translate(x,y);a.scale(zoom,zoom);dibujar(a);a.dispose();}
    private void dibujar(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        double escala=Math.max(0.0001,g.getTransform().getScaleX());
        Font base=getFont();g.setFont(base.deriveFont((float)Math.max(base.getSize2D(),10.5/escala)));
        float grosorActivo=(float)Math.max(1.8,3.4/escala);
        for(Arista a:aristas){Nodo n=a.a,m=a.b;if(aristasVisibles!=null&&!aristasVisibles.contains(a)||visibles!=null&&(!visibles.contains(n)||!visibles.contains(m)))continue;g.setColor(recorridas.contains(a)?ACTIVO:a.color);g.setStroke(new BasicStroke(recorridas.contains(a)?grosorActivo:1.55f));
            if(n==m){double h=n.h/2;Point2D p=n.borde(n.x-20,n.y-h),q=n.borde(n.x+20,n.y-h);
                g.draw(new CubicCurve2D.Double(p.getX(),p.getY(),n.x-53,n.y-h-47,n.x+53,n.y-h-47,q.getX(),q.getY()));
                flecha(g,n.x+53,n.y-h-47,q.getX(),q.getY());etiqueta(g,a.texto,n.x,n.y-h-39,true);
            }else if(a.via!=null){double vx=a.via.getX(),vy=a.via.getY();Point2D p=n.borde(vx,vy),q=m.borde(vx,vy);
                g.draw(new QuadCurve2D.Double(p.getX(),p.getY(),vx,vy,q.getX(),q.getY()));flecha(g,vx,vy,q.getX(),q.getY());
                etiqueta(g,a.texto,(p.getX()+2*vx+q.getX())/4,(p.getY()+2*vy+q.getY())/4,true);
            }else{Point2D p=n.borde(m.x,m.y),q=m.borde(n.x,n.y);g.draw(new Line2D.Double(p,q));flecha(g,p.getX(),p.getY(),q.getX(),q.getY());etiqueta(g,a.texto,(p.getX()+q.getX())/2,(p.getY()+q.getY())/2,true);}
        }
        for(Nodo n:nodos){if(visibles!=null&&!visibles.contains(n))continue;boolean activo=activos.contains(n);Color c=activo?ACTIVO:n.color;
            g.setColor(Color.WHITE);g.fill(n.forma(0));
            g.setColor(new Color(c.getRed(),c.getGreen(),c.getBlue(),activo?42:18));g.fill(n.forma(0));
            g.setColor(c);g.setStroke(new BasicStroke(activo?grosorActivo:1.85f));g.draw(n.forma(0));
            if(n.acepta)g.draw(n.forma(5));
            if(n.inicial){double a=n.x-n.w/2;g.draw(new Line2D.Double(a-36,n.y,a,n.y));flecha(g,a-36,n.y,a,n.y);}
            String[] ls=n.texto.split("\n",-1);g.setColor(EstiloKleia.TEXTO);for(int k=0;k<ls.length;k++)etiqueta(g,ls[k],n.x,n.y+4+(k-(ls.length-1)/2.0)*15,false);
        }
    }
    private static void flecha(Graphics2D g,double x,double y,double tx,double ty){double a=Math.atan2(ty-y,tx-x);Path2D p=new Path2D.Double();p.moveTo(tx,ty);p.lineTo(tx-10*Math.cos(a-.43),ty-10*Math.sin(a-.43));p.lineTo(tx-10*Math.cos(a+.43),ty-10*Math.sin(a+.43));p.closePath();g.fill(p);}
    private static void etiqueta(Graphics2D g,String s,double x,double y,boolean fondo){if(s.isEmpty())return;int w=g.getFontMetrics().stringWidth(s);Color c=g.getColor();if(fondo){RoundRectangle2D pill=new RoundRectangle2D.Double(x-w/2.0-5,y-12,w+10,16,7,7);g.setColor(Color.WHITE);g.fill(pill);g.setColor(EstiloKleia.BORDE);g.setStroke(new BasicStroke(1f));g.draw(pill);g.setColor(c.equals(ACTIVO)?ACTIVO:EstiloKleia.TEXTO);}g.drawString(s,(float)(x-w/2.0),(float)y);g.setColor(c);}

    /** Árbol ordenado: asigna a cada subárbol espacio para todas sus hojas y etiquetas. */
    static <T> Map<T,Nodo> arbol(DiagramaKleia d,T raiz,java.util.function.Function<T,List<T>> hijos,java.util.function.Function<T,String> texto){
        Map<T,Nodo> mapa=new IdentityHashMap<>();poner(d,raiz,hijos,texto,mapa,new double[]{0},0);d.cerrarDiseno();return mapa;
    }
    private static <T> Nodo poner(DiagramaKleia d,T t,java.util.function.Function<T,List<T>> hijos,java.util.function.Function<T,String> texto,Map<T,Nodo> mapa,double[] x,int nivel){
        String s=texto.apply(t);int w=68;for(String l:s.split("\n"))w=Math.max(w,d.getFontMetrics(d.getFont()).stringWidth(l)+22);
        double start=x[0];List<Nodo> ns=new ArrayList<>();for(T h:hijos.apply(t))ns.add(poner(d,h,hijos,texto,mapa,x,nivel+1));
        x[0]=Math.max(x[0],start+w+36);Nodo n=new Nodo((start+x[0])/2,55+nivel*100,w,Math.max(43,16*s.split("\n").length+12),s,false,false,false,nivel==0?EstiloKleia.AZUL:NORMAL);
        d.nodos.add(n);mapa.put(t,n);for(Nodo h:ns)d.aristas.add(new Arista(n,h,"",NORMAL,null));return n;
    }
}
