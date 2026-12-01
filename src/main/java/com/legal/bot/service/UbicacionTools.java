package com.legal.bot.service;
import java.util.logging.Logger;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.google.maps.DistanceMatrixApi;
import com.google.maps.DistanceMatrixApiRequest;
import com.google.maps.GeoApiContext;
import com.google.maps.GeocodingApi;
import com.google.maps.model.Distance;
import com.google.maps.model.DistanceMatrix;
import com.google.maps.model.GeocodingResult;
import com.google.maps.model.LatLng;
import com.google.maps.model.TravelMode;


@Service
public class UbicacionTools {

    @Value("${google.maps.api-key}")
    private String apiKey;
    private final Logger log = Logger.getLogger("UbicacionTools");
    private final GeoApiContext context;

    public UbicacionTools(@Value("${google.maps.api-key}") String apiKey) {
        this.context = new GeoApiContext.Builder().apiKey(apiKey).build();
    }

    @Tool(description = "Valida una dirección o colonia y calcula el costo de la diligencia según la distancia desde Aguascalientes capital.")
    public String validarUbicacion(
            @ToolParam(description = "Dirección, colonia o municipio a validar") String ubicacion) {
        try {
            // 1. Geocodificar la ubicación del cliente
            GeocodingResult[] results = GeocodingApi.geocode(context, ubicacion + ", Aguascalientes, México").await();
            if (results.length == 0) {
                return "No pude encontrar esa ubicación. ¿Podrías darme más detalles (colonia, municipio, código postal)?";
            }
            LatLng destino = results[0].geometry.location;

            // 2. Geocodificar el origen (Aguascalientes capital)
            GeocodingResult[] origenResults = GeocodingApi.geocode(context, "Aguascalientes, México").await();
            LatLng origen = origenResults[0].geometry.location;

            // 3. Calcular distancia en coche
            DistanceMatrixApiRequest req = DistanceMatrixApi.newRequest(context)
                    .origins(origen)
                    .destinations(destino)
                    .mode(TravelMode.DRIVING);
            DistanceMatrix matrix = req.await();
            Distance distance = matrix.rows[0].elements[0].distance;

            // 4. Regla de negocio: si está dentro de la ciudad (ej. < 20 km), $1000; si no, $1300
            double km = distance.inMeters / 1000.0;
            String costo = km <= 20 ? "$1,000 MXN (dentro de la ciudad)" : "$1,300 MXN (municipio o zona foránea)";

            return String.format(
                "Ubicación: %s. Distancia desde la capital: %.1f km. Costo estimado: %s.",
                results[0].formattedAddress, km, costo
            );
        } catch (Exception e) {
            log.warning("Error validando ubicación: {"+ e.getMessage()+"}");
            return "No pude validar la ubicación en este momento. ¿Podrías confirmarme si es dentro de la ciudad de Aguascalientes o en otro municipio?";
        }
    }
}