package com.views;

import com.model.Producto;
import com.service.ProductoService;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;

public class ProductoFrame extends AbstractCrudFrame<Producto> {

    private final ProductoService productoService = new ProductoService();
    private final JTextField codigoField = new JTextField();
    private final JTextField precioField = new JTextField();
    private final JTextField stockField = new JTextField("0");
    private final JTextField descripcionField = new JTextField();
    private final JComboBox<String> estadoCombo =
            new JComboBox<>(new String[]{"Disponible", "Poco stock", "Agotado"});
    private final JComboBox<String> tipoPermanenciaCombo =
            new JComboBox<>(new String[]{Producto.IMPERECEDERO, Producto.PERECEDERO});
    private final JTextField stockMinimoField = new JTextField();

    public ProductoFrame() {
        this(() -> { });
    }

    public ProductoFrame(Runnable cerrarSesion) {
        super("Catálogo de inventario", new String[]{
                "ID", "Código", "Nombre del producto", "Precio", "Stock actual", "Estado", "Stock mínimo", "Permanencia"
        }, cerrarSesion);
        configurarAnchosColumnas(45, 85, 190, 80, 95, 105, 100, 120);
        stockField.setEditable(false);
        iniciarInterfaz();
    }

    @Override
    protected JPanel crearFormulario() {
        // Bloque de formulario en una columna para mostrar cada etiqueta completa.
        JPanel panel = new JPanel(new GridLayout(0, 1, 0, 4));
        panel.setBorder(new EmptyBorder(16, 16, 16, 16));
        panel.add(new JLabel("Código:"));
        panel.add(codigoField);
        panel.add(new JLabel("Nombre del producto:"));
        panel.add(descripcionField);
        panel.add(new JLabel("Precio:"));
        panel.add(precioField);
        panel.add(new JLabel("Stock actual (se actualiza con compras):"));
        panel.add(stockField);
        panel.add(new JLabel("Estado:"));
        panel.add(estadoCombo);
        panel.add(new JLabel("Stock mínimo:"));
        panel.add(stockMinimoField);
        panel.add(new JLabel("Permanencia:"));
        panel.add(tipoPermanenciaCombo);
        return panel;
    }

    @Override
    protected List<Producto> listarRegistros() throws Exception {
        return productoService.listarTodos();
    }

    @Override
    protected Object[] convertirFila(Producto producto) {
        return new Object[]{
                producto.getIdProducto(),
                producto.getCodigo(),
                producto.getDescripcion(),
                producto.getPrecio(),
                producto.getStockInventario(),
                producto.getEstado(),
                producto.getStockMinimo(),
                producto.getTipoPermanencia()
        };
    }

    @Override
    protected void cargarFormulario(Producto producto) {
        codigoField.setText(producto.getCodigo());
        descripcionField.setText(producto.getDescripcion());
        precioField.setText(Double.toString(producto.getPrecio()));
        stockField.setText(Integer.toString(producto.getStockInventario()));
        seleccionarEstado(producto.getEstado());
        stockMinimoField.setText(Integer.toString(producto.getStockMinimo()));
        tipoPermanenciaCombo.setSelectedItem(producto.getTipoPermanencia());
    }

    @Override
    protected Producto leerFormulario(int id) {
        return productoService.desdeFormulario(id, codigoField.getText(), precioField.getText(),
                stockField.getText(), descripcionField.getText(),
                (String) estadoCombo.getSelectedItem(), stockMinimoField.getText(),
                (String) tipoPermanenciaCombo.getSelectedItem());
    }

    // Bloque de selección que mantiene visible el estado guardado, incluso si es un valor antiguo.
    private void seleccionarEstado(String valor) {
        if (valor == null) {
            estadoCombo.setSelectedItem("Disponible");
            return;
        }
        for (int i = 0; i < estadoCombo.getItemCount(); i++) {
            if (estadoCombo.getItemAt(i).equalsIgnoreCase(valor)) {
                estadoCombo.setSelectedIndex(i);
                return;
            }
        }
        estadoCombo.addItem(valor);
        estadoCombo.setSelectedItem(valor);
    }

    @Override
    protected void insertar(Producto producto) throws Exception {
        if (productoService.crear(producto) <= 0) throw new IllegalStateException("La base de datos no insertó el producto.");
    }

    @Override
    protected boolean persistirActualizacion(Producto producto) throws Exception {
        return productoService.actualizar(producto);
    }

    @Override
    protected boolean eliminarRegistro(int id) throws Exception {
        return productoService.eliminar(id);
    }

    @Override
    protected int obtenerId(Producto producto) {
        return producto.getIdProducto();
    }

    @Override
    protected void limpiarCampos() {
        codigoField.setText("");
        precioField.setText("");
        stockField.setText("0");
        descripcionField.setText("");
        estadoCombo.setSelectedItem("Disponible");
        stockMinimoField.setText("");
        tipoPermanenciaCombo.setSelectedItem(Producto.IMPERECEDERO);
        codigoField.requestFocusInWindow();
    }
}
