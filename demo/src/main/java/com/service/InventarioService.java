package com.service;

import com.Daos.MovimientoDAO;
import com.Daos.ProductoDAO;
import com.model.Producto;
import com.model.MovimientoDia;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/** Consultas y cálculos comunes para el estado y el resumen del inventario. */
public class InventarioService {
    private final ProductoService productoService;
    private final ProductoDAO productoDao;
    private final MovimientoDAO movimientoDao;

    public InventarioService() {
        this(new ProductoService(), new ProductoDAO(), new MovimientoDAO());
    }

    InventarioService(ProductoService productoService) {
        this(productoService, new ProductoDAO(), new MovimientoDAO());
    }

    InventarioService(ProductoService productoService, ProductoDAO productoDao,
                      MovimientoDAO movimientoDao) {
        this.productoService = Objects.requireNonNull(productoService);
        this.productoDao = Objects.requireNonNull(productoDao);
        this.movimientoDao = Objects.requireNonNull(movimientoDao);
    }

    public List<Producto> listarProductos() throws SQLException {
        return productoService.listarTodos();
    }

    /** Devuelve los movimientos agrupados por cada uno de los últimos 7 días calendario. */
    public List<MovimientoDia> obtenerMovimientosUltimos7Dias() throws SQLException {
        return obtenerMovimientosUltimos7Dias(7);
    }

    /** Devuelve los movimientos agrupados por los últimos días calendario indicados. */
    public List<MovimientoDia> obtenerMovimientosUltimos7Dias(int dias) throws SQLException {
        return movimientoDao.listarUltimosDias(dias);
    }

    /** Nombre explícito del selector de rango usado por el panel principal. */
    public List<MovimientoDia> obtenerMovimientosUltimosDias(int dias) throws SQLException {
        return movimientoDao.listarUltimosDias(dias);
    }

    /** Devuelve los productos cuyo stock actual está en stock mínimo o agotado. */
    public List<Producto> obtenerProductosStockCritico() throws SQLException {
        return productoDao.listarStockCritico();
    }

    public String obtenerEstadoVisible(Producto producto) {
        int stock = producto.getStockInventario();
        if (stock <= 0) return "Agotado";
        if (stock <= producto.getStockMinimo()) return "Poco stock";
        return "Disponible";
    }

    public boolean esStockBajo(Producto producto) {
        int stock = producto.getStockInventario();
        return stock > 0 && stock <= producto.getStockMinimo();
    }

    /** Agrupa las cifras que muestra el resumen principal. */
    public Resumen crearResumen(List<Producto> productos) {
        int unidades = 0;
        int stockBajo = 0;
        int disponibles = 0;
        for (Producto producto : productos) {
            unidades += producto.getStockInventario();
            if (esStockBajo(producto)) stockBajo++;
            if ("Disponible".equalsIgnoreCase(obtenerEstadoVisible(producto))) disponibles++;
        }
        return new Resumen(productos.size(), unidades, stockBajo, disponibles);
    }

    /** Agrupa las cifras de existencias que muestra la pantalla de estado. */
    public ResumenEstado crearResumenEstado(List<Producto> productos) {
        int unidades = 0;
        int bajoStock = 0;
        int agotados = 0;
        for (Producto producto : productos) {
            unidades += producto.getStockInventario();
            if (esStockBajo(producto)) bajoStock++;
            if (producto.getStockInventario() <= 0) agotados++;
        }
        return new ResumenEstado(productos.size(), unidades, bajoStock, agotados);
    }

    public static final class Resumen {
        private final int productos;
        private final int unidades;
        private final int stockBajo;
        private final int disponibles;

        private Resumen(int productos, int unidades, int stockBajo, int disponibles) {
            this.productos = productos; this.unidades = unidades;
            this.stockBajo = stockBajo; this.disponibles = disponibles;
        }
        public int getProductos() { return productos; }
        public int getUnidades() { return unidades; }
        public int getStockBajo() { return stockBajo; }
        public int getActivos() { return disponibles; }
        public int getDisponibles() { return disponibles; }
    }

    public static final class ResumenEstado {
        private final int productos;
        private final int unidades;
        private final int bajoStock;
        private final int agotados;

        private ResumenEstado(int productos, int unidades, int bajoStock, int agotados) {
            this.productos = productos;
            this.unidades = unidades;
            this.bajoStock = bajoStock;
            this.agotados = agotados;
        }
        public int getProductos() { return productos; }
        public int getUnidades() { return unidades; }
        public int getBajoStock() { return bajoStock; }
        public int getAgotados() { return agotados; }
    }
}
