package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GoalsServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(GoalsServlet.class.getName());
    private final WellnessDAO dao = new WellnessDAO();

    @Override
    public void init() throws ServletException {
        super.init();
        // Ensure goals table exists (idempotent). If DB is down, this will log and continue.
        try { dao.ensureGoalsSchema(); } catch (Exception e) { LOGGER.log(Level.FINE, "ensure goals schema", e); }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            resp.setStatus(401);
            out.print("{\"success\":false,\"code\":401,\"error\":\"Not authenticated\"}");
            return;
        }
        int userId = (Integer) session.getAttribute("userId");

        String action = req.getParameter("action");
        if (action != null && action.equalsIgnoreCase("suggest")) {
            // Provide AI-like suggestions based on recent averages and current goals
            out.print(suggestionsJson(userId));
            return;
        }
        List<WellnessDAO.GoalItem> items = dao.listGoals(userId);
        StringBuilder sb = new StringBuilder();
        sb.append("{\"success\":true,\"goals\":[");
        for (int i=0;i<items.size();i++){
            WellnessDAO.GoalItem g = items.get(i);
            if (i>0) sb.append(',');
            double pct = g.target <= 0 ? 0 : Math.min(100.0, Math.round((g.progress/g.target)*100.0));
            String status = pct >= 100.0 ? "Achieved" : (pct >= 70.0 ? "In Progress" : "In Progress");
            String message = pct >= 100.0 ? "You smashed your goal today 🎯" : (pct >= 70.0 ? "Keep going! You’re almost there 💪" : "Small steps add up—stay consistent.");
            sb.append('{')
              .append("\"goal_id\":").append(g.id).append(',')
              .append("\"goal_name\":\"").append(escape(g.name)).append("\",")
              .append("\"target_value\":").append(g.target).append(',')
              .append("\"progress\":").append(g.progress).append(',')
              .append("\"percent\":").append(pct).append(',')
              .append("\"status\":\"").append(status).append("\",")
              .append("\"message\":\"").append(escape(message)).append("\"")
              .append('}');
        }
        // Lightweight rotation quotes
        sb.append("],\"quotes\":[\"Small steps make big changes.\",\"Progress, not perfection.\",\"Consistency beats intensity.\",\"You’re stronger than you think.\"]}");
        out.print(sb.toString());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) { resp.setStatus(401); out.print("{\"success\":false}"); return; }
        int userId = (Integer) session.getAttribute("userId");
        String name = req.getParameter("goal_name");
        String t = req.getParameter("target_value");
        if (name == null || t == null) { out.print("{\"success\":false,\"error\":\"Missing fields\"}"); return; }
        try{
            double target = Double.parseDouble(t);
            boolean ok = dao.createGoal(userId, name, target);
            out.print(ok?"{\"success\":true}":"{\"success\":false}");
        }catch(Exception e){ LOGGER.log(Level.WARNING, "create goal", e); resp.setStatus(400); out.print("{\"success\":false}"); }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) { resp.setStatus(401); out.print("{\"success\":false}"); return; }
        int userId = (Integer) session.getAttribute("userId");
        String gid = req.getParameter("goal_id");
        String p = req.getParameter("progress");
        try{
            int goalId = Integer.parseInt(gid);
            double progress = Double.parseDouble(p);
            boolean ok = dao.updateGoalProgress(userId, goalId, progress);
            out.print(ok?"{\"success\":true}":"{\"success\":false}");
        }catch(Exception e){ resp.setStatus(400); out.print("{\"success\":false}"); }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute("userId") == null) { resp.setStatus(401); out.print("{\"success\":false}"); return; }
        int userId = (Integer) session.getAttribute("userId");
        String gid = req.getParameter("goal_id");
        try{ int goalId = Integer.parseInt(gid); boolean ok = dao.deleteGoal(userId, goalId); out.print(ok?"{\"success\":true}":"{\"success\":false}"); }
        catch(Exception e){ resp.setStatus(400); out.print("{\"success\":false}"); }
    }

    private String escape(String s){ return s==null?"":s.replace("\\","\\\\").replace("\"","\\\""); }

    private String suggestionsJson(int userId){
        // Use recent weekly averages to propose gentle, achievable goals
        try {
            java.util.Map<String,Object> weekly = new PhysicalDAO().weeklySummary(userId);
            StringBuilder sb = new StringBuilder();
            sb.append("{\"success\":true,\"suggestions\":[");
            boolean first = true;
            // Steps
            first = appendSuggestion(sb, first, "Steps", weekly, "steps", 500, 300, 10000, 2000, 1000);
            // Sleep (hours)
            first = appendSuggestion(sb, first, "Sleep", weekly, "sleep", 0.5, 0.25, 9.0, 6.0, 0.5);
            // Nutrition calories (daily cap)
            first = appendSuggestion(sb, first, "Calories", weekly, "calories", -100, -50, 2200, 1600, 50);
            // Hydration (liters -> convert from ml avg)
            // weekly sleep/steps map uses raw averages; for water we stored water_ml as weekly_avg
            @SuppressWarnings("unchecked") java.util.Map<String,Object> hyd = (java.util.Map<String,Object>) weekly.get("hydration");
            Double wavg = hyd == null ? null : (Double) hyd.get("weekly_avg");
            if (wavg != null) {
                double liters = Math.max(1.5, Math.min(3.5, Math.round((wavg/1000.0 + 0.25)*10.0)/10.0));
                if (!first) sb.append(','); first = false;
                sb.append('{').append("\"goal_name\":\"water\",")
                  .append("\"label\":\"Hydration\",")
                  .append("\"suggested_value\":").append(liters)
                  .append('}');
            }
            sb.append("]}");
            return sb.toString();
        } catch (Exception e){
            LOGGER.log(Level.FINE, "suggestions failed", e);
            return "{\"success\":false}";
        }
    }

    private boolean appendSuggestion(StringBuilder sb, boolean first, String label, java.util.Map<String,Object> weekly, String key, double bump, double minBump, double maxCap, double minCap, double roundTo){
        try {
            @SuppressWarnings("unchecked") java.util.Map<String,Object> m = (java.util.Map<String,Object>) weekly.get(key);
            Double avg = m == null ? null : (Double) m.get("weekly_avg");
            Double goal = m == null ? null : (Double) m.get("goal");
            if (avg == null && goal == null) return first;
            double base = avg != null ? avg : (goal != null ? goal : minCap);
            double target = base + bump;
            if (goal != null && avg != null && avg >= goal * 0.95) target = goal + Math.max(minBump, bump/2);
            if (label.equals("Calories")) { // for calories, suggest downward if too high
                target = Math.max(minCap, Math.min(maxCap, base + bump));
            } else {
                target = Math.max(minCap, Math.min(maxCap, target));
            }
            // round to nearest increment
            if (roundTo > 0) target = Math.round(target / roundTo) * roundTo;
            if (!first) sb.append(','); first = false;
            String goalName = key.equals("steps")?"steps": key.equals("sleep")?"sleep": key.equals("calories")?"calories":"";
            sb.append('{').append("\"goal_name\":\"").append(goalName).append("\",")
              .append("\"label\":\"").append(label).append("\",")
              .append("\"suggested_value\":").append(target)
              .append('}');
            return first;
        } catch (Exception e){ return first; }
    }
}
