package com.angadi.resource;

import com.angadi.db.DB;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

@Path("/categories")
@Produces(MediaType.APPLICATION_JSON)
public class CategoryResource {

    @GET
    public Response listCategories() {
        List<Map<String, Object>> cats = new ArrayList<>();
        String sql = "SELECT category_id, category_name FROM categories ORDER BY category_id";

        try (Connection conn = DB.getConn();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Map<String, Object> c = new HashMap<>();
                c.put("category_id", rs.getInt("category_id"));
                c.put("category_name", rs.getString("category_name"));
                cats.add(c);
            }
            return Response.ok(cats).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }

    @GET
    @Path("/{id}")
    public Response getCategory(@PathParam("id") int id) {
        String sql = "SELECT category_id, category_name FROM categories WHERE category_id = ?";

        try (Connection conn = DB.getConn();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Map<String, Object> c = new HashMap<>();
                    c.put("category_id", rs.getInt("category_id"));
                    c.put("category_name", rs.getString("category_name"));
                    return Response.ok(c).build();
                }
                return Response.status(Response.Status.NOT_FOUND)
                        .entity(Map.of("error", "Category not found"))
                        .build();
            }

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }
}
