package com.views;

import com.model.Producto;
import com.model.MovimientoDia;
import com.model.Rol;
import com.model.Usuario;
import com.service.InventarioService;
import com.service.PermisosRol;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.BasicStroke;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingWorker;
import javax.swing.SwingConstants;

/** Ventana principal del sistema de inventario. */
public class MainFrame extends JFrame {
    // Una paleta oscura y fija conserva el contraste sin depender del modo del sistema.
    private static final Color NAVY = new Color(11, 18, 32);
    private static final Color BLUE = new Color(59, 130, 246);
    private static final Color PAGE_BLUE = new Color(15, 23, 42);
    private static final Color SURFACE = new Color(30, 41, 59);
    private static final Color BORDER = new Color(51, 65, 85);
    private static final Color TEXT = new Color(226, 232, 240);
    private static final Color MUTED = new Color(148, 163, 184);
    private final Runnable cerrarSesion;
    private final Usuario usuarioActivo;
    private final InventarioService inventarioService = new InventarioService();
    private final JPanel contenido = new JPanel(new BorderLayout(18, 18));
    private final JLabel tituloSeccion = new JLabel("Panel principal");
    private final Map<String, JButton> botonesModulo = new LinkedHashMap<>();
    private String moduloActual = "Panel principal";
    private ProductoPanel catalogoProductos;
    private EstadoInventarioPanel estadoInventario;
    private CompraPanel compras;
    private ProveedorPanel proveedores;
    private SolicitudCocinaPanel solicitudesCocina;
    private MermasPanel mermas;
    private ConteoFisicoPanel conteosFisicos;

    private static final List<String> MODULOS = Arrays.asList(
            "Panel principal", "Catálogo de inventario", "Estado del inventario",
            "Compras / Entradas", "Proveedores", "Solicitudes de cocina",
            "Mermas y bajas", "Conteo físico y ajustes", "Reportes", "Historial", "Gestión de roles");

