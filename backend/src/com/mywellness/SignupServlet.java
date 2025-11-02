package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SignupServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(SignupServlet.class.getName());
    private final AuthDAO authDao = new AuthDAO();
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        // Ensure schema
        authDao.ensureSchema();
        String username = req.getParameter("username");
        String email = req.getParameter("email");
        String password = req.getParameter("password");
        if(username == null || email == null || password == null ||
           username.isEmpty() || email.isEmpty() || password.isEmpty()){
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"success\":false,\"error\":\"Missing fields\"}");
            return;
        }
        String check = "SELECT 1 FROM users WHERE email=? LIMIT 1";
        String sql = "INSERT INTO users (username,email,password) VALUES (?,?,?)";
        try(Connection con = DBConnection.getConnection()){
            try(PreparedStatement ps = con.prepareStatement(check)){
                ps.setString(1, email);
                try(ResultSet rs = ps.executeQuery()){
                    if(rs.next()){
                        resp.setStatus(HttpServletResponse.SC_CONFLICT);
                        out.print("{\"success\":false,\"error\":\"Email already registered\"}");
                        return;
                    }
                }
            }
            String hashed = PasswordUtil.hash(password);
            try(PreparedStatement ps2 = con.prepareStatement(sql)){
                ps2.setString(1, username);
                ps2.setString(2, email);
                ps2.setString(3, hashed);
                ps2.executeUpdate();
            }
            out.print("{\"success\":true}");
        }catch(Exception e){
            LOGGER.log(Level.SEVERE, "Signup failed", e);
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"error\":\"Server error\"}");
        }
    }
}
