# Proyecto #3 - Generación de Código Destino (MIPS)

**Curso:** Compiladores e Intérpretes GR 60  
**Profesor:** Allan Rodríguez Dávila  
**Institución:** Instituto Tecnológico de Costa Rica  
**Semestre:** II Semestre, 2026  

**Integrantes:**
- Angelo Piedra Castro - 2024101262
- Elian Trejos Quirós - 2024143262

La documentación completa (manual de usuario, pruebas con capturas, descripción del problema, librerías, análisis de resultados y algoritmos) está en `documentacion/Documentacion_Proyecto_3.docx`.

---

## Descripción

Un grupo de desarrolladores quiere crear un lenguaje imperativo ligero para configurar chips de sistemas empotrados. En los Proyectos 1 y 2 se construyó el front-end del compilador: análisis léxico (JFlex), sintáctico (CUP), semántico y generación de código intermedio de tres direcciones.

El Proyecto 3 agrega la última fase: **la generación de código destino en MIPS**. A partir del código de tres direcciones, el compilador escribe un programa MIPS que hace lo mismo que el programa fuente y que se ejecuta en QtSpim.

Además, se conservan y corrigen los Proyectos 1 y 2, se indica si el archivo puede ser generado considerando gramática, sintaxis y semántica, y los errores léxicos, sintácticos y semánticos se manejan con recuperación en modo pánico.

---

## Requisitos

| Herramienta | Versión | Notas |
|---|---|---|
| JDK | 17 o superior | `java -version` y `javac -version` deben mostrar la misma versión |
| JFlex | 1.9.1 (`jflex-full-1.9.1.jar`) | Incluido en `programa/lib/` |
| CUP | 11b (`java-cup-11b.jar`, `java-cup-11b-runtime.jar`) | Incluidos en `programa/lib/` |
| QtSpim | 9.1.24 | Para ejecutar el `.asm` generado |
| Sistema operativo | Windows | `build.bat` y `run.bat` son scripts de Windows |

No hace falta descargar ninguna librería. Los archivos fuente deben estar guardados en UTF-8, porque el lenguaje usa símbolos Unicode (`Ͱ`, `»`, `є:`, `λ`, etc.).

---

## Estructura del proyecto

```
info.txt
documentacion/
└── Documentacion_Proyecto_3.docx
programa/
├── lib/            jflex-full-1.9.1.jar, java-cup-11b.jar, java-cup-11b-runtime.jar
├── spec/           Lexer.flex, Parser.cup
├── src/compilador/
│   ├── Main.java, ErrorReporter.java, TokenReporter.java, ReportingLexer.java
│   ├── atributos/  Expr, Codigo, Bloque, Rama
│   ├── simbolos/   Simbolo, TablaSimbolos, GestorTablas, ReporteSimbolos
│   ├── semantico/  Semantico
│   ├── tac/        GeneradorTAC
│   ├── mips/       LectorTac, InstruccionTac, ProgramaTac, FuncionTac,
│   │               InferenciaTipos, MarcoActivacion, SeccionDatos, GeneradorMIPS
│   └── generated/  Lexer, Parser, sym  (los genera build.bat)
├── tests/          archivos de prueba (.txt)
├── salida/         reportes y .asm generados al ejecutar
├── bitacora.txt
├── build.bat
└── run.bat
```

---

## Compilación

Desde la raíz del proyecto:

```powershell
cd .\programa\
.\build.bat
```

El script genera `Parser.java` y `sym.java` con CUP, genera `Lexer.java` con JFlex y compila todo el código Java en la carpeta `bin`. Si todo sale bien termina con `Compilacion exitosa`.

## Ejecución

Desde la carpeta `programa`:

```powershell
.\run.bat tests\programa_prueba.txt
```

El código MIPS se guarda en `programa/salida/<nombre>.asm`, con el mismo nombre del archivo fuente. Para elegir otra ruta u otro nombre, se agrega como segundo argumento:

```powershell
.\run.bat tests\programa_prueba.txt destino.asm
```

### Salidas generadas

Para un archivo `<nombre>.txt` se generan en `programa/salida/`:

