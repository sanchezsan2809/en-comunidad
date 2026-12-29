package ar.encomunidad.cuentas.postgres;

import ar.encomunidad.cuentas.Clave;
import ar.encomunidad.cuentas.CuentaRechazada;
import ar.encomunidad.cuentas.Rol;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Crea la primera cuenta de administración, solo si no hay ninguna. No hay credenciales por defecto: sin las variables,
 * la consulta funciona igual. La clave es temporal porque queda escrita en la configuración.
 */
@Component
class PrimeraCuenta implements SmartInitializingSingleton {

    private static final Logger LOG = LoggerFactory.getLogger(PrimeraCuenta.class);

    private final CuentasEnPostgres cuentas;
    private final TransactionTemplate transaccion;
    private final String correo;
    private final String clave;

    PrimeraCuenta(CuentasEnPostgres cuentas, TransactionTemplate transaccion,
            @Value("${encomunidad.admin.correo}") String correo, @Value("${encomunidad.admin.clave}") String clave) {
        this.cuentas = cuentas;
        this.transaccion = transaccion;
        this.correo = correo;
        this.clave = clave;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (!cuentas.todas().isEmpty()) {
            return;
        }
        if (correo.isBlank() && clave.isBlank()) {
            LOG.warn("Todavía no hay cuentas: se puede consultar, pero no ingresar. Para crear la primera, de administración, "
                    + "arrancá con ENCOMUNIDAD_ADMIN_CORREO y ENCOMUNIDAD_ADMIN_CLAVE");
            return;
        }
        if (correo.isBlank() || clave.isBlank()) {
            throw new PrimeraCuentaInvalida("falta " + (correo.isBlank() ? "ENCOMUNIDAD_ADMIN_CORREO" : "ENCOMUNIDAD_ADMIN_CLAVE")
                    + ".");
        }
        try {
            transaccion.executeWithoutResult(t -> cuentas.guardar(correo, clave, Rol.ADMINISTRACION, Optional.empty()));
        } catch (CuentaRechazada e) {
            throw new PrimeraCuentaInvalida(switch (e.motivo()) {
                case CORREO_INVALIDO -> "ENCOMUNIDAD_ADMIN_CORREO no parece un correo.";
                case CLAVE_INVALIDA -> "ENCOMUNIDAD_ADMIN_CLAVE tiene que tener al menos " + Clave.MINIMO
                        + " caracteres y no más de 72 bytes.";
                default -> "la cuenta ya existe.";
            });
        }
        LOG.info("Se creó la primera cuenta de administración. Al ingresar hay que cambiar su clave");
    }
}
