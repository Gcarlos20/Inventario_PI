package com.views;

import com.Connection.ConexionDatabase;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

/** Consulta de solo lectura para módulos que muestran registros históricos. */
public class ConsultaRegistrosPanel extends JPanel {
    public enum Tipo { COMPRAS, MERMAS, HISTORIAL }

    private static final Color FONDO = new Color(15, 23, 42);
    private static final Color SUPERFICIE = new Color(30, 41, 59);
    private static final Color BORDE = new Color(51, 65, 85);
    private static final Color TEXTO = new Color(226, 232, 240);
    private static final Color SUAVE = new Color(148, 163, 184);
    private final Tipo tipo;
    private final DefaultTableModel modelo = new DefaultTableModel() {
        @Override public boolean isCellEditable(int fila, int columna) { return false; }
    };
    private final JTable tabla = new JTable(modelo);
    private final JLabel mensaje = new JLabel("Cargando registros…");
    private final JComboBox<String> periodo = new JComboBox<>(
            new String[]{"Día", "Mes", "Año", "Trimestre"});
    private final JTextField fechaReferencia = new JTextField(LocalDate.now().toString(), 10);
    private String periodoAplicado = "Sin período";

    public ConsultaRegistrosPanel(Tipo tipo) {
        this.tipo = tipo;
        setLayout(new BorderLayout(0, 10));
        setBackground(FONDO);
        setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));
        JPanel encabezado = new JPanel(new BorderLayout(10, 8));
        encabezado.setBackground(SUPERFICIE);
        encabezado.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        JLabel titulo = new JLabel(titulo());
        titulo.setForeground(TEXTO);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 16f));
        encabezado.add(titulo, BorderLayout.NORTH);
        JPanel controles = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        controles.setOpaque(false);
        if (tipo == Tipo.HISTORIAL) {
            JLabel etiquetaPeriodo = new JLabel("Filtrar por");
            etiquetaPeriodo.setForeground(TEXTO);
            controles.add(etiquetaPeriodo);
            periodo.setToolTipText("Elige día, mes, año o trimestre");
            periodo.setBackground(FONDO);
            periodo.setForeground(TEXTO);
            controles.add(periodo);
            JLabel etiquetaFecha = new JLabel("Fecha (AAAA-MM-DD)");
            etiquetaFecha.setForeground(TEXTO);
            controles.add(etiquetaFecha);
            fechaReferencia.setToolTipText("La fecha define el día, mes, año o trimestre que se consulta");
            fechaReferencia.setBackground(FONDO);
            fechaReferencia.setForeground(TEXTO);
            fechaReferencia.setCaretColor(TEXTO);
            fechaReferencia.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDE),
                    BorderFactory.createEmptyBorder(5, 7, 5, 7)));
            controles.add(fechaReferencia);
        }
        JButton actualizar = new JButton("Actualizar");
        actualizar.addActionListener(e -> cargar());
        controles.add(actualizar);
        if (tipo == Tipo.HISTORIAL) {
            JButton exportarPdf = new JButton("Exportar PDF");
            exportarPdf.addActionListener(e -> exportarPdf(exportarPdf));
            controles.add(exportarPdf);
        }
        encabezado.add(controles, BorderLayout.CENTER);
        add(encabezado, BorderLayout.NORTH);
        tabla.setFillsViewportHeight(true);
        tabla.setRowHeight(28);
        tabla.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        tabla.setBackground(FONDO);
        tabla.setForeground(TEXTO);
        tabla.setGridColor(BORDE);
        tabla.setSelectionBackground(new Color(30, 64, 112));
        tabla.setSelectionForeground(Color.WHITE);
        tabla.getTableHeader().setBackground(SUPERFICIE);
        tabla.getTableHeader().setForeground(TEXTO);
        tabla.getTableHeader().setFont(tabla.getTableHeader().getFont().deriveFont(Font.BOLD));
        int[] anchos = {150, 95, 90, 180, 85, 105, 105, 180, 145, 80, 105, 105, 115};
        for (int i = 0; i < tabla.getColumnModel().getColumnCount(); i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[Math.min(i, anchos.length - 1)]);
        }
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.getViewport().setBackground(FONDO);
        scroll.setBorder(BorderFactory.createLineBorder(BORDE));
        add(scroll, BorderLayout.CENTER);
        mensaje.setForeground(SUAVE);
        add(mensaje, BorderLayout.SOUTH);
        cargar();
    }

    private String titulo() {
        switch (tipo) {
            case COMPRAS: return "Compras registradas · solo consulta";
            case MERMAS: return "Mermas y bajas registradas · solo consulta";
            default: return "Historial de movimientos · solo consulta";
        }
    }

    private String consultaSql() {
        switch (tipo) {
            case COMPRAS:
                return "SELECT c.\"Fecha_Compras\", c.\"Numero_Factura\", p.\"Nombre_Empresa\", "
                        + "c.\"SubTotal\", c.\"TotalCompra\", c.\"Metodo_Pago\", c.\"Estado\", c.\"Observacion\" "
                        + "FROM public.\"COMPRAS\" c LEFT JOIN public.\"PROVEEDORES\" p "
                        + "ON p.\"Id_Proveedores\" = c.\"Id_Proveedores\" ORDER BY c.\"Fecha_Compras\" DESC";
            case MERMAS:
                return movimientosSql() + " WHERE m.\"Id_Tipo_Movimiento\" IN (5, 6)";
            default:
                return movimientosSql() + " WHERE m.\"Fecha_Movimiento\" >= ? "
                        + "AND m.\"Fecha_Movimiento\" < ? ORDER BY m.\"Fecha_Movimiento\" DESC";
        }
    }

    private String movimientosSql() {
        return "SELECT m.\"Fecha_Movimiento\", m.\"Tipo_Movimiento\", p.\"Codigo\", "
                + "p.\"Descripcion\", m.\"Cantidad\", m.\"Stock_Anterior\", m.\"Stock_Nuevo\", "
                + "m.\"Motivo\", COALESCE(u.\"Nombre\", '') || ' ' || COALESCE(u.\"Apellido\", '') AS \"Usuario\", "
                + "COALESCE(l.\"Id_Lote\"::text, 'Sin lote') AS \"Lote\", "
                + "l.\"Fechas_Ingreso\" AS \"Ingreso lote\", "
                + "l.\"Fecha_Vencimiento\" AS \"Vencimiento\", "
                + "l.\"Cantidad_Actual\" AS \"Disponible en lote\" "
                + "FROM public.\"MOVIMIENTOS\" m LEFT JOIN public.\"PRODUCTOS\" p "
                + "ON p.\"Id_Producto\" = m.\"Id_Producto\" LEFT JOIN public.\"USUARIO\" u "
                + "ON u.\"Id_Usuario\" = m.\"Id_Usuario\" LEFT JOIN public.\"LOTE\" l "
                + "ON l.\"Id_Lote\" = m.\"Id_Lote\"";
    }

    private void cargar() {
        final RangoFechas rango;
        if (tipo == Tipo.HISTORIAL) {
            try {
                LocalDate fecha = LocalDate.parse(fechaReferencia.getText().trim());
                rango = RangoFechas.desde(fecha, (String) periodo.getSelectedItem());
            } catch (DateTimeParseException | IllegalArgumentException error) {
                mensaje.setText("Ingresa una fecha válida con formato AAAA-MM-DD.");
                return;
            }
            mensaje.setText("Cargando historial del período…");
        } else {
            rango = null;
            mensaje.setText("Cargando registros…");
        }
        new SwingWorker<Object[][], Void>() {
            private String[] columnas;
            @Override protected Object[][] doInBackground() throws Exception {
                try (Connection conexion = ConexionDatabase.conectar();
                     PreparedStatement consulta = conexion.prepareStatement(consultaSql())) {
                    if (rango != null) {
                        consulta.setTimestamp(1, java.sql.Timestamp.valueOf(rango.inicio.atStartOfDay()));
                        consulta.setTimestamp(2, java.sql.Timestamp.valueOf(rango.fin.atStartOfDay()));
                    }
                    try (ResultSet resultado = consulta.executeQuery()) {
                        ResultSetMetaData meta = resultado.getMetaData();
                        columnas = new String[meta.getColumnCount()];
                        for (int i = 0; i < columnas.length; i++) {
                            columnas[i] = meta.getColumnLabel(i + 1);
                        }
                        java.util.List<Object[]> filas = new java.util.ArrayList<>();
                        while (resultado.next()) {
                            Object[] fila = new Object[columnas.length];
                            for (int i = 0; i < fila.length; i++) fila[i] = resultado.getObject(i + 1);
                            filas.add(fila);
                        }
                        return filas.toArray(new Object[0][]);
                    }
                }
            }
            @Override protected void done() {
                try {
                    Object[][] filas = get();
                    modelo.setDataVector(filas, columnas);
                    if (rango == null) {
                        mensaje.setText("Registros encontrados: " + filas.length);
                    } else {
                        periodoAplicado = rango.inicio + " a " + rango.fin.minusDays(1)
                                + " (" + periodo.getSelectedItem() + ")";
                        mensaje.setText("Período: " + rango.inicio + " a " + rango.fin.minusDays(1)
                                + " · Registros encontrados: " + filas.length);
                    }
                } catch (Exception error) {
                    Throwable causa = error instanceof ExecutionException && error.getCause() != null
                            ? error.getCause() : error;
                    mensaje.setText("No se pudieron cargar los registros: " + causa.getMessage());
                }
            }
        }.execute();
    }

    private void exportarPdf(JButton boton) {
        if (modelo.getColumnCount() == 0) {
            JOptionPane.showMessageDialog(this, "Espera a que cargue el historial antes de exportarlo.",
                    "Historial", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser selector = new JFileChooser();
        selector.setDialogTitle("Guardar historial como PDF");
        selector.setSelectedFile(new File("historial_movimientos_" + LocalDate.now() + ".pdf"));
        if (selector.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File archivo = selector.getSelectedFile();
        if (!archivo.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) {
            archivo = new File(archivo.getParentFile(), archivo.getName() + ".pdf");
        }
        final Path destino = archivo.toPath();
        final String[] columnas = new String[modelo.getColumnCount()];
        for (int columna = 0; columna < columnas.length; columna++) {
            columnas[columna] = modelo.getColumnName(columna);
        }
        final Object[][] filas = new Object[modelo.getRowCount()][modelo.getColumnCount()];
        for (int fila = 0; fila < filas.length; fila++) {
            for (int columna = 0; columna < filas[fila].length; columna++) {
                filas[fila][columna] = modelo.getValueAt(fila, columna);
            }
        }
        final String periodoExportado = periodoAplicado;
        boton.setEnabled(false);
        mensaje.setText("Preparando archivo PDF…");
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                HistorialPdfExporter.exportar(destino, columnas, filas, periodoExportado);
                return null;
            }

            @Override protected void done() {
                boton.setEnabled(true);
                try {
                    get();
                    mensaje.setText("PDF guardado: " + destino.getFileName());
                    JOptionPane.showMessageDialog(ConsultaRegistrosPanel.this,
                            "El historial se exportó correctamente.", "PDF generado",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception error) {
                    Throwable causa = error instanceof ExecutionException && error.getCause() != null
                            ? error.getCause() : error;
                    JOptionPane.showMessageDialog(ConsultaRegistrosPanel.this,
                            "No se pudo generar el PDF: " + causa.getMessage(), "Error al exportar",
                            JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private static final class RangoFechas {
        private final LocalDate inicio;
        private final LocalDate fin;

        private RangoFechas(LocalDate inicio, LocalDate fin) {
            this.inicio = inicio;
            this.fin = fin;
        }

        private static RangoFechas desde(LocalDate fecha, String periodo) {
            if ("Día".equals(periodo)) return new RangoFechas(fecha, fecha.plusDays(1));
            if ("Mes".equals(periodo)) {
                LocalDate inicio = fecha.withDayOfMonth(1);
                return new RangoFechas(inicio, inicio.plusMonths(1));
            }
            if ("Año".equals(periodo)) {
                LocalDate inicio = fecha.withDayOfYear(1);
                return new RangoFechas(inicio, inicio.plusYears(1));
            }
            int mesInicioTrimestre = ((fecha.getMonthValue() - 1) / 3) * 3 + 1;
            LocalDate inicio = fecha.withMonth(mesInicioTrimestre).withDayOfMonth(1);
            return new RangoFechas(inicio, inicio.plusMonths(3));
        }
    }
}
