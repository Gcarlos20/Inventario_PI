package com.views;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/** Crea un PDF apaisado y decorado con los resultados visibles del historial. */
final class HistorialPdfExporter {
    private static final Color AZUL = new Color(15, 23, 42);
    private static final Color AZUL_CLARO = new Color(30, 64, 112);
    private static final Color TURQUESA = new Color(34, 197, 190);
    private static final Color TEXTO = new Color(31, 41, 55);
    private static final Color SUAVE = new Color(100, 116, 139);
    private static final Color FILA_PAR = new Color(241, 245, 249);
    private static final Color BLANCO = Color.WHITE;
    private static final float MARGEN = 34f;
    private static final float ALTO_FILA = 24f;
    private static final float TAMANO_TEXTO = 7.2f;
    private static final float[] PESOS_COLUMNAS = {
        1.2f, 0.9f, 0.8f, 1.7f, 0.65f, 0.9f, 0.9f, 1.8f, 1.2f, 0.75f, 1.0f, 1.05f, 1.05f
    };

    private HistorialPdfExporter() { }

    static void exportar(Path destino, String[] columnas, Object[][] filas, String periodo)
            throws IOException {
        try (PDDocument documento = new PDDocument()) {
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font negrita = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDRectangle paginaHorizontal = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
            float[] anchos = calcularAnchos(columnas.length, paginaHorizontal.getWidth());
            int indiceFila = 0;
            do {
                PDPage pagina = new PDPage(paginaHorizontal);
                documento.addPage(pagina);
                try (PDPageContentStream contenido = new PDPageContentStream(documento, pagina)) {
                    dibujarCabecera(contenido, paginaHorizontal, periodo, filas.length, regular, negrita);
                    float cursorSuperior = 111f;
                    dibujarFila(contenido, paginaHorizontal, columnas, anchos, cursorSuperior,
                            ALTO_FILA, AZUL_CLARO, BLANCO, negrita, true);
                    cursorSuperior += ALTO_FILA;
                    while (indiceFila < filas.length
                            && cursorSuperior + ALTO_FILA < paginaHorizontal.getHeight() - 34f) {
                        Color fondo = indiceFila % 2 == 0 ? FILA_PAR : BLANCO;
                        dibujarFila(contenido, paginaHorizontal, filas[indiceFila], anchos, cursorSuperior,
                                ALTO_FILA, fondo, TEXTO, regular, false);
                        cursorSuperior += ALTO_FILA;
                        indiceFila++;
                    }
                    dibujarPie(contenido, paginaHorizontal, documento.getNumberOfPages(), regular);
                }
            } while (indiceFila < filas.length);
            documento.save(destino.toFile());
        }
    }

