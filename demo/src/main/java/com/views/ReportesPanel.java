package com.views;

import com.model.ReporteGerencial;
import com.service.ReporteGerencialService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

/** Panel de consulta y exportación de reportes gerenciales. */
public class ReportesPanel extends JPanel {
    private static final Color FONDO = new Color(15, 23, 42);
    private static final Color SUPERFICIE = new Color(30, 41, 59);
    private static final Color BORDE = new Color(51, 65, 85);
    private static final Color TEXTO = new Color(226, 232, 240);
    private static final Color SUAVE = new Color(148, 163, 184);
    private static final Color AZUL_SELECCION = new Color(30, 64, 112);
    private static final Color CABECERA_TABLA = new Color(30, 58, 95);
    private static final Color ALERTA_ROJA = new Color(127, 29, 29);
    private static final Color ALERTA_NARANJA = new Color(124, 45, 18);
    private static final Color ALERTA_VERDE = new Color(20, 83, 45);
    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] TIPOS_REPORTE = {
        "1. Lotes próximos a vencer (Alerta FEFO)",
        "2. Resumen de mermas y pérdidas",
        "3. Top productos de mayor consumo",
        "4. Compras y gasto por proveedor"
    };
    private static final String[] OPCIONES_DIAS = {
        "Próximos 15 días", "Próximos 30 días", "Próximos 60 días", "Todos los lotes activos"
    };

    private final ReporteGerencialService servicio;
    private final JComboBox<String> tipoReporte = new JComboBox<>(TIPOS_REPORTE);
    private final JComboBox<String> limiteDias = new JComboBox<>(OPCIONES_DIAS);
    private final JTextField fechaDesde;
    private final JTextField fechaHasta;
    private final JPanel filtrosDinamicos = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
    private final JButton generar = new JButton("Generar reporte");
    private final JButton exportar = new JButton("Exportar PDF");
    private final JLabel mensaje = new JLabel("Preparando reporte…");
    private final DefaultTableModel modelo = new DefaultTableModel() {
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
    };
    private final JTable tabla = new JTable(modelo);
    private final TarjetaKpi[] tarjetas = {new TarjetaKpi(), new TarjetaKpi(), new TarjetaKpi()};
    private int columnaDiasRestantes = -1;
    private int filaSeleccionadaAnterior = -1;
    private String tituloExportacion = "Reportes gerenciales";
    private String periodoExportacion = "Sin período";

    public ReportesPanel() {
        this(new ReporteGerencialService());
    }

    ReportesPanel(ReporteGerencialService servicio) {
        this.servicio = servicio;
        LocalDate hoy = LocalDate.now(ZONA_COLOMBIA);
        fechaDesde = new JTextField(hoy.minusDays(29).toString(), 10);
        fechaHasta = new JTextField(hoy.toString(), 10);
        construirInterfaz();
        actualizarFiltros();
        generarReporte();
    }

    private void construirInterfaz() {
        setLayout(new BorderLayout(0, 10));
        setBackground(FONDO);
        setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));

        JPanel encabezado = new JPanel(new BorderLayout(8, 10));
        encabezado.setBackground(SUPERFICIE);
        encabezado.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        JLabel titulo = new JLabel("Reportes gerenciales");
        titulo.setForeground(TEXTO);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 17f));
        encabezado.add(titulo, BorderLayout.NORTH);

        JPanel controles = new JPanel(new BorderLayout(8, 0));
        controles.setOpaque(false);
        estilizarCombo(tipoReporte);
        tipoReporte.setPreferredSize(new Dimension(330, 34));
        tipoReporte.addActionListener(evento -> actualizarFiltros());
        controles.add(tipoReporte, BorderLayout.WEST);

        filtrosDinamicos.setOpaque(false);
        controles.add(filtrosDinamicos, BorderLayout.CENTER);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 7, 0));
        acciones.setOpaque(false);
        estilizarBoton(generar);
        estilizarBoton(exportar);
        generar.addActionListener(evento -> generarReporte());
        exportar.addActionListener(evento -> exportarPdf());
        exportar.setEnabled(false);
        acciones.add(generar);
        acciones.add(exportar);
        controles.add(acciones, BorderLayout.EAST);
        encabezado.add(controles, BorderLayout.CENTER);
        add(encabezado, BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.setOpaque(false);
        JPanel kpis = new JPanel(new GridLayout(1, 3, 10, 0));
        kpis.setOpaque(false);
        for (TarjetaKpi tarjeta : tarjetas) kpis.add(tarjeta);
        centro.add(kpis, BorderLayout.NORTH);

        configurarTabla();
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.getViewport().setBackground(FONDO);
        scroll.setBorder(BorderFactory.createLineBorder(BORDE));
        centro.add(scroll, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        mensaje.setForeground(SUAVE);
        add(mensaje, BorderLayout.SOUTH);
    }

    private void configurarTabla() {
        tabla.setFillsViewportHeight(true);
        tabla.setRowHeight(29);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setBackground(FONDO);
        tabla.setForeground(TEXTO);
        tabla.setGridColor(BORDE);
        tabla.setSelectionBackground(AZUL_SELECCION);
        tabla.setSelectionForeground(Color.WHITE);
        tabla.setShowGrid(true);
        tabla.setIntercellSpacing(new Dimension(1, 1));
        tabla.getTableHeader().setReorderingAllowed(false);
        JTableHeader cabecera = tabla.getTableHeader();
        cabecera.setBackground(CABECERA_TABLA);
        cabecera.setForeground(Color.WHITE);
        cabecera.setFont(cabecera.getFont().deriveFont(Font.BOLD, 12f));
        cabecera.setPreferredSize(new Dimension(0, 34));
        cabecera.setDefaultRenderer(new RenderizadorEncabezado());
        tabla.setDefaultRenderer(Object.class, new RenderizadorCelda());
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent evento) {
                int fila = tabla.rowAtPoint(evento.getPoint());
                if (fila == -1 || fila == filaSeleccionadaAnterior) {
                    tabla.clearSelection();
                    filaSeleccionadaAnterior = -1;
                    evento.consume();
                } else {
                    filaSeleccionadaAnterior = fila;
                }
            }
        });
    }

    private void actualizarFiltros() {
        filtrosDinamicos.removeAll();
        if (tipoReporte.getSelectedIndex() == 0) {
            estilizarCombo(limiteDias);
            limiteDias.setPreferredSize(new Dimension(205, 32));
            filtrosDinamicos.add(limiteDias);
        } else {
            filtrosDinamicos.add(etiquetaFiltro("Desde"));
            estilizarCampo(fechaDesde);
            filtrosDinamicos.add(fechaDesde);
            filtrosDinamicos.add(etiquetaFiltro("Hasta"));
            estilizarCampo(fechaHasta);
            filtrosDinamicos.add(fechaHasta);
        }
        filtrosDinamicos.revalidate();
        filtrosDinamicos.repaint();
    }

    private JLabel etiquetaFiltro(String texto) {
        JLabel etiqueta = new JLabel(texto);
        etiqueta.setForeground(TEXTO);
        return etiqueta;
    }

    private void generarReporte() {
        final int tipo = tipoReporte.getSelectedIndex();
        final int dias;
        final LocalDate desde;
        final LocalDate hasta;
        try {
            if (tipo == 0) {
                int opcion = limiteDias.getSelectedIndex();
                dias = opcion < 0 || opcion == 3 ? -1 : new int[]{15, 30, 60}[opcion];
                desde = null;
                hasta = null;
            } else {
                dias = -1;
                desde = LocalDate.parse(fechaDesde.getText().trim());
                hasta = LocalDate.parse(fechaHasta.getText().trim());
                if (desde.isAfter(hasta)) {
                    throw new IllegalArgumentException("La fecha Desde debe ser anterior o igual a Hasta.");
                }
            }
        } catch (DateTimeParseException | IllegalArgumentException error) {
            mensaje.setForeground(new Color(252, 165, 165));
            mensaje.setText("Ingresa fechas válidas con formato AAAA-MM-DD y un rango correcto.");
            return;
        }

        setControlesHabilitados(false);
        exportar.setEnabled(false);
        mensaje.setForeground(SUAVE);
        mensaje.setText("Generando reporte…");
        new SwingWorker<DatosReporte, Void>() {
            @Override protected DatosReporte doInBackground() throws Exception {
                return consultar(tipo, dias, desde, hasta);
            }

            @Override protected void done() {
                setControlesHabilitados(true);
                try {
                    mostrarReporte(get());
                    exportar.setEnabled(true);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    mensaje.setForeground(new Color(252, 165, 165));
                    mensaje.setText("Se interrumpió la generación del reporte.");
                } catch (ExecutionException error) {
                    mensaje.setForeground(new Color(252, 165, 165));
                    mensaje.setText("No se pudo generar el reporte.");
                    JOptionPane.showMessageDialog(ReportesPanel.this,
                            "No se pudo generar el reporte: " + error.getCause().getMessage(),
                            "Error al generar reporte", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private DatosReporte consultar(int tipo, int dias, LocalDate desde, LocalDate hasta)
            throws Exception {
        if (tipo == 0) {
            List<ReporteGerencial.LotePorVencer> lotes = dias < 0
                    ? servicio.reporteTodosLosLotesActivos()
                    : servicio.reporteProximosAVencer(dias);
            return crearReporteLotes(lotes, dias);
        }
        String periodo = "Del " + desde.format(FECHA) + " al " + hasta.format(FECHA);
        if (tipo == 1) {
            return crearReporteMermas(servicio.reporteMermasPorProducto(desde, hasta), periodo);
        }
        if (tipo == 2) {
            return crearReporteConsumo(servicio.reporteMayorConsumoCocina(desde, hasta), periodo);
        }
        return crearReporteCompras(servicio.reporteComprasPorProveedor(desde, hasta), periodo);
    }

    private DatosReporte crearReporteLotes(List<ReporteGerencial.LotePorVencer> lotes, int dias) {
        Object[][] filas = new Object[lotes.size()][6];
        long unidades = 0;
        int vencidos = 0;
        int porVencer = 0;
        for (int i = 0; i < lotes.size(); i++) {
            ReporteGerencial.LotePorVencer lote = lotes.get(i);
            Integer restantes = lote.getDiasRestantes();
            filas[i] = new Object[]{
                lote.getIdLote(), lote.getCodigoProducto(), lote.getNombreProducto(),
                lote.getFechaVencimiento() == null ? "Sin vencimiento" : lote.getFechaVencimiento().format(FECHA),
                restantes, lote.getCantidadActual()
            };
            unidades += lote.getCantidadActual();
            if (restantes != null && restantes < 0) vencidos++;
            else if (restantes != null && restantes <= 7) porVencer++;
        }
        String opcion = dias < 0 ? OPCIONES_DIAS[3] : "Próximos " + dias + " días";
        String periodo = opcion + " · incluye lotes vencidos";
        String alerta = vencidos + " vencidos · " + porVencer + " vencen en ≤ 7 días";
        return new DatosReporte(TIPOS_REPORTE[0], periodo,
                new String[]{"Lote", "Código", "Producto", "Vencimiento", "Días restantes", "Cantidad disponible"},
                filas, new String[]{"Lotes en reporte", "Unidades disponibles", "Alerta de vencimiento"},
                new String[]{Integer.toString(lotes.size()), Long.toString(unidades), alerta},
                4);
    }

    private DatosReporte crearReporteMermas(List<ReporteGerencial.MermaPorProducto> mermas,
                                            String periodo) {
        Object[][] filas = new Object[mermas.size()][4];
        long unidades = 0;
        for (int i = 0; i < mermas.size(); i++) {
            ReporteGerencial.MermaPorProducto merma = mermas.get(i);
            filas[i] = new Object[]{merma.getCodigoProducto(), merma.getNombreProducto(),
                merma.getMotivo(), merma.getUnidadesPerdidas()};
            unidades += merma.getUnidadesPerdidas();
        }
        String principal = mermas.isEmpty() ? "Sin registros" : mermas.get(0).getMotivo();
        return new DatosReporte(TIPOS_REPORTE[1], periodo,
                new String[]{"Código", "Producto", "Motivo", "Unidades perdidas"}, filas,
                new String[]{"Grupos producto/motivo", "Unidades perdidas", "Motivo principal"},
                new String[]{Integer.toString(mermas.size()), Long.toString(unidades), principal}, -1);
    }

    private DatosReporte crearReporteConsumo(List<ReporteGerencial.ConsumoCocina> consumos,
                                             String periodo) {
        Object[][] filas = new Object[consumos.size()][4];
        long unidades = 0;
        for (int i = 0; i < consumos.size(); i++) {
            ReporteGerencial.ConsumoCocina consumo = consumos.get(i);
            filas[i] = new Object[]{i + 1, consumo.getCodigoProducto(),
                consumo.getNombreProducto(), consumo.getUnidadesConsumidas()};
            unidades += consumo.getUnidadesConsumidas();
        }
        String principal = consumos.isEmpty() ? "Sin registros" : consumos.get(0).getNombreProducto();
        return new DatosReporte(TIPOS_REPORTE[2], periodo,
                new String[]{"Posición", "Código", "Producto", "Unidades consumidas"}, filas,
                new String[]{"Productos en ranking", "Unidades consumidas", "Mayor consumo"},
                new String[]{Integer.toString(consumos.size()), Long.toString(unidades), principal}, -1);
    }

    private DatosReporte crearReporteCompras(
            List<ReporteGerencial.ComprasPorProveedor> compras, String periodo) {
        Object[][] filas = new Object[compras.size()][4];
        long cantidadCompras = 0;
        BigDecimal montoTotal = BigDecimal.ZERO;
        for (int i = 0; i < compras.size(); i++) {
            ReporteGerencial.ComprasPorProveedor compra = compras.get(i);
            filas[i] = new Object[]{compra.getIdProveedor(), compra.getNombreProveedor(),
                compra.getCantidadCompras(), moneda(compra.getMontoTotal())};
            cantidadCompras += compra.getCantidadCompras();
            if (compra.getMontoTotal() != null) montoTotal = montoTotal.add(compra.getMontoTotal());
        }
        return new DatosReporte(TIPOS_REPORTE[3], periodo,
                new String[]{"ID proveedor", "Proveedor", "Cantidad de compras", "Monto comprado"},
                filas, new String[]{"Proveedores", "Monto total comprado", "Compras registradas"},
                new String[]{Integer.toString(compras.size()), moneda(montoTotal),
                    Long.toString(cantidadCompras)}, -1);
    }

    private void mostrarReporte(DatosReporte datos) {
        modelo.setDataVector(datos.filas, datos.columnas);
        columnaDiasRestantes = datos.columnaDiasRestantes;
        filaSeleccionadaAnterior = -1;
        tabla.clearSelection();
        for (int columna = 0; columna < datos.columnas.length; columna++) {
            tabla.getColumnModel().getColumn(columna).setPreferredWidth(
                    datos.anchoColumna(columna));
        }
        for (int i = 0; i < tarjetas.length; i++) {
            tarjetas[i].actualizar(datos.etiquetasKpi[i], datos.valoresKpi[i]);
        }
        tituloExportacion = "Reporte gerencial";
        periodoExportacion = datos.titulo + "  |  " + datos.periodo;
        mensaje.setForeground(SUAVE);
        mensaje.setText("Registros: " + datos.filas.length + "  ·  " + datos.periodo);
    }

    private void exportarPdf() {
        if (modelo.getColumnCount() == 0) {
            JOptionPane.showMessageDialog(this, "Genera un reporte antes de exportarlo.",
                    "Reportes", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        JFileChooser selector = new JFileChooser();
        selector.setDialogTitle("Guardar reporte gerencial como PDF");
        selector.setSelectedFile(new File("reporte_gerencial_" + LocalDate.now(ZONA_COLOMBIA) + ".pdf"));
        if (selector.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File archivo = selector.getSelectedFile();
        if (!archivo.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            archivo = new File(archivo.getParentFile(), archivo.getName() + ".pdf");
        }
        String[] columnas = new String[modelo.getColumnCount()];
        for (int columna = 0; columna < columnas.length; columna++) {
            columnas[columna] = modelo.getColumnName(columna);
        }
        Object[][] filas = new Object[modelo.getRowCount()][modelo.getColumnCount()];
        for (int fila = 0; fila < filas.length; fila++) {
            for (int columna = 0; columna < filas[fila].length; columna++) {
                filas[fila][columna] = modelo.getValueAt(fila, columna);
            }
        }
        final File destino = archivo;
        exportar.setEnabled(false);
        generar.setEnabled(false);
        mensaje.setText("Preparando archivo PDF…");
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                HistorialPdfExporter.exportar(destino.toPath(), columnas, filas,
                        tituloExportacion, periodoExportacion);
                return null;
            }

            @Override protected void done() {
                generar.setEnabled(true);
                exportar.setEnabled(true);
                try {
                    get();
                    mensaje.setText("PDF guardado: " + destino.getName());
                    JOptionPane.showMessageDialog(ReportesPanel.this,
                            "El reporte se exportó correctamente.", "PDF generado",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    mostrarErrorExportacion(error);
                } catch (ExecutionException error) {
                    mostrarErrorExportacion(error.getCause());
                }
            }
        }.execute();
    }

    private void mostrarErrorExportacion(Throwable error) {
        mensaje.setForeground(new Color(252, 165, 165));
        mensaje.setText("No se pudo generar el PDF.");
        JOptionPane.showMessageDialog(this, "No se pudo generar el PDF: " + error.getMessage(),
                "Error al exportar", JOptionPane.ERROR_MESSAGE);
    }

    private void setControlesHabilitados(boolean habilitado) {
        tipoReporte.setEnabled(habilitado);
        limiteDias.setEnabled(habilitado);
        fechaDesde.setEnabled(habilitado);
        fechaHasta.setEnabled(habilitado);
        generar.setEnabled(habilitado);
    }

    private void estilizarCombo(JComboBox<String> combo) {
        combo.setBackground(FONDO);
        combo.setForeground(TEXTO);
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(javax.swing.JList<?> lista,
                    Object valor, int indice, boolean seleccionado, boolean foco) {
                JLabel etiqueta = (JLabel) super.getListCellRendererComponent(
                        lista, valor, indice, seleccionado, foco);
                etiqueta.setOpaque(true);
                etiqueta.setBackground(seleccionado ? AZUL_SELECCION : FONDO);
                etiqueta.setForeground(TEXTO);
                etiqueta.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
                return etiqueta;
            }
        });
    }

    private void estilizarCampo(JTextField campo) {
        campo.setBackground(FONDO);
        campo.setForeground(TEXTO);
        campo.setCaretColor(TEXTO);
        campo.setToolTipText("Formato AAAA-MM-DD");
        campo.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE),
                BorderFactory.createEmptyBorder(5, 7, 5, 7)));
    }

    private void estilizarBoton(JButton boton) {
        boton.setBackground(AZUL_SELECCION);
        boton.setForeground(Color.WHITE);
        boton.setFocusPainted(false);
        boton.setBorderPainted(false);
        boton.setOpaque(true);
        boton.setPreferredSize(new Dimension(142, 34));
    }

    private static String moneda(BigDecimal monto) {
        NumberFormat formato = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-CO"));
        return formato.format(monto);
    }

    private static Color fondoVencimiento(int dias) {
        if (dias <= 7) return ALERTA_ROJA;
        if (dias <= 15) return ALERTA_NARANJA;
        return ALERTA_VERDE;
    }

    private static final class DatosReporte {
        private final String titulo;
        private final String periodo;
        private final String[] columnas;
        private final Object[][] filas;
        private final String[] etiquetasKpi;
        private final String[] valoresKpi;
        private final int columnaDiasRestantes;

        private DatosReporte(String titulo, String periodo, String[] columnas, Object[][] filas,
                            String[] etiquetasKpi, String[] valoresKpi,
                            int columnaDiasRestantes) {
            this.titulo = titulo;
            this.periodo = periodo;
            this.columnas = columnas;
            this.filas = filas;
            this.etiquetasKpi = etiquetasKpi;
            this.valoresKpi = valoresKpi;
            this.columnaDiasRestantes = columnaDiasRestantes;
        }

        private int anchoColumna(int indice) {
            if (titulo.startsWith("1.")) {
                int[] anchos = {65, 105, 320, 120, 115, 145};
                return anchos[indice];
            }
            if (titulo.startsWith("2.")) {
                int[] anchos = {95, 330, 330, 150};
                return anchos[indice];
            }
            if (titulo.startsWith("3.")) {
                int[] anchos = {80, 100, 390, 160};
                return anchos[indice];
            }
            int[] anchos = {100, 390, 155, 180};
            return anchos[indice];
        }
    }

    private final class TarjetaKpi extends JPanel {
        private final JLabel etiqueta = new JLabel();
        private final JLabel valor = new JLabel();

        private TarjetaKpi() {
            super(new BorderLayout(0, 7));
            setBackground(SUPERFICIE);
            setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE),
                    BorderFactory.createEmptyBorder(11, 14, 11, 14)));
            etiqueta.setForeground(SUAVE);
            etiqueta.setFont(etiqueta.getFont().deriveFont(Font.BOLD, 11f));
            valor.setForeground(TEXTO);
            valor.setFont(valor.getFont().deriveFont(Font.BOLD, 18f));
            add(etiqueta, BorderLayout.NORTH);
            add(valor, BorderLayout.CENTER);
        }

        private void actualizar(String nombre, String contenido) {
            etiqueta.setText(nombre);
            valor.setText(contenido);
            valor.setToolTipText(contenido);
        }
    }

    private final class RenderizadorCelda extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable tabla, Object valor,
                boolean seleccionado, boolean tieneFoco, int fila, int columna) {
            JLabel celda = (JLabel) super.getTableCellRendererComponent(
                    tabla, valor, seleccionado, tieneFoco, fila, columna);
            celda.setOpaque(true);
            celda.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            celda.setForeground(seleccionado ? Color.WHITE : TEXTO);
            if (seleccionado) {
                celda.setBackground(AZUL_SELECCION);
            } else if (columnaDiasRestantes >= 0) {
                Object dias = tabla.getValueAt(fila, columnaDiasRestantes);
                if (dias instanceof Number) celda.setBackground(fondoVencimiento(((Number) dias).intValue()));
                else celda.setBackground(FONDO);
            } else {
                celda.setBackground(FONDO);
            }
            celda.setHorizontalAlignment(valor instanceof Number
                    ? SwingConstants.RIGHT : SwingConstants.LEFT);
            return celda;
        }
    }

    private static final class RenderizadorEncabezado extends DefaultTableCellRenderer {
        private RenderizadorEncabezado() {
            setOpaque(true);
            setHorizontalAlignment(SwingConstants.CENTER);
        }

        @Override public Component getTableCellRendererComponent(JTable tabla, Object valor,
                boolean seleccionado, boolean tieneFoco, int fila, int columna) {
            JLabel celda = (JLabel) super.getTableCellRendererComponent(
                    tabla, valor, seleccionado, tieneFoco, fila, columna);
            celda.setOpaque(true);
            celda.setBackground(CABECERA_TABLA);
            celda.setForeground(Color.WHITE);
            celda.setFont(tabla.getTableHeader().getFont().deriveFont(Font.BOLD, 12f));
            celda.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 1, BORDE),
                    BorderFactory.createEmptyBorder(0, 6, 0, 6)));
            celda.setHorizontalAlignment(SwingConstants.CENTER);
            return celda;
        }
    }
}