    public MainFrame(Runnable cerrarSesion, Usuario usuarioActivo) {
        super("Gestión de inventario · Panel principal");
        this.cerrarSesion = cerrarSesion;
        if (usuarioActivo == null || usuarioActivo.getIdUsuario() <= 0) {
            throw new IllegalArgumentException("Se requiere un usuario activo con ID válido.");
        }
        this.usuarioActivo = usuarioActivo;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(760, 560));
        setSize(1120, 740);
        setLocationRelativeTo(null);
        construirInterfaz();
        mostrarInicio();
    }

    /** Construye el marco común, menú lateral y área de trabajo. */
    private void construirInterfaz() {
        setLayout(new BorderLayout());
        add(crearMenu(), BorderLayout.WEST);

        JPanel area = new JPanel(new BorderLayout(18, 18));
        // El fondo oscuro y las superficies ligeramente más claras ordenan el contenido.
        area.setBackground(PAGE_BLUE);
        area.setBorder(BorderFactory.createEmptyBorder(24, 26, 24, 26));
        JPanel encabezado = new JPanel(new BorderLayout());
        encabezado.setBackground(SURFACE);
        encabezado.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        tituloSeccion.setFont(tituloSeccion.getFont().deriveFont(Font.BOLD, 23f));
        tituloSeccion.setForeground(TEXT);
        encabezado.add(crearPerfilActivo(), BorderLayout.WEST);
        encabezado.add(tituloSeccion, BorderLayout.CENTER);
        JLabel usuario = new JLabel("Sesión activa");
        usuario.setForeground(MUTED);
        encabezado.add(usuario, BorderLayout.EAST);
        area.add(encabezado, BorderLayout.NORTH);
        contenido.setOpaque(false);
        area.add(contenido, BorderLayout.CENTER);
        add(area, BorderLayout.CENTER);
    }

    /** Muestra la identidad y el rol que llegaron desde la cuenta autenticada en Supabase. */
    private JPanel crearPerfilActivo() {
        JPanel perfil = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        perfil.setOpaque(false);
        JLabel nombre = new JLabel(usuarioActivo.getNombreCompleto().trim());
        nombre.setForeground(TEXT);
        nombre.setFont(nombre.getFont().deriveFont(Font.BOLD, 13f));
        String etiquetaRol = usuarioActivo.getRol() == null || usuarioActivo.getRol().getNombre() == null
                ? "Sin rol" : usuarioActivo.getRol().getNombre();
        JLabel rol = new JLabel(etiquetaRol);
        rol.setForeground(new Color(187, 247, 208));
        rol.setOpaque(true);
        rol.setBackground(new Color(20, 83, 45));
        rol.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(34, 113, 66)),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        perfil.add(nombre);
        perfil.add(rol);
        return perfil;
    }

    private JScrollPane crearMenu() {
        JPanel menu = new JPanel(new BorderLayout(0, 18));
        menu.setBackground(NAVY);
        menu.setPreferredSize(new Dimension(240, 0));
        menu.setBorder(BorderFactory.createEmptyBorder(22, 14, 16, 14));
        JPanel marca = new JPanel(new BorderLayout(0, 4));
        marca.setOpaque(false);
        JLabel icono = new JLabel("GI", SwingConstants.CENTER);
        icono.setOpaque(true);
        icono.setBackground(BLUE);
        icono.setForeground(Color.WHITE);
        icono.setFont(icono.getFont().deriveFont(Font.BOLD, 18f));
        icono.setPreferredSize(new Dimension(42, 42));
        marca.add(icono, BorderLayout.WEST);
        JPanel textos = new JPanel(new GridLayout(2, 1));
        textos.setOpaque(false);
        JLabel nombre = new JLabel("  Inventario");
        nombre.setForeground(Color.WHITE);
        nombre.setFont(nombre.getFont().deriveFont(Font.BOLD, 16f));
        JLabel subtitulo = new JLabel("  Control de existencias");
        subtitulo.setForeground(MUTED);
        textos.add(nombre);
        textos.add(subtitulo);
        marca.add(textos, BorderLayout.CENTER);
        menu.add(marca, BorderLayout.NORTH);

        JPanel opciones = new JPanel(new GridLayout(0, 1, 0, 7));
        opciones.setOpaque(false);
        String[] iconos = {"🏠", "🐟", "📦", "🛒", "⚓", "🍽", "🦐", "⚖", "📊", "📜", "🔐"};
        for (int i = 0; i < MODULOS.size(); i++) {
            final String modulo = MODULOS.get(i);
            JButton boton = new JButton("<html><span style='font-size:18pt'>" + iconos[i]
                    + "</span>&nbsp;&nbsp;<span style='font-size:12pt'>" + modulo + "</span></html>");
            boton.setHorizontalAlignment(SwingConstants.LEFT);
            boton.setFocusPainted(false);
            boton.setBorderPainted(false);
            boton.setOpaque(true);
            boton.setBackground(NAVY);
            boton.setForeground(TEXT);
            boton.setBorder(BorderFactory.createEmptyBorder(11, 10, 11, 8));
            boton.setFont(boton.getFont().deriveFont(Font.PLAIN, 15f));
            boolean permitido = tieneAcceso(modulo);
            if (!permitido) {
                boton.setForeground(new Color(85, 97, 115));
                boton.setToolTipText("Módulo deshabilitado para el rol " + nombreRolActivo() + ".");
            }
            boton.setEnabled(permitido);
            boton.setRolloverEnabled(true);
            boton.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            boton.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent evento) {
                    if (boton.isEnabled() && !modulo.equals(moduloActivo())) boton.setBackground(SURFACE);
                }

                @Override
                public void mouseExited(MouseEvent evento) {
                    if (boton.isEnabled() && !modulo.equals(moduloActivo())) boton.setBackground(NAVY);
                }
            });
            boton.addActionListener(e -> seleccionarModulo(modulo));
            botonesModulo.put(modulo, boton);
            opciones.add(boton);
        }
        JPanel interior = new JPanel(new BorderLayout());
        interior.setBackground(NAVY);
        interior.add(opciones, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(interior);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(NAVY);
        menu.add(scroll, BorderLayout.CENTER);

        JButton salir = new JButton("Cerrar sesión");
        salir.setForeground(Color.WHITE);
        salir.setBackground(SURFACE);
        salir.setFocusPainted(false);
        salir.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        salir.addActionListener(e -> {
            dispose();
            cerrarSesion.run();
        });
        menu.add(salir, BorderLayout.SOUTH);
        JScrollPane envoltura = new JScrollPane(menu);
        envoltura.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        envoltura.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_NEVER);
        envoltura.setBorder(null);
        envoltura.setPreferredSize(new Dimension(240, 0));
        return envoltura;
    }

    /** Cambia el contenido central según el módulo elegido. */
    private void seleccionarModulo(String modulo) {
        if (!tieneAcceso(modulo)) {
            return;
        }
        marcarModuloActivo(modulo);
        if ("Catálogo de inventario".equals(modulo)) {
            abrirProductos();
            return;
        }
        if ("Estado del inventario".equals(modulo)) {
            abrirEstadoInventario();
            return;
        }
        if ("Compras / Entradas".equals(modulo)) {
            abrirCompras();
            return;
        }
        if ("Proveedores".equals(modulo)) {
            abrirProveedores();
            return;
        }
        if ("Solicitudes de cocina".equals(modulo)) {
            abrirSolicitudesCocina();
            return;
        }
        if ("Mermas y bajas".equals(modulo)) {
            abrirMermas();
            return;
        }
        if ("Conteo físico y ajustes".equals(modulo)) {
            abrirConteoFisico();
            return;
        }
        if ("Panel principal".equals(modulo)) {
            mostrarInicio();
            return;
        }
        if ("Gestión de roles".equals(modulo)) {
            mostrarGestionRoles();
            return;
        }
        if ("Historial".equals(modulo)) {
            tituloSeccion.setText("Historial");
            contenido.removeAll();
            contenido.add(new ConsultaRegistrosPanel(ConsultaRegistrosPanel.Tipo.HISTORIAL), BorderLayout.CENTER);
            contenido.revalidate();
            contenido.repaint();
            return;
        }
        if ("Reportes".equals(modulo)) {
            tituloSeccion.setText("Reportes");
            contenido.removeAll();
            contenido.add(new ReportesPanel(), BorderLayout.CENTER);
            contenido.revalidate();
            contenido.repaint();
            return;
        }
        tituloSeccion.setText(modulo);
        contenido.removeAll();
        JPanel aviso = new JPanel(new BorderLayout(8, 8));
        aviso.setBackground(SURFACE);
        aviso.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER), BorderFactory.createEmptyBorder(24, 24, 24, 24)));
        JLabel titulo = new JLabel(modulo);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 20f));
        titulo.setForeground(TEXT);
        JLabel detalle = new JLabel("Este módulo está listo para integrarse al flujo de inventario.");
        detalle.setForeground(MUTED);
        aviso.add(titulo, BorderLayout.NORTH);
        aviso.add(detalle, BorderLayout.CENTER);
        contenido.add(aviso, BorderLayout.NORTH);
        contenido.revalidate();
        contenido.repaint();
    }

    private void abrirProductos() {
        marcarModuloActivo("Catálogo de inventario");
        tituloSeccion.setText("Catálogo de inventario");
        contenido.removeAll();
        if (catalogoProductos == null) {
            catalogoProductos = new ProductoPanel(this::mostrarInicio,
                    permite(PermisosRol.Modulo.CATALOGO, PermisosRol.Accion.CREAR),
                    permite(PermisosRol.Modulo.CATALOGO, PermisosRol.Accion.ACTUALIZAR),
                    permite(PermisosRol.Modulo.CATALOGO, PermisosRol.Accion.ELIMINAR));
        }
        contenido.add(catalogoProductos, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();
    }

    /** Abre la vista de consulta del inventario y conserva su búsqueda al navegar. */
    private void abrirEstadoInventario() {
        marcarModuloActivo("Estado del inventario");
        tituloSeccion.setText("Estado del inventario");
        contenido.removeAll();
        if (estadoInventario == null) {
            estadoInventario = new EstadoInventarioPanel();
        } else {
            estadoInventario.refrescarDatos();
        }
        contenido.add(estadoInventario, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();
    }

    private void abrirCompras() {
        marcarModuloActivo("Compras / Entradas");
        tituloSeccion.setText("Compras / Entradas");
        contenido.removeAll();
        if (!permite(PermisosRol.Modulo.COMPRAS, PermisosRol.Accion.CREAR)) {
            contenido.add(new ConsultaRegistrosPanel(ConsultaRegistrosPanel.Tipo.COMPRAS), BorderLayout.CENTER);
        } else if (compras == null) {
            compras = new CompraPanel(usuarioActivo, this::refrescarDatosInventario);
            contenido.add(compras, BorderLayout.CENTER);
        } else {
            contenido.add(compras, BorderLayout.CENTER);
        }
        contenido.revalidate();
        contenido.repaint();
    }

    private void abrirProveedores() {
        marcarModuloActivo("Proveedores");
        tituloSeccion.setText("Proveedores");
        contenido.removeAll();
        if (proveedores == null) proveedores = new ProveedorPanel(this::mostrarInicio,
                permite(PermisosRol.Modulo.PROVEEDORES, PermisosRol.Accion.CREAR));
        contenido.add(proveedores, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();
    }

    private void abrirSolicitudesCocina() {
        marcarModuloActivo("Solicitudes de cocina");
        tituloSeccion.setText("Solicitudes de cocina");
        contenido.removeAll();
        if (solicitudesCocina == null) {
            boolean puedeCrear = permite(PermisosRol.Modulo.COCINA, PermisosRol.Accion.CREAR);
            boolean puedeGestionar = permite(PermisosRol.Modulo.COCINA, PermisosRol.Accion.PROCESAR);
            boolean soloPropias = "usuariococina".equalsIgnoreCase(
                    usuarioActivo.getRol() == null ? "" : usuarioActivo.getRol().getNombre());
            solicitudesCocina = new SolicitudCocinaPanel(usuarioActivo, this::refrescarDatosInventario,
                    puedeCrear, puedeGestionar, soloPropias);
        }
        contenido.add(solicitudesCocina, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();
    }

    private void abrirMermas() {
        marcarModuloActivo("Mermas y bajas");
        tituloSeccion.setText("Mermas y bajas");
        contenido.removeAll();
        if (!permite(PermisosRol.Modulo.MERMAS, PermisosRol.Accion.CREAR)) {
            contenido.add(new ConsultaRegistrosPanel(ConsultaRegistrosPanel.Tipo.MERMAS), BorderLayout.CENTER);
        } else if (mermas == null) {
            mermas = new MermasPanel(usuarioActivo);
            contenido.add(mermas, BorderLayout.CENTER);
        } else {
            contenido.add(mermas, BorderLayout.CENTER);
        }
        contenido.revalidate();
        contenido.repaint();
    }

    private void abrirConteoFisico() {
        marcarModuloActivo("Conteo físico y ajustes");
        tituloSeccion.setText("Conteo físico y ajustes");
        contenido.removeAll();
        if (conteosFisicos == null) {
            boolean soloConsulta = !permite(PermisosRol.Modulo.CONTEO, PermisosRol.Accion.CREAR);
            conteosFisicos = new ConteoFisicoPanel(usuarioActivo, soloConsulta);
        }
        contenido.add(conteosFisicos, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();
    }

    private void refrescarDatosInventario() {
        if (catalogoProductos != null) {
            catalogoProductos.refrescarDatos();
        }
        if (estadoInventario != null) {
            estadoInventario.refrescarDatos();
        }
    }

    /** Pinta las tarjetas resumen con existencias actuales del DAO de productos. */
    private void mostrarInicio() {
        tituloSeccion.setText("Panel principal");
        marcarModuloActivo("Panel principal");
        contenido.removeAll();
        JPanel dashboard = new JPanel(new BorderLayout(0, 20));
        dashboard.setOpaque(false);
        JPanel bienvenidaPanel = new JPanel(new BorderLayout());
        bienvenidaPanel.setBackground(SURFACE);
        bienvenidaPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(13, 17, 13, 17)));
        JLabel bienvenida = new JLabel("Resumen de existencias y productos registrados");
        bienvenida.setForeground(TEXT);
        bienvenida.setFont(bienvenida.getFont().deriveFont(Font.BOLD, 15f));
        bienvenidaPanel.add(bienvenida, BorderLayout.CENTER);
        dashboard.add(bienvenidaPanel, BorderLayout.NORTH);
        JLabel cargando = new JLabel("Cargando resumen del inventario…");
        cargando.setForeground(MUTED);
        JPanel contenedorTarjetas = new JPanel(new BorderLayout());
        contenedorTarjetas.setOpaque(false);
        contenedorTarjetas.add(cargando, BorderLayout.NORTH);
        dashboard.add(contenedorTarjetas, BorderLayout.CENTER);
        contenido.add(dashboard, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();

        // La conexión remota corre fuera del hilo gráfico para mantener ágil la navegación.
        new SwingWorker<DashboardDatos, Void>() {
            @Override
            protected DashboardDatos doInBackground() throws Exception {
                return new DashboardDatos(
                        inventarioService.listarProductos(),
                        inventarioService.obtenerMovimientosUltimosDias(7),
                        inventarioService.obtenerProductosStockCritico());
            }

            @Override
            protected void done() {
                // Descarta resultados de una pantalla que el usuario ya dejó atrás.
                if (contenido.getComponentCount() == 0 || contenido.getComponent(0) != dashboard) return;
                try {
                    DashboardDatos datos = get();
                    contenedorTarjetas.removeAll();
                    JPanel resumenCompleto = new JPanel(new BorderLayout(12, 12));
                    resumenCompleto.setOpaque(false);
                    resumenCompleto.add(crearTarjetas(datos.productos), BorderLayout.NORTH);
                    resumenCompleto.add(crearWidgets(datos.movimientos, datos.criticos), BorderLayout.CENTER);
                    contenedorTarjetas.add(resumenCompleto, BorderLayout.CENTER);
                } catch (Exception ex) {
                    JLabel error = new JLabel("No se pudo cargar el resumen. Revisa la conexión y vuelve a intentarlo.");
                    error.setForeground(MUTED);
                    contenedorTarjetas.removeAll();
                    contenedorTarjetas.add(error, BorderLayout.NORTH);
                }
                contenedorTarjetas.revalidate();
                contenedorTarjetas.repaint();
            }
        }.execute();
    }

    /** Calcula y dibuja las cuatro métricas del inventario a partir de la lista recibida. */
    private JPanel crearTarjetas(List<Producto> productos) {
        InventarioService.Resumen resumen = inventarioService.crearResumen(productos);

        JPanel tarjetas = new JPanel(new GridLayout(1, 4, 12, 0));
        tarjetas.setOpaque(false);
        tarjetas.setPreferredSize(new Dimension(700, 112));
        tarjetas.add(tarjeta("Productos", String.valueOf(resumen.getProductos()), "En el catálogo", BLUE));
        tarjetas.add(tarjeta("Unidades", String.valueOf(resumen.getUnidades()), "Existencias totales", new Color(34, 197, 142)));
        tarjetas.add(tarjeta("Stock bajo", String.valueOf(resumen.getStockBajo()), "En o bajo el mínimo", new Color(245, 158, 66)));
        tarjetas.add(tarjeta("Disponibles", String.valueOf(resumen.getDisponibles()), "Stock sobre el mínimo", new Color(56, 189, 248)));
        return tarjetas;
    }

    private static final class DashboardDatos {
        private final List<Producto> productos;
        private final List<MovimientoDia> movimientos;
        private final List<Producto> criticos;

        private DashboardDatos(List<Producto> productos, List<MovimientoDia> movimientos,
                               List<Producto> criticos) {
            this.productos = productos;
            this.movimientos = movimientos;
            this.criticos = criticos;
        }
    }

    private static final class GraficoMovimientos extends JPanel {
        private final DateTimeFormatter formatoFecha = DateTimeFormatter.ofPattern("dd/MM");
        private List<MovimientoDia> movimientos;

        private GraficoMovimientos(List<MovimientoDia> movimientos) {
            this.movimientos = movimientos;
            setOpaque(false);
            setMinimumSize(new Dimension(260, 220));
            setPreferredSize(new Dimension(420, 260));
            setToolTipText("");
            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent evento) {
                    setToolTipText(describirDia(evento.getX()));
                }
            });
        }

        private void setMovimientos(List<MovimientoDia> movimientos) {
            this.movimientos = movimientos;
            revalidate();
            repaint();
        }

        private String describirDia(int posicionX) {
            if (movimientos == null || movimientos.isEmpty()) return "Sin movimientos";
            int izquierda = 46;
            int derecha = 18;
            int anchoDisponible = Math.max(1, getWidth() - izquierda - derecha);
            double anchoGrupo = (double) anchoDisponible / movimientos.size();
            int indice = (int) ((posicionX - izquierda) / anchoGrupo);
            if (indice < 0 || indice >= movimientos.size()) return null;
            MovimientoDia movimiento = movimientos.get(indice);
            return movimiento.getFecha().format(formatoFecha)
                    + ": " + movimiento.getEntradas() + " entradas, "
                    + movimiento.getSalidas() + " salidas";
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int ancho = getWidth();
            int alto = getHeight();
            int izquierda = 46;
            int derecha = 18;
            int arriba = 12;
            int abajo = 34;
            int anchoGrafico = Math.max(1, ancho - izquierda - derecha);
            int altoGrafico = Math.max(1, alto - arriba - abajo);

            int maximo = 1;
            if (movimientos != null) {
                for (MovimientoDia movimiento : movimientos) {
                    maximo = Math.max(maximo, movimiento.getEntradas());
                    maximo = Math.max(maximo, movimiento.getSalidas());
                }
            }
            int paso = Math.max(1, maximo / 4);
            int escalonMaximo = paso * 4;
            if (escalonMaximo < maximo) escalonMaximo = maximo;

            g.setFont(g.getFont().deriveFont(Font.PLAIN, 10f));
            g.setStroke(new BasicStroke(1f));
            for (int linea = 0; linea <= 4; linea++) {
                int y = arriba + altoGrafico - (altoGrafico * linea / 4);
                g.setColor(new Color(51, 65, 85, 170));
                g.drawLine(izquierda, y, izquierda + anchoGrafico, y);
                g.setColor(MUTED);
                int valor = escalonMaximo * linea / 4;
                g.drawString(String.valueOf(valor), 8, y + 4);
            }

            if (movimientos == null || movimientos.isEmpty()) {
                g.setColor(MUTED);
                g.drawString("Sin movimientos registrados", izquierda + 12, arriba + altoGrafico / 2);
                g.dispose();
                return;
            }

            int cantidad = movimientos.size();
            double anchoGrupo = (double) anchoGrafico / cantidad;
            double anchoBarra = Math.max(3, Math.min(12, anchoGrupo * 0.28));
            for (int i = 0; i < cantidad; i++) {
                MovimientoDia movimiento = movimientos.get(i);
                double centro = izquierda + anchoGrupo * i + anchoGrupo / 2;
                int alturaEntrada = (int) ((double) movimiento.getEntradas() / escalonMaximo * altoGrafico);
                int alturaSalida = (int) ((double) movimiento.getSalidas() / escalonMaximo * altoGrafico);

                int xEntrada = (int) Math.round(centro - anchoBarra - 1);
                int xSalida = (int) Math.round(centro + 1);
                int yEntrada = arriba + altoGrafico - alturaEntrada;
                int ySalida = arriba + altoGrafico - alturaSalida;
                pintarBarra(g, xEntrada, yEntrada, (int) anchoBarra, alturaEntrada, new Color(56, 189, 248));
                pintarBarra(g, xSalida, ySalida, (int) anchoBarra, alturaSalida, new Color(245, 158, 66));

                int intervaloEtiqueta = cantidad > 20 ? 5 : cantidad > 10 ? 2 : 1;
                if (i % intervaloEtiqueta == 0 || i == cantidad - 1) {
                    String etiqueta = movimiento.getFecha().format(formatoFecha);
                    int anchoTexto = g.getFontMetrics().stringWidth(etiqueta);
                    g.setColor(MUTED);
                    g.drawString(etiqueta, (int) (centro - anchoTexto / 2),
                            arriba + altoGrafico + 22);
                }
            }
            g.dispose();
        }

        private void pintarBarra(Graphics2D g, int x, int y, int ancho, int alto, Color color) {
            if (alto <= 0) alto = 1;
            g.setColor(color);
            g.fillRoundRect(x, y, ancho, alto, 6, 6);
        }
    }

    /** Crea el gráfico de movimientos y la lista de reposición del panel principal. */
    private JPanel crearWidgets(List<MovimientoDia> movimientosIniciales,
                                List<Producto> productosCriticos) {
        JPanel widgets = new JPanel(new GridBagLayout());
        widgets.setOpaque(false);

        JPanel movimientos = new JPanel(new BorderLayout(10, 8));
        movimientos.setBackground(SURFACE);
        movimientos.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(14, 14, 12, 14)));

        JPanel cabeceraMovimientos = new JPanel(new BorderLayout(10, 6));
        cabeceraMovimientos.setOpaque(false);
        JLabel tituloMovimientos = new JLabel("Movimientos de Inventario");
        tituloMovimientos.setForeground(TEXT);
        tituloMovimientos.setFont(tituloMovimientos.getFont().deriveFont(Font.BOLD, 15f));
        cabeceraMovimientos.add(tituloMovimientos, BorderLayout.NORTH);

        JLabel entradas = new JLabel();
        JLabel salidas = new JLabel();
        entradas.setForeground(new Color(56, 189, 248));
        salidas.setForeground(new Color(245, 158, 66));
        entradas.setFont(entradas.getFont().deriveFont(Font.BOLD, 13f));
        salidas.setFont(salidas.getFont().deriveFont(Font.BOLD, 13f));

        JPanel totalesLeyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        totalesLeyenda.setOpaque(false);
        totalesLeyenda.add(entradas);
        totalesLeyenda.add(salidas);
        JLabel leyendaEntradas = leyenda("Entradas", new Color(56, 189, 248));
        JLabel leyendaSalidas = leyenda("Salidas", new Color(245, 158, 66));
        totalesLeyenda.add(leyendaEntradas);
        totalesLeyenda.add(leyendaSalidas);
        cabeceraMovimientos.add(totalesLeyenda, BorderLayout.SOUTH);

        String[] rangos = {"Últimos 7 días", "Últimos 15 días", "Últimos 30 días"};
        JComboBox<String> selectorRango = new JComboBox<>(rangos);
        selectorRango.setBackground(PAGE_BLUE);
        selectorRango.setForeground(TEXT);
        selectorRango.setFocusable(false);
        selectorRango.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(5, 8, 5, 8)));

        JPanel ladoRango = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        ladoRango.setOpaque(false);
        ladoRango.add(selectorRango);

        JPanel cabeceraSuperior = new JPanel(new BorderLayout());
        cabeceraSuperior.setOpaque(false);
        cabeceraSuperior.add(cabeceraMovimientos, BorderLayout.CENTER);
        cabeceraSuperior.add(ladoRango, BorderLayout.EAST);
        movimientos.add(cabeceraSuperior, BorderLayout.NORTH);

        GraficoMovimientos grafico = new GraficoMovimientos(movimientosIniciales);
        actualizarTotalesMovimientos(entradas, salidas, movimientosIniciales);
        movimientos.add(grafico, BorderLayout.CENTER);

        selectorRango.addActionListener(evento -> {
            int dias = rangoDias((String) selectorRango.getSelectedItem());
            new SwingWorker<List<MovimientoDia>, Void>() {
                @Override
                protected List<MovimientoDia> doInBackground() throws Exception {
                    return inventarioService.obtenerMovimientosUltimosDias(dias);
                }

                @Override
                protected void done() {
                    try {
                        List<MovimientoDia> datos = get();
                        grafico.setMovimientos(datos);
                        actualizarTotalesMovimientos(entradas, salidas, datos);
                    } catch (Exception error) {
                        entradas.setText("Entradas: no disponibles");
                        salidas.setText("Salidas: no disponibles");
                    }
                }
            }.execute();
        });

        JPanel criticos = crearPanelStockCritico(productosCriticos);

        GridBagConstraints izquierda = new GridBagConstraints();
        izquierda.gridx = 0;
        izquierda.gridy = 0;
        izquierda.weightx = 0.65;
        izquierda.weighty = 1;
        izquierda.fill = GridBagConstraints.BOTH;
        izquierda.insets = new Insets(0, 0, 0, 6);
        widgets.add(movimientos, izquierda);

        GridBagConstraints derecha = new GridBagConstraints();
        derecha.gridx = 1;
        derecha.gridy = 0;
        derecha.weightx = 0.35;
        derecha.weighty = 1;
        derecha.fill = GridBagConstraints.BOTH;
        derecha.insets = new Insets(0, 6, 0, 0);
        widgets.add(criticos, derecha);
        return widgets;
    }

    private JLabel leyenda(String texto, Color color) {
        JLabel etiqueta = new JLabel("■ " + texto);
        etiqueta.setForeground(color);
        etiqueta.setFont(etiqueta.getFont().deriveFont(Font.PLAIN, 12f));
        return etiqueta;
    }

    private int rangoDias(String seleccion) {
        if ("Últimos 15 días".equals(seleccion)) return 15;
        if ("Últimos 30 días".equals(seleccion)) return 30;
        return 7;
    }

    private void actualizarTotalesMovimientos(JLabel entradas, JLabel salidas,
                                              List<MovimientoDia> movimientos) {
        int totalEntradas = 0;
        int totalSalidas = 0;
        for (MovimientoDia movimiento : movimientos) {
            totalEntradas += movimiento.getEntradas();
            totalSalidas += movimiento.getSalidas();
        }
        entradas.setText("Entradas: " + totalEntradas + " uds.");
        salidas.setText("Salidas: " + totalSalidas + " uds.");
    }

    private JPanel crearPanelStockCritico(List<Producto> criticos) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBackground(SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(14, 14, 12, 14)));

        JPanel encabezado = new JPanel(new BorderLayout(4, 4));
        encabezado.setOpaque(false);
        JLabel titulo = new JLabel("Stock bajo y agotados");
        titulo.setForeground(TEXT);
        titulo.setFont(titulo.getFont().deriveFont(Font.BOLD, 15f));
        JLabel contador = new JLabel(String.valueOf(criticos.size()));
        contador.setOpaque(true);
        contador.setBackground(new Color(127, 29, 29));
        contador.setForeground(new Color(254, 202, 202));
        contador.setHorizontalAlignment(SwingConstants.CENTER);
        contador.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        JPanel tituloContador = new JPanel(new BorderLayout(8, 0));
        tituloContador.setOpaque(false);
        tituloContador.add(titulo, BorderLayout.CENTER);
        tituloContador.add(contador, BorderLayout.EAST);
        JLabel subtitulo = new JLabel("Prioriza la reposición de estos productos.");
        subtitulo.setForeground(MUTED);
        subtitulo.setFont(subtitulo.getFont().deriveFont(Font.PLAIN, 12f));
        encabezado.add(tituloContador, BorderLayout.NORTH);
        encabezado.add(subtitulo, BorderLayout.SOUTH);
        panel.add(encabezado, BorderLayout.NORTH);

        JPanel lista = new JPanel();
        lista.setLayout(new javax.swing.BoxLayout(lista, javax.swing.BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        if (criticos.isEmpty()) {
            JLabel vacio = new JLabel("No hay productos críticos.");
            vacio.setForeground(MUTED);
            vacio.setBorder(BorderFactory.createEmptyBorder(12, 4, 12, 4));
            lista.add(vacio);
        } else {
            for (Producto producto : criticos) {
                lista.add(crearTarjetaProductoCritico(producto));
                lista.add(javax.swing.Box.createVerticalStrut(6));
            }
        }
        JScrollPane scroll = new JScrollPane(lista);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(PAGE_BLUE);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        panel.add(scroll, BorderLayout.CENTER);

        JButton verTodo = new JButton("Ver todo el estado del inventario ->");
        verTodo.setBackground(PAGE_BLUE);
        verTodo.setForeground(BLUE);
        verTodo.setFocusPainted(false);
        verTodo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        verTodo.setEnabled(tieneAcceso("Estado del inventario"));
        verTodo.addActionListener(evento -> abrirEstadoInventario());
        panel.add(verTodo, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel crearTarjetaProductoCritico(Producto producto) {
        JPanel tarjeta = new JPanel(new BorderLayout(8, 0));
        tarjeta.setBackground(PAGE_BLUE);
        tarjeta.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(8, 9, 8, 9)));

        JPanel detalle = new JPanel(new GridLayout(2, 1));
        detalle.setOpaque(false);
        JLabel nombre = new JLabel(producto.getDescripcion());
        nombre.setForeground(TEXT);
        nombre.setFont(nombre.getFont().deriveFont(Font.BOLD, 12f));
        JLabel codigoMinimo = new JLabel(producto.getCodigo()
                + "  ·  Mínimo: " + producto.getStockMinimo() + " uds.");
        codigoMinimo.setForeground(MUTED);
        codigoMinimo.setFont(codigoMinimo.getFont().deriveFont(Font.PLAIN, 11f));
        detalle.add(nombre);
        detalle.add(codigoMinimo);

        JLabel stock = new JLabel(producto.getStockInventario() + " uds.");
        stock.setFont(stock.getFont().deriveFont(Font.BOLD, 13f));
        stock.setForeground(producto.getStockInventario() == 0
                ? new Color(248, 113, 113) : new Color(251, 146, 60));
        stock.setHorizontalAlignment(SwingConstants.RIGHT);

        tarjeta.add(detalle, BorderLayout.CENTER);
        tarjeta.add(stock, BorderLayout.EAST);
        return tarjeta;
    }

    /** Resalta la sección activa y deja el resto de opciones listas para navegar. */
    private void marcarModuloActivo(String moduloActivo) {
        moduloActual = moduloActivo;
        botonesModulo.forEach((modulo, boton) -> {
            boolean activo = modulo.equals(moduloActivo);
            boton.setBackground(activo ? new Color(30, 64, 112) : NAVY);
            boton.setForeground(activo ? Color.WHITE : TEXT);
        });
    }

    private String moduloActivo() {
        return moduloActual;
    }

    private String nombreRolActivo() {
        return usuarioActivo.getRol() == null || usuarioActivo.getRol().getNombre() == null
                ? "Sin rol" : usuarioActivo.getRol().getNombre();
    }

    /** Aplica una lista de módulos habilitados para cada rol; los roles desconocidos quedan restringidos. */
    private boolean tieneAcceso(String modulo) {
        PermisosRol.Modulo area = moduloPermisos(modulo);
        return area != null && PermisosRol.permite(usuarioActivo, area, PermisosRol.Accion.CONSULTAR);
    }

    private boolean permite(PermisosRol.Modulo modulo, PermisosRol.Accion accion) {
        return PermisosRol.permite(usuarioActivo, modulo, accion);
    }

    private PermisosRol.Modulo moduloPermisos(String modulo) {
        switch (modulo) {
            case "Panel principal": return PermisosRol.Modulo.PANEL;
            case "Catálogo de inventario": return PermisosRol.Modulo.CATALOGO;
            case "Estado del inventario": return PermisosRol.Modulo.ESTADO;
            case "Compras / Entradas": return PermisosRol.Modulo.COMPRAS;
            case "Proveedores": return PermisosRol.Modulo.PROVEEDORES;
            case "Solicitudes de cocina": return PermisosRol.Modulo.COCINA;
            case "Mermas y bajas": return PermisosRol.Modulo.MERMAS;
            case "Conteo físico y ajustes": return PermisosRol.Modulo.CONTEO;
            case "Reportes": return PermisosRol.Modulo.REPORTES;
            case "Historial": return PermisosRol.Modulo.HISTORIAL;
            case "Gestión de roles": return PermisosRol.Modulo.GESTION_ROLES;
            default: return null;
        }
    }

    private boolean accesoParaRol(String nombreRol, String modulo) {
        Usuario temporal = new Usuario();
        Rol rol = new Rol();
        rol.setNombre(nombreRol);
        temporal.setRol(rol);
        PermisosRol.Modulo area = moduloPermisos(modulo);
        return area != null && PermisosRol.permite(temporal, area, PermisosRol.Accion.CONSULTAR);
    }

    /** Presenta la matriz de acceso que está activa para los roles del sistema. */
    private void mostrarGestionRoles() {
        tituloSeccion.setText("Gestión de roles");
        contenido.removeAll();
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(18, 20, 18, 20)));
        JLabel encabezado = new JLabel("Roles y acceso a módulos");
        encabezado.setForeground(TEXT);
        encabezado.setFont(encabezado.getFont().deriveFont(Font.BOLD, 18f));
        panel.add(encabezado, BorderLayout.NORTH);
        JPanel lista = new JPanel(new GridLayout(0, 1, 0, 8));
        lista.setOpaque(false);
        String[] roles = {"Dueño del sistema", "AdminDueño", "Administrador", "Almacenista", "Usuario", "Auditor",
                "UsuarioCocina", "UsuarioConsulta", "EncargadoConsulta"};
        for (String nombreRol : roles) {
            JPanel fila = new JPanel(new BorderLayout(12, 0));
            fila.setBackground(PAGE_BLUE);
            fila.setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
            JLabel nombre = new JLabel(nombreRol);
            nombre.setForeground(TEXT);
            nombre.setFont(nombre.getFont().deriveFont(Font.BOLD, 13f));
            JLabel permisos = new JLabel(resumenAccesoRol(nombreRol));
            permisos.setForeground(MUTED);
            fila.add(nombre, BorderLayout.WEST);
            fila.add(permisos, BorderLayout.CENTER);
            lista.add(fila);
        }
        panel.add(new JScrollPane(lista), BorderLayout.CENTER);
        JLabel nota = new JLabel("Los módulos restringidos aparecen deshabilitados en el menú según el rol activo.");
        nota.setForeground(MUTED);
        panel.add(nota, BorderLayout.SOUTH);
        contenido.add(panel, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();
    }

    private String resumenAccesoRol(String nombreRol) {
        java.util.List<String> acceso = new java.util.ArrayList<>();
        for (String modulo : MODULOS) {
            if (!accesoParaRol(nombreRol, modulo)) continue;
            PermisosRol.Modulo area = moduloPermisos(modulo);
            boolean crear = permiteParaRol(nombreRol, area, PermisosRol.Accion.CREAR);
            boolean actualizar = permiteParaRol(nombreRol, area, PermisosRol.Accion.ACTUALIZAR);
            boolean eliminar = permiteParaRol(nombreRol, area, PermisosRol.Accion.ELIMINAR);
            String nivel = crear && actualizar && eliminar ? "CRUD"
                    : crear && actualizar ? "crear/actualizar"
                    : crear ? "crear" : "consultar";
            if (area == PermisosRol.Modulo.COCINA && crear && !permiteParaRol(
                    nombreRol, area, PermisosRol.Accion.PROCESAR)) nivel += " (propias)";
            acceso.add(modulo + " · " + nivel);
        }
        return acceso.isEmpty() ? "Sin módulos asignados" : String.join(" · ", acceso);
    }

    private boolean permiteParaRol(String nombreRol, PermisosRol.Modulo area, PermisosRol.Accion accion) {
        Usuario temporal = new Usuario();
        Rol rol = new Rol();
        rol.setNombre(nombreRol);
        temporal.setRol(rol);
        return PermisosRol.permite(temporal, area, accion);
    }

    // El conteo de stock bajo sigue el umbral numérico vigente del producto.
    static boolean esStockBajo(Producto producto) {
        return new InventarioService().esStockBajo(producto);
    }

    /** Tarjeta compacta con fondo oscuro y acento de color en el borde. */
    private JPanel tarjeta(String nombre, String valor, String detalle, Color acento) {
        JPanel tarjeta = new JPanel(new BorderLayout(0, 3));
        tarjeta.setBackground(SURFACE);
        tarjeta.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 4, 0, 0, acento),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER),
                        BorderFactory.createEmptyBorder(9, 10, 9, 10))));
        JLabel encabezado = new JLabel(nombre);
        encabezado.setForeground(MUTED);
        encabezado.setFont(encabezado.getFont().deriveFont(Font.BOLD, 12f));
        JLabel numero = new JLabel(valor);
        numero.setForeground(TEXT);
        numero.setFont(numero.getFont().deriveFont(Font.BOLD, 29f));
        JLabel pie = new JLabel(detalle);
        pie.setForeground(MUTED);
        pie.setFont(pie.getFont().deriveFont(10f));
        tarjeta.add(encabezado, BorderLayout.NORTH);
        tarjeta.add(numero, BorderLayout.CENTER);
        tarjeta.add(pie, BorderLayout.SOUTH);
        return tarjeta;
    }
}
