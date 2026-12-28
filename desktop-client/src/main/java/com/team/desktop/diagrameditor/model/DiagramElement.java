package com.team.desktop.diagrameditor.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class DiagramElement {

    private String id;
    private ShapeType type;
    private double x;
    private double y;
    private double width;
    private double height;
    private String name;
    private String parentId;
    private List<String> attributes = new ArrayList<>();
    private List<String> methods = new ArrayList<>();

    public DiagramElement() {
    }

    public DiagramElement(ShapeType type, double x, double y) {
        this.id = UUID.randomUUID().toString();
        this.type = type;
        this.x = x;
        this.y = y;
        this.width = type.getDefaultWidth();
        this.height = type.getDefaultHeight();
        this.name = type.getDefaultName();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public ShapeType getType() { return type; }
    public void setType(ShapeType type) { this.type = type; }

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public double getWidth() { return width; }
    public void setWidth(double width) { this.width = width; }

    public double getHeight() { return height; }
    public void setHeight(double height) { this.height = height; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name; }

    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }

    public List<String> getAttributes() { return attributes; }
    public void setAttributes(List<String> attributes) { this.attributes = attributes == null ? new ArrayList<>() : new ArrayList<>(attributes); }

    public List<String> getMethods() { return methods; }
    public void setMethods(List<String> methods) { this.methods = methods == null ? new ArrayList<>() : new ArrayList<>(methods); }
}
