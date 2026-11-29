package com.views;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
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
    private static final float TAMANO_TEXTO = 7.2f;
    private static final float ESPACIADO_LINEA = 9f;
    private static final float ALTO_MINIMO_FILA = 22f;
    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final DateTimeFormatter FECHA_HORA_GENERACION =
            DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.forLanguageTag("es-CO"));
    private static final float[] PESOS_COLUMNAS = {
        1.25f, 1.5f, 0.85f, 0.8f, 2.0f, 0.55f, 1.05f,
        1.05f, 2.0f, 0.9f, 0.5f, 1.0f, 1.0f, 0.65f
    };

    private HistorialPdfExporter() { }

    static void exportar(Path destino, String[] columnas, Object[][] filas, String periodo)
            throws IOException {
        exportar(destino, columnas, filas, "Historial de movimientos",
                "Reporte de inventario  |  " + periodo);
    }

    static void exportar(Path destino, String[] columnas, Object[][] filas,
                         String titulo, String subtitulo) throws IOException {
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
                    dibujarCabecera(contenido, paginaHorizontal, titulo, subtitulo,
                            filas.length, regular, negrita);
                    float cursorSuperior = 111f;
                    Object[] encabezados = encabezados(columnas);
                    float altoEncabezado = calcularAltoFila(encabezados, anchos, negrita, 7.5f);
                    dibujarFila(contenido, paginaHorizontal, encabezados, anchos, cursorSuperior,
                            altoEncabezado, AZUL_CLARO, BLANCO, negrita, true);
                    cursorSuperior += altoEncabezado;
                    int filasEnPagina = 0;
                    while (indiceFila < filas.length) {
                        float altoFila = calcularAltoFila(filas[indiceFila], anchos,
                                regular, TAMANO_TEXTO);
                        if (cursorSuperior + altoFila >= paginaHorizontal.getHeight() - 34f
                                && filasEnPagina > 0) {
                            break;
                        }
                        Color fondo = indiceFila % 2 == 0 ? FILA_PAR : BLANCO;
                        dibujarFila(contenido, paginaHorizontal, filas[indiceFila], anchos, cursorSuperior,
                                altoFila, fondo, TEXTO, regular, false);
                        cursorSuperior += altoFila;
                        indiceFila++;
                        filasEnPagina++;
                    }
                    dibujarPie(contenido, paginaHorizontal, documento.getNumberOfPages(),
                            titulo, regular);
                }
            } while (indiceFila < filas.length);
            documento.save(destino.toFile());
        }
    }

    private static void dibujarCabecera(PDPageContentStream contenido, PDRectangle pagina,
                                        String titulo, String subtitulo, int cantidad,
                                        PDFont regular, PDFont negrita)
            throws IOException {
        float ancho = pagina.getWidth();
        float alto = pagina.getHeight();
        contenido.setNonStrokingColor(AZUL);
        contenido.addRect(0, alto - 88f, ancho, 88f);
        contenido.fill();
        contenido.setNonStrokingColor(TURQUESA);
        contenido.addRect(MARGEN, alto - 72f, 5f, 44f);
        contenido.fill();
        texto(contenido, negrita, 19f, MARGEN + 17f, alto - 49f, titulo);
        texto(contenido, regular, 9f, MARGEN + 17f, alto - 67f, subtitulo);

        String fechaGeneracion = ("Generado: " + FECHA_HORA_GENERACION.format(
                ZonedDateTime.now(ZONA_COLOMBIA))).replace('\u00a0', ' ').replace('\u202f', ' ');
        float anchoFecha = negrita.getStringWidth(fechaGeneracion) / 1000f * 8.5f;
        texto(contenido, negrita, 8.5f, ancho - MARGEN - anchoFecha, alto - 45f, fechaGeneracion);
        texto(contenido, regular, 8.5f, ancho - MARGEN - 120f, alto - 64f,
                "Registros: " + cantidad);
    }

    private static void dibujarFila(PDPageContentStream contenido, PDRectangle pagina, Object[] valores,
                                    float[] anchos, float cursorSuperior, float alto,
                                    Color fondo, Color colorTexto, PDFont fuente, boolean encabezado)
            throws IOException {
        float tamano = encabezado ? 6.8f : TAMANO_TEXTO;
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
            List<String> lineas = envolverTexto(valor, fuente, tamano, anchos[columna] - 10f);
            contenido.setNonStrokingColor(colorTexto);
            float baseline = y + alto - (alto - lineas.size() * ESPACIADO_LINEA) / 2f
                    - tamano;
            for (String linea : lineas) {
                texto(contenido, fuente, tamano, x + 5f, baseline, linea);
                baseline -= ESPACIADO_LINEA;
            }
            x += anchos[columna];
        }
    }

    private static float calcularAltoFila(Object[] valores, float[] anchos, PDFont fuente,
                                          float tamano) throws IOException {
        int maxLineas = 1;
        for (int columna = 0; columna < anchos.length; columna++) {
            String valor = columna < valores.length && valores[columna] != null
                    ? String.valueOf(valores[columna]) : "";
            maxLineas = Math.max(maxLineas,
                    envolverTexto(valor, fuente, tamano, anchos[columna] - 10f).size());
        }
        return Math.max(ALTO_MINIMO_FILA, maxLineas * ESPACIADO_LINEA + 10f);
    }

    private static Object[] encabezados(String[] columnas) {
        Object[] resultado = new Object[columnas.length];
        for (int i = 0; i < columnas.length; i++) {
            String columna = columnas[i];
            switch (columna) {
                case "Tipo_Movimiento": resultado[i] = "Tipo"; break;
                case "Codigo": resultado[i] = "Código"; break;
                case "Descripcion": resultado[i] = "Descripción"; break;
                case "Cantidad": resultado[i] = "Cant."; break;
                case "Stock_Anterior": resultado[i] = "Stock Ant."; break;
                case "Stock_Nuevo": resultado[i] = "Stock Nvo."; break;
                case "Ingreso lote": resultado[i] = "Ingreso"; break;
                case "Vencimiento": resultado[i] = "Vence"; break;
                case "Disponible en lote": resultado[i] = "Disp."; break;
                default: resultado[i] = columna;
            }
        }
        return resultado;
    }

    private static void dibujarPie(PDPageContentStream contenido, PDRectangle pagina,
                                   int numeroPagina, String titulo, PDFont fuente) throws IOException {
        float y = 20f;
        contenido.setStrokingColor(new Color(226, 232, 240));
        contenido.setLineWidth(0.6f);
        contenido.moveTo(MARGEN, y + 10f);
        contenido.lineTo(pagina.getWidth() - MARGEN, y + 10f);
        contenido.stroke();
        texto(contenido, fuente, 7.5f, MARGEN, y, "Inventario  |  " + titulo);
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

    private static List<String> envolverTexto(String valor, PDFont fuente, float tamano,
                                              float anchoMaximo)
            throws IOException {
        String unaLinea = valor.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ')
                .replace('\u00a0', ' ').replace('\u202f', ' ').trim();
        unaLinea = reemplazarNoSoportados(unaLinea, fuente);
        List<String> lineas = new ArrayList<>();
        if (unaLinea.isEmpty()) {
            lineas.add("");
            return lineas;
        }
        StringBuilder linea = new StringBuilder();
        for (String palabra : unaLinea.split("\\s+")) {
            String candidata = linea.length() == 0 ? palabra : linea + " " + palabra;
            if (cabeEnAncho(candidata, fuente, tamano, anchoMaximo)) {
                linea.setLength(0);
                linea.append(candidata);
                continue;
            }
            if (linea.length() > 0) {
                lineas.add(linea.toString());
                linea.setLength(0);
            }
            while (!palabra.isEmpty() && !cabeEnAncho(palabra, fuente, tamano, anchoMaximo)) {
                int corte = palabra.length();
                while (corte > 1 && !cabeEnAncho(palabra.substring(0, corte),
                        fuente, tamano, anchoMaximo)) {
                    corte--;
                }
                lineas.add(palabra.substring(0, corte));
                palabra = palabra.substring(corte);
            }
            linea.append(palabra);
        }
        if (linea.length() > 0) lineas.add(linea.toString());
        return lineas;
    }

    private static boolean cabeEnAncho(String texto, PDFont fuente, float tamano,
                                       float anchoMaximo) throws IOException {
        return fuente.getStringWidth(texto) / 1000f * tamano <= anchoMaximo;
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
