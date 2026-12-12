# CedarC — a small C-like compiler in Java

CedarC is a teaching compiler for a deliberately small, statically typed C-like language. It is **not** a C compiler. It uses Java 17 with no external dependencies.

## Language definition

Source files contain function definitions only; executable work begins in `int main()`. Types are `int`, `bool`, and `void` (void is return-only). `true` and `false` are boolean literals. Integer arithmetic is signed 32-bit with Java wrapping behavior; division truncates toward zero and division by zero traps. Conditions must be `bool`; integer values are not implicitly truthy. `&&` and `||` short-circuit. Equality compares values of identical types; ordering and arithmetic accept integers. Assignment is an expression and evaluates to the assigned value. `print(expr);` is a built-in statement, emitting one value per line.

Arrays are fixed-size local variables declared `int a[constant-positive-integer];`. They are zero-initialized. Indices are zero-based and every read/write checks `0 <= index < length`; violations produce a runtime diagnostic. Arrays cannot be parameters, returned, assigned as whole values, or nested. Array initializer syntax is omitted. Locals are declared at the beginning or middle of blocks and are uninitialized except arrays; reading an uninitialized scalar is a runtime error. Lexical shadowing is allowed in nested scopes but duplicate names in one scope are rejected. Functions have prototypes via definitions only; a function can be called recursively or forward-declared implicitly by whole-program function collection, but every call must resolve to a definition.

### EBNF

```ebnf
program       = { function } ;
function      = type, identifier, "(", [ parameters ], ")", block ;
parameters    = parameter, { ",", parameter } ;
parameter     = type, identifier ;
type          = "int" | "bool" | "void" ;
block         = "{", { declaration | statement }, "}" ;
declaration   = ("int" | "bool"), identifier,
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
postfix       = primary, [ "[", expression, "]" ] ;
primary       = integer | "true" | "false" | identifier
              | identifier, "(", [ arguments ], ")" | "(", expression, ")" ;
arguments     = expression, { ",", expression } ;
```

Comments are `// ...` and `/* ... */`. Identifiers are ASCII letters/underscore followed by letters, digits, or underscores. Integer literals are decimal. No implicit declarations or implicit conversions are supported.

### Feature matrix

| Feature | Status | Rule |
|---|---|---|
| 32-bit integer, bool, void return | Supported | No implicit int/bool conversion |
| Declarations, assignment, lexical scopes | Supported | Duplicate in same scope rejected |
| Arithmetic/comparison/logical operators | Supported | Standard C-like precedence; logical operators short-circuit |
| Functions, calls, recursion, return | Supported | Exact argument and return types |
| if/else, while, for | Supported | Boolean conditions; no break/continue |
| Fixed local integer arrays | Supported | Positive constant length, zero initialized, checked bounds |
| print | Supported | One scalar value per line |
| pointers, structs/unions, enums | Unsupported | No address or aggregate types |
| preprocessor, includes, macros | Unsupported | `#` rejected by lexer |
| floating point, strings, chars | Unsupported | No floating-point or string types/literals |
| globals, typedef, casts, function pointers | Unsupported | Function definitions only at top level |
| increments, bitwise ops, switch, goto | Unsupported | Must use supported expressions/statements |

## Pipeline

```mermaid
flowchart LR
 S[Source] --> L[Lexer + locations] --> P[Recursive-descent parser]
 P --> A[Typed AST] --> Y[Symbol scopes + semantic checks]
 Y --> O[Optional constant folding] --> G[Bytecode generator]
 G --> V[Stack VM + execution limits] --> R[stdout / diagnostics]
```

Semantic analysis performs name resolution, type checking, duplicate declaration checks, function arity checks, and return validation. Runtime checks cover uninitialized locals, invalid array accesses, stack faults, bad jumps, division by zero, and instruction limits. The optional optimizer folds only side-effect-free literal expressions and preserves trap behavior by not folding division/modulo by zero.

## Bytecode reference

Each function has a local-slot count and instruction sequence. The VM uses a value stack and call frames.

| Instruction | Effect |
|---|---|
| `CONST n` | Push integer; `BOOL b` pushes boolean |
| `LOAD slot` / `STORE slot` | Read/write local slot (`STORE` consumes value) |
| `ARRAY_NEW slot,len` | Allocate zeroed local array |
| `ALOAD` / `ASTORE` | Consume array,index (and value for store); checked access |
| `POP` / `DUP` | Discard / duplicate top value |
| `ADD SUB MUL DIV MOD NEG NOT` | Integer arithmetic / unary operations |
| `EQ NE LT LE GT GE` | Typed equality / integer ordering |
| `JMP target`, `JZ target` | Absolute instruction jump; `JZ` consumes condition |
| `JNZ target` | Jump when popped condition is true |
| `CALL name,argc` | Invoke function; arguments consumed, result pushed unless void |
| `RET` / `RETVAL` | Return void / value |
| `PRINT` | Pop and print scalar |
| `NOP` | No operation; used to preserve jump offsets after folding |

The compiler emits explicit short-circuit branches for `&&`/`||`; booleans are represented as boolean VM values, distinct from integers.

## Build, test, run

```sh
./test.sh
./cedarc examples/factorial.c
./cedarc --opt examples/factorial.c
java -cp build CedarC --help
```

`./cedarc` compiles Java sources on demand. CLI options: `--opt` enables conservative constant folding of literal arithmetic/comparison instructions; folded slots become `NOP`, so jump targets remain stable. Division/modulo by zero is never folded and still traps at runtime. `--max-steps N` overrides the default 1,000,000 instruction limit. `./test.sh` runs 53 source fixtures; valid fixtures run both optimized and unoptimized and compare golden output, while error fixtures verify diagnostic wording. It also tests runtime bounds, division, uninitialized-local, and execution-limit traps. The verified suite currently reports 89 golden checks and 4 runtime safety checks. Tests are self-contained and require only a JDK 17+.

## Examples

See `examples/factorial.c` (recursive function), `examples/arrays.c` (checked indexing), and `examples/loops.c` (for/while).

## Diagnostics and limitations

Compile-time errors include source line and column with a specific message. Runtime errors identify the function/instruction location when possible. This project is an educational subset, not ABI-compatible with C and does not emit native machine code. Definite assignment is checked dynamically. The implementation intentionally omits preprocessing, external libraries, globals, pointers, floating-point, strings, and advanced C declarators.
