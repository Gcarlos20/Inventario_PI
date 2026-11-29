package com.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.model.Merma;
import com.model.Usuario;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class MermaServiceTest {
    private final MermaService servicio = new MermaService();

    @Test
    void requiereUsuarioActivoConIdValido() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMermas(List.of(mermaValida()), null));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMermas(List.of(mermaValida()), new Usuario()));
    }

    @Test
    void rechazaListaVaciaOCantidadNoPositivaAntesDeConectar() {
        Usuario usuario = usuarioValido();
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMermas(Collections.emptyList(), usuario));

        Merma merma = mermaValida();
        merma.setCantidad(0);
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMermas(List.of(merma), usuario));
    }

    @Test
    void soloAceptaLosTiposDeMovimientoConfirmados() {
        Merma merma = mermaValida();
        merma.setIdTipoMovimiento(2);
        assertThrows(IllegalArgumentException.class,
                () -> servicio.registrarMermas(List.of(merma), usuarioValido()));
    }

    @Test
    void observacionIncluyeHoraLocalYLoteAfectado() {
        assertEquals("Producto dañado | Hora: 14:35 | Lote #9 | Cantidad: 2",
                MermaService.observacionMovimiento("Producto dañado", "14:35", 9, 2));
        assertEquals("Sin fecha | Hora: 14:35 | Sin lote asignado (stock general) | Cantidad: 1",
                MermaService.observacionMovimiento("Sin fecha", "14:35", 0, 1));
    }

    @Test
    void conservaElMotivoEspecificoSeleccionadoParaElMovimiento() {
        Merma mermaOperativa = new Merma(1, 1, 1, MermaService.ID_TIPO_MERMA_DANO,
                "", null, MermaService.MOTIVO_MERMA_OPERATIVA);
        Merma danoFisico = new Merma(1, 1, 1, MermaService.ID_TIPO_MERMA_DANO,
                "", null, MermaService.MOTIVO_DANO_FISICO);

        assertEquals("Merma operativa / descongelación", MermaService.motivoPara(mermaOperativa));
        assertEquals("Baja por daño físico o accidente", MermaService.motivoPara(danoFisico));
    }

    private Merma mermaValida() {
        return new Merma(1, 1, 1, MermaService.ID_TIPO_VENCIMIENTO, "");
    }

    private Usuario usuarioValido() {
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(7);
        return usuario;
    }
}
