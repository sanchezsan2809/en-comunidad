#!/usr/bin/env node
/**
 * Completa el atributo "decision" de la lista de revisión de En Comunidad.
 *
 *   node decidir-contactos.mjs revision.json                    simula y muestra el resultado
 *   node decidir-contactos.mjs revision.json --escribir         modifica el archivo (deja una copia .bak)
 *
 * CRITERIO
 *   publicar  el dato es de la institución
 *   excluir   el dato es, o parece, de una persona
 *   null      no alcanza la información: lo decide una persona
 *
 * Solo decide teléfonos y correos. Los textos, las direcciones y los usuarios quedan siempre pendientes: ninguna regla
 * distingue con seguridad el nombre de una persona del de una calle, y una decisión "publicar" se impone al filtro
 * del exportador (ADR 11).
 *
 * Nunca cambia una decisión ya tomada. Si el criterio no coincide con ella, lo avisa.
 * En pantalla solo informa cantidades: los valores pueden ser datos de personas.
 */
import { readFileSync, writeFileSync, copyFileSync, existsSync } from "node:fs";
import { pathToFileURL } from "node:url";
import vocabulario from "./vocabulario.cjs";

// ---------------------------------------------------------------- Listas para ajustar

// Características de Pilar y alrededores. Un número de otra zona queda pendiente.
const CARACTERISTICAS = ["11", "220", "230", "237", "348", "2320", "2323", "2325", "3327", "3487"];

const DOMINIOS_OFICIALES = /(^|\.)(gov\.ar|gob\.ar|edu\.ar)$/;

const normalizar = (t) => t.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

// Lo que hace reconocible a una casilla de institución o de área.
const CASILLA_INSTITUCIONAL =
    /caps|hospital|salud|escuela|jardin|primaria|secundaria|tecnica|instituto|colegio|biblioteca|centro|municip|direccion|secretaria|subsecretaria|delegacion|desarrollo|ninez|niñez|familia|mesadeentradas|contacto|consultas|^(info|dnaf|udi|cic|cef|cec|sad)([\d._-]|$)|^(ep|ees|es|eest|ji|ee|ep[bp]|cens)[._-]?\d+/;

// La casilla se publica solo si todas sus partes son conocidas: «nombre.familia» puede ser de una persona.
const PARTES_DE_CASILLA = [...new Set([...vocabulario.INSTITUCIONAL.map(normalizar).filter((p) => p.length > 2),
    ..."caps hospital colegio familia entradas dnaf udi cec sad cens eest ees epb epp ep es ji ee de del y villarosa delviso derqui".split(" ")])];
const CASILLA_COMPLETA = new RegExp(`^(?:${PARTES_DE_CASILLA.join("|")})+$`);
const casillaConocida = (casilla) => CASILLA_COMPLETA.test(normalizar(casilla).replace(/[\d._+-]/g, ""));

// Palabras que pueden acompañar a un teléfono sin nombrar a nadie.
const PALABRAS_COMUNES = new Set(
    ("tel teléfono teléfonos fijo línea conmutador interno secretaría dirección guardia turnos whatsapp administración " +
        "recepción mesa entradas municipio municipalidad provincia ministerio programa dgcye udi caps lunes martes miércoles " +
        "jueves viernes sábado sábados domingo domingos enero febrero marzo abril mayo junio julio agosto septiembre octubre " +
        "noviembre diciembre salud educación desarrollo social niñez adolescencia familia zona barrio ruta km hs").split(" "));

// En un contacto se revisan todas las palabras, también en minúscula.
const DE_CONTACTO = new Set([...vocabulario.INSTITUCIONAL, ...vocabulario.CONECTORES, ...PALABRAS_COMUNES].map(normalizar));

// ---------------------------------------------------------------- Teléfonos

const FIJO = "fijo", CELULAR = "celular", SERVICIO = "servicio", DUDOSO = "dudoso";

/** Clasifica un número argentino. Una línea fija empieza con 4 después de la característica. */
export function clasificarNumero(texto) {
    let d = texto.replace(/\D/g, "");
    if (/^1\d\d$/.test(d) || d === "911") return SERVICIO;
    if (/^0?8[01]0\d{7}$/.test(d)) return SERVICIO;
    if (/^54\d{10,}$/.test(d)) d = d.slice(2);
    if (/^9\d{10}$/.test(d)) return CELULAR;
    d = d.replace(/^0+/, "");
    if (/^15\d{6,8}$/.test(d)) return CELULAR;
    if (d.length === 12 && CARACTERISTICAS.some((c) => d.startsWith(c + "15"))) return CELULAR;
    if (d.length === 10) {
        // Se prueba primero la característica más larga (2320 antes que 230).
        const c = [...CARACTERISTICAS].sort((a, b) => b.length - a.length).find((x) => d.startsWith(x));
        if (!c) return DUDOSO;
        return d[c.length] === "4" ? FIJO : CELULAR;
    }
    if (d.length === 8) return d[0] === "4" ? FIJO : CELULAR; // 11 sin característica
    if (d.length === 7 && d[0] === "4") return FIJO;          // 0230 sin característica
    return DUDOSO;
}

