package com.service;

import com.Connection.ConexionDatabase;
import com.Daos.LoteDao;
import com.Daos.MermaDao;
import com.Daos.ProductoDAO;
import com.model.Lote;
import com.model.Merma;
import com.model.Usuario;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Coordina las bajas de lotes, stock y movimientos en una única transacción. */
public class MermaService {
    public static final int ID_LOTE_AUTOMATICO = -1;
    public static final int ID_TIPO_VENCIMIENTO = 5;
    public static final int ID_TIPO_MERMA_DANO = 6;

    private final LoteDao loteDao = new LoteDao();
    private final MermaDao mermaDao = new MermaDao();
    private final ProductoDAO productoDao = new ProductoDAO();

    /** Registra cada línea de baja y devuelve la cantidad de movimientos insertados. */
    public int registrarMermas(List<Merma> mermas, Usuario usuarioActivo) throws SQLException {
        validar(mermas, usuarioActivo);
        List<Merma> ordenadas = new ArrayList<>(mermas);
        ordenadas.sort(Comparator.comparingInt(Merma::getIdProducto)
                .thenComparingInt(Merma::getIdLote));

        try (Connection conexion = ConexionDatabase.conectar()) {
            conexion.setAutoCommit(false);
            try {
                int movimientos = 0;
                for (Merma merma : ordenadas) {
                    movimientos += registrarUna(conexion, merma, usuarioActivo.getIdUsuario());
                }
                conexion.commit();
                return movimientos;
            } catch (SQLException | RuntimeException error) {
                rollback(conexion, error);
                throw error;
            }
        }
    }

    private int registrarUna(Connection conexion, Merma merma, int idUsuario) throws SQLException {
        int stockAnterior = productoDao.obtenerStockParaActualizar(conexion, merma.getIdProducto());
        if (merma.getIdLote() == ID_LOTE_AUTOMATICO) {
            if (merma.getCantidad() > stockAnterior) {
                throw new SQLException("La cantidad de baja supera el stock actual del producto.");
            }
            return registrarAutomatico(conexion, merma, idUsuario, stockAnterior);
        }
        if (merma.getIdLote() > 0) {
            Lote lote = loteDao.obtenerParaActualizar(conexion, merma.getIdLote(), merma.getIdProducto());
            if (!"Activo".equalsIgnoreCase(lote.getEstado()) || lote.getCantidadActual() <= 0) {
                throw new SQLException("El lote seleccionado no está activo o no tiene existencias.");
            }
            if (merma.getCantidad() > lote.getCantidadActual()) {
                throw new SQLException("La cantidad de baja supera las existencias del lote.");
            }
        }
        if (merma.getCantidad() > stockAnterior) {
            throw new SQLException("La cantidad de baja supera el stock actual del producto.");
        }

        int stockNuevo = stockAnterior - merma.getCantidad();
        String motivo = motivoPara(merma.getIdTipoMovimiento());
        String estadoSinExistencias = merma.getIdTipoMovimiento() == ID_TIPO_VENCIMIENTO
                ? "Vencido" : "Agotado";
        mermaDao.registrarBaja(conexion, merma, motivo, stockAnterior, stockNuevo,
                idUsuario, estadoSinExistencias);
        return 1;
    }

    private int registrarAutomatico(Connection conexion, Merma merma, int idUsuario,
                                    int stockAnterior) throws SQLException {
        int stockNuevo = stockAnterior - merma.getCantidad();
        String estadoSinExistencias = merma.getIdTipoMovimiento() == ID_TIPO_VENCIMIENTO
                ? "Vencido" : "Agotado";
        List<LoteDao.ConsumoLote> consumos = loteDao.descontarFEFO(
                conexion, merma.getIdProducto(), merma.getCantidad(), estadoSinExistencias);
        productoDao.actualizarStock(conexion, merma.getIdProducto(), stockNuevo);

        String motivo = motivoPara(merma.getIdTipoMovimiento());
        int stockRestante = stockAnterior;
        for (LoteDao.ConsumoLote consumo : consumos) {
            int stockDespuesDelConsumo = stockRestante - consumo.getCantidad();
            registrarMovimiento(conexion, merma, motivo, consumo.getCantidad(),
                    stockRestante, stockDespuesDelConsumo, idUsuario, consumo.getIdLote());
            stockRestante = stockDespuesDelConsumo;
        }
        return consumos.size();
    }

    private void registrarMovimiento(Connection conexion, Merma merma, String motivo,
                                    int cantidad, int stockAnterior, int stockNuevo,
                                    int idUsuario, int idLote) throws SQLException {
        String sql = "INSERT INTO public.\"MOVIMIENTOS\" "
                + "(\"Tipo_Movimiento\", \"Cantidad\", \"Stock_Anterior\", \"Stock_Nuevo\", "
                + "\"Motivo\", \"Fecha_Movimiento\", \"Observacion\", \"Id_Tipo_Movimiento\", "
                + "\"Id_Producto\", \"Id_Usuario\", \"Id_Lote\") "
                + "VALUES ('Salida', ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, ?, ?, ?, ?)";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, cantidad);
            consulta.setInt(2, stockAnterior);
            consulta.setInt(3, stockNuevo);
            consulta.setString(4, motivo);
            consulta.setString(5, merma.getObservacion());
            consulta.setInt(6, merma.getIdTipoMovimiento());
            consulta.setInt(7, merma.getIdProducto());
            consulta.setInt(8, idUsuario);
            if (idLote > 0) consulta.setInt(9, idLote);
            else consulta.setNull(9, Types.INTEGER);
            if (consulta.executeUpdate() != 1) {
                throw new SQLException("No se pudo registrar el movimiento de baja.");
            }
        }
    }

    private void validar(List<Merma> mermas, Usuario usuarioActivo) {
        if (usuarioActivo == null || usuarioActivo.getIdUsuario() <= 0) {
            throw new IllegalArgumentException("Se requiere un usuario activo con ID válido.");
        }
        Objects.requireNonNull(mermas, "La lista de mermas es obligatoria.");
        if (mermas.isEmpty()) throw new IllegalArgumentException("Agrega al menos una baja.");
        for (Merma merma : mermas) {
            Objects.requireNonNull(merma, "La lista contiene una baja nula.");
            if (merma.getIdProducto() <= 0 || merma.getCantidad() <= 0) {
                throw new IllegalArgumentException("Cada baja requiere un producto y una cantidad válidos.");
            }
            if (merma.getIdLote() < ID_LOTE_AUTOMATICO) {
                throw new IllegalArgumentException("El lote indicado no es válido.");
            }
            if (merma.getIdTipoMovimiento() != ID_TIPO_VENCIMIENTO
                    && merma.getIdTipoMovimiento() != ID_TIPO_MERMA_DANO) {
                throw new IllegalArgumentException("El tipo de movimiento debe ser 5 (vencimiento) o 6 (merma o daño).");
            }
        }
    }

    private String motivoPara(int idTipoMovimiento) {
        return idTipoMovimiento == ID_TIPO_VENCIMIENTO
                ? "Baja de producto por vencimiento o caducidad"
                : "Ajuste de inventario por merma o daño";
    }

    private void rollback(Connection conexion, Exception error) {
        try {
            conexion.rollback();
        } catch (SQLException fallo) {
            error.addSuppressed(fallo);
        }
    }
}
