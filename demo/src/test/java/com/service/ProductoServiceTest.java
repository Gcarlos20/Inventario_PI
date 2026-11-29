package com.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.model.Producto;
import org.junit.jupiter.api.Test;

class ProductoServiceTest {
    private final ProductoService servicio = new ProductoService();

    @Test
    void productoNuevoUsaImperecederoPorDefecto() {
        Producto producto = servicio.desdeFormulario(0, "A-1", "2.5", "0", "Arroz",
                "Disponible", "1");

        assertEquals(Producto.IMPERECEDERO, producto.getTipoPermanencia());
    }

    @Test
    void conservaLaClasificacionPerecederaDelFormulario() {
        Producto producto = servicio.desdeFormulario(0, "L-1", "4.0", "0", "Leche",
                "Disponible", "2", Producto.PERECEDERO);

        assertEquals(Producto.PERECEDERO, producto.getTipoPermanencia());
    }

    @Test
    void rechazaClasificacionDesconocida() {
        assertThrows(IllegalArgumentException.class, () -> servicio.desdeFormulario(
                0, "A-1", "2.5", "0", "Arroz", "Disponible", "1", "No aplica"));
    }

    @Test
    void noPermiteCrearProductoConStockSinLoteDeEntrada() {
        Producto producto = new Producto(0, "A-1", 2.5, 4, "Arroz", "Disponible", 1);

        assertThrows(IllegalArgumentException.class, () -> servicio.crear(producto));
    }
}
