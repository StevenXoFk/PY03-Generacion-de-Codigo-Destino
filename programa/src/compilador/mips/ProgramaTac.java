package compilador.mips;
import compilador.mips.InstruccionTac.Tipo;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * El TAC separado en código global y funciones.
 * @Entrada: la lista de instrucciones que produce LectorTac.
 * @Salida: las instrucciones globales (en su orden) y la lista de funciones.
 * @Restricciones: el código global puede estar antes, entre o después de las funciones (hueco H5);
 *                 en MIPS todo se ejecuta al inicio de main, antes de llamar a principal (D7).
 * @Objetivo: ordenar el TAC como lo necesita el programa MIPS.
 */
public class ProgramaTac {
    private final List<InstruccionTac> global = new ArrayList<>();
    private final List<FuncionTac> funciones = new ArrayList<>();

    /**
     * Prueba: separa un TAC e imprime el código global y cada función.
     * @Entrada: args[0] = ruta de un archivo _tac.txt.
     * @Salida: el resumen en consola.
     */
    public static void main(String[] args) throws IOException {
        ProgramaTac programa = separar(LectorTac.leerArchivo(Paths.get(args[0])));
        System.out.println("Código global: " + programa.getGlobal().size() + " instrucciones");
        for (InstruccionTac i : programa.getGlobal()) {
            System.out.println("   " + i.getTexto());
        }
        System.out.println("Funciones: " + programa.getFunciones().size());
        for (FuncionTac f : programa.getFunciones()) {
            System.out.println("   " + f);
        }
        System.out.println("Principal: " + programa.getPrincipal().getEtiqueta());
    }


    private ProgramaTac() {}

    /**
     * Separa el TAC en código global y funciones.
     * @Entrada: las instrucciones del TAC, en orden.
     * @Salida: el programa separado.
     * @Restricciones: lanza IllegalStateException si una función empieza dentro de otra,
     *                 si un fin no tiene inicio o si una función no termina.
     */
    public static ProgramaTac separar(List<InstruccionTac> instrucciones) {
        ProgramaTac programa = new ProgramaTac();
        FuncionTac actual = null;
        for (InstruccionTac i : instrucciones) {
            switch (i.getTipo()) {
                case INICIO_FUNCION:
                    if (actual != null) {
                        throw new IllegalStateException("La función " + i.getNombre() + " empieza dentro de " 
                        + actual.getNombre() + " (línea " + i.getNumeroLinea() + ")");
                    }
                    actual = new FuncionTac(i.getTipoDato(), i.getNombre());
                    break;
                case FIN_FUNCION:
                    if (actual == null || !actual.getNombre().equals(i.getNombre())) {
                        throw new IllegalStateException("Fin de función sin inicio (línea " + i.getNumeroLinea() + ")");
                    }
                    programa.funciones.add(actual);
                    actual = null;
                    break;
                case PARAMETRO:
                    if (actual != null) {
                        actual.agregarParametro(i);
                        break;
                    }
                    programa.global.add(i);
                    break;
                default:
                    if (actual == null) {
                        programa.global.add(i);
                    } else {
                        actual.agregarInstruccion(i);
                    }
            }
        }

        if (actual != null) {
            throw new IllegalStateException("La función " + actual.getNombre() + " no termina");
        }
        return programa;
    }

    /**
     * Busca una función por su nombre (hueco H6: "call suma, 2" salta a "int_suma").
     * @Entrada: nombre como aparece en la llamada.
     * @Salida: la función, o null si no es del usuario (write, read).
     */
    public FuncionTac buscarFuncion(String nombre) {
        for (FuncionTac f : funciones) {
            if (f.getNombre().equals(nombre)) {
                return f;
            }
        }
        return null;
    }

    /**
     * La función principal.
     * @Salida: void principal.
     * @Restricciones: la gramática garantiza que hay exactamente una.
     */
    public FuncionTac getPrincipal() {
        for (FuncionTac f : funciones) {
            if (f.esPrincipal()) {
                return f;
            }
        }
        throw new IllegalStateException("El TAC no tiene void principal");
    }

    public List<InstruccionTac> getGlobal() {
        return global;
    }

    public List<FuncionTac> getFunciones() {
        return funciones;
    }
}
