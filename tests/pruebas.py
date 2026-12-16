"""Regresiones del reconocedor. Ejecutar desde la carpeta del proyecto."""
from pathlib import Path
import subprocess
import tempfile
import os

ROOT = Path(__file__).resolve().parents[1]
CASOS = [
    ('programa vacio', 'programa P {}', True, None),
    ('tipos y precedencia', 'programa P { entero n=-3+2*4; logico b=!falso || n>=2 && n!=7; }', True, None),
    ('funcion y llamada', 'programa P { funcion f(entero n)->entero { retornar n; } entero x=f(2); }', True, None),
    ('pila como llamada', 'programa P { pila(); cola(); pila<estado> p=pila(); }', True, None),
    ('constante', 'programa P { constante entero N=1; }', True, None),
    ('colecciones vacias', 'programa P { lista<entero> a=[]; conjunto<entero> b={}; mapa<cadena,entero> m={}; }', True, None),
    ('mapa anidado', 'programa P { mapa<estado,mapa<simbolo,estado>> m; }', True, None),
    ('accesos', 'programa P { datos[0][1]=4; datos.agregar(2); }', True, None),
    ('llamada anidada', 'programa P { mostrar(longitud(leer("Entrada:"))); }', True, None),
    ('escapes', r'''programa P { simbolo x='\n'; cadena s="\t\n\"\'\\"; }''', True, None),
    ('unicode', 'programa P { simbolo x=\'🚀\'; cadena s="ñá🚀"; }', True, None),
    ('comentarios', 'programa P { /* una\n linea */ entero n=0; // EOF de linea\n }', True, None),
    ('comparacion explicita', 'programa P { logico c=(a < b) == verdadero; }', True, None),
    ('dos comparaciones', 'programa P { logico c=a < b && b < c; }', True, None),
    ('sino obligatorio bloque', 'programa P { si(verdadero){} sino{} }', True, None),
    ('completo con BOM', '\ufeffprograma P {}', True, None),
    ('falta punto y coma', 'programa P { entero n=2 }', False, 'SINTACTICO RECHAZADO'),
    ('falta llave', 'programa P {', False, 'SINTACTICO RECHAZADO'),
    ('resto despues de programa', 'programa P {} programa Q {}', False, 'SINTACTICO RECHAZADO'),
    ('nombre reservado', 'programa si {}', False, 'SINTACTICO RECHAZADO'),
    ('constante sin valor', 'programa P { constante entero N; }', False, 'SINTACTICO RECHAZADO'),
    ('comparacion encadenada', 'programa P { logico x=a<b<c; }', False, 'SINTACTICO RECHAZADO'),
    ('igualdad encadenada', 'programa P { logico x=a==b==c; }', False, 'SINTACTICO RECHAZADO'),
    ('expresion suelta', 'programa P { 2+3; }', False, 'SINTACTICO RECHAZADO'),
    ('variable vacio', 'programa P { vacio x; }', False, 'SINTACTICO RECHAZADO'),
    ('metodo sin llamada', 'programa P { lista.agregar; }', False, 'SINTACTICO RECHAZADO'),
    ('mapa y conjunto mezclados', 'programa P { mapa<entero,entero> m={1:2,3}; }', False, 'SINTACTICO RECHAZADO'),
    ('simbolo largo', "programa P { simbolo x='ab'; }", False, 'LEXICO RECHAZADO'),
    ('simbolo vacio', "programa P { simbolo x=''; }", False, 'LEXICO RECHAZADO'),
    ('literal sin cierre', 'programa P { cadena x="hola; }', False, 'LEXICO RECHAZADO'),
    ('comentario sin cierre', 'programa P { /* sin cierre', False, 'LEXICO RECHAZADO'),
    ('escape inexistente', r'programa P { cadena x="\q"; }', False, 'LEXICO RECHAZADO'),
    ('identificador numerico', 'programa P { entero 2dato=0; }', False, 'LEXICO RECHAZADO'),
    ('identificador con tilde', 'programa P { entero año=0; }', False, 'LEXICO RECHAZADO'),
    ('notacion cientifica', 'programa P { real x=1e3; }', False, 'LEXICO RECHAZADO'),
    ('cadena limite', 'programa P { cadena x="'+'a'*65535+'"; }', True, None),
    ('cadena excedida', 'programa P { cadena x="'+'a'*65536+'"; }', False, 'LEXICO RECHAZADO'),
    ('AFD epsilon prohibido', "programa P { afd A { alfabeto:B; estados:{q}; inicial:q; finales:{q}; transiciones{q con epsilon -> q;} } }", False, 'SINTACTICO RECHAZADO'),
    ('AFND epsilon permitido', "programa P { afnd A { alfabeto:B; estados:{q}; inicial:q; finales:{}; transiciones{q con epsilon -> {};} } }", True, None),
    ('ER precedencia', "programa P { er R { alfabeto:A; patron:('a'|'b')* 'a' | epsilon | vacio; } }", True, None),
    ('ER vacio sin token', 'programa P { er R { alfabeto:A; patron:; } }', False, 'SINTACTICO RECHAZADO'),
    ('produccion epsilon mixto', "programa P { gramatica G { terminales:{'a'}; no_terminales:{S}; inicio:S; producciones{S->epsilon 'a';} } }", False, 'SINTACTICO RECHAZADO'),
    ('limite de fase semantica', 'programa P { entero x="texto"; mostrar(noDeclarada); }', True, None),
]

def ejecutar(path):
    return subprocess.run(['java','-Dfile.encoding=UTF-8','-Dstdout.encoding=UTF-8','-Dstderr.encoding=UTF-8','-jar',os.environ.get('KLEIA_JAR',str(ROOT/'KLEIA.jar')),'--solo-sintaxis',str(path)],capture_output=True,text=True,encoding='utf-8',errors='replace')

def main():
    fallos = 0
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp)/'caso.kleia'
        for nombre,codigo,acepta,diagnostico in CASOS:
            path.write_text(codigo,encoding='utf-8')
            r = ejecutar(path)
            ok = (r.returncode==0)==acepta and (not diagnostico or diagnostico in r.stdout)
            print(('OK' if ok else 'FALLO')+' | '+nombre)
            if not ok: fallos+=1; print(r.stdout,r.stderr)
    for nombre in ('integrador.kleia','todas_las_construcciones.kleia'):
        r=ejecutar(ROOT/'examples'/nombre)
        ok=r.returncode==0
        print(('OK' if ok else 'FALLO')+' | '+nombre)
        if not ok: fallos+=1; print(r.stdout,r.stderr)
    total=len(CASOS)+2
    print(f'RESULTADO: {total-fallos}/{total} correctos')
    return 1 if fallos else 0

if __name__=='__main__': raise SystemExit(main())
