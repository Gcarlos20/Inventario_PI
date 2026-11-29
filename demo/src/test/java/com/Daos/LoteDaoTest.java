package com.Daos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoteDaoTest {
    @Test
    void descuentaFEFOEnOrdenDeVencimientoYBloqueaLosLotes() throws Exception {
        List<String> sqlEjecutado = new ArrayList<>();
        int[][] lotes = {{104, 5}, {105, 3}};
        int[] filaActual = {-1};

        ResultSet resultados = proxy(ResultSet.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("next")) return ++filaActual[0] < lotes.length;
            if (metodo.getName().equals("getInt")) {
                int columna = "Id_Lote".equals(argumentos[0]) ? 0 : 1;
                return lotes[filaActual[0]][columna];
            }
            return valorPrimitivo(metodo.getReturnType());
        });
        Connection conexion = proxy(Connection.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("prepareStatement")) {
                String sql = (String) argumentos[0];
                sqlEjecutado.add(sql);
                return proxy(PreparedStatement.class, (statement, operacion, parametros) -> {
                    if (operacion.getName().equals("executeQuery")) return resultados;
                    if (operacion.getName().equals("executeUpdate")) return 1;
                    return valorPrimitivo(operacion.getReturnType());
                });
            }
            return valorPrimitivo(metodo.getReturnType());
        });

        List<LoteDao.ConsumoLote> consumos = new LoteDao().descontarFEFO(conexion, 7, 7, "Vencido");

        assertEquals(2, consumos.size());
        assertEquals(104, consumos.get(0).getIdLote());
        assertEquals(5, consumos.get(0).getCantidad());
        assertEquals(105, consumos.get(1).getIdLote());
        assertEquals(2, consumos.get(1).getCantidad());
        assertTrue(sqlEjecutado.stream().anyMatch(sql -> sql.contains(
                "ORDER BY \"Fecha_Vencimiento\" ASC NULLS LAST, "
                        + "\"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC FOR UPDATE")));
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
