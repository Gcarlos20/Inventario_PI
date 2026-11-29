package com.service;

import com.Connection.ConexionDatabase;
import com.Daos.DetalleSolicitudCocinaDao;
import com.Daos.LoteDao;
import com.Daos.ProductoDAO;
import com.Daos.SolicitudCocinaDao;
import com.model.DetalleSolicitudCocina;
import com.model.Producto;
import com.model.SolicitudCocina;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Map;
import java.util.stream.Collectors;

/** Reglas y transacciones para solicitar y despachar insumos de cocina. */
public class SolicitudCocinaService {
    private static final int ID_TIPO_MOVIMIENTO_SALIDA = 2;
    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter HORA_LOCAL =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.forLanguageTag("es-CO"));
    private final SolicitudCocinaDao solicitudDao = new SolicitudCocinaDao();
    private final DetalleSolicitudCocinaDao detalleDao = new DetalleSolicitudCocinaDao();
    private final ProductoDAO productoDao = new ProductoDAO();
    private final LoteDao loteDao = new LoteDao();
    private static final String MENSAJE_BLOQUEO_VENCIDO =
            "Bloqueo por lote vencido (RF15): El producto %s tiene lotes vencidos y no puede despacharse a cocina. "
                    + "Registre la baja en el módulo 'Mermas y bajas'.";

    public List<SolicitudCocina> listar() throws SQLException { return solicitudDao.listar(); }
    public List<SolicitudCocina> listarDeUsuario(int idUsuario) throws SQLException {
        if (idUsuario <= 0) throw new IllegalArgumentException("El usuario debe ser válido.");
        return solicitudDao.listar(idUsuario);
    }
    public List<DetalleSolicitudCocina> listarDetalles(int idSolicitud) throws SQLException {
        return detalleDao.listarPorSolicitud(idSolicitud);
    }

    public List<Producto> listarProductosDisponiblesCocina() throws SQLException {
        return aplicarStockAptoCocina(productoDao.listarTodos(), LocalDate.now(ZONA_COLOMBIA));
    }

    public List<Producto> buscarProductosDisponiblesCocina(String termino) throws SQLException {
        List<Producto> encontrados = productoDao.buscarPorCodigoONombre(termino);
        List<Producto> disponibles = aplicarStockAptoCocina(encontrados, LocalDate.now(ZONA_COLOMBIA));
        if (disponibles.isEmpty()) {
            for (Producto producto : encontrados) {
                if (producto.getStockInventario() <= 0) continue;
                LoteDao.DisponibilidadCocina existencia = disponibilidad(producto.getIdProducto());
                if (existencia.getStockVigente() == 0 && existencia.getStockVencido() > 0) {
                    throw new SQLException(mensajeBloqueoLoteVencido(producto.getDescripcion()));
                }
            }
        }
        return disponibles;
    }

    public int validarStockAptoCocina(int idProducto, String nombreProducto) throws SQLException {
        Producto producto = productoDao.obtenerPorId(idProducto);
        if (producto == null) throw new SQLException("No existe el producto seleccionado.");
        LoteDao.DisponibilidadCocina existencia = disponibilidad(idProducto);
        int stockApto = Math.min(producto.getStockInventario(), existencia.getStockVigente());
        if (stockApto <= 0 && existencia.getStockVencido() > 0) {
            throw new SQLException(mensajeBloqueoLoteVencido(
                    nombreProducto == null || nombreProducto.isBlank()
                            ? producto.getDescripcion() : nombreProducto));
        }
        return stockApto;
    }

    public int crear(SolicitudCocina solicitud) throws SQLException {
        validar(solicitud);
        try (Connection conexion = ConexionDatabase.conectar()) {
            conexion.setAutoCommit(false);
            try {
                LocalDate fechaActual = LocalDate.now(ZONA_COLOMBIA);
                for (DetalleSolicitudCocina detalle : solicitud.getDetalles()) {
                    LoteDao.DisponibilidadCocina existencia = loteDao.obtenerDisponibilidadCocina(
                            conexion, detalle.getIdProducto(), fechaActual);
                    if (existencia.getStockVigente() == 0 && existencia.getStockVencido() > 0) {
                        throw new SQLException(mensajeBloqueoLoteVencido(detalle.getNombreProducto()));
                    }
                }
                int id = solicitudDao.insertar(conexion, solicitud);
                for (DetalleSolicitudCocina detalle : solicitud.getDetalles()) {
                    detalleDao.insertar(conexion, id, detalle);
                }
                conexion.commit();
                return id;
            } catch (SQLException | RuntimeException error) {
                rollback(conexion, error);
                throw error;
            }
        }
    }

    /** Entrega todo lo que haya disponible y deja pendiente el saldo sin existencias. */
    public String entregarDisponible(int idSolicitud, int idUsuario) throws SQLException {
        if (idSolicitud <= 0 || idUsuario <= 0) throw new IllegalArgumentException("Solicitud o usuario no válido.");
        try (Connection conexion = ConexionDatabase.conectar()) {
            conexion.setAutoCommit(false);
            try {
                String estado = solicitudDao.bloquearEstado(conexion, idSolicitud);
                if ("Rechazada".equals(estado) || "Entregada".equals(estado)) {
                    throw new SQLException("Esta solicitud ya está cerrada.");
                }

                List<DetalleSolicitudCocina> detalles = detalleDao.bloquearPendientes(conexion, idSolicitud);
                if (detalles.isEmpty()) throw new SQLException("La solicitud no contiene productos.");
                boolean entregoAlgo = false;
                boolean quedaPendiente = false;
                LocalDate fechaActual = LocalDate.now(ZONA_COLOMBIA);
                for (DetalleSolicitudCocina detalle : detalles) {
                    int restante = detalle.getCantidadSolicitada() - detalle.getCantidadEntregada();
                    if (restante <= 0) continue;
                    LoteDao.DisponibilidadCocina existencia = loteDao.obtenerDisponibilidadCocina(
                            conexion, detalle.getIdProducto(), fechaActual);
                    if (existencia.getStockVigente() == 0 && existencia.getStockVencido() > 0) {
                        throw new SQLException(mensajeBloqueoLoteVencido(detalle.getNombreProducto()));
                    }
                    int entregado = Math.min(restante,
                            Math.min(detalle.getStockActual(), existencia.getStockVigente()));
                    if (entregado > 0) {
                        int stockNuevo = detalle.getStockActual() - entregado;
                        List<LoteDao.ConsumoLote> lotesConsumidos = loteDao.descontarFEFOVigente(
                                conexion, detalle.getIdProducto(), entregado, fechaActual);
                        productoDao.actualizarStock(conexion, detalle.getIdProducto(), stockNuevo);
                        detalleDao.actualizarEntrega(conexion, detalle.getIdDetalle(), entregado);
                        int stockRestante = detalle.getStockActual();
                        for (LoteDao.ConsumoLote consumo : lotesConsumidos) {
                            int stockDespuesDelConsumo = stockRestante - consumo.getCantidad();
                            insertarMovimiento(conexion, idSolicitud, idUsuario, detalle,
                                    consumo.getCantidad(), stockRestante, stockDespuesDelConsumo,
                                    consumo.getIdLote());
                            stockRestante = stockDespuesDelConsumo;
                        }
                        entregoAlgo = true;
                    }
                    if (entregado < restante) quedaPendiente = true;
                }
                if (!entregoAlgo) throw new SQLException("No hay existencias disponibles para entregar.");
                solicitudDao.actualizarEstado(conexion, idSolicitud, quedaPendiente ? "Parcial" : "Entregada");
                conexion.commit();
                return quedaPendiente ? "Parcial" : "Entregada";
            } catch (SQLException | RuntimeException error) {
                rollback(conexion, error);
                throw error;
            }
        }
    }

    public void rechazar(int idSolicitud) throws SQLException {
        try (Connection conexion = ConexionDatabase.conectar()) {
            conexion.setAutoCommit(false);
            try (PreparedStatement consulta = conexion.prepareStatement(
                    "UPDATE public.\"SOLICITUDES_COCINA\" SET \"Estado\" = 'Rechazada' "
                            + "WHERE \"Id_Solicitud\" = ? AND \"Estado\" IN ('Pendiente', 'Parcial')")) {
                consulta.setInt(1, idSolicitud);
                if (consulta.executeUpdate() != 1) throw new SQLException("La solicitud no está pendiente.");
                conexion.commit();
            } catch (SQLException | RuntimeException error) {
                rollback(conexion, error);
                throw error;
            }
        }
    }

    private void insertarMovimiento(Connection conexion, int idSolicitud, int idUsuario,
                                    DetalleSolicitudCocina detalle, int cantidad,
                                    int stockAnterior, int stockNuevo, int idLote)
            throws SQLException {
        String sql = "INSERT INTO public.\"MOVIMIENTOS\" "
                + "(\"Tipo_Movimiento\", \"Cantidad\", \"Stock_Anterior\", \"Stock_Nuevo\", "
                + "\"Motivo\", \"Fecha_Movimiento\", \"Observacion\", \"Id_Tipo_Movimiento\", "
                + "\"Id_Producto\", \"Id_Usuario\", \"Id_Lote\") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setString(1, "Salida");
            consulta.setInt(2, cantidad);
            consulta.setInt(3, stockAnterior);
            consulta.setInt(4, stockNuevo);
            consulta.setString(5, "Solicitud de cocina");
            ZonedDateTime fechaHoraRegistro = ZonedDateTime.now(ZONA_COLOMBIA);
            consulta.setTimestamp(6, Timestamp.valueOf(fechaHoraRegistro.toLocalDateTime()));
            consulta.setString(7, observacionMovimiento(
                    idSolicitud, idLote, cantidad, fechaHoraRegistro));
            consulta.setInt(8, ID_TIPO_MOVIMIENTO_SALIDA);
            consulta.setInt(9, detalle.getIdProducto());
            consulta.setInt(10, idUsuario);
            if (idLote > 0) consulta.setInt(11, idLote);
            else consulta.setNull(11, Types.INTEGER);
            if (consulta.executeUpdate() != 1) throw new SQLException("No se pudo registrar la salida de inventario.");
        }
    }

    static String observacionMovimiento(int idSolicitud, int idLote, int cantidad,
                                        ZonedDateTime fechaHoraRegistro) {
        String loteAfectado = idLote > 0 ? "Lote #" + idLote : "Sin lote asignado";
        String horaLocal = HORA_LOCAL.format(fechaHoraRegistro.withZoneSameInstant(ZONA_COLOMBIA));
        return "Solicitud de cocina #" + idSolicitud + " | " + loteAfectado
                + " | Cantidad: " + cantidad + " | Hora: " + horaLocal;
    }

    static String mensajeBloqueoLoteVencido(String nombreProducto) {
        String nombre = nombreProducto == null || nombreProducto.isBlank()
                ? "seleccionado" : "[" + nombreProducto.trim() + "]";
        return String.format(MENSAJE_BLOQUEO_VENCIDO, nombre);
    }

    private List<Producto> aplicarStockAptoCocina(List<Producto> productos, LocalDate fechaActual)
            throws SQLException {
        List<Integer> ids = productos.stream()
                .map(Producto::getIdProducto)
                .collect(Collectors.toList());
        Map<Integer, LoteDao.DisponibilidadCocina> existencias =
                loteDao.listarDisponibilidadCocina(ids, fechaActual);
        return aplicarStockAptoCocina(productos, existencias);
    }

    static List<Producto> aplicarStockAptoCocina(
            List<Producto> productos, Map<Integer, LoteDao.DisponibilidadCocina> existencias) {
        List<Producto> disponibles = new ArrayList<>();
        for (Producto producto : productos) {
            LoteDao.DisponibilidadCocina existencia = existencias.get(producto.getIdProducto());
            int stockVigente = existencia == null ? 0 : existencia.getStockVigente();
            int stockApto = Math.min(producto.getStockInventario(), stockVigente);
            if (stockApto > 0) {
                producto.setStockInventario(stockApto);
                disponibles.add(producto);
            }
        }
        return disponibles;
    }

    private LoteDao.DisponibilidadCocina disponibilidad(int idProducto) throws SQLException {
        try (Connection conexion = ConexionDatabase.conectar()) {
            return loteDao.obtenerDisponibilidadCocina(
                    conexion, idProducto, LocalDate.now(ZONA_COLOMBIA));
        }
    }

    private void validar(SolicitudCocina solicitud) {
        if (solicitud == null || solicitud.getIdUsuario() <= 0 || solicitud.getDetalles() == null
                || solicitud.getDetalles().isEmpty()) {
            throw new IllegalArgumentException("La solicitud requiere un usuario y al menos un producto.");
        }
        for (DetalleSolicitudCocina detalle : solicitud.getDetalles()) {
            if (detalle == null || detalle.getIdProducto() <= 0 || detalle.getCantidadSolicitada() <= 0) {
                throw new IllegalArgumentException("Cada producto debe tener una cantidad mayor que cero.");
            }
        }
    }

    private void rollback(Connection conexion, Exception error) {
        try { conexion.rollback(); } catch (SQLException fallo) { error.addSuppressed(fallo); }
    }
}