    private static void dibujarCabecera(PDPageContentStream contenido, PDRectangle pagina,
                                        String periodo, int cantidad, PDFont regular, PDFont negrita)
            throws IOException {
        float ancho = pagina.getWidth();
        float alto = pagina.getHeight();
        contenido.setNonStrokingColor(AZUL);
        contenido.addRect(0, alto - 88f, ancho, 88f);
        contenido.fill();
        contenido.setNonStrokingColor(TURQUESA);
        contenido.addRect(MARGEN, alto - 72f, 5f, 44f);
        contenido.fill();
        texto(contenido, negrita, 19f, MARGEN + 17f, alto - 49f, "Historial de movimientos");
        texto(contenido, regular, 9f, MARGEN + 17f, alto - 67f, "Reporte de inventario  |  " + periodo);

        String fechaGeneracion = "Generado: " + LocalDateTime.now().format(
                DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        float anchoFecha = negrita.getStringWidth(fechaGeneracion) / 1000f * 8.5f;
        texto(contenido, negrita, 8.5f, ancho - MARGEN - anchoFecha, alto - 45f, fechaGeneracion);
        texto(contenido, regular, 8.5f, ancho - MARGEN - 120f, alto - 64f,
                "Registros: " + cantidad);
    }

    private static void dibujarFila(PDPageContentStream contenido, PDRectangle pagina, Object[] valores,
                                    float[] anchos, float cursorSuperior, float alto,
                                    Color fondo, Color colorTexto, PDFont fuente, boolean encabezado)
            throws IOException {
        float x = MARGEN;
        float y = pagina.getHeight() - cursorSuperior - alto;
        for (int columna = 0; columna < anchos.length; columna++) {
            contenido.setNonStrokingColor(fondo);
            contenido.addRect(x, y, anchos[columna], alto);
            contenido.fill();
            contenido.setStrokingColor(new Color(203, 213, 225));
            contenido.setLineWidth(0.35f);
            contenido.addRect(x, y, anchos[columna], alto);
            contenido.stroke();

            String valor = columna < valores.length && valores[columna] != null
                    ? String.valueOf(valores[columna]) : "";
            valor = ajustarTexto(valor, fuente, TAMANO_TEXTO, anchos[columna] - 10f);
            contenido.setNonStrokingColor(colorTexto);
            float baseline = y + (alto - TAMANO_TEXTO) / 2f + 1.5f;
            texto(contenido, fuente, encabezado ? 7.5f : TAMANO_TEXTO, x + 5f, baseline, valor);
            x += anchos[columna];
        }
    }

    private static void dibujarPie(PDPageContentStream contenido, PDRectangle pagina,
                                   int numeroPagina, PDFont fuente) throws IOException {
        float y = 20f;
        contenido.setStrokingColor(new Color(226, 232, 240));
        contenido.setLineWidth(0.6f);
        contenido.moveTo(MARGEN, y + 10f);
        contenido.lineTo(pagina.getWidth() - MARGEN, y + 10f);
        contenido.stroke();
        texto(contenido, fuente, 7.5f, MARGEN, y, "Inventario  |  Historial de movimientos");
        String paginaTexto = "Página " + numeroPagina;
        float anchoTexto = fuente.getStringWidth(paginaTexto) / 1000f * 7.5f;
        texto(contenido, fuente, 7.5f, pagina.getWidth() - MARGEN - anchoTexto, y, paginaTexto);
    }

    private static float[] calcularAnchos(int cantidadColumnas, float anchoPagina) {
        float anchoDisponible = anchoPagina - MARGEN * 2f;
        float sumaPesos = 0f;
        for (int columna = 0; columna < cantidadColumnas; columna++) {
            sumaPesos += columna < PESOS_COLUMNAS.length ? PESOS_COLUMNAS[columna] : 1f;
        }
        float[] anchos = new float[cantidadColumnas];
        for (int columna = 0; columna < cantidadColumnas; columna++) {
            float peso = columna < PESOS_COLUMNAS.length ? PESOS_COLUMNAS[columna] : 1f;
            anchos[columna] = anchoDisponible * peso / sumaPesos;
        }
        return anchos;
    }

    private static String ajustarTexto(String valor, PDFont fuente, float tamano, float anchoMaximo)
            throws IOException {
        String unaLinea = valor.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim();
        unaLinea = reemplazarNoSoportados(unaLinea, fuente);
        if (fuente.getStringWidth(unaLinea) / 1000f * tamano <= anchoMaximo) return unaLinea;
        String sufijo = "...";
        int longitud = unaLinea.length();
        while (longitud > 0 && fuente.getStringWidth(unaLinea.substring(0, longitud) + sufijo)
                / 1000f * tamano > anchoMaximo) {
            longitud--;
        }
        return unaLinea.substring(0, longitud) + sufijo;
    }

    private static String reemplazarNoSoportados(String valor, PDFont fuente) {
        StringBuilder compatible = new StringBuilder(valor.length());
        for (int i = 0; i < valor.length(); i++) {
            char caracter = valor.charAt(i);
            try {
                fuente.encode(String.valueOf(caracter));
                compatible.append(caracter);
            } catch (IllegalArgumentException | IOException error) {
                compatible.append('?');
            }
        }
        return compatible.toString();
    }

    private static void texto(PDPageContentStream contenido, PDFont fuente, float tamano,
                              float x, float y, String valor) throws IOException {
        contenido.beginText();
        contenido.setFont(fuente, tamano);
        contenido.newLineAtOffset(x, y);
        contenido.showText(valor);
        contenido.endText();
    }
}
