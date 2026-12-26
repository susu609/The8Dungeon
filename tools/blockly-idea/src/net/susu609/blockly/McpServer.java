package net.susu609.blockly;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.util.concurrency.AppExecutorUtil;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/**
 * Lets an AI on this computer use the blocks, by the Model Context Protocol over HTTP. It serves
 * clients of 2026-07-28, where each request stands alone, and the older ones that start with
 * "initialize". Nothing is kept between requests either way.
 */
final class McpServer implements Disposable {
    static final int PORT = 8609; // also in .mcp.json of the project
    private static final Logger LOG = Logger.getInstance(McpServer.class);
    private static final Gson GSON = new Gson();
    private static final String META = "io.modelcontextprotocol/";
    private static final String STATELESS = "2026-07-28";
    private static final List<String> OLDER = List.of("2025-11-25", "2025-06-18", "2025-03-26");
    private static final Set<String> LOCAL = Set.of("127.0.0.1", "localhost", "[::1]");
    private static final int LARGEST = 4 << 20;

    /** What a tool answered. */
    record Answer(String text, boolean error) {
    }

    private final JsonArray tools;
    private final BiFunction<String, JsonObject, Answer> call;
    private final HttpServer server;

    /** Throws when the port is taken, as by a second window of IDEA. */
    McpServer(JsonArray tools, BiFunction<String, JsonObject, Answer> call) throws IOException {
        this.tools = tools;
        this.call = call;
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), PORT), 0);
        server.createContext("/mcp", this::handle);
        server.setExecutor(AppExecutorUtil.getAppExecutorService());
        server.start();
    }

    @Override
    public void dispose() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            // A web page in a browser must not get in: it sends its origin, or a host of its own.
            if (!isLocal(exchange)) {
                send(exchange, 403, null);
            } else if (!exchange.getRequestMethod().equals("POST")) {
                send(exchange, 405, null);
            } else if (!String.valueOf(exchange.getRequestHeaders().getFirst("Content-Type")).startsWith("application/json")) {
                send(exchange, 415, null);
            } else {
                answer(exchange);
            }
        } catch (RuntimeException e) {
            LOG.warn("MCP request failed", e);
        }
    }

    private static boolean isLocal(HttpExchange exchange) {
        String host = String.valueOf(exchange.getRequestHeaders().getFirst("Host")).replaceFirst(":\\d+$", "");
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        if (!LOCAL.contains(host)) return false;
        if (origin == null) return true;
        try {
            return LOCAL.contains(String.valueOf(URI.create(origin).getHost()));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private void answer(HttpExchange exchange) throws IOException {
        JsonObject message;
        String method;
        JsonObject params;
        try {
            byte[] body = exchange.getRequestBody().readNBytes(LARGEST);
            message = JsonParser.parseString(new String(body, StandardCharsets.UTF_8)).getAsJsonObject();
            method = message.get("method").getAsString();
            params = message.has("params") ? message.getAsJsonObject("params") : new JsonObject();
        } catch (RuntimeException e) {
            send(exchange, 400, error(null, -32700, "Not a JSON-RPC message"));
            return;
        }
        JsonElement id = message.get("id");
        if (id == null) { // a notification
            send(exchange, 202, null);
            return;
        }
        JsonObject meta = params.has("_meta") ? params.getAsJsonObject("_meta") : new JsonObject();
        boolean stateless = meta.has(META + "protocolVersion");
        if (stateless) {
            JsonObject wrong = checkHeaders(exchange, id, method, params, meta.get(META + "protocolVersion").getAsString());
            if (wrong != null) {
                send(exchange, 400, wrong);
                return;
            }
        }
        JsonObject result = switch (method) {
            case "initialize" -> initialize(params);
            case "server/discover" -> discover();
            case "ping" -> new JsonObject();
            case "tools/list" -> {
                JsonObject list = new JsonObject();
                list.add("tools", tools);
                yield list;
            }
            case "tools/call" -> use(params);
            default -> null;
        };
        if (result == null) {
            boolean unknownTool = method.equals("tools/call");
            send(exchange, stateless && !unknownTool ? 404 : 200, unknownTool
                    ? error(id, -32602, "Unknown tool") : error(id, -32601, "Method not found: " + method));
            return;
        }
        if (stateless) {
            result.addProperty("resultType", "complete");
            if (!method.equals("tools/call")) {
                result.addProperty("ttlMs", 60_000);
                result.addProperty("cacheScope", "private");
            }
        }
        JsonObject reply = reply(id);
        reply.add("result", result);
        send(exchange, 200, reply);
    }

    /** Headers repeat what the message says; null when they do. */
    private static JsonObject checkHeaders(HttpExchange exchange, JsonElement id, String method, JsonObject params, String version) {
        if (!version.equals(STATELESS)) {
            JsonObject wrong = error(id, -32022, "Unsupported protocol version");
            JsonObject data = new JsonObject();
            data.add("supported", supported());
            data.addProperty("requested", version);
            wrong.getAsJsonObject("error").add("data", data);
            return wrong;
        }
        String name = params.has("name") ? params.get("name").getAsString() : null;
        for (String[] pair : new String[][]{{"MCP-Protocol-Version", version}, {"Mcp-Method", method}, {"Mcp-Name", name}}) {
            String said = exchange.getRequestHeaders().getFirst(pair[0]);
            if (pair[1] != null && !pair[1].equals(said)) return error(id, -32020, "Header mismatch: " + pair[0]);
        }
        return null;
    }

    private static JsonArray supported() {
        JsonArray all = new JsonArray();
        all.add(STATELESS);
        OLDER.forEach(all::add);
        return all;
    }

    private static JsonObject about() {
        JsonObject capabilities = new JsonObject();
        capabilities.add("tools", new JsonObject());
        JsonObject about = new JsonObject();
        about.add("capabilities", capabilities);
        about.addProperty("instructions", "Builds Minecraft Forge 1.20.1 classes of The8Dungeon out of Blockly blocks, "
                + "shown at once in the user's IntelliJ IDEA. Search and describe blocks before you use them. "
                + "When no block fits, use java_code and propose one with suggest_block.");
        return about;
    }

    private static JsonObject self() {
        JsonObject self = new JsonObject();
        self.addProperty("name", "the8dungeon-blockly");
        self.addProperty("version", "1");
        return self;
    }

    private static JsonObject initialize(JsonObject params) {
        String wanted = params.has("protocolVersion") ? params.get("protocolVersion").getAsString() : "";
        JsonObject result = about();
        result.addProperty("protocolVersion", OLDER.contains(wanted) ? wanted : OLDER.get(0));
        result.add("serverInfo", self());
        return result;
    }

    private static JsonObject discover() {
        JsonObject result = about();
        result.add("supportedVersions", supported());
        JsonObject meta = new JsonObject();
        meta.add(META + "serverInfo", self());
        result.add("_meta", meta);
        return result;
    }

    /** Null for a tool that does not exist. */
    private JsonObject use(JsonObject params) {
        String name = params.has("name") ? params.get("name").getAsString() : "";
        boolean known = false;
        for (JsonElement tool : tools) known |= tool.getAsJsonObject().get("name").getAsString().equals(name);
        if (!known) return null;
        Answer answer = call.apply(name, params.has("arguments") ? params.getAsJsonObject("arguments") : new JsonObject());
        JsonObject text = new JsonObject();
        text.addProperty("type", "text");
        text.addProperty("text", answer.text());
        JsonArray content = new JsonArray();
        content.add(text);
        JsonObject result = new JsonObject();
        result.add("content", content);
        result.addProperty("isError", answer.error());
        return result;
    }

    private static JsonObject reply(JsonElement id) {
        JsonObject reply = new JsonObject();
        reply.addProperty("jsonrpc", "2.0");
        if (id != null) reply.add("id", id);
        return reply;
    }

    private static JsonObject error(JsonElement id, int code, String message) {
        JsonObject error = new JsonObject();
        error.addProperty("code", code);
        error.addProperty("message", message);
        JsonObject reply = reply(id);
        reply.add("error", error);
        return reply;
    }

    private static void send(HttpExchange exchange, int status, JsonObject body) throws IOException {
        if (body == null) {
            exchange.sendResponseHeaders(status, -1);
            return;
        }
        byte[] bytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
