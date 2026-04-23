package com.angadi.resource;

import com.angadi.db.DB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

@Path("/orders")
@Produces(MediaType.APPLICATION_JSON)
public class OrderResource {

    /* ================= SESSION USER ================= */
    private Integer currentUser(HttpServletRequest req) {
        if (req.getSession(false) == null) return null;
        return (Integer) req.getSession(false).getAttribute("userId");
    }

    /* =====================================================
       GET /api/orders
       ===================================================== */
    @GET
    public Response listOrders(@Context HttpServletRequest req) {

        Integer userId = currentUser(req);
        if (userId == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("error", "Login required"))
                    .build();
        }

        List<Map<String, Object>> orders = new ArrayList<>();

        String orderSql = """
        	    SELECT
        	      o.order_id,
        	      o.res_id,
        	      r.restaurant_name,
        	      o.subtotal,
        	      o.discount,
        	      o.final_amount,
        	      o.payment_mode,
        	      o.payment_status,
        	      o.order_status,
        	      o.agent_id,
        	      da.phone AS agent_phone
        	    FROM orders o
        	    JOIN restaurants r
        	      ON o.res_id = r.res_id
        	    LEFT JOIN delivery_agents da
        	      ON o.agent_id = da.agent_id
        	    WHERE o.user_id = ?
        	    ORDER BY
        	      CASE
        	        WHEN o.order_status = 'DELIVERED' THEN 1
        	        ELSE 0
        	      END,
        	      o.order_id DESC
        	""";


        String itemSql = """
            SELECT
              oi.is_dish,
              oi.quantity,
              oi.price,
              COALESCE(d.dish_name, p.product_name) AS item_name
            FROM order_item oi
            LEFT JOIN dishes d ON oi.dish_id = d.dish_id
            LEFT JOIN products p ON oi.product_id = p.product_id
            WHERE oi.order_id = ?
        """;

        try (Connection conn = DB.getConn();
             PreparedStatement orderPs = conn.prepareStatement(orderSql)) {

            orderPs.setInt(1, userId);

            try (ResultSet ors = orderPs.executeQuery()) {

                while (ors.next()) {

                    int orderId = ors.getInt("order_id");

                    Map<String, Object> order = new HashMap<>();
                    order.put("order_id", orderId);
                    order.put("res_id", ors.getInt("res_id"));
                    order.put("restaurant_name", ors.getString("restaurant_name"));
                    order.put("subtotal", ors.getBigDecimal("subtotal"));
                    order.put("discount", ors.getBigDecimal("discount"));
                    order.put("final_amount", ors.getBigDecimal("final_amount"));
                    order.put("payment_mode", ors.getString("payment_mode"));
                    order.put("payment_status", ors.getString("payment_status"));
                    order.put("order_status", ors.getString("order_status"));

                    Integer agentId = (Integer) ors.getObject("agent_id");
                    String agentPhone = ors.getString("agent_phone");

                    order.put("agent_id", agentId);
                    order.put("agent_phone", agentPhone);

                    /* ===== Fetch order items ===== */
                    List<Map<String, Object>> items = new ArrayList<>();

                    try (PreparedStatement itemPs = conn.prepareStatement(itemSql)) {
                        itemPs.setInt(1, orderId);

                        try (ResultSet irs = itemPs.executeQuery()) {
                            while (irs.next()) {
                                Map<String, Object> item = new HashMap<>();
                                item.put("name", irs.getString("item_name"));
                                item.put("is_dish", irs.getBoolean("is_dish"));
                                item.put("quantity", irs.getInt("quantity"));
                                item.put("price", irs.getBigDecimal("price"));
                                items.add(item);
                            }
                        }
                    }

                    order.put("items", items);
                    orders.add(order);
                }
            }

            return Response.ok(orders).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", "Failed to fetch orders"))
                    .build();
        }
    }
}
