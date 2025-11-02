package com.mywellness;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.List;

public class LogServlet extends HttpServlet {
    private static final Logger LOGGER = Logger.getLogger(LogServlet.class.getName());
    private final WellnessDAO dao = new WellnessDAO();

    @Override
    public void init() throws ServletException {
        super.init();
        // Ensure DB has required columns for mental wellness tracking (idempotent)
        dao.ensureSchema();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if(session == null || session.getAttribute("userId") == null){
            resp.setStatus(401);
            out.print("{\"success\":false,\"code\":401,\"error\":\"Not authenticated\"}");
            return;
        }
        int userId = (Integer) session.getAttribute("userId");
    List<WellnessLog> latest = dao.latestLogs(userId, 10);
        List<WellnessDAO.ActivityCount> act = dao.activityFrequency(userId, 10);
        List<WellnessDAO.MoodPoint> mood = dao.moodTrend(userId, 60);
    List<WellnessDAO.DoublePoint> bmi = dao.bmiTrend(userId, 60);
    List<WellnessDAO.DoublePoint> sleep = dao.sleepTrend(userId, 60);
        StringBuilder sb = new StringBuilder();
        sb.append("{\"success\":true,");
        // latest logs
        sb.append("\"latestLogs\":[");
        for(int i=0;i<latest.size();i++){
            WellnessLog l = latest.get(i);
            if(i>0) sb.append(',');
                        sb.append('{')
                            .append("\"log_date\":\"").append(l.getLogDate()).append("\",")
                            .append("\"mood\":").append(l.getMood()).append(',')
                            .append("\"stress_level\":").append(l.getStressLevel()==null?"null":l.getStressLevel().toString()).append(',')
                            .append("\"activity\":\"").append(escape(l.getActivity())).append("\",")
                            .append("\"activity_duration\":").append(l.getActivityDuration()==null?"null":l.getActivityDuration().toString()).append(',')
                            .append("\"sleep_hours\":").append(l.getSleepHours()==null?"null":l.getSleepHours().toString()).append(',')
                            .append("\"bmi\":").append(l.getBmi()==null?"null":l.getBmi().toString()).append(',')
                            .append("\"notes\":\"").append(escape(nullToEmpty(l.getNotes()))).append("\"}");
        }
        sb.append(']');
        // activity frequency
        sb.append(",\"activityFrequency\":[");
        for(int i=0;i<act.size();i++){
            WellnessDAO.ActivityCount a = act.get(i);
            if(i>0) sb.append(',');
            sb.append('{')
              .append("\"activity\":\"").append(escape(a.activity)).append("\",")
              .append("\"count\":").append(a.count)
              .append('}');
        }
        sb.append(']');
        // mood trend
        sb.append(",\"moodTrend\":[");
        for(int i=0;i<mood.size();i++){
            WellnessDAO.MoodPoint m = mood.get(i);
            if(i>0) sb.append(',');
            sb.append('{')
              .append("\"log_date\":\"").append(m.date).append("\",")
              .append("\"mood_score\":").append(m.moodScore)
              .append('}');
        }
        sb.append(']');
                // bmi trend
                sb.append(",\"bmiTrend\":[");
                for(int i=0;i<bmi.size();i++){
                        WellnessDAO.DoublePoint m = bmi.get(i);
                        if(i>0) sb.append(',');
                        sb.append('{')
                            .append("\"log_date\":\"").append(m.date).append("\",")
                            .append("\"bmi\":").append(m.value == null ? "null" : m.value)
                            .append('}');
                }
                sb.append(']');
                // sleep trend
                sb.append(",\"sleepTrend\":[");
                for(int i=0;i<sleep.size();i++){
                        WellnessDAO.DoublePoint m = sleep.get(i);
                        if(i>0) sb.append(',');
                        sb.append('{')
                            .append("\"log_date\":\"").append(m.date).append("\",")
                            .append("\"sleep_hours\":").append(m.value == null ? "null" : m.value)
                            .append('}');
                }
                sb.append(']');
        sb.append('}');
        out.print(sb.toString());
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        PrintWriter out = resp.getWriter();
        HttpSession session = req.getSession(false);
        if(session == null || session.getAttribute("userId") == null){
            resp.setStatus(401);
            out.print("{\"success\":false,\"code\":401,\"error\":\"Not authenticated\"}");
            return;
        }
        int userId = (Integer) session.getAttribute("userId");
        String dateStr = req.getParameter("log_date");
        String moodStr = req.getParameter("mood");
    String activity = req.getParameter("activity");
        String notes = req.getParameter("notes");
    String stressStr = req.getParameter("stress_level");
        String actDurStr = req.getParameter("activity_duration");
        String sleepStr = req.getParameter("sleep_hours");
        String hStr = req.getParameter("height_cm");
        String wStr = req.getParameter("weight_kg");
        String bmiStr = req.getParameter("bmi");
        if(dateStr == null || moodStr == null || activity == null){
            out.print("{\"success\":false,\"error\":\"Missing fields\"}");
            return;
        }
        try{
            Date d = Date.valueOf(dateStr);
            int mood = Integer.parseInt(moodStr);
            Integer actDur = parseIntOrNull(actDurStr);
            Integer stressLevel = parseIntOrNull(stressStr);
            Double sleepHours = parseDblOrNull(sleepStr);
            Double heightCm = parseDblOrNull(hStr);
            Double weightKg = parseDblOrNull(wStr);
            Double bmi = parseDblOrNull(bmiStr);
            boolean ok = dao.insertLog(userId, d, mood, stressLevel, activity, actDur, notes, sleepHours, heightCm, weightKg, bmi);
            out.print(ok ? "{\"success\":true}" : "{\"success\":false,\"error\":\"Insert failed\"}");
        }catch(Exception e){
            LOGGER.log(Level.WARNING, "Failed to create log", e);
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"success\":false,\"error\":\"Invalid input\"}");
        }
    }

    private String escape(String s){
        return s == null ? "" : s.replace("\\","\\\\").replace("\"","\\\"");
    }
    private String nullToEmpty(String s){ return s == null ? "" : s; }
    private Integer parseIntOrNull(String s){ try{ return (s==null||s.isEmpty())?null:Integer.parseInt(s);}catch(Exception e){ return null; } }
    private Double parseDblOrNull(String s){ try{ return (s==null||s.isEmpty())?null:Double.parseDouble(s);}catch(Exception e){ return null; } }
}
