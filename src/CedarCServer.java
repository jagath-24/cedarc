import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class CedarCServer {

    private static final String WEB_ROOT =
        Path.of(System.getProperty("user.dir"), "web").toAbsolutePath().toString();

    public static void main(String[] args) throws Exception {
        int port = 8080;
        for (int i = 0; i < args.length; i++) {
            if ("--port".equals(args[i]) && i + 1 < args.length) {
                port = Integer.parseInt(args[++i]);
            }
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/run", CedarCServer::handleRun);
        server.createContext("/",    CedarCServer::handleStatic);
        server.setExecutor(null);
        System.out.println("CedarC server listening on http://localhost:" + port);
        server.start();
    }

    // ── /run ─────────────────────────────────────────────────────────────────

    static void handleRun(HttpExchange ex) throws IOException {
        addCors(ex);
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendJson(ex, 405, "{\"success\":false,\"output\":\"\",\"error\":\"Method not allowed\"}");
            return;
        }

        String body;
        try (InputStream is = ex.getRequestBody()) {
            body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        // Simple JSON parsing – avoids pulling in a JSON library
        String source   = jsonString(body, "source");
        boolean opt      = jsonBool(body, "opt");
        boolean bytecode = jsonBool(body, "bytecode");
        Long maxStepsRaw = jsonLong(body, "maxSteps");
        long maxSteps    = (maxStepsRaw == null) ? 1_000_000L : maxStepsRaw;
        String inputText = jsonString(body, "input");

        String outputText = "";
        String errorText  = "";
        boolean success   = false;
        String bytecodeDump = "";

        try {
            CedarC.Program ast = new CedarC.Parser(source).parse();
            Map<String, CedarC.FnCode> code = new CedarC.Compiler(ast, opt).compile();

            if (bytecode) {
                bytecodeDump = buildDump(code);
            }

            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            java.io.InputStream vmInput = new java.io.ByteArrayInputStream(
                inputText.getBytes(StandardCharsets.UTF_8));
            java.io.PrintStream vmOut = new java.io.PrintStream(baos, true, StandardCharsets.UTF_8);
            CedarC.VM vm = new CedarC.VM(code, maxSteps, vmInput, vmOut);
            vm.run();
            outputText = baos.toString(StandardCharsets.UTF_8);
            success = true;
        } catch (CedarC.CompileError e) {
            errorText = e.toString();
        } catch (Exception e) {
            errorText = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        }

        // Build JSON response manually
        String json = "{"
            + "\"success\":" + success + ","
            + "\"output\":" + jsonEscape(outputText) + ","
            + "\"bytecode\":" + jsonEscape(bytecodeDump) + ","
            + "\"error\":"  + jsonEscape(errorText)
            + "}";

        sendJson(ex, 200, json);
    }

    /** Build a bytecode dump string without touching System.err. */
    static String buildDump(Map<String, CedarC.FnCode> code) {
        StringBuilder sb = new StringBuilder();
        for (CedarC.FnCode f : code.values()) {
            sb.append("function ").append(f.name).append(" locals=").append(f.slots).append('\n');
            List<CedarC.Ins> instructions = f.code;
            for (int i = 0; i < instructions.size(); i++) {
                CedarC.Ins x = instructions.get(i);
                // CedarC.Ins is a record; use record accessor methods
                sb.append(String.format("  %04d %-8s %s %s%n",
                    i, x.op(),
                    x.a() == null ? "" : x.a(),
                    x.b() == null ? "" : x.b()));
            }
        }
        return sb.toString();
    }

    // ── Static file server ────────────────────────────────────────────────────

    static void handleStatic(HttpExchange ex) throws IOException {
        addCors(ex);
        String uriPath = ex.getRequestURI().getPath();
        if ("/".equals(uriPath)) uriPath = "/index.html";

        // Prevent path traversal
        Path root = Path.of(WEB_ROOT).normalize();
        Path file = root.resolve(uriPath.substring(1)).normalize();
        if (!file.startsWith(root)) {
            ex.sendResponseHeaders(403, -1);
            return;
        }

        if (!Files.exists(file) || !Files.isRegularFile(file)) {
            byte[] body = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().set("Content-Type", "text/plain");
            ex.sendResponseHeaders(404, body.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(body); }
            return;
        }

        String mime = mimeFor(file.getFileName().toString());
        byte[] data = Files.readAllBytes(file);
        ex.getResponseHeaders().set("Content-Type", mime);
        ex.sendResponseHeaders(200, data.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(data); }
    }

    static String mimeFor(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css"))  return "text/css; charset=utf-8";
        if (name.endsWith(".js"))   return "application/javascript; charset=utf-8";
        if (name.endsWith(".json")) return "application/json";
        if (name.endsWith(".png"))  return "image/png";
        if (name.endsWith(".svg"))  return "image/svg+xml";
        return "application/octet-stream";
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    static void addCors(HttpExchange ex) {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }

    static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] data = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, data.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(data); }
    }

    // Minimal JSON value extractor – handles the specific shape we expect
    static String jsonString(String json, String key) {
        String pattern = "\"" + key + "\"";
        int ki = json.indexOf(pattern);
        if (ki < 0) return "";
        int colon = json.indexOf(':', ki + pattern.length());
        if (colon < 0) return "";
        int start = json.indexOf('"', colon + 1);
        if (start < 0) return "";
        StringBuilder sb = new StringBuilder();
        int i = start + 1;
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '\\' && i + 1 < json.length()) {
                char esc = json.charAt(++i);
                switch (esc) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    default  -> { sb.append('\\'); sb.append(esc); }
                }
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
            i++;
        }
        return sb.toString();
    }

    static boolean jsonBool(String json, String key) {
        String pattern = "\"" + key + "\"";
        int ki = json.indexOf(pattern);
        if (ki < 0) return false;
        int colon = json.indexOf(':', ki + pattern.length());
        if (colon < 0) return false;
        // skip whitespace
        int i = colon + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        return json.startsWith("true", i);
    }

    static Long jsonLong(String json, String key) {
        String pattern = "\"" + key + "\"";
        int ki = json.indexOf(pattern);
        if (ki < 0) return null;
        int colon = json.indexOf(':', ki + pattern.length());
        if (colon < 0) return null;
        int i = colon + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;
        if (json.startsWith("null", i)) return null;
        int start = i;
        while (i < json.length() && (Character.isDigit(json.charAt(i)) || json.charAt(i) == '-')) i++;
        String num = json.substring(start, i).trim();
        if (num.isEmpty()) return null;
        try { return Long.parseLong(num); } catch (NumberFormatException e) { return null; }
    }

    static String jsonEscape(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default   -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
