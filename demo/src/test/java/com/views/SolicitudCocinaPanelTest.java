package com.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import org.junit.jupiter.api.Test;

class SolicitudCocinaPanelTest {
    @Test
    void coloreaLosEstadosDeLaSolicitud() {
        assertEquals(new Color(74, 222, 128), colorEstado("Entregada"));
        assertEquals(new Color(251, 191, 36), colorEstado("Pendiente"));
        assertEquals(new Color(248, 113, 113), colorEstado("Rechazada"));
    }

    @Test
    void permiteAccionesSoloEnSolicitudesAbiertas() {
        assertTrue(SolicitudCocinaPanel.estadoPermiteAcciones("Pendiente"));
        assertTrue(SolicitudCocinaPanel.estadoPermiteAcciones("Parcial"));
        assertFalse(SolicitudCocinaPanel.estadoPermiteAcciones("Entregada"));
        assertFalse(SolicitudCocinaPanel.estadoPermiteAcciones("Rechazada"));
    }

    private Color colorEstado(String estado) {
        JTable tabla = new JTable(new DefaultTableModel(
                new Object[][]{{estado}}, new Object[]{"Estado"}));
        SolicitudCocinaPanel.RenderizadorEstadoSolicitud renderer =
                new SolicitudCocinaPanel.RenderizadorEstadoSolicitud();
        return renderer.getTableCellRendererComponent(tabla, estado,
                false, false, 0, 0).getForeground();
    }
}
