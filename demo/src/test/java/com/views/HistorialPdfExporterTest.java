package com.views;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

class HistorialPdfExporterTest {
    @Test
    void exportaColumnasSeparadasYFechaDeGeneracionEnHoraColombiana() throws Exception {
        Path archivo = Files.createTempFile("historial-movimientos-", ".pdf");
        try {
            String[] columnas = {
                "Fecha", "Hora", "Tipo_Movimiento", "Codigo", "Descripcion", "Cantidad",
                "Stock_Anterior", "Stock_Nuevo", "Motivo", "Usuario", "Lote",
                "Ingreso lote", "Vencimiento", "Disponible en lote"
            };
            Object[][] filas = {
                {"2026-11-28", "10:49 p. m.", "Salida", "ABC",
                    "Descripcion extensa para comprobar que el texto del producto se conserva completo",
                    1, 2, 1, "", "Usuario", "9", "2026-11-01", "2026-12-01", 1},
                {"2026-11-29", "09:15 a. m.", "Salida", "DEF", "",
                    1, 2, 1,
                    "Motivo detallado de la baja que debe permanecer completo en el reporte exportado",
                    "Usuario", "10", "2026-11-01", "2026-12-01", 1}
            };

            HistorialPdfExporter.exportar(archivo, columnas, filas, "2026-11-28");

            String texto;
            try (PDDocument documento = Loader.loadPDF(archivo.toFile())) {
                texto = new PDFTextStripper().getText(documento)
                        .replace('\u00a0', ' ').replace('\u202f', ' ');
            }
            assertTrue(texto.contains("Fecha"), texto);
            assertTrue(texto.contains("Hora"), texto);
            assertTrue(texto.contains("Tipo"), texto);
            assertTrue(texto.contains("Código"), texto);
            assertTrue(texto.contains("Descripción"), texto);
            assertTrue(texto.contains("Cant."), texto);
            assertTrue(texto.contains("Stock Ant."), texto);
            assertTrue(texto.contains("Stock Nvo."), texto);
            assertTrue(texto.contains("Ingreso"), texto);
            assertTrue(texto.contains("Vence"), texto);
            assertTrue(texto.contains("Disp."), texto);
            assertTrue(texto.contains("2026-11-28"), texto);
            assertTrue(texto.contains("10:49 p. m."), texto);
            String sinEspacios = texto.replaceAll("\\s+", "");
            assertTrue(sinEspacios.contains(
                    "Descripcionextensaparacomprobarqueeltextodelproductoseconservacompleto"),
                    texto);
            assertTrue(sinEspacios.contains(
                    "Motivodetalladodelabajaquedebepermanecercompletoenelreporteexportado"),
                    texto);
            assertTrue(!texto.contains("..."), texto);
            assertTrue(Pattern.compile(
                    "Generado: \\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2} [ap]\\. m\\.")
                    .matcher(texto).find(), texto);
        } finally {
            Files.deleteIfExists(archivo);
        }
    }

    @Test
    void exportaUnTituloYPeriodoDeReporteSinCambiarLaPlantilla() throws Exception {
        Path archivo = Files.createTempFile("reporte-gerencial-", ".pdf");
        try {
            HistorialPdfExporter.exportar(archivo, new String[]{"Producto", "Unidades"},
                    new Object[][]{{"Arroz", 12}}, "Reporte gerencial",
                    "Consumo de cocina  |  Del 01/11/2026 al 29/11/2026");

            String texto;
            try (PDDocument documento = Loader.loadPDF(archivo.toFile())) {
                texto = new PDFTextStripper().getText(documento);
            }
            assertTrue(texto.contains("Reporte gerencial"), texto);
            assertTrue(texto.contains("Consumo de cocina"), texto);
            assertTrue(texto.contains("Arroz"), texto);
        } finally {
            Files.deleteIfExists(archivo);
        }
    }
}
