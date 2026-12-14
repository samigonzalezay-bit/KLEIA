import javax.swing.*;
import javax.swing.text.*;
import javax.swing.undo.UndoManager;
import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.util.*;

/** Editor Swing con colores, deshacer y numeracion de lineas. Sin dependencias externas. */
final class EditorKleia extends JTextPane {
    private static final long serialVersionUID = 1L;
    private static final Color TEXTO=new Color(220,230,242),RESERVADA=new Color(172,158,255),CADENA=new Color(119,221,178),NUMERO=new Color(245,195,126),COMENTARIO=new Color(126,147,174),FUNCION=new Color(116,195,241);
    private static final Set<String> PALABRAS=new HashSet<>(Arrays.asList("programa","funcion","retornar","constante","vacio","entero","real","logico","simbolo","cadena","arreglo","lista","conjunto","mapa","pila","cola","alfabeto","estado","er","afd","afnd","gramatica","resultado","si","sino","mientras","repetir","para","cada","en","segun","caso","defecto","romper","continuar","verdadero","falso","epsilon","estados","inicial","finales","transiciones","con","patron","terminales","no_terminales","inicio","producciones"));
    private final UndoManager historial=new UndoManager();
    EditorKleia(){
        setFont(new Font("Monospaced",Font.PLAIN,14));setBackground(new Color(24,34,52));setForeground(TEXTO);setCaretColor(new Color(165,160,255));setSelectionColor(new Color(62,70,115));setSelectedTextColor(Color.WHITE);setMargin(new Insets(14,14,18,18));
        getDocument().addUndoableEditListener(e->{if(e.getEdit() instanceof AbstractDocument.DefaultDocumentEvent && ((AbstractDocument.DefaultDocumentEvent)e.getEdit()).getType()==javax.swing.event.DocumentEvent.EventType.CHANGE)return;historial.addEdit(e.getEdit());});
        getInputMap().put(KeyStroke.getKeyStroke("control Z"),"deshacer");getActionMap().put("deshacer",new AbstractAction(){private static final long serialVersionUID=1L;public void actionPerformed(java.awt.event.ActionEvent e){if(historial.canUndo())historial.undo();}});
        getInputMap().put(KeyStroke.getKeyStroke("control Y"),"rehacer");getActionMap().put("rehacer",new AbstractAction(){private static final long serialVersionUID=1L;public void actionPerformed(java.awt.event.ActionEvent e){if(historial.canRedo())historial.redo();}});
        getInputMap().put(KeyStroke.getKeyStroke("TAB"),"sangria");getActionMap().put("sangria",new AbstractAction(){private static final long serialVersionUID=1L;public void actionPerformed(java.awt.event.ActionEvent e){replaceSelection("    ");}});
    }
    void reiniciarHistorial(){historial.discardAllEdits();}
    void colorear(){
        // Recorrido iterativo: tambien admite literales largos sin recursion de expresiones regulares.
        String texto=getText();StyledDocument doc=getStyledDocument();doc.setCharacterAttributes(0,doc.getLength(),atributos(TEXTO,false),true);
        int i=0;
        while(i<texto.length()){
            int inicio=i;char ch=texto.charAt(i);Color color=null;boolean bold=false;
            if(ch=='/'&&i+1<texto.length()&&texto.charAt(i+1)=='/'){
                i+=2;while(i<texto.length()&&texto.charAt(i)!='\n'&&texto.charAt(i)!='\r')i++;color=COMENTARIO;
            }else if(ch=='/'&&i+1<texto.length()&&texto.charAt(i+1)=='*'){
                int fin=texto.indexOf("*/",i+2);i=fin<0?texto.length():fin+2;color=COMENTARIO;
            }else if(ch=='"'||ch=='\''){
                i++;while(i<texto.length()){
                    char c=texto.charAt(i);if(c=='\n'||c=='\r')break;
                    i++;if(c=='\\'&&i<texto.length()&&texto.charAt(i)!='\n'&&texto.charAt(i)!='\r'){i++;continue;}
                    if(c==ch)break;
                }color=CADENA;
            }else if(ch>='0'&&ch<='9'){
                i++;while(i<texto.length()&&Character.isDigit(texto.charAt(i)))i++;
                if(i+1<texto.length()&&texto.charAt(i)=='.'&&Character.isDigit(texto.charAt(i+1))){i++;while(i<texto.length()&&Character.isDigit(texto.charAt(i)))i++;}color=NUMERO;
            }else if(letra(ch)){
                i++;while(i<texto.length()&&(letra(texto.charAt(i))||Character.isDigit(texto.charAt(i))||texto.charAt(i)=='_'))i++;
                String palabra=texto.substring(inicio,i);if(PALABRAS.contains(palabra)){color=RESERVADA;bold=true;}else{int proximo=i;while(proximo<texto.length()&&Character.isWhitespace(texto.charAt(proximo)))proximo++;if(proximo<texto.length()&&texto.charAt(proximo)=='(')color=FUNCION;}
            }else i++;
            if(color!=null)doc.setCharacterAttributes(inicio,i-inicio,atributos(color,bold),true);
        }
    }
    private boolean letra(char c){return c>='a'&&c<='z'||c>='A'&&c<='Z';}
    private SimpleAttributeSet atributos(Color c,boolean bold){SimpleAttributeSet a=new SimpleAttributeSet();StyleConstants.setForeground(a,c);StyleConstants.setBold(a,bold);StyleConstants.setFontFamily(a,getFont().getFamily());StyleConstants.setFontSize(a,getFont().getSize());return a;}
    @Override public boolean getScrollableTracksViewportWidth(){return getParent()==null||getUI().getPreferredSize(this).width<=getParent().getWidth();}

    static final class Numeros extends JComponent {
        private static final long serialVersionUID=1L;final EditorKleia editor;
        Numeros(EditorKleia e){editor=e;setFont(new Font("Monospaced",Font.PLAIN,12));setPreferredSize(new Dimension(48,1));}
        @Override public Dimension getPreferredSize(){int digitos=Math.max(3,String.valueOf(editor.getDocument().getDefaultRootElement().getElementCount()).length());return new Dimension(18+getFontMetrics(getFont()).charWidth('0')*digitos,editor.getPreferredSize().height);}
        @Override protected void paintComponent(Graphics g){
            g.setColor(new Color(21,30,46));g.fillRect(0,0,getWidth(),getHeight());g.setFont(getFont());
            Element root=editor.getDocument().getDefaultRootElement();Rectangle clip=g.getClipBounds();int activa=root.getElementIndex(editor.getCaretPosition());
            try{for(int i=0;i<root.getElementCount();i++){Rectangle2D r=editor.modelToView2D(root.getElement(i).getStartOffset());if(r==null)continue;if(r.getY()+r.getHeight()<clip.y)continue;if(r.getY()>clip.y+clip.height)break;g.setColor(i==activa?new Color(172,158,255):new Color(102,121,148));String n=String.valueOf(i+1);g.drawString(n,getWidth()-10-g.getFontMetrics().stringWidth(n),(int)(r.getY()+editor.getFontMetrics(editor.getFont()).getAscent()));}}
            catch(BadLocationException ex){/* Se repinta cuando el documento vuelve a estar dispuesto. */}
        }
    }
}
