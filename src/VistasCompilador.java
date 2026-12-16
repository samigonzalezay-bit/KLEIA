import java.awt.*;
import javax.swing.*;
import javax.swing.text.*;
import javax.swing.tree.DefaultMutableTreeNode;
import java.util.List;
import java.util.*;
import java.awt.geom.Point2D;

final class VistasCompilador {
    static JTextArea texto(String s){
        JTextArea a=new JTextArea(s);a.setEditable(false);a.setFont(new Font("Monospaced",Font.PLAIN,12));
        a.setMargin(new Insets(8,10,8,10));a.setCaretPosition(0);return a;
    }
    static JComponent expresiones(Analizador.Informe informe,int linea,int columna){
        return expresiones(informe,elegirExpresion(informe,linea,columna),null);
    }
    static JComponent expresion(Analizador.Informe informe,SintaxisSemantica.Nodo nodo){return expresiones(informe,0,nodo);}
    static String nombreExpresion(Analizador.Informe informe,SintaxisSemantica.Nodo n){
        Token a=informe.tokens.get(n.inicio);StringBuilder texto=new StringBuilder();
        for(int k=n.inicio;k<n.fin&&texto.length()<64;k++)texto.append(informe.tokens.get(k).image).append(' ');
        return a.beginLine+":"+a.beginColumn+" — "+(texto.length()>64?texto.substring(0,64)+"…":texto.toString());
    }
    static int elegirExpresion(Analizador.Informe informe,int linea,int columna){
        var xs=ExpresionesKleia.listar(informe);int elegido=0,tam=Integer.MAX_VALUE;
        for(int j=0;j<xs.size();j++){
            var n=xs.get(j);Token a=informe.tokens.get(n.inicio),b=informe.tokens.get(n.fin-1);
            if((linea>a.beginLine||linea==a.beginLine&&columna>=a.beginColumn)
                &&(linea<b.endLine||linea==b.endLine&&columna<=b.endColumn)&&n.fin-n.inicio<tam){elegido=j;tam=n.fin-n.inicio;}
        }return elegido;
    }
    private static JComponent expresiones(Analizador.Informe informe,int elegido,SintaxisSemantica.Nodo fijo){
        JPanel p=new JPanel(new BorderLayout(4,4));
        var xs=fijo==null?ExpresionesKleia.listar(informe):List.of(fijo);
        if(xs.isEmpty())return new JLabel("El programa no contiene expresiones.");
        JComboBox<String> selector=new JComboBox<>(),orden=new JComboBox<>(new String[]{"Preorden","Inorden","Postorden"});
        JPanel arbol=new JPanel(new BorderLayout());JTextArea notaciones=texto("");notaciones.setRows(7);
        for(var n:xs)selector.addItem(nombreExpresion(informe,n));
        orden.setSelectedIndex(2);orden.setToolTipText("Orden de visita del árbol; postorden muestra primero los operandos");
        Runnable actualizar=()->{
            var n=xs.get(selector.getSelectedIndex());arbol.removeAll();DiagramaKleia d=new DiagramaKleia();
            var mapa=DiagramaKleia.arbol(d,n,x->x.hijos,x->{String et=ExpresionesKleia.etiqueta(x);return (x==n?"Raíz · ":"")+(et.length()>70?et.substring(0,67)+"…":et)+"\n"+x.clase+" · "+informe.semantico.tiposExpresion.getOrDefault(x,"sin tipo de valor");});
            var recorrido=ExpresionesKleia.orden(n,orden.getSelectedIndex());JLabel visita=new JLabel("Pulsa Iniciar o Reproducir");
             ReproductorPasos rep=new ReproductorPasos(k->{var nodo=k<0?null:recorrido.get(k);var activo=mapa.get(nodo);d.activos=activo==null?Set.of():Set.of(activo);d.recorridas=activo==null?Set.of():d.aristas.stream().filter(a->a.b==activo).collect(java.util.stream.Collectors.toSet());visita.setText(nodo==null?"Pulsa Iniciar o Reproducir":"Visitado: "+ExpresionesKleia.etiqueta(nodo)+" · "+valorPaso(informe,nodo));if(activo!=null)d.enfocar(activo);d.repaint();});
             rep.cargar(recorrido.size());var controles=new JPanel(new BorderLayout());controles.add(DiagramaKleia.barra(rep));controles.add(visita,BorderLayout.SOUTH);arbol.add(controles,BorderLayout.SOUTH);arbol.add(d.panel("Cian: nodo visitado y conexión con su padre"));arbol.revalidate();arbol.repaint();
             String original=informe.tokens.subList(n.inicio,n.fin).stream().map(t->t.image).collect(java.util.stream.Collectors.joining(" "));
             notaciones.setText("Expresión (tokens originales): "+original+"\n\nPreorden:  "+ExpresionesKleia.recorrido(n,0)+"\nInorden:   "+ExpresionesKleia.recorrido(n,1)
                +"\nPostorden: "+ExpresionesKleia.recorrido(n,2)+"\n\nPrefija:   "+ExpresionesKleia.notacion(n,0)
                 +"\nInfija:    "+ExpresionesKleia.notacion(n,1)+"\nPostfija:  "+ExpresionesKleia.notacion(n,2)+"\n\nResultado estático: "+valorPaso(informe,n)+"\nPostorden muestra primero los operandos (el recorrido no ejecuta el programa ni sus efectos).");notaciones.setCaretPosition(0);
        };
        selector.setSelectedIndex(elegido);selector.addActionListener(e->actualizar.run());orden.addActionListener(e->actualizar.run());actualizar.run();
        JSplitPane division=VistasModelos.division(JSplitPane.VERTICAL_SPLIT,arbol,new JScrollPane(notaciones),.78);
        JPanel arriba=new JPanel(new BorderLayout(8,0));if(fijo==null)arriba.add(selector);else arriba.add(new JLabel("  Recorrido del árbol de la expresión"));arriba.add(orden,BorderLayout.EAST);p.add(arriba,BorderLayout.NORTH);p.add(division);return p;
    }
    private static String valorPaso(Analizador.Informe informe,SintaxisSemantica.Nodo n){
        var valores=informe.semantico.valoresNumericos;String v=valores.get(n);if(v==null)return "Sin valor numérico deducible aquí";
        if(n.clase.equals("binaria")){String a=valores.get(n.hijos.get(0)),b=valores.get(n.hijos.get(1));if(a!=null&&b!=null)return a+" "+n.nombre+" "+b+" = "+v;}
        return v;
    }
    static JComponent arbolPrograma(Analizador.Informe informe){
        DiagramaKleia d=new DiagramaKleia();DiagramaKleia.arbol(d,informe.arbol,n->{var ns=new ArrayList<>(n.parametros);ns.addAll(n.hijos);return ns;},n->{String id=n.nombre.isEmpty()?n.token.image:n.nombre;if(id.length()>48)id=id.substring(0,45)+"…";return n.clase+" · "+id+"\n"+n.token.beginLine+":"+n.token.beginColumn;});
        return d.panel("Árbol interno que comparten el comprobador semántico y el generador de código intermedio.");
    }
    static JComponent ambitos(Analizador.Informe informe,GeneradorCodigo.Resultado asm,String fuente){
        var sem=informe.semantico;var global=new DefaultMutableTreeNode("Ámbito global");Map<String,DefaultMutableTreeNode> ramas=new LinkedHashMap<>();ramas.put("global",global);
        sem.padresAmbito.forEach((a,p)->{var n=new DefaultMutableTreeNode("Ámbito "+a);ramas.get(p).add(n);ramas.put(a,n);});
        List<AnalizadorSemantico.Simbolo> simbolos=new ArrayList<>(sem.tablaId);simbolos.addAll(sem.tablaFuncUsuario);
        Map<AnalizadorSemantico.Simbolo,DefaultMutableTreeNode> defs=new IdentityHashMap<>();Map<DefaultMutableTreeNode,AnalizadorSemantico.Simbolo> inverso=new IdentityHashMap<>();
        for(var s:simbolos){var n=new DefaultMutableTreeNode(s.nombre+" : "+s.tipo+" · "+s.categoria+" @ "+s.linea+":"+s.columna);ramas.get(s.ambito).add(n);defs.put(s,n);inverso.put(n,s);}
        for(var r:sem.referencias){var n=defs.get(r.declaracion);if(n!=null)n.add(new DefaultMutableTreeNode(r));}
        JTree arbol=new JTree(global);for(int k=0;k<arbol.getRowCount();k++){var n=(DefaultMutableTreeNode)arbol.getPathForRow(k).getLastPathComponent();if(ramas.containsValue(n))arbol.expandRow(k);}
        JTextArea texto=texto(fuente);JLabel estado=new JLabel("Ámbito estático: cada uso aparece bajo la declaración a la que se enlazó.");
        estado.setToolTipText("KLEIA resuelve según dónde se escribió el uso. El ámbito dinámico, que aquí no se aplica, buscaría en los llamadores activos.");
        arbol.addTreeSelectionListener(e->{Object elegido=arbol.getLastSelectedPathComponent();if(!(elegido instanceof DefaultMutableTreeNode))return;var n=(DefaultMutableTreeNode)elegido;
            if(n.getUserObject() instanceof AnalizadorSemantico.Referencia){var r=(AnalizadorSemantico.Referencia)n.getUserObject();VistasCodigo.marcar(texto,r.token.beginLine,r.token.beginColumn,r.token.beginLine,r.token.endColumn);estado.setText(r+" → "+r.declaracion.nombre+" declarado en "+r.declaracion.linea+":"+r.declaracion.columna);}
            else if(inverso.containsKey(n)){var s=inverso.get(n);VistasCodigo.marcar(texto,s.linea,s.columna,s.linea,s.columna+s.nombre.length()-1);estado.setText(s.almacenamiento+" · "+s.valorInicial);}
        });
        JTabbedPane t=new JTabbedPane();EstiloKleia.pestanas(t);JPanel p=new JPanel(new BorderLayout());p.add(estado,BorderLayout.NORTH);p.add(VistasModelos.division(new JScrollPane(arbol),new JScrollPane(texto),.46));t.addTab("Ámbitos y usos",p);
        DiagramaKleia d=new DiagramaKleia();DiagramaKleia.arbol(d,global,n->Collections.list(n.children()).stream().map(x->(DefaultMutableTreeNode)x).filter(ramas::containsValue).collect(java.util.stream.Collectors.toList()),Object::toString);t.addTab("Árbol de ámbitos",d.panel("Cada conexión indica el ámbito léxico padre."));
        t.addTab("Direcciones y desplazamientos",asm!=null&&asm.correcto()?VistasCodigo.memoria(asm):new JScrollPane(texto("No se asignaron direcciones para este destino 8086.\n"+(asm==null?"":String.join("\n",asm.errores)))));
        var m=new javax.swing.table.DefaultTableModel(new String[]{"Símbolo","Tipo comprobado","Categoría","Ámbito","Línea","Columna","Valor inicial inferido"},0){public boolean isCellEditable(int f,int c){return false;}};
        simbolos.sort(Comparator.comparingInt((AnalizadorSemantico.Simbolo s)->s.linea).thenComparingInt(s->s.columna));for(var s:simbolos)m.addRow(new Object[]{s.nombre,s.tipo,s.categoria,s.ambito,s.linea,s.columna,s.valorInicial});
        t.addTab("Declaraciones",VistasModelos.recorrerTabla(new JTable(m),simbolos.size(),k->{var s=simbolos.get(k);return s.nombre+" : "+s.tipo+" · " +s.ambito+" · "+s.valorInicial;},"Consulta las declaraciones comprobadas en orden de fuente. Los tipos y valores son estáticos."));return t;
    }
    static JComponent optimizacion(Optimizador.Resultado r){
        JTabbedPane p=new JTabbedPane();EstiloKleia.pestanas(p);
        var comparacion=new JTabbedPane();EstiloKleia.pestanas(comparacion);comparacion.addTab("Código lado a lado",VistasModelos.division(VistasModelos.titular("TAC original",new JScrollPane(texto(r.original.tresDirecciones()))),VistasModelos.titular("TAC optimizado",new JScrollPane(texto(r.optimizado.tresDirecciones()))),.5));
        comparacion.addTab("Métricas y bitácora",new JScrollPane(texto(r.reporte())));p.addTab("Comparativa",comparacion);
        p.addTab("TAC original",new JScrollPane(texto(r.original.tresDirecciones())));
        p.addTab("TAC optimizado",new JScrollPane(texto(r.optimizado.tresDirecciones())));
        p.addTab("Líderes y bloques",new JScrollPane(texto(r.flujoOriginal.reporte())));
        p.addTab("Grafo original",grafo(r.flujoOriginal));
        p.addTab("Grafo optimizado",grafo(r.flujoOptimizado));
        p.addTab("Comparar grafos",VistasModelos.division(VistasModelos.titular("Original",grafo(r.flujoOriginal)),VistasModelos.titular("Optimizado",grafo(r.flujoOptimizado)),.5));
        p.addTab("Transformaciones",transformaciones(r));
        var m=new javax.swing.table.DefaultTableModel(new String[]{"IR original","Antes","Después","Motivo / técnica"},0){public boolean isCellEditable(int f,int c){return false;}};for(var paso:r.pasos)m.addRow(new Object[]{paso.indice,paso.antes,paso.despues,paso.motivo});
        p.addTab("Tabla de cambios",EstiloKleia.consulta(new JTable(m)));
        return p;
    }
    static JComponent grafo(FlujoControl f){
        DiagramaKleia d=new DiagramaKleia();Map<FlujoControl.Bloque,DiagramaKleia.Nodo> mapa=new LinkedHashMap<>();Map<DiagramaKleia.Nodo,FlujoControl.Bloque> inverso=new IdentityHashMap<>();Set<FlujoControl.Bloque> ciclos=new HashSet<>();for(var c:f.ciclos)ciclos.addAll(c.cuerpo);
        for(var b:f.bloques){var n=new DiagramaKleia.Nodo(0,b.numero*112,145,48,b+" · líder #"+b.inicio+"\n"+(!b.alcanzable?"Inalcanzable":ciclos.contains(b)?"Ciclo":b.entrada?"Entrada":b.salidas.isEmpty()?"Salida":"IR hasta #"+(b.fin-1)),false,b.entrada,false,!b.alcanzable?EstiloKleia.MUTED:ciclos.contains(b)?EstiloKleia.AMBAR:EstiloKleia.VIOLETA);mapa.put(b,n);inverso.put(n,b);d.nodos.add(n);}
        for(var b:f.bloques)for(var e:b.salidas){var a=mapa.get(b);var z=mapa.get(e.destino);double delta=z.y-a.y;Color c=e.clase.equals("falsa")?EstiloKleia.ROJO:e.clase.equals("verdadera")?EstiloKleia.VERDE:EstiloKleia.VIOLETA;
            d.aristas.add(new DiagramaKleia.Arista(a,z,e.clase,c,a==z?null:new Point2D.Double((delta<0||e.clase.equals("falsa")?-1:1)*(110+Math.abs(delta)*.34),(a.y+z.y)/2)));}
        d.cerrarDiseno();JTextArea detalle=texto("Selecciona un bloque para ver sus instrucciones.");detalle.setRows(7);String[] tac=new CodigoIntermedio.Resultado(f.ir).tresDirecciones().split("\n");
        java.util.function.Consumer<DiagramaKleia.Nodo> ver=n->{var b=inverso.get(n);d.activos=Set.of(n);d.repaint();detalle.setText(b+" · líder #"+b.inicio+" · "+b.salidas.size()+" salidas\n"+String.join("\n",Arrays.copyOfRange(tac,b.inicio+1,b.fin+1)));detalle.setCaretPosition(0);};d.alSeleccionar(ver);
        var rep=new ReproductorPasos(k->{if(k<0){d.activos=Set.of();detalle.setText("Selecciona un bloque o recorre los bloques en orden de IR (no de ejecución).");}else{var n=mapa.get(f.bloques.get(k));ver.accept(n);d.seguir(n);}d.repaint();});rep.cargar(f.bloques.size());
        JPanel p=new JPanel(new BorderLayout());p.add(DiagramaKleia.barra(rep),BorderLayout.NORTH);p.add(VistasModelos.division(JSplitPane.VERTICAL_SPLIT,d.panel("Verde: verdadera · Rojo: falsa · Ámbar: ciclo · Gris: inalcanzable"),new JScrollPane(detalle),.78));return p;
    }
    static JComponent memoriaRegistros(GeneradorCodigo.Resultado asm){
        if(!asm.correcto())return new JScrollPane(texto("No aplica la asignación física para este programa.\n"+String.join("\n",asm.errores)));
        JTabbedPane t=new JTabbedPane();EstiloKleia.pestanas(t);t.addTab("Mapa de segmentos",VistasCodigo.memoria(asm));
        var m=new javax.swing.table.DefaultTableModel(new String[]{"Símbolo","Clase","Bytes","Dirección relativa","Desplazamiento"},0){public boolean isCellEditable(int f,int c){return false;}};
        asm.ubicaciones.forEach((id,u)->m.addRow(new Object[]{id,u.clase,u.bytes,u.direccion,u.desplazamiento}));JTable tabla=new JTable(m);
        var entradas=new ArrayList<>(asm.ubicaciones.keySet());JTextArea paso=texto("Ubicaciones registradas por el backend.");paso.setRows(2);JPanel p=new JPanel(new BorderLayout());p.add(EstiloKleia.consulta(tabla));
        ReproductorPasos rep=new ReproductorPasos(k->{int j=k<0?-1:tabla.convertRowIndexToView(k);if(j<0)tabla.clearSelection();else{tabla.setRowSelectionInterval(j,j);tabla.scrollRectToVisible(tabla.getCellRect(j,0,true));}paso.setText(k<0?"Recorre las ubicaciones publicadas por el generador.":entradas.get(k)+" · "+asm.ubicaciones.get(entradas.get(k)).direccion+" · "+asm.ubicaciones.get(entradas.get(k)).bytes+" bytes");});rep.cargar(entradas.size());p.add(rep,BorderLayout.NORTH);p.add(new JScrollPane(paso),BorderLayout.SOUTH);t.addTab("Ubicaciones",p);
        t.addTab("Uso estático de registros",new JScrollPane(texto(asm.registros+"\n\nDOSBox no publica valores de registros durante la ejecución.")));return t;
    }
    private static JComponent transformaciones(Optimizador.Resultado r){
        JPanel p=new JPanel(new BorderLayout());JTextArea antes=texto(""),despues=texto(""),motivo=texto("");motivo.setRows(4);motivo.setLineWrap(true);motivo.setWrapStyleWord(true);
        ReproductorPasos rep=new ReproductorPasos(k->{if(k<0){antes.setText("");despues.setText("");motivo.setText(r.pasos.isEmpty()?"No se aplicaron transformaciones.":"Selecciona un paso de la bitácora del optimizador.");}else{var t=r.pasos.get(k);antes.setText(t.antes);despues.setText(t.despues);motivo.setText("IR original #"+t.indice+"\nJustificación: "+t.motivo);}});
        rep.cargar(r.pasos.size());p.add(rep,BorderLayout.NORTH);p.add(VistasModelos.division(VistasModelos.titular("Antes de la transformación",new JScrollPane(antes)),VistasModelos.titular("Después de la transformación",new JScrollPane(despues)),.5));p.add(new JScrollPane(motivo),BorderLayout.SOUTH);return p;
    }
    static JComponent ensamblador(GeneradorCodigo.Resultado r,Runnable copiar,Runnable guardar){
        JTabbedPane p=new JTabbedPane();EstiloKleia.pestanas(p);
        JTextPane asm=new JTextPane();asm.setEditable(false);asm.setFont(new Font("Monospaced",Font.PLAIN,12));
        StyledDocument doc=asm.getStyledDocument();SimpleAttributeSet comentario=new SimpleAttributeSet(), etiqueta=new SimpleAttributeSet(), instruccion=new SimpleAttributeSet();
        StyleConstants.setForeground(comentario,EstiloKleia.MUTED);StyleConstants.setForeground(etiqueta,EstiloKleia.VIOLETA);
        StyleConstants.setForeground(instruccion,EstiloKleia.AZUL);
        try{
            int numero=0;
            for(String s:(r.correcto()?r.asm:String.join("\n",r.errores)).split("\n")){
                doc.insertString(doc.getLength(),String.format(java.util.Locale.ROOT,"%5d  ",++numero),comentario);
                doc.insertString(doc.getLength(),s+"\n",s.strip().startsWith(";")?comentario:s.endsWith(":")?etiqueta:instruccion);
            }
        }catch(BadLocationException ex){throw new IllegalStateException(ex);}
        asm.setCaretPosition(0);JPanel panel=new JPanel(new BorderLayout());panel.add(new JScrollPane(asm));
        if(r.correcto()){
            JPanel acciones=new JPanel(new FlowLayout(FlowLayout.LEFT));
            acciones.add(EstiloKleia.boton("Copiar ASM","tabla",EstiloKleia.AZUL,false,copiar));
            acciones.add(EstiloKleia.boton("Guardar ASM","guardar",EstiloKleia.AZUL,false,guardar));panel.add(acciones,BorderLayout.NORTH);
        }
        p.addTab("ASM",panel);p.addTab("Memoria",new JScrollPane(texto(r.memoria)));p.addTab("Registros",new JScrollPane(texto(r.registros)));
        return p;
    }
}
