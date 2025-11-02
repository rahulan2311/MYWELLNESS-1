package com.mywellness;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WellnessDAO {
    private static final Logger LOGGER = Logger.getLogger(WellnessDAO.class.getName());

    public boolean insertLog(int userId, Date logDate, int mood, Integer stressLevel, String activity, Integer activityDuration,
                              String notes, Double sleepHours, Double heightCm, Double weightKg, Double bmi) {
        String sql = "INSERT INTO wellness_logs (user_id, log_date, mood, stress_level, activity, activity_duration, notes, sleep_hours, height_cm, weight_kg, bmi) VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setDate(2, logDate);
            ps.setInt(3, mood);
            if (stressLevel == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, stressLevel);
            ps.setString(5, activity);
            if (activityDuration == null) ps.setNull(6, Types.INTEGER); else ps.setInt(6, activityDuration);
            ps.setString(7, notes);
            if (sleepHours == null) ps.setNull(8, Types.DECIMAL); else ps.setDouble(8, sleepHours);
            if (heightCm == null) ps.setNull(9, Types.DECIMAL); else ps.setDouble(9, heightCm);
            if (weightKg == null) ps.setNull(10, Types.DECIMAL); else ps.setDouble(10, weightKg);
            if (bmi == null) ps.setNull(11, Types.DECIMAL); else ps.setDouble(11, bmi);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "insertLog failed", e);
            return false;
        }
    }

    public List<WellnessLog> latestLogs(int userId, int limit) {
        List<WellnessLog> list = new ArrayList<>();
        String sql = "SELECT log_id, user_id, log_date, mood, stress_level, activity, activity_duration, notes, sleep_hours, height_cm, weight_kg, bmi FROM wellness_logs " +
                "WHERE user_id=? ORDER BY log_date DESC, log_id DESC LIMIT ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    WellnessLog l = new WellnessLog();
                    l.setLogId(rs.getInt("log_id"));
                    l.setUserId(rs.getInt("user_id"));
                    l.setLogDate(rs.getDate("log_date"));
                    l.setMood(rs.getInt("mood"));
                    int sl = rs.getInt("stress_level"); if (!rs.wasNull()) l.setStressLevel(sl);
                    l.setActivity(rs.getString("activity"));
                    int ad = rs.getInt("activity_duration");
                    if (!rs.wasNull()) l.setActivityDuration(ad);
                    l.setNotes(rs.getString("notes"));
                    double sh = rs.getDouble("sleep_hours"); if (!rs.wasNull()) l.setSleepHours(sh);
                    double hc = rs.getDouble("height_cm"); if (!rs.wasNull()) l.setHeightCm(hc);
                    double wk = rs.getDouble("weight_kg"); if (!rs.wasNull()) l.setWeightKg(wk);
                    double b = rs.getDouble("bmi"); if (!rs.wasNull()) l.setBmi(b);
                    list.add(l);
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "latestLogs failed", e);
        }
        return list;
    }

    // Ensure schema changes for mental wellness (idempotent)
    public void ensureSchema() {
        try (Connection con = DBConnection.getConnection(); Statement st = con.createStatement()) {
            // Core logs table (legacy)
            try { st.executeUpdate("ALTER TABLE wellness_logs ADD COLUMN stress_level INT NULL AFTER mood"); }
            catch (SQLException ex) { /* ignore if exists */ }
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "ensureSchema failed (non-fatal)", e);
        }
    }

    // Ensure goals table exists (idempotent)
    public void ensureGoalsSchema() {
        try (Connection con = DBConnection.getConnection(); Statement st = con.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS goals ("+
                    "goal_id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "user_id INT NOT NULL, "+
                    "goal_name VARCHAR(64) NOT NULL, "+
                    "target_value DOUBLE NOT NULL, "+
                    "progress DOUBLE NOT NULL DEFAULT 0, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "ensureGoalsSchema failed (non-fatal)", e);
        }
    }

    public static class ActivityCount {
        public final String activity;
        public final int count;
        public ActivityCount(String activity, int count) { this.activity = activity; this.count = count; }
    }

    public List<ActivityCount> activityFrequency(int userId, int limit) {
        List<ActivityCount> list = new ArrayList<>();
        String sql = "SELECT activity, COUNT(*) AS c FROM wellness_logs WHERE user_id=? GROUP BY activity ORDER BY c DESC LIMIT ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ActivityCount(rs.getString("activity"), rs.getInt("c")));
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "activityFrequency failed", e);
        }
        return list;
    }

    public static class MoodPoint {
        public final String date;
        public final int moodScore;
        public MoodPoint(String date, int moodScore) { this.date = date; this.moodScore = moodScore; }
    }

    public List<MoodPoint> moodTrend(int userId, int days) {
        List<MoodPoint> list = new ArrayList<>();
        String sql = "SELECT log_date, ROUND(AVG(mood)) AS avg_mood FROM wellness_logs " +
                "WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) " +
                "GROUP BY log_date ORDER BY log_date ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new MoodPoint(rs.getDate("log_date").toString(), rs.getInt("avg_mood")));
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "moodTrend failed", e);
        }
        return list;
    }

    public static class DoublePoint {
        public final String date;
        public final Double value;
        public DoublePoint(String date, Double value) { this.date = date; this.value = value; }
    }

    public List<DoublePoint> bmiTrend(int userId, int days) {
        List<DoublePoint> list = new ArrayList<>();
        String sql = "SELECT log_date, AVG(bmi) AS avg_bmi FROM wellness_logs " +
                "WHERE user_id=? AND bmi IS NOT NULL AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) " +
                "GROUP BY log_date ORDER BY log_date ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new DoublePoint(rs.getDate("log_date").toString(), rs.getDouble("avg_bmi")));
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "bmiTrend failed", e);
        }
        return list;
    }

    public List<DoublePoint> sleepTrend(int userId, int days) {
        List<DoublePoint> list = new ArrayList<>();
        String sql = "SELECT log_date, AVG(sleep_hours) AS avg_sleep FROM wellness_logs " +
                "WHERE user_id=? AND sleep_hours IS NOT NULL AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) " +
                "GROUP BY log_date ORDER BY log_date ASC";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new DoublePoint(rs.getDate("log_date").toString(), rs.getDouble("avg_sleep")));
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "sleepTrend failed", e);
        }
        return list;
    }

    // Goals
    public boolean createGoal(int userId, String name, double target) {
        String sql = "INSERT INTO goals (user_id, goal_name, target_value, progress) VALUES (?,?,?,0)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, name);
            ps.setDouble(3, target);
            return ps.executeUpdate() > 0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "createGoal failed", e); return false; }
    }

    public boolean deleteGoal(int userId, int goalId) {
        String sql = "DELETE FROM goals WHERE goal_id=? AND user_id=?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, goalId);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "deleteGoal failed", e); return false; }
    }

    public boolean updateGoalProgress(int userId, int goalId, double progress) {
        String sql = "UPDATE goals SET progress=? WHERE goal_id=? AND user_id=?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setDouble(1, progress);
            ps.setInt(2, goalId);
            ps.setInt(3, userId);
            return ps.executeUpdate() > 0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "updateGoalProgress failed", e); return false; }
    }

    public static class GoalItem {
        public final int id; public final String name; public final double target; public final double progress;
        public GoalItem(int id, String name, double target, double progress){ this.id=id; this.name=name; this.target=target; this.progress=progress; }
    }

    public List<GoalItem> listGoals(int userId) {
        List<GoalItem> out = new ArrayList<>();
        String sql = "SELECT goal_id, goal_name, target_value, progress FROM goals WHERE user_id=? ORDER BY created_at DESC";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new GoalItem(rs.getInt(1), rs.getString(2), rs.getDouble(3), rs.getDouble(4)));
            }
        } catch (Exception e) { LOGGER.log(Level.WARNING, "listGoals failed", e); }
        return out;
    }

    // Community posts
    public boolean addCommunityPost(Integer userId, String author, String content) {
        String sql = "INSERT INTO community_posts (user_id, author, content) VALUES (?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            if (userId == null) ps.setNull(1, Types.INTEGER); else ps.setInt(1, userId);
            ps.setString(2, author);
            ps.setString(3, content);
            return ps.executeUpdate() > 0;
        } catch (Exception e) { LOGGER.log(Level.WARNING, "addCommunityPost failed", e); return false; }
    }

    public static class CommunityItem { public final String author; public final String content; public final Timestamp createdAt; public CommunityItem(String a, String c, Timestamp t){ author=a; content=c; createdAt=t; } }
    public List<CommunityItem> recentCommunity(int limit) {
        List<CommunityItem> out = new ArrayList<>();
        String sql = "SELECT COALESCE(author,'Anonymous') AS author, content, created_at FROM community_posts ORDER BY created_at DESC LIMIT ?";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new CommunityItem(rs.getString(1), rs.getString(2), rs.getTimestamp(3)));
            }
        } catch (Exception e) { LOGGER.log(Level.WARNING, "recentCommunity failed", e); }
        return out;
    }

    // Simple insights heuristics
    public List<String> computeInsights(int userId, int days) {
        List<String> insights = new ArrayList<>();
        // Sleep impact
        String sleepSql = "SELECT AVG(CASE WHEN sleep_hours<6 THEN mood END) AS low, AVG(CASE WHEN sleep_hours>=6 THEN mood END) AS ok FROM wellness_logs WHERE user_id=? AND sleep_hours IS NOT NULL AND log_date >= (CURRENT_DATE - INTERVAL ? DAY)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sleepSql)) {
            ps.setInt(1, userId); ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Double low = rs.getDouble("low"); if (rs.wasNull()) low=null;
                    Double ok = rs.getDouble("ok"); if (rs.wasNull()) ok=null;
                    if (low != null && ok != null && ok > low) insights.add("More than 6 hours of sleep correlates with a better mood.");
                }
            }
        } catch (Exception e) { LOGGER.log(Level.FINE, "sleep insight", e); }

        // Activity suggestion based on mood
        String actSql = "SELECT activity, AVG(mood) AS m FROM wellness_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL ? DAY) GROUP BY activity ORDER BY m DESC LIMIT 1";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(actSql)) {
            ps.setInt(1, userId); ps.setInt(2, Math.max(1, days));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) { String best = rs.getString("activity"); if (best != null) insights.add("You tend to feel better on days you do " + best + "."); }
            }
        } catch (Exception e) { LOGGER.log(Level.FINE, "activity insight", e); }

        if (insights.isEmpty()) insights.add("Keep logging daily—personalized insights will appear here soon.");
        return insights;
    }
}
