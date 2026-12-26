package net.susu609.blockly;

import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.application.WriteAction;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.impl.LoadTextUtil;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.project.ProjectUtil;
import com.intellij.openapi.vfs.VfsUtil;
import com.intellij.openapi.vfs.VfsUtilCore;
import com.intellij.openapi.vfs.VirtualFile;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

/** The files the page reads and writes, by their path from the project folder. */
final class ProjectFiles {
    private static final String JAVA = "src/main/java/";
    private static final String OWN_BLOCKS = "tools/blockly-forge/my-blocks.json";
    private static final String LANG = "src/main/resources/assets/susu609/lang/";

    private final Project project;

    ProjectFiles(Project project) {
        this.project = project;
    }

    boolean isMod() {
        VirtualFile root = ProjectUtil.guessProjectDir(project);
        return root != null && root.findFileByRelativePath(LANG) != null;
    }

    /** Null for files the page has no use for. */
    String pathOf(VirtualFile file) {
        VirtualFile root = ProjectUtil.guessProjectDir(project);
        String path = root == null ? null : VfsUtilCore.getRelativePath(file, root);
        return path != null && isWanted(path) ? path : null;
    }

    private static boolean isWanted(String path) {
        return path.startsWith(JAVA) && path.endsWith(".java")
                || path.equals(LANG + "en_us.json") || path.equals(LANG + "vi_vn.json");
    }

    /** A class to show when none is open: the main one of the mod, or else the first. */
    VirtualFile anyClass() {
        VirtualFile root = ProjectUtil.guessProjectDir(project);
        VirtualFile start = root == null ? null : root.findFileByRelativePath(JAVA);
        VirtualFile[] found = new VirtualFile[1];
        if (start != null) VfsUtilCore.iterateChildrenRecursively(start, null, file -> {
            boolean main = file.getName().equals("Susu609Mod.java");
            if (main || found[0] == null && file.getName().endsWith(".java")) found[0] = file;
            return !main;
        });
        return found[0];
    }

    /** The blocks of the project itself, or "". */
    String readOwnBlocks() {
        return ReadAction.compute(() -> {
            VirtualFile root = ProjectUtil.guessProjectDir(project);
            VirtualFile file = root == null ? null : root.findFileByRelativePath(OWN_BLOCKS);
            return file == null ? "" : textOf(file);
        });
    }

    void saveOwnBlocks(String text) throws IOException {
        VirtualFile root = ProjectUtil.guessProjectDir(project);
        if (root == null) throw new IOException("The project has no folder");
        WriteAction.run(() -> {
            VirtualFile file = root.findFileByRelativePath(OWN_BLOCKS);
            if (file == null) {
                file = VfsUtil.createDirectoryIfMissing(root, OWN_BLOCKS.substring(0, OWN_BLOCKS.lastIndexOf('/')))
                        .createChildData(this, OWN_BLOCKS.substring(OWN_BLOCKS.lastIndexOf('/') + 1));
            }
            VfsUtil.saveText(file, text);
        });
    }

    Map<String, String> readAll() {
        return ReadAction.compute(() -> {
            Map<String, String> files = new TreeMap<>();
            VirtualFile root = ProjectUtil.guessProjectDir(project);
            if (root == null) return files;
            for (String folder : new String[]{JAVA, LANG}) {
                VirtualFile start = root.findFileByRelativePath(folder);
                if (start == null) continue;
                VfsUtilCore.iterateChildrenRecursively(start, null, file -> {
                    String path = file.isDirectory() ? null : pathOf(file);
                    if (path != null) files.put(path, textOf(file));
                    return true;
                });
            }
            return files;
        });
    }

    /** With what is typed but not saved yet; lines end with \n. */
    static String textOf(VirtualFile file) {
        Document open = FileDocumentManager.getInstance().getCachedDocument(file);
        return open != null ? open.getText() : LoadTextUtil.loadText(file).toString();
    }

    VirtualFile find(String path) {
        VirtualFile root = ProjectUtil.guessProjectDir(project);
        return root == null || !isWanted(path) ? null : root.findFileByRelativePath(path);
    }

    /** Writes a class as one step of IDEA's undo. Call on the event thread. */
    void save(String path, String text) throws IOException {
        VirtualFile root = ProjectUtil.guessProjectDir(project);
        if (root == null || !path.startsWith(JAVA) || !path.endsWith(".java") || path.contains("..")) {
            throw new IOException("Not a class of this project: " + path);
        }
        String name = path.substring(path.lastIndexOf('/') + 1);
        WriteCommandAction.writeCommandAction(project).withName("Save " + name + " from Blockly")
                .withGlobalUndo().run(() -> write(root, path, name, text));
    }

    /** Edits a class in its editor, saved when IDEA saves it. Call on the event thread. */
    void edit(String path, String was, String text) throws IOException {
        VirtualFile file = find(path);
        Document document = file == null ? null : FileDocumentManager.getInstance().getDocument(file);
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (document == null || !FileDocumentManager.getInstance().requestWriting(document, project)) {
            throw new IOException(name + " cannot be written");
        }
        if (!document.getText().equals(was)) throw new IOException(name + " was just edited in IDEA");
        WriteCommandAction.writeCommandAction(project).withName("Edit Blocks").run(() -> replaceChanged(document, text));
    }

    private void write(VirtualFile root, String path, String name, String text) throws IOException {
        VirtualFile file = root.findFileByRelativePath(path);
        if (file == null) {
            file = VfsUtil.createDirectoryIfMissing(root, path.substring(0, path.lastIndexOf('/')))
                    .createChildData(this, name);
        }
        FileDocumentManager documents = FileDocumentManager.getInstance();
        Document document = documents.getDocument(file);
        if (document == null || !documents.requestWriting(document, project)) {
            throw new IOException(name + " cannot be written");
        }
        replaceChanged(document, text);
        documents.saveDocument(document);
    }

    // Only the part that differs, so that the caret and the folds stay.
    private static void replaceChanged(Document document, String text) {
        CharSequence old = document.getCharsSequence();
        int shorter = Math.min(old.length(), text.length());
        int start = 0;
        while (start < shorter && old.charAt(start) == text.charAt(start)) start++;
        int end = 0;
        while (end < shorter - start && old.charAt(old.length() - 1 - end) == text.charAt(text.length() - 1 - end)) end++;
        if (start == old.length() && start == text.length()) return;
        document.replaceString(start, old.length() - end, text.substring(start, text.length() - end));
    }
}
