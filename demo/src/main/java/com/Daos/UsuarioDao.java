package com.Daos;

import com.Connection.ConexionDatabase;
import com.model.Rol;
import com.model.Usuario;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Acceso a usuarios habilitados en la base de datos. */
public class UsuarioDao {
    private static final String FORMATO_HASH = "$pbkdf2-sha256$";
    private static final int ITERACIONES = 210_000;
    private static final int TAMANO_HASH_BITS = 256;
    private static final int TAMANO_SALT_BYTES = 16;
    private static final int MAX_INTENTOS = 5;
    private static final SecureRandom ALEATORIO = new SecureRandom();

    public static final class ResultadoAutenticacion {
        private final Usuario usuario;
        private final String mensaje;

        private ResultadoAutenticacion(Usuario usuario, String mensaje) {
            this.usuario = usuario;
            this.mensaje = mensaje;
        }

        public Usuario getUsuario() {
            return usuario;
        }

        public String getMensaje() {
            return mensaje;
        }
    }

    /** Registra una cuenta nueva con un rol de operación no administrativo. */
    public void registrar(String nombre, String apellido, String correo, char[] clave) throws SQLException {
        if (nombre == null || nombre.isBlank() || apellido == null || apellido.isBlank()
                || correo == null || correo.isBlank() || clave == null || clave.length < 8) {
            throw new IllegalArgumentException("Completa todos los campos y usa una contraseña de al menos 8 caracteres.");
        }

        char[] claveTemporal = Arrays.copyOf(clave, clave.length);
        String hash;
        try {
            hash = hashClave(claveTemporal);
        } finally {
            Arrays.fill(claveTemporal, '\0');
        }

        String sqlRol = "SELECT \"Id_Rol\" FROM public.\"ROLES\" "
                + "WHERE UPPER(BTRIM(COALESCE(\"Estado\", ''))) = 'ACTIVO' "
                + "AND LOWER(BTRIM(\"Nombre\")) IN ('usuario', 'empleado', 'almacenista', 'auxiliar', 'operador') "
                + "ORDER BY CASE LOWER(BTRIM(\"Nombre\")) WHEN 'usuario' THEN 1 WHEN 'empleado' THEN 2 "
                + "WHEN 'almacenista' THEN 3 WHEN 'auxiliar' THEN 4 ELSE 5 END, \"Id_Rol\" LIMIT 1";
        String sqlDuplicado = "SELECT 1 FROM public.\"USUARIO\" WHERE LOWER(BTRIM(\"Correo\")) = LOWER(BTRIM(?))";
        String sqlInsertar = "INSERT INTO public.\"USUARIO\" "
                + "(\"Nombre\", \"Apellido\", \"Correo\", \"Contraseña\", \"Id_Rol\", \"Estado\") "
                + "VALUES (?, ?, ?, ?, ?, 'Activo')";
        try (Connection conexion = ConexionDatabase.conectar()) {
            int idRol;
            try (PreparedStatement consulta = conexion.prepareStatement(sqlRol);
                 ResultSet resultado = consulta.executeQuery()) {
                if (!resultado.next()) {
                    throw new SQLException("No existe un rol activo de usuario/empleado para asignar las cuentas nuevas.");
                }
                idRol = resultado.getInt("Id_Rol");
            }
            try (PreparedStatement consulta = conexion.prepareStatement(sqlDuplicado)) {
                consulta.setString(1, correo.trim());
                try (ResultSet resultado = consulta.executeQuery()) {
                    if (resultado.next()) throw new SQLException("Ya existe una cuenta registrada con ese correo.");
                }
            }
            try (PreparedStatement consulta = conexion.prepareStatement(sqlInsertar)) {
                consulta.setString(1, nombre.trim());
                consulta.setString(2, apellido.trim());
                consulta.setString(3, correo.trim());
                consulta.setString(4, hash);
                consulta.setInt(5, idRol);
                consulta.executeUpdate();
            }
        }
    }

