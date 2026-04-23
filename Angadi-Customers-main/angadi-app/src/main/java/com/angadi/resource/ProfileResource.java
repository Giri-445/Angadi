package com.angadi.resource;

import com.angadi.db.DB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;

@Path("/profile")
@Produces(MediaType.APPLICATION_JSON)
public class ProfileResource {

    /* ================= SESSION USER ================= */
    private Integer currentUser(HttpServletRequest req) {
        if (req.getSession(false) == null) return null;
        return (Integer) req.getSession(false).getAttribute("userId");
    }

    /* =====================================================
       GET /api/profile
       ===================================================== */
    @GET
    public Response getProfile(@Context HttpServletRequest req) {

        Integer userId = currentUser(req);
        if (userId == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("error", "Login required"))
                    .build();
        }

        String sql = """
            SELECT
                user_id,
                mobile_no,
                name,
                points,
                address,
                latitude,
                longitude
            FROM customers
            WHERE user_id = ?
        """;

        try (Connection conn = DB.getConn();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return Response.status(Response.Status.NOT_FOUND)
                            .entity(Map.of("error", "User not found"))
                            .build();
                }

                return Response.ok(
                        Map.of(
                                "user_id", rs.getInt("user_id"),
                                "mobile_no", rs.getLong("mobile_no"),
                                "name", rs.getString("name"),
                                "points", rs.getInt("points"),
                                "address", rs.getString("address"),
                                "latitude", rs.getObject("latitude"),
                                "longitude", rs.getObject("longitude")
                        )
                ).build();
            }

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", "Failed to fetch profile"))
                    .build();
        }
    }
}
