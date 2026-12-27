// Palabras que pueden aparecer en un contacto o en un texto sin identificar a nadie.
// No agregar nombres ni apellidos: una palabra de esta lista deja de proteger.

// Áreas, cargos y tipos de sede. Se admiten en los contactos y en la parte local de un correo.
const INSTITUCIONAL = `
administracion area articulacion asociacion ayuda biblioteca bomberos casa cape cef centro cic club comedor comisaria
comunicacion comunidad comunitaria comunitario conmutador consejo consultas contacto coordinacion cultura cultural defensa
defensoria delegacion departamento deportes deportivo derechos desarrollo direccion directorio educacion emergencias
envion equipo escuela escuelas fijo fines formacion fomento fundacion genero gestion guardia hospital infancia info informacion
informes inscripcion inscripciones inspeccion instituto institucion institucional integral interno internos jardin jefatura
juventud legales linea local mayores mediacion merendero mesa mujer municipal municipalidad municipio ninez niñez oficina
orientacion orquesta patrulla policia popular prensa preceptoria primaria proteccion publica publico recepcion recreacion
salita salud same sala secretaria secundaria sede seguridad servicio servicios social sociales sociedad subsecretaria
tecnica telefono telefonos territorial turnos unidad vicedireccion
`;

const CONECTORES = 'a al con de del e el en int la las lo los n o para por sin su tel u y';

// Solo para textos: además de lo anterior, se admiten con mayúscula al comienzo de una oración o en un título.
const TEXTO = `
abierta abierto abre acompañamiento acceso actividad actividades actualizado actualizar actualmente adolescencia
adolescentes adultos ajedrez alfabetizacion alimentacion alimentos ambulancia antecedente apoyo aproximada arte artes
asesoramiento asiste asistencia atencion atiende atienden barrial barrio basquet beneficiarios boxeo brinda buenos aires
cada capacitacion capacitaciones ceramica clases cobertura comparte comunitarias confirmar constatar consultar consulta
contraturno coordenada coordenadas coro corte costura cotejar cotejo cuenta cursos cumple danza danzas dato datos deporte
desde destinada destinado dia dias dicta direcciones distrital distrito documento domicilio domingo domingos educativa
educativo educativas efector ellas ellos encuentro ensayos entrega es escolar escolares espacio estan este esta estatal
expresion familias feria ferias figura folklore fuente funciona funcionan futbol futsal gimnasia gratuita gratuito
gratuitas gratuitos grupo guitarra hasta hay hockey horario horarios huerta idiomas incluye informado informada ingles
instituciones jornada jovenes jueves judo juegos karate lectura localidad localizacion lugar lunes manualidades mapa martes
merienda meriendas miercoles modalidad musica natacion niñas niños ninguna no nivel nocturno objetivo ofrece organiza
organizacion organizaciones otra otras otro otros ollas participacion participan partido patin pendiente percusion
personas pintura plastica poblacion posible prestacion prestaciones programa propuesta propuestas provincia provincial
publicada publicado punto realiza realizan recreativo recreativas recibe recursero red referencia registro registrada registrado requiere
revisar revision roperito ropero sabado sabados se sector segun semana servicio si solo solicita son sostiene
talleres taller teatro tejido temporal todas todos trabaja trabajan turno turnos ubicacion ubicada ubicado un una
vecinal verano verificar viernes vigencia virtual visita visitas voley yoga zona zumba
enero febrero marzo abril mayo junio julio agosto septiembre setiembre octubre noviembre diciembre
csc cue ign pba dge anses pami plan fines ruta km sum tic
abordaje activando adolescencias altura ambiente asistentes avenida bibliotecas certificado chequear clinica conservar consorcio
consultorios contactos cooperativa cud dependencia destacamento dgcye diegep diferencia digital discapacidad dispositivos
diversidad ecografia edad electrocardiograma enfermeria entidad eoe espacios estacion estrategias evangelica externos falta
flyer fonoaudiologia fortalecimiento generalista ginecologia gps humano identidad identificada iglesia impactar incluirse
incorporado industrial infancias infantil isfd juegoteca juvenil laboratorio mapcarta materno medico mujeres nacional numeraciones
nutricion obstetricia odontologia odontopediatria oficios olla openstreetmap organizada parque pediatria pediatrico politicas
polideportivo protagonismo psicologia psicopedagogia psiquiatria puericultura responsabilidad revinculacion sedronar sexual
sistema tarea terminacion trabajo transcripto udi unico usuario vacunacion vinculacion waze
`;

const lista = t => t.trim().split(/\s+/);
module.exports = { INSTITUCIONAL: lista(INSTITUCIONAL), CONECTORES: lista(CONECTORES), TEXTO: lista(TEXTO) };