    /** Autentica por correo, ya que la tabla USUARIO no tiene campo username. */
    public ResultadoAutenticacion autenticar(String correo, char[] clave) throws SQLException {
        if (correo == null || correo.isBlank() || clave == null || clave.length == 0) {
            return new ResultadoAutenticacion(null,
                    "Correo o contraseña incorrectos, o la cuenta está inactiva.");
        }
        String sql = "SELECT u.\"Id_Usuario\", u.\"Nombre\", u.\"Apellido\", u.\"Correo\", "
                + "u.\"Contraseña\", u.\"Id_Rol\", u.\"intentos_fallidos\", u.\"bloqueado_hasta\", "
                + "r.\"Nombre\" AS \"Nombre_Rol\", "
                + "COALESCE(NULLIF(BTRIM(r.\"Descripcion\"), ''), r.\"Nombre\") AS \"Etiqueta_Rol\" "
                + "FROM public.\"USUARIO\" u JOIN public.\"ROLES\" r ON r.\"Id_Rol\" = u.\"Id_Rol\" "
                + "WHERE LOWER(BTRIM(u.\"Correo\")) = LOWER(BTRIM(?)) "
                + "AND UPPER(COALESCE(NULLIF(BTRIM(u.\"Estado\"), ''), 'ACTIVO')) "
                + "IN ('ACTIVO', 'ACTIVA', 'ACTIVE', 'HABILITADO', 'HABILITADA') "
                + "AND UPPER(COALESCE(NULLIF(BTRIM(r.\"Estado\"), ''), 'ACTIVO')) "
                + "IN ('ACTIVO', 'ACTIVA', 'ACTIVE', 'HABILITADO', 'HABILITADA') "
                + "FOR UPDATE OF u";
        try (Connection conexion = ConexionDatabase.conectar()) {
            conexion.setAutoCommit(false);
            try {
                int idUsuario;
                String nombre;
                String apellido;
                String correoUsuario;
                String claveGuardada;
                int intentosFallidos;
                OffsetDateTime bloqueadoHasta;
                int idRol;
                String nombreRol;
                try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
                    consulta.setString(1, correo.trim());
                    try (ResultSet resultado = consulta.executeQuery()) {
                        if (!resultado.next()) {
                            conexion.commit();
                            return new ResultadoAutenticacion(null,
                                    "Correo o contraseña incorrectos, o la cuenta está inactiva.");
                        }
                        idUsuario = resultado.getInt("Id_Usuario");
                        nombre = resultado.getString("Nombre");
                        apellido = resultado.getString("Apellido");
                        correoUsuario = resultado.getString("Correo");
                        claveGuardada = resultado.getString("Contraseña");
                        intentosFallidos = resultado.getInt("intentos_fallidos");
                        bloqueadoHasta = resultado.getObject("bloqueado_hasta", OffsetDateTime.class);
                        idRol = resultado.getInt("Id_Rol");
                        nombreRol = resultado.getString("Nombre_Rol");
                    }
                }

                OffsetDateTime ahora = OffsetDateTime.now();
                if (bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora)) {
                    long segundosRestantes = Duration.between(ahora, bloqueadoHasta).getSeconds();
                    long minutosRestantes = Math.max(1, (segundosRestantes + 59) / 60);
                    conexion.commit();
                    return new ResultadoAutenticacion(null,
                            "Cuenta bloqueada por seguridad. Intenta nuevamente en "
                                    + minutosRestantes + " minuto(s).");
                }

                if (!coincideClave(claveGuardada, clave)) {
                    int baseIntentos = bloqueadoHasta != null && !bloqueadoHasta.isAfter(ahora)
                            ? 0 : intentosFallidos;
                    int nuevosIntentos = baseIntentos + 1;
                    if (nuevosIntentos < MAX_INTENTOS) {
                        String actualizarIntentos = "UPDATE public.\"USUARIO\" "
                                + "SET \"intentos_fallidos\" = ? WHERE \"Id_Usuario\" = ?";
                        try (PreparedStatement actualizacion = conexion.prepareStatement(actualizarIntentos)) {
                            actualizacion.setInt(1, nuevosIntentos);
                            actualizacion.setInt(2, idUsuario);
                            actualizacion.executeUpdate();
                        }
                        conexion.commit();
                        return new ResultadoAutenticacion(null,
                                "Contraseña incorrecta. Te quedan " + (MAX_INTENTOS - nuevosIntentos)
                                        + " intento(s) antes del bloqueo.");
                    }

                    String bloquearCuenta = "UPDATE public.\"USUARIO\" SET \"intentos_fallidos\" = ?, "
                            + "\"bloqueado_hasta\" = NOW() + INTERVAL '15 minutes' "
                            + "WHERE \"Id_Usuario\" = ?";
                    try (PreparedStatement actualizacion = conexion.prepareStatement(bloquearCuenta)) {
                        actualizacion.setInt(1, MAX_INTENTOS);
                        actualizacion.setInt(2, idUsuario);
                        actualizacion.executeUpdate();
                    }
                    conexion.commit();
                    return new ResultadoAutenticacion(null,
                            "Has superado los 5 intentos permitidos. Cuenta bloqueada durante 15 minutos.");
                }

                String restablecerIntentos = "UPDATE public.\"USUARIO\" SET "
                        + "\"intentos_fallidos\" = 0, \"bloqueado_hasta\" = NULL "
                        + "WHERE \"Id_Usuario\" = ?";
                try (PreparedStatement actualizacion = conexion.prepareStatement(restablecerIntentos)) {
                    actualizacion.setInt(1, idUsuario);
                    actualizacion.executeUpdate();
                }
                if (claveGuardada != null && !claveGuardada.startsWith(FORMATO_HASH)) {
                    actualizarHash(conexion, idUsuario, clave);
                }

                Usuario usuario = new Usuario();
                usuario.setIdUsuario(idUsuario);
                usuario.setNombre(nombre);
                usuario.setApellido(apellido);
                usuario.setCorreo(correoUsuario);
                usuario.setUsername(correoUsuario);
                Rol rol = new Rol();
                rol.setIdRol(idRol);
                // Las reglas de acceso se comparan con el nombre canónico del rol.
                rol.setNombre(nombreRol);
                usuario.setRol(rol);
                conexion.commit();
                return new ResultadoAutenticacion(usuario, null);
            } catch (SQLException | RuntimeException error) {
                try {
                    conexion.rollback();
                } catch (SQLException errorRollback) {
                    error.addSuppressed(errorRollback);
                }
                throw error;
            }
        }
    }

    private boolean coincideClave(String guardada, char[] ingresada) {
        if (guardada == null) return false;
        if (guardada.startsWith(FORMATO_HASH)) return verificarHash(guardada, ingresada);
        byte[] entrada = new String(ingresada).getBytes(StandardCharsets.UTF_8);
        byte[] valorGuardado = guardada.getBytes(StandardCharsets.UTF_8);
        if (MessageDigest.isEqual(valorGuardado, entrada)) return true;

        // Acepta contraseñas SHA-256 hexadecimales si alguna cuenta existente usa ese formato.
        if (guardada.matches("(?i)[0-9a-f]{64}")) {
            try {
                byte[] hash = MessageDigest.getInstance("SHA-256").digest(entrada);
                return MessageDigest.isEqual(guardada.toLowerCase().getBytes(StandardCharsets.US_ASCII),
                        hexadecimal(hash).getBytes(StandardCharsets.US_ASCII));
            } catch (NoSuchAlgorithmException imposible) {
                throw new IllegalStateException("SHA-256 no está disponible en esta instalación.", imposible);
            }
        }

        // Acepta MD5 hexadecimal de cuentas antiguas y las migra a PBKDF2 tras validar el acceso.
        if (guardada.matches("(?i)[0-9a-f]{32}")) {
            try {
                byte[] hash = MessageDigest.getInstance("MD5").digest(entrada);
                return MessageDigest.isEqual(guardada.toLowerCase().getBytes(StandardCharsets.US_ASCII),
                        hexadecimal(hash).getBytes(StandardCharsets.US_ASCII));
            } catch (NoSuchAlgorithmException imposible) {
                throw new IllegalStateException("MD5 no está disponible en esta instalación.", imposible);
            }
        }
        return false;
    }

    private void actualizarHash(Connection conexion, int idUsuario, char[] clave) throws SQLException {
        String sql = "UPDATE public.\"USUARIO\" SET \"Contraseña\" = ? WHERE \"Id_Usuario\" = ?";
        try (PreparedStatement consulta = conexion.prepareStatement(sql)) {
            consulta.setString(1, hashClave(clave));
            consulta.setInt(2, idUsuario);
            consulta.executeUpdate();
        }
    }

    private String hashClave(char[] clave) {
        byte[] salt = new byte[TAMANO_SALT_BYTES];
        ALEATORIO.nextBytes(salt);
        byte[] hash = derivar(clave, salt, ITERACIONES);
        return FORMATO_HASH + ITERACIONES + "$"
                + Base64.getEncoder().withoutPadding().encodeToString(salt) + "$"
                + Base64.getEncoder().withoutPadding().encodeToString(hash);
    }

    private boolean verificarHash(String guardada, char[] ingresada) {
        try {
            String[] partes = guardada.split("\\$", -1);
            if (partes.length != 5 || !"pbkdf2-sha256".equals(partes[1])) return false;
            int iteraciones = Integer.parseInt(partes[2]);
            if (iteraciones < 1 || iteraciones > 2_000_000) return false;
            byte[] salt = Base64.getDecoder().decode(partes[3]);
            byte[] hashEsperado = Base64.getDecoder().decode(partes[4]);
            if (salt.length < 8 || hashEsperado.length == 0) return false;
            return MessageDigest.isEqual(hashEsperado, derivar(ingresada, salt, iteraciones));
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    private byte[] derivar(char[] clave, byte[] salt, int iteraciones) {
        PBEKeySpec spec = new PBEKeySpec(clave, salt, iteraciones, TAMANO_HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("PBKDF2 no está disponible en esta instalación.", error);
        } finally {
            spec.clearPassword();
        }
    }

    private String hexadecimal(byte[] bytes) {
        StringBuilder salida = new StringBuilder(bytes.length * 2);
        for (byte valor : bytes) salida.append(String.format("%02x", valor & 0xff));
        return salida.toString();
    }
}
