package com.team.desktop.diagrameditor.view;

import java.util.ArrayDeque;
import java.util.Deque;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;

public class History {

    private static final int LIMIT = 100;

    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();
    private final ReadOnlyBooleanWrapper canUndo = new ReadOnlyBooleanWrapper();
    private final ReadOnlyBooleanWrapper canRedo = new ReadOnlyBooleanWrapper();

    public void record(String before, String after) {
        if (before == null || before.equals(after)) {
            return;
        }
        undoStack.push(before);
        if (undoStack.size() > LIMIT) {
            undoStack.removeLast();
        }
        redoStack.clear();
        refresh();
    }

    public String undo(String current) {
        if (undoStack.isEmpty()) {
            return null;
        }
        redoStack.push(current);
        String previous = undoStack.pop();
        refresh();
        return previous;
    }

    public String redo(String current) {
        if (redoStack.isEmpty()) {
            return null;
        }
        undoStack.push(current);
        String next = redoStack.pop();
        refresh();
        return next;
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
        refresh();
    }

    public ReadOnlyBooleanProperty canUndoProperty() {
        return canUndo.getReadOnlyProperty();
    }

    public ReadOnlyBooleanProperty canRedoProperty() {
        return canRedo.getReadOnlyProperty();
    }

    private void refresh() {
        canUndo.set(!undoStack.isEmpty());
        canRedo.set(!redoStack.isEmpty());
    }
}
