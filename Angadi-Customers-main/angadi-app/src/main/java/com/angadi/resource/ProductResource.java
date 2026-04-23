package com.angadi.resource;

import com.angadi.db.DB;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.sql.*;
import java.util.*;

@Path("/categories")
@Produces(MediaType.APPLICATION_JSON)
public class ProductResource {

    @GET
    @Path("/{cid}/products")
    public Response productsByCategory(@PathParam("cid") int cid) {

        String sql = """
            SELECT product_id, product_name, price, stock_quantity, category_id
            FROM products
            WHERE category_id = ?
        """;

        List<Map<String, Object>> products = new ArrayList<>();

        try (Connection conn = DB.getConn();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, cid);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> p = new HashMap<>();
                    p.put("product_id", rs.getInt("product_id"));
                    p.put("product_name", rs.getString("product_name"));
                    p.put("price", rs.getBigDecimal("price"));
                    p.put("stock_quantity", rs.getInt("stock_quantity"));
                    p.put("category_id", rs.getInt("category_id"));
                    products.add(p);
                }
            }

            return Response.ok(products).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError().build();
        }
    }
}
