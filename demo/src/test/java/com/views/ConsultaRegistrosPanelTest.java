package com.views;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class ConsultaRegistrosPanelTest {
    private static final DateTimeFormatter HORA_ES_CO =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.forLanguageTag("es-CO"));

    @Test
    void formatoTimestampConservaHoraYMinuto() {
        assertArrayEquals(new String[]{"2026-11-28",
                        LocalDateTime.of(2026, 11, 28, 14, 35).format(HORA_ES_CO)},
                ConsultaRegistrosPanel.separarFechaHoraMovimiento(
                        Timestamp.valueOf(LocalDateTime.of(2026, 11, 28, 14, 35, 42)), null));
    }

    @Test
    void formatoTimestampConZonaConvierteAHoraDeBogota() {
        assertArrayEquals(new String[]{"2026-11-28",
                        LocalDateTime.of(2026, 11, 28, 9, 35).format(HORA_ES_CO)},
                ConsultaRegistrosPanel.separarFechaHoraMovimiento(
                        OffsetDateTime.parse("2026-11-28T14:35:00Z"), null));
    }

    @Test
    void fechaSqlSeMuestraSinExigirUnaHora() {
        assertArrayEquals(new String[]{"2026-11-28", "—"},
                ConsultaRegistrosPanel.separarFechaHoraMovimiento(
                        Date.valueOf(LocalDate.of(2026, 11, 28)), null));
    }

    @Test
    void fechaSqlAgregaYLocalizaLaHoraGuardadaEnObservacion() {
        assertArrayEquals(new String[]{"2026-11-28",
                        LocalDateTime.of(2026, 11, 28, 22, 28).format(HORA_ES_CO)},
                ConsultaRegistrosPanel.separarFechaHoraMovimiento(
                        Date.valueOf(LocalDate.of(2026, 11, 28)),
                        "Ajuste de inventario | Hora: 22:28 | Lote #9"));
    }

    @Test
    void timestampDeMedianocheUsaLaHoraLocalDeObservacion() {
        assertArrayEquals(new String[]{"2026-11-28",
                        LocalDateTime.of(2026, 11, 28, 22, 28).format(HORA_ES_CO)},
                ConsultaRegistrosPanel.separarFechaHoraMovimiento(
                        Timestamp.valueOf(LocalDateTime.of(2026, 11, 28, 0, 0)),
                        "Hora: 10:28 p. m. | Lote #9"));
    }

    @Test
    void timestampAntiguoSinHoraMuestraGuion() {
        assertArrayEquals(new String[]{"2026-11-28", "—"},
                ConsultaRegistrosPanel.separarFechaHoraMovimiento(
                        Timestamp.valueOf(LocalDateTime.of(2026, 11, 28, 0, 0)), null));
    }
}