| Archivo | Contenido |
|---|---|
| `<nombre>_tokens.txt` | Todos los tokens: línea, columna, token, lexema, tabla de símbolos y la información almacenada |
| `<nombre>_simbolos.txt` | Una tabla de símbolos por alcance, más la tabla de constantes y la de palabras reservadas |
| `<nombre>_errores.txt` | Los errores léxicos, sintácticos y semánticos, ordenados por línea y columna |
| `<nombre>_tac.txt` | El código intermedio de tres direcciones. Solo si no hay errores |
| `<nombre>.asm` | El código MIPS para QtSpim. Solo si no hay errores |

En la consola se imprime el veredicto:

- Sin errores: `El archivo se pudo ser generado con éxito`, con la ruta de los reportes, el código intermedio y el código MIPS.
- Con errores: `El archivo no puede ser generado por la gramática` y el total de errores.

### Ejecución en QtSpim

1. **File → Reinitialize and Load File** y elegir el `.asm` generado.
2. **Simulator → Run/Continue** (F5).
3. La salida y los `read` se usan en la ventana **Console**.

QtSpim muestra los float con 8 decimales (`3.25` aparece como `3.25000000`).

---

## Uso del lenguaje

| Elemento | Símbolo | Elemento | Símbolo |
|---|---|---|---|
| Bloque | `¿: … :?` | Asignación | `Ͱ` |
| Paréntesis | `є: … :э` | Fin de sentencia | `»` |
| Índice / operando relacional | `ʃ: … :ʅ` | Y / O / Negación | `λ` / `θ` / `Σ` |
| Comentario de línea | `\|` | Comentario de bloque | `¡ … !` |
| Declaración | `val <tipo> <id>` | Potencia / módulo | `pot` / `mod` |

Ejemplo de programa válido (con 4 como entrada imprime 13 y 2.0):

```
val float notas ʃ: 3 :ʅ Ͱ ¿: 1.5, 2.0, 3.5 :? »

int suma є: int a, int b :э ¿:
    return a + b »
:?

void principal є: :э ¿:
    val int x Ͱ 0 »
    val int y Ͱ 0 »
    read є: x :э »
    y Ͱ suma є: x + 1, x * 2 :э »
    notas ʃ: 0 :ʅ Ͱ 4.5 »
    write є: y :э »
    write є: notas ʃ: 1 :ʅ :э »
:?
```

---

## Pruebas

Los casos están en `programa/tests/`:

| Archivo | Qué prueba |
|---|---|
| `programa_prueba.txt` | Programa completo (sistema de notas con menú): globales, arreglos, funciones, if/elif/else, while, read y write |
| `t_funciones.txt` | Recursión (factorial y Fibonacci), llamadas anidadas y una función de 6 parámetros |
| `t_arreglos.txt` | Arreglos globales y locales, índices calculados y un arreglo local en una función recursiva |
| `t_float.txt` | Operaciones y comparaciones float, arreglo float, parámetros y retorno float |
| `t_es.txt` | `write` de int, float, bool y string, y `read` de int, float y char |
| `error_lexico.txt` | Caracteres que no pertenecen al lenguaje: 4 errores léxicos |
| `error_sintactico.txt` | Una sentencia sin `»`: 1 error sintáctico |
| `error_semantico.txt` | Una variable no declarada: 1 error semántico |
| `error_division.txt` | `/` solo con float y `//` solo con int: 4 errores semánticos |
| `error_inicializacion.txt` | Variables usadas sin inicializar: 4 errores semánticos |
| `error_redeclaracion.txt` | Nombres repetidos en el mismo alcance o en un alcance externo: 9 errores semánticos |

Con errores no se generan `_tac.txt` ni `.asm`. Las capturas de cada ejecución están en la sección 2 de la documentación.

---

## Diseño del generador MIPS

La generación empieza después del análisis y solo si el archivo no tiene errores. Se traducen las mismas líneas que se escriben en `_tac.txt`:

