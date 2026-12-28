package com.team.desktop.diagrameditor.view;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.team.desktop.diagrameditor.model.Diagram;
import com.team.desktop.diagrameditor.model.DiagramElement;
import com.team.desktop.diagrameditor.model.DiagramKind;
import com.team.desktop.diagrameditor.model.DiagramLink;
import com.team.desktop.diagrameditor.model.LinkType;
import com.team.desktop.diagrameditor.model.LinkRoute;
import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.Rectangle;

public class DrawingArea extends Pane {

    public static final double GRID_SIZE = 20;
    public static final double WIDTH = 5000;
    public static final double HEIGHT = 5000;

    private static final int MAJOR_GRID_EVERY = 5;

    private enum DragMode { NONE, MOVE, RESIZE, LASSO, MESSAGE, LINK }

    private final Group containerLayer = new Group();
    private final Group linkLayer = new Group();
    private final Group shapeLayer = new Group();
    private final Map<String, ShapeView> shapeViews = new LinkedHashMap<>();
    private final Map<String, LinkView> linkViews = new LinkedHashMap<>();
    private final History history = new History();
    private final TextEditor textEditor;
    private final ContextMenu contextMenu = new ContextMenu();

    private Diagram diagram = new Diagram(DiagramKind.CLASS);
    private Runnable onChanged = () -> { };
    private boolean editable = true;
    private boolean panning;

    private LinkType activeLinkType;
    private ShapeType activeShapeType;
    private ShapeView linkSource;
    private double linkSourceY;

    private final Set<ShapeView> selectedShapes = new LinkedHashSet<>();
    private final Set<LinkView> selectedLinks = new LinkedHashSet<>();

    private DragMode dragMode = DragMode.NONE;
    private String dragBefore;
    private String editBefore;
    private ResizeHandle activeHandle;
    private ShapeView dragTarget;
    private LinkView dragLink;
    private double pressX;
    private double pressY;
    private double startX;
    private double startY;
    private double startWidth;
    private double startHeight;
    private double startBendX;
    private double startBendY;
    private double groupMinX;
    private double groupMinY;
    private double groupMaxX;
    private double groupMaxY;
    private final Map<DiagramElement, Point2D> moveStarts = new LinkedHashMap<>();
    private final Map<DiagramLink, Double> messageStarts = new HashMap<>();
    private final Map<DiagramLink, Point2D> bendStarts = new HashMap<>();
    private Rectangle lasso;

    public DrawingArea() {
        setPrefSize(WIDTH, HEIGHT);
        setMinSize(WIDTH, HEIGHT);
        setMaxSize(WIDTH, HEIGHT);
        setBackground(new Background(new BackgroundFill(DiagramStyle.SHEET, null, null)));

        getChildren().addAll(createGrid(GRID_SIZE, DiagramStyle.GRID),
                createGrid(GRID_SIZE * MAJOR_GRID_EVERY, DiagramStyle.GRID_MAJOR),
                containerLayer, linkLayer, shapeLayer);

        textEditor = new TextEditor(this, this::onTextCommitted);

        setupDrop();
        setupMouse();
        setOnContextMenuRequested(this::showContextMenu);
    }

    public Diagram getDiagram() {
        return diagram;
    }

    public void load(Diagram newDiagram) {
        activeLinkType = null;
        activeShapeType = null;
        setCursor(null);
        rebuild(newDiagram);
        history.clear();
    }

    public void setOnChanged(Runnable listener) {
        onChanged = listener == null ? () -> { } : listener;
    }

    public boolean isEditable() {
        return editable;
    }

    public void setEditable(boolean editable) {
        this.editable = editable;
        if (!editable) {
            textEditor.cancel();
            setActiveLinkType(null);
            setActiveShapeType(null);
            clearSelection();
        }
    }

    public void setPanning(boolean panning) {
        this.panning = panning;
    }

    public ReadOnlyBooleanProperty canUndoProperty() {
        return history.canUndoProperty();
    }

    public ReadOnlyBooleanProperty canRedoProperty() {
        return history.canRedoProperty();
    }

    public void undo() {
        textEditor.commit();
        String previous = history.undo(diagram.toJson());
        if (previous != null) {
            rebuild(Diagram.fromJson(previous, diagram.getKind()));
            onChanged.run();
        }
    }

