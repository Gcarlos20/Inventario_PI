package com.service;

import com.Daos.ReporteGerencialDao;
import com.model.ReporteGerencial;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Expone las consultas de reportes gerenciales a las vistas. */
public class ReporteGerencialService {
    private final ReporteGerencialDao reporteDao;

    public ReporteGerencialService() {
        this(new ReporteGerencialDao());
    }

    ReporteGerencialService(ReporteGerencialDao reporteDao) {
        this.reporteDao = reporteDao;
    }

    public List<ReporteGerencial.LotePorVencer> reporteProximosAVencer(int diasLimite)
            throws SQLException {
        return reporteDao.reporteProximosAVencer(diasLimite);
    }

    public List<ReporteGerencial.LotePorVencer> reporteTodosLosLotesActivos()
            throws SQLException {
        return reporteDao.reporteTodosLosLotesActivos();
    }

    public List<ReporteGerencial.MermaPorProducto> reporteMermasPorProducto(
            LocalDate desde, LocalDate hasta) throws SQLException {
        return reporteDao.reporteMermasPorProducto(desde, hasta);
    }

    public List<ReporteGerencial.ConsumoCocina> reporteMayorConsumoCocina(
            LocalDate desde, LocalDate hasta) throws SQLException {
        return reporteDao.reporteMayorConsumoCocina(desde, hasta);
    }

    public List<ReporteGerencial.ComprasPorProveedor> reporteComprasPorProveedor(
            LocalDate desde, LocalDate hasta) throws SQLException {
        return reporteDao.reporteComprasPorProveedor(desde, hasta);
    }
}
