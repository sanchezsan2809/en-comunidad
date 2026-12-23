package ar.encomunidad.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(name = "Instituciones")
record InstitucionesDto(int total, List<InstitucionDto> instituciones) {
}
