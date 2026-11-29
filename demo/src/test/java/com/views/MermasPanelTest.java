package com.views;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.model.Usuario;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;
import org.junit.jupiter.api.Test;

class MermasPanelTest {
    @Test
    void creaLosTresBloquesSinConectarConLaBaseDeDatos() {
        Usuario usuario = usuarioActivo();

        MermasPanel panel = new MermasPanel(usuario);

        assertEquals(3, panel.getComponentCount());
    }

    @Test
    void requiereUnUsuarioActivoConIdValido() {
        assertThrows(IllegalArgumentException.class, () -> new MermasPanel(null));
        assertThrows(IllegalArgumentException.class, () -> new MermasPanel(new Usuario()));
    }

    @Test
    void separaLasTresOpcionesDeBajaEnElSelector() {
        MermasPanel panel = new MermasPanel(usuarioActivo());
        JComboBox<?> tipoBaja = encontrar(panel, JComboBox.class).stream()
                .filter(combo -> combo.getItemCount() == 3
                        && "Vencimiento o caducidad".equals(combo.getItemAt(0).toString()))
                .findFirst().orElseThrow();

        assertEquals("Vencimiento o caducidad", tipoBaja.getItemAt(0).toString());
        assertEquals("Merma operativa / descongelación", tipoBaja.getItemAt(1).toString());
        assertEquals("Daño físico o accidente", tipoBaja.getItemAt(2).toString());
    }

    private static <T> List<T> encontrar(Container contenedor, Class<T> tipo) {
        List<T> encontrados = new ArrayList<>();
        for (Component componente : contenedor.getComponents()) {
            if (tipo.isInstance(componente)) encontrados.add(tipo.cast(componente));
            if (componente instanceof Container) {
                encontrados.addAll(encontrar((Container) componente, tipo));
            }
        }
        return encontrados;
    }

    private Usuario usuarioActivo() {
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(7);
        usuario.setNombre("Carlos");
        usuario.setApellido("Gomez");
        return usuario;
    }
}
