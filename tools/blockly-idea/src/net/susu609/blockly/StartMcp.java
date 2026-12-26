package net.susu609.blockly;

import com.intellij.openapi.project.Project;
import com.intellij.openapi.startup.ProjectActivity;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import org.jetbrains.annotations.NotNull;

/** Opens the door for an AI when the mod is opened. */
public final class StartMcp implements ProjectActivity {
    @Override
    public Object execute(@NotNull Project project, @NotNull Continuation<? super Unit> done) {
        project.getService(BlocklyPanel.class).startMcp();
        return Unit.INSTANCE;
    }
}
