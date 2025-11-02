package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.*;

public class HostelWellnessServlet extends HttpServlet {
    private final WellnessEnvDAO dao = new WellnessEnvDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json"); resp.setCharacterEncoding("UTF-8"); req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        Integer userId = currentUserId(req.getSession(false)); if(userId==null){ resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED); out.print("{\"success\":false}"); return; }
        String action = val(req.getParameter("action"));
        if(action.equals("routines")){
            Map<String,Object> res = new LinkedHashMap<>(); res.put("success", true); res.put("routines", dao.listRoutines(userId)); out.print(toJson(res)); return;
        }
        if(action.equals("challenges")){
            Map<String,Object> res = new LinkedHashMap<>(); res.put("success", true); res.put("challenges", dao.listChallenges()); out.print(toJson(res)); return;
        }
        if(action.equals("feed")){
            Map<String,Object> res = new LinkedHashMap<>(); res.put("success", true); res.put("feed", dao.wellnessFeed(userId)); out.print(toJson(res)); return;
        }
        if(action.equals("suggest")){
            Map<String,Object> res = new LinkedHashMap<>(); res.put("success", true); res.put("suggestions", dao.suggestions(userId)); out.print(toJson(res)); return;
        }
        out.print("{\"success\":true}");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json"); resp.setCharacterEncoding("UTF-8"); req.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        Integer userId = currentUserId(req.getSession(false)); if(userId==null){ resp.setStatus(HttpServletResponse.SC_UNAUTHORIZED); out.print("{\"success\":false}"); return; }
        String action = val(req.getParameter("action"));
        boolean ok=false;
        switch(action){
            case "add_routine":
                ok = dao.addRoutine(userId, val(req.getParameter("activity")), emptyToNull(req.getParameter("time")));
                break;
            case "toggle_complete":
                ok = dao.toggleComplete(userId, val(req.getParameter("routine_id")));
                break;
            case "create_challenge":
                String name = val(req.getParameter("challenge_name"));
                String parts = req.getParameter("participants");
                List<Integer> ids = new ArrayList<>(); if(parts!=null && !parts.trim().isEmpty()){ for(String p: parts.split(",")){ try{ ids.add(Integer.parseInt(p.trim())); }catch(Exception ignore){} } }
                ok = dao.createChallenge(name, ids);
                break;
            case "join_challenge":
                ok = dao.joinChallenge(userId, val(req.getParameter("challenge_id")));
                break;
            case "update_progress":
                int delta = 1; try{ delta = Integer.parseInt(req.getParameter("delta")); }catch(Exception ignore){}
                ok = dao.updateProgress(userId, val(req.getParameter("challenge_id")), delta);
                break;
            default:
                resp.setStatus(HttpServletResponse.SC_BAD_REQUEST); out.print("{\"success\":false,\"error\":\"Unknown action\"}"); return;
        }
        if(ok) out.print("{\"success\":true}"); else { resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR); out.print("{\"success\":false}"); }
    }

    private Integer currentUserId(HttpSession s){ if(s==null) return null; Object o=s.getAttribute("userId"); return (o instanceof Integer)?(Integer)o:null; }
    private String val(String s){ return s==null?"":s.trim(); }
    private String emptyToNull(String s){ return (s==null||s.trim().isEmpty())? null : s.trim(); }

    private String toJson(Object o){
        if(o==null) return "null";
        if(o instanceof String) return "\""+((String)o).replace("\\","\\\\").replace("\"","\\\"")+"\"";
        if(o instanceof Number || o instanceof Boolean) return String.valueOf(o);
        if(o instanceof java.util.Map){ StringBuilder sb=new StringBuilder("{"); boolean f=true; for(java.util.Map.Entry<?,?> e: ((java.util.Map<?,?>)o).entrySet()){ if(!f) sb.append(','); f=false; sb.append(toJson(String.valueOf(e.getKey()))).append(':').append(toJson(e.getValue())); } return sb.append('}').toString(); }
        if(o instanceof Iterable){ StringBuilder sb=new StringBuilder("["); boolean f=true; for(Object e: (Iterable<?>)o){ if(!f) sb.append(','); f=false; sb.append(toJson(e)); } return sb.append(']').toString(); }
        return toJson(String.valueOf(o));
    }
}
