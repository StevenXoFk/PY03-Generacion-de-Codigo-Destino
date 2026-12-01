package compilador.mips;
import compilador.mips.InstruccionTac.Tipo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lee el código de tres direcciones (TAC) y clasifica cada línea en una InstruccionTac.
 * @Entrada: las líneas del TAC (en memoria o desde el archivo _tac.txt).
 * @Salida: la lista de instrucciones en el mismo orden.
 * @Restricciones: reconoce solo las formas que produce GeneradorTAC; una línea desconocida
 *                 detiene la lectura con un error que indica su número.
 * @Objetivo: que el generador MIPS trabaje sobre instrucciones ya separadas en sus partes.
 */
public class LectorTac {
    private static final String T = "(int|float|char|string|bool|void)";
    private static final String OP = "(\\+|-|\\*|//|/|%|\\^|<=|>=|<|>|==|!=|λ|θ)";

    private static final Pattern FIN_FUNCION = Pattern.compile(T + "_(\\w+)_end");
    private static final Pattern INICIO_FUNCION = Pattern.compile(T + "_(\\w+):");
    private static final Pattern ETIQUETA = Pattern.compile("(\\w+):");
    private static final Pattern DECLARACION = Pattern.compile("(global|local)_" + T + "(_array)? (\\w+)(?:, (\\d+))?");
    private static final Pattern PARAMETRO = Pattern.compile("param_" + T + " (\\w+)");
    private static final Pattern PARAM = Pattern.compile("param (\\w+)");
    private static final Pattern LLAMADA = Pattern.compile("(?:(\\w+) = )?call (\\w+), (\\d+)");
    private static final Pattern RETURN = Pattern.compile("return (\\w+)");
    private static final Pattern IF_GOTO = Pattern.compile("if (\\w+) goto (\\w+)");
    private static final Pattern GOTO = Pattern.compile("goto (\\w+)");
    private static final Pattern ESCRIBIR_ARREGLO = Pattern.compile("(\\w+)\\[(\\w+)\\] = (\\w+)");
    private static final Pattern LEER_ARREGLO = Pattern.compile("(\\w+) = (\\w+)\\[(\\w+)\\]");
    private static final Pattern BINARIA = Pattern.compile("(\\w+) = (\\w+) " + OP + " (\\w+)");
    private static final Pattern UNARIA = Pattern.compile("(\\w+) = (-|Σ ?)(\\w+)");
    private static final Pattern COPIA = Pattern.compile("(\\w+) = (.+)");

    /**
     * Prueba del lector: imprime cuántas instrucciones hay de cada tipo.
     * @Entrada: args[0] = ruta de un archivo _tac.txt.
     * @Salida: el conteo por tipo en consola.
     */
    public static void main(String[] args) throws IOException {
        List<InstruccionTac> instrucciones = leerArchivo(Paths.get(args[0]));
        Map<Tipo, Integer> porTipo = new EnumMap<>(Tipo.class);
        Map<InstruccionTac.TipoOperando, Integer> origenCopia = new EnumMap<>(InstruccionTac.TipoOperando.class);
        for (InstruccionTac i : instrucciones) {
            porTipo.merge(i.getTipo(), 1, Integer::sum);
            if (i.getTipo() == Tipo.COPIA) {
                origenCopia.merge(InstruccionTac.clasificar(i.getOperando1()), 1, Integer::sum);
            }
        }
        System.out.println("Instrucciones: " + instrucciones.size());
        System.out.println(porTipo);
        System.out.println("Origen de COPIA: " + origenCopia);
    }

    /**
     * Clasifica las líneas del TAC.
     * @Entrada: las líneas, en orden.
     * @Salida: una InstruccionTac por cada línea no vacía.
     * @Restricciones: los patrones se prueban en orden y gana el primero que calza (COPIA va al
     *                 final porque atraparía cualquier "x = algo").
     */
    public static List<InstruccionTac> leer(List<String> lineas) {
        List<InstruccionTac> instrucciones = new ArrayList<>();
        int numero = 0;
        for (String linea : lineas) {
            numero++;
            String texto = linea.trim();
            if (texto.isEmpty()) continue;
            instrucciones.add(clasificarLinea(texto, numero));
        }
        return instrucciones;
    }