    public void redo() {
        textEditor.commit();
        String next = history.redo(diagram.toJson());
        if (next != null) {
            rebuild(Diagram.fromJson(next, diagram.getKind()));
            onChanged.run();
        }
    }

    public void commitPendingEdit() {
        textEditor.commit();
    }

    public boolean isEditingText() {
        return textEditor.isEditing();
    }

    public void setActiveLinkType(LinkType type) {
        activeLinkType = editable ? type : null;
        if (activeLinkType != null) {
            activeShapeType = null;
        }
        clearLinkSource();
        clearSelection();
        setCursor(activeLinkType == null ? null : Cursor.CROSSHAIR);
    }

    public void setActiveShapeType(ShapeType type) {
        activeShapeType = editable ? type : null;
        if (activeShapeType != null) {
            activeLinkType = null;
            clearLinkSource();
            clearSelection();
        }
        setCursor(activeShapeType == null ? null : Cursor.CROSSHAIR);
    }

    public void selectAll() {
        if (!editable) {
            return;
        }
        textEditor.commit();
        shapeViews.values().forEach(view -> addToSelection(view));
        linkViews.values().forEach(view -> addToSelection(view));
        refreshHandles();
    }

    public void clearSelection() {
        selectedShapes.forEach(view -> view.setSelected(false));
        selectedLinks.forEach(view -> view.setSelected(false));
        selectedShapes.clear();
        selectedLinks.clear();
    }

    public void cancelInteraction() {
        clearLinkSource();
        activeShapeType = null;
        clearSelection();
    }

    public void deleteSelection() {
        if (!editable || (selectedShapes.isEmpty() && selectedLinks.isEmpty())) {
            return;
        }
        textEditor.cancel();
        change(() -> {
            Set<String> removedIds = new HashSet<>();
            selectedShapes.forEach(view -> removedIds.add(view.getElement().getId()));

            List<LinkView> linksToRemove = new ArrayList<>(selectedLinks);
            for (LinkView view : linkViews.values()) {
                if (removedIds.stream().anyMatch(view::connects) && !linksToRemove.contains(view)) {
                    linksToRemove.add(view);
                }
            }
            for (LinkView view : linksToRemove) {
                removeLink(view);
            }
            for (ShapeView view : new ArrayList<>(selectedShapes)) {
                removeShape(view);
            }
            selectedShapes.clear();
            selectedLinks.clear();
            updateContainment();
            sortContainers();
        });
    }

    private Path createGrid(double step, Color color) {
        Path grid = new Path();
        for (double x = 0; x <= WIDTH; x += step) {
            grid.getElements().addAll(new MoveTo(x, 0), new LineTo(x, HEIGHT));
        }
        for (double y = 0; y <= HEIGHT; y += step) {
            grid.getElements().addAll(new MoveTo(0, y), new LineTo(WIDTH, y));
        }
        grid.setStroke(color);
        grid.setStrokeWidth(1);
        grid.setMouseTransparent(true);
        return grid;
    }

    private void setupDrop() {
        setOnDragOver(event -> {
            ShapeType type = droppedType(event.getDragboard());
            if (editable && type != null && diagram.getKind().getShapeTypes().contains(type)) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });

        setOnDragDropped(event -> {
            ShapeType type = droppedType(event.getDragboard());
            boolean success = editable && type != null && diagram.getKind().getShapeTypes().contains(type);
            if (success) {
                Point2D position = sceneToLocal(event.getSceneX(), event.getSceneY());
                addShape(type, position.getX(), position.getY());
            }
            event.setDropCompleted(success);
            event.consume();
        });
    }

    private void addShape(ShapeType type, double x, double y) {
        DiagramElement element = new DiagramElement(type, 0, 0);
        element.setX(clamp(snapToGrid(x - element.getWidth() / 2), 0, WIDTH - element.getWidth()));
        element.setY(clamp(snapToGrid(y - element.getHeight() / 2), 0, HEIGHT - element.getHeight()));
        change(() -> {
            diagram.getElements().add(element);
            ShapeView view = createShapeView(element);
            updateContainment();
            sortContainers();
            clearSelection();
            addToSelection(view);
            refreshHandles();
        });
    }

