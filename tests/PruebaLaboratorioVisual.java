import java.awt.*;
import java.nio.file.*;
import java.util.*;
import javax.swing.*;

public final class PruebaLaboratorioVisual {
    private static void exigir(boolean b,String m){if(!b)throw new AssertionError(m);}
    private static String hojas(ModelosFormales.Derivacion d){if(!d.produccion)return ModelosFormales.literal(d.simbolo);StringBuilder b=new StringBuilder();for(var h:d.hijos)b.append(hojas(h));return b.toString();}
    private static DiagramaKleia diagrama(JComponent p){return PruebaCorrerUI.componentes(p).stream().filter(DiagramaKleia.class::isInstance).map(DiagramaKleia.class::cast).findFirst().orElseThrow();}
    private static JButton boton(JComponent p,String nombre){return PruebaCorrerUI.componentes(p).stream().filter(JButton.class::isInstance).map(JButton.class::cast).filter(b->b.getText().equals(nombre)).findFirst().orElseThrow();}
    private static void modelos()throws Exception{
        String fuente=Files.readString(Path.of("examples/modelos_visuales.kleia"));
        var prueba=OperacionesModelo.ejecutar(fuente,"EpsilonYRamas","Probar cadena","01",3);
        var pasos=prueba.evaluacion.pasos;exigir(prueba.evaluacion.aceptada&&pasos.size()==3,"traza real AFND");
        exigir(pasos.get(0).activos.equals(Set.of("inicio0","rama")),"clausura inicial");
        exigir(pasos.get(1).activos.equals(Set.of("rama","final1"))&&pasos.get(1).aristas.size()==3,"ramas simultáneas y ε");
        var otro=OperacionesModelo.ejecutar(fuente,"TerminaEnUno","Minimizar","",3);
        exigir(otro.transformado.estados.size()==2&&!otro.transformado.procedencia.values().stream().anyMatch(s->s.contains("sobrante")),"minimización de AFD elimina inalcanzable");
        var convers=OperacionesModelo.ejecutar(fuente,"BinariasConUnoAlFinal","Determinizar","",3);
        exigir(convers.modelo.arbolEr.hijos.size()==2&&convers.transformado.procedencia.size()==convers.transformado.estados.size(),"ER, Thompson y subconjuntos");
        for(String s:new String[]{"","0","1","01","10","11","001"})exigir(convers.original.evaluar(s).aceptada==convers.transformado.evaluar(s).aceptada,"conversión preserva el lenguaje: "+s);
        for(String[] par:new String[][]{{"Ambigua","000"},{"Balance","0011"},{"Balance",""}}){var r=OperacionesModelo.ejecutar(fuente,par[0],"Probar cadena",par[1],3);exigir(r.evaluacion.aceptada&&hojas(r.evaluacion.derivacion).equals(par[1]),"testigo Earley: "+par[0]);}
        var rechazo=OperacionesModelo.ejecutar(fuente,"Balance","Probar cadena","0101",3);exigir(!rechazo.evaluacion.aceptada&&rechazo.evaluacion.derivacion==null,"sin árbol para rechazo");
        var otroModelo=OperacionesModelo.ejecutar(fuente.replaceAll("\\brama\\b","nuevaRama"),"EpsilonYRamas","Validar modelo","",3);
        SwingUtilities.invokeAndWait(()->{
            var p=VistasModelos.mostrar(prueba);var d=diagrama(p);exigir(d.nodos.size()==3&&d.aristas.size()==5,"Java2D usa estados y aristas del modelo");
            boton(p,"Iniciar").doClick(0);exigir(d.activos.size()==2&&d.recorridas.size()==1,"animación inicial");
            boton(p,"Siguiente paso").doClick(0);exigir(d.recorridas.size()==3,"animación de transición");
            boton(p,"Anterior").doClick(0);exigir(d.recorridas.size()==1,"retroceso");
            boton(p,"Reiniciar").doClick(0);exigir(d.activos.isEmpty(),"reinicio");
            exigir(d.imagen().getHeight()>100,"render PNG Java2D");
            exigir(diagrama(VistasModelos.mostrar(otroModelo)).nodos.stream().anyMatch(n->n.texto.equals("nuevaRama")),"el diagrama toma el modelo editado");
        });
    }
    private static void unidades()throws Exception{
        var simple=Analizador.analizar("programa V { entero x=2+3*4; entero y=x-1; mostrar(y); }");var otro=Analizador.analizar("programa V { entero x=(2+3)*4; mostrar(x); }");
        SwingUtilities.invokeAndWait(()->{var a=diagrama(VistasCompilador.expresiones(simple,1,1));var b=diagrama(VistasCompilador.expresiones(otro,1,1));exigir(a.nodos.stream().anyMatch(n->n.texto.startsWith("Raíz · +")&&n.texto.contains("entero"))&&b.nodos.stream().anyMatch(n->n.texto.startsWith("Raíz · *")),"AST dibujado con tipo y agrupación nueva");});
        var irSimple=CodigoIntermedio.generar(simple);int linea=1, col="programa V { entero x=".length()+1;
        int[] is=VistasCodigo.instruccionesEn(simple,irSimple,linea,col,linea,col+4,true);
        exigir(is.length==4&&Arrays.stream(is).mapToObj(k->irSimple.instrucciones.get(k).op).collect(java.util.stream.Collectors.toList()).equals(java.util.List.of("COPY","COPY","*","+")),"selección exacta aun con dos instrucciones en la misma línea: columna "+col+", filas "+Arrays.toString(is)+"\n"+irSimple.tresDirecciones());
        String fuente=Files.readString(Path.of("examples/unidad4/integrador_8086.kleia"));var inf=Analizador.analizar(fuente);
        exigir(inf.semantico.correcto,"ejemplo integrador");
        exigir(inf.semantico.padresAmbito.values().stream().anyMatch(n->n.contains("ciclo"))&&inf.semantico.referencias.stream().anyMatch(r->r.modo.equals("Llamada")&&r.ambito.equals("factorial")&&r.declaracion.nombre.equals("factorial")),"ámbitos anidados y llamada recursiva enlazada");
        var ir=CodigoIntermedio.generar(inf);var opt=Optimizador.optimizar(ir,EnumSet.allOf(Optimizador.Tecnica.class));
        exigir(opt.flujoOriginal.ciclos.size()>=2&&!opt.pasos.isEmpty()&&opt.pasos.stream().allMatch(p->p.indice>=0&&!p.motivo.isEmpty()),"ciclos anidados y cambios explicables");
        var asm=GeneradorCodigo.conMirilla(GeneradorCodigo.generar(opt.optimizado,inf.arbol.nombre));exigir(asm.correcto(),"ASM optimizado");
        int[][] rangos=VistasCodigo.rangosAsm(asm.asm,opt.optimizado.instrucciones.size());
        exigir(Arrays.stream(rangos).allMatch(r->r[0]>=0&&r[1]>r[0]),"correspondencia TAC optimizado ↔ ASM");
        var salida=Toolchain8086.ejecutar(asm.asm,asm.programa,"5",15);exigir(salida.correcto&&salida.salida.contains("Factorial: 120"),"ejecución real con recursión: "+salida.resumen());
        SwingUtilities.invokeAndWait(()->{
            var ambitos=(JTabbedPane)VistasCompilador.ambitos(inf,asm,fuente);exigir(ambitos.indexOfTab("Ámbitos y usos")>=0&&ambitos.indexOfTab("Direcciones y desplazamientos")>=0&&ambitos.indexOfTab("Árbol de ámbitos")>=0,"vista de ámbitos, gráfico y mapa");
            var u2=VistasCodigo.intermedio(fuente,inf,ir,0);boton(u2,"Iniciar").doClick(0);exigir(PruebaCorrerUI.componentes(u2).stream().filter(JTable.class::isInstance).map(JTable.class::cast).anyMatch(t->t.getSelectedRow()==0),"IR reproduce emisión real");
            var u3=VistasCompilador.optimizacion(opt);exigir(diagrama(u3).nodos.size()==opt.flujoOriginal.bloques.size(),"CFG graficado desde bloques");
            var u4=(JTabbedPane)VistasCodigo.ensamblador(fuente,inf,opt.optimizado,asm,"5",salida,Toolchain8086.Etapa.EJECUTAR,()->{},()->{});exigir(u4.getSelectedIndex()==3,"consola de la ejecución real");
        });
    }
    public static void main(String[] args)throws Exception{modelos();unidades();System.out.println("OK: modelos, animaciones, AST, ámbitos, selección fuente–TAC, CFG, ASM y DOSBox.");}
}
