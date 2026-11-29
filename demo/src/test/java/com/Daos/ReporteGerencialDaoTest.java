package com.Daos;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ReporteGerencialDaoTest {
    @Test
    void reporteDeVencimientosIncluyeCualquierEstadoMientrasHayaUnidades() throws Exception {
        AtomicReference<String> sqlEjecutado = new AtomicReference<>();
        ResultSet resultados = proxy(ResultSet.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("next")) return false;
            return valorPrimitivo(metodo.getReturnType());
        });
        Connection conexion = proxy(Connection.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("prepareStatement")) {
                sqlEjecutado.set((String) argumentos[0]);
                return proxy(PreparedStatement.class, (statement, operacion, parametros) -> {
                    if (operacion.getName().equals("executeQuery")) return resultados;
                    return valorPrimitivo(operacion.getReturnType());
                });
            }
            return valorPrimitivo(metodo.getReturnType());
        });
        ReporteGerencialDao dao = new ReporteGerencialDao(() -> conexion);

        dao.reporteProximosAVencer(30);

        assertTrue(sqlEjecutado.get().contains("WHERE l.\"Cantidad_Actual\" > 0"));
        assertFalse(sqlEjecutado.get().contains("\"Estado\""));
        assertFalse(sqlEjecutado.get().contains("Fecha_Vencimiento\" >"));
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
