package compilador.mips;
import compilador.mips.InstruccionTac.Tipo;
import compilador.mips.InstruccionTac.TipoOperando;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.text.Normalizer;

/**
 * La sección .data del programa MIPS: variables globales y literales float y string.
 * @Entrada: el código global del TAC (sus líneas global_...); los literales se agregan al traducir.
 * @Salida: las líneas del .data.
 * @Restricciones: lw/sw exigen direcciones múltiplo de 4, así que primero va todo lo que mide
 *                 múltiplos de 4 y los .asciiz al final. Cada elemento de un arreglo mide 4 bytes.
 * @Objetivo: que cada global y cada literal tenga una etiqueta para usar con lw, l.s o la.
 */
public class SeccionDatos {
    private final List<InstruccionTac> globales = new ArrayList<>();
    private final Map<String, String> floats = new LinkedHashMap<>();
    private final Map<String, String> strings = new LinkedHashMap<>();

    /**
     * Prueba: arma el .data de un TAC con todos sus literales float y string.
     * @Entrada: args[0] = ruta de un archivo _tac.txt.
     * @Salida: las líneas del .data en consola.
     */
    public static void main(String[] args) throws IOException {
        List<InstruccionTac> instrucciones = LectorTac.leerArchivo(Paths.get(args[0]));
        SeccionDatos datos = new SeccionDatos(ProgramaTac.separar(instrucciones).getGlobal());
        for (InstruccionTac i : instrucciones) {
            if (i.getTipo() == Tipo.COPIA) {
                TipoOperando clase = InstruccionTac.clasificar(i.getOperando1());
                if (clase == TipoOperando.LIT_FLOAT) { datos.agregarFloat(i.getOperando1()); }
                if (clase == TipoOperando.LIT_STRING) { datos.agregarString(i.getOperando1()); }
            }
        }
        for (String linea : datos.generar()) {
            System.out.println(linea);
        }
    }

    /**
     * Anota las variables globales.
     * @Entrada: el código global (puede traer también temporales y copias, que se ignoran).
     * @Salida: la sección con las globales en el orden del TAC.
     */
    public SeccionDatos(List<InstruccionTac> codigoGlobal) {
        for (InstruccionTac i : codigoGlobal) {
            if (i.getTipo() == Tipo.DECLARACION && i.esGlobal()) {
                globales.add(i);
            }
        }
    }

    /**
     * Etiqueta de una variable global.
     * @Entrada: nombre en el TAC.
     * @Salida: el nombre con prefijo g_, para que no choque con etiquetas de MIPS (main, end...).
     */
    public static String etiquetaGlobal(String nombre) {
        return "g_" + nombre;
    }

    /**
     * Etiqueta de un literal float; el mismo valor reutiliza su etiqueta.
     * @Entrada: el literal tal como viene en el TAC (70.0).
     * @Salida: su etiqueta (flt_1, flt_2...).
     */
    public String agregarFloat(String valor) {
        return floats.computeIfAbsent(valor, v -> "flt_" + (floats.size() + 1));
    }

    /**
     * Etiqueta de un literal string; el mismo texto reutiliza su etiqueta.
     * @Entrada: el literal con sus comillas ("Hola").
     * @Salida: su etiqueta (str_1, str_2...).
     */
    public String agregarString(String literal) {
        return strings.computeIfAbsent(literal, v -> "str_" + (strings.size() + 1));
    }

    /**
     * Produce el .data.
     * @Salida: las líneas en orden: globales, floats y strings.
     * @Restricciones: se llama al final, cuando ya se tradujo todo y se conocen todos los literales.
     */
    public List<String> generar() {
        List<String> lineas = new ArrayList<>();
        lineas.add(".data");
        for (InstruccionTac g : globales) {
            String directiva;
            if (g.esArreglo()) {
                directiva = ".space " + (4 * g.getCantidad());
            } else if (g.getTipoDato().equals("float")) {
                directiva = ".float 0.0";
            } else {
                directiva = ".word 0";
            }
            lineas.add(etiquetaGlobal(g.getNombre()) + ":\t" + directiva);
        }

        for (Map.Entry<String, String> f : floats.entrySet()) {
            lineas.add(f.getValue() + ":\t.float " + f.getKey());
        }
        for (Map.Entry<String, String> s : strings.entrySet()) {
            lineas.add(s.getValue() + ":\t.asciiz " + aAscii(s.getKey()));
        }
        return lineas;
    }

    /**
     * Quita tildes y eñes para que QtSpim las muestre bien: "Aprobó" -> "Aprobo".
     * @Entrada: el literal con comillas.
     * @Salida: el mismo texto solo con caracteres ASCII; lo que no tenga equivalente queda como ?.
     * @Restricciones: QtSpim imprime byte por byte, y en UTF-8 una "ó" son dos bytes.
     */
    private static String aAscii(String texto) {
        String sinTildes = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.replaceAll("[^\\x00-\\x7F]", "?");
    }
}
