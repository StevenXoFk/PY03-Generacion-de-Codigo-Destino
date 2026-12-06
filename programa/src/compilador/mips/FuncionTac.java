package compilador.mips;

import java.util.ArrayList;
import java.util.List;

/**
 * Una función del código de tres direcciones: desde <tipo>_<nombre>: hasta <tipo>_<nombre>_end.
 * @Entrada: tipo de retorno y nombre; los parámetros y el cuerpo se agregan en orden.
 * @Salida: la función con sus parámetros (en orden) y su cuerpo separados.
 * @Restricciones: los parámetros son las líneas param_<tipo>; el parámetro k llega en $a{k} (D6).
 * @Objetivo: que cada función tenga sus propias instrucciones para calcular su marco de activación.
 */
public class FuncionTac {
    private final String tipoRetorno;
    private final String nombre;
    private final List<InstruccionTac> parametros = new ArrayList<>();
    private final List<InstruccionTac> cuerpo = new ArrayList<>();

    /**
     * Crea una función sin parámetros ni cuerpo.
     * @Entrada: tipo de retorno y nombre (de la línea INICIO_FUNCION).
     * @Salida: función vacía; ProgramaTac la llena.
     */
    public FuncionTac(String tipoRetorno, String nombre) {
        this.tipoRetorno = tipoRetorno;
        this.nombre = nombre;
    }

    /**
     * Agrega un parámetro, en el orden en que se declaró.
     * @Entrada: la línea PARAMETRO del TAC.
     */
    public void agregarParametro(InstruccionTac parametro) {
        parametros.add(parametro);
    }

    /**
     * Agrega una instrucción al final del cuerpo.
     * @Entrada: la instrucción del TAC.
     */
    public void agregarInstruccion(InstruccionTac instruccion) {
        cuerpo.add(instruccion);
    }

    /**
     * Etiqueta de la función en MIPS, la misma del TAC.
     * @Salida: por ejemplo "int_suma".
     */
    public String getEtiqueta() {
        return tipoRetorno + "_" + nombre;
    }

    /**
     * Etiqueta del epílogo, adonde salta cada return (D6).
     * @Salida: por ejemplo "int_suma_ret".
     */
    public String getEtiquetaRetorno() {
        return getEtiqueta() + "_ret";
    }

    /**
     * Indica si es la función principal.
     * @Salida: true para void principal.
     */
    public boolean esPrincipal() {
        return tipoRetorno.equals("void") && nombre.equals("principal");
    }

    public String getTipoRetorno() {
        return tipoRetorno;
    }

    public String getNombre() {
        return nombre;
    }
    public List<InstruccionTac> getParametros() {
        return parametros;
    }
    
    public List<InstruccionTac> getCuerpo() {
        return cuerpo;
    }

    @Override
    public String toString() {
        return getEtiqueta() + " (" + parametros.size() + " parámetros, " + cuerpo.size() + " instrucciones)";
    }
}
