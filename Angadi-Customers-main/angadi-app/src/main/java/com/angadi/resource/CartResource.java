package com.angadi.resource;

import com.angadi.db.DB;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

@Path("/cart")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class CartResource {

    /* ================= SESSION USER ================= */
    private Integer currentUser(HttpServletRequest req) {
        if (req.getSession(false) == null) return null;
        return (Integer) req.getSession(false).getAttribute("userId");
    }

    /* =====================================================
       ADD PRODUCT TO CART
       POST /api/cart/add-product
       ===================================================== */
    @POST
    @Path("/add-product")
    public Response addProduct(Map<String, Object> payload,
                               @jakarta.ws.rs.core.Context HttpServletRequest req) {

        Integer userId = currentUser(req);
        if (userId == null)
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("error", "Login required"))
                    .build();

        int productId = ((Number) payload.get("product_id")).intValue();

        try (Connection conn = DB.getConn()) {

            BigDecimal price;

            // 1️⃣ Fetch product price
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT price FROM products WHERE product_id = ?")) {
                ps.setInt(1, productId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next())
                        return Response.status(Response.Status.NOT_FOUND)
                                .entity(Map.of("error", "Product not found"))
                                .build();
                    price = rs.getBigDecimal("price");
                }
            }

            // 2️⃣ Check if product already in cart
            try (PreparedStatement check = conn.prepareStatement(
                    """
                    SELECT cart_item_id
                    FROM cart_item
                    WHERE user_id = ?
                      AND is_dish = false
                      AND product_id = ?
                    """)) {

                check.setInt(1, userId);
                check.setInt(2, productId);

                try (ResultSet rs = check.executeQuery()) {

                    if (rs.next()) {
                        // ✅ Increase quantity
                        int cartItemId = rs.getInt("cart_item_id");

                        try (PreparedStatement upd = conn.prepareStatement(
                                "UPDATE cart_item SET quantity = quantity + 1 WHERE cart_item_id = ?")) {
                            upd.setInt(1, cartItemId);
                            upd.executeUpdate();
                        }

                    } else {
                        // ➕ Insert new product
                        try (PreparedStatement ins = conn.prepareStatement(
                                """
                                INSERT INTO cart_item
                                (cart_id, user_id, is_dish, product_id, quantity, price)
                                VALUES (
                                  (SELECT cart_id FROM cart WHERE user_id = ?),
                                  ?, false, ?, 1, ?
                                )
                                """)) {

                            ins.setInt(1, userId);
                            ins.setInt(2, userId);
                            ins.setInt(3, productId);
                            ins.setBigDecimal(4, price);
                            ins.executeUpdate();
                        }
                    }
                }
            }

            return Response.ok(Map.of("message", "Product added to cart")).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }


    /* =====================================================
       ADD DISH TO CART
       POST /api/cart/add-dish
       ===================================================== */
    @POST
    @Path("/add-dish")
    public Response addDish(Map<String, Object> payload,
                            @jakarta.ws.rs.core.Context HttpServletRequest req) {

        Integer userId = currentUser(req);
        if (userId == null)
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("error", "Login required"))
                    .build();

        int dishId = ((Number) payload.get("dish_id")).intValue();

        try (Connection conn = DB.getConn()) {

            BigDecimal price;

            // 1️⃣ Fetch dish price
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT price FROM dishes WHERE dish_id = ?")) {
                ps.setInt(1, dishId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next())
                        return Response.status(Response.Status.NOT_FOUND)
                                .entity(Map.of("error", "Dish not found"))
                                .build();
                    price = rs.getBigDecimal("price");
                }
            }

            // 2️⃣ Check if dish already in cart
            try (PreparedStatement check = conn.prepareStatement(
                    """
                    SELECT cart_item_id, quantity
                    FROM cart_item
                    WHERE user_id = ?
                      AND is_dish = true
                      AND dish_id = ?
                    """)) {

                check.setInt(1, userId);
                check.setInt(2, dishId);

                try (ResultSet rs = check.executeQuery()) {

                    if (rs.next()) {
                        // ✅ Already exists → increase quantity
                        int cartItemId = rs.getInt("cart_item_id");

                        try (PreparedStatement upd = conn.prepareStatement(
                                "UPDATE cart_item SET quantity = quantity + 1 WHERE cart_item_id = ?")) {
                            upd.setInt(1, cartItemId);
                            upd.executeUpdate();
                        }

                    } else {
                        // ➕ Insert new dish
                        try (PreparedStatement ins = conn.prepareStatement(
                                """
                                INSERT INTO cart_item
                                (cart_id, user_id, is_dish, dish_id, quantity, price)
                                VALUES (
                                  (SELECT cart_id FROM cart WHERE user_id = ?),
                                  ?, true, ?, 1, ?
                                )
                                """)) {

                            ins.setInt(1, userId);
                            ins.setInt(2, userId);
                            ins.setInt(3, dishId);
                            ins.setBigDecimal(4, price);
                            ins.executeUpdate();
                        }
                    }
                }
            }

            return Response.ok(Map.of("message", "Dish added to cart")).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }


    /* =====================================================
       VIEW CART (PRODUCTS + DISHES)
       GET /api/cart/view
       ===================================================== */
    
    @GET
    @Path("/view")
    public Response viewCart(@jakarta.ws.rs.core.Context HttpServletRequest req) {

        Integer userId = currentUser(req);


        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        try (Connection conn = DB.getConn()) {

            // 1️⃣ Fetch cart items
            String itemSql = """
                SELECT
                  ci.cart_item_id,
                  ci.is_dish,
                  ci.quantity,
                  ci.price,
                  COALESCE(d.dish_name, p.product_name) AS item_name
                FROM cart_item ci
                LEFT JOIN dishes d ON ci.dish_id = d.dish_id
                LEFT JOIN products p ON ci.product_id = p.product_id
                WHERE ci.user_id = ?
            """;

            try (PreparedStatement ps = conn.prepareStatement(itemSql)) {
                ps.setInt(1, userId);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {

                        int qty = rs.getInt("quantity");
                        BigDecimal price = rs.getBigDecimal("price");
                        BigDecimal lineTotal = price.multiply(BigDecimal.valueOf(qty));

                        Map<String, Object> item = new HashMap<>();
                        item.put("name", rs.getString("item_name"));
                        item.put("is_dish", rs.getBoolean("is_dish"));
                        item.put("quantity", qty);
                        item.put("price", price);
                        item.put("total", lineTotal);

                        subtotal = subtotal.add(lineTotal);
                        items.add(item);
                    }
                }
            }

            // 2️⃣ Fetch customer points
            int points = 0;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT points FROM customers WHERE user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        points = rs.getInt("points");
                    }
                }
            }

            // 3️⃣ Calculate discount
            BigDecimal discount = BigDecimal.valueOf(points * 5);
            if (discount.compareTo(subtotal) > 0) {
                discount = subtotal; // avoid negative total
            }

            BigDecimal finalAmount = subtotal.subtract(discount);

            // 4️⃣ Response
            return Response.ok(Map.of(
                    "items", items,
                    "subtotal", subtotal,
                    "points", points,
                    "discount", discount,
                    "final_amount", finalAmount
            )).build();

        } catch (Exception e) {
            e.printStackTrace();
            return Response.serverError()
                    .entity(Map.of("error", e.getMessage()))
                    .build();
        }
    }
    
    
    @POST
    @Path("/checkout")
    public Response checkout(Map<String, Object> payload,
                             @jakarta.ws.rs.core.Context HttpServletRequest req) {

        Integer userId = currentUser(req);
        if (userId == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("error", "Login required"))
                    .build();
        }

        // 📍 delivery location from frontend
        Double deliveryLat = payload.get("delivery_lat") != null
                ? Double.valueOf(payload.get("delivery_lat").toString())
                : null;

        Double deliveryLng = payload.get("delivery_lng") != null
                ? Double.valueOf(payload.get("delivery_lng").toString())
                : null;

        if (deliveryLat == null || deliveryLng == null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "Delivery location required"))
                    .build();
        }

        Connection conn = null;

        try {
            conn = DB.getConn();
            conn.setAutoCommit(false);

            int cartId;
            BigDecimal subtotal = BigDecimal.ZERO;
            Integer resId = null;

            /* ================= 1️⃣ CART ID ================= */
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT cart_id FROM cart WHERE user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next())
                        return Response.status(Response.Status.BAD_REQUEST)
                                .entity(Map.of("error", "Cart not found"))
                                .build();
                    cartId = rs.getInt("cart_id");
                }
            }

            /* ================= 2️⃣ CART ITEMS ================= */
            List<Map<String, Object>> cartItems = new ArrayList<>();

            String sql = """
                SELECT ci.is_dish, ci.dish_id, ci.product_id,
                       ci.quantity, ci.price, d.res_id
                FROM cart_item ci
                LEFT JOIN dishes d ON ci.dish_id = d.dish_id
                WHERE ci.cart_id = ?
            """;

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, cartId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {

                        BigDecimal price = rs.getBigDecimal("price");
                        int qty = rs.getInt("quantity");

                        subtotal = subtotal.add(
                                price.multiply(BigDecimal.valueOf(qty)));

                        Integer itemResId = rs.getObject("res_id", Integer.class);

                        // ❗ single restaurant check
                        if (resId == null) resId = itemResId;
                        else if (!Objects.equals(resId, itemResId)) {
                            return Response.status(Response.Status.BAD_REQUEST)
                                    .entity(Map.of("error",
                                            "Multiple restaurants not allowed"))
                                    .build();
                        }

                        Map<String, Object> item = new HashMap<>();
                        item.put("is_dish", rs.getBoolean("is_dish"));
                        item.put("dish_id", rs.getInt("dish_id"));
                        item.put("product_id", rs.getInt("product_id"));
                        item.put("quantity", qty);
                        item.put("price", price);
                        cartItems.add(item);
                    }
                }
            }

            if (cartItems.isEmpty()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("error", "Cart is empty"))
                        .build();
            }

            /* ================= 3️⃣ POINTS ================= */
            int points = 0;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT points FROM customers WHERE user_id = ?")) {
                ps.setInt(1, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) points = rs.getInt("points");
                }
            }

            BigDecimal discount = BigDecimal.valueOf(points * 10);
            if (discount.compareTo(subtotal) > 0) discount = subtotal;
            BigDecimal finalAmount = subtotal.subtract(discount);

            /* ================= 4️⃣ CREATE ORDER ================= */
            int orderId;

            try (PreparedStatement ps = conn.prepareStatement(
                    """
                    INSERT INTO orders
                    (user_id, res_id, subtotal, discount, final_amount,
                     payment_mode, payment_status, order_status,
                     delivery_lat, delivery_lng)
                    VALUES (?, ?, ?, ?, ?, 'COD', 'PENDING', 'PLACED', ?, ?)
                    """,
                    Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, userId);
                ps.setInt(2, resId);
                ps.setBigDecimal(3, subtotal);
                ps.setBigDecimal(4, discount);
                ps.setBigDecimal(5, finalAmount);
                ps.setDouble(6, deliveryLat);
                ps.setDouble(7, deliveryLng);
                ps.executeUpdate();

                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    orderId = rs.getInt(1);
                }
            }

            /* ================= 5️⃣ ORDER ITEMS ================= */
            try (PreparedStatement ps = conn.prepareStatement(
                    """
                    INSERT INTO order_item
                    (order_id, is_dish, dish_id, product_id, quantity, price)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """)) {

                for (Map<String, Object> item : cartItems) {
                    ps.setInt(1, orderId);
                    ps.setBoolean(2, (Boolean) item.get("is_dish"));
                    ps.setObject(3, item.get("dish_id"));
                    ps.setObject(4, item.get("product_id"));
                    ps.setInt(5, (Integer) item.get("quantity"));
                    ps.setBigDecimal(6, (BigDecimal) item.get("price"));
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            /* ================= 6️⃣ CLEAR CART ================= */
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM cart_item WHERE cart_id = ?")) {
                ps.setInt(1, cartId);
                ps.executeUpdate();
            }

            /* ================= 7️⃣ UPDATE POINTS ================= */
            int earned = finalAmount.divide(BigDecimal.valueOf(100)).intValue();
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE customers SET points = ? WHERE user_id = ?")) {
                ps.setInt(1, earned);
                ps.setInt(2, userId);
                ps.executeUpdate();
            }

            conn.commit();

            return Response.ok(Map.of(
                    "message", "Order placed successfully",
                    "order_id", orderId,
                    "final_amount", finalAmount
            )).build();

        } catch (Exception e) {
            e.printStackTrace();
            try { if (conn != null) conn.rollback(); } catch (Exception ignored) {}
            return Response.serverError()
                    .entity(Map.of("error", "Checkout failed"))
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



}
