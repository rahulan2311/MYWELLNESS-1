package com.mywellness;

import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HealthMonitoringDAO {
    private static final Logger LOGGER = Logger.getLogger(HealthMonitoringDAO.class.getName());

    public void ensureSchema(){
        String ddl1 = "CREATE TABLE IF NOT EXISTS health_monitoring_data ("+
                "entry_id VARCHAR(36) PRIMARY KEY,"+
                "user_id INT NOT NULL,"+
                "log_date DATE NOT NULL,"+
                "heart_rate INT,"+
                "weight_kg DOUBLE,"+
                "height_cm DOUBLE,"+
                "bmi DOUBLE,"+
                "stress_level INT,"+
                "blood_pressure VARCHAR(16),"+
                "body_temp_c DOUBLE,"+
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"+
                "INDEX idx_user_date (user_id, log_date)"+
                ")";
        String ddl2 = "CREATE TABLE IF NOT EXISTS health_alerts ("+
                "alert_id VARCHAR(36) PRIMARY KEY,"+
                "user_id INT NOT NULL,"+
                "log_date DATE NOT NULL,"+
                "type VARCHAR(32),"+
                "message VARCHAR(255),"+
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"+
                "INDEX idx_alert_user_date (user_id, log_date)"+
                ")";
        try(Connection con = DBConnection.getConnection(); Statement st = con.createStatement()){
            st.executeUpdate(ddl1);
            st.executeUpdate(ddl2);
        }catch(Exception e){
            LOGGER.log(Level.WARNING, "ensureSchema health monitoring failed", e);
        }
    }

    public boolean insertEntry(int userId, LocalDate date, Integer heartRate, Double weightKg, Double heightCm,
                               Integer stressLevel, String bloodPressure, Double bodyTempC){
        ensureSchema();
        Double bmi = null;
        if(weightKg != null && heightCm != null && heightCm > 0){
            double hM = heightCm/100.0;
            bmi = weightKg / (hM*hM);
        }
        String sql = "INSERT INTO health_monitoring_data(entry_id,user_id,log_date,heart_rate,weight_kg,height_cm,bmi,stress_level,blood_pressure,body_temp_c) "+
                "VALUES(?,?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE heart_rate=VALUES(heart_rate), weight_kg=VALUES(weight_kg), height_cm=VALUES(height_cm), bmi=VALUES(bmi), stress_level=VALUES(stress_level), blood_pressure=VALUES(blood_pressure), body_temp_c=VALUES(body_temp_c)";
        String entryId = UUID.randomUUID().toString();
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setString(1, entryId);
            ps.setInt(2, userId);
            ps.setDate(3, java.sql.Date.valueOf(date));
            setInt(ps,4, heartRate);
            setDouble(ps,5, weightKg);
            setDouble(ps,6, heightCm);
            setDouble(ps,7, bmi);
            setInt(ps,8, stressLevel);
            ps.setString(9, emptyToNull(bloodPressure));
            setDouble(ps,10, bodyTempC);
            ps.executeUpdate();
            // Generate alerts based on simple thresholds/trends (computed separately on fetch)
            return true;
        }catch(Exception e){
            LOGGER.log(Level.SEVERE, "insertEntry failed", e);
            return false;
        }
    }

    private void setInt(PreparedStatement ps, int idx, Integer v) throws SQLException{ if(v==null) ps.setNull(idx, Types.INTEGER); else ps.setInt(idx, v); }
    private void setDouble(PreparedStatement ps, int idx, Double v) throws SQLException{ if(v==null) ps.setNull(idx, Types.DOUBLE); else ps.setDouble(idx, v); }
    private String emptyToNull(String s){ return (s==null||s.trim().isEmpty())? null : s.trim(); }

    public Map<String,Object> latestSummary(int userId){
        ensureSchema();
        String sql = "SELECT * FROM health_monitoring_data WHERE user_id=? ORDER BY log_date DESC LIMIT 1";
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId);
            try(ResultSet rs = ps.executeQuery()){
                if(rs.next()){
                    return rowToMap(rs);
                }
            }
        }catch(Exception e){ LOGGER.log(Level.WARNING, "latestSummary failed", e); }
        return Collections.emptyMap();
    }

    public List<Map<String,Object>> listByDays(int userId, int days){
        ensureSchema();
        String sql = "SELECT * FROM health_monitoring_data WHERE user_id=? AND log_date>=? ORDER BY log_date ASC";
        LocalDate from = LocalDate.now().minusDays(Math.max(1, days));
        List<Map<String,Object>> out = new ArrayList<>();
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId);
            ps.setDate(2, java.sql.Date.valueOf(from));
            try(ResultSet rs = ps.executeQuery()){
                while(rs.next()) out.add(rowToMap(rs));
            }
        }catch(Exception e){ LOGGER.log(Level.WARNING, "listByDays failed", e); }
        return out;
    }

    private Map<String,Object> rowToMap(ResultSet rs) throws SQLException{
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("entry_id", rs.getString("entry_id"));
        m.put("log_date", rs.getDate("log_date").toString());
        m.put("heart_rate", getIntOrNull(rs, "heart_rate"));
        m.put("weight_kg", getDoubleOrNull(rs, "weight_kg"));
        m.put("height_cm", getDoubleOrNull(rs, "height_cm"));
        m.put("bmi", getDoubleOrNull(rs, "bmi"));
        m.put("stress_level", getIntOrNull(rs, "stress_level"));
        m.put("blood_pressure", rs.getString("blood_pressure"));
        m.put("body_temp_c", getDoubleOrNull(rs, "body_temp_c"));
        return m;
    }

    private Integer getIntOrNull(ResultSet rs, String col) throws SQLException{ int v = rs.getInt(col); return rs.wasNull()? null : v; }
    private Double getDoubleOrNull(ResultSet rs, String col) throws SQLException{ double v = rs.getDouble(col); return rs.wasNull()? null : v; }

    public Map<String,Object> analytics(int userId, int days){
        List<Map<String,Object>> data = listByDays(userId, days);
        Map<String,Object> out = new LinkedHashMap<>();
        List<String> labels = new ArrayList<>();
        List<Integer> heart = new ArrayList<>();
        List<Double> weight = new ArrayList<>();
        List<Double> bmi = new ArrayList<>();
        List<Integer> stress = new ArrayList<>();
        for(Map<String,Object> r: data){
            labels.add((String)r.get("log_date"));
            heart.add(orZero((Integer)r.get("heart_rate")));
            weight.add(orZero((Double)r.get("weight_kg")));
            bmi.add(orZero((Double)r.get("bmi")));
            stress.add(orZero((Integer)r.get("stress_level")));
        }
        out.put("labels", labels);
        out.put("heart_rate", heart);
        out.put("weight_kg", weight);
        out.put("bmi", bmi);
        out.put("stress_level", stress);
        out.put("success", true);
        return out;
    }

    private int orZero(Integer v){ return v==null?0:v; }
    private double orZero(Double v){ return v==null?0.0:v; }

    public Map<String,Object> insightsAndScore(int userId, int days){
        List<Map<String,Object>> data = listByDays(userId, days);
        List<String> insights = new ArrayList<>();
        double score = 0;
        if(!data.isEmpty()){
            // Compute averages/last
            int n = data.size();
            double avgHr = data.stream().map(r-> (Integer)r.get("heart_rate")).filter(Objects::nonNull).mapToInt(i->i).average().orElse(0);
            double avgStress = data.stream().map(r-> (Integer)r.get("stress_level")).filter(Objects::nonNull).mapToInt(i->i).average().orElse(0);
            double lastBmi = Optional.ofNullable((Double)data.get(n-1).get("bmi")).orElse(0.0);
            // Health score example
            double idealBmi = 22.0;
            score = ((idealBmi - Math.abs(lastBmi - idealBmi)) + (100 - Math.abs(avgHr - 75)) + (10 - avgStress))/3.0;
            // Insights
            if(n >= 2){
                Double firstBmi = Optional.ofNullable((Double)data.get(0).get("bmi")).orElse(null);
                if(firstBmi != null && lastBmi > 0){
                    double delta = firstBmi - lastBmi;
                    if(delta > 0.1) insights.add(String.format(Locale.US, "Your BMI has reduced by %.2f recently — great progress!", delta));
                }
            }
            if(avgStress > 7) insights.add("Stress levels are above normal for 3+ days. Try a relaxation routine.");
            if(avgHr > 100) insights.add("High resting heart rate trend detected. Consider light cardio and hydration.");
        }
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("insights", insights);
        out.put("health_score", Math.max(0, Math.min(100, score)));
        out.put("score_text", scoreText(score));
        return out;
    }

    private String scoreText(double score){
        if(score >= 80) return "Healthy range ✅";
        if(score >= 60) return "Monitor closely ⚠️";
        return "Needs attention ❗";
    }

    public List<Map<String,String>> generateAlerts(int userId, int days){
        List<Map<String,String>> alerts = new ArrayList<>();
        List<Map<String,Object>> data = listByDays(userId, days);
        if(data.isEmpty()) return alerts;
        double avgHr = data.stream().map(r-> (Integer)r.get("heart_rate")).filter(Objects::nonNull).mapToInt(i->i).average().orElse(0);
        double avgStress = data.stream().map(r-> (Integer)r.get("stress_level")).filter(Objects::nonNull).mapToInt(i->i).average().orElse(0);
        if(avgHr > 100) alerts.add(alert("Heart Rate", "High resting heart rate trend detected."));
        if(avgStress > 7) alerts.add(alert("Stress", "You seem stressed lately. Try relaxation techniques."));
        // BP fluctuation placeholder
        // Persist alerts (optional): keep ephemeral for now
        return alerts;
    }

    private Map<String,String> alert(String type, String message){
        Map<String,String> m = new LinkedHashMap<>();
        m.put("type", type); m.put("message", message); return m;
    }
}
