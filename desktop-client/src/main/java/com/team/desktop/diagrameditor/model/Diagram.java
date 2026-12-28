package com.team.desktop.diagrameditor.model;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

public class Diagram {

    private static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private DiagramKind kind = DiagramKind.CLASS;
    private List<DiagramElement> elements = new ArrayList<>();
    private List<DiagramLink> links = new ArrayList<>();

    public Diagram() {
    }

    public Diagram(DiagramKind kind) {
        this.kind = kind;
    }

    public DiagramKind getKind() { return kind; }
    public void setKind(DiagramKind kind) { this.kind = kind; }

    public List<DiagramElement> getElements() { return elements; }
    public void setElements(List<DiagramElement> elements) { this.elements = elements == null ? new ArrayList<>() : new ArrayList<>(elements); }

    public List<DiagramLink> getLinks() { return links; }
    public void setLinks(List<DiagramLink> links) { this.links = links == null ? new ArrayList<>() : new ArrayList<>(links); }

    public String toJson() {
        try {
            return JSON.writeValueAsString(this);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible d'écrire le diagramme en JSON", e);
        }
    }

    public static Diagram fromJson(String json, DiagramKind fallbackKind) {
        if (json == null || json.isBlank()) {
            return new Diagram(fallbackKind);
        }
        try {
            Diagram diagram = JSON.readValue(json, Diagram.class);
            if (diagram.getKind() == null) {
                diagram.setKind(fallbackKind);
            }
            diagram.getElements().removeIf(element -> element.getType() == null || element.getId() == null);
            diagram.getLinks().removeIf(link -> link.getType() == null || link.getSourceId() == null
                    || link.getTargetId() == null);
            return diagram;
        } catch (IOException e) {
            throw new IllegalArgumentException("Le contenu du diagramme est illisible", e);
        }
    }
}
