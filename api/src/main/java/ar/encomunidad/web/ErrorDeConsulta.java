package ar.encomunidad.web;

import ar.encomunidad.acuerdos.AcuerdoRechazado;
import ar.encomunidad.cuentas.Clave;
import ar.encomunidad.cuentas.CuentaRechazada;
import ar.encomunidad.propuestas.PropuestaRechazada;
import ar.encomunidad.recorridos.RecorridoRechazado;
import org.springframework.http.HttpStatus;

/** Error que puede resolver quien consulta. El código es parte del contrato: la web lo usa para decidir qué mostrar. */
final class ErrorDeConsulta extends RuntimeException {

    private final HttpStatus estado;
    private final String codigo;
    private final String titulo;

    private ErrorDeConsulta(HttpStatus estado, String codigo, String titulo, String detalle) {
        super(detalle);
        this.estado = estado;
        this.codigo = codigo;
        this.titulo = titulo;
    }

    static ErrorDeConsulta parametroInvalido(String parametro, String detalle) {
        return new ErrorDeConsulta(HttpStatus.BAD_REQUEST, "parametro-invalido", "Parámetro inválido",
                "Parámetro \"" + parametro + "\": " + detalle);
    }

    static ErrorDeConsulta institucionInexistente(String id) {
        return new ErrorDeConsulta(HttpStatus.NOT_FOUND, "institucion-inexistente", "Institución inexistente",
                "No hay ninguna institución con el id \"" + id + "\".");
    }

    /** No repite el id: diría desde qué escuela se consultó una situación (ADR 12). */
    static ErrorDeConsulta escuelaInexistente() {
        return new ErrorDeConsulta(HttpStatus.NOT_FOUND, "institucion-inexistente", "Institución inexistente",
                "La escuela elegida no está en el directorio.");
    }

    /** El mismo para uno que no existe y para un borrador que no se puede ver. */
    static ErrorDeConsulta recorridoInexistente() {
        return new ErrorDeConsulta(HttpStatus.NOT_FOUND, "recorrido-inexistente", "Recorrido inexistente",
                "No hay un recorrido publicado para lo que elegiste.");
    }

    static ErrorDeConsulta sedeSinCoordenadas(String nombre) {
        return new ErrorDeConsulta(HttpStatus.UNPROCESSABLE_CONTENT, "sede-sin-coordenadas", "Sede sin coordenadas",
                "No se puede medir un radio desde \"" + nombre + "\": su sede no tiene coordenadas confirmadas. "
                        + "Probá con el alcance por localidad.");
    }

    static ErrorDeConsulta ingresoIncorrecto() {
        return new ErrorDeConsulta(HttpStatus.UNAUTHORIZED, "ingreso-incorrecto", "Ingreso incorrecto",
                "El correo o la clave no son correctos, o la cuenta está desactivada.");
    }

    static ErrorDeConsulta datoInvalido(String detalle) {
        return new ErrorDeConsulta(HttpStatus.BAD_REQUEST, "dato-invalido", "Dato inválido", detalle);
    }

    static ErrorDeConsulta de(CuentaRechazada e) {
        return switch (e.motivo()) {
            case CORREO_INVALIDO -> datoInvalido("Eso no parece un correo.");
            case CLAVE_INVALIDA -> datoInvalido("La clave nueva tiene que tener al menos " + Clave.MINIMO
                    + " caracteres, y no más de 72.");
            case CLAVE_REPETIDA -> datoInvalido("La clave nueva tiene que ser distinta de la actual.");
            case CLAVE_ACTUAL_INCORRECTA -> new ErrorDeConsulta(HttpStatus.BAD_REQUEST, "clave-actual-incorrecta",
                    "Clave actual incorrecta", "La clave actual no es correcta.");
            case CORREO_REPETIDO -> new ErrorDeConsulta(HttpStatus.CONFLICT, "correo-repetido", "Correo repetido",
                    "Ya hay una cuenta con ese correo.");
            case CUENTA_INEXISTENTE -> new ErrorDeConsulta(HttpStatus.NOT_FOUND, "cuenta-inexistente",
                    "Cuenta inexistente", "Esa cuenta no existe.");
            case ULTIMA_ADMINISTRACION -> new ErrorDeConsulta(HttpStatus.CONFLICT, "ultima-administracion",
                    "Última administración", "Es la única cuenta de administración activa. Antes, dale ese rol a otra.");
        };
    }

