package com.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.Daos.LoteDao;
import com.model.Producto;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SolicitudCocinaServiceTest {
    @Test
    void calculaStockDeCocinaConSoloLotesVigentes() {
        Producto producto = new Producto(7, "FOC-1", 1.0, 10, "Foca", "Poco stock", 12);
        Producto soloVencido = new Producto(8, "FOC-2", 1.0, 5, "Foca vencida", "Poco stock", 12);
        Map<Integer, LoteDao.DisponibilidadCocina> existencias = Map.of(
                7, new LoteDao.DisponibilidadCocina(4, 6),
                8, new LoteDao.DisponibilidadCocina(0, 5));

        List<Producto> disponibles = SolicitudCocinaService.aplicarStockAptoCocina(
                List.of(producto, soloVencido), existencias);

        assertEquals(List.of(producto), disponibles);
        assertEquals(4, producto.getStockInventario());
    }

    @Test
    void alertaBloqueoVencidoIdentificaElProductoYLaAccion() {
        String mensaje = SolicitudCocinaService.mensajeBloqueoLoteVencido("Foca");

        assertTrue(mensaje.contains(
                "Bloqueo por lote vencido (RF15): El producto [Foca] tiene lotes vencidos "
                        + "y no puede despacharse a cocina."));
        assertTrue(mensaje.contains("Registre la baja en el módulo 'Mermas y bajas'."));
    }

    @Test
    void observacionDeSalidaIncluyeLoteCantidadYHoraColombiana() {
        ZonedDateTime registro = ZonedDateTime.of(
                2026, 11, 29, 15, 5, 0, 0, ZoneId.of("America/Bogota"));

        String observacion = SolicitudCocinaService.observacionMovimiento(12, 104, 3, registro);

        assertTrue(observacion.contains("Solicitud de cocina #12"));
        assertTrue(observacion.contains("Lote #104"));
        assertTrue(observacion.contains("Cantidad: 3"));
        assertTrue(observacion.contains("Hora: 03:05"));
    }

    @Test
    void observacionIndicaCuandoElStockNoTieneLoteTrazable() {
        ZonedDateTime registro = ZonedDateTime.of(
                2026, 11, 29, 15, 5, 0, 0, ZoneId.of("America/Bogota"));

        String observacion = SolicitudCocinaService.observacionMovimiento(12, 0, 3, registro);

        assertTrue(observacion.contains("Sin lote asignado"));
    }
}
