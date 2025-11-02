package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LoginServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(LoginServlet.class.getName());
    private final AuthDAO authDao = new AuthDAO();
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
 
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        authDao.ensureSchema();
        String identifier = req.getParameter("email"); // may be email or username
        String password = req.getParameter("password");
        String remember = req.getParameter("remember");
        if(identifier == null || password == null || identifier.isEmpty() || password.isEmpty()){
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"success\":false,\"error\":\"Missing credentials\"}");
            return;
        }
        boolean looksEmail = identifier.contains("@");
        String sql = looksEmail ?
                "SELECT user_id, username, password FROM users WHERE email=? LIMIT 1" :
                "SELECT user_id, username, password FROM users WHERE username=? LIMIT 1";
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setString(1, identifier);
            try(ResultSet rs = ps.executeQuery()){
                if(rs.next()){
                    int userId = rs.getInt("user_id");
                    String username = rs.getString("username");
                    String stored = rs.getString("password");
                    if(PasswordUtil.verify(password, stored)){
                        HttpSession session = req.getSession(true);
                        session.setAttribute("userId", userId);
                        session.setAttribute("username", username);
                        if (remember != null && ("on".equalsIgnoreCase(remember) || "true".equalsIgnoreCase(remember))){
                            // Generate random token
                            String token = java.util.UUID.randomUUID().toString().replace("-","");
                            long millis = System.currentTimeMillis() + 1000L*60*60*24*30; // 30 days
                            java.sql.Timestamp exp = new java.sql.Timestamp(millis);
                            authDao.createToken(userId, token, exp);
                            javax.servlet.http.Cookie c = new javax.servlet.http.Cookie("MW_AUTH", token);
                            c.setHttpOnly(true);
                            c.setPath("/");
                            c.setMaxAge(60*60*24*30);
                            resp.addCookie(c);
                        }
                        out.print("{\"success\":true,\"userId\":"+userId+",\"username\":\""+escape(username)+"\"}");
                        return;
                    }
                }
                resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                out.print("{\"success\":false,\"error\":\"Invalid credentials\"}");
            }
        }catch(Exception e){
            LOGGER.log(Level.SEVERE, "Login failed", e);
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"error\":\"Server error\"}");
        }
    }

    private String escape(String s){
        return s == null ? "" : s.replace("\\","\\\\").replace("\"","\\\"");
    }
}
