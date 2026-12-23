package ar.encomunidad.web;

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

    static ErrorDeConsulta sedeSinCoordenadas(String nombre) {
        return new ErrorDeConsulta(HttpStatus.UNPROCESSABLE_CONTENT, "sede-sin-coordenadas", "Sede sin coordenadas",
                "No se puede medir un radio desde \"" + nombre + "\": su sede no tiene coordenadas confirmadas. "
                        + "Probá con el alcance por localidad.");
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