    private static ShapeType droppedType(Dragboard dragboard) {
        if (!dragboard.hasContent(ShapePalette.SHAPE_TYPE_FORMAT)) {
            return null;
        }
        try {
            return ShapeType.valueOf((String) dragboard.getContent(ShapePalette.SHAPE_TYPE_FORMAT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void rebuild(Diagram newDiagram) {
        textEditor.cancel();
        contextMenu.hide();
        clearLinkSource();
        selectedShapes.clear();
        selectedLinks.clear();
        containerLayer.getChildren().clear();
        linkLayer.getChildren().clear();
        shapeLayer.getChildren().clear();
        shapeViews.clear();
        linkViews.clear();

        diagram = newDiagram;
        for (DiagramElement element : diagram.getElements()) {
            createShapeView(element);
        }
        diagram.getLinks().removeIf(link -> !shapeViews.containsKey(link.getSourceId())
                || !shapeViews.containsKey(link.getTargetId()));
        for (DiagramLink link : diagram.getLinks()) {
            createLinkView(link);
        }
        sortContainers();
    }

    private ShapeView createShapeView(DiagramElement element) {
        ShapeView view = new ShapeView(element);
        shapeViews.put(element.getId(), view);
        if (element.getType().isContainer()) {
            containerLayer.getChildren().add(view);
        } else {
            shapeLayer.getChildren().add(view);
        }
        return view;
    }

    private LinkView createLinkView(DiagramLink link) {
        DiagramElement source = shapeViews.get(link.getSourceId()).getElement();
        DiagramElement target = shapeViews.get(link.getTargetId()).getElement();
        LinkView view = new LinkView(link, source, target);
        linkViews.put(link.getId(), view);
        linkLayer.getChildren().add(view);
        return view;
    }

    private void removeShape(ShapeView view) {
        shapeViews.remove(view.getElement().getId());
        diagram.getElements().remove(view.getElement());
        containerLayer.getChildren().remove(view);
        shapeLayer.getChildren().remove(view);
        selectedShapes.remove(view);
    }

    private void removeLink(LinkView view) {
        linkViews.remove(view.getLink().getId());
        diagram.getLinks().remove(view.getLink());
        linkLayer.getChildren().remove(view);
        selectedLinks.remove(view);
    }

    private void change(Runnable action) {
        String before = diagram.toJson();
        action.run();
        commitChange(before);
    }

    private void commitChange(String before) {
        if (before == null) {
            return;
        }
        String after = diagram.toJson();
        if (!after.equals(before)) {
            history.record(before, after);
            onChanged.run();
        }
    }

    private String findContainer(DiagramElement element) {
        DiagramElement best = null;
        for (Node node : containerLayer.getChildren()) {
            DiagramElement candidate = ((ShapeView) node).getElement();
            if (candidate != element
                    && area(candidate) > area(element)
                    && contains(candidate, element)
                    && (best == null || area(candidate) < area(best))) {
                best = candidate;
            }
        }
        return best == null ? null : best.getId();
    }

    private void updateContainment() {
        for (ShapeView view : shapeViews.values()) {
            view.getElement().setParentId(findContainer(view.getElement()));
        }
    }

    private void sortContainers() {
        List<Node> ordered = new ArrayList<>(containerLayer.getChildren());
        ordered.sort(Comparator.comparingDouble((Node node) -> area(((ShapeView) node).getElement())).reversed());
        if (!ordered.equals(containerLayer.getChildren())) {
            containerLayer.getChildren().setAll(ordered);
        }
    }

    private List<DiagramElement> descendantsOf(DiagramElement parent) {
        List<DiagramElement> descendants = new ArrayList<>();
        for (ShapeView view : shapeViews.values()) {
            DiagramElement child = view.getElement();
            if (parent.getId().equals(child.getParentId())) {
                descendants.add(child);
                descendants.addAll(descendantsOf(child));
            }
        }
        return descendants;
    }

    private void clearLinkSource() {
        if (linkSource != null) {
            linkSource.setHighlighted(false);
            linkSource = null;
        }
    }

    private void handleLinkClick(ShapeView clicked, double y) {
        if (clicked == null) {
            clearLinkSource();
            return;
        }
        if (activeLinkType.isMessage() && !clicked.getType().acceptsMessages()) {
            return;
        }
        if (linkSource == null) {
            linkSource = clicked;
            linkSourceY = snapToGrid(y);
            linkSource.setHighlighted(true);
            return;
        }
        if (clicked == linkSource && !activeLinkType.allowsReflexive()) {
            return;
        }
        DiagramLink link = new DiagramLink(activeLinkType,
                linkSource.getElement().getId(), clicked.getElement().getId());
        if (activeLinkType.isMessage()) {
            link.setY(linkSourceY);
        }
        change(() -> {
            diagram.getLinks().add(link);
            createLinkView(link);
        });
        clearLinkSource();
    }

    private ShapeView findShape(Node node) {
        while (node != null && node != this) {
            if (node instanceof ShapeView shape) {
                return shape;
            }
            node = node.getParent();
        }
        return null;
    }

    private LinkView findLink(Node node) {
        while (node != null && node != this) {
            if (node instanceof LinkView link) {
                return link;
            }
            node = node.getParent();
        }
        return null;
    }

    private void updateLinks() {
        linkViews.values().forEach(LinkView::update);
    }

    private void setupMouse() {
        addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            Node node = event.getPickResult().getIntersectedNode();
            if (textEditor.owns(node)) {
                return;
            }
            textEditor.commit();
            contextMenu.hide();
            if (panning || !editable || activeLinkType != null || activeShapeType != null) {
                return;
            }
            if (event.getButton() == MouseButton.SECONDARY) {
                selectForContextMenu(node);
                return;
            }
            if (event.getButton() != MouseButton.PRIMARY) {
                return;
            }
            boolean additive = event.isShortcutDown();

            if (node != null && node.getUserData() instanceof ResizeHandle handle) {
                ShapeView owner = findShape(node);
                if (owner != null) {
                    startResize(owner, handle, event);
                    event.consume();
                    return;
                }
            }

            ShapeView shape = findShape(node);
            if (shape != null) {
                if (additive) {
                    toggle(shape);
                } else {
                    if (!shape.isSelected()) {
                        selectOnly(shape);
                    }
                    startMove(shape, event);
                }
                event.consume();
                return;
            }

            LinkView link = findLink(node);
            if (link != null) {
                if (additive) {
                    toggle(link);
                } else {
                    if (!link.isSelected()) {
                        selectOnly(link);
                    }
                    if (selectedShapes.isEmpty() && selectedLinks.size() == 1) {
                        if (link.getLink().getType().isMessage()) {
                            startMessageMove(link, event);
                        } else if (!link.getLink().isReflexive()) {
                            startLinkMove(link, event);
                        }
                    }
                }
                event.consume();
                return;
            }

            if (!additive) {
                clearSelection();
            }
            startLasso(event);
            event.consume();
        });

        addEventHandler(MouseEvent.DRAG_DETECTED, event -> {
            if (dragMode != DragMode.NONE) {
                event.consume();
            }
        });

        addEventHandler(MouseEvent.MOUSE_DRAGGED, event -> {
            switch (dragMode) {
                case MOVE -> move(event);
                case RESIZE -> resize(event);
                case LASSO -> updateLasso(event);
                case MESSAGE -> moveMessage(event);
                case LINK -> moveLink(event);
                case NONE -> {
                    return;
                }
            }
            event.consume();
        });

        addEventHandler(MouseEvent.MOUSE_RELEASED, event -> {
            if (dragMode == DragMode.NONE) {
                return;
            }
            DragMode finished = dragMode;
            dragMode = DragMode.NONE;
            if (finished == DragMode.LASSO) {
                finishLasso();
            } else {
                if (finished != DragMode.MESSAGE) {
                    updateContainment();
                    sortContainers();
                }
                commitChange(dragBefore);
            }
            dragBefore = null;
            activeHandle = null;
            dragTarget = null;
            dragLink = null;
            moveStarts.clear();
            messageStarts.clear();
            bendStarts.clear();
            event.consume();
        });

        addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.getButton() != MouseButton.PRIMARY || !event.isStillSincePress()) {
                return;
            }
            Node node = event.getPickResult().getIntersectedNode();
            if (activeLinkType != null) {
                handleLinkClick(findShape(node), event.getY());
                event.consume();
                return;
            }
            if (activeShapeType != null && editable && !panning) {
                Point2D position = sceneToLocal(event.getSceneX(), event.getSceneY());
                addShape(activeShapeType, position.getX(), position.getY());
                event.consume();
                return;
            }
            if (!editable || panning || event.getClickCount() != 2) {
                return;
            }
            ShapeView shape = findShape(node);
            if (shape != null) {
                Point2D local = shape.sceneToLocal(event.getSceneX(), event.getSceneY());
                TextZone zone = shape.zoneAt(local.getX(), local.getY());
                if (zone != null) {
                    startTextEdit(shape, zone);
                }
                event.consume();
                return;
            }
            LinkView link = findLink(node);
            if (link != null) {
                editLinkText(link);
                event.consume();
            }
        });
    }

    private void startTextEdit(ShapeView shape, TextZone zone) {
        textEditor.commit();
        editBefore = diagram.toJson();
        textEditor.start(shape, zone);
    }

    private void onTextCommitted(ShapeView view) {
        fitShape(view);
        updateLinks();
        updateContainment();
        sortContainers();
        commitChange(editBefore);
        editBefore = null;
    }

    private void editLinkText(LinkView view) {
        String before = diagram.toJson();
        if (LinkLabelDialog.edit(view.getLink(), getScene())) {
            view.update();
            commitChange(before);
        }
    }

    private void selectOnly(ShapeView view) {
        clearSelection();
        addToSelection(view);
        refreshHandles();
    }

    private void selectOnly(LinkView view) {
        clearSelection();
        addToSelection(view);
        refreshHandles();
    }

    private void addToSelection(ShapeView view) {
        if (selectedShapes.add(view)) {
            view.setSelected(true);
        }
    }

    private void addToSelection(LinkView view) {
        if (selectedLinks.add(view)) {
            view.setSelected(true);
        }
    }

    private void toggle(ShapeView view) {
        if (selectedShapes.remove(view)) {
            view.setSelected(false);
        } else {
            addToSelection(view);
        }
        refreshHandles();
    }

    private void toggle(LinkView view) {
        if (selectedLinks.remove(view)) {
            view.setSelected(false);
        } else {
            addToSelection(view);
        }
        refreshHandles();
    }

    private void refreshHandles() {
        boolean single = selectedShapes.size() == 1;
        selectedShapes.forEach(view -> view.setHandlesVisible(single));
    }

    private void selectForContextMenu(Node node) {
        ShapeView shape = findShape(node);
        if (shape != null) {
            if (!shape.isSelected()) {
                selectOnly(shape);
            }
            return;
        }
        LinkView link = findLink(node);
        if (link != null) {
            if (!link.isSelected()) {
                selectOnly(link);
            }
            return;
        }
        clearSelection();
    }

    private void startMove(ShapeView anchor, MouseEvent event) {
        dragMode = DragMode.MOVE;
        dragBefore = diagram.toJson();
        dragTarget = anchor;
        pressX = event.getX();
        pressY = event.getY();
        moveStarts.clear();
        messageStarts.clear();
        bendStarts.clear();

        for (ShapeView view : selectedShapes) {
            DiagramElement element = view.getElement();
            moveStarts.putIfAbsent(element, new Point2D(element.getX(), element.getY()));
            for (DiagramElement child : descendantsOf(element)) {
                moveStarts.putIfAbsent(child, new Point2D(child.getX(), child.getY()));
            }
        }

        Set<String> movedIds = new HashSet<>();
        moveStarts.keySet().forEach(element -> movedIds.add(element.getId()));
        for (LinkView view : linkViews.values()) {
            DiagramLink link = view.getLink();
            if (link.getType().isMessage() && movedIds.contains(link.getSourceId()) && movedIds.contains(link.getTargetId())) {
                messageStarts.put(link, link.getY());
            } else if (!link.getType().isMessage() && link.getRoute() != LinkRoute.STRAIGHT
                    && movedIds.contains(link.getSourceId()) && movedIds.contains(link.getTargetId())) {
                DiagramElement source = shapeViews.get(link.getSourceId()).getElement();
                DiagramElement target = shapeViews.get(link.getTargetId()).getElement();
                bendStarts.put(link, new Point2D(
                        link.getBendX() == null
                                ? (source.getX() + source.getWidth() / 2 + target.getX() + target.getWidth() / 2) / 2
                                : link.getBendX(),
                        link.getBendY() == null
                                ? (source.getY() + source.getHeight() / 2 + target.getY() + target.getHeight() / 2) / 2
                                : link.getBendY()));
            }
        }

        groupMinX = Double.MAX_VALUE;
        groupMinY = Double.MAX_VALUE;
        groupMaxX = 0;
        groupMaxY = 0;
        for (DiagramElement element : moveStarts.keySet()) {
            groupMinX = Math.min(groupMinX, element.getX());
            groupMinY = Math.min(groupMinY, element.getY());
            groupMaxX = Math.max(groupMaxX, element.getX() + element.getWidth());
            groupMaxY = Math.max(groupMaxY, element.getY() + element.getHeight());
        }
    }

    private void move(MouseEvent event) {
        Point2D start = moveStarts.get(dragTarget.getElement());
        double offsetX = snapToGrid(start.getX() + event.getX() - pressX) - start.getX();
        double offsetY = snapToGrid(start.getY() + event.getY() - pressY) - start.getY();
        offsetX = clamp(offsetX, -groupMinX, WIDTH - groupMaxX);
        offsetY = clamp(offsetY, -groupMinY, HEIGHT - groupMaxY);

        for (Map.Entry<DiagramElement, Point2D> entry : moveStarts.entrySet()) {
            DiagramElement moved = entry.getKey();
            moved.setX(entry.getValue().getX() + offsetX);
            moved.setY(entry.getValue().getY() + offsetY);
            shapeViews.get(moved.getId()).refresh();
        }
        for (Map.Entry<DiagramLink, Double> entry : messageStarts.entrySet()) {
            entry.getKey().setY(entry.getValue() + offsetY);
        }
        for (Map.Entry<DiagramLink, Point2D> entry : bendStarts.entrySet()) {
            entry.getKey().setBendX(entry.getValue().getX() + offsetX);
            entry.getKey().setBendY(entry.getValue().getY() + offsetY);
        }
        updateLinks();
    }

    private void startLinkMove(LinkView view, MouseEvent event) {
        dragMode = DragMode.LINK;
        dragBefore = diagram.toJson();
        dragLink = view;
        pressX = event.getX();
        pressY = event.getY();
        DiagramLink link = view.getLink();
        DiagramElement source = shapeViews.get(link.getSourceId()).getElement();
        DiagramElement target = shapeViews.get(link.getTargetId()).getElement();
        startBendX = link.getBendX() == null
                ? (source.getX() + source.getWidth() / 2 + target.getX() + target.getWidth() / 2) / 2
                : link.getBendX();
        startBendY = link.getBendY() == null
                ? (source.getY() + source.getHeight() / 2 + target.getY() + target.getHeight() / 2) / 2
                : link.getBendY();
    }

    private void moveLink(MouseEvent event) {
        DiagramLink link = dragLink.getLink();
        if (link.getRoute() == LinkRoute.STRAIGHT) {
            link.setRoute(LinkRoute.BENT);
        }
        link.setBendX(clamp(snapToGrid(startBendX + event.getX() - pressX), 0, WIDTH));
        link.setBendY(clamp(snapToGrid(startBendY + event.getY() - pressY), 0, HEIGHT));
        dragLink.update();
    }

    private void startMessageMove(LinkView view, MouseEvent event) {
        dragMode = DragMode.MESSAGE;
        dragBefore = diagram.toJson();
        dragLink = view;
        pressY = event.getY();
        startY = view.getLink().getY();
    }

    private void moveMessage(MouseEvent event) {
        double y = clamp(snapToGrid(startY + event.getY() - pressY), GRID_SIZE, HEIGHT - GRID_SIZE);
        dragLink.getLink().setY(y);
        dragLink.update();
    }

    private void startResize(ShapeView view, ResizeHandle handle, MouseEvent event) {
        dragMode = DragMode.RESIZE;
        dragBefore = diagram.toJson();
        dragTarget = view;
        activeHandle = handle;
        pressX = event.getX();
        pressY = event.getY();

        DiagramElement element = view.getElement();
        startX = element.getX();
        startY = element.getY();
        startWidth = element.getWidth();
        startHeight = element.getHeight();
    }

    private void resize(MouseEvent event) {
        DiagramElement element = dragTarget.getElement();
        double dx = event.getX() - pressX;
        double dy = event.getY() - pressY;
        double minWidth = minWidth(dragTarget);
        double minHeight = minHeight(dragTarget);

        double startRight = startX + startWidth;
        double startBottom = startY + startHeight;
        double left = startX;
        double top = startY;
        double right = startRight;
        double bottom = startBottom;

        if (activeHandle.movesLeft()) {
            left = clamp(snapToGrid(startX + dx), 0, startRight - minWidth);
        }
        if (activeHandle.movesRight()) {
            right = clamp(snapToGrid(startRight + dx), startX + minWidth, WIDTH);
        }
        if (activeHandle.movesTop()) {
            top = clamp(snapToGrid(startY + dy), 0, startBottom - minHeight);
        }
        if (activeHandle.movesBottom()) {
            bottom = clamp(snapToGrid(startBottom + dy), startY + minHeight, HEIGHT);
        }

        element.setX(left);
        element.setY(top);
        element.setWidth(right - left);
        element.setHeight(bottom - top);
        dragTarget.refresh();
        updateLinks();
    }

    private void startLasso(MouseEvent event) {
        dragMode = DragMode.LASSO;
        pressX = event.getX();
        pressY = event.getY();
        lasso = new Rectangle(pressX, pressY, 0, 0);
        lasso.setFill(Color.rgb(201, 161, 74, 0.10));
        lasso.setStroke(DiagramStyle.GOLD);
        lasso.setStrokeWidth(1.2);
        lasso.getStrokeDashArray().addAll(6.0, 4.0);
        lasso.setMouseTransparent(true);
        getChildren().add(lasso);
    }

    private void updateLasso(MouseEvent event) {
        double x = clamp(event.getX(), 0, WIDTH);
        double y = clamp(event.getY(), 0, HEIGHT);
        lasso.setX(Math.min(x, pressX));
        lasso.setY(Math.min(y, pressY));
        lasso.setWidth(Math.abs(x - pressX));
        lasso.setHeight(Math.abs(y - pressY));
    }

    private void finishLasso() {
        double left = lasso.getX();
        double top = lasso.getY();
        double right = left + lasso.getWidth();
        double bottom = top + lasso.getHeight();
        getChildren().remove(lasso);
        lasso = null;
        if (right - left < 3 && bottom - top < 3) {
            return;
        }

        for (ShapeView view : shapeViews.values()) {
            DiagramElement element = view.getElement();
            if (element.getX() >= left && element.getY() >= top
                    && element.getX() + element.getWidth() <= right
                    && element.getY() + element.getHeight() <= bottom) {
                addToSelection(view);
            }
        }
        Set<String> selectedIds = new HashSet<>();
        selectedShapes.forEach(view -> selectedIds.add(view.getElement().getId()));
        for (LinkView view : linkViews.values()) {
            DiagramLink link = view.getLink();
            if (selectedIds.contains(link.getSourceId()) && selectedIds.contains(link.getTargetId())) {
                addToSelection(view);
            }
        }
        refreshHandles();
    }

    private void showContextMenu(ContextMenuEvent event) {
        event.consume();
        if (!editable || activeLinkType != null) {
            return;
        }
        textEditor.commit();
        selectForContextMenu(event.getPickResult().getIntersectedNode());
        contextMenu.getItems().clear();

        if (selectedShapes.size() == 1 && selectedLinks.isEmpty()) {
            addShapeItems(selectedShapes.iterator().next());
        } else if (selectedLinks.size() == 1 && selectedShapes.isEmpty()) {
            addLinkItems(selectedLinks.iterator().next());
        }

        int count = selectedShapes.size() + selectedLinks.size();
        if (count > 0) {
            if (!contextMenu.getItems().isEmpty()) {
                contextMenu.getItems().add(new SeparatorMenuItem());
            }
            MenuItem delete = new MenuItem(count == 1 ? "Supprimer" : "Supprimer la sélection (" + count + ")");
            delete.setOnAction(action -> deleteSelection());
            contextMenu.getItems().add(delete);
        } else {
            MenuItem selectAll = new MenuItem("Tout sélectionner");
            selectAll.setOnAction(action -> selectAll());
            selectAll.setDisable(shapeViews.isEmpty());
            contextMenu.getItems().add(selectAll);
        }
        contextMenu.show(this, event.getScreenX(), event.getScreenY());
    }

    private void addShapeItems(ShapeView view) {
        ShapeType current = view.getType();
        List<ShapeType> alternatives = new ArrayList<>();
        if (current.isClassifier()) {
            for (ShapeType type : diagram.getKind().getShapeTypes()) {
                if (type.isClassifier() && type != current) {
                    alternatives.add(type);
                }
            }
        } else if (current.isLifeline()) {
            alternatives.add(current == ShapeType.LIFELINE ? ShapeType.ACTOR_LIFELINE : ShapeType.LIFELINE);
        }
        if (!alternatives.isEmpty()) {
            Menu convert = new Menu("Changer en");
            for (ShapeType type : alternatives) {
                MenuItem item = new MenuItem(type.getLabel());
                item.setOnAction(action -> changeShapeType(view, type));
                convert.getItems().add(item);
            }
            contextMenu.getItems().add(convert);
        }

        if (current.hasName()) {
            MenuItem edit = new MenuItem("Modifier le texte");
            edit.setOnAction(action -> startTextEdit(view, TextZone.NAME));
            contextMenu.getItems().add(edit);
        }
    }

    private void addLinkItems(LinkView view) {
        DiagramLink link = view.getLink();
        Menu typeMenu = new Menu("Type");
        ToggleGroup group = new ToggleGroup();
        for (LinkType type : diagram.getKind().getLinkTypes()) {
            if (type.isMessage() != link.getType().isMessage()) {
                continue;
            }
            RadioMenuItem item = new RadioMenuItem(type.getLabel());
            item.setToggleGroup(group);
            item.setSelected(type == link.getType());
            item.setDisable(link.isReflexive() && !type.allowsReflexive());
            item.setOnAction(action -> change(() -> view.setType(type)));
            typeMenu.getItems().add(item);
        }

        MenuItem text = new MenuItem("Modifier le texte…");
        text.setOnAction(action -> editLinkText(view));

        MenuItem reverse = new MenuItem("Inverser le sens");
        reverse.setDisable(link.isReflexive());
        reverse.setOnAction(action -> change(view::reverse));

        if (!link.getType().isMessage() && !link.isReflexive()) {
            Menu routeMenu = new Menu("Tracé");
            ToggleGroup routes = new ToggleGroup();
            for (LinkRoute route : LinkRoute.values()) {
                RadioMenuItem item = new RadioMenuItem(switch (route) {
                    case STRAIGHT -> "Droit";
                    case BENT -> "Angle libre";
                    case ORTHOGONAL -> "Perpendiculaire";
                });
                item.setToggleGroup(routes);
                item.setSelected(route == link.getRoute());
                item.setOnAction(action -> change(() -> {
                    link.setRoute(route);
                    if (route == LinkRoute.STRAIGHT) {
                        link.setBendX(null);
                        link.setBendY(null);
                    }
                    view.update();
                }));
                routeMenu.getItems().add(item);
            }
            contextMenu.getItems().add(routeMenu);
        }
        contextMenu.getItems().addAll(typeMenu, text, reverse);
    }

    private void changeShapeType(ShapeView view, ShapeType type) {
        change(() -> {
            DiagramElement element = view.getElement();
            if (element.getName().equals(element.getType().getDefaultName())) {
                element.setName(type.getDefaultName());
            }
            element.setType(type);
            view.refresh();
            fitShape(view);
            updateLinks();
            updateContainment();
        });
    }

    private void fitShape(ShapeView view) {
        DiagramElement element = view.getElement();
        element.setWidth(Math.max(element.getWidth(), minWidth(view)));
        element.setHeight(Math.max(element.getHeight(), minHeight(view)));
        element.setX(clamp(element.getX(), 0, WIDTH - element.getWidth()));
        element.setY(clamp(element.getY(), 0, HEIGHT - element.getHeight()));
        view.refresh();
    }

    private static double minWidth(ShapeView view) {
        double required = view.requiredWidth();
        return Math.max(view.getType().getMinWidth(), required > 0 ? snapUp(required) : 0);
    }

    private static double minHeight(ShapeView view) {
        double required = view.requiredHeight();
        return Math.max(view.getType().getMinHeight(), required > 0 ? snapUp(required) : 0);
    }

    private static boolean contains(DiagramElement outer, DiagramElement inner) {
        return inner.getX() >= outer.getX()
                && inner.getY() >= outer.getY()
                && inner.getX() + inner.getWidth() <= outer.getX() + outer.getWidth()
                && inner.getY() + inner.getHeight() <= outer.getY() + outer.getHeight();
    }

    private static double area(DiagramElement element) {
        return element.getWidth() * element.getHeight();
    }

    private static double snapUp(double value) {
        return Math.ceil(value / GRID_SIZE) * GRID_SIZE;
    }

    private static double snapToGrid(double value) {
        return Math.round(value / GRID_SIZE) * GRID_SIZE;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
