package com.Daos;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.model.Compra;
import com.model.DetalleCompra;
import com.model.DetalleConteo;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class MovimientoFechaDaoTest {
    @Test
    void compraUsaLaFechaElegidaParaElMovimiento() throws Exception {
        AtomicReference<Timestamp> fecha = new AtomicReference<>();
        AtomicReference<String> observacion = new AtomicReference<>();
        Compra compra = new Compra();
        compra.setFechaCompras(LocalDate.of(2026, 11, 28));
        compra.setIdUsuario(4);
        DetalleCompra detalle = new DetalleCompra();
        detalle.setCantidad(2);
        detalle.setIdProducto(7);
        detalle.setObservacion("Compra de prueba");

        new CompraDao().insertarMovimiento(conexionCapturando(fecha, observacion), compra, detalle,
                1, 3, 5, 10);

        assertEquals(LocalDateTime.of(2026, 11, 28, 0, 0), fecha.get().toLocalDateTime());
        org.junit.jupiter.api.Assertions.assertTrue(observacion.get().startsWith("Compra de prueba | Hora: "));
    }

    @Test
    void conteoUsaLaFechaElegidaParaElMovimiento() throws Exception {
        AtomicReference<Timestamp> fecha = new AtomicReference<>();
        AtomicReference<String> observacion = new AtomicReference<>();
        DetalleConteo detalle = new DetalleConteo();
        detalle.setDiferencia(BigDecimal.ONE);
        detalle.setIdProducto(7);
        detalle.setObservacion("Conteo de prueba");

        new ConteoFisicoDao().insertarMovimientoAjuste(
                conexionCapturando(fecha, observacion), detalle, BigDecimal.TEN, BigDecimal.valueOf(11),
                12, 4, 1, LocalDate.of(2026, 11, 27));

        assertEquals(LocalDateTime.of(2026, 11, 27, 0, 0), fecha.get().toLocalDateTime());
        org.junit.jupiter.api.Assertions.assertTrue(observacion.get().startsWith("Conteo de prueba | Hora: "));
    }

    private Connection conexionCapturando(AtomicReference<Timestamp> fecha,
                                          AtomicReference<String> observacion) {
        PreparedStatement consulta = proxy(PreparedStatement.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("setTimestamp") && ((Integer) argumentos[0]) == 6) {
                fecha.set((Timestamp) argumentos[1]);
            }
            if (metodo.getName().equals("setString") && ((Integer) argumentos[0]) == 7) {
                observacion.set((String) argumentos[1]);
            }
            if (metodo.getName().equals("executeUpdate")) return 1;
            return valorPrimitivo(metodo.getReturnType());
        });
        return proxy(Connection.class, (objeto, metodo, argumentos) ->
                metodo.getName().equals("prepareStatement")
                        ? consulta : valorPrimitivo(metodo.getReturnType()));
    }

    private static <T> T proxy(Class<T> tipo, java.lang.reflect.InvocationHandler handler) {
        return tipo.cast(Proxy.newProxyInstance(tipo.getClassLoader(), new Class<?>[]{tipo}, handler));
    }

    private static Object valorPrimitivo(Class<?> tipo) {
        if (tipo == boolean.class) return false;
        if (tipo == int.class) return 0;
        if (tipo == long.class) return 0L;
        return null;
    }
}
