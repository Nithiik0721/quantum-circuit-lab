import com.sun.net.httpserver.*;
import java.awt.Desktop;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class Studio {
    static final Map<String,String> ASSETS = Map.of("/", "index.html", "/studio.css", "studio.css", "/studio.js", "studio.js");
    public static void main(String[] args) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 16);
        server.createContext("/", Studio::handle);
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
        System.out.println("Quantum Circuit Lab: " + url + "\nPress Control-C to stop.");
        if (Arrays.asList(args).contains("--open")) {
            try { Desktop.getDesktop().browse(URI.create(url)); }
            catch (Exception e) { System.out.println("Open the URL above in your browser."); }
        }
    }

    static void handle(HttpExchange ex) throws IOException {
        try (ex) {
            var uri = ex.getRequestURI();
            String expectedHost = "127.0.0.1:" + ex.getLocalAddress().getPort();
            if (!expectedHost.equals(ex.getRequestHeaders().getFirst("Host"))) {
                send(ex, 403, "text/plain", "Invalid host"); return;
            }
            if (!ex.getRequestMethod().equals("GET")) {
                send(ex, 405, "text/plain", "Use GET"); return;
            }
            if (uri.getPath().equals("/api/run")) {
                try { send(ex, 200, "application/json", simulate(uri.getRawQuery())); }
                catch (IllegalArgumentException e) { send(ex, 400, "text/plain", "Check wire, gate, shot and seed values."); }
                return;
            }
            String asset = ASSETS.get(uri.getPath());
            if (asset == null) { send(ex, 404, "text/plain", "Unknown route"); return; }
            String mime = asset.endsWith(".js") ? "text/javascript" : asset.endsWith(".css") ? "text/css" : "text/html";
            send(ex, 200, mime, Files.readString(Path.of("web", asset)));
        }
    }
    static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
    }

    static String simulate(String query) {
        if (query == null || query.length() > 8192) throw new IllegalArgumentException();
        Map<String,String> params = new HashMap<>();
        for (String field : query.split("&")) {
            String[] kv = field.split("=", 2);
            if (kv.length != 2) throw new IllegalArgumentException();
            params.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        int wires = Integer.parseInt(params.get("wires"));
        int shots = Integer.parseInt(params.get("shots"));
        long seed = Long.parseLong(params.get("seed"));
        if (wires < 1 || wires > 8 || shots < 1 || shots > 65536) throw new IllegalArgumentException();
        var circuit = new Quantum.Circuit(wires);
        String sequence = params.getOrDefault("gates", "");
        if (!sequence.isBlank()) {
            String[] gates = sequence.strip().split("\\s*;\\s*");
            if (gates.length > 128) throw new IllegalArgumentException();
            for (String gate : gates) apply(circuit, gate);
        }
        var state = circuit.run();
        var counts = Quantum.sample(state, shots, seed);
        var rows = new StringJoiner(",", "[", "]");
        for (int i = 0; i < state.length; i++)
            rows.add("[" + state[i].probability() + "," + counts[i] + "]");
        return rows.toString();
    }

    static void apply(Quantum.Circuit c, String gate) {
        String[] g = gate.strip().split("\\s+");
        boolean single = g[0].equals("H") || g[0].equals("X");
        if (g.length != (single ? 2 : 3)) throw new IllegalArgumentException();
        int q = Integer.parseInt(g[1]);
        switch (g[0]) {
            case "H" -> c.h(q);
            case "X" -> c.x(q);
            case "P" -> c.phase(q, Double.parseDouble(g[2]));
            case "RY" -> c.ry(q, Double.parseDouble(g[2]));
            case "CX" -> c.cx(q, Integer.parseInt(g[2]));
            case "CZ" -> c.cz(q, Integer.parseInt(g[2]));
            default -> throw new IllegalArgumentException();
        }
    }
}
