package net.susu609.blockly;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.PathManager;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.editor.ScrollType;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.editor.markup.EffectType;
import com.intellij.openapi.editor.markup.HighlighterLayer;
import com.intellij.openapi.editor.markup.HighlighterTargetArea;
import com.intellij.openapi.editor.markup.RangeHighlighter;
import com.intellij.openapi.editor.markup.TextAttributes;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.ide.CopyPasteManager;
import com.intellij.openapi.keymap.KeymapUtil;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileManager;
import com.intellij.openapi.vfs.newvfs.BulkFileListener;
import com.intellij.openapi.vfs.newvfs.events.VFileEvent;
import com.intellij.ui.ColorUtil;
import com.intellij.ui.jcef.JBCefBrowser;
import com.intellij.ui.jcef.JBCefBrowserBase;
import com.intellij.ui.jcef.JBCefJSQuery;
import com.intellij.util.Alarm;
import org.cef.browser.CefBrowser;
import org.cef.browser.CefFrame;
import org.cef.handler.CefLoadHandlerAdapter;
import org.jetbrains.annotations.NotNull;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/** The page in IDEA's browser, and what it asks of the project; the other side is ide.js. */
final class BlocklyPage implements Disposable {
    private static final Gson GSON = new GsonBuilder().serializeNulls().create();
    private static final String PROJECT_PAGE = "tools/blockly-forge";
    private static final Pattern SCRIPT = Pattern.compile("src=\"([a-z-]+\\.js)\"");
    private static final Pattern BLOCKLY_URL = Pattern.compile("https://unpkg\\.com/blockly@[^/\"]+/"); // the plugin has its own copy
    private static final int QUIET = 400; // ms without a change before the page hears of it

    private final Project project;
    private final ProjectFiles files;
    // Drawn by IDEA itself, so that its popups can lie over the blocks.
    private final JBCefBrowser browser = JBCefBrowser.createBuilder().setOffScreenRendering(true).build();
    private final JBCefJSQuery query = JBCefJSQuery.create((JBCefBrowserBase) browser);
    private final Alarm alarm = new Alarm(Alarm.ThreadToUse.POOLED_THREAD, this);
    private boolean started;
    private String path; // class of the editor below
    private Editor editor;
    private final List<RangeHighlighter> lit = new ArrayList<>();
    private volatile Map<String, String> sent = Map.of(); // as the page knows them
    private final Runnable hide;
    private final Map<Integer, CompletableFuture<McpServer.Answer>> asks = new HashMap<>();
    private final List<String> early = new ArrayList<>(); // tools asked for before the page has loaded
    private int lastAsk;

    BlocklyPage(Project project, Runnable hide) {
        this.project = project;
        this.hide = hide;
        this.files = new ProjectFiles(project);
        Disposer.register(this, browser);
        Disposer.register(this, query);
        query.addHandler(message -> {
            ApplicationManager.getApplication().invokeLater(() -> answer(message), project.getDisposed());
            return null;
        });
        browser.getJBCefClient().addLoadHandler(new CefLoadHandlerAdapter() {
            @Override
            public void onLoadEnd(CefBrowser cef, CefFrame frame, int status) {
                if (frame.isMain()) run("IdeHost.start((text) => { " + query.inject("text") + " })");
            }
        }, browser.getCefBrowser());
        saveOnShortcut();
        listen();
        try {
            browser.loadURL(unpack().toUri() + "?ide");
        } catch (IOException e) {
            browser.loadHTML("<p>Could not unpack the page: " + e.getMessage() + "</p>");
        }
    }

    JComponent component() {
        return browser.getComponent();
    }

    /** The class to show, and the editor below with its code. */
    void open(String path, Editor editor) {
        this.editor = editor;
        this.path = path;
        if (started) run("IdeHost.open(" + GSON.toJson(path) + ")"); // else once it has loaded
    }

    /** Runs a tool of the page, as soon as it has loaded. Call on the event thread. */
    void ask(String tool, JsonObject arguments, CompletableFuture<McpServer.Answer> answer) {
        int id = ++lastAsk;
        asks.put(id, answer);
        String script = "IdeHost.tool(" + id + ", " + GSON.toJson(tool) + ", " + GSON.toJson(arguments) + ")";
        if (started) run(script);
        else early.add(script);
    }

