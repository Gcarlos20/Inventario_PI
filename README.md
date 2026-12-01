# Configuración de Supabase

La aplicación se conecta a PostgreSQL en Supabase mediante JDBC. La contraseña se lee en este orden:
## Lean esto  antes de de ejecutar otra coosa 
1. Variable de entorno `DB_PASSWORD` (recomendada para despliegues).
2. Propiedad `DB_PASSWORD` del archivo local `demo/config.properties`.
3. Contraseña ingresada durante la sesión desde la ventana de inicio de sesión.

Para desarrollo local, crea `demo/config.properties` con este contenido y reemplaza el valor de ejemplo por la contraseña de la base de datos:

```properties
DB_PASSWORD=REEMPLAZEN_CON_LA_CONTRASENA_DE_SUPABASE_.
```

El archivo está excluido de Git mediante `.gitignore`; no lo compartan ni suban al repositorio. Alternativamente, configura `DB_PASSWORD` en el entorno antes de iniciar la aplicación. En Linux/macOS, desde la carpeta `demo`, puedes ejecutar `export DB_PASSWORD='tu_contraseña'` y luego `mvn package`.

La URL JDBC y el usuario de Supabase se encuentran en `demo/src/main/java/com/Connection/ConexionDatabase.java`. La conexión usa el driver PostgreSQL declarado en `demo/pom.xml`.

Para que el código del producto admita letras y números, ejecuta una sola vez en el SQL Editor de Supabase el script `demo/db/migrations/20261113_codigo_producto_texto.sql`. El cambio conserva los códigos numéricos existentes y transforma la columna `Codigo` a texto.

El módulo de solicitudes de cocina usa las tablas `SOLICITUDES_COCINA` y `DETALLE_SOLICITUD_COCINA` existentes. Ejecuta una sola vez en el SQL Editor de Supabase

El registro de mermas ejecuta el procedimiento `public.registrar_baja_merma` dentro de la transacción existente. Antes de iniciar esta versión, ejecuta una sola vez `demo/db/migrations/20261123_procedimiento_registro_merma.sql` en el SQL Editor de Supabase.

Para permitir dar de baja lotes vencidos que aún conservan unidades, ejecuta también `demo/src/main/resources/sql/20261129_mermas_lotes_vencidos.sql` una sola vez en el SQL Editor de Supabase.

El DAO de productos consulta por ID con la función `public.consultar_producto` y elimina con el procedimiento `public.eliminar_producto`; ejecuta una sola vez `demo/db/migrations/20261123_consulta_eliminacion_productos.sql` en Supabase.

La actualización de productos usa `public.actualizar_producto`; ejecuta una sola vez `demo/db/migrations/20261123_actualizar_producto.sql` en Supabase.

La inserción de productos usa `public.insertar_producto`; ejecuta una sola vez `demo/db/migrations/20261123_insertar_producto.sql` en Supabase.


### Crear y ejecutar el JAR

Se requiere Java 17 o superior y Maven. Desde la carpeta `demo`, genera el ejecutable con:

```bash
mvn clean package
```

El archivo generado es `demo/target/InventarioPI.jar`. Para abrir la aplicación desde la carpeta `demo`, ejecuta:

```bash
java -jar target/InventarioPI.jar
```

El JAR incluye las dependencias de PostgreSQL y PDFBox. Para conectarse a Supabase, configura `DB_PASSWORD` o crea `demo/config.properties` como se explica arriba. El archivo de configuración no debe compartirse ni subirse al repositorio.

En Linux, abre `demo/InventarioPI.desktop` con doble clic para iniciar la aplicación con el icono de ancla. El paquete autocontenido está en `demo/dist/InventarioPI/` e incluye su propio runtime de Java. Si el escritorio pregunta si confías en el lanzador, elige **Permitir ejecutar** o **Confiar e iniciar**. Para reconstruirlo después de cambiar el código, ejecuta `demo/build-linux-app.sh`. Este paquete es para Linux; un `.exe` de Windows debe generarse en Windows.

