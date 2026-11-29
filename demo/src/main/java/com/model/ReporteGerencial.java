package com.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Resultados tipados de las consultas de reportes gerenciales. */
public final class ReporteGerencial {
    private ReporteGerencial() { }

    public static final class LotePorVencer {
        private final int idLote;
        private final String codigoProducto;
        private final String nombreProducto;
        private final LocalDate fechaVencimiento;
        private final int cantidadActual;
        private final Integer diasRestantes;

        public LotePorVencer(int idLote, String codigoProducto, String nombreProducto,
                             LocalDate fechaVencimiento, int cantidadActual, Integer diasRestantes) {
            this.idLote = idLote;
            this.codigoProducto = codigoProducto;
            this.nombreProducto = nombreProducto;
            this.fechaVencimiento = fechaVencimiento;
            this.cantidadActual = cantidadActual;
            this.diasRestantes = diasRestantes;
        }

        public int getIdLote() { return idLote; }
        public String getCodigoProducto() { return codigoProducto; }
        public String getNombreProducto() { return nombreProducto; }
        public LocalDate getFechaVencimiento() { return fechaVencimiento; }
        public int getCantidadActual() { return cantidadActual; }
        public Integer getDiasRestantes() { return diasRestantes; }
    }

    public static final class MermaPorProducto {
        private final int idProducto;
        private final String codigoProducto;
        private final String nombreProducto;
        private final String motivo;
        private final long unidadesPerdidas;

        public MermaPorProducto(int idProducto, String codigoProducto, String nombreProducto,
                                String motivo, long unidadesPerdidas) {
            this.idProducto = idProducto;
            this.codigoProducto = codigoProducto;
            this.nombreProducto = nombreProducto;
            this.motivo = motivo;
            this.unidadesPerdidas = unidadesPerdidas;
        }

        public int getIdProducto() { return idProducto; }
        public String getCodigoProducto() { return codigoProducto; }
        public String getNombreProducto() { return nombreProducto; }
        public String getMotivo() { return motivo; }
        public long getUnidadesPerdidas() { return unidadesPerdidas; }
    }

    public static final class ConsumoCocina {
        private final int idProducto;
        private final String codigoProducto;
        private final String nombreProducto;
        private final long unidadesConsumidas;

        public ConsumoCocina(int idProducto, String codigoProducto, String nombreProducto,
                             long unidadesConsumidas) {
            this.idProducto = idProducto;
            this.codigoProducto = codigoProducto;
            this.nombreProducto = nombreProducto;
            this.unidadesConsumidas = unidadesConsumidas;
        }

        public int getIdProducto() { return idProducto; }
        public String getCodigoProducto() { return codigoProducto; }
        public String getNombreProducto() { return nombreProducto; }
        public long getUnidadesConsumidas() { return unidadesConsumidas; }
    }

    public static final class ComprasPorProveedor {
        private final int idProveedor;
        private final String nombreProveedor;
        private final long cantidadCompras;
        private final BigDecimal montoTotal;

        public ComprasPorProveedor(int idProveedor, String nombreProveedor,
                                   long cantidadCompras, BigDecimal montoTotal) {
            this.idProveedor = idProveedor;
            this.nombreProveedor = nombreProveedor;
            this.cantidadCompras = cantidadCompras;
            this.montoTotal = montoTotal;
        }

        public int getIdProveedor() { return idProveedor; }
        public String getNombreProveedor() { return nombreProveedor; }
        public long getCantidadCompras() { return cantidadCompras; }
        public BigDecimal getMontoTotal() { return montoTotal; }
    }
}
