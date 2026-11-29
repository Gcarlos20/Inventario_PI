package com.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.model.ReporteGerencial;
import com.service.ReporteGerencialService;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JComboBox;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.TableCellRenderer;
import org.junit.jupiter.api.Test;

class ReportesPanelTest {
    @Test
    void muestraLosCuatroReportesYActualizaLosFiltrosDinamicos() throws Exception {
        CountDownLatch consultaInicial = new CountDownLatch(1);
        AtomicReference<ReportesPanel> panelRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panelRef.set(new ReportesPanel(
                new ServicioReporteFalso(consultaInicial))));
        ReportesPanel panel = panelRef.get();

        assertTrue(consultaInicial.await(3, TimeUnit.SECONDS));
        List<JComboBox> combos = encontrar(panel, JComboBox.class);
        assertEquals(2, combos.size());
        assertEquals(4, combos.get(0).getItemCount());
        assertEquals("1. Lotes próximos a vencer (Alerta FEFO)", combos.get(0).getItemAt(0));
        assertEquals("4. Compras y gasto por proveedor", combos.get(0).getItemAt(3));
        assertEquals(4, combos.get(1).getItemCount());

        SwingUtilities.invokeAndWait(() -> combos.get(0).setSelectedIndex(1));
        assertEquals(2, encontrar(panel, JTextField.class).size());
    }

    @Test
    void usaCabeceraDeTablaAzulOscuraConTextoBlanco() throws Exception {
        AtomicReference<ReportesPanel> panelRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panelRef.set(new ReportesPanel(
                new ServicioReporteFalso(new CountDownLatch(1)))));

        AtomicReference<Color[]> colores = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            JTable tabla = encontrar(panelRef.get(), JTable.class).get(0);
            TableCellRenderer renderer = tabla.getTableHeader().getDefaultRenderer();
            Component cabecera = renderer.getTableCellRendererComponent(
                    tabla, "Producto", false, false, -1, 0);
            colores.set(new Color[]{cabecera.getBackground(), cabecera.getForeground()});
        });

        assertEquals(new Color(30, 58, 95), colores.get()[0]);
        assertEquals(Color.WHITE, colores.get()[1]);
    }

    private static <T> List<T> encontrar(Container contenedor, Class<T> tipo) {
        List<T> encontrados = new ArrayList<>();
        for (Component componente : contenedor.getComponents()) {
            if (tipo.isInstance(componente)) encontrados.add(tipo.cast(componente));
            if (componente instanceof Container) {
                encontrados.addAll(encontrar((Container) componente, tipo));
            }
        }
        return encontrados;
    }

    private static final class ServicioReporteFalso extends ReporteGerencialService {
        private final CountDownLatch consultaInicial;

        private ServicioReporteFalso(CountDownLatch consultaInicial) {
            this.consultaInicial = consultaInicial;
        }

        @Override public List<ReporteGerencial.LotePorVencer> reporteProximosAVencer(int diasLimite) {
            consultaInicial.countDown();
            return List.of(new ReporteGerencial.LotePorVencer(
                    1, "A-1", "Arroz", LocalDate.now().plusDays(5), 10, 5));
        }
    }
}
