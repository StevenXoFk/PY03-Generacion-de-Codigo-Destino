package compilador.mips;
import compilador.mips.InstruccionTac.Tipo;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tipo de cada temporal del TAC, que el TAC no escribe (t3 = t1 + t2).
 * @Entrada: el TAC separado (ProgramaTac).
 * @Salida: un mapa temporal -> tipo (int, float, char, string, bool, void).
 * @Restricciones: los temporales son únicos en todo el programa y cada uno se define una vez,
 *                 así que basta un recorrido en orden. La semántica ya garantiza que no hay
 *                 mezclas int/float, por eso el tipo de una operación es el de su primer operando.
 * @Objetivo: que el generador elija la instrucción correcta (syscall de write, add o add.s...).
 */
public class InferenciaTipos {
    private final Map<String, String> tipos = new HashMap<>();
    private final ProgramaTac programa;

    /**
     * Prueba: imprime el tipo de cada temporal.
     * @Entrada: args[0] = ruta de un archivo _tac.txt.
     */
    public static void main(String[] args) throws IOException {
        InferenciaTipos t = new InferenciaTipos(ProgramaTac.separar(LectorTac.leerArchivo(Paths.get(args[0]))));
        System.out.println(t.tipos.size() + " temporales: " + t.tipos);
    }

    /**
     * Recorre el código global y cada función.
     * @Entrada: el TAC separado.
     * @Restricciones: una función puede usar una global declarada después de ella,
     *                 por eso primero se juntan todas las globales.
     */
    public InferenciaTipos(ProgramaTac programa) {
        this.programa = programa;
        Map<String, String> globales = new HashMap<>();

        for (InstruccionTac i : programa.getGlobal()) {
            if (i.getTipo() == Tipo.DECLARACION) {
                globales.put(i.getNombre(), i.getTipoDato());
            }
        }

        recorrer(programa.getGlobal(), new HashMap<>(globales));
        for (FuncionTac f : programa.getFunciones()) {
            Map<String, String> variables = new HashMap<>(globales);
            for (InstruccionTac p : f.getParametros()) {
                variables.put(p.getNombre(), p.getTipoDato());
            }
            recorrer(f.getCuerpo(), variables);
        }
    }

    /**
     * Anota el tipo de cada temporal que se define en una lista de instrucciones.
     * @Entrada: las instrucciones en orden y los tipos de las variables visibles.
     * @Restricciones: una línea local_ cambia el tipo del nombre desde ahí.
     */
    private void recorrer(List<InstruccionTac> cuerpo, Map<String, String> variables) {
        for (int k = 0 ; k < cuerpo.size(); k++) {
            InstruccionTac i = cuerpo.get(k);
            String destino = i.getDestino();
            switch (i.getTipo()) {
                case DECLARACION:
                    variables.put(i.getNombre(), i.getTipoDato());
                    break;
                case COPIA:
                    if (esTemporal(destino)) {
                        tipos.put(destino, tipoDe(i.getOperando1(), variables));
                    }
                    break;
                case LEER_ARREGLO:
                    tipos.put(destino, variables.get(i.getArreglo()));
                    break;
                case UNARIA:
                    tipos.put(destino, i.getOperador().equals("Σ") ? "bool" : tipoDe(i.getOperando1(), variables));
                    break;
                case BINARIA:
                    tipos.put(destino, tipoBinaria(i.getOperador(), tipoDe(i.getOperando1(), variables)));
                    break;
                case LLAMADA:
                    if (destino == null) {
                        break;
                    }
                    if (i.getNombre().equals("read")) {
                        tipos.put(destino, variables.get(cuerpo.get(k+1).getDestino()));
                    } else if (i.getNombre().equals("write")) {
                        tipos.put(destino, "void");
                    } else {
                        tipos.put(destino, programa.buscarFuncion(i.getNombre()).getTipoRetorno());
                    }
                    break;
                default:
                    break;
            }
        }
    }

    /**
     * Tipo del resultado de una operación binaria.
     * @Entrada: el operador y el tipo del primer operando.
     * @Salida: bool para relacionales y lógicos, float para /, y si no el del operando.
     */
    private static String tipoBinaria(String operador, String tipoOp) {
        switch (operador) {
            case "<":
            case ">":
            case "<=":
            case ">=":
            case "==":
            case "!=":
            case "λ":
            case "θ":
                return "bool";
            case "/":
                return "float";
            default:
                return tipoOp;
        }
    }

    /**
     * Tipo de un operando: temporal ya anotado, variable visible o literal.
     * @Entrada: el operando y las variables visibles con su tipo.
     * @Salida: "int", "float", "char", "string" o "bool".
     */
    private String tipoDe(String operador, Map<String, String> variables) {
        switch (InstruccionTac.clasificar(operador)) {
            case TEMPORAL:
                return tipos.get(operador);
            case VARIABLE:
                return variables.get(operador);
            case LIT_INT:
                return "int";
            case LIT_FLOAT:
                return "float";
            case LIT_CHAR:
                return "char";
            case LIT_STRING:
                return "string";
            default:
                return "bool";
        }
    }

    /**
     * Indica si un nombre es un temporal del TAC (t1, t2, ...).
     * @Entrada: el nombre, puede ser null.
     * @Salida: true si es temporal.
     */
    private static boolean esTemporal(String nombre) {
        return nombre != null && InstruccionTac.clasificar(nombre) == InstruccionTac.TipoOperando.TEMPORAL;
    }

    /**
     * Tipo de un temporal.
     * @Entrada: el temporal, por ejemplo "t3".
     * @Salida: el tipo, o null si no es un temporal conocido.
     */
    public String tipo(String temporal) {
        return tipos.get(temporal);
    }
}
