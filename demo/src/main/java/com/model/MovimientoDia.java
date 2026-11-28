package com.model;

import java.time.LocalDate;
import java.util.Objects;

/** Totales diarios de entradas y salidas del inventario. */
public class MovimientoDia {
    private final LocalDate fecha;
    private final int entradas;
    private final int salidas;

    public MovimientoDia(LocalDate fecha, int entradas, int salidas) {
        this.fecha = Objects.requireNonNull(fecha, "La fecha es obligatoria.");
        this.entradas = entradas;
        this.salidas = salidas;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public int getEntradas() {
        return entradas;
    }

    public int getSalidas() {
        return salidas;
    }

    public LocalDate getFechaMovimiento() {
        return fecha;
    }

    public int getTotalEntradas() {
        return entradas;
    }

    public int getTotalSalidas() {
        return salidas;
    }
}
