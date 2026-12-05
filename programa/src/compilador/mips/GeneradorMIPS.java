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
    private int contadorPot = 0;
    private ProgramaTac programa;
    private FuncionTac actual;
    private final List<String> pendientes = new ArrayList<>();
    private InferenciaTipos tipos;
    private int contadorBool = 0;
    private int contadorFloat = 0;
    private int contadorChar = 0;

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
        this.programa = programa;
        tipos = new InferenciaTipos(programa);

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
        instruccion("li $v0, 10"); // syscall 10: terminar el programa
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
        actual = f;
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
     * @Salida: un comentario con el TAC original seguido de su traducción.
     * @Restricciones: una declaración local solo pone su casilla en 0 (las globales ya están
     *                 en el .data). Las etiquetas se copian tal cual.
     */
    private void traducir(InstruccionTac i) {
        switch(i.getTipo()) {
            case DECLARACION:
                ponerEnCero(i);
                return;
            case ETIQUETA:
                etiqueta(i.getEtiqueta());
                return;
            default:
                break;
        }
        instruccion("# " + i.getTexto());

        switch(i.getTipo()) {
            case COPIA:
                cargar(i.getOperando1(), "$t0");
                guardar("$t0", i.getDestino());
                break;
            case GOTO:
                instruccion("j " + i.getEtiqueta());
                break;
            case IF_GOTO:
                cargar(i.getOperando1(), "$t0");
                instruccion("bne $t0, $zero, " + i.getEtiqueta());
                break;
            case UNARIA:
                if (esFloat(i.getOperando1())) {
                    instruccion("l.s $f0, " + direccion(i.getOperando1()));
                    instruccion("neg.s $f0, $f0");
                    instruccion("s.s $f0, " + direccion(i.getDestino()));
                    break;
                }

                cargar(i.getOperando1(), "$t0");
                if (i.getOperador().equals("-")) {
                    instruccion("sub $t0, $zero, $t0");
                } else {
                    instruccion("xori $t0, $t0, 1");
                }
                guardar("$t0", i.getDestino());
                break;
            case BINARIA:
                if (esFloat(i.getOperando1())) {
                    binariaFloat(i);
                    break;
                }

                cargar(i.getOperando1(), "$t0");
                cargar(i.getOperando2(), "$t1");
                operar(i.getOperador());
                guardar("$t0", i.getDestino());
                break;
            case PARAM:
                pendientes.add(i.getOperando1());
                break;
            case ESCRIBIR_ARREGLO:
                direccionElemento(i.getArreglo(), i.getIndice());
                cargar(i.getOperando1(), "$t0");
                instruccion("sw $t0, 0($t2)");
                break;
            case LEER_ARREGLO:
                direccionElemento(i.getArreglo(), i.getIndice());
                instruccion("lw $t0, 0($t2)");
                guardar("$t0", i.getDestino());
                break;
            case LLAMADA:
                llamar(i);
                break;
            case RETURN:
                cargar(i.getOperando1(), "$v0");
                instruccion("j " + actual.getEtiquetaRetorno());
                break;
            default:
                break;
        }
    }

    /**
     * Agrega una instrucción al código, con sangría.
     * @Entrada: la instrucción MIPS ya armada, por ejemplo "lw $t0, -8($fp)".
     * @Salida: la línea queda al final del código generado.
     */
    private void instruccion(String texto) {
        codigo.add("        " + texto);
    }

    /**
     * Agrega una etiqueta al código, sin sangría.
     * @Entrada: nombre de la etiqueta, por ejemplo "while_1".
     * @Salida: la línea "nombre:" al final del código generado.
     */
    private void etiqueta(String nombre) {
        codigo.add(nombre + ":");
    }

    /**
     * Pone en 0 una variable local al declararla, igual que las globales del .data.
     * @Entrada: la declaración del TAC.
     * @Salida: un sw $zero por cada casilla (una por elemento en un arreglo).
     * @Restricciones: el 0 de 32 bits sirve para todos los tipos (0.0 en float, false en bool).
     */
    private void ponerEnCero(InstruccionTac i) {
        if (i.esGlobal()) {
            return;
        }
        int casillas = i.esArreglo() ? i.getCantidad() : 1;
        int base = marco.getDesplazamiento(i.getNombre());
        for (int k = 0; k < casillas; k++) {
            instruccion("sw $zero, " + (base + 4 * k) + "($fp)");
        }
    }

    /**
     * Calcula $t0 = $t0 op $t1 con enteros.
     * @Entrada: el operador del TAC.
     * @Restricciones: los relacionales dejan 1 o 0; λ y θ trabajan sobre bool (0 o 1).
     *                 La división decimal (/) es de floats: la traduce binariaFloat().
     */
    private void operar(String operador) {
        switch (operador) {
            case "+":  instruccion("add $t0, $t0, $t1"); break;
            case "-":  instruccion("sub $t0, $t0, $t1"); break;
            case "*":  instruccion("mul $t0, $t0, $t1"); break;
            case "//":
                instruccion("div $t0, $t1");
                instruccion("mflo $t0");
                break;
            case "%":
                instruccion("div $t0, $t1");
                instruccion("mfhi $t0");
                break;
            case "^":  {
                potencia();
                break;
            }
            case "<": {
                instruccion("slt $t0, $t0, $t1");
                break;
            }  
            case ">": {
                instruccion("sgt $t0, $t0, $t1"); 
                break;
            }
            case "<=": {
                instruccion("sle $t0, $t0, $t1"); 
                break;
            } 
            case ">=": {
                instruccion("sge $t0, $t0, $t1"); 
                break;
            } 
            case "==": {
                instruccion("seq $t0, $t0, $t1"); 
                break;
            } 
            case "!=": {
                instruccion("sne $t0, $t0, $t1"); 
                break;
            } 
            case "λ": {
                instruccion("and $t0, $t0, $t1"); 
                break;
            } 
            case "θ": {
                instruccion("or $t0, $t0, $t1"); 
                break;
            } 
            default:
                instruccion("# operador no soportado con enteros: " + operador);
        }
    }

    /**
     * $t0 = $t0 elevado a $t1, multiplicando en un ciclo.
     * @Restricciones: el exponente no es negativo (lo valida el semántico); con 0 da 1.
     */
    private void potencia() {
        contadorPot++;
        String ciclo = "pot_" + contadorPot;
        String fin = "pot_fin_" + contadorPot;
        instruccion("li $t2, 1");
        etiqueta(ciclo);
        instruccion("blez $t1, " + fin);
        instruccion("mul $t2, $t2, $t0");
        instruccion("addi $t1, $t1, -1");
        instruccion("j " + ciclo);
        etiqueta(fin);
        instruccion("move $t0, $t2");
    }

    /**
     * Pone en un registro el valor de un operando del TAC.
     * @Entrada: el operando (temporal, variable o literal) y el registro.
     * @Restricciones: un float se mueve como sus 4 bytes (lw), sin convertirlo;
     *                 un string se representa por la dirección de su texto (la).
     */
    private void cargar(String operando, String registro) {
        switch (InstruccionTac.clasificar(operando)) {
            case TEMPORAL:
            case VARIABLE:
                instruccion("lw " + registro + ", " + direccion(operando));
                break;
            case LIT_INT:
                instruccion("li " + registro + ", " + operando);
                break;
            case LIT_BOOL:
                instruccion("li " + registro + ", " + (operando.equals("true") ? 1 : 0));
                break;
            case LIT_CHAR:
                instruccion("li " + registro + ", " + (int) operando.charAt(1));
                break;
            case LIT_FLOAT:
                instruccion("lw " + registro + ", " + datos.agregarFloat(operando));
                break;
            case LIT_STRING:
                instruccion("la " + registro + ", " + datos.agregarString(operando));
                break;
        }
    }

    /**
     * Guarda un registro en la casilla de un nombre.
     * @Entrada: el registro y el nombre destino (temporal o variable).
     */
    private void guardar(String registro, String nombre) {
        instruccion("sw " + registro + ", " + direccion(nombre));
    }

    /**
     * Dónde vive un nombre: su casilla en el marco o su etiqueta global.
     * @Entrada: nombre de temporal, parámetro, local o global.
     * @Salida: "-8($fp)" o "g_x".
     */
    private String direccion(String nombre) {
        if (marco.esLocal(nombre)) {
            return marco.getDesplazamiento(nombre) + "($fp)";
        }
        return SeccionDatos.etiquetaGlobal(nombre);
    }

    /**
     * t = call f, n: pasa los últimos n argumentos pendientes y salta a la función (D6).
     * @Entrada: la instrucción LLAMADA.
     * @Restricciones: los argumentos 0..3 van en $a0..$a3 y del 4 en adelante en la pila,
     *                 el 4 en 0($sp), que para la función es 8($fp). Quien llama retira
     *                 esos bytes al volver. write y read son de la fase de E/S.
     */
    private void llamar(InstruccionTac i) {
        int n = i.getCantidad();
        List<String> args = new ArrayList<>(pendientes.subList(pendientes.size() - n, pendientes.size()));
        pendientes.subList(pendientes.size() - n, pendientes.size()).clear();

        FuncionTac f = programa.buscarFuncion(i.getNombre());
        
        if (i.getNombre().equals("write")) {
            escribir(args.get(0));
            return;
        }

        if (i.getNombre().equals("read")) {
            leer(i.getDestino());
            return;
        }

        int extra = 4 * Math.max(0, n-4);
        if (extra > 0) { // reserva espacio para los argumentos 4..n en la pila
            instruccion("addiu $sp, $sp, -" + extra);
            for (int k = 4; k < n; k++) {
                cargar(args.get(k), "$t0");
                instruccion("sw $t0, " + (4*(k-4)) + "($sp)");
            }
        }

        for (int k = 0; k < n && k < 4; k++) { // pasa los argumentos 0..3 en $a0..$a3
            cargar(args.get(k), "$a" + k);
        }
        instruccion("jal " + f.getEtiqueta());

        if (extra > 0) { // retira los argumentos 4..n de la pila
            instruccion("addiu $sp, $sp, " + extra);
        }

        if (i.getDestino() != null) { // guarda el valor devuelto en el temporal destino
            guardar("$v0", i.getDestino());
        }
    }

    /**
     * Deja en $t2 la dirección de arreglo[indice]: base + indice * 4.
     * @Entrada: nombre del arreglo y operando del índice.
     * @Restricciones: la base es el elemento 0; en un arreglo local es su casilla más baja
     *                 (-tamaño($fp)) y los elementos suben hacia $fp. No valida límites.
     */
    private void direccionElemento(String arreglo, String indice) {
        cargar(indice, "$t1");
        instruccion("sll $t1, $t1, 2");

        if (marco.esLocal(arreglo)) {
            instruccion("addiu $t2, $fp, " + marco.getDesplazamiento(arreglo));
        } else {
            instruccion("la $t2, " + SeccionDatos.etiquetaGlobal(arreglo));
        }
        instruccion("add $t2, $t2, $t1");
    }

    /**
     * write: imprime un valor según su tipo y después un salto de línea.
     * @Entrada: el temporal a imprimir.
     * @Restricciones: int con syscall 1, float con syscall 2 (en $f12), string con syscall 4
     *                 (su dirección en $a0), bool como "true"/"false", char con syscall 11.
     */
    private void escribir(String valor) {
        switch (tipos.tipo(valor)) {
            case "float":
                instruccion("l.s $f12, " + direccion(valor));
                instruccion("li $v0, 2");
                break;
            case "string":
                instruccion("lw $a0, " + direccion(valor));
                instruccion("li $v0, 4");
                break;
            case "bool":
                contadorBool++;
                String fin = "bool_fin_" + contadorBool;
                instruccion("lw $t0, " + direccion(valor));
                instruccion("la $a0, " + datos.agregarString("\"false\""));
                instruccion("beq $t0, $zero, " + fin);
                instruccion("la $a0, " + datos.agregarString("\"true\""));
                etiqueta(fin);
                instruccion("li $v0, 4");
                break;
            case "char":
                instruccion("lw $a0, " + direccion(valor));
                instruccion("li $v0, 11");
                break;
            default:
                instruccion("lw $a0, " + direccion(valor));
                instruccion("li $v0, 1");
        }
        instruccion("syscall"); // salto de línea
        instruccion("li $a0, 10");
        instruccion("li $v0, 11");
        instruccion("syscall");
    }

    /**
     * t = call read, 0: lee un valor del tipo de la variable destino y lo deja en t.
     * @Entrada: el temporal destino.
     * @Restricciones: int con syscall 5 y char con syscall 12 (resultado en $v0);
     *                 float con syscall 6, que deja el valor en $f0.
     *                 El char lee la línea completa con syscall 8 (en un espacio temporal de
     *                 la pila) y toma su primer carácter: así el Enter no queda pendiente para
     *                 un read de int o float que venga después. Una línea vacía se vuelve a leer.
     */
    private void leer(String destino) {
        switch(tipos.tipo(destino)) {
            case "float":
                instruccion("li $v0, 6");
                instruccion("syscall");
                instruccion("s.s $f0, " + direccion(destino));
                return;
            case "char":
                contadorChar++;
                String otra = "leer_char_" + contadorChar;
                etiqueta(otra);
                instruccion("addiu $sp, $sp, -64");    // espacio para la línea
                instruccion("move $a0, $sp");
                instruccion("li $a1, 64");
                instruccion("li $v0, 8");
                instruccion("syscall");
                instruccion("lb $v0, 0($sp)");         // el char es el primer carácter
                instruccion("addiu $sp, $sp, 64");
                instruccion("li $t0, 10");
                instruccion("beq $v0, $t0, " + otra);  // línea vacía: leer otra
                instruccion("sw $v0, " + direccion(destino));
                return;
            default:
                instruccion("li $v0, 5");
        }
        instruccion("syscall");
        instruccion("sw $v0, " + direccion(destino));
    }

    /**
     * Indica si un operando del TAC es float, según la inferencia de tipos.
     * @Entrada: temporal o variable.
     * @Salida: true si su tipo es float.
     */
    private boolean esFloat(String op) {
        return "float".equals(tipos.tipo(op));
    }

    /**
     * Operación con floats en el coprocesador 1: $f0 op $f1.
     * @Entrada: la instrucción BINARIA cuyos operandos son float.
     * @Restricciones: + - * / dejan un float (s.s); los relacionales dejan un bool 0/1 (sw).
     *                 Solo existen c.lt.s, c.le.s y c.eq.s: > y >= invierten los operandos
     *                 y != niega el resultado de c.eq.s.
     */
    private void binariaFloat(InstruccionTac i) {
        instruccion("l.s $f0, " + direccion(i.getOperando1()));
        instruccion("l.s $f1, " + direccion(i.getOperando2()));
        String operador = i.getOperador();
        
        switch (operador) {
            case "+":
            case "-":
            case "*":
            case "/":
                String op = operador.equals("+") ? "add.s" : operador.equals("-") ? "sub.s" : operador.equals("*") ? "mul.s" : "div.s";
                instruccion(op + " $f0, $f0, $f1");
                instruccion("s.s $f0, " + direccion(i.getDestino()));
                return;
            case "<":
                instruccion("c.lt.s $f0, $f1");
                break;
            case "<=":
                instruccion("c.le.s $f0, $f1");
                break;
            case ">":
                instruccion("c.lt.s $f1, $f0");
                break;
            case ">=":
                instruccion("c.le.s $f1, $f0");
                break;
            default:
                instruccion("c.eq.s $f0, $f1");
                break;
        }
        contadorFloat++;
        String fin = "cmp_fin_" + contadorFloat;
        boolean negar = operador.equals("!=");

        instruccion("li $t0, " + (negar ? 0 : 1));
        instruccion("bc1t " + fin);
        instruccion("li $t0, " + (negar ? 1 : 0));
        etiqueta(fin);
        instruccion("sw $t0, " + direccion(i.getDestino()));
    }
}
