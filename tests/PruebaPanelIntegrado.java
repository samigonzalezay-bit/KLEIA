import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Integración de los botones con la misma instantánea del compilador y los reproductores. */
public class PruebaPanelIntegrado {
    static void exigir(boolean b,String m){if(!b)throw new AssertionError(m);}
    static void edt(Accion a)throws Exception{SwingUtilities.invokeAndWait(()->{try{a.ejecutar();}catch(Exception ex){throw new RuntimeException(ex);}});}
    interface Accion {void ejecutar()throws Exception;}
    static <T> T campo(VentanaKleia v,String n,Class<T> t)throws Exception{return t.cast(PruebaVistas.campo(v,n));}
    static JPanel pagina(JTabbedPane tabs,String n){tabs.setSelectedIndex(tabs.indexOfTab(n));return (JPanel)tabs.getSelectedComponent();}
    static JPanel pagina(VentanaKleia v,String n)throws Exception{v.seleccionar(n);return (JPanel)((Map<?,?>)campo(v,"paginas",Map.class)).get(n);}
    static void ejercicio(Container p,String nombre){var combo=buscar(p,JComboBox.class).stream().filter(x->"Selector de ejercicios".equals(x.getName())).findFirst().orElseThrow();for(int k=0;k<combo.getItemCount();k++)if(combo.getItemAt(k).toString().contains(nombre)){combo.setSelectedIndex(k);return;}throw new AssertionError("Falta ejercicio "+nombre);}
    static <T extends Component> java.util.List<T> buscar(Container p,Class<T> t){return PruebaCorrerUI.componentes(p).stream().filter(t::isInstance).map(t::cast).collect(java.util.stream.Collectors.toList());}
    static JButton boton(Container p,String nombre){return buscar(p,JButton.class).stream().filter(b->nombre.equals(b.getText())).findFirst().orElseThrow(()->new AssertionError("Falta botón "+nombre));}
    static boolean dice(Container p,String texto){return buscar(p,JTextArea.class).stream().anyMatch(c->c.getText().contains(texto))||buscar(p,JLabel.class).stream().anyMatch(c->c.getText()!=null&&c.getText().contains(texto));}
    static JTabbedPane pestanas(Container p,String tab){return buscar(p,JTabbedPane.class).stream().filter(t->t.indexOfTab(tab)>=0).findFirst().orElseThrow(()->new AssertionError("Falta pestaña "+tab));}
    static void captura(VentanaKleia v,String nombre)throws Exception{
        var destino=Path.of("build","evidencias-kleia");Files.createDirectories(destino);v.setSize(1280,820);disponer(v);
        var img=new BufferedImage(1280,820,BufferedImage.TYPE_INT_RGB);var g=img.createGraphics();v.printAll(g);g.dispose();ImageIO.write(img,"png",destino.resolve(nombre+".png").toFile());
    }
    static void disponer(Container p){p.doLayout();for(Component c:p.getComponents())if(c instanceof Container)disponer((Container)c);}
    public static void main(String[] args)throws Exception{
        String fuente=Analizador.leer("examples/redisenio/multiples.kleia");var informe=Analizador.analizar(fuente);
        exigir(informe.semantico.correcto,"programa de muestra: "+informe.semantico.errores);
        var casos=CasosModelo.preparar(informe,ModelosFormales.cargar(informe));
        exigir(casos.size()==5&&casos.get("UltimoUno").size()==2&&casos.get("UltimoUno").get(0).evaluacion.aceptada&&!casos.get("UltimoUno").get(1).evaluacion.aceptada,"AFD, casos aceptado y rechazado");
        exigir(casos.get("Ramas").get(0).evaluacion.pasos.get(1).activos.equals(Set.of("rama","fin")),"AFND ε y ramas simultáneas");
        exigir(casos.get("Balance").get(1).evaluacion.aceptada&&casos.get("Ambigua").get(0).evaluacion.alternativa!=null,"cadena vacía y evidencia de ambigüedad");
        var pasos=casos.get("Balance").get(0).evaluacion.pasosEarley;exigir(pasos.stream().anyMatch(p->p.operacion.startsWith("Predecir"))&&pasos.stream().anyMatch(p->p.operacion.startsWith("Escanear"))&&pasos.stream().anyMatch(p->p.operacion.startsWith("Completar")),"traza Earley real");
        var nums=informe.semantico.valoresNumericos;exigir(new HashSet<>(nums.values()).containsAll(java.util.List.of("6","11","2.5")),"resultados aritméticos de la semántica: "+nums.values());
        var a=Analizador.analizar(AsistenteModelos.generarAritmetica("entero x=5;\nx=x+(3*2);\nx"));exigir(a.semantico.correcto&&new HashSet<>(a.semantico.valoresNumericos.values()).contains("11"),"generación aritmética real");
        var vd=new VentanaKleia[1];edt(()->{EstiloKleia.configurar();vd[0]=new VentanaKleia();});var v=vd[0];var ed=campo(v,"codigo",EditorKleia.class);var nav=campo(v,"navegacion",JTabbedPane.class);
        edt(()->{var tablas=campo(v,"tablas",JTabbedPane.class);exigir(buscar(tablas,JTable.class).stream().anyMatch(t->t.getRowCount()==KleiaConstants.tokenImage.length)&&campo(v,"ultimoInforme",Object.class)==null,"tablas fijas sin análisis");ed.setText(fuente);boton(v,"Correr").doClick(0);});PruebaVistas.esperar(v);
        edt(()->{
             exigir(nav.getTabCount()==6,"seis secciones");var aut=pagina(v,"Ejercicios");ejercicio(aut,"UltimoUno");
             boton(aut,"Finalizar").doClick(0);exigir(dice(aut,"Cadena aceptada"),"simulación precalculada del AFD");ejercicio(aut,"Ramas");boton(aut,"Iniciar").doClick(0);exigir(dice(aut,"Clausura ε"),"selección AFND y clausura inicial");
             ejercicio(aut,"Patron");var tabs=pestanas(aut,"Construcción de Thompson");tabs.setSelectedIndex(tabs.indexOfTab("Construcción de Thompson"));var proceso=(JPanel)tabs.getSelectedComponent();var ds=buscar(proceso,DiagramaKleia.class);var automata=ds.get(ds.size()-1);
            boton(proceso,"Iniciar").doClick(0);exigir(automata.visibles.size()==2&&automata.aristasVisibles.size()==1,"primer fragmento de Thompson");
            boton(proceso,"Finalizar").doClick(0);exigir(automata.visibles.size()==automata.nodos.size()&&automata.aristasVisibles.size()==automata.aristas.size(),"construcción acumulada completa");
            captura(v,"thompson");boton(proceso,"Anterior").doClick(0);exigir(automata.aristasVisibles.size()<automata.aristas.size(),"retroceso determinista");
             ejercicio(aut,"Balance");ejercicio(aut,"Ambigua");var arbol=pestanas(aut,"Derivación");var visor=(JPanel)arbol.getSelectedComponent();var alternativas=buscar(visor,JComboBox.class).stream().filter(b->b.getItemCount()==3&&"Segundo árbol".equals(b.getItemAt(2))).findFirst().orElseThrow();alternativas.setSelectedIndex(2);
            var d=buscar(visor,DiagramaKleia.class).get(0);exigir(d.visibles.size()==1,"derivación comienza en la raíz");boton(visor,"Finalizar").doClick(0);exigir(d.visibles.size()==d.nodos.size(),"árbol progresivo");captura(v,"gramatica");exigir(d.getHeight()>80,"canvas de derivación utilizable");
            var ir=pagina(nav,"Código intermedio");pestanas(ir,"Grafo de flujo");pestanas(ir,"Cuádruplos");
             exigir(dice(pagina(v,"Ensamblador"),"No compatible")&&dice(v,"Herramientas 8086: no ejecutadas"),"incompatibilidad honesta sin borrar resultados: "+campo(v,"salida",JTextArea.class).getText());
            ed.setText("programa Otro { entero x = ; }");boton(v,"Correr").doClick(0);
        });PruebaVistas.esperar(v);
         edt(()->{exigir(dice(pagina(nav,"Código intermedio"),"bloqueada")&&pestanas(pagina(v,"Sintáctico"),"Árbol del programa")!=null,"error bloquea IR y conserva fases previas");exigir(!dice(v,"ASM: "),"sin artefactos obsoletos");});
        Path dir=Files.createTempDirectory("kleia-editor-");try{
            File primero=dir.resolve("original.kleia").toFile(),copia=dir.resolve("copia.kleia").toFile();
            var escribir=VentanaKleia.class.getDeclaredMethod("escribirPrograma",File.class);var cargar=VentanaKleia.class.getDeclaredMethod("cargarArchivo",File.class);escribir.setAccessible(true);cargar.setAccessible(true);
            edt(()->{boton(v,"Nuevo").doClick(0);ed.setText("programa EDITABLE { mostrar(\"á\"); }");escribir.invoke(v,primero);ed.setText("programa Copia { }\n");escribir.invoke(v,copia);cargar.invoke(v,primero);exigir(ed.getText().contains("á")&&Boolean.FALSE.equals(campo(v,"modificado",Object.class)),"guardar, abrir UTF-8 y limpiar marca");});
            exigir(Files.readString(copia.toPath()).contains("Copia")&&Files.readString(primero.toPath()).contains("EDITABLE"),"guardado en dos destinos sin sobrescribir el primero");Files.delete(primero.toPath());Files.delete(copia.toPath());
        }finally{Files.delete(dir);}
        System.out.println("OK: panel integrado, casos múltiples, Thompson, dos testigos Earley, valores semánticos, invalidación, diagnóstico 8086 y archivos UTF-8.");
    }
}