```
código de tres direcciones
   │
   ▼
LectorTac         clasifica cada línea
ProgramaTac       separa el código global de las funciones
InferenciaTipos   deduce el tipo de cada temporal
GeneradorMIPS     arma el .data y el .text (con MarcoActivacion y SeccionDatos)
   │
   ▼
salida/<nombre>.asm
```

| Clase | Responsabilidad |
|---|---|
| `mips.LectorTac` | Reconoce cada línea del TAC por su forma y la separa en sus partes |
| `mips.InstruccionTac` | Una línea del TAC ya clasificada |
| `mips.ProgramaTac`, `mips.FuncionTac` | El TAC separado en código global y funciones |
| `mips.InferenciaTipos` | El tipo de cada temporal, para elegir entre `add` y `add.s` o el syscall de `write` |
| `mips.SeccionDatos` | El `.data`: globales con prefijo `g_` y literales float y string |
| `mips.MarcoActivacion` | La casilla de cada parámetro, local y temporal respecto a `$fp` |
| `mips.GeneradorMIPS` | La traducción de cada instrucción, el prólogo y el epílogo de las funciones y `main` |

Puntos principales:

- **Memoria:** las globales están en `.data` y empiezan en 0. Cada función tiene un marco en la pila con `$fp` como base; las locales también empiezan en 0.
- **Llamadas:** los argumentos 1 a 4 van en `$a0` a `$a3` y los demás en la pila; el resultado vuelve en `$v0`. Cada función guarda `$ra` y `$fp`, así que la recursión funciona.
- **Floats:** se usan los registros `$f` del coprocesador 1 (`add.s`, `c.lt.s`, etc.).
- **Arreglos:** la dirección de un elemento es la base más el índice por 4.
- **read y write:** un syscall distinto según el tipo. El char se lee como una línea completa para que el Enter no afecte al siguiente `read`.

El detalle de cada algoritmo está en la sección 6 de la documentación.

---

## Librerías usadas

| Librería | Uso |
|---|---|
| JFlex 1.9.1 (`jflex-full-1.9.1.jar`) | Genera el analizador léxico a partir de `Lexer.flex`. Solo se usa al compilar |
| CUP 11b (`java-cup-11b.jar`) | Genera el analizador sintáctico a partir de `Parser.cup`. Solo se usa al compilar |
| CUP runtime (`java-cup-11b-runtime.jar`) | Clases que necesita el parser al ejecutarse |
| `java.io`, `java.nio.file`, `java.nio.charset` | Lectura del fuente y escritura de los reportes y del `.asm` en UTF-8 |
| `java.text.Normalizer` | Quita las tildes de los strings del `.asm`, porque la consola de QtSpim no las muestra |
| `java.util` | Listas y mapas |

No se usa ninguna otra librería externa.

---

## Análisis de resultados

**Objetivos alcanzados:**

- Se conservan los Proyectos 1 y 2, con correcciones en la semántica (redeclaración en un alcance externo, variables sin inicializar, `/` solo con float, exponente literal negativo en `pot`) y en el código intermedio.
- Generación de MIPS a partir del código intermedio del compilador, en un `.asm` con el mismo nombre del fuente y con destino opcional.
- El código generado corre en QtSpim con globales, locales, arreglos, los tipos int, float, char, bool y string, todas las operaciones, if/elif/else, while, for, break, funciones con cualquier cantidad de parámetros, recursión, read y write.
- Documentación interna (entradas, salidas, restricciones y objetivo) en las clases y métodos.

**Objetivos no alcanzados:**

- Puntos extra de clases: no se implementaron.

**Limitaciones conocidas** (compilan sin errores, pero al ejecutarse se comportan como MIPS):

- División o `mod` entre 0 no da error.
- `+` y `-` se detienen con overflow; `*` da la vuelta sin avisar.
- Los índices fuera de rango no se revisan.
- `pot` con un exponente negativo calculado al ejecutar da 1.

---

## Bitácora

La bitácora autogenerada con `git log` (commit, autor, coautores, fecha y mensaje) está en `programa/bitacora.txt`.

Repositorio: https://github.com/StevenXoFk/PY03-Generacion-de-Codigo-Destino