    /**
     * Reconoce la forma de una línea y llena las partes de su instrucción.
     * @Entrada: la línea sin sangría y su número dentro del TAC.
     * @Salida: la instrucción clasificada.
     * @Restricciones: lanza IllegalArgumentException si ninguna forma calza.
     */
    private static InstruccionTac clasificarLinea(String texto, int numero) {
        Matcher m;
        
        // FIN_FUNCION: val_func_end
        m = FIN_FUNCION.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.FIN_FUNCION, numero, texto);
            i.setTipoDato(m.group(1));
            i.setNombre(m.group(2));
            return i;
        }

        // INICIO_FUNCION: val_func:
        m = INICIO_FUNCION.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.INICIO_FUNCION, numero, texto);
            i.setTipoDato(m.group(1));
            i.setNombre(m.group(2));
            return i;
        }

        // Etiqueta control: while_n:
        m = ETIQUETA.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.ETIQUETA, numero, texto);
            i.setEtiqueta(m.group(1));
            return i;
        }

        // declaracion: global_val_array nombre, x / local_val i
        m = DECLARACION.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.DECLARACION, numero, texto);
            i.setEsGlobal(m.group(1).equals("global"));
            i.setTipoDato(m.group(2));
            i.setEsArreglo(m.group(3) != null);
            i.setNombre(m.group(4));
            if (m.group(5) != null) { // tama;o de arreglo
                i.setCantidad(Integer.parseInt(m.group(5)));
            }
            return i;
        }

        // Parametro de func: param_val n
        m = PARAMETRO.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.PARAMETRO, numero, texto);
            i.setTipoDato(m.group(1));
            i.setNombre(m.group(2));
            return i;
        }

        // arg de llamada: param tn
        m = PARAM.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.PARAM, numero, texto);
            i.setOperando1(m.group(1));
            return i;
        }

        // llamada: tn = call func, x
        m = LLAMADA.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.LLAMADA, numero, texto);
            i.setDestino(m.group(1));
            i.setNombre(m.group(2));
            i.setCantidad(Integer.parseInt(m.group(3)));
            return i;
        }

        // return tn
        m = RETURN.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.RETURN, numero, texto);
            i.setOperando1(m.group(1));
            return i;
        }

        // if tn goto etiqueta
        m = IF_GOTO.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.IF_GOTO, numero, texto);
            i.setOperando1(m.group(1));
            i.setEtiqueta(m.group(2));
            return i;
        }

        // goto etiqueta
        m = GOTO.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.GOTO, numero, texto);
            i.setEtiqueta(m.group(1));
            return i;
        }

        // Escribir arreglo: arr[tn] = tn
        m = ESCRIBIR_ARREGLO.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.ESCRIBIR_ARREGLO, numero, texto);
            i.setArreglo(m.group(1));
            i.setIndice(m.group(2));
            i.setOperando1(m.group(3));
            return i;
        }

        // Leer arreglo: tn = arr[tn]
        m = LEER_ARREGLO.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.LEER_ARREGLO, numero, texto);
            i.setDestino(m.group(1));
            i.setArreglo(m.group(2));
            i.setIndice(m.group(3));
            return i;
        }

        // binaria: tn = tn OP tn
        m = BINARIA.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.BINARIA, numero, texto);
            i.setDestino(m.group(1));
            i.setOperando1(m.group(2));
            i.setOperador(m.group(3));
            i.setOperando2(m.group(4));
            return i;
        }

        // unario: tn = -tn / tn = Σ tn
        m = UNARIA.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.UNARIA, numero, texto);
            i.setDestino(m.group(1));
            i.setOperador(m.group(2).trim());
            i.setOperando1(m.group(3));
            return i;
        }

        // copia: tn = algo
        m = COPIA.matcher(texto);
        if (m.matches()) {
            InstruccionTac i = new InstruccionTac(Tipo.COPIA, numero, texto);
            i.setDestino(m.group(1));
            i.setOperando1(m.group(2));
            return i;
        }

        throw new IllegalArgumentException("Línea TAC no reconocida (línea " + numero + "): " + texto);
        
    }

    /**
     * Lee el TAC desde un archivo.
     * @Entrada: ruta del archivo _tac.txt.
     * @Salida: la lista de instrucciones.
     * @Restricciones: el archivo debe estar en UTF-8 (por λ, θ y Σ).
     */
    public static List<InstruccionTac> leerArchivo(Path ruta) throws IOException {
        return leer(Files.readAllLines(ruta, StandardCharsets.UTF_8));
    }
}
