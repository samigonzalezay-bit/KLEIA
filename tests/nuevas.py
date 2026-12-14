"""Regresiones 1.4: fuentes, acciones Swing headless y CLI del JAR entregado."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def ejecutar(args):
    return subprocess.run(args, cwd=ROOT, capture_output=True, text=True,
                          encoding="utf-8", errors="replace", timeout=120)


def main():
    mensajes = []
    with tempfile.TemporaryDirectory(prefix="kleia_pruebas_") as carpeta:
        fuentes = [str(p) for p in (ROOT / "src").glob("*.java")]
        r = ejecutar(["javac", "-encoding", "UTF-8", "--release", "11", "-d", carpeta,
                      *fuentes, str(ROOT / "tests/NuevasPruebas.java")])
        if r.returncode:
            raise AssertionError(r.stderr)
        r = ejecutar(["java", "-Djava.awt.headless=true", "-Dfile.encoding=UTF-8",
                      "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
                      "-cp", carpeta, "NuevasPruebas"])
        if r.returncode:
            raise AssertionError(r.stdout + r.stderr)
        mensajes.append(r.stdout.strip())
        archivo = Path(carpeta) / "modelo.kleia"
        archivo.write_text("""programa P {
constante alfabeto A={'0','1'};
er M {alfabeto:A; patron:('0'|'1')* '1';}
}""", encoding="utf-8")
        base = ["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
                "-Dstderr.encoding=UTF-8", "-jar", str(ROOT / "KLEIA.jar")]
        casos = [
            (["--tac", "--tripletas", "--cuadruplos", "--indirectas"], 0, "TRIPLETAS INDIRECTAS"),
            (["--modelo=M", "--cadena=101", "--tac"], 0, "CADENA ACEPTADA"),
            (["--modelo=M", "--cadena=10"], 0, "CADENA RECHAZADA"),
            (["--modelo=M", "--operacion=minimizar"], 0, "AFD"),
            (["--modelo=M", "--operacion=afd"], 0, "AFD"),
            (["--modelo=M", "--operacion=afnd"], 0, "AFND"),
            (["--modelo=M", "--operacion=generar", "--longitud=3"], 0, "101"),
            (["--modelo=NoExiste"], 1, "no encontrado"),
            (["--modelo=M", "--operacion=generar", "--longitud=13"], 1, "0 a 12"),
            (["--opcion-inexistente"], 2, "desconocida"),
        ]
        for flags, estado, texto in casos:
            r = ejecutar([*base, *flags, str(archivo)])
            assert r.returncode == estado and texto in r.stdout + r.stderr, (flags, r.stdout, r.stderr)
            mensajes.append("OK CLI | " + " ".join(flags))
        archivo.write_text('programa P {entero n="mal";}', encoding="utf-8")
        for flag in ("--tac", "--tripletas", "--cuadruplos", "--indirectas"):
            r = ejecutar([*base, "--solo-sintaxis", flag, str(archivo)])
            assert r.returncode == 1 and "bloqueada" in r.stderr, r.stdout + r.stderr
            mensajes.append("OK bloqueo con --solo-sintaxis | " + flag)
    texto = "\n".join(mensajes) + "\n"
    (ROOT / "tests/resultado_nuevas.txt").write_text(texto, encoding="utf-8")
    print(texto)


if __name__ == "__main__":
    main()
