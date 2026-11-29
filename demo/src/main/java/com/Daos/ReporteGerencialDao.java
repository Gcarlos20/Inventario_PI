package com.Daos;

import com.Connection.ConexionDatabase;
import com.model.ReporteGerencial;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Consultas agregadas para los reportes gerenciales. */
public class ReporteGerencialDao {
    private final ConnectionProvider connectionProvider;

    public ReporteGerencialDao() {
        this(ConexionDatabase::conectar);
    }

    ReporteGerencialDao(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    public List<ReporteGerencial.LotePorVencer> reporteProximosAVencer(int diasLimite)
            throws SQLException {
        if (diasLimite < 0) {
            throw new IllegalArgumentException("El límite de días no puede ser negativo.");
        }
        return listarLotesActivos(diasLimite);
    }

    public List<ReporteGerencial.LotePorVencer> reporteTodosLosLotesActivos()
            throws SQLException {
        return listarLotesActivos(null);
    }

    private List<ReporteGerencial.LotePorVencer> listarLotesActivos(Integer diasLimite)
            throws SQLException {
        String sql = "SELECT l.\"Id_Lote\", p.\"Codigo\", p.\"Descripcion\", "
                + "l.\"Fecha_Vencimiento\", l.\"Cantidad_Actual\", "
                + "(l.\"Fecha_Vencimiento\" - CURRENT_DATE) AS \"Dias_Restantes\" "
                + "FROM public.\"LOTE\" l "
                + "JOIN public.\"PRODUCTOS\" p ON p.\"Id_Producto\" = l.\"Id_producto\" "
                + "WHERE l.\"Estado\" = 'Activo' AND l.\"Cantidad_Actual\" > 0 "
                + (diasLimite == null ? "" : "AND l.\"Fecha_Vencimiento\" IS NOT NULL "
                        + "AND l.\"Fecha_Vencimiento\" <= CURRENT_DATE + ? ")
                + "ORDER BY l.\"Fecha_Vencimiento\" ASC NULLS LAST, "
                + "p.\"Descripcion\" ASC, l.\"Id_Lote\" ASC";
        List<ReporteGerencial.LotePorVencer> lotes = new ArrayList<>();
        try (Connection conexion = obtenerConexion();
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            if (diasLimite != null) consulta.setInt(1, diasLimite);
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next()) {
                    Date fecha = resultado.getDate("Fecha_Vencimiento");
                    Object diasRestantes = resultado.getObject("Dias_Restantes");
                    lotes.add(new ReporteGerencial.LotePorVencer(
                            resultado.getInt("Id_Lote"),
                            resultado.getString("Codigo"),
                            resultado.getString("Descripcion"),
                            fecha != null ? fecha.toLocalDate() : null,
                            resultado.getInt("Cantidad_Actual"),
                            diasRestantes != null ? ((Number) diasRestantes).intValue() : null));
                }
            }
        }
        return lotes;
    }

    public List<ReporteGerencial.MermaPorProducto> reporteMermasPorProducto(
            LocalDate desde, LocalDate hasta) throws SQLException {
        validarRango(desde, hasta);
        String sql = "SELECT p.\"Id_Producto\", p.\"Codigo\", p.\"Descripcion\", "
                + "COALESCE(NULLIF(BTRIM(m.\"Motivo\"), ''), 'Sin motivo') AS \"Motivo\", "
                + "SUM(m.\"Cantidad\") AS \"Unidades_Perdidas\" "
                + "FROM public.\"MOVIMIENTOS\" m "
                + "JOIN public.\"PRODUCTOS\" p ON p.\"Id_Producto\" = m.\"Id_Producto\" "
                + "WHERE m.\"Id_Tipo_Movimiento\" IN (5, 6) "
                + "AND CAST(m.\"Fecha_Movimiento\" AS date) BETWEEN ? AND ? "
                + "GROUP BY p.\"Id_Producto\", p.\"Codigo\", p.\"Descripcion\", "
                + "COALESCE(NULLIF(BTRIM(m.\"Motivo\"), ''), 'Sin motivo') "
                + "ORDER BY \"Unidades_Perdidas\" DESC, p.\"Descripcion\" ASC, \"Motivo\" ASC";
        List<ReporteGerencial.MermaPorProducto> mermas = new ArrayList<>();
        try (Connection conexion = obtenerConexion();
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setDate(1, Date.valueOf(desde));
            consulta.setDate(2, Date.valueOf(hasta));
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next()) {
                    mermas.add(new ReporteGerencial.MermaPorProducto(
                            resultado.getInt("Id_Producto"),
                            resultado.getString("Codigo"),
                            resultado.getString("Descripcion"),
                            resultado.getString("Motivo"),
                            resultado.getLong("Unidades_Perdidas")));
                }
            }
        }
        return mermas;
    }

    public List<ReporteGerencial.ConsumoCocina> reporteMayorConsumoCocina(
            LocalDate desde, LocalDate hasta) throws SQLException {
        validarRango(desde, hasta);
        String sql = "SELECT p.\"Id_Producto\", p.\"Codigo\", p.\"Descripcion\", "
                + "SUM(m.\"Cantidad\") AS \"Unidades_Consumidas\" "
                + "FROM public.\"MOVIMIENTOS\" m "
                + "JOIN public.\"PRODUCTOS\" p ON p.\"Id_Producto\" = m.\"Id_Producto\" "
                + "WHERE m.\"Id_Tipo_Movimiento\" = 2 "
                + "AND m.\"Motivo\" = 'Solicitud de cocina' "
                + "AND CAST(m.\"Fecha_Movimiento\" AS date) BETWEEN ? AND ? "
                + "GROUP BY p.\"Id_Producto\", p.\"Codigo\", p.\"Descripcion\" "
                + "ORDER BY \"Unidades_Consumidas\" DESC, p.\"Descripcion\" ASC";
        List<ReporteGerencial.ConsumoCocina> consumos = new ArrayList<>();
        try (Connection conexion = obtenerConexion();
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setDate(1, Date.valueOf(desde));
            consulta.setDate(2, Date.valueOf(hasta));
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next()) {
                    consumos.add(new ReporteGerencial.ConsumoCocina(
                            resultado.getInt("Id_Producto"),
                            resultado.getString("Codigo"),
                            resultado.getString("Descripcion"),
                            resultado.getLong("Unidades_Consumidas")));
                }
            }
        }
        return consumos;
    }

    public List<ReporteGerencial.ComprasPorProveedor> reporteComprasPorProveedor(
            LocalDate desde, LocalDate hasta) throws SQLException {
        validarRango(desde, hasta);
        String sql = "SELECT p.\"Id_Proveedores\", p.\"Nombre_Empresa\", "
                + "COUNT(*) AS \"Cantidad_Compras\", "
                + "SUM(COALESCE(c.\"TotalCompra\", 0)) AS \"Monto_Total\" "
                + "FROM public.\"COMPRAS\" c "
                + "JOIN public.\"PROVEEDORES\" p ON p.\"Id_Proveedores\" = c.\"Id_Proveedores\" "
                + "WHERE c.\"Fecha_Compras\" BETWEEN ? AND ? "
                + "GROUP BY p.\"Id_Proveedores\", p.\"Nombre_Empresa\" "
                + "ORDER BY \"Monto_Total\" DESC, \"Cantidad_Compras\" DESC, p.\"Nombre_Empresa\" ASC";
        List<ReporteGerencial.ComprasPorProveedor> compras = new ArrayList<>();
        try (Connection conexion = obtenerConexion();
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setDate(1, Date.valueOf(desde));
            consulta.setDate(2, Date.valueOf(hasta));
            try (ResultSet resultado = consulta.executeQuery()) {
                while (resultado.next()) {
                    compras.add(new ReporteGerencial.ComprasPorProveedor(
                            resultado.getInt("Id_Proveedores"),
                            resultado.getString("Nombre_Empresa"),
                            resultado.getLong("Cantidad_Compras"),
                            resultado.getBigDecimal("Monto_Total")));
                }
            }
        }
        return compras;
    }

    private void validarRango(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException("Las fechas inicial y final son obligatorias.");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException("La fecha inicial no puede ser posterior a la final.");
        }
    }

    private Connection obtenerConexion() throws SQLException {
        Connection conexion = connectionProvider.conectar();
        if (conexion == null) {
            throw new SQLException("No se pudo establecer conexión con la base de datos.");
        }
        return conexion;
    }
}
