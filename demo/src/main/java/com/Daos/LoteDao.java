package com.Daos;

import com.Connection.ConexionDatabase;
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
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LoteDao {
    private final ConnectionProvider connectionProvider;

    public LoteDao() {
        this(ConexionDatabase::conectar);
    }

    LoteDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    /** Lista todos los lotes con saldo para registrar bajas, incluidos los vencidos. */
    public List<Lote> listarLotesConStockParaMerma(long idProducto) throws SQLException {
        if (idProducto <= 0 || idProducto > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("El ID del producto no es válido.");
        }
        String sql = "SELECT \"Id_Lote\", \"Fechas_Ingreso\", \"Fecha_Vencimiento\", "
                + "\"Cantidad_Inicial\", \"Cantidad_Actual\", \"Estado\", \"Total\", "
                + "\"Id_producto\", \"Id_Detalle\" FROM public.\"LOTE\" "
                + "WHERE \"Id_producto\" = ? AND \"Cantidad_Actual\" > 0 "
                + "ORDER BY \"Fecha_Vencimiento\" ASC NULLS LAST, "
                + "\"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC";
        List<Lote> lotes = new ArrayList<>();
        try (Connection conexion = connectionProvider.conectar();
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setLong(1, idProducto);
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next()) lotes.add(mapear(resultado));
            }
        }
        return lotes;
    }

    public Map<Integer, DisponibilidadCocina> listarDisponibilidadCocina(
            Collection<Integer> idsProducto, LocalDate fechaActual) throws SQLException {
        if (fechaActual == null) throw new IllegalArgumentException("La fecha actual es obligatoria.");
        Map<Integer, DisponibilidadCocina> disponibilidad = new HashMap<>();
        if (idsProducto == null || idsProducto.isEmpty()) return disponibilidad;

        String parametros = String.join(",", java.util.Collections.nCopies(idsProducto.size(), "?"));
        String sql = "SELECT \"Id_producto\", "
                + "COALESCE(SUM(CASE WHEN \"Estado\" = 'Activo' "
                + "AND (\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= ?) "
                + "THEN \"Cantidad_Actual\" ELSE 0 END), 0) AS \"Stock_Vigente\", "
                + "COALESCE(SUM(CASE WHEN \"Estado\" IN ('Activo', 'Vencido') "
                + "AND \"Fecha_Vencimiento\" < ? THEN \"Cantidad_Actual\" ELSE 0 END), 0) AS \"Stock_Vencido\" "
                + "FROM public.\"LOTE\" WHERE \"Cantidad_Actual\" > 0 AND \"Id_producto\" IN ("
                + parametros + ") GROUP BY \"Id_producto\"";
        try (Connection conexion = com.Connection.ConexionDatabase.conectar();
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setDate(1, Date.valueOf(fechaActual));
            consulta.setDate(2, Date.valueOf(fechaActual));
            int indice = 3;
            for (Integer idProducto : idsProducto) {
                if (idProducto == null || idProducto <= 0) {
                    throw new IllegalArgumentException("Los IDs de producto deben ser válidos.");
                }
                consulta.setInt(indice++, idProducto);
            }
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next()) {
                    disponibilidad.put(resultado.getInt("Id_producto"),
                            new DisponibilidadCocina(
                                    resultado.getInt("Stock_Vigente"),
                                    resultado.getInt("Stock_Vencido")));
                }
            }
        }
        return disponibilidad;
    }

    public DisponibilidadCocina obtenerDisponibilidadCocina(
            Connection conexion, int idProducto, LocalDate fechaActual) throws SQLException {
        if (idProducto <= 0 || fechaActual == null) {
            throw new IllegalArgumentException("El producto y la fecha actual deben ser válidos.");
        }
        String sql = "SELECT "
                + "COALESCE(SUM(CASE WHEN \"Estado\" = 'Activo' "
                + "AND (\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= ?) "
                + "THEN \"Cantidad_Actual\" ELSE 0 END), 0) AS \"Stock_Vigente\", "
                + "COALESCE(SUM(CASE WHEN \"Estado\" IN ('Activo', 'Vencido') "
                + "AND \"Fecha_Vencimiento\" < ? THEN \"Cantidad_Actual\" ELSE 0 END), 0) AS \"Stock_Vencido\" "
                + "FROM public.\"LOTE\" WHERE \"Id_producto\" = ? AND \"Cantidad_Actual\" > 0";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setDate(1, Date.valueOf(fechaActual));
            consulta.setDate(2, Date.valueOf(fechaActual));
            consulta.setInt(3, idProducto);
            try (ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) return new DisponibilidadCocina(0, 0);
                return new DisponibilidadCocina(
                        resultado.getInt("Stock_Vigente"),
                        resultado.getInt("Stock_Vencido"));
            }
        }
    }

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
        descontarCantidad(conexion, idLote, cantidad, estadoSinExistencias, null);
    }

    private void descontarCantidad(Connection conexion, int idLote, int cantidad,
                                   String estadoSinExistencias, LocalDate fechaActual)
            throws SQLException {
        if (idLote <= 0 || cantidad <= 0) {
            throw new IllegalArgumentException("El lote y la cantidad deben ser válidos.");
        }
        if (!"Agotado".equals(estadoSinExistencias) && !"Vencido".equals(estadoSinExistencias)) {
            throw new IllegalArgumentException("El estado final del lote no es válido.");
        }
        String sql = "UPDATE public.\"LOTE\" SET "
                + "\"Cantidad_Actual\" = \"Cantidad_Actual\" - ?, "
                + "\"Estado\" = CASE WHEN \"Cantidad_Actual\" - ? = 0 THEN ? ELSE \"Estado\" END "
                + "WHERE \"Id_Lote\" = ? AND \"Estado\" = 'Activo' AND \"Cantidad_Actual\" >= ?"
                + (fechaActual == null ? "" : " AND (\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= ?)");
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, cantidad);
            consulta.setInt(2, cantidad);
            consulta.setString(3, estadoSinExistencias);
            consulta.setInt(4, idLote);
            consulta.setInt(5, cantidad);
            if (fechaActual != null) consulta.setDate(6, Date.valueOf(fechaActual));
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

    /** Descuenta en FEFO cualquier lote con saldo para permitir registrar mermas vencidas. */
    public List<ConsumoLote> descontarFEFOParaMerma(Connection conexion, int idProducto, int cantidad,
                                                    String estadoSinExistencias) throws SQLException {
        if (idProducto <= 0 || cantidad <= 0) {
            throw new IllegalArgumentException("El producto y la cantidad deben ser válidos.");
        }
        if (!"Agotado".equals(estadoSinExistencias) && !"Vencido".equals(estadoSinExistencias)) {
            throw new IllegalArgumentException("El estado final del lote no es válido.");
        }
        String sql = "SELECT \"Id_Lote\", \"Cantidad_Actual\" FROM public.\"LOTE\" "
                + "WHERE \"Id_producto\" = ? AND \"Cantidad_Actual\" > 0 "
                + "ORDER BY \"Fecha_Vencimiento\" ASC NULLS LAST, "
                + "\"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC FOR UPDATE";
        List<ConsumoLote> consumos = new ArrayList<>();
        int restante = cantidad;
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, idProducto);
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next() && restante > 0) {
                    int idLote = resultado.getInt("Id_Lote");
                    int disponible = resultado.getInt("Cantidad_Actual");
                    int descontar = Math.min(disponible, restante);
                    descontarCantidadParaMerma(
                            conexion, idLote, descontar, estadoSinExistencias);
                    consumos.add(new ConsumoLote(idLote, descontar));
                    restante -= descontar;
                }
            }
        }
        if (restante > 0) consumos.add(new ConsumoLote(0, restante));
        return consumos;
    }

    private void descontarCantidadParaMerma(Connection conexion, int idLote, int cantidad,
                                            String estadoSinExistencias) throws SQLException {
        String sql = "UPDATE public.\"LOTE\" SET "
                + "\"Cantidad_Actual\" = \"Cantidad_Actual\" - ?, "
                + "\"Estado\" = CASE WHEN \"Cantidad_Actual\" - ? = 0 THEN ? ELSE \"Estado\" END "
                + "WHERE \"Id_Lote\" = ? AND \"Cantidad_Actual\" >= ?";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, cantidad);
            consulta.setInt(2, cantidad);
            consulta.setString(3, estadoSinExistencias);
            consulta.setInt(4, idLote);
            consulta.setInt(5, cantidad);
            if (consulta.executeUpdate() != 1) {
                throw new SQLException("No se pudo descontar la cantidad del lote para la merma.");
            }
        }
    }

    /** Descuenta estrictamente de lotes vigentes, sin permitir saldos sin lote trazable. */
    public List<ConsumoLote> descontarFEFOVigente(Connection conexion, int idProducto, int cantidad,
                                                  LocalDate fechaActual) throws SQLException {
        if (idProducto <= 0 || cantidad <= 0 || fechaActual == null) {
            throw new IllegalArgumentException("El producto, la cantidad y la fecha deben ser válidos.");
        }
        String sql = "SELECT \"Id_Lote\", \"Cantidad_Actual\" FROM public.\"LOTE\" "
                + "WHERE \"Id_producto\" = ? AND \"Estado\" = 'Activo' AND \"Cantidad_Actual\" > 0 "
                + "AND (\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= ?) "
                + "ORDER BY \"Fecha_Vencimiento\" ASC NULLS LAST, "
                + "\"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC FOR UPDATE";
        List<ConsumoLote> consumos = new ArrayList<>();
        int restante = cantidad;
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, idProducto);
            consulta.setDate(2, Date.valueOf(fechaActual));
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next() && restante > 0) {
                    int idLote = resultado.getInt("Id_Lote");
                    int descontar = Math.min(resultado.getInt("Cantidad_Actual"), restante);
                    descontarCantidad(conexion, idLote, descontar, "Agotado", fechaActual);
                    consumos.add(new ConsumoLote(idLote, descontar));
                    restante -= descontar;
                }
            }
        }
        if (restante > 0) {
            throw new SQLException("No hay existencias vigentes suficientes para entregar el producto.");
        }
        return consumos;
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

    public static final class DisponibilidadCocina {
        private final int stockVigente;
        private final int stockVencido;

        public DisponibilidadCocina(int stockVigente, int stockVencido) {
            this.stockVigente = stockVigente;
            this.stockVencido = stockVencido;
        }

        public int getStockVigente() { return stockVigente; }
        public int getStockVencido() { return stockVencido; }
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
