import java.awt.*;
import java.awt.geom.Point2D;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

final class VistasModelos {
    static JComponent ejercicios(List<ModelosFormales.Modelo> modelos,Map<String,String> limites,Map<String,List<CasosModelo>> casos,Analizador.Informe informe,int linea,int columna){
        Map<String,ModelosFormales.Modelo> disponibles=new LinkedHashMap<>();for(var m:modelos)disponibles.put(m.nombre,m);
        var opciones=new ArrayList<String>();var vistas=new ArrayList<java.util.function.Supplier<JComponent>>();
        for(var n:informe.arbol.hijos)if(n.clase.equals("modelo")){
            var m=disponibles.get(n.nombre);opciones.add(n.tipo.nombre.toUpperCase(Locale.ROOT)+" · "+n.nombre);
            vistas.add(()->m==null?new JScrollPane(VistasCompilador.texto(limites.getOrDefault(n.nombre,"Modelo no disponible."))):casos(m,casos.getOrDefault(n.nombre,List.of())));
        }
        int cantidadModelos=opciones.size();int preferida=cantidadModelos==0?VistasCompilador.elegirExpresion(informe,linea,columna):0;
        for(var n:ExpresionesKleia.listar(informe)){
            opciones.add("Expresión · "+VistasCompilador.nombreExpresion(informe,n));
            vistas.add(()->VistasCompilador.expresion(informe,n));
        }
        if(opciones.isEmpty())return new JLabel("  No hay modelos ni expresiones para simular.");
        JComboBox<String> selector=new JComboBox<>(opciones.toArray(new String[0]));selector.setName("Selector de ejercicios");
        JPanel p=new JPanel(new BorderLayout(4,4)),cab=new JPanel(new BorderLayout(8,0)),cuerpo=new JPanel(new BorderLayout());
        cab.setBorder(BorderFactory.createEmptyBorder(4,8,0,8));var etiqueta=new JLabel("Modelo o expresión");etiqueta.setLabelFor(selector);cab.add(etiqueta,BorderLayout.WEST);cab.add(selector);
        // Se conservan los recorridos de los modelos al alternar, sin cachear cada árbol de cada subexpresión.
        Map<Integer,JComponent> cache=new HashMap<>();
        Runnable elegir=()->{int k=selector.getSelectedIndex();cuerpo.removeAll();cuerpo.add(k<cantidadModelos?cache.computeIfAbsent(k,j->vistas.get(j).get()):vistas.get(k).get());cuerpo.revalidate();cuerpo.repaint();};
        selector.setSelectedIndex(preferida);selector.addActionListener(e->elegir.run());p.add(cab,BorderLayout.NORTH);p.add(cuerpo);elegir.run();return p;
    }
    static JComponent explorar(List<ModelosFormales.Modelo> modelos,Map<String,String> limites,Map<String,List<CasosModelo>> casos,Analizador.Informe informe,String... tipos){
        var porNombre=new LinkedHashMap<String,ModelosFormales.Modelo>();for(var m:modelos)porNombre.put(m.nombre,m);
        JComboBox<String> selector=new JComboBox<>();Set<String> clases=Set.of(tipos);
        for(var n:informe.arbol.hijos)if(n.clase.equals("modelo")&&clases.contains(n.tipo.nombre))selector.addItem(n.nombre);
        if(selector.getItemCount()==0)return new JLabel("  No aplica: no se declararon modelos de este tipo.");
        JPanel p=new JPanel(new BorderLayout()),cab=new JPanel(new FlowLayout(FlowLayout.LEFT)),cuerpo=new JPanel(new BorderLayout());cab.add(new JLabel("Modelo declarado"));cab.add(selector);
        Map<String,JComponent> cache=new HashMap<>();Runnable actualizar=()->{String nombre=(String)selector.getSelectedItem();cuerpo.removeAll();cuerpo.add(cache.computeIfAbsent(nombre,k->{var m=porNombre.get(k);return m==null?new JScrollPane(VistasCompilador.texto(limites.getOrDefault(k,"El modelo no está disponible para simulación."))):casos(m,casos.getOrDefault(k,List.of()));}));cuerpo.revalidate();cuerpo.repaint();};
        selector.addActionListener(e->actualizar.run());p.add(cab,BorderLayout.NORTH);p.add(cuerpo);actualizar.run();return p;
    }
    private static JComponent casos(ModelosFormales.Modelo m,List<CasosModelo> disponibles){
        if(disponibles.size()<2)return visor(m,disponibles.isEmpty()?new CasosModelo("",null,null):disponibles.get(0));
        JPanel p=new JPanel(new BorderLayout()),cuerpo=new JPanel(new BorderLayout());JComboBox<CasosModelo> casos=new JComboBox<>(disponibles.toArray(new CasosModelo[0]));
        Runnable actualizar=()->{cuerpo.removeAll();cuerpo.add(visor(m,(CasosModelo)casos.getSelectedItem()));cuerpo.revalidate();cuerpo.repaint();};casos.addActionListener(e->actualizar.run());JPanel cab=new JPanel(new FlowLayout(FlowLayout.LEFT));cab.add(new JLabel("Caso literal del programa"));cab.add(casos);p.add(cab,BorderLayout.NORTH);p.add(cuerpo);actualizar.run();return p;
    }
    private static JComponent visor(ModelosFormales.Modelo m,CasosModelo caso){
        if(m.automata==null){
            JPanel p=new JPanel(new BorderLayout()),cab=new JPanel(new FlowLayout(FlowLayout.LEFT)),cuerpo=new JPanel(new BorderLayout());JTextField cadena=new JTextField(caso.cadena,14);
            JButton prueba=DiagramaKleia.boton("Evaluar cadena",()->{});SwingWorker<?,?>[] tarea={null};
            java.util.function.Consumer<ModelosFormales.Evaluacion> mostrar=ev->{cuerpo.removeAll();cuerpo.add(gramatica(new OperacionesModelo.Resultado("","",null,m,null,null,ev,cadena.getText(),"")));cuerpo.revalidate();cuerpo.repaint();};mostrar.accept(caso.evaluacion);
            if(caso.detalle!=null)cuerpo.add(new JLabel(caso.detalle),BorderLayout.SOUTH);
            prueba.addActionListener(e->{String c=cadena.getText();cadena.setEnabled(false);prueba.setEnabled(false);SwingWorker<ModelosFormales.Evaluacion,Void> w=new SwingWorker<>(){
                protected ModelosFormales.Evaluacion doInBackground(){return m.evaluarVisual(c);}
                protected void done(){try{if(!isCancelled())mostrar.accept(get());}catch(Exception ex){mostrar.accept(null);cuerpo.add(new JLabel("Sin resultado: "+mensaje(ex)),BorderLayout.SOUTH);cuerpo.revalidate();cuerpo.repaint();}finally{cadena.setEnabled(true);prueba.setEnabled(true);tarea[0]=null;}}
            };tarea[0]=w;w.execute();});
            cadena.addActionListener(e->prueba.doClick());alEditar(cadena,()->mostrar.accept(null));cab.add(new JLabel("Cadena (vacía = ε)"));cab.add(cadena);cab.add(prueba);p.add(cab,BorderLayout.NORTH);p.add(cuerpo);
            p.addHierarchyListener(e->{if((e.getChangeFlags()&java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED)!=0&&!p.isDisplayable()&&tarea[0]!=null)tarea[0].cancel(true);});return p;
        }
        return mostrar(new OperacionesModelo.Resultado("",caso.detalle==null?"":caso.detalle,null,m,m.automata,null,caso.evaluacion,caso.cadena,"Validar modelo"));
    }
    static JComponent mostrar(OperacionesModelo.Resultado r){
        if(r.modelo.automata==null)return gramatica(r);
        JComponent original=automata(r.original,r.evaluacion,r.cadena,r.operacion.equals("Validar modelo")?r.salida:"",r.transformado!=null);
        if(r.transformado!=null)original=division(titular("Original · "+tipo(r.original),original),titular("Resultado · "+tipo(r.transformado),automata(r.transformado,null,r.cadena,"",true)),.5);
        if(r.modelo.tipo.equals("er")){
            JPanel p=new JPanel(new BorderLayout());p.add(new JLabel("ER  "+r.modelo.nombre+" = "+String.join(" ",ModelosFormales.imagenes(r.modelo.datos.patron))+" · Construcción de Thompson"),BorderLayout.NORTH);
            DiagramaKleia er=new DiagramaKleia();DiagramaKleia.arbol(er,r.modelo.arbolEr,n->n.hijos,n->n.simbolo);
            var expresion=er.panel("El árbol muestra los operadores que el compilador de Thompson aplicó al patrón.");
            if(r.transformado==null)original=division(titular("Árbol de la expresión regular",expresion),titular("AFND de Thompson",original),.41);
            else {JTabbedPane g=new JTabbedPane();EstiloKleia.pestanas(g);g.addTab("Comparación de autómatas",original);g.addTab("Árbol de la ER",expresion);original=g;}
            if(r.original!=r.modelo.automata){JTabbedPane t=new JTabbedPane();EstiloKleia.pestanas(t);t.addTab("Comparación",original);t.addTab("AFND de Thompson",automata(r.modelo.automata,null,r.cadena));p.add(t);}
             else p.add(original);
             JTabbedPane proceso=new JTabbedPane();EstiloKleia.pestanas(proceso);proceso.addTab("Árbol y autómatas",p);proceso.addTab("Construcción de Thompson",thompson(r.modelo));return proceso;
        }
        if(r.original!=r.modelo.automata){JTabbedPane t=new JTabbedPane();EstiloKleia.pestanas(t);t.addTab("Comparación",original);t.addTab("AFND declarado",automata(r.modelo.automata,null,r.cadena));return t;}
        return original;
    }
    private static JComponent thompson(ModelosFormales.Modelo m){
        var arbol=new DiagramaKleia();var mapa=DiagramaKleia.arbol(arbol,m.arbolEr,n->n.hijos,n->n.simbolo);var d=new DiagramaKleia();
        Map<String,DiagramaKleia.Nodo> nodos=new LinkedHashMap<>();Map<ModelosFormales.Transito,DiagramaKleia.Arista> aristas=new HashMap<>();
        int j=0;for(String q:m.automata.estados){var n=new DiagramaKleia.Nodo((j%5)*133,(j/5)*120,57,57,q,true,q.equals(m.automata.inicial),m.automata.finales.contains(q),DiagramaKleia.NORMAL);j++;d.nodos.add(n);nodos.put(q,n);}
        for(var paso:m.thompson)for(var t:paso.aristas){var a=nodos.get(t.origen);var b=nodos.get(t.destino);var e=new DiagramaKleia.Arista(a,b,etiqueta(t.simbolo),DiagramaKleia.NORMAL,a==b?null:new Point2D.Double((a.x+b.x)/2+(a.y==b.y?0:36),(a.y+b.y)/2+(a.x<b.x?-45:45)));d.aristas.add(e);aristas.put(t,e);}
        d.cerrarDiseno();JTextArea detalle=VistasCompilador.texto("");detalle.setRows(3);detalle.setLineWrap(true);detalle.setWrapStyleWord(true);
        ReproductorPasos rep=new ReproductorPasos(k->{var ns=new LinkedHashSet<DiagramaKleia.Nodo>();var es=new LinkedHashSet<DiagramaKleia.Arista>();for(int i=0;i<=k;i++){var p=m.thompson.get(i);p.estados.forEach(s->ns.add(nodos.get(s)));p.aristas.forEach(t->es.add(aristas.get(t)));}
            d.visibles=ns;d.aristasVisibles=es;d.recorridas=new LinkedHashSet<>();d.activos=Set.of();arbol.activos=Set.of();
            if(k<0)detalle.setText("Reproduce los fragmentos emitidos por Thompson en su orden real de construcción.");else{var p=m.thompson.get(k);arbol.activos=Set.of(mapa.get(p.operador));arbol.seguir(mapa.get(p.operador));d.activos=Set.of(nodos.get(p.inicio),nodos.get(p.fin));p.aristas.forEach(t->d.recorridas.add(aristas.get(t)));d.seguir(nodos.get(p.inicio));detalle.setText(p.operador.simbolo+" · fragmento "+p.inicio+" → "+p.fin+"\nEstados nuevos: "+p.estados+" · Transiciones nuevas: "+p.aristas.stream().map(t->t.origen+" —"+etiqueta(t.simbolo)+"→ "+t.destino).collect(java.util.stream.Collectors.joining(", ")));}detalle.setCaretPosition(0);d.repaint();arbol.repaint();});rep.cargar(m.thompson.size());
        JPanel p=new JPanel(new BorderLayout());p.add(DiagramaKleia.barra(rep),BorderLayout.NORTH);p.add(division(arbol.panel("Cian: operador aplicado"),d.panel("Cian: frontera del fragmento y enlaces agregados en este paso"),.42));p.add(EstiloKleia.detalle(detalle,2),BorderLayout.SOUTH);return p;
    }
    private static String tipo(ModelosFormales.Automata a){return a.determinista?"AFD":"AFND";}
    static JSplitPane division(Component a,Component b,double peso){return division(JSplitPane.HORIZONTAL_SPLIT,a,b,peso);}
    static JSplitPane division(int sentido,Component a,Component b,double peso){a.setMinimumSize(new Dimension(0,0));b.setMinimumSize(new Dimension(0,0));return EstiloKleia.division(sentido,a,b,peso);}
    static JComponent titular(String titulo,JComponent c){JPanel p=new JPanel(new BorderLayout());p.setBorder(BorderFactory.createTitledBorder(titulo));p.add(c);return p;}
    static JComponent automata(ModelosFormales.Automata a,ModelosFormales.Evaluacion previa,String entrada){return automata(a,previa,entrada,"");}
    private static JComponent automata(ModelosFormales.Automata a,ModelosFormales.Evaluacion previa,String entrada,String aviso){return automata(a,previa,entrada,aviso,false);}
    private static JComponent automata(ModelosFormales.Automata a,ModelosFormales.Evaluacion previa,String entrada,String aviso,boolean compacto){
        DiagramaKleia d=new DiagramaKleia();Map<String,DiagramaKleia.Nodo> ns=new LinkedHashMap<>();
        int ancho=58;for(String q:a.estados)ancho=Math.max(ancho,d.getFontMetrics(d.getFont()).stringWidth(q)+24);
        int j=0;for(String q:a.estados){var n=new DiagramaKleia.Nodo(0,j++*(ancho+71),ancho,ancho,q,true,q.equals(a.inicial),a.finales.contains(q),DiagramaKleia.NORMAL);ns.put(q,n);d.nodos.add(n);}
        Map<ModelosFormales.Transito,DiagramaKleia.Arista> es=new HashMap<>();Map<String,Map<String,List<String>>> pares=new LinkedHashMap<>();
        var tabla=new DefaultTableModel(new String[]{"Origen","Símbolo","Destino"},0){public boolean isCellEditable(int r,int c){return false;}};
        a.transiciones.forEach((o,ss)->ss.forEach((s,ds)->ds.forEach(dest->{tabla.addRow(new Object[]{o,etiqueta(s),dest});pares.computeIfAbsent(o,k->new LinkedHashMap<>()).computeIfAbsent(dest,k->new ArrayList<>()).add(s);})));
        int[] carril={0};final int size=ancho;
        pares.forEach((o,ds)->ds.forEach((dest,ss)->{
            var n=ns.get(o);var m=ns.get(dest);String et=String.join(", ",ss.stream().map(VistasModelos::etiqueta).toArray(String[]::new));
            double distancia=Math.abs(n.y-m.y);int banda=carril[0]++%7;
            Point2D via=n==m?null:new Point2D.Double((n.y<m.y?1:-1)*(size+65+banda*54+distancia*.21),(n.y+m.y)/2);
            var e=new DiagramaKleia.Arista(n,m,et,DiagramaKleia.NORMAL,via);d.aristas.add(e);
            for(String s:ss)es.put(new ModelosFormales.Transito(o,s,dest),e);
        }));d.cerrarDiseno();
        JTable t=new JTable(tabla);t.setAutoCreateRowSorter(true);t.getSelectionModel().addListSelectionListener(ev->{if(ev.getValueIsAdjusting()||t.getSelectedRow()<0)return;int fila=t.convertRowIndexToModel(t.getSelectedRow());d.enfocar(ns.get(tabla.getValueAt(fila,0)));});
        d.alSeleccionar(n->{d.activos=Set.of(n);d.repaint();});
        JTextArea paso=VistasCompilador.texto("");paso.setLineWrap(true);paso.setWrapStyleWord(true);paso.setRows(3);
        JTextArea sigma=VistasCompilador.texto("Σ = "+a.alfabeto.stream().map(VistasModelos::etiqueta).collect(java.util.stream.Collectors.joining(", ","{", "}"))+"\nEstados: "+a.estados+" · Inicial: "+a.inicial+" · Finales: "+a.finales);sigma.setLineWrap(true);sigma.setRows(3);
        ModelosFormales.Evaluacion[] resultado={previa};JTextArea historial=VistasCompilador.texto(previa==null?"Sin recorrido preparado.":previa.toString());
        ReproductorPasos rep=new ReproductorPasos(k->{
            if(k<0||resultado[0]==null){d.activos=Set.of();d.recorridas=Set.of();paso.setText(resultado[0]==null?(aviso.isEmpty()?"Prepara una cadena para ver su recorrido.":aviso):"Recorrido listo ("+(resultado[0].aceptada?"aceptada":"rechazada")+"). Pulsa Iniciar o Reproducir.");}
            else {var p=resultado[0].pasos.get(k);Set<DiagramaKleia.Nodo> activos=new LinkedHashSet<>();for(String q:p.activos)activos.add(ns.get(q));d.activos=activos;
                Set<DiagramaKleia.Arista> aristas=new HashSet<>();for(var e:p.aristas)aristas.add(es.get(e));d.recorridas=aristas;
                paso.setText(p.detalle+" · Antes: "+(k==0?"inicio":resultado[0].pasos.get(k-1).activos)+"\n"+(a.determinista?"Activo: "+p.activos:"Clausura ε("+p.semillas+") = "+p.activos)+(k==resultado[0].pasos.size()-1?"\nCadena "+(resultado[0].aceptada?"aceptada":"rechazada"):""));if(!activos.isEmpty())d.enfocar(activos.iterator().next());}
            paso.setForeground(k>=0&&resultado[0]!=null&&k==resultado[0].pasos.size()-1?(resultado[0].aceptada?EstiloKleia.VERDE:EstiloKleia.ROJO):EstiloKleia.TEXTO);paso.setCaretPosition(0);d.repaint();
        });rep.cargar(previa==null?0:previa.pasos.size());
        JTextField cadena=new JTextField(entrada,13);JPanel controles=new JPanel(new FlowLayout(FlowLayout.LEFT));controles.add(new JLabel("Cadena (vacía = ε)"));controles.add(cadena);
        JButton evaluar=DiagramaKleia.boton("Preparar recorrido",()->{});controles.add(evaluar);
        SwingWorker<?,?>[] tarea={null};
        evaluar.addActionListener(e->{
            resultado[0]=null;rep.cargar(0);paso.setText("Evaluando…");String valor=cadena.getText();evaluar.setEnabled(false);cadena.setEnabled(false);
            SwingWorker<ModelosFormales.Evaluacion,Void> w=new SwingWorker<>(){
                protected ModelosFormales.Evaluacion doInBackground(){return a.evaluar(valor,true);}
                 protected void done(){try{if(isCancelled())return;resultado[0]=get();historial.setText(resultado[0].toString());historial.setCaretPosition(0);rep.cargar(resultado[0].pasos.size());rep.ir(0);}catch(Exception ex){paso.setText(mensaje(ex));historial.setText("Resultado no disponible: "+mensaje(ex));}finally{evaluar.setEnabled(true);cadena.setEnabled(true);tarea[0]=null;}}
            };tarea[0]=w;w.execute();
        });
        cadena.addActionListener(e->evaluar.doClick());
        alEditar(cadena,()->{resultado[0]=null;rep.cargar(0);historial.setText("Entrada modificada. Prepara el recorrido para actualizar.");});
        JPanel p=new JPanel(new BorderLayout()), animacion=new JPanel(new BorderLayout()),datos=new JPanel(new BorderLayout());
        p.addHierarchyListener(e->{if((e.getChangeFlags()&java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED)!=0&&!p.isDisplayable()&&tarea[0]!=null)tarea[0].cancel(true);});
        datos.add(new JScrollPane(sigma),BorderLayout.NORTH);datos.add(EstiloKleia.consulta(t));
        paso.setMargin(new Insets(3,10,3,10));
        // Una sola fila compacta para controles y reproductor: deja altura real al lienzo del diagrama.
        JPanel filaControles=new JPanel(new BorderLayout());filaControles.add(controles,BorderLayout.WEST);filaControles.add(rep,BorderLayout.CENTER);
        animacion.add(DiagramaKleia.barra(filaControles),BorderLayout.NORTH);
        if(!compacto)animacion.add(EstiloKleia.detalle(paso,2),BorderLayout.SOUTH);
        JTabbedPane vistas=new JTabbedPane();EstiloKleia.pestanas(vistas);vistas.addTab("Tabla y alfabeto",datos);vistas.addTab("Historial",new JScrollPane(historial));
        if(!a.procedencia.isEmpty()){
            DefaultTableModel grupos=new DefaultTableModel(new String[]{"Estado resultante","Estados de origen"},0){public boolean isCellEditable(int f,int c){return false;}};
            a.procedencia.forEach((q,qs)->grupos.addRow(new Object[]{q,qs.isEmpty()?"∅":qs}));vistas.addTab("Procedencia",new JScrollPane(new JTable(grupos)));
        }
        if(!a.subconjuntos.isEmpty())vistas.addTab("Construcción por subconjuntos",subconjuntos(a));
        if(!a.particiones.isEmpty())vistas.addTab("Refinamiento de particiones",particiones(a));
        var grafico=d.panel("Flecha de entrada: inicial · Doble círculo: aceptación · Cian: recorrido · ε: sin consumo",compacto);
        var centro=new JPanel(new BorderLayout());centro.add(grafico);JPanel secundario=new JPanel(new BorderLayout());secundario.add(vistas);secundario.setPreferredSize(new Dimension(390,0));
        JButton alternar=new JButton("Mostrar historial y tablas");alternar.addActionListener(e->{boolean mostrar=secundario.getParent()==null;if(mostrar)centro.add(secundario,BorderLayout.EAST);else centro.remove(secundario);alternar.setText(mostrar?"Ocultar historial y tablas":"Mostrar historial y tablas");centro.revalidate();centro.repaint();});controles.add(alternar);
        p.add(centro);p.add(animacion,BorderLayout.SOUTH);return p;
    }
    private static JComponent subconjuntos(ModelosFormales.Automata a){
        var m=new DefaultTableModel(new String[]{"Origen","Subconjunto","Símbolo","Destinos directos","Clausura ε","Destino","Registro"},0){public boolean isCellEditable(int f,int c){return false;}};
        for(var p:a.subconjuntos)m.addRow(new Object[]{p.origen.isEmpty()?"Inicio":p.origen,p.grupo,etiqueta(p.simbolo),p.directos,p.cierre,p.destino,p.nuevo?"Nuevo":"Existente"});
        return recorrerTabla(new JTable(m),a.subconjuntos.size(),k->{var p=a.subconjuntos.get(k);return (p.origen.isEmpty()?"Clausura inicial":"Mover con "+etiqueta(p.simbolo)+" desde "+p.grupo)+" → "+p.directos+" → clausura "+p.cierre+"; "+p.destino+(p.nuevo?" se agrega.":" ya estaba registrado.");},"Transiciones registradas por la determinización (hasta 4096 pasos). El modelo resultante conserva todas sus transiciones.");
    }
    private static JComponent particiones(ModelosFormales.Automata a){
        var m=new DefaultTableModel(new String[]{"Ronda","Partición de estados alcanzables"},0){public boolean isCellEditable(int f,int c){return false;}};
        for(int k=0;k<a.particiones.size();k++)m.addRow(new Object[]{k,a.particiones.get(k)});
        JTable t=new JTable(m);t.getColumnModel().getColumn(1).setPreferredWidth(500);
        return recorrerTabla(t,a.particiones.size(),k->k==0?"Separar alcanzables aceptantes y no aceptantes.":a.particiones.get(k).size()==a.particiones.get(k-1).size()?"No quedan grupos por separar: partición estable.":"Separar estados del mismo grupo si algún símbolo conduce a grupos distintos.","Particiones registradas por la minimización (hasta 128 rondas).");
    }
    static JComponent recorrerTabla(JTable t,int n,java.util.function.IntFunction<String> detalle,String introduccion){
        JPanel p=new JPanel(new BorderLayout());JTextArea mensaje=VistasCompilador.texto(introduccion);mensaje.setRows(2);mensaje.setLineWrap(true);mensaje.setWrapStyleWord(true);p.add(EstiloKleia.consulta(t));
        var rep=new ReproductorPasos(k->{int j=k<0?-1:t.convertRowIndexToView(k);if(j<0)t.clearSelection();else{t.setRowSelectionInterval(j,j);t.scrollRectToVisible(t.getCellRect(j,0,true));}mensaje.setText(k<0?introduccion:detalle.apply(k));mensaje.setCaretPosition(0);});rep.cargar(n);p.add(DiagramaKleia.barra(rep),BorderLayout.NORTH);p.add(new JScrollPane(mensaje),BorderLayout.SOUTH);return p;
    }
    static void alEditar(javax.swing.text.JTextComponent c,Runnable accion){c.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){public void insertUpdate(javax.swing.event.DocumentEvent e){accion.run();}public void removeUpdate(javax.swing.event.DocumentEvent e){accion.run();}public void changedUpdate(javax.swing.event.DocumentEvent e){}});}
    static String mensaje(Exception ex){Throwable t=ex.getCause()==null?ex:ex.getCause();return t.getMessage()==null?t.toString():t.getMessage();}
    private static String etiqueta(String s){return s.isEmpty()?"ε":Analizador.visible(s);}

    private static JComponent gramatica(OperacionesModelo.Resultado r){
        var m=r.modelo.datos;JPanel p=new JPanel(new BorderLayout());
        DefaultTableModel producciones=new DefaultTableModel(new String[]{"No terminal","Producción"},0){public boolean isCellEditable(int f,int c){return false;}};
        for(var prod:m.producciones)for(var alt:prod.alternativas)producciones.addRow(new Object[]{prod.izquierda.image,alt.isEmpty()?"ε":String.join(" ",ModelosFormales.imagenes(alt))});
        JPanel reglas=new JPanel(new BorderLayout());reglas.add(EstiloKleia.consulta(new JTable(producciones)));JTextArea resumen=VistasCompilador.texto(r.modelo.descripcion());resumen.setRows(5);reglas.add(new JScrollPane(resumen),BorderLayout.SOUTH);
        JPanel arbol=new JPanel(new BorderLayout());if(r.evaluacion!=null){
            if(r.evaluacion.derivacion==null)arbol.add(new JScrollPane(VistasCompilador.texto(r.evaluacion.toString())));
            else{
                JComboBox<String> opciones=new JComboBox<>(r.evaluacion.alternativa==null?new String[]{"Por la izquierda","Por la derecha"}:new String[]{"Por la izquierda","Por la derecha","Segundo árbol"});
                opciones.setToolTipText(r.evaluacion.alternativa==null?"Se encontró un testigo; la unicidad no está demostrada.":"Se encontraron dos árboles distintos para esta cadena.");
                Runnable elegir=()->{arbol.removeAll();int k=opciones.getSelectedIndex();arbol.add(derivacion(k==2?r.evaluacion.alternativa:r.evaluacion.derivacion,r.cadena,k==1,opciones));arbol.revalidate();arbol.repaint();};
                opciones.addActionListener(e->elegir.run());elegir.run();
            }
        }else arbol.add(new JLabel("Evalúa una cadena para obtener una derivación desde Earley."));
        JTabbedPane detalles=new JTabbedPane();EstiloKleia.pestanas(detalles);detalles.addTab("Derivación",arbol);detalles.addTab("Producciones y símbolos",reglas);
        if(r.evaluacion!=null&&!r.evaluacion.pasosEarley.isEmpty()){
            var historial=r.evaluacion.pasosEarley;var tabla=new DefaultTableModel(new String[]{"Operación","Columna Earley","Origen","Ítem registrado"},0){public boolean isCellEditable(int f,int c){return false;}};
            for(var paso:historial)tabla.addRow(new Object[]{paso.operacion,paso.posicion,paso.origen,paso.item});
            detalles.addTab("Reconocimiento Earley",recorrerTabla(new JTable(tabla),historial.size(),k->{var paso=historial.get(k);return paso.operacion+" · Añade "+paso.item+" al conjunto de la posición "+paso.posicion+" (origen "+paso.origen+").";},(r.evaluacion.aceptada?"Cadena aceptada. ":"Cadena rechazada. ")+"Se muestran hasta las primeras 768 inserciones de ítems."));
        }
        p.add(detalles);return p;
    }
    private static final class Rama {
        final String simbolo;final boolean produccion;final List<Rama> hijos=new ArrayList<>();
        Rama(ModelosFormales.Derivacion d,int[] cuenta,int nivel){
            if(++cuenta[0]>1500||nivel>180)throw new IllegalArgumentException("La derivación supera el límite de visualización (1500 nodos / 180 niveles).");
            simbolo=d.simbolo;produccion=d.produccion;
            if(produccion&&d.hijos.isEmpty())hijos.add(new Rama(new ModelosFormales.Derivacion("ε",false,List.of()),cuenta,nivel+1));
            else for(var h:d.hijos)hijos.add(new Rama(h,cuenta,nivel+1));
        }
    }
    private static JComponent derivacion(ModelosFormales.Derivacion prueba,String cadena,boolean derecha,JComboBox<String> opciones){
        Rama raiz;try{raiz=new Rama(prueba,new int[]{0},0);}catch(IllegalArgumentException ex){JPanel p=new JPanel(new BorderLayout());p.add(opciones,BorderLayout.NORTH);p.add(new JScrollPane(VistasCompilador.texto("Cadena aceptada. "+ex.getMessage())));return p;}
        DiagramaKleia d=new DiagramaKleia();var mapa=DiagramaKleia.arbol(d,raiz,n->n.hijos,n->n.simbolo);JTextArea detalle=VistasCompilador.texto("");detalle.setLineWrap(true);detalle.setWrapStyleWord(true);detalle.setRows(3);
        List<Rama> frontera=new ArrayList<>(List.of(raiz));List<Rama> expansiones=new ArrayList<>();List<String> formas=new ArrayList<>(List.of(raiz.simbolo));
        while(true){int k=derecha?frontera.size()-1:0;while(k>=0&&k<frontera.size()&&!frontera.get(k).produccion)k+=derecha?-1:1;if(k<0||k>=frontera.size())break;
            Rama n=frontera.get(k);expansiones.add(n);frontera.remove(k);frontera.addAll(k,n.hijos);formas.add(frontera.stream().filter(h->!h.simbolo.equals("ε")).map(h->h.simbolo).collect(java.util.stream.Collectors.joining(" ")));}
        ReproductorPasos rep=new ReproductorPasos(k->{
            String inicio="Cadena aceptada: "+etiqueta(cadena)+" · Testigo obtenido con Earley.";Set<DiagramaKleia.Nodo> visibles=new LinkedHashSet<>(Set.of(mapa.get(raiz)));for(int i=0;i<=k;i++)for(var h:expansiones.get(i).hijos)visibles.add(mapa.get(h));d.visibles=visibles;
            if(k<0){detalle.setText(inicio);d.activos=Set.of();d.recorridas=Set.of();}
            else {Rama n=expansiones.get(k);detalle.setText(inicio+"\n"+n.simbolo+" → "+n.hijos.stream().map(h->h.simbolo).collect(java.util.stream.Collectors.joining(" "))+"\n"+formas.get(k)+" ⇒ "+(formas.get(k+1).isEmpty()?"ε":formas.get(k+1)));var activo=mapa.get(n);d.activos=Set.of(activo);d.recorridas=d.aristas.stream().filter(a->a.a==activo).collect(java.util.stream.Collectors.toSet());d.seguir(activo);}
            detalle.setCaretPosition(0);d.repaint();
        });rep.cargar(expansiones.size());
        rep.add(opciones,0);JPanel p=new JPanel(new BorderLayout());p.add(DiagramaKleia.barra(rep),BorderLayout.NORTH);p.add(d.panel("Cian: producción aplicada · Se expande el no terminal más a la "+(derecha?"derecha":"izquierda")));p.add(EstiloKleia.detalle(detalle,2),BorderLayout.SOUTH);return p;
    }
}
