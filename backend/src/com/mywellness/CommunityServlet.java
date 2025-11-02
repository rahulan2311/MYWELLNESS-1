package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

public class CommunityServlet extends HttpServlet {
    private final WellnessDAO dao = new WellnessDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        List<WellnessDAO.CommunityItem> items = dao.recentCommunity(10);
        StringBuilder sb = new StringBuilder();
        sb.append("{\"success\":true,\"posts\":[");
        for (int i=0;i<items.size();i++){
            WellnessDAO.CommunityItem c = items.get(i);
            if (i>0) sb.append(',');
            sb.append('{')
              .append("\"author\":\"").append(escape(c.author)).append("\",")
              .append("\"content\":\"").append(escape(c.content)).append("\",")
              .append("\"created_at\":\"").append(c.createdAt).append("\"")
              .append('}');
        }
        sb.append("]}");
        out.print(sb.toString());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        Integer userId = (session==null||session.getAttribute("userId")==null) ? null : (Integer) session.getAttribute("userId");
        String author = req.getParameter("author");
        String content = req.getParameter("content");
        if (content == null || content.trim().isEmpty()){ out.print("{\"success\":false,\"error\":\"Empty content\"}"); return; }
        boolean ok = dao.addCommunityPost(userId, author, content.trim());
        out.print(ok?"{\"success\":true}":"{\"success\":false}");
    }

    private String escape(String s){ return s==null?"":s.replace("\\","\\\\").replace("\"","\\\""); }
}
