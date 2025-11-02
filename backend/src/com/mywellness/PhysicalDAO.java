package com.mywellness;

import java.sql.*;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PhysicalDAO {
    private static final Logger LOGGER = Logger.getLogger(PhysicalDAO.class.getName());

    public void ensureSchema() {
        try (Connection con = DBConnection.getConnection(); Statement st = con.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS fitness_logs ("+
                    "id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "user_id INT NOT NULL, "+
                    "log_date DATE NOT NULL, "+
                    "steps INT NULL, "+
                    "workout_minutes INT NULL, "+
                    "workout_type VARCHAR(64) NULL, "+
                    "calories_burned DOUBLE NULL, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS nutrition_logs ("+
                    "id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "user_id INT NOT NULL, "+
                    "log_date DATE NOT NULL, "+
            "meal_type VARCHAR(32) NULL, "+
            "food_item VARCHAR(128) NULL, "+
                    "calories INT NULL, "+
                    "protein_g DOUBLE NULL, "+
                    "carbs_g DOUBLE NULL, "+
                    "fat_g DOUBLE NULL, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS sleep_logs ("+
                    "id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "user_id INT NOT NULL, "+
                    "log_date DATE NOT NULL, "+
                    "hours DOUBLE NULL, "+
            "quality INT NULL, "+
            "quality_text VARCHAR(16) NULL, "+
            "bedtime TIME NULL, "+
            "wakeup_time TIME NULL, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS hydration_logs ("+
                    "id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "user_id INT NOT NULL, "+
                    "log_date DATE NOT NULL, "+
                    "water_ml INT NULL, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS insights ("+
                    "id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "user_id INT NOT NULL, "+
                    "module VARCHAR(32) NOT NULL, "+
                    "text VARCHAR(512) NOT NULL, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "ensureSchema (physical) failed", e);
        }
        // Attempt to add new columns idempotently (ignore failures if exist)
        try (Connection con = DBConnection.getConnection(); Statement st = con.createStatement()){
            try { st.executeUpdate("ALTER TABLE fitness_logs ADD COLUMN workout_type VARCHAR(64) NULL AFTER workout_minutes"); } catch (SQLException ignored) {}
            try { st.executeUpdate("ALTER TABLE nutrition_logs ADD COLUMN meal_type VARCHAR(32) NULL AFTER log_date"); } catch (SQLException ignored) {}
            try { st.executeUpdate("ALTER TABLE nutrition_logs ADD COLUMN food_item VARCHAR(128) NULL AFTER meal_type"); } catch (SQLException ignored) {}
            try { st.executeUpdate("ALTER TABLE sleep_logs ADD COLUMN quality_text VARCHAR(16) NULL AFTER quality"); } catch (SQLException ignored) {}
            try { st.executeUpdate("ALTER TABLE sleep_logs ADD COLUMN bedtime TIME NULL AFTER quality_text"); } catch (SQLException ignored) {}
            try { st.executeUpdate("ALTER TABLE sleep_logs ADD COLUMN wakeup_time TIME NULL AFTER bedtime"); } catch (SQLException ignored) {}
        } catch (Exception e){ LOGGER.log(Level.FINE, "ensureSchema alters (physical) non-fatal", e); }
    }

    public boolean insertFitness(int userId, java.sql.Date date, Integer steps, Integer workoutMinutes, String workoutType, Double caloriesBurned) {
        String sql = "INSERT INTO fitness_logs (user_id, log_date, steps, workout_minutes, workout_type, calories_burned) VALUES (?,?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId); ps.setDate(2, date);
            if (steps==null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, steps);
            if (workoutMinutes==null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, workoutMinutes);
            if (workoutType==null || workoutType.isEmpty()) ps.setNull(5, Types.VARCHAR); else ps.setString(5, workoutType);
            if (caloriesBurned==null) ps.setNull(6, Types.DOUBLE); else ps.setDouble(6, caloriesBurned);
            return ps.executeUpdate()>0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "insertFitness failed", e); return false; }
    }

    public boolean insertNutrition(int userId, java.sql.Date date, String mealType, String foodItem, Integer calories, Double protein, Double carbs, Double fat) {
        String sql = "INSERT INTO nutrition_logs (user_id, log_date, meal_type, food_item, calories, protein_g, carbs_g, fat_g) VALUES (?,?,?,?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId); ps.setDate(2, date);
            if (mealType==null || mealType.isEmpty()) ps.setNull(3, Types.VARCHAR); else ps.setString(3, mealType);
            if (foodItem==null || foodItem.isEmpty()) ps.setNull(4, Types.VARCHAR); else ps.setString(4, foodItem);
            if (calories==null) ps.setNull(5, Types.INTEGER); else ps.setInt(5, calories);
            if (protein==null) ps.setNull(6, Types.DOUBLE); else ps.setDouble(6, protein);
            if (carbs==null) ps.setNull(7, Types.DOUBLE); else ps.setDouble(7, carbs);
            if (fat==null) ps.setNull(8, Types.DOUBLE); else ps.setDouble(8, fat);
            return ps.executeUpdate()>0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "insertNutrition failed", e); return false; }
    }

    public boolean insertSleep(int userId, java.sql.Date date, Double hours, Integer quality, String qualityText, java.sql.Time bedtime, java.sql.Time wakeup) {
        String sql = "INSERT INTO sleep_logs (user_id, log_date, hours, quality, quality_text, bedtime, wakeup_time) VALUES (?,?,?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId); ps.setDate(2, date);
            if (hours==null) ps.setNull(3, Types.DOUBLE); else ps.setDouble(3, hours);
            if (quality==null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, quality);
            if (qualityText==null || qualityText.isEmpty()) ps.setNull(5, Types.VARCHAR); else ps.setString(5, qualityText);
            if (bedtime==null) ps.setNull(6, Types.TIME); else ps.setTime(6, bedtime);
            if (wakeup==null) ps.setNull(7, Types.TIME); else ps.setTime(7, wakeup);
            return ps.executeUpdate()>0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "insertSleep failed", e); return false; }
    }

    public boolean insertHydration(int userId, java.sql.Date date, Integer waterMl) {
        String sql = "INSERT INTO hydration_logs (user_id, log_date, water_ml) VALUES (?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId); ps.setDate(2, date);
            if (waterMl==null) ps.setNull(3, Types.INTEGER); else ps.setInt(3, waterMl);
            return ps.executeUpdate()>0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "insertHydration failed", e); return false; }
    }

    // Aggregates for last N days (inclusive)
    public Map<String, Object> analytics(int userId, int days) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("fitness", sumByDate(userId, days,
                "SELECT log_date, SUM(COALESCE(steps,0)) steps, SUM(COALESCE(workout_minutes,0)) workout_minutes, SUM(COALESCE(calories_burned,0)) calories_burned FROM fitness_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC",
                rs -> mapOf(
                        "log_date", rs.getDate("log_date").toString(),
                        "steps", rs.getInt("steps"),
                        "workout_minutes", rs.getInt("workout_minutes"),
                        "calories_burned", rs.getDouble("calories_burned")
                )));
        out.put("nutrition", sumByDate(userId, days,
                "SELECT log_date, SUM(COALESCE(calories,0)) calories, SUM(COALESCE(protein_g,0)) protein_g, SUM(COALESCE(carbs_g,0)) carbs_g, SUM(COALESCE(fat_g,0)) fat_g FROM nutrition_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC",
                rs -> mapOf(
                        "log_date", rs.getDate("log_date").toString(),
                        "calories", rs.getInt("calories"),
                        "protein_g", rs.getDouble("protein_g"),
                        "carbs_g", rs.getDouble("carbs_g"),
                        "fat_g", rs.getDouble("fat_g")
                )));
        out.put("sleep", sumByDate(userId, days,
                "SELECT log_date, AVG(hours) AS hours, AVG(quality) AS quality FROM sleep_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC",
                rs -> mapOf(
                        "log_date", rs.getDate("log_date").toString(),
                        "hours", rs.getDouble("hours"),
                        "quality", rs.getDouble("quality")
                )));
        out.put("hydration", sumByDate(userId, days,
                "SELECT log_date, SUM(COALESCE(water_ml,0)) AS water_ml FROM hydration_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY log_date ORDER BY log_date ASC",
                rs -> mapOf(
                        "log_date", rs.getDate("log_date").toString(),
                        "water_ml", rs.getInt("water_ml")
                )));
        return out;
    }

    // Weekly summary with optional goals
    public Map<String,Object> weeklySummary(int userId){
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("steps", mapOf("weekly_avg", avgDailyFromFitness(userId, "steps"), "goal", goalFor(userId, "steps")));
        out.put("calories", mapOf("weekly_avg", avgDailyFromNutrition(userId, "calories"), "goal", goalFor(userId, "calories")));
        out.put("sleep", mapOf("weekly_avg", avgFromSleep(userId, "hours"), "goal", goalFor(userId, "sleep")));
        out.put("hydration", mapOf("weekly_avg", avgDailyFromHydration(userId, "water_ml"), "goal", goalFor(userId, "water")));
        return out;
    }

    private Double avgDailyFromFitness(int userId, String col){
        String sql = "SELECT AVG(val) AS avgv FROM (SELECT SUM(COALESCE("+col+",0)) AS val FROM fitness_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL 7 DAY) GROUP BY log_date) t";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) return rs.getDouble("avgv"); }
        } catch (Exception ignored) {}
        return null;
    }
    private Double avgDailyFromNutrition(int userId, String col){
        String sql = "SELECT AVG(val) AS avgv FROM (SELECT SUM(COALESCE("+col+",0)) AS val FROM nutrition_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL 7 DAY) GROUP BY log_date) t";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) return rs.getDouble("avgv"); }
        } catch (Exception ignored) {}
        return null;
    }
    private Double avgDailyFromHydration(int userId, String col){
        String sql = "SELECT AVG(val) AS avgv FROM (SELECT SUM(COALESCE("+col+",0)) AS val FROM hydration_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL 7 DAY) GROUP BY log_date) t";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) return rs.getDouble("avgv"); }
        } catch (Exception ignored) {}
        return null;
    }
    private Double avgFromSleep(int userId, String col){
        String sql = "SELECT AVG("+col+") AS avgv FROM sleep_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL 7 DAY)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) return rs.getDouble("avgv"); }
        } catch (Exception ignored) {}
        return null;
    }
    private Double goalFor(int userId, String name){
        String sql = "SELECT target_value FROM goals WHERE user_id=? AND LOWER(TRIM(goal_name))=? ORDER BY created_at DESC LIMIT 1";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); ps.setString(2, name.toLowerCase());
            try (ResultSet rs = ps.executeQuery()){ if (rs.next()) return rs.getDouble(1); }
        } catch (Exception ignored) {}
        return null;
    }

    private interface RowMapper { Map<String,Object> map(ResultSet rs) throws SQLException; }
    private List<Map<String,Object>> sumByDate(int userId, int days, String sql, RowMapper mapper){
        List<Map<String,Object>> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId); ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()){
                while (rs.next()) list.add(mapper.map(rs));
            }
        } catch (Exception e){ LOGGER.log(Level.WARNING, "analytics query failed", e); }
        return list;
    }

    public List<String> generateInsights(int userId, int days){
        List<String> out = new ArrayList<>();
        // Compare last day vs goals if present
        Map<String,Double> goals = goalsMap(userId);
        Map<String,Double> last = lastDaySnapshot(userId);
        if (!goals.isEmpty() && !last.isEmpty()){
            if (goals.containsKey("steps") && last.containsKey("steps")){
                double g=goals.get("steps"), v=last.get("steps");
                out.add(v>=g? "Great job! You’ve achieved your step goal." : "Try a short walk this evening to reach your "+(int)g+"-step goal.");
            }
            if (goals.containsKey("sleep") && last.containsKey("sleep")){
                double g=goals.get("sleep"), v=last.get("sleep");
                if (v<g) out.add("You slept "+String.format("%.1f",v)+"h; aim for "+String.format("%.1f",g)+"h.");
            }
            if (goals.containsKey("water") && last.containsKey("water_ml")){
                double g=goals.get("water"), vml=last.get("water_ml");
                double vl = vml/1000.0; if (vl<g) out.add("Drink more water! You’re at "+String.format("%.1f",vl)+"L / "+String.format("%.1f",g)+"L.");
            }
            if (goals.containsKey("calories") && last.containsKey("calories")){
                double g=goals.get("calories"), v=last.get("calories");
                if (v>g) out.add("Calorie intake above goal by "+(int)(v-g)+" kcal—consider a lighter meal.");
            }
        }
        // Sleep low
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT AVG(hours) AS h FROM sleep_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY)")){
            ps.setInt(1, userId); ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()){
                if (rs.next()){
                    double h = rs.getDouble("h"); if (!rs.wasNull() && h < 7.0) out.add("You're averaging "+String.format("%.1f",h)+"h sleep; aim for 7–9h.");
                }
            }
        } catch (Exception ignored) {}
        // Hydration low
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT AVG(water_ml) AS w FROM hydration_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY)")){
            ps.setInt(1, userId); ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()){
                if (rs.next()){
                    double w = rs.getDouble("w"); if (!rs.wasNull() && w < 2000) out.add("Hydration averages "+(int)w+" ml; target 2000–3000 ml/day.");
                }
            }
        } catch (Exception ignored) {}
        // Steps low
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT AVG(steps) AS s FROM fitness_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY)")){
            ps.setInt(1, userId); ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()){
                if (rs.next()){
                    double s = rs.getDouble("s"); if (!rs.wasNull() && s < 8000) out.add("Average steps "+(int)s+"/day; try adding short walks to reach 8k–10k.");
                }
            }
        } catch (Exception ignored) {}
        if (out.isEmpty()) out.add("Great consistency! Keep up your current routine.");
        // Store insights
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "INSERT INTO insights (user_id, module, text) VALUES (?,?,?)")){
            for (String s: out){
                ps.setInt(1, userId); ps.setString(2, "physical"); ps.setString(3, s); ps.addBatch();
            }
            ps.executeBatch();
        } catch (Exception e){ LOGGER.log(Level.FINE, "store insights failed", e); }
        return out;
    }

    private Map<String,Double> goalsMap(int userId){
        Map<String,Double> m = new HashMap<>();
        String sql = "SELECT LOWER(TRIM(goal_name)) AS n, target_value FROM goals WHERE user_id=?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()){
                while (rs.next()) m.put(rs.getString("n"), rs.getDouble("target_value"));
            }
        } catch (Exception ignored) {}
        return m;
    }
    private Map<String,Double> lastDaySnapshot(int userId){
        Map<String,Double> m = new HashMap<>();
        // Steps (sum), last date
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT SUM(COALESCE(steps,0)) s FROM fitness_logs WHERE user_id=? AND log_date=(SELECT MAX(log_date) FROM fitness_logs WHERE user_id=?)")){
            ps.setInt(1, userId); ps.setInt(2, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) m.put("steps", rs.getDouble("s")); }
        } catch (Exception ignored) {}
        // Nutrition calories
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT SUM(COALESCE(calories,0)) c FROM nutrition_logs WHERE user_id=? AND log_date=(SELECT MAX(log_date) FROM nutrition_logs WHERE user_id=?)")){
            ps.setInt(1, userId); ps.setInt(2, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) m.put("calories", rs.getDouble("c")); }
        } catch (Exception ignored) {}
        // Sleep hours
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT AVG(hours) h FROM sleep_logs WHERE user_id=? AND log_date=(SELECT MAX(log_date) FROM sleep_logs WHERE user_id=?)")){
            ps.setInt(1, userId); ps.setInt(2, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) m.put("sleep", rs.getDouble("h")); }
        } catch (Exception ignored) {}
        // Water ml
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT SUM(COALESCE(water_ml,0)) w FROM hydration_logs WHERE user_id=? AND log_date=(SELECT MAX(log_date) FROM hydration_logs WHERE user_id=?)")){
            ps.setInt(1, userId); ps.setInt(2, userId); try (ResultSet rs = ps.executeQuery()){ if (rs.next()) m.put("water_ml", rs.getDouble("w")); }
        } catch (Exception ignored) {}
        return m;
    }

    private static Map<String,Object> mapOf(Object... kv){
        Map<String,Object> m = new LinkedHashMap<>();
        for (int i=0;i<kv.length;i+=2) m.put(String.valueOf(kv[i]), kv[i+1]);
        return m;
    }
}
