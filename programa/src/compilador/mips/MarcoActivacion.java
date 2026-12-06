package compilador.mips;
import compilador.mips.InstruccionTac.Tipo;
import compilador.mips.InstruccionTac.TipoOperando;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Marco de activación de una función: dónde vive cada nombre respecto a $fp.
 * @Entrada: los parámetros y el cuerpo de una función (o el código global, para main).
 * @Salida: el desplazamiento de cada parámetro, local y temporal, y el tamaño a reservar.
 * @Restricciones: los parámetros 0..3 llegan en $a0..$a3 y se copian a una casilla; del 4 en
 *                 adelante ya están en la pila de quien llama, en 8($fp), 12($fp)...
 *                 Un nombre que no está en el marco es global (g_nombre).
 * @Objetivo: que el generador sepa qué poner en lw/sw y cuánto bajar $sp en el prólogo.
 */
public class MarcoActivacion {
    private final Map<String, Integer> desplazamientos = new LinkedHashMap<>();
    private int tamano = 0;
    
    /**
     * Prueba: Imprime el marco del main y de cada funcion de un TAC.
     * @Entrada: args[0] = ruta de un archivo _tac.txt.
     * @Salida: los marcos en consola.
     */
    public static void main(String[] args) throws IOException {
        ProgramaTac programa = ProgramaTac.separar(LectorTac.leerArchivo(Paths.get(args[0])));
        System.out.println("main: " + new MarcoActivacion(new ArrayList<>(), programa.getGlobal()));

        for (FuncionTac f : programa.getFunciones()) {
            System.out.println(f.getEtiqueta() + ": " + new MarcoActivacion(f.getParametros(), f.getCuerpo()));
        }
    }

    /**
     * Calcula el marco.
     * @Entrada: parámetros en orden (PARAMETRO) y cuerpo (o código global).
     * @Salida: marco con todos los nombres ubicados.
     * @Restricciones: dos bloques hermanos pueden declarar el mismo nombre; en el TAC se
     *                 llaman igual, así que comparten una casilla del tamaño del mayor.
     */
    public MarcoActivacion(List<InstruccionTac> parametros, List<InstruccionTac> cuerpo) {
        // parámetros: los 4 primeros llegan en $a0..$a3 y se copian a una casilla del marco
        for (int k = 0; k < parametros.size(); k++) {
            String nombre = parametros.get(k).getNombre();
            if (k < 4) {
                reservar(nombre, 4);
            } else {
                desplazamientos.put(nombre, 8 + 4 * (k - 4)); // del 5.º en adelante ya están en la pila: 8($fp), 12($fp), ...
            }
        }
        
        // primera pasada: el tamaño máximo de cada nombre (bloques hermanos lo comparten)
        Map<String, Integer> maximos = new HashMap<>();
        for (InstruccionTac i : cuerpo) {
            if (i.getTipo() == Tipo.DECLARACION && !i.esGlobal()) {
                int bytes = i.esArreglo() ? 4 * i.getCantidad() : 4;
                maximos.merge(i.getNombre(), bytes, Math::max);
            }
        }

        // segunda pasada: casillas en orden de aparicion
        for (InstruccionTac i : cuerpo) {
            if (i.getTipo() == Tipo.DECLARACION && !i.esGlobal()) {
                if (!desplazamientos.containsKey(i.getNombre())) {
                    reservar(i.getNombre(), maximos.get(i.getNombre()));
                }
            } else if (i.getDestino() != null 
            && InstruccionTac.clasificar(i.getDestino()) == TipoOperando.TEMPORAL 
            && !desplazamientos.containsKey(i.getDestino())) {
                reservar(i.getDestino(), 4);
            }
        }
    }

    /**
     * Aparta bytes en el marco para un nombre.
     * @Entrada: nombre y cantidad de bytes.
     * @Salida: el nombre queda en -tamano($fp); en un arreglo es la dirección del elemento 0.
     */
    private void reservar(String nombre, int bytes) {
        tamano += bytes;
        desplazamientos.put(nombre, -tamano);
    }

    /**
     * Desplazamiento de un nombre respecto a $fp.
     * @Entrada: nombre de variable, parámetro o temporal.
     * @Salida: el desplazamiento, o null si no está en el marco (es global).
     */
    public Integer getDesplazamiento(String nombre) {
        return desplazamientos.get(nombre);
    }

    /**
     * Indica si un nombre está en el marco (se usa con $fp) o es global (se usa con su etiqueta).
     * @Entrada: nombre de variable, parámetro o temporal.
     * @Salida: true si está en el marco.
     */
    public boolean esLocal(String nombre) {
        return desplazamientos.containsKey(nombre);
    }

    /**
     * Bytes que ocupan las casillas locales; el prólogo los reserva en la pila.
     * @Salida: el tamaño del marco en bytes.
     */
    public int getTamano() {
        return tamano;
    }

    @Override
    public String toString() {
        return tamano + " bytes " + desplazamientos;
    }
}
