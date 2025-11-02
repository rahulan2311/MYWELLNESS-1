package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.Map;

public class PhysicalServlet extends HttpServlet {
    private final PhysicalDAO dao = new PhysicalDAO();

    @Override
    public void init() throws ServletException {
        super.init();
        dao.ensureSchema();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null){ resp.setStatus(401); out.print("{\"success\":false,\"code\":401}"); return; }
        int userId = (Integer) session.getAttribute("userId");
        String action = param(req, "action", "analytics");
        if ("analytics".equalsIgnoreCase(action)){
            int days = parseInt(param(req, "days", "7"), 7);
            Map<String,Object> data = dao.analytics(userId, days);
            out.print(JsonUtil.ok(data));
        } else if ("insights".equalsIgnoreCase(action)){
            int days = parseInt(param(req, "days", "14"), 14);
            List<String> ins = dao.generateInsights(userId, days);
            out.print(JsonUtil.ok("insights", ins));
        } else {
            out.print("{\"success\":false,\"error\":\"Unknown action\"}");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null){ resp.setStatus(401); out.print("{\"success\":false,\"code\":401}"); return; }
        int userId = (Integer) session.getAttribute("userId");
        String action = param(req, "action", "log");
        boolean ok = false;
        try {
        if ("log".equalsIgnoreCase(action)){
                String type = param(req, "type", "");
                java.sql.Date d = java.sql.Date.valueOf(param(req, "log_date", java.time.LocalDate.now().toString()));
                switch (type.toLowerCase()){
                    case "fitness":
            ok = dao.insertFitness(userId, d,
                                parseIntOrNull(req.getParameter("steps")),
                parseIntOrNull(req.getParameter("workout_minutes")),
                req.getParameter("workout_type"),
                parseDblOrNull(req.getParameter("calories_burned")));
                        break;
                    case "nutrition":
            ok = dao.insertNutrition(userId, d,
                req.getParameter("meal_type"),
                req.getParameter("food_item"),
                                parseIntOrNull(req.getParameter("calories")),
                                parseDblOrNull(req.getParameter("protein_g")),
                                parseDblOrNull(req.getParameter("carbs_g")),
                                parseDblOrNull(req.getParameter("fat_g")));
                        break;
                    case "sleep":
            ok = dao.insertSleep(userId, d,
                parseDblOrNull(req.getParameter("hours")),
                parseIntOrNull(req.getParameter("quality")),
                req.getParameter("quality_text"),
                parseTimeOrNull(req.getParameter("bedtime")),
                parseTimeOrNull(req.getParameter("wakeup_time")));
                        break;
                    case "hydration":
                        ok = dao.insertHydration(userId, d,
                                parseIntOrNull(req.getParameter("water_ml")));
                        break;
                    default:
                        out.print("{\"success\":false,\"error\":\"Unknown type\"}"); return;
                }
                out.print(ok?"{\"success\":true}":"{\"success\":false}");
            } else if ("summary".equalsIgnoreCase(action)){
                var sum = dao.weeklySummary(userId);
                out.print(JsonUtil.ok(sum));
            } else {
                out.print("{\"success\":false,\"error\":\"Unknown action\"}");
            }
        } catch (Exception e){
            resp.setStatus(400);
            out.print("{\"success\":false,\"error\":\"Invalid input\"}");
        }
    }

    private static String param(HttpServletRequest req, String k, String def){ String v=req.getParameter(k); return (v==null||v.isEmpty())?def:v; }
    private static Integer parseIntOrNull(String s){ try{ return (s==null||s.isEmpty())?null:Integer.parseInt(s);}catch(Exception e){ return null; } }
    private static Double parseDblOrNull(String s){ try{ return (s==null||s.isEmpty())?null:Double.parseDouble(s);}catch(Exception e){ return null; } }
    private static int parseInt(String s, int d){ try{ return Integer.parseInt(s);}catch(Exception e){ return d; } }
    private static java.sql.Time parseTimeOrNull(String s){ try{ return (s==null||s.isEmpty())?null:java.sql.Time.valueOf(s+ (s.length()==5?":00":"")); }catch(Exception e){ return null; } }
}

class JsonUtil {
    static String ok(Map<String,?> map){
        StringBuilder sb=new StringBuilder(); sb.append("{\"success\":true");
        for (Map.Entry<String,?> e: map.entrySet()){
            sb.append(',').append('"').append(esc(e.getKey())).append('"').append(':').append(toJson(e.getValue()));
        }
        sb.append('}'); return sb.toString();
    }
    static String ok(String key, Object val){ return "{\"success\":true,"+ '"'+esc(key)+'"'+":"+toJson(val)+"}"; }
    @SuppressWarnings("unchecked")
    static String toJson(Object v){
        if (v==null) return "null";
        if (v instanceof Number || v instanceof Boolean) return String.valueOf(v);
        if (v instanceof String) return '"'+esc((String)v)+'"';
        if (v instanceof Map){
            StringBuilder sb=new StringBuilder(); sb.append('{'); boolean first=true;
            for (Map.Entry<String,?> e: ((Map<String,?>)v).entrySet()){
                if (!first) sb.append(','); first=false;
                sb.append('"').append(esc(e.getKey())).append('"').append(':').append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }
        if (v instanceof Iterable){
            StringBuilder sb=new StringBuilder(); sb.append('['); boolean first=true;
            for (Object o: (Iterable<?>)v){ if (!first) sb.append(','); first=false; sb.append(toJson(o)); }
            return sb.append(']').toString();
        }
        return '"'+esc(String.valueOf(v))+'"';
    }
    static String esc(String s){ return s==null?"":s.replace("\\","\\\\").replace("\"","\\\""); }
}
