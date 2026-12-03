package compilador.mips;
import compilador.mips.InstruccionTac.Tipo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Traduce el TAC a un programa MIPS para QtSpim.
 * @Entrada: el TAC separado en código global y funciones (ProgramaTac).
 * @Salida: las líneas del archivo .asm: primero el .data y después el .text.
 * @Restricciones: main inicializa las globales y llama a principal; cada función tiene
 *                 prólogo, cuerpo y un único epílogo en <etiqueta>_ret.
 * @Objetivo: producir un .asm que QtSpim pueda cargar y ejecutar.
 */
public class GeneradorMIPS {
    private final List<String> codigo = new ArrayList<>();
    private SeccionDatos datos;
    private MarcoActivacion marco;

    /**
     * Prueba: genera el .asm de un TAC.
     * @Entrada: args[0] = ruta del _tac.txt; args[1] = ruta del .asm (si falta, se imprime).
     * @Salida: el programa MIPS.
     */
    public static void main(String[] args) throws IOException{
        ProgramaTac programa = ProgramaTac.separar(LectorTac.leerArchivo(Paths.get(args[0])));
        List<String> asm = new GeneradorMIPS().generar(programa);

        if (args.length > 1) {
            Files.write(Paths.get(args[1]), asm, StandardCharsets.UTF_8);
        } else {
            asm.forEach(System.out::println);
        }
    }

    /**
     * Genera el programa completo.
     * @Entrada: el TAC separado.
     * @Salida: .data seguido del .text.
     * @Restricciones: el .data se pide al final porque los literales aparecen al traducir.
     */
    public List<String> generar(ProgramaTac programa) {
        datos = new SeccionDatos(programa.getGlobal());
        
        codigo.add("");
        instruccion(".text");
        instruccion(".globl main");
        generarMain(programa.getGlobal(), programa.getPrincipal());
        for (FuncionTac f : programa.getFunciones()) {
            generarFuncion(f);
        }

        codigo.add("");
        etiqueta("end");
        instruccion("li $v0, 10"); // instrucción para terminar el programa ajklshdj
        instruccion("syscall");

        List<String> asm = new ArrayList<>(datos.generar());
        asm.addAll(codigo);
        return asm;
    }

    /**
     * main: inicializa las globales y llama a principal.
     * @Entrada: el código global y la función principal.
     * @Restricciones: main no vuelve a nadie (termina con el syscall 10), así que no guarda $ra ni $fp.
     */
    private void generarMain(List<InstruccionTac> global, FuncionTac principal) {
        marco = new MarcoActivacion(new ArrayList<>(), global);
        etiqueta("main");
        instruccion("move $fp, $sp");
        reservarMarco();

        for (InstruccionTac i : global) {
            traducir(i);
        }
        instruccion("jal " + principal.getEtiqueta());
        instruccion("j end");
    }

    /**
     * Una función: prólogo, cuerpo y epílogo.
     * @Entrada: la función del TAC.
     * @Restricciones: los parámetros 0..3 llegan en $a0..$a3 y se copian a su casilla en el prólogo.
     */
    private void generarFuncion(FuncionTac f) {
        marco = new MarcoActivacion(f.getParametros(), f.getCuerpo());
        codigo.add("");
        etiqueta(f.getEtiqueta());

        instruccion("addiu $sp, $sp, -8");
        instruccion("sw $ra, 4($sp)");
        instruccion("sw $fp, 0($sp)");
        instruccion("move $fp, $sp");
        reservarMarco();
        List<InstruccionTac> parametros = f.getParametros();

        for (int k = 0; k < parametros.size() && k < 4; k++) {
            String nombre = parametros.get(k).getNombre();
            instruccion("sw $a" + k + ", " + marco.getDesplazamiento(nombre) + "($fp)");
        }

        for (InstruccionTac i : f.getCuerpo()) {
            traducir(i);
        }

        etiqueta(f.getEtiquetaRetorno());
        instruccion("move $sp, $fp");
        instruccion("lw $fp, 0($sp)");
        instruccion("lw $ra, 4($sp)");
        instruccion("addiu $sp, $sp, 8");
        instruccion("jr $ra");
    }

    /**
     * Baja $sp lo que mide el marco actual.
     * @Restricciones: si el marco mide 0 no escribe nada.
     */
    private void reservarMarco() {
        if (marco.getTamano() > 0) {
            instruccion("addiu $sp, $sp, -" + marco.getTamano());
        }
    }

    /**
     * Traduce una instrucción del TAC.
     * @Entrada: la instrucción.
     * @Salida: por ahora solo el comentario con el TAC original.
     * @Restricciones: las declaraciones no generan código: ya están en el marco o en el .data.
     */
    private void traducir(InstruccionTac i) {
        if (i.getTipo() == Tipo.DECLARACION) {
            return;
        }
        instruccion("# " + i.getTexto());
    }

    private void instruccion(String texto) {
        codigo.add("        " + texto);
    }

    private void etiqueta(String nombre) {
        codigo.add(nombre + ":");
    }
}
