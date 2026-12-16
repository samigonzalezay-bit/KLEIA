import java.awt.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.*;

final class VistasCodigo {
    private static final Highlighter.HighlightPainter COLOR=new DefaultHighlighter.DefaultHighlightPainter(EstiloKleia.SELECCION.brighter());
    private static int offset(JTextArea a,int l,int c)throws BadLocationException{
        int fila=Math.max(0,Math.min(a.getLineCount()-1,l-1));return Math.min(a.getLineEndOffset(fila),a.getLineStartOffset(fila)+Math.max(0,c-1));
    }
    static void marcar(JTextArea a,int l,int c,int lf,int cf){try{a.getHighlighter().removeAllHighlights();int ini=offset(a,l,c),fin=offset(a,lf,cf+1);a.setCaretPosition(ini);a.getHighlighter().addHighlight(ini,Math.max(ini,fin),COLOR);}catch(BadLocationException ignored){}}
    private static void marcar(JTextArea a,Analizador.Informe informe,CodigoIntermedio.Instruccion i){
        if(i.inicio>=0&&i.fin>i.inicio){Token ini=informe.tokens.get(i.inicio),fin=informe.tokens.get(i.fin-1);marcar(a,ini.beginLine,ini.beginColumn,fin.endLine,fin.endColumn);}
        else marcar(a,i.linea,i.columna,i.linea,i.columna);
    }
    /** Usa columna de emisión y rango del nodo, no coincidencias de texto. */
    static int[] instruccionesEn(Analizador.Informe informe,CodigoIntermedio.Resultado ir,int l,int c,int lf,int cf,boolean seleccion){
        long desde=l*1_000_000L+c,hasta=lf*1_000_000L+cf;var js=new ArrayList<Integer>();var exactos=new ArrayList<Integer>();int minimo=Integer.MAX_VALUE;
        for(int j=0;j<ir.instrucciones.size();j++){
            var i=ir.instrucciones.get(j);if(i.op.equals("PROGRAM")||i.op.equals("HALT"))continue;
            long pos=i.linea*1_000_000L+i.columna;
            if(seleccion){if(pos>=desde&&pos<=hasta)js.add(j);continue;}
            if(pos==desde)exactos.add(j);
            if(i.inicio>=0&&i.fin>i.inicio){Token a=informe.tokens.get(i.inicio),b=informe.tokens.get(i.fin-1);int tam=i.fin-i.inicio;
                if(a.beginLine*1_000_000L+a.beginColumn<=desde&&b.endLine*1_000_000L+b.endColumn>=desde&&tam<=minimo){if(tam<minimo)js.clear();minimo=tam;js.add(j);}}
        }
        if(!exactos.isEmpty()&&!seleccion)for(int j:exactos)if(!js.contains(j))js.add(j);
        return js.stream().sorted().mapToInt(Integer::intValue).toArray();
    }
    private static void enlazar(JTextArea fuente,Analizador.Informe informe,CodigoIntermedio.Resultado ir,java.util.function.Consumer<int[]> elegir,boolean[] ocupado){
        fuente.addCaretListener(e->{if(ocupado[0])return;try{
            int a=Math.min(e.getDot(),e.getMark()),b=Math.max(e.getDot(),e.getMark());boolean sel=b>a;if(sel)b--;
            int l=fuente.getLineOfOffset(a),lf=fuente.getLineOfOffset(b);
            elegir.accept(instruccionesEn(informe,ir,l+1,a-fuente.getLineStartOffset(l)+1,lf+1,b-fuente.getLineStartOffset(l)+1,sel));
        }catch(BadLocationException ignored){}});
    }
    private static JTable tabla(String[] columnas,java.util.List<String[]> filas){
        DefaultTableModel m=new DefaultTableModel(columnas,0){public boolean isCellEditable(int r,int c){return false;}};filas.forEach(m::addRow);
        JTable t=new JTable(m);EstiloKleia.tabla(t);t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);for(int c=0;c<columnas.length;c++)t.getColumnModel().getColumn(c).setPreferredWidth(c==0?65:c==columnas.length-1?92:145);return t;
    }
    static JComponent intermedio(String fuente,Analizador.Informe informe,CodigoIntermedio.Resultado ir,int formato){
        JTextArea origen=VistasCompilador.texto(fuente),detalle=VistasCompilador.texto("");detalle.setRows(4);
        String[] tac=ir.tresDirecciones().split("\n");var ft=new ArrayList<String[]>();var fc=new ArrayList<String[]>();var fp=new ArrayList<String[]>();
        for(int k=0;k<ir.instrucciones.size();k++){
            var i=ir.instrucciones.get(k);String[] partes=tac[k+1].split("\t",3);ft.add(new String[]{""+k,partes[1],i.linea+":"+i.columna});fc.add(new String[]{""+k,i.op,i.a,i.b,i.resultado,i.linea+":"+i.columna});fp.add(new String[]{"p"+k,"("+k+")"});
        }
        String[] c3={"#","Operador","Arg1","Arg2","Línea"};var tripletas=ir.filasTripletas();
        JTable t0=tabla(new String[]{"#","Instrucción TAC","Origen"},ft),t1=tabla(c3,tripletas),t2=tabla(new String[]{"#","Operador","Arg1","Arg2","Resultado","Origen"},fc),t3=tabla(c3,tripletas),punteros=tabla(new String[]{"Puntero","Tripleta"},fp);
        t0.getColumnModel().getColumn(1).setPreferredWidth(410);JTable[] tablas={t0,t1,t2,t3,punteros};
        JTabbedPane tabs=new JTabbedPane();EstiloKleia.pestanas(tabs);tabs.addTab("Tres direcciones",new JScrollPane(t0));tabs.addTab("Tripletas",new JScrollPane(t1));tabs.addTab("Cuádruplos",new JScrollPane(t2));tabs.addTab("Tripletas indirectas",VistasModelos.division(VistasModelos.titular("Punteros",new JScrollPane(punteros)),VistasModelos.titular("Tripletas",new JScrollPane(t3)),.28));tabs.setSelectedIndex(formato);
        boolean[] ocupado={false};Set<String> vistos=new HashSet<>();var eventos=new ArrayList<String>();
        for(var i:ir.instrucciones){String x=i.resultado;eventos.add(i.op.equals("LABEL")?"Se define la etiqueta "+x:i.op.equals("GOTO")||i.op.equals("IF_FALSE")?"Se emite un salto "+(i.op.equals("IF_FALSE")?"si "+i.a+" es falsa":"incondicional")+" a "+x:x.startsWith("$t")?(vistos.add(x)?"Primera escritura del temporal "+x:"Nueva escritura de "+x):"Se emite "+i.op);}
        BiConsumer<int[],Boolean> elegir=(indices,desdeIR)->{
            if(ocupado[0])return;ocupado[0]=true;try{for(JTable t:tablas){t.clearSelection();for(int j:indices)t.addRowSelectionInterval(j,j);if(indices.length>0)t.scrollRectToVisible(t.getCellRect(indices[0],0,true));}
                if(indices.length==0){detalle.setText("Selecciona fuente o una instrucción. El recorrido sigue el orden de emisión del compilador.");return;}
                int j=indices[0];var i=ir.instrucciones.get(j);if(desdeIR)marcar(origen,informe,i);detalle.setText((indices.length>1?indices.length+" instrucciones asociadas. Primera:\n":"")+"#"+j+" · "+eventos.get(j)+"\n"+tac[j+1]);
            }finally{ocupado[0]=false;}};
        for(JTable t:tablas)t.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&t.getSelectedRow()>=0)elegir.accept(t.getSelectedRows(),true);});
        enlazar(origen,informe,ir,is->elegir.accept(is,false),ocupado);
        ReproductorPasos rep=new ReproductorPasos(k->elegir.accept(k<0?new int[0]:new int[]{k},true));rep.cargar(ir.instrucciones.size());
        JPanel p=new JPanel(new BorderLayout());p.add(DiagramaKleia.barra(rep),BorderLayout.NORTH);p.add(VistasModelos.division(VistasModelos.titular("Fuente · selecciona una expresión o instrucción",new JScrollPane(origen)),tabs,.44));p.add(new JScrollPane(detalle),BorderLayout.SOUTH);return p;
    }

    static int[][] rangosAsm(String asm,int n){
        int[][] r=new int[n][2];for(int[] x:r)Arrays.fill(x,-1);String[] filas=asm.split("\n",-1);int ultimo=-1;
        for(int k=0;k<filas.length;k++){String s=filas[k];if(s.startsWith("; IR #")||s.equals("; FIN IR")){if(ultimo>=0)r[ultimo][1]=k;ultimo=-1;
            if(!s.equals("; FIN IR")){int j=Integer.parseInt(s.substring(6,s.indexOf(' ',6)));if(j<n){r[j][0]=k;ultimo=j;}}}}
        if(ultimo>=0)r[ultimo][1]=filas.length;return r;
    }
    static JComponent ensamblador(String fuente,Analizador.Informe inf,CodigoIntermedio.Resultado ir,GeneradorCodigo.Resultado asm,Document entrada,Toolchain8086.Resultado previo,Toolchain8086.Etapa etapa,Runnable copiar,Runnable guardar){
        JTextArea origen=VistasCompilador.texto(fuente),codigo=VistasCompilador.texto(asm.asm);
        JTable tac=tabla(new String[]{"#","TAC utilizado","Origen"},listaTac(ir));tac.getColumnModel().getColumn(1).setPreferredWidth(360);
        boolean[] ocupado={false};int[][] rangos=rangosAsm(asm.asm,ir.instrucciones.size());
        BiConsumer<int[],Boolean> elegir=(js,marcarFuente)->{if(ocupado[0])return;ocupado[0]=true;try{
            tac.clearSelection();codigo.getHighlighter().removeAllHighlights();for(int j:js)tac.addRowSelectionInterval(j,j);if(js.length==0)return;
            int k=js[0];tac.scrollRectToVisible(tac.getCellRect(k,0,true));if(marcarFuente)marcar(origen,inf,ir.instrucciones.get(k));
            boolean primero=true;for(int j:js){int[] a=rangos[j];if(a[0]<0||a[1]<=a[0])continue;int p=codigo.getLineStartOffset(a[0]),q=codigo.getLineEndOffset(a[1]-1);if(primero)codigo.setCaretPosition(p);primero=false;codigo.getHighlighter().addHighlight(p,q,COLOR);}
        }catch(BadLocationException ignored){}finally{ocupado[0]=false;}};
        tac.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&tac.getSelectedRow()>=0)elegir.accept(tac.getSelectedRows(),true);});
        enlazar(origen,inf,ir,is->elegir.accept(is,false),ocupado);
        codigo.addCaretListener(e->{if(ocupado[0])return;try{int fila=codigo.getLineOfOffset(e.getDot());for(int j=0;j<rangos.length;j++)if(rangos[j][0]>=0&&fila>=rangos[j][0]&&fila<rangos[j][1]){elegir.accept(new int[]{j},true);return;}elegir.accept(new int[0],false);}catch(BadLocationException ignored){}});
        JTabbedPane tabs=new JTabbedPane();EstiloKleia.pestanas(tabs);
        JComponent izquierda=VistasModelos.division(JSplitPane.VERTICAL_SPLIT,VistasModelos.titular("Fuente",new JScrollPane(origen)),VistasModelos.titular("TAC usado para generar",new JScrollPane(tac)),.47);
        JPanel plano=new JPanel(new BorderLayout());JPanel exp=new JPanel(new FlowLayout(FlowLayout.LEFT));exp.add(DiagramaKleia.boton("Copiar ASM",copiar));exp.add(DiagramaKleia.boton("Guardar ASM",guardar));exp.add(new JLabel("Recorrido de emisión · no son pasos de la CPU"));
        ReproductorPasos emision=new ReproductorPasos(k->elegir.accept(k<0?new int[0]:new int[]{k},true));emision.cargar(ir.instrucciones.size());JPanel arriba=new JPanel(new BorderLayout());arriba.add(exp,BorderLayout.NORTH);arriba.add(DiagramaKleia.barra(emision));plano.add(arriba,BorderLayout.NORTH);
        plano.add(VistasModelos.division(izquierda,VistasModelos.titular("ASM Intel 8086",new JScrollPane(codigo)),.45));tabs.addTab("Fuente ↔ TAC ↔ ASM",plano);
        tabs.addTab("Segmentos y memoria",memoria(asm));
        tabs.addTab("Registros",new JScrollPane(VistasCompilador.texto("USO ESTÁTICO DE REGISTROS DURANTE LA GENERACIÓN\n\n"+asm.registros+"\n\nVALORES DE EJECUCIÓN: no disponibles. DOSBox redirige E/S; la integración no expone registros, segmentos ni banderas por instrucción.")));
        tabs.addTab("Herramientas y consola",consola(asm,entrada,previo,etapa));if(previo!=null)tabs.setSelectedIndex(3);return tabs;
    }
    static JComponent ensamblador(String fuente,Analizador.Informe inf,CodigoIntermedio.Resultado ir,GeneradorCodigo.Resultado asm,String entrada,Toolchain8086.Resultado previo,Toolchain8086.Etapa etapa,Runnable copiar,Runnable guardar){
        return ensamblador(fuente,inf,ir,asm,new JTextArea(entrada).getDocument(),previo,etapa,copiar,guardar);
    }
    private static java.util.List<String[]> listaTac(CodigoIntermedio.Resultado ir){var r=new ArrayList<String[]>();String[] xs=ir.tresDirecciones().split("\n");for(int k=1;k<xs.length;k++)r.add(xs[k].split("\t",3));return r;}
    static JComponent memoria(GeneradorCodigo.Resultado asm){
        DiagramaKleia d=new DiagramaKleia();JTextArea detalles=VistasCompilador.texto(asm.memoria);String[] lineas=asm.asm.split("\n");
        String pila=Arrays.stream(lineas).filter(s->s.startsWith(".STACK ")).findFirst().orElse("");
        String[] nombres={".CODE · CS\nInstrucciones y rutinas DOS",".DATA · DS\nVariables, temporales y buffers",pila+" · SS\nMarcos relativos a BP"};
        for(int k=0;k<nombres.length;k++)d.nodos.add(new DiagramaKleia.Nodo(k*260,0,221,57,nombres[k],false,false,false,DiagramaKleia.NORMAL));
        d.cerrarDiseno();d.alSeleccionar(n->{d.activos=Set.of(n);d.repaint();int i=d.nodos.indexOf(n);
            detalles.setText(i==0?".CODE: consulta las instrucciones emitidas en Fuente ↔ TAC ↔ ASM.\nLa dirección de carga la asigna DOS.":i==1?asm.memoria.split("\nMarco de ",2)[0]:pila+" bytes (literal hexadecimal)\n"+(asm.memoria.contains("\nMarco de ")?"Marco de "+asm.memoria.split("\nMarco de ",2)[1]:"Sin marcos de funciones de usuario."));detalles.setCaretPosition(0);});
        return VistasModelos.division(JSplitPane.VERTICAL_SPLIT,d.panel("Mapa lógico, no a escala · selecciona un segmento para ver su contenido"),new JScrollPane(detalles),.45);
    }
    private static JComponent consola(GeneradorCodigo.Resultado asm,Document entrada,Toolchain8086.Resultado previo,Toolchain8086.Etapa inicial){
        JPanel p=new JPanel(new BorderLayout());JTextArea in=new JTextArea(entrada),out=VistasCompilador.texto(""),log=VistasCompilador.texto("");JLabel estado=new JLabel();
        JPanel acciones=new JPanel(new FlowLayout(FlowLayout.LEFT));Toolchain8086.Resultado[] r={previo},enlazado={previo!=null&&!previo.exe.isEmpty()?previo:null};Toolchain8086.Etapa[] etapa={inicial};SwingWorker<?,?>[] trabajo={null};
        JButton exportar=DiagramaKleia.boton("Exportar archivos",()->exportar(r[0],p));
        Runnable mostrar=()->{var x=r[0];estado.setText(x==null?"Entrada sin ejecutar":etapa[0]+" · "+(x.correcto?"correcto":"con errores")+(x.estadoDOSDisponible?" · Estado DOS: "+x.codigoSalida:""));log.setText(x==null?"":x.resumen());out.setText(x==null?"":x.salida);log.setCaretPosition(0);out.setCaretPosition(0);exportar.setEnabled(x!=null&&!x.asm.isEmpty());};
        var botones=new ArrayList<JButton>();for(var e:Toolchain8086.Etapa.values()){
            var b=DiagramaKleia.boton(e==Toolchain8086.Etapa.ENSAMBLAR?"Ensamblar":e==Toolchain8086.Etapa.ENLAZAR?"Enlazar":"Ejecutar",()->{
                r[0]=null;mostrar.run();estado.setText("Procesando: "+e);String datos=in.getText();in.setEnabled(false);botones.forEach(bt->bt.setEnabled(false));
                var tarea=new SwingWorker<Toolchain8086.Resultado,Void>(){
                    protected Toolchain8086.Resultado doInBackground(){return e==Toolchain8086.Etapa.EJECUTAR&&enlazado[0]!=null?Toolchain8086.repetir(enlazado[0],datos,20):Toolchain8086.procesar(asm.asm,asm.programa,datos,20,e);}
                    protected void done(){try{if(isCancelled())return;r[0]=get();if(!r[0].exe.isEmpty())enlazado[0]=r[0];etapa[0]=e;mostrar.run();}catch(Exception ex){estado.setText(VistasModelos.mensaje(ex));}finally{in.setEnabled(true);botones.forEach(bt->bt.setEnabled(true));trabajo[0]=null;}}
                };trabajo[0]=tarea;tarea.execute();});botones.add(b);acciones.add(b);
            if(e==Toolchain8086.Etapa.EJECUTAR)b.setToolTipText("Usa el EXE existente, si está disponible, con la entrada actual");
        }
        p.addHierarchyListener(e->{if((e.getChangeFlags()&java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED)!=0&&!p.isDisplayable()&&trabajo[0]!=null)trabajo[0].cancel(true);});
        // El documento compartido vive en la ventana; retirar el listener al sustituir la vista.
        var cambios=new javax.swing.event.DocumentListener(){private void limpiar(){r[0]=null;mostrar.run();}public void insertUpdate(javax.swing.event.DocumentEvent e){limpiar();}public void removeUpdate(javax.swing.event.DocumentEvent e){limpiar();}public void changedUpdate(javax.swing.event.DocumentEvent e){}};
        p.addHierarchyListener(e->{if((e.getChangeFlags()&java.awt.event.HierarchyEvent.DISPLAYABILITY_CHANGED)!=0){if(p.isDisplayable())entrada.addDocumentListener(cambios);else entrada.removeDocumentListener(cambios);}});
        acciones.add(exportar);acciones.add(estado);p.add(DiagramaKleia.barra(acciones),BorderLayout.NORTH);mostrar.run();
        p.add(VistasModelos.division(JSplitPane.VERTICAL_SPLIT,VistasModelos.division(VistasModelos.titular("Entrada DOS · una respuesta por línea",new JScrollPane(in)),VistasModelos.titular("Salida real del programa",new JScrollPane(out)),.5),VistasModelos.titular("Registro de ensamblado, enlazado y ejecución",new JScrollPane(log)),.56));return p;
    }
    private static void exportar(Toolchain8086.Resultado r,Component p){
        if(r==null)return;JFileChooser f=new JFileChooser();f.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);if(f.showSaveDialog(p)!=JFileChooser.APPROVE_OPTION)return;
        try{for(String s:java.util.List.of(r.asm,r.obj,r.exe)){if(s.isEmpty())continue;Path a=Path.of(s),b=f.getSelectedFile().toPath().resolve(a.getFileName());if(Files.exists(b)&&Files.isSameFile(a,b))continue;
                if(Files.exists(b)&&JOptionPane.showConfirmDialog(p,"¿Sobrescribir "+b.getFileName()+"?","Exportar",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)continue;
                Files.copy(a,b,StandardCopyOption.REPLACE_EXISTING);
            }}catch(java.io.IOException ex){JOptionPane.showMessageDialog(p,ex.getMessage(),"Error al exportar",JOptionPane.ERROR_MESSAGE);}
    }
}
