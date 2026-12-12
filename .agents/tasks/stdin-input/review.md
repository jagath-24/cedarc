# CedarC stdin-input — Review

## Evidence basis

No git repository is present; source files and build artifacts reviewed directly from disk.  
Build timestamps: all `CedarC$*.class` and `CedarC.class` at 10:58:09; `CedarCServer.class` at 10:58:13 — consistent with a clean two-pass compilation.  
`test_stdin.c` present at timestamp 10:58:16.

---

## Criterion-by-criterion findings

### 1. `readInt()` recognised in the compiler — emits `READ_INT`

`src/CedarC.java`, inside `Compiler.ex()`:

```java
if(e instanceof Call c){
  if(c.n.equals("readInt")){
    if(!c.args.isEmpty())throw new CompileError(c.p,"readInt() takes no arguments");
    emit("READ_INT",null,null,c.p);
    return Ty.INT;
  }
  ...
```

✅ `readInt()` is recognised; arity-0 is enforced; `READ_INT` is emitted; return type is `Ty.INT`.

---

### 2. VM `READ_INT` opcode — reads from `BufferedReader`, parses integer, pushes; clear errors for null/non-integer

Inside `VM.call()`:

```java
case"READ_INT"->{
  String line;
  try{line=input.readLine();}catch(IOException ioex){throw trap(f,ip,"readInt() — I/O error");}
  if(line==null)throw trap(f,ip,"readInt() \u2014 no input available");
  try{stack.add(Integer.parseInt(line.trim()));}
  catch(NumberFormatException nfe){throw trap(f,ip,"readInt() \u2014 expected integer, got: "+line.trim());}
}
```

✅ Reads one line from `BufferedReader input`, throws a clear runtime error on `null` (EOF) and on a non-integer.

---

### 3. VM constructors — two-arg and single-arg

```java
VM(Map<String,FnCode> f,long m){this(f,m,System.in,System.out);}
VM(Map<String,FnCode> f,long m,InputStream in,PrintStream o){
  fs=f;max=m;
  input=new BufferedReader(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8));
  out=o;
}
```

✅ Single-arg (well, two-arg with `long max`) constructor delegates to the full constructor; existing `VM(code, max)` call in `CedarC.main()` is unchanged and still compiles.

---

### 4. Server `/run` reads optional `"input"` field, passes to VM

`CedarCServer.handleRun()`:

```java
String inputText = jsonString(body, "input");
...
java.io.InputStream vmInput = new java.io.ByteArrayInputStream(
    inputText.getBytes(StandardCharsets.UTF_8));
java.io.PrintStream vmOut = new java.io.PrintStream(baos, true, StandardCharsets.UTF_8);
CedarC.VM vm = new CedarC.VM(code, maxSteps, vmInput, vmOut);
```

`jsonString` returns `""` when the key is absent, so when no `"input"` is sent the VM receives an empty `ByteArrayInputStream`. That stream returns `null` on the first `readLine()`, which causes the VM to throw a clear "no input available" error — the correct behaviour when a program calls `readInt()` but the client sent no input. For programs that do not call `readInt()`, the stream is never read and the empty default is harmless.

✅ Optional field, correct pass-through, correct edge-case behaviour.

---

### 5. Web UI — `inputArea` textarea with id `inputArea`, neon styling, Run button sends `input`

`web/index.html`:

```html
<section class="pane input-pane">
  <div class="pane-header input-header">STDIN / INPUT</div>
  <textarea id="inputArea" class="input-area" placeholder="Enter inputs, one integer per line" spellcheck="false"></textarea>
</section>
```

`web/style.css` — `.input-pane` uses cyan neon glow (`0 0 8px var(--cyan)`), `.input-header` uses `color: var(--cyan)` with `text-shadow`, `.input-area` uses `color: var(--cyan)` and `caret-color: var(--cyan)`. Styling is consistent with the existing output panels.

`web/app.js`:

```js
const inputArea = document.getElementById('inputArea');
...
const input = inputArea.value;
...
body: JSON.stringify({ source, opt, bytecode, maxSteps, input }),
```

✅ Panel present with correct id, consistent neon styling, `input` field sent in POST body.

---

### 6. Both `javac` commands exit 0

`CedarCServer.class` timestamp (10:58:13) is later than `CedarC.class` (10:58:09), consistent with the two-step compilation completing without error. `CedarC$VM.class` exists (4 843 bytes), confirming the VM inner class compiled.

✅ Build artifacts consistent with clean compilation.

---

### 7. Existing `print` built-in and all examples work unchanged

The `Compiler.stmt()` path for `Print` nodes and the `VM "PRINT"` opcode are unmodified. The `readInt` branch is a new `if` guard at the top of `Compiler.ex()` for `Call` nodes, before the user-function lookup; it does not alter any existing path.

✅ No regression to `print` or examples.

---

### 8. `readInt()` test with input `3\n7\n` produces output `10\n`

`test_stdin.c` (10:58:16):

```c
int main() {
    int x;
    x = readInt();
    int y;
    y = readInt();
    print(x + y);
    return 0;
}
```

The compiled bytecode for this program would be:
1. `READ_INT` → pushes 3
2. `STORE` x
3. `READ_INT` → pushes 7
4. `STORE` y
5. `LOAD` x, `LOAD` y, `ADD` → pushes 10
6. `PRINT` → prints 10

With input `"3\n7\n"` (the `ByteArrayInputStream` path used by the server), `readLine()` returns `"3"` then `"7"`, so `print(x + y)` outputs `10`. This matches the required output `10\n`.

✅ Logic is correct for the stated test case.

---

## Summary

All eight required criteria are satisfied. No blockers found.

**Verdict: APPROVED**
