public final class PruebaArbol {
    public static void main(String[] args) {
        Analizador.Informe i=Analizador.analizar("programa P {\n entero x = 1 + 2 * (3 - 4);\n si (verdadero) { entero x = leerEntero(\"x\"); }\n}");
        exigir(i.semantico.correcto,"programa válido");
        SintaxisSemantica.Nodo n=ExpresionesKleia.listar(i).get(0);
        exigir(n==i.arbol.hijos.get(0).hijos.get(0),"identidad AST");
        exigir(ExpresionesKleia.recorrido(n,0).equals("+ 1 * 2 - 3 4"),"preorden");
        exigir(ExpresionesKleia.recorrido(n,1).equals("1 + 2 * 3 - 4"),"inorden");
        exigir(ExpresionesKleia.recorrido(n,2).equals("1 2 3 4 - * +"),"postorden");
        exigir(ExpresionesKleia.notacion(n,1).equals("(1 + (2 * (3 - 4)))"),"infija inequívoca");
        exigir(i.tokens.get(n.inicio).image.equals("1")&&i.tokens.get(n.fin-1).image.equals(")"),"rango fuente");
        var xs=i.semantico.tablaId;
        exigir(xs.get(0).columna==9&&xs.get(0).valorInicial.equals("Conocido: -1"),"símbolo global");
        exigir(xs.get(1).nivel==1&&xs.get(1).valorInicial.equals("Depende de ejecución"),"sombra local");
        System.out.println("Árbol y símbolos: OK");
    }
    static void exigir(boolean condicion,String detalle){if(!condicion)throw new AssertionError(detalle);}
}
