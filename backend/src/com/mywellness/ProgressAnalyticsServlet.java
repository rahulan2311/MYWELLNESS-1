package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;

public class ProgressAnalyticsServlet extends HttpServlet {
    private final ProgressAnalyticsDAO dao = new ProgressAnalyticsDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();

        Integer userId = currentUserId(req.getSession(false));
        if(userId == null){ resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED); out.print("{\"success\":false}"); return; }
        String view = req.getParameter("view");
        Map<String,Object> res = dao.getProgress(userId, view);
        out.print(toJson(res));
    }

    private Integer currentUserId(HttpSession s){ if(s==null) return null; Object o=s.getAttribute("userId"); return (o instanceof Integer)?(Integer)o:null; }

    private String toJson(Object o){
        if(o==null) return "null";
        if(o instanceof String) return "\""+((String)o).replace("\\","\\\\").replace("\"","\\\"")+"\"";
        if(o instanceof Number || o instanceof Boolean) return String.valueOf(o);
        if(o instanceof java.util.Map){
            StringBuilder sb=new StringBuilder("{"); boolean first=true;
            for(java.util.Map.Entry<?,?> e: ((java.util.Map<?,?>)o).entrySet()){
                if(!first) sb.append(','); first=false;
                sb.append(toJson(String.valueOf(e.getKey()))).append(':').append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }
        if(o instanceof Iterable){
            StringBuilder sb=new StringBuilder("["); boolean first=true;
            for(Object e: (Iterable<?>)o){ if(!first) sb.append(','); first=false; sb.append(toJson(e)); }
            return sb.append(']').toString();
        }
        return toJson(String.valueOf(o));
    }
}
