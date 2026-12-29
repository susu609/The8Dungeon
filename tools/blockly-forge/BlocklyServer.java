import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.IOException;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Opens the Blockly page and lets it read and write the Java files of the mod,
 * for browsers that may not touch folders. Started by the run configuration
 * "Blockly" (blockly.gradle). Only this computer, only that page and only the
 * files named in WANTED can use it.
 */
public final class BlocklyServer {
    private static final int PORT = 8610;
    private static final String ADDRESS = "http://localhost:" + PORT + "/";
    private static final Set<String> HOSTS = Set.of("localhost:" + PORT, "127.0.0.1:" + PORT);
    private static final Pattern WANTED = Pattern.compile("src/main/java/[\\w/]+\\.java"
            + "|src/main/resources/assets/susu609/lang/(en_us|vi_vn)\\.json"
            + "|tools/blockly-forge/my-blocks\\.json");

    private final Path root;
    private final Path page;

    private BlocklyServer(Path root) {
        this.root = root;
        this.page = root.resolve("tools/blockly-forge");
    }

    public static void main(String[] args) throws IOException {
        BlocklyServer files = new BlocklyServer(Path.of(args[0]).toRealPath());
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), PORT), 0);
            server.setExecutor(Executors.newFixedThreadPool(4));
            server.createContext("/", files::handle);
            server.start();
            System.out.println("Blockly is open at " + ADDRESS + " until you press Stop.");
        } catch (BindException e) {
            System.out.println("Blockly already runs at " + ADDRESS);
        }
        browse();
    }

    private static void browse() {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(ADDRESS));
        } catch (IOException | UnsupportedOperationException e) {
            System.out.println("Open that address in a browser.");
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String origin = exchange.getRequestHeaders().getFirst("Origin");
            boolean ours = HOSTS.contains(String.valueOf(exchange.getRequestHeaders().getFirst("Host")))
                    && (origin == null || HOSTS.contains(origin.replaceFirst("^http://", "")));
            if (!ours) {
                answer(exchange, 403, "text/plain", new byte[0]);
                return;
            }
            String request = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
            switch (request) {
                case "GET /api/files" -> list(exchange);
                case "GET /api/file" -> read(exchange);
                case "PUT /api/file" -> write(exchange);
                default -> {
                    if (request.startsWith("GET /")) show(exchange, request.substring(5));
                    else answer(exchange, 405, "text/plain", new byte[0]);
                }
            }
        }
    }

    /** First line: name of the project. Then a line for each file: when it was changed, and its path. */
    private void list(HttpExchange exchange) throws IOException {
        StringBuilder out = new StringBuilder(root.getFileName().toString());
        for (String place : List.of("src/main/java", "src/main/resources/assets/susu609/lang")) {
            Path start = root.resolve(place);
            if (!Files.isDirectory(start)) continue;
            try (Stream<Path> found = Files.walk(start)) {
                for (Path file : (Iterable<Path>) found::iterator) {
                    String path = root.relativize(file).toString().replace('\\', '/');
                    if (WANTED.matcher(path).matches()) out.append('\n').append(time(file)).append('\t').append(path);
                }
            }
        }
        answer(exchange, 200, "text/plain", out.toString().getBytes(StandardCharsets.UTF_8));
    }

    private void read(HttpExchange exchange) throws IOException {
        Path file = asked(exchange);
        if (file == null) return;
        if (!Files.isRegularFile(file)) {
            answer(exchange, 404, "text/plain", new byte[0]);
            return;
        }
        exchange.getResponseHeaders().set("X-Time", time(file));
        answer(exchange, 200, "text/plain", Files.readAllBytes(file));
    }

    private void write(HttpExchange exchange) throws IOException {
        Path file = asked(exchange);
        if (file == null) return;
        byte[] text = exchange.getRequestBody().readAllBytes();
        Files.createDirectories(file.getParent());
        Files.write(file, text);
        System.out.println("Saved " + root.relativize(file));
        exchange.getResponseHeaders().set("X-Time", time(file));
        answer(exchange, 200, "text/plain", new byte[0]);
    }

    /** The file named in ?path=, or null after a refusal. */
    private Path asked(HttpExchange exchange) throws IOException {
        String query = String.valueOf(exchange.getRequestURI().getRawQuery());
        String path = URLDecoder.decode(query.replaceFirst("^path=", ""), StandardCharsets.UTF_8);
        if (WANTED.matcher(path).matches()) return root.resolve(path);
        answer(exchange, 403, "text/plain", new byte[0]);
        return null;
    }

    /** A file of the page. */
    private void show(HttpExchange exchange, String name) throws IOException {
        String wanted = name.isEmpty() ? "index.html" : name;
        Path file = page.resolve(wanted);
        if (!wanted.matches("[\\w-]+\\.(html|js)") || !Files.isRegularFile(file)) {
            answer(exchange, 404, "text/plain", new byte[0]);
            return;
        }
        answer(exchange, 200, wanted.endsWith(".js") ? "text/javascript" : "text/html", Files.readAllBytes(file));
    }

    private static String time(Path file) throws IOException {
        return String.valueOf(Files.getLastModifiedTime(file).toMillis());
    }

    private static void answer(HttpExchange exchange, int code, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
        if (body.length > 0) exchange.getResponseBody().write(body);
    }
}
