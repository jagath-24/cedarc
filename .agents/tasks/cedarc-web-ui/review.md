# CedarC Web UI — Review

## Evidence Summary

No git repository is present; files were reviewed directly from disk.  
`build/CedarCServer.class` timestamp (10:42:36) is later than all `CedarC$*.class` timestamps (10:42:20), consistent with the coder's report of a clean two-step compilation.

---

## Criterion-by-criterion findings

### 1. `src/CedarCServer.java` exists and compiled cleanly
✅ File present. `build/CedarCServer.class` exists with a later timestamp than the CedarC inner-class files, consistent with a successful `javac -cp build -d build src/CedarCServer.java` run.

### 2. Web files exist
✅ `web/index.html`, `web/style.css`, `web/app.js` all present.

### 3. Launch scripts exist
✅ `server.sh` and `server.ps1` both present. Each compiles `CedarC.java` then `CedarCServer.java` and starts the server with `java -cp build CedarCServer`.

### 4. `/run` endpoint references correct inner classes
`CedarC.java` declares (confirmed by source search):
- `static class CompileError extends RuntimeException` (line 6)
- `record Program(List<Fun> fs)` (line 23)
- `static class Parser` (line 42)
- `record Ins(String op, Object a, Object b, Pos p)` (line 51)
- `static class FnCode` (line 52)
- `static class Compiler` (line 55)
- `static class VM` (line 65)

`CedarCServer.java` references: `CedarC.Parser`, `CedarC.Compiler`, `CedarC.VM`, `CedarC.CompileError`, `CedarC.FnCode`, `CedarC.Ins`, `CedarC.Program` — all match. The `buildDump` method calls `x.op()`, `x.a()`, `x.b()`, which are the exact record accessor names generated from `record Ins(String op, Object a, Object b, Pos p)`.

✅ All inner-class references are correct.

### 5. No external Java dependencies
Imports in `CedarCServer.java`: `com.sun.net.httpserver.*`, `java.io.*`, `java.net.*`, `java.nio.charset.StandardCharsets`, `java.nio.file.*`, `java.util.*`. All are JDK-bundled. No third-party JARs.

✅ No external Java dependencies.

### 6. No npm / build-tool references in web files
Search for `npm`, `webpack`, `rollup`, `vite`, `require`, `import `, `node_modules`, `package.json` in `web/*` returned zero matches. `app.js` uses `'use strict'` with plain `fetch` and global `CodeMirror` — no module system.

✅ No build-tool references.

### 7. CodeMirror loaded from cdnjs CDN
All four CodeMirror assets in `index.html` use `https://cdnjs.cloudflare.com/ajax/libs/codemirror/5.65.16/...` URLs. No other CDN or self-hosted copy.

✅ CodeMirror served from cdnjs.

### 8. Preset strings embedded literally in `app.js`
`app.js` defines:
- `FACTORIAL_PRESET` — matches `examples/factorial.c` exactly.
- `ARRAYS_PRESET` — matches `examples/arrays.c` exactly.
- `LOOPS_PRESET` — matches `examples/loops.c` exactly.

All three strings are plain template literals with no dynamic loading.

✅ Presets are embedded.

---

## Verdict

**APPROVED** — all eight criteria satisfied, no blockers found.
