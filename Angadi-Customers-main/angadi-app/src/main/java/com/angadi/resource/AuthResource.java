package com.angadi.resource;

import com.angadi.db.DB;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.*;
import java.util.Map;

@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    /* =====================================================
       SESSION CHECK
       GET /api/auth/me
       ===================================================== */
	
	@GET
	@Path("/me")
	public Response checkSession(@Context HttpServletRequest req) {

	    if (req.getSession(false) == null) {

	        return Response.status(Response.Status.UNAUTHORIZED)
	                .entity(Map.of("error", "Login required"))
	                .build();
	    }
	    

	    return Response.ok(Map.of("status", "active")).build();
	}

	/* =====================================================
	   LOGIN
	   POST /api/auth/login
	   ===================================================== */
	@POST
	@Path("/login")
	public Response login(Map<String, Object> payload,
	                      @Context HttpServletRequest req) {

	    try {
	        // 1️⃣ Read inputs
	        long mobile = ((Number) payload.get("mobileNo")).longValue();
	        String enteredPassword = payload.get("password").toString();

	        String sql = """
	            SELECT user_id, name, password
	            FROM customers
	            WHERE mobile_no = ?
	            """;

	        try (Connection conn = DB.getConn();
	             PreparedStatement ps = conn.prepareStatement(sql)) {

	            ps.setLong(1, mobile);

	            try (ResultSet rs = ps.executeQuery()) {

	                // ❌ Mobile number not found
	                if (!rs.next()) {
	                    return Response.status(Response.Status.UNAUTHORIZED)
	                            .entity(Map.of("error", "Invalid mobile number"))
	                            .build();
	                }

	                // 2️⃣ Mobile exists → check password
	                String hashedPassword = rs.getString("password");

	                if (!BCrypt.checkpw(enteredPassword, hashedPassword)) {
	                    return Response.status(Response.Status.UNAUTHORIZED)
	                            .entity(Map.of("error", "Incorrect password"))
	                            .build();
	                }

	                // 3️⃣ Login success
	                int userId = rs.getInt("user_id");
	                String name = rs.getString("name");

	                req.getSession(true).setAttribute("userId", userId);

	                return Response.ok(
	                        Map.of(
	                                "status", "success",
	                                "user_id", userId,
	                                "name", name
	                        )
	                ).build();
	            }
	        }

	    } catch (Exception e) {
	        e.printStackTrace();
	        return Response.serverError()
	                .entity(Map.of("error", "Login failed"))
	                .build();
	    }
	}


    /* =====================================================
       REGISTER
       POST /api/auth/register
       ===================================================== */
    @POST
    @Path("/register")
    public Response register(Map<String, Object> payload, @Context HttpServletRequest req) {

        Connection conn = null;

        try {
            String name = payload.get("name").toString().trim();
            long mobile = ((Number) payload.get("mobileNo")).longValue();
            String rawPassword = payload.get("password").toString();
            String address = payload.get("address").toString().trim();

            Double latitude = payload.get("latitude") != null
                    ? Double.parseDouble(payload.get("latitude").toString())
                    : null;

            Double longitude = payload.get("longitude") != null
                    ? Double.parseDouble(payload.get("longitude").toString())
                    : null;

            conn = DB.getConn();
            conn.setAutoCommit(false);


            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT 1 FROM customers WHERE mobile_no = ?")) {

                check.setLong(1, mobile);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        return Response.status(Response.Status.CONFLICT)
                                .entity(Map.of("error", "Mobile number already registered"))
                                .build();
                    }
                }
            }


            String hashedPassword = BCrypt.hashpw(rawPassword, BCrypt.gensalt());

            int userId;

 
            try (PreparedStatement ps = conn.prepareStatement(
                    """
                    INSERT INTO customers
                    (mobile_no, name, password, address, latitude, longitude)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS)) {

                ps.setLong(1, mobile);
                ps.setString(2, name);
                ps.setString(3, hashedPassword);
                ps.setString(4, address);

                if (latitude != null) ps.setDouble(5, latitude);
                else ps.setNull(5, Types.DOUBLE);

                if (longitude != null) ps.setDouble(6, longitude);
                else ps.setNull(6, Types.DOUBLE);

                ps.executeUpdate();

                try (ResultSet gk = ps.getGeneratedKeys()) {
                    if (!gk.next()) throw new SQLException("Failed to create user");
                    userId = gk.getInt(1);
                }
            }

            // 🛒 Create cart
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO cart (user_id) VALUES (?)")) {

                ps.setInt(1, userId);
                ps.executeUpdate();
            }

            conn.commit();
            


            req.getSession(true).setAttribute("userId", userId);
            
            return Response.status(Response.Status.CREATED)
                    .entity(Map.of(
                            "status", "success",
                            "user_id", userId
                    ))
                    .build();

        } catch (Exception e) {
            e.printStackTrace();
            try { if (conn != null) conn.rollback(); } catch (Exception ignored) {}

            return Response.serverError()
                    .entity(Map.of("error", "Registration failed"))
                    .build();

        } finally {
            try {
                if (conn != null) {
                    conn.setAutoCommit(true);
                    conn.close();
                }
            } catch (Exception ignored) {}
        }
    }

    /* =====================================================
       LOGOUT
       GET /api/auth/logout
       ===================================================== */
    @GET
    @Path("/logout")
    public Response logout(@Context HttpServletRequest req) {

        var session = req.getSession(false);
        if (session != null) session.invalidate();

        return Response.ok(
                Map.of("message", "Logged out successfully")
        ).build();
    }
}
