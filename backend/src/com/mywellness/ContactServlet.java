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

public class ContactServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(ContactServlet.class.getName());

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        String name = req.getParameter("name");
        String email = req.getParameter("email");
        String message = req.getParameter("message");

        // Basic validation: non-null/non-empty
        if(name == null || email == null || message == null ||
           name.trim().isEmpty() || email.trim().isEmpty() || message.trim().isEmpty()){
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"success\":false,\"error\":\"Missing fields\"}");
            return;
        }

        String sql = "INSERT INTO contact_messages (name,email,message) VALUES (?,?,?)";
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setString(3, message);
            ps.executeUpdate();
            out.print("{\"success\":true}");
        }catch(Exception e){
            LOGGER.log(Level.SEVERE, "Failed to save contact message", e);
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"error\":\"Server error\"}");
        }
    }
}
