package compilador.mips;

/**
 * Una línea del código de tres direcciones (TAC) ya clasificada.
 * @Entrada: tipo de instrucción, número de línea y texto original; las partes se llenan con setters.
 * @Salida: objeto que el generador MIPS traduce a instrucciones de ensamblador.
 * @Restricciones: cada tipo usa solo algunos campos; los demás quedan en null (o 0/false).
 * @Objetivo: separar LectorTAC de su traducción a MIPS.
 */
public class InstruccionTac {
    /** Clase de instrucción del TAC; decide cómo se traduce. */
    public enum Tipo {
        INICIO_FUNCION, FIN_FUNCION, ETIQUETA, DECLARACION, PARAMETRO, PARAM, LLAMADA, RETURN, IF_GOTO, GOTO, ESCRIBIR_ARREGLO, LEER_ARREGLO, BINARIA, UNARIA, COPIA
    }

    /** Clase de operando: temporal, variable o literal de algún tipo. */
    public enum TipoOperando {
        TEMPORAL, VARIABLE, LIT_INT, LIT_FLOAT, LIT_STRING, LIT_CHAR, LIT_BOOL
    }

    private final Tipo tipo;
    private final int numeroLinea;
    private final String texto;

    private String destino;
    private String operando1;
    private String operador;
    private String operando2;

    private String arreglo;
    private String indice;

    private String etiqueta;

    private String nombre;
    private String tipoDato;
    private int cantidad;
    private boolean esGlobal;
    private boolean esArreglo;

    /**
     * Crea la instrucción con lo que todas tienen; las partes se ponen con los setters.
     * @Entrada: tipo, número de línea en el TAC y texto original.
     * @Salida: instrucción con los demás campos vacíos.
     */
    public InstruccionTac(Tipo tipo, int numeroLinea, String texto) {
        this.tipo = tipo;
        this.numeroLinea = numeroLinea;
        this.texto = texto;
    }

    /**
     * Indica qué clase de operando es un texto del TAC.
     * @Entrada: operando tal como aparece en el TAC (t3, x, 5, 70.0, 'q', "Hola", true).
     * @Salida: su TipoOperando.
     * @Restricciones: el orden importa: TEMPORAL antes que VARIABLE (t3 también es un nombre válido)
     *                 y LIT_FLOAT antes que LIT_INT.
     */
    public static TipoOperando clasificar(String operando) {
        if (operando.matches("t\\d+")) {
            return TipoOperando.TEMPORAL;
        }
        if (operando.matches("\\d+\\.\\d+")) {
            return TipoOperando.LIT_FLOAT;
        }
        if (operando.matches("\\d+")) {
            return TipoOperando.LIT_INT;
        }
        if (operando.startsWith("'")) {
            return TipoOperando.LIT_CHAR;
        }
        if (operando.startsWith("\"")) {
            return TipoOperando.LIT_STRING;
        }
        if (operando.equals("true") || operando.equals("false")) {
            return TipoOperando.LIT_BOOL;
        }
        return TipoOperando.VARIABLE;
    }

    public Tipo getTipo() {return tipo;}
    public int getNumeroLinea() {return numeroLinea;}
    public String getTexto() {return texto;}
    public String getDestino() {return destino;}
    public String getOperando1() {return operando1;}
    public String getOperador() {return operador;}
    public String getOperando2() {return operando2;}
    public String getArreglo() {return arreglo;}
    public String getIndice() {return indice;}
    public String getEtiqueta() {return etiqueta;}
    public String getNombre() {return nombre;}
    public String getTipoDato() {return tipoDato;}
    public int getCantidad() {return cantidad;}
    public boolean esGlobal() {return esGlobal;}
    public boolean esArreglo() {return esArreglo;}

    public void setDestino(String destino) {this.destino = destino;}
    public void setOperando1(String operando1) {this.operando1 = operando1;}
    public void setOperador(String operador) {this.operador = operador;}
    public void setOperando2(String operando2) {this.operando2 = operando2;}
    public void setArreglo(String arreglo) {this.arreglo = arreglo;}
    public void setIndice(String indice) {this.indice = indice;}
    public void setEtiqueta(String etiqueta) {this.etiqueta = etiqueta;}
    public void setNombre(String nombre) {this.nombre = nombre;}
    public void setTipoDato(String tipoDato) {this.tipoDato = tipoDato;}
    public void setCantidad(int cantidad) {this.cantidad = cantidad;}
    public void setEsGlobal(boolean esGlobal) {this.esGlobal = esGlobal;}
    public void setEsArreglo(boolean esArreglo) {this.esArreglo = esArreglo;}

    @Override
    public String toString() {
        return tipo + "[" + texto + "]";
    }
}
