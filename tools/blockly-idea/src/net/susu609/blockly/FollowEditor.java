package net.susu609.blockly;

import com.intellij.openapi.fileEditor.FileEditorManagerEvent;
import com.intellij.openapi.fileEditor.FileEditorManagerListener;
import com.intellij.openapi.project.Project;
import org.jetbrains.annotations.NotNull;

/** Takes the blocks along when another class is chosen. */
final class FollowEditor implements FileEditorManagerListener {
    private final Project project;

    FollowEditor(Project project) {
        this.project = project;
    }

    @Override
    public void selectionChanged(@NotNull FileEditorManagerEvent event) {
        project.getService(BlocklyPanel.class).follow();
    }
}
