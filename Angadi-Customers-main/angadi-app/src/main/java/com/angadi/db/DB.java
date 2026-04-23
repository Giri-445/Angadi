package com.angadi.db;

import java.sql.Connection;
import java.sql.DriverManager;


public class DB {

    private static final String DB_URL  = "jdbc:postgresql://localhost:5432/angadidb";
    private static final String DB_USER = "postgres";
    private static final String DB_PASS = "Giri";   // change if needed

    public static Connection getConn() throws Exception {
        Class.forName("org.postgresql.Driver");
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
    }
}
