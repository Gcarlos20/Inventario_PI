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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Coordina las bajas de lotes, stock y movimientos en una única transacción. */
public class MermaService {
    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter HORA_LOCAL =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.forLanguageTag("es-CO"));
    public static final int ID_LOTE_AUTOMATICO = -1;
    public static final int ID_TIPO_VENCIMIENTO = 5;
    public static final int ID_TIPO_MERMA_DANO = 6;
    public static final String MOTIVO_VENCIMIENTO = "Baja por vencimiento o caducidad";
    public static final String MOTIVO_MERMA_OPERATIVA = "Merma operativa / descongelación";
    public static final String MOTIVO_DANO_FISICO = "Baja por daño físico o accidente";

    private final LoteDao loteDao = new LoteDao();
    private final MermaDao mermaDao = new MermaDao();
    private final ProductoDAO productoDao = new ProductoDAO();

    /** Registra cada línea de baja y devuelve la cantidad de movimientos insertados. */
    public int registrarMermas(List<Merma> mermas, Usuario usuarioActivo) throws SQLException {
        return registrarMermasConResumen(mermas, usuarioActivo).getMovimientos();
    }

    /** Registra las bajas y conserva el detalle real de lotes descontados para confirmación. */
    public ResumenRegistro registrarMermasConResumen(List<Merma> mermas, Usuario usuarioActivo)
            throws SQLException {
        validar(mermas, usuarioActivo);
        List<Merma> ordenadas = new ArrayList<>(mermas);
        ordenadas.sort(Comparator.comparingInt(Merma::getIdProducto)
                .thenComparingInt(Merma::getIdLote));

        try (Connection conexion = ConexionDatabase.conectar()) {
            conexion.setAutoCommit(false);
            try {
                ZonedDateTime registro = ZonedDateTime.now(ZONA_COLOMBIA);
                LocalDateTime fechaHoraRegistro = registro.toLocalDateTime();
                int movimientos = 0;
                int cantidadTotal = 0;
                Map<ClaveLote, Integer> lotesDescontados = new LinkedHashMap<>();
                for (Merma merma : ordenadas) {
                    LocalDateTime fechaMovimiento = merma.getFechaMovimiento() != null
                            ? merma.getFechaMovimiento().atTime(fechaHoraRegistro.toLocalTime())
                            : fechaHoraRegistro;
                    List<DescuentoLote> descuentos = registrarUna(conexion, merma,
                            usuarioActivo.getIdUsuario(), fechaMovimiento,
                            HORA_LOCAL.format(registro));
                    movimientos += descuentos.size();
                    cantidadTotal = Math.addExact(cantidadTotal, merma.getCantidad());
                    for (DescuentoLote descuento : descuentos) {
                        ClaveLote clave = new ClaveLote(descuento.getIdProducto(), descuento.getIdLote());
                        lotesDescontados.merge(clave, descuento.getCantidad(), Math::addExact);
                    }
                }
                conexion.commit();
                List<DescuentoLote> resumenLotes = new ArrayList<>();
                for (Map.Entry<ClaveLote, Integer> entrada : lotesDescontados.entrySet()) {
                    resumenLotes.add(new DescuentoLote(entrada.getKey().idProducto,
                            entrada.getKey().idLote, entrada.getValue()));
                }
                return new ResumenRegistro(cantidadTotal, movimientos, fechaHoraRegistro, resumenLotes);
            } catch (SQLException | RuntimeException error) {
                rollback(conexion, error);
                throw error;
            }
        }
    }

    private List<DescuentoLote> registrarUna(Connection conexion, Merma merma, int idUsuario,
                                             LocalDateTime fechaMovimiento, String horaRegistro)
            throws SQLException {
        int stockAnterior = productoDao.obtenerStockParaActualizar(conexion, merma.getIdProducto());
        if (merma.getIdLote() == ID_LOTE_AUTOMATICO) {
            if (merma.getCantidad() > stockAnterior) {
                throw new SQLException("La cantidad de baja supera el stock actual del producto.");
            }
            return registrarAutomatico(conexion, merma, idUsuario, stockAnterior,
                    fechaMovimiento, horaRegistro);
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
        String motivo = motivoPara(merma);
        String estadoSinExistencias = merma.getIdTipoMovimiento() == ID_TIPO_VENCIMIENTO
                ? "Vencido" : "Agotado";
        String observacion = observacionMovimiento(merma.getObservacion(), horaRegistro,
                merma.getIdLote(), merma.getCantidad());
        Merma mermaRegistrada = new Merma(merma.getIdLote(), merma.getIdProducto(),
                merma.getCantidad(), merma.getIdTipoMovimiento(), observacion,
                merma.getFechaMovimiento());
        mermaDao.registrarBaja(conexion, mermaRegistrada, motivo, stockAnterior, stockNuevo,
                idUsuario, estadoSinExistencias);
        return List.of(new DescuentoLote(merma.getIdProducto(),
                Math.max(merma.getIdLote(), 0), merma.getCantidad()));
    }

    private List<DescuentoLote> registrarAutomatico(Connection conexion, Merma merma, int idUsuario,
                                                    int stockAnterior, LocalDateTime fechaMovimiento,
                                                    String horaRegistro) throws SQLException {
        int stockNuevo = stockAnterior - merma.getCantidad();
        String estadoSinExistencias = merma.getIdTipoMovimiento() == ID_TIPO_VENCIMIENTO
                ? "Vencido" : "Agotado";
        List<LoteDao.ConsumoLote> consumos = loteDao.descontarFEFO(
                conexion, merma.getIdProducto(), merma.getCantidad(), estadoSinExistencias);
        productoDao.actualizarStock(conexion, merma.getIdProducto(), stockNuevo);

        String motivo = motivoPara(merma);
        int stockRestante = stockAnterior;
        List<DescuentoLote> descuentos = new ArrayList<>();
        for (LoteDao.ConsumoLote consumo : consumos) {
            int stockDespuesDelConsumo = stockRestante - consumo.getCantidad();
            registrarMovimiento(conexion, merma, motivo, consumo.getCantidad(),
                    stockRestante, stockDespuesDelConsumo, idUsuario, consumo.getIdLote(),
                    fechaMovimiento, horaRegistro);
            descuentos.add(new DescuentoLote(merma.getIdProducto(),
                    consumo.getIdLote(), consumo.getCantidad()));
            stockRestante = stockDespuesDelConsumo;
        }
        return descuentos;
    }

    private void registrarMovimiento(Connection conexion, Merma merma, String motivo,
                                    int cantidad, int stockAnterior, int stockNuevo,
                                    int idUsuario, int idLote, LocalDateTime fechaMovimiento,
                                    String horaRegistro) throws SQLException {
        String sql = "INSERT INTO public.\"MOVIMIENTOS\" "
                + "(\"Tipo_Movimiento\", \"Cantidad\", \"Stock_Anterior\", \"Stock_Nuevo\", "
                + "\"Motivo\", \"Fecha_Movimiento\", \"Observacion\", \"Id_Tipo_Movimiento\", "
                + "\"Id_Producto\", \"Id_Usuario\", \"Id_Lote\") "
                + "VALUES ('Salida', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, cantidad);
            consulta.setInt(2, stockAnterior);
            consulta.setInt(3, stockNuevo);
            consulta.setString(4, motivo);
            consulta.setTimestamp(5, java.sql.Timestamp.valueOf(fechaMovimiento));
            consulta.setString(6, observacionMovimiento(merma.getObservacion(),
                    horaRegistro, idLote, cantidad));
            consulta.setInt(7, merma.getIdTipoMovimiento());
            consulta.setInt(8, merma.getIdProducto());
            consulta.setInt(9, idUsuario);
            if (idLote > 0) consulta.setInt(10, idLote);
            else consulta.setNull(10, Types.INTEGER);
            if (consulta.executeUpdate() != 1) {
                throw new SQLException("No se pudo registrar el movimiento de baja.");
            }
        }
    }

    static String observacionMovimiento(String observacion, String horaRegistro,
                                        int idLote, int cantidad) {
        String detalleLote = idLote > 0 ? "Lote #" + idLote : "Sin lote asignado (stock general)";
        String base = observacion == null ? "" : observacion.trim();
        return (base.isEmpty() ? "" : base + " | ") + "Hora: " + horaRegistro
                + " | " + detalleLote + " | Cantidad: " + cantidad;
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
            String motivo = merma.getMotivo();
            if (motivo != null && !motivo.isBlank()
                    && !motivoPermitido(merma.getIdTipoMovimiento(), motivo)) {
                throw new IllegalArgumentException(
                        "El motivo seleccionado no corresponde al tipo de movimiento.");
            }
        }
    }

    static String motivoPara(Merma merma) {
        String motivo = merma.getMotivo();
        if (motivo != null && !motivo.isBlank()) return motivo;
        return merma.getIdTipoMovimiento() == ID_TIPO_VENCIMIENTO
                ? "Baja de producto por vencimiento o caducidad"
                : "Ajuste de inventario por merma o daño";
    }

    private boolean motivoPermitido(int idTipoMovimiento, String motivo) {
        if (idTipoMovimiento == ID_TIPO_VENCIMIENTO) {
            return MOTIVO_VENCIMIENTO.equals(motivo);
        }
        return MOTIVO_MERMA_OPERATIVA.equals(motivo) || MOTIVO_DANO_FISICO.equals(motivo);
    }

    private void rollback(Connection conexion, Exception error) {
        try {
            conexion.rollback();
        } catch (SQLException fallo) {
            error.addSuppressed(fallo);
        }
    }

    private static final class ClaveLote {
        private final int idProducto;
        private final int idLote;

        private ClaveLote(int idProducto, int idLote) {
            this.idProducto = idProducto;
            this.idLote = idLote;
        }

        @Override
        public boolean equals(Object objeto) {
            if (this == objeto) return true;
            if (!(objeto instanceof ClaveLote)) return false;
            ClaveLote otra = (ClaveLote) objeto;
            return idProducto == otra.idProducto && idLote == otra.idLote;
        }

        @Override
        public int hashCode() {
            return Objects.hash(idProducto, idLote);
        }
    }

    public static final class DescuentoLote {
        private final int idProducto;
        private final int idLote;
        private final int cantidad;

        private DescuentoLote(int idProducto, int idLote, int cantidad) {
            this.idProducto = idProducto;
            this.idLote = idLote;
            this.cantidad = cantidad;
        }

        public int getIdProducto() { return idProducto; }
        public int getIdLote() { return idLote; }
        public int getCantidad() { return cantidad; }
    }

    public static final class ResumenRegistro {
        private final int cantidadTotal;
        private final int movimientos;
        private final LocalDateTime fechaHoraRegistro;
        private final List<DescuentoLote> lotesDescontados;

        private ResumenRegistro(int cantidadTotal, int movimientos,
                                LocalDateTime fechaHoraRegistro, List<DescuentoLote> lotesDescontados) {
            this.cantidadTotal = cantidadTotal;
            this.movimientos = movimientos;
            this.fechaHoraRegistro = fechaHoraRegistro;
            this.lotesDescontados = List.copyOf(lotesDescontados);
        }

        public int getCantidadTotal() { return cantidadTotal; }
        public int getMovimientos() { return movimientos; }
        public LocalDateTime getFechaHoraRegistro() { return fechaHoraRegistro; }
        public List<DescuentoLote> getLotesDescontados() { return lotesDescontados; }
    }
}
