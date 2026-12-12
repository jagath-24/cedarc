# CedarC

CedarC is a small C-like teaching compiler written in Java 17 with no external dependencies. It compiles a statically-typed language to bytecode and runs it on a stack VM. It ships with a dark sci-fi web UI for interactive use in the browser.

This project is not a C compiler. It is an educational tool for exploring compiler construction: lexing, parsing, type checking, bytecode generation, and VM execution in a single readable Java file.

---

## Table of Contents

1. [Language Reference](#language-reference)
2. [Web UI](#web-ui)
3. [Build & Run (CLI)](#build--run-cli)
4. [Web Server](#web-server)
5. [Examples](#examples)
6. [Bytecode Reference](#bytecode-reference)
7. [Project Structure](#project-structure)

---

## Language Reference

### Types

| Type     | Description                                      |
|----------|--------------------------------------------------|
| `int`    | Signed 32-bit integer. Arithmetic wraps (Java semantics). Division truncates toward zero; division by zero traps at runtime. |
| `bool`   | Boolean. Literals: `true`, `false`. Not interchangeable with `int`. |
| `void`   | Return type only. Cannot be used for variables or parameters. |
| `string` | Immutable string value. Supports concatenation with `+`, comparison with `==`/`!=`, and built-in functions. |

### Operators

| Category       | Operators                | Notes                                                |
|----------------|--------------------------|------------------------------------------------------|
| Arithmetic     | `+` `-` `*` `/` `%`     | Integer operands only, except `+` on two `string`s concatenates them. |
| Comparison     | `<` `<=` `>` `>=`        | Integer operands; produces `bool`.                   |
| Equality       | `==` `!=`                | Both operands must have the same scalar type.        |
| Logical        | `&&` `\|\|` `!`          | Boolean operands; `&&` and `\|\|` short-circuit.    |
| Unary          | `-` `+` `!`              | `-`/`+` on `int`; `!` on `bool`.                    |
| Assignment     | `=`                      | Expression; evaluates to the assigned value.         |
| String concat  | `+`                      | Both operands must be `string`.                      |

Operator precedence follows standard C-like rules (multiplicative > additive > comparison > equality > logical and > logical or > assignment).

### Control Flow

```c
if (condition) statement
if (condition) statement else statement

while (condition) statement

for (init; condition; step) statement
// Any of init, condition, step may be omitted.
// An omitted condition is treated as true.

return;           // void function
return expression; // non-void function
```

Conditions must have type `bool`. Integer values are not implicitly truthy.

### Functions

- Functions are defined at the top level only. No nested functions.
- `main` is the entry point. It must take no parameters and return `int` or `void`.
- Functions can call each other in any order (whole-program collection handles forward calls).
- Recursion is supported.
- Exact argument count and types are enforced at compile time.

### Arrays

- Declared as `int a[N]` where `N` is a positive integer literal.
- Only `int` element type is supported.
- Zero-initialized at declaration.
- Zero-based indexing. Every read and write checks `0 <= index < N`; a violation traps at runtime.
- Arrays cannot be passed as parameters, returned, or assigned as whole values.

### Declarations

- Variables may be declared anywhere in a block (not just at the top).
- Supported types for locals: `int`, `bool`, `string`.
- Optionally initialized at declaration: `int x = expression;`
- Lexical shadowing is allowed in nested scopes.
- Duplicate names within the same scope are rejected at compile time.
- Reading an uninitialized scalar variable (non-array, no initializer) traps at runtime.

### `print` Statement

```c
print(expression);
```

Prints the value of a scalar expression (`int`, `bool`, or `string`) to stdout, one value per line. `void` and array values are rejected at compile time.

### Built-in Call Expressions

| Call              | Return type | Description                                                      |
|-------------------|-------------|------------------------------------------------------------------|
| `readInt()`       | `int`       | Reads one line from stdin; parses it as a decimal integer.       |
| `readChar()`      | `int`       | Reads one line; returns the ASCII code of the first character.   |
| `readBool()`      | `bool`      | Reads one line; accepts `true` or `false` (case-insensitive).    |
| `readString()`    | `string`    | Reads one full line from stdin as a string.                      |
| `length(s)`       | `int`       | Returns the number of characters in string `s`.                  |
| `charAt(s, i)`    | `int`       | Returns the ASCII code of character at index `i` in string `s`. Bounds-checked. |
| `intToString(n)`  | `string`    | Converts integer `n` to its decimal string representation.       |
| `boolToString(b)` | `string`    | Converts `bool` `b` to `"true"` or `"false"`.                   |

### Unsupported Features

Pointers, structs, unions, enums, typedefs, globals, preprocessor directives (`#include`, `#define`, etc.), floating-point, `char` as a type, bitwise operators, `switch`, `goto`, `break`, `continue`, increment/decrement operators (`++`/`--`), and function pointers are all unsupported. The lexer rejects `#` with a diagnostic.

### EBNF Grammar

```ebnf
program       = { function } ;
function      = type, identifier, "(", [ parameters ], ")", block ;
parameters    = parameter, { ",", parameter } ;
parameter     = type, identifier ;
type          = "int" | "bool" | "void" | "string" ;
block         = "{", { declaration | statement }, "}" ;
declaration   = ("int" | "bool" | "string"), identifier,
                [ "[", integer, "]" ], [ "=", expression ], ";" ;
statement     = block | declaration | expression, ";" | "print", "(", expression, ")", ";"
              | "if", "(", expression, ")", statement, [ "else", statement ]
              | "while", "(", expression, ")", statement
              | "for", "(", [ expression ], ";", [ expression ], ";", [ expression ], ")", statement
              | "return", [ expression ], ";" | ";" ;
expression    = assignment ;
assignment    = logicOr, [ "=", assignment ] ;
logicOr       = logicAnd, { "||", logicAnd } ;
logicAnd      = equality, { "&&", equality } ;
equality      = comparison, { ("==" | "!="), comparison } ;
comparison    = additive, { ("<" | "<=" | ">" | ">="), additive } ;
additive      = multiplicative, { ("+" | "-"), multiplicative } ;
multiplicative= unary, { ("*" | "/" | "%"), unary } ;
unary         = ("!" | "-" | "+"), unary | postfix ;
postfix       = primary, { "[", expression, "]" } ;
primary       = integer | string_literal | "true" | "false" | identifier
              | identifier, "(", [ arguments ], ")" | "(", expression, ")" ;
arguments     = expression, { ",", expression } ;
string_literal = '"', { character | escape_sequence }, '"' ;
escape_sequence = "\n" | "\t" | "\\" | '\"' ;
```

Comments: `// line comment` and `/* block comment */`. Identifiers are ASCII letter or underscore, followed by letters, digits, or underscores. Integer literals are decimal. No implicit conversions.

---

## Web UI

The web UI is a dark sci-fi dashboard for writing, running, and inspecting CedarC programs in the browser.

**Features:**
- CodeMirror 5 editor with C syntax highlighting (Dracula theme)
- Three panels: code editor, STDIN input, output / bytecode
- Toolbar with:
  - **Run** — compiles and executes the current code
  - **Optimize** toggle — enables constant folding
  - **Bytecode** toggle — shows compiled bytecode below the output
  - **Max steps** — configures the VM instruction limit
  - **Presets** — loads a built-in example (factorial, arrays, loops, string demo)

**To start:**

```sh
# Bash
./server.sh

# PowerShell
.\server.ps1
```

Then open [http://localhost:8080](http://localhost:8080) in your browser.

---

## Build & Run (CLI)

**Requirements:** JDK 17 or later.

```sh
# Compile the compiler
javac -encoding UTF-8 -d build src/CedarC.java

# Run a source file
java -cp build CedarC examples/factorial.c

# Enable constant-folding optimizer
java -cp build CedarC --opt examples/factorial.c

# Dump compiled bytecode to stderr
java -cp build CedarC --bytecode examples/factorial.c

# Override the default 1,000,000 step limit
java -cp build CedarC --max-steps 5000000 examples/factorial.c

# Show usage
java -cp build CedarC --help

# Run all tests
./test.sh
```

The `./cedarc` wrapper script compiles the Java sources on demand before running.

```sh
./cedarc examples/factorial.c
./cedarc --opt examples/factorial.c
```

`./test.sh` runs all fixtures in `tests/cases/`. Valid programs run both optimized and unoptimized and compare against golden output files. Error fixtures verify that the compiler emits the expected diagnostic. The suite currently checks 89 golden output comparisons and 4 runtime safety traps.

---

## Web Server

```sh
./server.sh      # Bash
.\server.ps1    # PowerShell
```

The server compiles `src/CedarC.java` and `src/CedarCServer.java` into `build/`, then serves the web UI at `http://localhost:8080`.

### `/run` Endpoint

**POST** `/run` — compiles and runs CedarC source code.

Request body (JSON):

```json
{
  "source":   "int main() { print(42); return 0; }",
  "opt":      false,
  "bytecode": false,
  "maxSteps": 1000000,
  "input":    ""
}
```

Response (JSON):

```json
{
  "output":   "42\n",
  "bytecode": "",
  "error":    ""
}
```

One of `output` or `error` will be non-empty. `bytecode` is populated only when `bytecode: true`.

---

## Examples

### Recursive function (factorial)

```c
int fact(int n) {
    if (n <= 1) return 1;
    return n * fact(n - 1);
}

int main() {
    print(fact(6));
    return 0;
}
```

Output: `720`

### String operations

```c
int main() {
    string name = readString();       // read a line from stdin
    string msg = "Hello, " + name + "!";
    print(msg);
    print(length(msg));               // number of characters
    print(charAt(msg, 0));            // ASCII code of 'H' → 72
    print(intToString(42));           // "42"
    print(boolToString(true));        // "true"
    return 0;
}
```

### Reading integers and booleans

```c
int main() {
    int x = readInt();
    bool flag = readBool();
    if (flag) {
        print(x * 2);
    } else {
        print(x);
    }
    return 0;
}
```

STDIN example:
```
10
true
```
Output: `20`

### Arrays

```c
int main() {
    int a[5];
    int i = 0;
    for (i = 0; i < 5; i = i + 1) {
        a[i] = i * i;
    }
    i = 0;
    while (i < 5) {
        print(a[i]);
        i = i + 1;
    }
    return 0;
}
```

Output: `0`, `1`, `4`, `9`, `16` (one per line)

---

## Bytecode Reference

Each function compiles to a local-slot count and a flat list of instructions. The VM maintains a value stack and a call frame stack. All jumps use absolute instruction indices.

| Instruction           | Effect |
|-----------------------|--------|
| `CONST n`             | Push integer literal `n`. |
| `BOOL b`              | Push boolean literal `b`. |
| `STR_CONST s`         | Push string literal `s`. |
| `LOAD slot`           | Push the value of local slot `slot`. Traps if uninitialized. |
| `STORE slot`          | Pop the top value and write it to local slot `slot`. |
| `ANEW slot, len`      | Allocate a zero-initialized `int` array of length `len` and store it in slot `slot`. |
| `ALOAD slot`          | Pop index, push `array[index]`. Bounds-checked. |
| `ASTORE slot`         | Pop value, pop index, store `array[index] = value`. Bounds-checked. Leaves value on stack. |
| `POP`                 | Discard the top stack value. |
| `DUP`                 | Duplicate the top stack value. |
| `ADD SUB MUL DIV MOD` | Integer arithmetic. `DIV`/`MOD` trap on zero divisor. |
| `NEG`                 | Negate the top integer. |
| `NOT`                 | Logical NOT on the top boolean. |
| `EQ NE`               | Equality comparison (any matching scalar type); produces `bool`. |
| `LT LE GT GE`         | Integer ordering; produces `bool`. |
| `JMP target`          | Unconditional jump to instruction index `target`. |
| `JZ target`           | Pop boolean; jump to `target` if false. |
| `JNZ target`          | Pop boolean; jump to `target` if true. |
| `CALL name, argc`     | Pop `argc` arguments (right to left), call function `name`, push result (unless void). |
| `RET`                 | Return from void function. |
| `RETVAL`              | Pop top value and return it. |
| `PRINT`               | Pop and print the top scalar value to stdout. |
| `READ_INT`            | Read one line from stdin, parse as integer, push result. |
| `READ_CHAR`           | Read one line from stdin, push ASCII code of first character. |
| `READ_BOOL`           | Read one line from stdin (`true`/`false`), push boolean. |
| `READ_STRING`         | Read one full line from stdin, push as string. |
| `STR_CONCAT`          | Pop two strings, push their concatenation. |
| `STR_LENGTH`          | Pop string, push its length as integer. |
| `STR_CHAR_AT`         | Pop index (int) and string, push ASCII code of character at index. Bounds-checked. |
| `INT_TO_STR`          | Pop integer, push its decimal string representation. |
| `BOOL_TO_STR`         | Pop boolean, push `"true"` or `"false"`. |
| `NOP`                 | No operation. Used to preserve jump target offsets after constant folding. |

### Optimizer

The `--opt` flag enables a conservative constant-folding pass. It folds consecutive `CONST`/`BOOL` push pairs followed by an arithmetic or comparison opcode into a single `CONST`/`BOOL`, replacing the original three instructions with one result push and two `NOP`s. Jump offsets remain stable. Division and modulo by zero are never folded.

---

## Project Structure

```
src/CedarC.java         — Lexer, parser, type checker, bytecode compiler, and stack VM
src/CedarCServer.java   — Minimal HTTP server wrapping the compiler for the web UI
web/                    — Frontend (HTML, CSS, JS with CodeMirror)
  index.html            — Dashboard layout
  style.css             — Dark sci-fi stylesheet
  app.js                — Editor, toolbar, and /run API client
examples/               — Sample programs
  factorial.c
  arrays.c
  loops.c
tests/                  — Test fixtures
  cases/                — *.c source files with *.out (expected stdout) or *.err (expected error)
build/                  — Compiled .class files (gitignored)
server.sh               — Start the web server (Bash)
server.ps1              — Start the web server (PowerShell)
test.sh                 — Run the test suite
cedarc                  — CLI wrapper script (compiles on demand)
```

---

## Pipeline

```
Source → Lexer → Token stream → Recursive-descent parser → Typed AST
       → Semantic analysis (name resolution, type checking, arity, return)
       → [Optional constant folding]
       → Bytecode generator
       → Stack VM (with step limit, bounds checks, uninitialized-read checks)
       → stdout / runtime diagnostics
```

Compile errors report source line and column. Runtime errors identify the function name, line, and column where the fault occurred.
