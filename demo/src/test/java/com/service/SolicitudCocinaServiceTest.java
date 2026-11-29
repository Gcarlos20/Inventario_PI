package com.service;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class SolicitudCocinaServiceTest {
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
