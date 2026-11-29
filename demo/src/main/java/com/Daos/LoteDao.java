package com.Daos;

import com.model.DetalleCompra;
import com.model.Lote;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class LoteDao {

    /** Lista los lotes con existencias que todavía pueden descontarse. */
    public List<Lote> listarActivosPorProducto(int idProducto) throws SQLException {
        if (idProducto <= 0) throw new IllegalArgumentException("El ID del producto no es válido.");
        String vencer = "UPDATE public.\"LOTE\" SET \"Estado\" = 'Vencido' "
                + "WHERE \"Estado\" = 'Activo' AND \"Cantidad_Actual\" > 0 "
                + "AND \"Fecha_Vencimiento\" < CURRENT_DATE AND \"Id_producto\" = ?";
        String sql = "SELECT \"Id_Lote\", \"Fechas_Ingreso\", \"Fecha_Vencimiento\", "
                + "\"Cantidad_Inicial\", \"Cantidad_Actual\", \"Estado\", \"Total\", "
                + "\"Id_producto\", \"Id_Detalle\" FROM public.\"LOTE\" "
                + "WHERE \"Id_producto\" = ? AND \"Estado\" = 'Activo' AND \"Cantidad_Actual\" > 0 "
                + "AND (\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= CURRENT_DATE) "
                + "ORDER BY \"Fecha_Vencimiento\" ASC NULLS LAST, "
                + "\"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC";
        List<Lote> lotes = new ArrayList<>();
        try (Connection conexion = com.Connection.ConexionDatabase.conectar();
             PreparedStatement actualizarVencidos = conexion.prepareStatement(vencer);
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            actualizarVencidos.setInt(1, idProducto);
            actualizarVencidos.executeUpdate();
            consulta.setInt(1, idProducto);
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next()) lotes.add(mapear(resultado));
            }
        }
        return lotes;
    }

    /** Lee y bloquea un lote durante la transacción de baja. */
    public Lote obtenerParaActualizar(Connection conexion, int idLote, int idProducto)
            throws SQLException {
        String sql = "SELECT \"Id_Lote\", \"Fechas_Ingreso\", \"Fecha_Vencimiento\", "
                + "\"Cantidad_Inicial\", \"Cantidad_Actual\", \"Estado\", \"Total\", "
                + "\"Id_producto\", \"Id_Detalle\" FROM public.\"LOTE\" "
                + "WHERE \"Id_Lote\" = ? AND \"Id_producto\" = ? FOR UPDATE";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, idLote);
            consulta.setInt(2, idProducto);
            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) {
                    throw new SQLException("No existe el lote seleccionado para el producto indicado.");
                }
                return mapear(resultado);
            }
        }
    }

    /** Descuenta existencias y cambia el estado solo cuando el lote queda vacío. */
    public void descontarCantidad(Connection conexion, int idLote, int cantidad,
                                  String estadoSinExistencias) throws SQLException {
        if (idLote <= 0 || cantidad <= 0) {
            throw new IllegalArgumentException("El lote y la cantidad deben ser válidos.");
        }
        if (!"Agotado".equals(estadoSinExistencias) && !"Vencido".equals(estadoSinExistencias)) {
            throw new IllegalArgumentException("El estado final del lote no es válido.");
        }
        String sql = "UPDATE public.\"LOTE\" SET "
                + "\"Cantidad_Actual\" = \"Cantidad_Actual\" - ?, "
                + "\"Estado\" = CASE WHEN \"Cantidad_Actual\" - ? = 0 THEN ? ELSE \"Estado\" END "
                + "WHERE \"Id_Lote\" = ? AND \"Estado\" = 'Activo' AND \"Cantidad_Actual\" >= ?";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, cantidad);
            consulta.setInt(2, cantidad);
            consulta.setString(3, estadoSinExistencias);
            consulta.setInt(4, idLote);
            consulta.setInt(5, cantidad);
            if (consulta.executeUpdate() != 1) {
                throw new SQLException("No se pudo descontar la cantidad del lote.");
            }
        }
    }

    /** Descuenta una salida lote a lote en orden FIFO dentro de la transacción actual. */
    public List<ConsumoLote> descontarFIFO(Connection conexion, int idProducto, int cantidad)
            throws SQLException {
        return descontarOrdenado(conexion, idProducto, cantidad, "Agotado", false);
    }

    /** Descuenta una salida en orden FEFO y permite indicar el estado final de los lotes vacíos. */
    public List<ConsumoLote> descontarFEFO(Connection conexion, int idProducto, int cantidad,
                                           String estadoSinExistencias) throws SQLException {
        return descontarOrdenado(conexion, idProducto, cantidad, estadoSinExistencias, true);
    }

    private List<ConsumoLote> descontarOrdenado(Connection conexion, int idProducto, int cantidad,
                                                String estadoSinExistencias, boolean fefo)
            throws SQLException {
        if (idProducto <= 0 || cantidad <= 0) {
            throw new IllegalArgumentException("El producto y la cantidad deben ser válidos.");
        }
        if (!"Agotado".equals(estadoSinExistencias) && !"Vencido".equals(estadoSinExistencias)) {
            throw new IllegalArgumentException("El estado final del lote no es válido.");
        }
        try (PreparedStatement vencer = conexion.prepareStatement(
                "UPDATE public.\"LOTE\" SET \"Estado\" = 'Vencido' "
                        + "WHERE \"Id_producto\" = ? AND \"Estado\" = 'Activo' "
                        + "AND \"Cantidad_Actual\" > 0 AND \"Fecha_Vencimiento\" < CURRENT_DATE")) {
            vencer.setInt(1, idProducto);
            vencer.executeUpdate();
        }

        String orden = fefo
                ? "\"Fecha_Vencimiento\" ASC NULLS LAST, \"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC"
                : "\"Fechas_Ingreso\" ASC NULLS LAST, \"Id_Lote\" ASC";
        String sql = "SELECT \"Id_Lote\", \"Cantidad_Actual\" FROM public.\"LOTE\" "
                + "WHERE \"Id_producto\" = ? AND \"Estado\" = 'Activo' AND \"Cantidad_Actual\" > 0 "
                + "AND (\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= CURRENT_DATE) "
                + "ORDER BY " + orden + " FOR UPDATE";
        List<ConsumoLote> consumos = new ArrayList<>();
        int restante = cantidad;
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, idProducto);
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next() && restante > 0) {
                    int idLote = resultado.getInt("Id_Lote");
                    int disponible = resultado.getInt("Cantidad_Actual");
                    int descontar = Math.min(disponible, restante);
                    descontarCantidad(conexion, idLote, descontar, estadoSinExistencias);
                    consumos.add(new ConsumoLote(idLote, descontar));
                    restante -= descontar;
                }
            }
        }
        // Los saldos anteriores a la trazabilidad completa se registran como stock general.
        if (restante > 0) consumos.add(new ConsumoLote(0, restante));
        return consumos;
    }

    public static final class ConsumoLote {
        private final int idLote;
        private final int cantidad;

        private ConsumoLote(int idLote, int cantidad) {
            this.idLote = idLote;
            this.cantidad = cantidad;
        }

        public int getIdLote() { return idLote; }
        public int getCantidad() { return cantidad; }
    }

    /** Inserta un lote ligado al detalle y producto usando la conexión del llamador. */
    public int insertar(Connection conexion, Lote lote, DetalleCompra detalle,
                         int idDetalle) throws SQLException {
        String sql = "INSERT INTO public.\"LOTE\" "
                + "(\"Fechas_Ingreso\", \"Fecha_Vencimiento\", \"Cantidad_Inicial\", "
                + "\"Cantidad_Actual\", \"Estado\", \"Total\", \"Id_producto\", \"Id_Detalle\") "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING \"Id_Lote\"";

        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            LocalDate fechaIngreso = lote.getFechasIngreso() != null
                    ? lote.getFechasIngreso() : LocalDate.now();
            consulta.setDate(1, Date.valueOf(fechaIngreso));
            if (lote.getFechaVencimiento() != null) {
                consulta.setDate(2, Date.valueOf(lote.getFechaVencimiento()));
            } else {
                consulta.setNull(2, java.sql.Types.DATE);
            }
            consulta.setInt(3, detalle.getCantidad());
            consulta.setInt(4, detalle.getCantidad());
            consulta.setString(5, "Activo");
            BigDecimal total = lote.getTotal() != null
                    ? lote.getTotal()
                    : detalle.getPrecioDecimal().multiply(BigDecimal.valueOf(detalle.getCantidad()));
            consulta.setBigDecimal(6, total);
            consulta.setInt(7, detalle.getIdProducto());
            consulta.setInt(8, idDetalle);

            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) throw new SQLException("No se pudo registrar el lote de la compra.");
                return resultado.getInt("Id_Lote");
            }
        }
    }

    private Lote mapear(ResultSet resultado) throws SQLException {
        Date fechaIngreso = resultado.getDate("Fechas_Ingreso");
        Date fechaVencimiento = resultado.getDate("Fecha_Vencimiento");
        return new Lote(
                resultado.getInt("Id_Lote"),
                fechaIngreso != null ? fechaIngreso.toLocalDate() : null,
                fechaVencimiento != null ? fechaVencimiento.toLocalDate() : null,
                resultado.getInt("Cantidad_Inicial"),
                resultado.getInt("Cantidad_Actual"),
                resultado.getString("Estado"),
                resultado.getBigDecimal("Total"),
                resultado.getInt("Id_producto"),
                resultado.getInt("Id_Detalle"));
    }
}
