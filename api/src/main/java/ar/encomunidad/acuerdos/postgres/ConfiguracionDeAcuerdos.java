package ar.encomunidad.acuerdos.postgres;

import ar.encomunidad.acuerdos.Acuerdos;
import ar.encomunidad.acuerdos.GestionDeAcuerdos;
import ar.encomunidad.acuerdos.Transaccion;
import ar.encomunidad.auditoria.HistorialDeAcuerdos;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.directorio.Directorio;
import java.time.Clock;
import java.time.ZoneId;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
class ConfiguracionDeAcuerdos {

    /** El día es el de Pilar, aunque el servidor esté en otra zona horaria. */
    private static final Clock RELOJ = Clock.system(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Bean
    GestionDeAcuerdos gestionDeAcuerdos(Acuerdos acuerdos, Directorio directorio, Cuentas cuentas,
            HistorialDeAcuerdos historial, TransactionTemplate transaccion) {
        return new GestionDeAcuerdos(acuerdos, directorio, cuentas, historial, new Transaccion() {
            @Override
            public <T> T ejecutar(Supplier<T> pasos) {
                return transaccion.execute(estado -> pasos.get());
            }
        }, RELOJ);
    }
}