    // IDEA's own "Save All" takes Ctrl+S before the page sees the key.
    private void saveOnShortcut() {
        new DumbAwareAction() {
            @Override
            public void actionPerformed(@NotNull AnActionEvent event) {
                if (started) run("IdeHost.save()");
                FileDocumentManager.getInstance().saveAllDocuments();
            }
        }.registerCustomShortcutSet(KeymapUtil.getActiveKeymapShortcuts("SaveAll"), component(), this);
    }

    @Override
    public void dispose() {
    }

    private void run(String script) {
        browser.getCefBrowser().executeJavaScript(script, "ide", 0);
    }

    // The page is a folder of files: Chromium keeps its storage by address.
    private Path unpack() throws IOException {
        Path folder = Path.of(PathManager.getSystemPath(), "the8dungeon-blockly");
        Files.createDirectories(folder);
        for (String name : resource("files.txt").split("\n")) {
            Files.writeString(folder.resolve(name), resource(name));
        }
        useProjectPage(project, folder);
        return folder.resolve("index.html");
    }

    /** What the page offers to an AI, as MCP describes tools; see mcp-tools.js. */
    static JsonArray tools(Project project) throws IOException {
        String text = resource("mcp-tools.js");
        if (hasNewPage(project)) text = Files.readString(Path.of(project.getBasePath(), PROJECT_PAGE, "mcp-tools.js"));
        return JsonParser.parseString(text.substring(text.indexOf("=\n") + 1)).getAsJsonArray();
    }

