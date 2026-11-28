package com.Daos;

import com.Connection.ConexionDatabase;
import com.model.MovimientoDia;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Consultas agregadas de movimientos de inventario. */
public class MovimientoDAO {
    private final ConnectionProvider connectionProvider;

    public MovimientoDAO() {
        this(ConexionDatabase::conectar);
    }

    MovimientoDAO(ConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    public List<MovimientoDia> listarUltimos7Dias() throws SQLException {
        return listarUltimosDias(7);
    }

    public List<MovimientoDia> listarUltimosDias(int dias) throws SQLException {
        if (dias != 7 && dias != 15 && dias != 30) {
            throw new IllegalArgumentException("El rango debe ser de 7, 15 o 30 días.");
        }
        String sql = "WITH dias AS ( "
                + "SELECT generate_series(CURRENT_DATE - (? - 1), CURRENT_DATE, '1 day')::date AS fecha "
                + ") "
                + "SELECT d.fecha, "
                + "COALESCE(SUM(CASE "
                + "WHEN LOWER(COALESCE(m.\"Tipo_Movimiento\", '')) LIKE '%entrada%' "
                + "OR m.\"Id_Tipo_Movimiento\" = 1 THEN m.\"Cantidad\" ELSE 0 END), 0) AS entradas, "
                + "COALESCE(SUM(CASE "
                + "WHEN LOWER(COALESCE(m.\"Tipo_Movimiento\", '')) LIKE '%salida%' "
                + "OR m.\"Id_Tipo_Movimiento\" = 2 OR m.\"Id_Tipo_Movimiento\" IN (5, 6) "
                + "THEN m.\"Cantidad\" ELSE 0 END), 0) AS salidas "
                + "FROM dias d "
                + "LEFT JOIN public.\"MOVIMIENTOS\" m "
                + "ON CAST(m.\"Fecha_Movimiento\" AS date) = d.fecha "
                + "GROUP BY d.fecha ORDER BY d.fecha";

        List<MovimientoDia> movimientos = new ArrayList<>();
        try (Connection conexion = connectionProvider.conectar();
             PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setInt(1, dias);
            try (ResultSet resultados = consulta.executeQuery()) {
                while (resultados.next()) {
                    Date fecha = resultados.getDate("fecha");
                    movimientos.add(new MovimientoDia(
                            fecha != null ? fecha.toLocalDate() : LocalDate.now(),
                            resultados.getInt("entradas"),
                            resultados.getInt("salidas")));
                }
            }
        }
        return movimientos;
    }
}
