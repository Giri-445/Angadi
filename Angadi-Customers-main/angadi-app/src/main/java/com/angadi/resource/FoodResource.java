package com.angadi.resource;

import com.angadi.db.DB;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Path("/restaurants")
@Produces(MediaType.APPLICATION_JSON)
public class FoodResource {

    // Database time format (PostgreSQL TIME → HH:mm:ss)
    private static final DateTimeFormatter DB_TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    // UI display format (12-hour)
    private static final DateTimeFormatter DISPLAY_TIME =
            DateTimeFormatter.ofPattern("hh:mm a");

    /* =====================================================
       GET /api/restaurants/nearby?lat=xx&lng=yy
       ===================================================== */
    
    @GET
    @Path("/nearby")
    public Response getNearbyRestaurants(
            @QueryParam("lat") Double userLat,
            @QueryParam("lng") Double userLng) {

        if (userLat == null || userLng == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "Latitude and Longitude are required"))
                    .build();
        }

        /*
         PostgreSQL-safe Haversine calculation
         - Handles acos() domain errors
         - Limits distance to 10 KM
        */
        String sql = """
            SELECT *
            FROM (
                SELECT
                    res_id,
                    restaurant_name,
                    city,
                    opening_time,
                    closing_time,
                    (
                      6371 *
                      acos(
                        LEAST(1, GREATEST(-1,
                          cos(radians(?)) *
                          cos(radians(latitude)) *
                          cos(radians(longitude) - radians(?)) +
                          sin(radians(?)) *
                          sin(radians(latitude))
                        ))
                      )
                    ) AS distance_km
                FROM restaurants
                WHERE is_active = true
                  AND latitude IS NOT NULL
                  AND longitude IS NOT NULL
            ) t
            WHERE distance_km <= 10
            ORDER BY distance_km
        """;

        List<Map<String, Object>> restaurants = new ArrayList<>();

        try (Connection conn = DB.getConn();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            // ONLY 3 parameters — DO NOT ADD MORE
            ps.setDouble(1, userLat);
            ps.setDouble(2, userLng);
            ps.setDouble(3, userLat);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {

                    /* ================= TIME HANDLING ================= */
                    LocalTime openTime = LocalTime.parse(
                            rs.getString("opening_time"), DB_TIME);

                    LocalTime closeTime = LocalTime.parse(
                            rs.getString("closing_time"), DB_TIME);

                    LocalTime now = LocalTime.now();

                    boolean isOpen =
                            now.isAfter(openTime) && now.isBefore(closeTime);

                    /* ================= DISTANCE ================= */
                    double distanceKm =
                            Math.round(rs.getDouble("distance_km") * 100.0) / 100.0;

               
                    int etaMinutes = (int) Math.ceil(distanceKm * 15);


                    Map<String, Object> r = new HashMap<>();
                    r.put("res_id", rs.getInt("res_id"));
                    r.put("restaurant_name", rs.getString("restaurant_name"));
                    r.put("city", rs.getString("city"));

                    r.put("opening_time", openTime.format(DISPLAY_TIME));
                    r.put("closing_time", closeTime.format(DISPLAY_TIME));
                    r.put("status", isOpen ? "OPEN" : "CLOSED");

                    r.put("distance_km", distanceKm);
                    r.put("eta_minutes", etaMinutes);
                    r.put("eta_text", etaMinutes + " mins");

                    restaurants.add(r);
                }
            }

            return Response.ok(restaurants).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", "Failed to fetch nearby restaurants"))
                    .build();
        }
    }
}
