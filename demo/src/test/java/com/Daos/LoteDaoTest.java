package com.Daos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoteDaoTest {
    @Test
    void listaParaMermaTodosLosLotesConSaldoEnOrdenFEFO() throws Exception {
        List<String> sqlEjecutado = new ArrayList<>();
        ResultSet resultados = proxy(ResultSet.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("next")) return false;
            return valorPrimitivo(metodo.getReturnType());
        });
        Connection conexion = proxy(Connection.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("prepareStatement")) {
                sqlEjecutado.add((String) argumentos[0]);
                return proxy(PreparedStatement.class, (statement, operacion, parametros) -> {
                    if (operacion.getName().equals("executeQuery")) return resultados;
                    return valorPrimitivo(operacion.getReturnType());
                });
            }
            return valorPrimitivo(metodo.getReturnType());
        });

        new LoteDao(() -> conexion).listarLotesConStockParaMerma(7L);

        String sql = sqlEjecutado.get(0);
        assertTrue(sql.contains("WHERE \"Id_producto\" = ? AND \"Cantidad_Actual\" > 0"));
        assertTrue(sql.contains("ORDER BY \"Fecha_Vencimiento\" ASC NULLS LAST, "
                + "\"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC"));
        assertFalse(sql.contains("WHERE \"Id_producto\" = ? AND \"Estado\""));
    }

    @Test
    void descuentoAutomaticoDeMermaIncluyeCualquierEstadoConSaldo() throws Exception {
        List<String> sqlEjecutado = new ArrayList<>();
        int[] filaActual = {-1};
        ResultSet resultados = proxy(ResultSet.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("next")) return ++filaActual[0] == 0;
            if (metodo.getName().equals("getInt")) {
                return "Id_Lote".equals(argumentos[0]) ? 104 : 5;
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

        List<LoteDao.ConsumoLote> consumos = new LoteDao().descontarFEFOParaMerma(
                conexion, 7, 3, "Vencido");

        assertEquals(1, consumos.size());
        assertEquals(104, consumos.get(0).getIdLote());
        assertEquals(3, consumos.get(0).getCantidad());
        assertTrue(sqlEjecutado.get(0).contains("WHERE \"Id_producto\" = ? AND \"Cantidad_Actual\" > 0"));
        assertTrue(sqlEjecutado.get(0).contains("ORDER BY \"Fecha_Vencimiento\" ASC NULLS LAST, "
                + "\"Fechas_Ingreso\" ASC, \"Id_Lote\" ASC FOR UPDATE"));
        assertFalse(sqlEjecutado.get(0).contains("\"Estado\""));
        assertFalse(sqlEjecutado.get(1).contains("AND \"Estado\""));
    }

    @Test
    void noPermiteCompletarElDescuentoConStockSinLoteVigente() {
        List<String> sqlEjecutado = new ArrayList<>();
        ResultSet resultados = proxy(ResultSet.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("next")) return false;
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

        assertThrows(SQLException.class, () -> new LoteDao().descontarFEFOVigente(
                conexion, 7, 1, LocalDate.of(2026, 11, 29)));
        assertTrue(sqlEjecutado.stream().anyMatch(sql ->
                sql.contains("\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= ?")
                        && sql.contains("FOR UPDATE")));
        assertFalse(sqlEjecutado.stream().anyMatch(sql -> sql.startsWith("UPDATE")));
        assertFalse(sqlEjecutado.stream().anyMatch(sql -> sql.contains("\"Fecha_Vencimiento\" <")));
    }

    @Test
    void descuentoFEFOVigenteSoloActualizaConCondicionDeFechaVigente() throws Exception {
        List<String> sqlEjecutado = new ArrayList<>();
        int[] filaActual = {-1};
        ResultSet resultados = proxy(ResultSet.class, (objeto, metodo, argumentos) -> {
            if (metodo.getName().equals("next")) return ++filaActual[0] == 0;
            if (metodo.getName().equals("getInt")) {
                return "Id_Lote".equals(argumentos[0]) ? 104 : 5;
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

        List<LoteDao.ConsumoLote> consumos = new LoteDao().descontarFEFOVigente(
                conexion, 7, 3, LocalDate.of(2026, 11, 29));

        assertEquals(1, consumos.size());
        assertEquals(104, consumos.get(0).getIdLote());
        assertEquals(3, consumos.get(0).getCantidad());
        assertTrue(sqlEjecutado.stream().anyMatch(sql -> sql.startsWith("UPDATE")
                && sql.contains("\"Fecha_Vencimiento\" IS NULL OR \"Fecha_Vencimiento\" >= ?")));
        assertFalse(sqlEjecutado.stream().anyMatch(sql -> sql.contains("\"Fecha_Vencimiento\" <")));
    }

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
