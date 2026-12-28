package com.team.desktop.diagrameditor.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class DiagramLinkRouteTest {

    @Test
    void savesAndRestoresRoutedLink() {
        Diagram diagram = new Diagram(DiagramKind.CLASS);
        DiagramElement source = new DiagramElement(ShapeType.CLASS, 40, 40);
        DiagramElement target = new DiagramElement(ShapeType.CLASS, 400, 260);
        diagram.getElements().add(source);
        diagram.getElements().add(target);
        DiagramLink link = new DiagramLink(LinkType.ASSOCIATION, source.getId(), target.getId());
        link.setRoute(LinkRoute.ORTHOGONAL);
        link.setBendX(300.0);
        link.setBendY(180.0);
        diagram.getLinks().add(link);

        Diagram restored = Diagram.fromJson(diagram.toJson(), DiagramKind.CLASS);
        DiagramLink result = restored.getLinks().get(0);
        assertEquals(LinkRoute.ORTHOGONAL, result.getRoute());
        assertEquals(300.0, result.getBendX());
        assertEquals(180.0, result.getBendY());
    }

    @Test
    void olderLinksRemainStraight() {
        Diagram restored = Diagram.fromJson("{\"kind\":\"CLASS\",\"links\":[{\"type\":\"ASSOCIATION\","
                + "\"sourceId\":\"a\",\"targetId\":\"b\"}]}", DiagramKind.CLASS);

        assertEquals(LinkRoute.STRAIGHT, restored.getLinks().get(0).getRoute());
        assertNull(restored.getLinks().get(0).getBendX());
    }
}