```mermaid
classDiagram
    namespace Entidades {
        class Usuario {
            -idUsuario: int
            -nombre: String
            -apellido: String
            -documento: String
            -email: String
            -telefono: String
            -estado: String
            -fechaRegistro: Date
            -rol: Rol
            +getIdUsuario() int
            +getNombre() String
            +getRol() Rol
        }
        class Rol {
            -idRol: int
            -nombre: String
            -descripcion: String
            +getIdRol() int
            +getNombre() String
        }
        class Producto {
            -idProducto: int
            -codigo: String
            -nombre: String
            -categoria: String
            -descripcion: String
            -precio: double
            -cantidad: int
            -stockMinimo: int
            -stockMaximo: int
            -proveedorId: Integer
            +getIdProducto() int
            +getCodigo() String
            +getNombre() String
            +getCategoria() String
            +getPrecio() double
            +getCantidad() int
            +getStockMinimo() int
            +getProveedorId() Integer
        }
        class Proveedor {
            -idProveedor: int
            -nombreEmpresa: String
            -nit: String
            -contacto: String
            -telefono: String
            -email: String
            -direccion: String
            +getIdProveedor() int
            +getNombreEmpresa() String
        }
        class Movimiento {
            -idMovimiento: int
            -fechaMovimiento: Date
            -cantidad: int
            -producto: Producto
            -tipoMovimiento: TipoMovimiento
            -usuario: Usuario
            -lote: Lote
            +getIdMovimiento() int
            +getCantidad() int
        }
        class TipoMovimiento {
            -idTipoMovimiento: int
            -nombreMovimiento: String
            -naturaleza: String
            -descripcion: String
        }
        class Lote {
            -idLote: int
            -fechaIngreso: Date
            -fechaVencimiento: Date
            -cantidadInicial: int
            -cantidadActual: int
            -precioUnitario: double
            -producto: Producto
            +getIdLote() int
            +getCantidadActual() int
        }
        class AlertaStock {
            -idAlerta: int
            -tipoAlerta: String
            -mensaje: String
            -nivelPrioridad: String
            -producto: Producto
            +getIdAlerta() int
            +getMensaje() String
        }
        class SolicitudCocina {
            -idSolicitud: int
            -fechaSolicitud: Date
            -estado: String
            -usuario: Usuario
            -detalles: List~DetalleSolicitud~
            +getIdSolicitud() int
            +agregarDetalle(detalle: DetalleSolicitud)
        }
        class DetalleSolicitud {
            -idDetalle: int
            -cantidadSolicitada: int
            -cantidadEntregada: int
            -producto: Producto
        }
        class ConteoFisico {
            -idConteo: int
            -fechaConteo: Date
            -estado: String
            -usuario: Usuario
            -detalles: List~DetalleConteo~
        }
        class DetalleConteo {
            -idDetalleConteo: int
            -stockSistema: int
            -stockReal: int
            -diferencia: int
            -producto: Producto
        }
    }

    namespace AccesoDatos {
        class ConexionBD {
            -conexion: Connection
            +getConexion() Connection
            +desconectar() void
        }
        class ProductoDAO {
            +listarTodos() List~Producto~
            +agregar(p: Producto) boolean
            +actualizar(p: Producto) boolean
            +eliminar(id: int) boolean
            +obtenerPorId(id: int) Producto
        }
        class UsuarioDAO {
            +autenticar(user: String, pass: String) Usuario
            +listar() List~Usuario~
        }
        class MovimientoDAO {
            +registrarMovimiento(m: Movimiento) boolean
            +obtenerHistorial() List~Movimiento~
        }
        class SolicitudCocinaDAO {
            +crearSolicitud(s: SolicitudCocina) boolean
            +actualizarEstado(id: int, estado: String) boolean
        }
    }

    ProductoDAO ..> ConexionBD : conexion
    UsuarioDAO ..> ConexionBD : conexion
    MovimientoDAO ..> ConexionBD : conexion
    SolicitudCocinaDAO ..> ConexionBD : conexion

    ProductoDAO ..> Producto : manipula
    UsuarioDAO ..> Usuario : manipula
    MovimientoDAO ..> Movimiento : manipula
    SolicitudCocinaDAO ..> SolicitudCocina : manipula

    Usuario "1" --> "1" Rol : pertenece_a
    Producto "0..*" --> "0..1" Proveedor : suministrado_por
    Lote "0..*" --> "1" Producto : pertenece_a
    AlertaStock "0..*" --> "1" Producto : notifica
    Movimiento "0..*" --> "1" Producto : afecta
    Movimiento "0..*" --> "1" TipoMovimiento : clasificado_por
    Movimiento "0..*" --> "1" Usuario : registrado_por
    Movimiento "0..*" --> "0..1" Lote : descuenta_de

    SolicitudCocina "1" --> "1" Usuario : solicitada_por
    SolicitudCocina "1" *-- "1..*" DetalleSolicitud : compone
    DetalleSolicitud "0..*" --> "1" Producto : requiere

    ConteoFisico "1" --> "1" Usuario : realizado_por
    ConteoFisico "1" *-- "1..*" DetalleConteo : compone
    DetalleConteo "0..*" --> "1" Producto : audita
    ```
