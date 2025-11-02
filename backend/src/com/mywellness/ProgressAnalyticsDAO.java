package com.mywellness;

import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProgressAnalyticsDAO {
    private static final Logger LOGGER = Logger.getLogger(ProgressAnalyticsDAO.class.getName());

    public void ensureSchema(){
        String ddl = "CREATE TABLE IF NOT EXISTS progress_analytics ("+
                "analytics_id VARCHAR(36) PRIMARY KEY,"+
                "user_id INT NOT NULL,"+
                "date_range VARCHAR(64) NOT NULL,"+
                "steps_progress DOUBLE NULL,"+
                "sleep_progress DOUBLE NULL,"+
                "water_progress DOUBLE NULL,"+
                "health_score DOUBLE NULL,"+
                "insights TEXT NULL,"+
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"+
                "INDEX idx_user_created (user_id, created_at)"+
                ")";
        try(Connection con = DBConnection.getConnection(); Statement st = con.createStatement()){
            st.executeUpdate(ddl);
        }catch(Exception e){
            LOGGER.log(Level.WARNING, "ensureSchema progress_analytics failed", e);
        }
    }

    public Map<String,Object> getProgress(int userId, String view){
        ensureSchema();
        String range = view==null?"weekly":view.toLowerCase(Locale.ROOT);
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("comparison", range);

        // Line charts - last 30 days (daily aggregates)
        out.put("charts", lineCharts(userId, 30));
        // Pie nutrients - last 7 days
        out.put("nutrients", nutrientPie(userId, 7));
        // Weekly bars - last 5 weeks
        out.put("weeklyBars", weeklyBars(userId, 5));

        // Progress % current vs last period (weekly)
        Map<String,Double> prog = progressPercents(userId);
        out.put("progress", prog);
        out.put("health_score", healthScore(userId));

        // Highlights and badges
        out.put("highlights", highlights(userId));
        out.put("badges", badges(userId));
        out.put("quote", motivational(prog));
        out.put("insights", aiInsights(userId, prog));
        return out;
    }

    private Map<String,Object> lineCharts(int userId, int days){
        Map<String,Object> charts = new LinkedHashMap<>();
        charts.put("steps", dailySeries(userId, days, "SELECT log_date, SUM(COALESCE(steps,0)) v FROM fitness_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC"));
        charts.put("sleep", dailySeries(userId, days, "SELECT log_date, AVG(hours) v FROM sleep_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC"));
        charts.put("calories", dailySeries(userId, days, "SELECT log_date, SUM(COALESCE(calories,0)) v FROM nutrition_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC"));
        charts.put("water", dailySeries(userId, days, "SELECT log_date, SUM(COALESCE(water_ml,0)) v FROM hydration_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC"));
        return charts;
    }
    private Map<String,Object> dailySeries(int userId, int days, String sql){
        List<String> labels = new ArrayList<>(); List<Double> data = new ArrayList<>();
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); ps.setInt(2, Math.max(1,days));
            try(ResultSet rs = ps.executeQuery()){
                while(rs.next()){ labels.add(rs.getDate(1).toString()); data.add(rs.getDouble(2)); }
            }
        }catch(Exception e){ LOGGER.log(Level.FINE, "dailySeries failed", e); }
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("labels", labels); m.put("data", data);
        return m;
    }

    private Map<String,Object> nutrientPie(int userId, int days){
        double protein=0, carbs=0, fat=0;
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT SUM(COALESCE(protein_g,0)) p, SUM(COALESCE(carbs_g,0)) c, SUM(COALESCE(fat_g,0)) f FROM nutrition_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY)")){
            ps.setInt(1, userId); ps.setInt(2, Math.max(1,days));
            try(ResultSet rs = ps.executeQuery()){ if(rs.next()){ protein=rs.getDouble("p"); carbs=rs.getDouble("c"); fat=rs.getDouble("f"); } }
        }catch(Exception e){ LOGGER.log(Level.FINE, "nutrientPie failed", e); }
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("labels", Arrays.asList("Protein","Carbs","Fat"));
        m.put("data", Arrays.asList(protein, carbs, fat));
        return m;
    }

    private Map<String,Object> weeklyBars(int userId, int weeks){
        List<String> labels = new ArrayList<>();
        List<Double> steps = new ArrayList<>();
        List<Double> sleep = new ArrayList<>();
        List<Double> water = new ArrayList<>();
        // For last N weeks, compute aggregates per week
        LocalDate now = LocalDate.now();
        for(int i=weeks-1;i>=0;i--){
            LocalDate start = now.minusWeeks(i).with(DayOfWeek.MONDAY);
            LocalDate end = start.plusDays(6);
            labels.add(start.getMonth().name().substring(0,3)+" "+start.getDayOfMonth()+"–"+end.getDayOfMonth());
            steps.add(sumRange(userId, "SELECT SUM(COALESCE(steps,0)) s FROM fitness_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", start, end));
            sleep.add(avgRange(userId, "SELECT AVG(hours) s FROM sleep_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", start, end));
            water.add(sumRange(userId, "SELECT SUM(COALESCE(water_ml,0)) s FROM hydration_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", start, end));
        }
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("labels", labels); m.put("steps", steps); m.put("sleep", sleep); m.put("water", water);
        return m;
    }

    private double sumRange(int userId, String sql, LocalDate start, LocalDate end){
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); ps.setDate(2, java.sql.Date.valueOf(start)); ps.setDate(3, java.sql.Date.valueOf(end));
            try(ResultSet rs = ps.executeQuery()){ if(rs.next()) return rs.getDouble(1); }
        }catch(Exception ignored){}
        return 0.0;
    }
    private double avgRange(int userId, String sql, LocalDate start, LocalDate end){
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); ps.setDate(2, java.sql.Date.valueOf(start)); ps.setDate(3, java.sql.Date.valueOf(end));
            try(ResultSet rs = ps.executeQuery()){ if(rs.next()) return rs.getDouble(1); }
        }catch(Exception ignored){}
        return 0.0;
    }

    private Map<String,Double> progressPercents(int userId){
        LocalDate thisStart = LocalDate.now().with(DayOfWeek.MONDAY);
        LocalDate thisEnd = thisStart.plusDays(6);
        LocalDate lastStart = thisStart.minusWeeks(1);
        LocalDate lastEnd = thisStart.minusDays(1);

        double stepsThis = sumRange(userId, "SELECT SUM(COALESCE(steps,0)) FROM fitness_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", thisStart, thisEnd);
        double stepsLast = sumRange(userId, "SELECT SUM(COALESCE(steps,0)) FROM fitness_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", lastStart, lastEnd);
        double sleepThis = avgRange(userId, "SELECT AVG(hours) FROM sleep_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", thisStart, thisEnd);
        double sleepLast = avgRange(userId, "SELECT AVG(hours) FROM sleep_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", lastStart, lastEnd);
        double waterThis = sumRange(userId, "SELECT SUM(COALESCE(water_ml,0)) FROM hydration_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", thisStart, thisEnd);
        double waterLast = sumRange(userId, "SELECT SUM(COALESCE(water_ml,0)) FROM hydration_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", lastStart, lastEnd);

        Map<String,Double> m = new LinkedHashMap<>();
        m.put("steps_progress", pct(stepsThis, stepsLast));
        m.put("sleep_progress", pct(sleepThis, sleepLast));
        m.put("water_progress", pct(waterThis, waterLast));
        return m;
    }
    private double pct(double cur, double prev){
        if(prev == 0) return cur>0? 100.0 : 0.0;
        return ((cur - prev)/prev)*100.0;
    }

    private double healthScore(int userId){
        // Simple composition of recent metrics
        LocalDate start = LocalDate.now().minusDays(7);
        double avgHr = 75; // placeholder if heart rate not available
        // sleep avg
        double sleep = avgRange(userId, "SELECT AVG(hours) FROM sleep_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", start, LocalDate.now());
        // steps avg per day
        double steps7 = sumRange(userId, "SELECT SUM(COALESCE(steps,0)) FROM fitness_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", start, LocalDate.now());
        double stepsAvg = steps7/7.0;
        // hydration avg per day (L)
        double water7 = sumRange(userId, "SELECT SUM(COALESCE(water_ml,0)) FROM hydration_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", start, LocalDate.now());
        double waterL = (water7/7.0)/1000.0;
        double idealBmi = 22.0; // BMI unavailable here
        double score = ((idealBmi - Math.abs(22.0 - idealBmi)) + (100 - Math.abs(avgHr - 75)) + (10 - Math.abs(7.5 - Math.max(0,sleep))))/3.0;
        // Nudge score by steps/hydration
        score += Math.min(10, (stepsAvg-6000)/1000.0);
        score += Math.min(10, (waterL-2.0)*5);
        return Math.max(0, Math.min(100, score));
    }

    private List<String> highlights(int userId){
        List<String> out = new ArrayList<>();
        // Hydration streak (>=2000 ml)
        int streak = hydrationStreak(userId);
        if(streak>=3) out.add(streak+"-day hydration streak 💧");
        // Workout minutes in last 7 days
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT SUM(COALESCE(workout_minutes,0)) FROM fitness_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL 7 DAY)")){
            ps.setInt(1, userId); try(ResultSet rs = ps.executeQuery()){ if(rs.next()){ int m=rs.getInt(1); if(m>0) out.add(m+" minutes of workouts 🏋️‍♂️"); }}
        }catch(Exception ignored){}
        // Sleep improvement text
        Map<String,Double> prog = progressPercents(userId);
        Double sp = prog.get("sleep_progress"); if(sp!=null && sp>0) out.add("Sleep consistency improved by "+String.format(Locale.US, "%.0f", sp)+"% 😴");
        if(out.isEmpty()) out.add("Kept your routine steady this week ✅");
        return out.size()>3 ? out.subList(0,3) : out;
    }
    private int hydrationStreak(int userId){
        int streak=0; LocalDate d=LocalDate.now();
        for(int i=0;i<14;i++){
            double v = sumRange(userId, "SELECT SUM(COALESCE(water_ml,0)) FROM hydration_logs WHERE user_id=? AND log_date BETWEEN ? AND ?", d.minusDays(i), d.minusDays(i));
            if(v>=2000) streak++; else break;
        }
        return streak;
    }

    private List<String> badges(int userId){
        // Simple consistency badge from streaks and averages
        int streak = hydrationStreak(userId);
        List<String> b = new ArrayList<>();
        if(streak>=7) b.add("Gold Hydration"); else if(streak>=4) b.add("Silver Hydration"); else if(streak>=2) b.add("Bronze Hydration");
        return b;
    }

    private String motivational(Map<String,Double> prog){
        double steps = prog.getOrDefault("steps_progress", 0.0);
        if(steps>0) return "Nice! Step count trending up—keep walking 🚶‍♂️";
        if(steps<0) return "Step count dipped—consider an evening walk.";
        return "Consistency builds results—one day at a time.";
    }

    private List<String> aiInsights(int userId, Map<String,Double> prog){
        List<String> list = new ArrayList<>();
        Double s = prog.get("sleep_progress"); if(s!=null && s>0) list.add("You've improved sleep consistency this week!");
        Double w = prog.get("water_progress"); if(w!=null && w>0) list.add("Hydration improved—great job staying on track.");
        Double st = prog.get("steps_progress"); if(st!=null && st<0) list.add("Step count dropped slightly—try a short evening walk.");
        if(list.isEmpty()) list.add("Steady progress—keep going ✨");
        return list;
    }

    public void storeSnapshot(int userId, Map<String,Double> prog){
        ensureSchema();
        LocalDate start = LocalDate.now().with(DayOfWeek.MONDAY), end = start.plusDays(6);
        String range = start.format(DateTimeFormatter.ofPattern("MMM d")) + "–" + end.format(DateTimeFormatter.ofPattern("d"));
        String sql = "INSERT INTO progress_analytics (analytics_id,user_id,date_range,steps_progress,sleep_progress,water_progress,health_score,insights) VALUES (?,?,?,?,?,?,?,?)";
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setString(1, UUID.randomUUID().toString());
            ps.setInt(2, userId);
            ps.setString(3, range);
            ps.setObject(4, prog.get("steps_progress"));
            ps.setObject(5, prog.get("sleep_progress"));
            ps.setObject(6, prog.get("water_progress"));
            ps.setDouble(7, healthScore(userId));
            ps.setString(8, String.join("; ", aiInsights(userId, prog)));
            ps.executeUpdate();
        }catch(Exception e){ LOGGER.log(Level.FINE, "storeSnapshot failed", e); }
    }
}
