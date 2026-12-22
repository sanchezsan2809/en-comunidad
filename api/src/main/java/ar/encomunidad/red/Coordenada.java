package ar.encomunidad.red;

/** Punto geográfico en grados decimales. */
public record Coordenada(double latitud, double longitud) {

    private static final double RADIO_TERRESTRE_KM = 6371;

    public Coordenada {
        if (!(Math.abs(latitud) <= 90) || !(Math.abs(longitud) <= 180)) {
            throw new IllegalArgumentException("Coordenada fuera de rango: " + latitud + ", " + longitud);
        }
    }

    /** Distancia en línea recta (fórmula de Haversine). No es un tiempo ni un recorrido de viaje. */
    public double distanciaKm(Coordenada otra) {
        double dLat = Math.toRadians(otra.latitud - latitud);
        double dLon = Math.toRadians(otra.longitud - longitud);
        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(latitud)) * Math.cos(Math.toRadians(otra.latitud))
                * Math.pow(Math.sin(dLon / 2), 2);
        return RADIO_TERRESTRE_KM * 2 * Math.atan2(Math.sqrt(h), Math.sqrt(Math.max(0, 1 - h)));
    }
}