    static ErrorDeConsulta de(PropuestaRechazada e) {
        String detalle = e.getMessage();
        return switch (e.motivo()) {
            case INVALIDA -> datoInvalido(detalle);
            case INEXISTENTE -> new ErrorDeConsulta(HttpStatus.NOT_FOUND, "propuesta-inexistente", "Propuesta inexistente",
                    detalle);
            case SIN_PEDIDO -> new ErrorDeConsulta(HttpStatus.CONFLICT, "sin-datos-pedidos", "Sin datos pedidos", detalle);
            case MODIFICADA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "propuesta-modificada", "Propuesta modificada", detalle);
            case DATO_MODIFICADO -> new ErrorDeConsulta(HttpStatus.CONFLICT, "dato-modificado", "Dato modificado", detalle);
            case TRANSICION -> new ErrorDeConsulta(HttpStatus.CONFLICT, "transicion-invalida", "Paso no permitido", detalle);
            case PROPIA -> new ErrorDeConsulta(HttpStatus.FORBIDDEN, "propuesta-propia", "Propuesta propia", detalle);
            case AVISO_REPETIDO -> new ErrorDeConsulta(HttpStatus.CONFLICT, "aviso-repetido", "Aviso repetido", detalle);
        };
    }

    static ErrorDeConsulta de(AcuerdoRechazado e) {
        String detalle = e.getMessage();
        return switch (e.motivo()) {
            case INVALIDO -> datoInvalido(detalle);
            case INEXISTENTE -> new ErrorDeConsulta(HttpStatus.NOT_FOUND, "acuerdo-inexistente", "Acuerdo inexistente", detalle);
            case SIN_PERMISO -> new ErrorDeConsulta(HttpStatus.FORBIDDEN, "sin-permiso", "Sin permiso", detalle);
            case VERSION_RESUELTA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "version-resuelta", "Versión ya resuelta", detalle);
            case VERSION_VENCIDA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "version-vencida", "Versión vencida", detalle);
            case VERSION_ABIERTA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "version-abierta", "Hay un cambio pendiente", detalle);
            case CONFORMIDAD_REPETIDA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "conformidad-repetida", "Conformidad repetida",
                    detalle);
            case DE_BAJA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "acuerdo-de-baja", "Acuerdo dado de baja", detalle);
        };
    }

    static ErrorDeConsulta de(RecorridoRechazado e) {
        String detalle = e.getMessage();
        return switch (e.motivo()) {
            case INVALIDO -> datoInvalido(detalle);
            case INEXISTENTE -> new ErrorDeConsulta(HttpStatus.NOT_FOUND, "version-inexistente", "Versión inexistente", detalle);
            case EDICION_VENCIDA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "edicion-vencida", "Borrador modificado", detalle);
            case PUBLICACION_VENCIDA -> new ErrorDeConsulta(HttpStatus.CONFLICT, "publicacion-vencida",
                    "Cambió la versión publicada", detalle);
            case NO_ES_BORRADOR -> new ErrorDeConsulta(HttpStatus.CONFLICT, "no-es-borrador", "Ya no es un borrador", detalle);
            case NO_ESTA_PUBLICADO -> new ErrorDeConsulta(HttpStatus.CONFLICT, "no-esta-publicado", "No está publicada", detalle);
            case BORRADOR_ANTERIOR -> new ErrorDeConsulta(HttpStatus.CONFLICT, "borrador-anterior", "Hay una versión más nueva",
                    detalle);
        };
    }

    HttpStatus estado() {
        return estado;
    }

    String codigo() {
        return codigo;
    }

    String titulo() {
        return titulo;
    }
}
