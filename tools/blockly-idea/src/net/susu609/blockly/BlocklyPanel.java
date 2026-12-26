package net.susu609.blockly;

import com.google.gson.JsonObject;
import com.intellij.ide.util.PropertiesComponent;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.fileEditor.FileEditor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileEditor.TextEditor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.ui.JBColor;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.jcef.JBCefApp;
import com.intellij.util.ui.JBUI;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** The blocks above the Java editor: one page, that moves to the class being edited. */
@Service(Service.Level.PROJECT)
public final class BlocklyPanel implements Disposable {
    private static final String SHOWN = "the8dungeon.blockly.shown";
    private static final String SHARE = "the8dungeon.blockly.share"; // of the height of the editor
    private static final int WAIT = 45; // seconds for a tool; the first one loads the page
    private static final Logger LOG = Logger.getInstance(BlocklyPanel.class);
    private static final float MIN = 0.15f;
    private static final float MAX = 0.85f;

    private final Project project;
    private final ProjectFiles files;
    private BlocklyPage page;
    private JPanel view; // made when first shown
    private TextEditor host;
    private float share;

    public BlocklyPanel(Project project) {
        this.project = project;
        this.files = new ProjectFiles(project);
        this.share = PropertiesComponent.getInstance(project).getFloat(SHARE, 0.55f);
    }

    /** Until someone chooses: yes in the mod, no in other projects. */
    boolean isShown() {
        String chosen = PropertiesComponent.getInstance(project).getValue(SHOWN);
        return chosen == null ? files.isMod() : Boolean.parseBoolean(chosen);
    }

    void show(boolean shown) {
        PropertiesComponent.getInstance(project).setValue(SHOWN, String.valueOf(shown));
        follow();
    }

    /** Goes to the class that is edited now. Call on the event thread. */
    void follow() {
        TextEditor editor = isShown() ? javaEditor() : null;
        if (host != null && (editor != null && editor != host || !isShown())) leave();
        if (editor == null) return;
        if (editor != host) {
            if (view == null) view = createView();
            FileEditorManager.getInstance(project).addTopComponent(editor, view);
            host = editor;
        }
        if (page != null) page.open(files.pathOf(editor.getFile()), editor.getEditor());
    }

    private void leave() {
        if (page != null) page.unlight();
        if (host.isValid()) FileEditorManager.getInstance(project).removeTopComponent(host, view);
        host = null;
    }

    private TextEditor javaEditor() {
        FileEditor editor = FileEditorManager.getInstance(project).getSelectedEditor();
        if (!(editor instanceof TextEditor text)) return null;
        VirtualFile file = editor.getFile();
        String path = file == null ? null : files.pathOf(file);
        return path != null && path.endsWith(".java") ? text : null;
    }

    @Override
    public void dispose() {
    }

    // ---- an AI that uses the blocks ----

    void startMcp() {
        if (!ReadAction.compute(files::isMod)) return;
        try {
            Disposer.register(this, new McpServer(BlocklyPage.tools(project), this::ask));
        } catch (IOException e) {
            LOG.info("No MCP server on port " + McpServer.PORT + ": " + e.getMessage());
        }
    }

    /** Runs a tool in the page, which is opened for it. Waits, so never call it on the event thread. */
    private McpServer.Answer ask(String tool, JsonObject arguments) {
        CompletableFuture<McpServer.Answer> answer = new CompletableFuture<>();
        ApplicationManager.getApplication().invokeLater(() -> {
            if (!isShown() || host == null) {
                if (javaEditor() == null) {
                    VirtualFile any = files.anyClass();
                    if (any != null) FileEditorManager.getInstance(project).openFile(any, false);
                }
                show(true);
            }
            if (page != null) page.ask(tool, arguments, answer);
            else answer.complete(new McpServer.Answer("The blocks could not be opened in IDEA", true));
        }, project.getDisposed());
        try {
            return answer.get(WAIT, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            return new McpServer.Answer("IDEA did not answer in " + WAIT + " seconds. Is its window open, without a dialog in front?", true);
        } catch (ExecutionException | InterruptedException e) {
            return new McpServer.Answer(String.valueOf(e.getMessage()), true);
        }
    }

    // ---- layout ----

    private JPanel createView() {
        JComponent content;
        if (JBCefApp.isSupported()) {
            page = new BlocklyPage(project, () -> show(false));
            Disposer.register(this, page);
            content = page.component();
        } else {
            content = new JBLabel("This IDE runs without its built-in browser (JCEF)", SwingConstants.CENTER);
        }
        JPanel panel = new JPanel(new BorderLayout()) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(0, Math.round(heightOfBoth() * share));
            }
        };
        panel.add(content, BorderLayout.CENTER);
        panel.add(createGrip(), BorderLayout.SOUTH);
        return panel;
    }

    /** The strip between the blocks and the code; dragging it moves the border. */
    private JComponent createGrip() {
        JPanel grip = new JPanel();
        grip.setPreferredSize(new Dimension(0, JBUI.scale(6)));
        grip.setBackground(JBColor.border());
        grip.setCursor(Cursor.getPredefinedCursor(Cursor.S_RESIZE_CURSOR));
        MouseAdapter drag = new MouseAdapter() {
            @Override
            public void mouseDragged(MouseEvent event) {
                int y = SwingUtilities.convertPoint(grip, event.getPoint(), view).y;
                share = Math.max(MIN, Math.min(MAX, y / (float) heightOfBoth()));
                view.revalidate();
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                PropertiesComponent.getInstance(project).setValue(SHARE, share, 0);
            }
        };
        grip.addMouseListener(drag);
        grip.addMouseMotionListener(drag);
        return grip;
    }

    private int heightOfBoth() {
        Container both = view == null ? null : view.getParent();
        while (both != null && (host == null || !SwingUtilities.isDescendingFrom(host.getComponent(), both))) {
            both = both.getParent();
        }
        return both == null || both.getHeight() == 0 ? JBUI.scale(700) : both.getHeight();
    }
}
