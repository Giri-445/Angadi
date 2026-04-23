package com.angadi.resource;

import com.angadi.db.DB;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

/**
 * RestaurantResource
 *
 * Endpoints:
 *  - GET /api/restaurants/{res_id}/dishes
 */
@Path("/restaurants")
@Produces(MediaType.APPLICATION_JSON)
public class resResource {

    /* =====================================================
       GET DISHES BY RESTAURANT
       /api/restaurants/{res_id}/dishes
       ===================================================== */
    @GET
    @Path("/{res_id}/dishes")
    public Response getDishesByRestaurant(
            @PathParam("res_id") int resId) {

        String sql = """
            SELECT
                dish_id,
                dish_name,
                price,
                category
            FROM dishes
            WHERE res_id = ?
              AND is_available = true
            ORDER BY dish_name
        """;

        List<Map<String, Object>> dishes = new ArrayList<>();

        try (Connection conn = DB.getConn();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, resId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> d = new HashMap<>();
                    d.put("dish_id", rs.getInt("dish_id"));
                    d.put("dish_name", rs.getString("dish_name"));
                    d.put("price", rs.getBigDecimal("price"));
                    d.put("category", rs.getString("category"));
                    dishes.add(d);
                }
            }

            return Response.ok(dishes).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", "Failed to fetch dishes"))
                    .build();
        }
    }
}
