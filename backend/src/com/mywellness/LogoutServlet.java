package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;

public class LogoutServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if(session != null){ session.invalidate(); }
        // Remove remember-me cookie if present
        javax.servlet.http.Cookie[] cookies = req.getCookies();
        if (cookies != null){
            for (javax.servlet.http.Cookie c: cookies){
                if ("MW_AUTH".equals(c.getName())){
                    try{ new AuthDAO().deleteToken(c.getValue()); }catch(Exception ignored){}
                    c.setMaxAge(0); c.setPath("/"); resp.addCookie(c);
                }
            }
        }
        out.print("{\"success\":true}");
    }
}
