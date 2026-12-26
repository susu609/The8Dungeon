package net.susu609.blockly;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

/** Shows the class as blocks above its code; in the editor it also hides them. */
public final class OpenInBlocklyAction extends DumbAwareAction {
    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent event) {
        boolean known = pathOf(event) != null;
        event.getPresentation().setEnabledAndVisible(known);
        if (known) event.getPresentation().setText(hides(event) ? "Hide Blocks" : "Show Blocks");
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent event) {
        Project project = event.getProject();
        if (project == null || pathOf(event) == null) return;
        boolean shown = !hides(event);
        if (shown) FileEditorManager.getInstance(project).openFile(event.getData(CommonDataKeys.VIRTUAL_FILE), true);
        project.getService(BlocklyPanel.class).show(shown);
    }

    private static boolean hides(AnActionEvent event) {
        return event.getData(CommonDataKeys.EDITOR) != null
                && event.getProject().getService(BlocklyPanel.class).isShown();
    }

    private static String pathOf(AnActionEvent event) {
        VirtualFile file = event.getData(CommonDataKeys.VIRTUAL_FILE);
        if (event.getProject() == null || file == null || file.isDirectory()) return null;
        String path = new ProjectFiles(event.getProject()).pathOf(file);
        return path != null && path.endsWith(".java") ? path : null;
    }
}
