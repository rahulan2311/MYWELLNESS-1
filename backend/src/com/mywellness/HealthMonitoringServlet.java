package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HealthMonitoringServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(HealthMonitoringServlet.class.getName());
    private final HealthMonitoringDAO dao = new HealthMonitoringDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();

        Integer userId = currentUserId(req.getSession(false));
        if(userId == null){
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"success\":false,\"error\":\"Not logged in\"}");
            return;
        }

        String action = orEmpty(req.getParameter("action"));
        int days = parseInt(req.getParameter("days"), 14);
        try{
            switch(action){
                case "analytics":
                    writeJson(out, dao.analytics(userId, days));
                    return;
                case "insights":
                    writeJson(out, dao.insightsAndScore(userId, days));
                    return;
                case "alerts":
                    Map<String,Object> res = new LinkedHashMap<>();
                    res.put("success", true);
                    res.put("alerts", dao.generateAlerts(userId, days));
                    writeJson(out, res);
                    return;
                case "latest":
                default:
                    Map<String,Object> m = new LinkedHashMap<>();
                    m.put("success", true);
                    m.put("latest", dao.latestSummary(userId));
                    writeJson(out, m);
            }
        }catch(Exception e){
            LOGGER.log(Level.SEVERE, "GET failed", e);
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"error\":\"Server error\"}");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();

        Integer userId = currentUserId(req.getSession(false));
        if(userId == null){
            resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"success\":false,\"error\":\"Not logged in\"}");
            return;
        }
        String action = orEmpty(req.getParameter("action"));
        if(!"log".equals(action)){
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"success\":false,\"error\":\"Unknown action\"}");
            return;
        }
        try{
            LocalDate date = parseDate(req.getParameter("date"), req.getParameter("log_date"));
            Integer heart = parseIntOrNull(req.getParameter("heart_rate"));
            Double weight = parseDoubleOrNull(req.getParameter("weight"), req.getParameter("weight_kg"));
            Double height = parseDoubleOrNull(req.getParameter("height"), req.getParameter("height_cm"));
            Integer stress = parseIntOrNull(req.getParameter("stress_level"));
            String bp = orNull(req.getParameter("blood_pressure"));
            Double temp = parseDoubleOrNull(req.getParameter("body_temp"), req.getParameter("body_temp_c"));

            // Validate ranges (basic)
            if(heart != null && (heart < 30 || heart > 220)) heart = null;
            if(stress != null && (stress < 1 || stress > 10)) stress = null;
            if(date == null) date = LocalDate.now();

            boolean ok = dao.insertEntry(userId, date, heart, weight, height, stress, bp, temp);
            if(ok){
                out.print("{\"success\":true}");
            }else{
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                out.print("{\"success\":false}");
            }
        }catch(Exception e){
            LOGGER.log(Level.SEVERE, "POST failed", e);
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"success\":false,\"error\":\"Server error\"}");
        }
    }

    private Integer currentUserId(HttpSession session){
        if(session == null) return null;
        Object o = session.getAttribute("userId");
        return (o instanceof Integer) ? (Integer)o : null;
    }
    private String orEmpty(String s){ return s==null?"":s; }
    private String orNull(String s){ return (s==null||s.trim().isEmpty())?null:s.trim(); }
    private int parseInt(String s, int def){ try{ return Integer.parseInt(s); }catch(Exception e){ return def; } }
    private Integer parseIntOrNull(String... vals){ for(String v: vals){ if(v!=null && !v.isEmpty()){ try{ return Integer.valueOf(v); }catch(Exception ignore){} } } return null; }
    private Double parseDoubleOrNull(String... vals){ for(String v: vals){ if(v!=null && !v.isEmpty()){ try{ return Double.valueOf(v); }catch(Exception ignore){} } } return null; }
    private LocalDate parseDate(String... vals){ for(String v: vals){ if(v!=null && !v.isEmpty()){ try{ return LocalDate.parse(v); }catch(Exception ignore){} } } return null; }

    private void writeJson(PrintWriter out, Map<String,Object> m){
        out.print(toJson(m));
    }

    // Minimal JSON writer
    private String toJson(Object o){
        if(o == null) return "null";
        if(o instanceof String) return "\"" + escape((String)o) + "\"";
        if(o instanceof Number || o instanceof Boolean) return String.valueOf(o);
        if(o instanceof Map){
            StringBuilder sb = new StringBuilder("{"); boolean first = true;
            for(Map.Entry<?,?> e: ((Map<?,?>)o).entrySet()){
                if(!first) sb.append(','); first=false;
                sb.append(toJson(String.valueOf(e.getKey()))).append(':').append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }
        if(o instanceof Iterable){
            StringBuilder sb = new StringBuilder("["); boolean first=true;
            for(Object e: (Iterable<?>)o){ if(!first) sb.append(','); first=false; sb.append(toJson(e)); }
            return sb.append(']').toString();
        }
        return toJson(String.valueOf(o));
    }
    private String escape(String s){ return s.replace("\\","\\\\").replace("\"","\\\""); }
}
