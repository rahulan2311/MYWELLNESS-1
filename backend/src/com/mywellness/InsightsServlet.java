package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

public class InsightsServlet extends HttpServlet {
    private final WellnessDAO dao = new WellnessDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null){ resp.setStatus(401); out.print("{\"success\":false}"); return; }
        int userId = (Integer) session.getAttribute("userId");
        int days = parseIntOrDefault(req.getParameter("days"), 30);
        List<String> insights = dao.computeInsights(userId, days);
        StringBuilder sb = new StringBuilder();
        sb.append("{\"success\":true,\"insights\":[");
        for (int i=0;i<insights.size();i++){
            if (i>0) sb.append(',');
            sb.append('\"').append(escape(insights.get(i))).append('\"');
        }
        sb.append("]}");
        out.print(sb.toString());
    }

    private int parseIntOrDefault(String s, int d){ try{ return (s==null||s.isEmpty())?d:Integer.parseInt(s);}catch(Exception e){ return d; } }
    private String escape(String s){ return s==null?"":s.replace("\\","\\\\").replace("\"","\\\""); }
}
