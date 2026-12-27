package com.team.desktop.diagrameditor.model;

import java.util.UUID;

/**
 * Une forme posée sur le diagramme : son type, sa position, sa taille et son nom.
 * C'est ce qui sera enregistré en JSON.
 */
public class DiagramElement {

    private String id;
    private ShapeType type;
    private double x;
    private double y;
    private double width;
    private double height;
    private String name;
    private String packageId;

    /** Constructeur vide, nécessaire pour relire le JSON plus tard. */
    public DiagramElement() {
    }

    /**
     * Crée une nouvelle forme à la position donnée,
     * avec la taille et le nom par défaut de son type.
     */
    public DiagramElement(ShapeType type, double x, double y) {
        this.id = UUID.randomUUID().toString();
        this.type = type;
        this.x = x;
        this.y = y;

        switch (type) {
            case CLASS -> setDefaults(160, 100, "Classe");
            case INTERFACE -> setDefaults(160, 100, "Interface");
            case ABSTRACT_CLASS -> setDefaults(160, 100, "ClasseAbstraite");
            case ENUMERATION -> setDefaults(160, 100, "Enumeration");
            case PACKAGE -> setDefaults(240, 160, "Package");
            case NOTE -> setDefaults(160, 80, "Note");
        }
    }

    private void setDefaults(double width, double height, String name) {
        this.width = width;
        this.height = height;
        this.name = name;
    }

    // ---------- Getters et setters ----------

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
    public void setName(String name) { this.name = name; }

    public String getPackageId() { return packageId; }
    public void setPackageId(String packageId) { this.packageId = packageId; }
}