    /** A pull of the project brings the newest page, without a new plugin. */
    private static void useProjectPage(Project project, Path folder) throws IOException {
        if (!hasNewPage(project)) return;
        Path tool = Path.of(project.getBasePath(), PROJECT_PAGE);
        String index = Files.readString(tool.resolve("index.html"));
        for (String name : scripts(index)) {
            Files.copy(tool.resolve(name), folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(folder.resolve("index.html"), BLOCKLY_URL.matcher(index).replaceAll(""));
    }

    private static boolean hasNewPage(Project project) throws IOException {
        if (project.getBasePath() == null) return false;
        Path tool = Path.of(project.getBasePath(), PROJECT_PAGE);
        if (!Files.isRegularFile(tool.resolve("index.html"))) return false;
        List<String> scripts = scripts(Files.readString(tool.resolve("index.html")));
        return scripts.contains("mcp.js") // or else older than this plugin
                && scripts.stream().allMatch(name -> Files.isRegularFile(tool.resolve(name)));
    }

    private static List<String> scripts(String index) {
        return SCRIPT.matcher(index).results().map(found -> found.group(1)).toList();
    }

    private static String resource(String name) throws IOException {
        try (InputStream in = BlocklyPage.class.getResourceAsStream("/web/" + name)) {
            if (in == null) throw new IOException(name + " is missing");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    // ---- what the page asks for ----

    private void answer(String message) {
        JsonObject ask = JsonParser.parseString(message).getAsJsonObject();
        int id = ask.get("id").getAsInt();
        try {
            switch (ask.get("op").getAsString()) {
                case "load" -> {
                    started = true;
                    early.forEach(this::run);
                    early.clear();
                    if (path != null) run("IdeHost.open(" + GSON.toJson(path) + ")");
                    ApplicationManager.getApplication().executeOnPooledThread(() -> load(id));
                    return;
                }
                case "save" -> files.save(text(ask, "path"), text(ask, "text"));
                case "write" -> edit(text(ask, "path"), text(ask, "text"));
                case "show" -> show(text(ask, "path"));
                case "light" -> light(text(ask, "path"), ask.getAsJsonArray("parts"), text(ask, "colour"));
                case "reveal" -> reveal(text(ask, "path"), ask.get("at").getAsInt());
                case "hide" -> hide.run();
                case "own" -> files.saveOwnBlocks(text(ask, "text"));
                case "answer" -> {
                    CompletableFuture<McpServer.Answer> asked = asks.remove(ask.get("for").getAsInt());
                    if (asked != null) asked.complete(new McpServer.Answer(text(ask, "text"), ask.get("error").getAsBoolean()));
                }
                case "copy" -> CopyPasteManager.getInstance().setContents(new StringSelection(text(ask, "text")));
                default -> throw new IOException("Unknown request");
            }
            reply(id, null, null);
        } catch (IOException | RuntimeException e) {
            reply(id, null, String.valueOf(e.getMessage()));
        }
    }

    private static String text(JsonObject ask, String name) {
        return ask.get(name).getAsString();
    }

    private void reply(int id, Object value, String error) {
        run("IdeHost.reply(" + id + ", " + GSON.toJson(value) + ", " + GSON.toJson(error) + ")");
    }

    private void load(int id) {
        Map<String, String> now = files.readAll();
        sent = now;
        reply(id, Map.of("name", project.getName(), "files", now, "own", files.readOwnBlocks()), null);
    }

    private void edit(String path, String text) throws IOException {
        files.edit(path, sent.get(path), text);
        Map<String, String> now = new TreeMap<>(sent);
        now.put(path, text);
        sent = now;
    }

    /** Opens the class below, unless it is there already. */
    private void show(String path) throws IOException {
        VirtualFile file = files.find(path);
        if (file == null) throw new IOException(path + " is not in the project");
        if (!path.equals(this.path)) FileEditorManager.getInstance(project).openFile(file, false);
    }

    /** Moves the caret there; the keyboard stays with the blocks. */
    private void reveal(String path, int at) {
        if (!isBelow(path) || at > editor.getDocument().getTextLength()) return;
        editor.getCaretModel().moveToOffset(at);
        editor.getScrollingModel().scrollToCaret(ScrollType.MAKE_VISIBLE);
    }

    /** Lights up the pieces of code of one block, in its colour. */
    private void light(String path, JsonArray parts, String colour) {
        unlight();
        if (!isBelow(path) || parts.isEmpty()) return;
        Color block = Color.decode(colour);
        Color back = ColorUtil.mix(editor.getColorsScheme().getDefaultBackground(), block, 0.4);
        TextAttributes look = new TextAttributes(null, back, block, EffectType.BOXED, 0);
        for (JsonElement part : parts) {
            int from = part.getAsJsonArray().get(0).getAsInt();
            int to = part.getAsJsonArray().get(1).getAsInt();
            if (to > editor.getDocument().getTextLength()) continue;
            lit.add(editor.getMarkupModel().addRangeHighlighter(from, to, HighlighterLayer.SELECTION - 1, look,
                    HighlighterTargetArea.EXACT_RANGE));
        }
    }

    void unlight() {
        lit.forEach(RangeHighlighter::dispose);
        lit.clear();
    }

    private boolean isBelow(String path) {
        return path.equals(this.path) && editor != null && !editor.isDisposed();
    }

    // ---- what the page has to know ----

    private void listen() {
        EditorFactory.getInstance().getEventMulticaster().addDocumentListener(new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent event) {
                Document document = event.getDocument();
                VirtualFile file = FileDocumentManager.getInstance().getFile(document);
                if (file != null && files.pathOf(file) != null) changed();
            }
        }, this);
        project.getMessageBus().connect(this).subscribe(VirtualFileManager.VFS_CHANGES, new BulkFileListener() {
            @Override
            public void after(@NotNull List<? extends VFileEvent> events) {
                if (events.stream().anyMatch(e -> e.getPath().contains("/src/main/"))) changed();
            }
        });
    }

    private void changed() {
        alarm.cancelAllRequests();
        alarm.addRequest(this::sendChanges, QUIET);
    }

    private void sendChanges() {
        Map<String, String> now = files.readAll();
        Map<String, String> news = new TreeMap<>();
        now.forEach((path, text) -> { if (!text.equals(sent.get(path))) news.put(path, text); });
        for (String path : sent.keySet()) if (!now.containsKey(path)) news.put(path, null);
        sent = now;
        if (!news.isEmpty()) run("IdeHost.changed(" + GSON.toJson(news) + ")");
    }
}
