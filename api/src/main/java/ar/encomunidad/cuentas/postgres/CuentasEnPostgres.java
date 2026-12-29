package ar.encomunidad.cuentas.postgres;

import ar.encomunidad.cuentas.Clave;
import ar.encomunidad.cuentas.Correo;
import ar.encomunidad.cuentas.CuentaRechazada;
import ar.encomunidad.cuentas.CuentaRechazada.Motivo;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class CuentasEnPostgres implements Cuentas {

    private final EntityManager base;
    private final PasswordEncoder hash;
    /** Se compara cuando el correo no existe, para que la respuesta tarde lo mismo. */
    private final String hashDeNadie;

    CuentasEnPostgres(EntityManager base, PasswordEncoder hash) {
        this.base = base;
        this.hash = hash;
        this.hashDeNadie = hash.encode(Clave.temporal());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Usuario> todas() {
        return base.createQuery("select u from FilaUsuario u order by u.correo", FilaUsuario.class)
                .getResultStream().map(FilaUsuario::aUsuario).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Usuario> porId(UUID id) {
        return Optional.ofNullable(base.find(FilaUsuario.class, id)).map(FilaUsuario::aUsuario);
    }

    /** Sin transacción: comparar la clave es lento a propósito y no tiene que retener una conexión. */
    @Override
    public Optional<Usuario> ingresar(String correo, String clave) {
        Optional<FilaUsuario> fila = Correo.normalizar(correo).flatMap(this::porCorreo);
        boolean coincide = hash.matches(clave == null ? "" : clave, fila.map(f -> f.clave).orElse(hashDeNadie));
        return fila.filter(f -> coincide && f.activo).map(FilaUsuario::aUsuario);
    }

    @Override
    @Transactional
    public Resultado crear(String correo, Rol rol, Optional<UUID> institucion) {
        String temporal = Clave.temporal();
        return new Resultado(guardar(correo, temporal, rol, institucion), Optional.of(temporal));
    }

    /** También la usa la primera cuenta, que elige su clave. En los dos casos es temporal. */
    Usuario guardar(String correo, String clave, Rol rol, Optional<UUID> institucion) {
        String normalizado = Correo.normalizar(correo).orElseThrow(() -> new CuentaRechazada(Motivo.CORREO_INVALIDO));
        if (!Clave.esValida(clave)) {
            throw new CuentaRechazada(Motivo.CLAVE_INVALIDA);
        }
        UUID id = UUID.randomUUID();
        // Dos altas simultáneas con el mismo correo: la segunda no inserta nada, en lugar de fallar en la base.
        int creadas = base.createNativeQuery("""
                insert into usuario (id, correo, clave, clave_temporal, rol, activo, institucion)
                values (:id, :correo, :clave, true, :rol, true, cast(:institucion as uuid))
                on conflict (correo) do nothing""")
                .setParameter("id", id)
                .setParameter("correo", normalizado)
                .setParameter("clave", hash.encode(clave))
                .setParameter("rol", rol.name())
                .setParameter("institucion", institucion.map(UUID::toString).orElse(null))
                .executeUpdate();
        if (creadas == 0) {
            throw new CuentaRechazada(Motivo.CORREO_REPETIDO);
        }
        return new Usuario(id, normalizado, rol, true, true, institucion);
    }

    @Override
    @Transactional
    public Resultado modificar(UUID id, UnaryOperator<Usuario> cambio, boolean generarClave) {
        // Bloquea a todas las administraciones, siempre en el mismo orden y antes de leer: si dos se quitan el rol a la
        // vez, la segunda espera y ve lo que hizo la primera.
        List<UUID> administraciones = base.createQuery("""
                select u from FilaUsuario u where u.activo and u.rol = :rol order by u.id""", FilaUsuario.class)
                .setParameter("rol", Rol.ADMINISTRACION)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultStream().map(u -> u.id).toList();
        FilaUsuario fila = bloquear(id);
        Usuario antes = fila.aUsuario();
        Usuario nuevo = cambio.apply(antes);
        if (antes.administra() && !nuevo.administra() && administraciones.size() == 1) {
            throw new CuentaRechazada(Motivo.ULTIMA_ADMINISTRACION);
        }
        fila.rol = nuevo.rol();
        fila.activo = nuevo.activo();
        fila.institucion = nuevo.institucion().orElse(null);
        Optional<String> temporal = generarClave ? Optional.of(Clave.temporal()) : Optional.empty();
        temporal.ifPresent(clave -> {
            fila.clave = hash.encode(clave);
            fila.claveTemporal = true;
        });
        if (generarClave || antes.rol() != nuevo.rol() || antes.activo() != nuevo.activo()) {
            cerrarSesiones(id, "");
        }
        return new Resultado(fila.aUsuario(), temporal);
    }

    @Override
    @Transactional
    public Usuario cambiarClave(UUID id, String actual, String nueva, String sesion) {
        FilaUsuario fila = bloquear(id);
        if (!hash.matches(actual == null ? "" : actual, fila.clave)) {
            throw new CuentaRechazada(Motivo.CLAVE_ACTUAL_INCORRECTA);
        }
        if (!Clave.esValida(nueva)) {
            throw new CuentaRechazada(Motivo.CLAVE_INVALIDA);
        }
        if (nueva.equals(actual)) {
            throw new CuentaRechazada(Motivo.CLAVE_REPETIDA);
        }
        fila.clave = hash.encode(nueva);
        fila.claveTemporal = false;
        cerrarSesiones(id, sesion);
        return fila.aUsuario();
    }

    /** En la misma transacción que el cambio: o pasan las dos cosas o ninguna. */
    private void cerrarSesiones(UUID usuario, String menos) {
        base.createNativeQuery("delete from spring_session where principal_name = :usuario and session_id <> :menos")
                .setParameter("usuario", usuario.toString())
                .setParameter("menos", menos)
                .executeUpdate();
    }

    private FilaUsuario bloquear(UUID id) {
        FilaUsuario fila = base.find(FilaUsuario.class, id, LockModeType.PESSIMISTIC_WRITE);
        if (fila == null) {
            throw new CuentaRechazada(Motivo.CUENTA_INEXISTENTE);
        }
        return fila;
    }

    private Optional<FilaUsuario> porCorreo(String correo) {
        return base.createQuery("select u from FilaUsuario u where u.correo = :correo", FilaUsuario.class)
                .setParameter("correo", correo)
                .getResultList().stream().findFirst();
    }
}