/** Devuelve los tipos de número que hay en el texto y el texto sin esos números. */
function extraerNumeros(texto) {
    const tipos = [];
    const sinInternos = texto.replace(/\bint(?:erno)?s?\.?:?\s*\d{1,5}\b/gi, " ");
    const resto = sinInternos.replace(/[+(]?\d(?:(?!\s[-–]\s)[\d\s().–-])*/g, (tramo) => {
        const digitos = tramo.replace(/\D/g, "");
        if (digitos.length < 3) return tramo;
        // "0230 4000000/0001": un tramo corto después de un número completo es otra línea del mismo.
        if (digitos.length <= 6 && tipos.length > 0) return " ";
        tipos.push(clasificarNumero(tramo));
        return " ";
    });
    return { tipos, resto };
}

// ---------------------------------------------------------------- Correos

const CORREO = /[\w.+-]+@[\w-]+(?:\.[\w-]+)+/g;

export function decidirCorreo(correo) {
    const [casilla, dominio] = correo.toLowerCase().split("@");
    const institucional = CASILLA_INSTITUCIONAL.test(casilla);
    if (DOMINIOS_OFICIALES.test(dominio)) {
        return institucional && casillaConocida(casilla)
            ? ["publicar", "casilla de institución o área en dominio oficial"]
            : [null, "dominio oficial, pero la casilla puede ser de una persona"];
    }
    return institucional
        ? [null, "parece de la institución, pero no usa un dominio oficial"]
        : ["excluir", "correo particular"];
}

// ---------------------------------------------------------------- Decisión

const esContacto = (campo) => !/instagram|domicilio/i.test(campo) && /contact|tel[eé]fono|correo|e-?mail/i.test(campo);

/** Devuelve [decision, razón]. */
export function decidir({ campo, valor }) {
    const texto = String(valor ?? "").trim();
    if (!texto) return [null, "sin valor"];
    if (!esContacto(campo)) return [null, "no es un teléfono ni un correo: lo revisa una persona"];

    const correos = (texto.match(CORREO) ?? []).map(decidirCorreo);
    const { tipos, resto } = extraerNumeros(texto.replace(CORREO, " "));
    const numeros = tipos.map((t) => ({
        [FIJO]: ["publicar", "línea fija"],
        [SERVICIO]: ["publicar", "línea de servicio"],
        [CELULAR]: ["excluir", "celular o número que no es de línea fija"],
        [DUDOSO]: [null, "número incompleto o de otra zona"],
    })[t]);
    const datos = [...correos, ...numeros];

    if (!datos.length) return [null, "no se reconoce un teléfono ni un correo"];
    const dudoso = datos.find(([d]) => d === null);
    if (dudoso) return dudoso;
    if (datos.every(([d]) => d === "excluir")) return datos[0];
    if (datos.some(([d]) => d === "excluir")) return [null, "mezcla un dato publicable con uno a excluir: hay que separarlos"];
    const palabras = resto.match(/\p{L}+/gu) ?? [];
    if (palabras.some((p) => !DE_CONTACTO.has(normalizar(p)))) return [null, "contacto con posible nombre"];
    return datos[0];
}

// ---------------------------------------------------------------- Programa

function main(args) {
    const opciones = args.filter((a) => a.startsWith("--"));
    const rutas = args.filter((a) => !a.startsWith("--"));
    const desconocida = opciones.find((o) => o !== "--escribir");
    if (rutas.length !== 1 || desconocida) {
        if (desconocida) console.error(`Opción desconocida: ${desconocida}`);
        console.error("Uso: node decidir-contactos.mjs <archivo.json> [--escribir]");
        return 2;
    }
    const [ruta] = rutas;

    let original, entradas;
    try {
        original = readFileSync(ruta, "utf8");
        entradas = JSON.parse(original.replace(/^\uFEFF/, ""));
    } catch {
        console.error(`No se pudo leer ${ruta}: revisá que exista y que sea JSON válido`);
        return 1;
    }
    if (!Array.isArray(entradas)) {
        console.error("El archivo tiene que ser una lista de entradas.");
        return 1;
    }

    const total = { publicar: 0, excluir: 0, pendiente: 0, previas: 0 };
    const porCampo = { publicar: {}, excluir: {}, pendiente: {} };
    let diferencias = 0;

    for (const e of entradas) {
        const [decision] = decidir(e);
        if (e.decision != null) {
            total.previas++;
            if (decision && decision !== e.decision) diferencias++;
            continue;
        }
        e.decision = decision;
        total[decision ?? "pendiente"]++;
        const grupo = porCampo[decision ?? "pendiente"];
        grupo[e.campo] = (grupo[e.campo] ?? 0) + 1;
    }

    for (const [k, campos] of Object.entries(porCampo)) {
        if (Object.keys(campos).length) console.log(`\n${k.toUpperCase()}\n${Object.entries(campos).map(([c, n]) => `  ${c}: ${n}`).join("\n")}`);
    }
    if (diferencias) console.log(`\nDecisiones previas que no coinciden con el criterio (no se tocaron): ${diferencias}`);
    console.log(`\nTotal ${entradas.length}: ${total.publicar} publicar, ${total.excluir} excluir, ${total.pendiente} pendientes, ` +
        `${total.previas} ya decididas.`);

    if (!opciones.includes("--escribir")) {
        console.log("Simulación: no se modificó el archivo. Para aplicarlo, agregá --escribir.");
        return 0;
    }
    // La primera copia es la que vale: volver a ejecutar no la pisa.
    if (!existsSync(`${ruta}.bak`)) copyFileSync(ruta, `${ruta}.bak`);
    const eol = original.includes("\r\n") ? "\r\n" : "\n";
    const salida = JSON.stringify(entradas, null, 2).replace(/\n/g, eol) + (/\n$/.test(original) ? eol : "");
    writeFileSync(ruta, salida);
    console.log(`Archivo actualizado. Copia anterior: ${ruta}.bak`);
    return 0;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) process.exitCode = main(process.argv.slice(2));
