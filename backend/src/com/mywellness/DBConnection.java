package com.mywellness;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBConnection {
    private static final Logger LOGGER = Logger.getLogger(DBConnection.class.getName());
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/mywellness?useSSL=false&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASS = "";

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            LOGGER.log(Level.SEVERE, "MySQL JDBC driver not found", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        String url = getenvOr("MYW_DB_URL", DEFAULT_URL);
        String user = getenvOr("MYW_DB_USER", DEFAULT_USER);
        String pass = getenvOr("MYW_DB_PASS", DEFAULT_PASS);
        return DriverManager.getConnection(url, user, pass);
    }

    private static String getenvOr(String key, String fallback){
        String v = System.getenv(key);
        return v == null || v.isEmpty() ? fallback : v;
    }
}
