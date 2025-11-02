package com.mywellness;

import java.sql.*;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WellnessEnvDAO {
    private static final Logger LOGGER = Logger.getLogger(WellnessEnvDAO.class.getName());

    public void ensureSchema(){
        String ddlRoutines = "CREATE TABLE IF NOT EXISTS routines ("+
                "routine_id VARCHAR(36) PRIMARY KEY,"+
                "user_id INT NOT NULL,"+
                "activity VARCHAR(128) NOT NULL,"+
                "time_str VARCHAR(16) NULL,"+
                "completed TINYINT(1) DEFAULT 0,"+
                "streak_count INT DEFAULT 0,"+
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,"+
                "INDEX idx_user (user_id)"+
                ")";
        String ddlChallenges = "CREATE TABLE IF NOT EXISTS community_challenges ("+
                "challenge_id VARCHAR(36) PRIMARY KEY,"+
                "challenge_name VARCHAR(128) NOT NULL,"+
                "participants TEXT NULL,"+
                "progress_json TEXT NULL,"+
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"+
                ")";
        try(Connection con = DBConnection.getConnection(); Statement st = con.createStatement()){
            st.executeUpdate(ddlRoutines);
            st.executeUpdate(ddlChallenges);
        }catch(Exception e){ LOGGER.log(Level.WARNING, "ensureSchema wellness env failed", e); }
    }

    // Routines
    public List<Map<String,Object>> listRoutines(int userId){
        ensureSchema();
        List<Map<String,Object>> list = new ArrayList<>();
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT * FROM routines WHERE user_id=? ORDER BY created_at ASC")){
            ps.setInt(1, userId);
            try(ResultSet rs = ps.executeQuery()){
                while(rs.next()) list.add(mapRoutine(rs));
            }
        }catch(Exception e){ LOGGER.log(Level.WARNING, "listRoutines failed", e);}        
        return list;
    }
    public boolean addRoutine(int userId, String activity, String timeStr){
        ensureSchema();
        String sql = "INSERT INTO routines(routine_id,user_id,activity,time_str) VALUES(?,?,?,?)";
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setString(1, UUID.randomUUID().toString());
            ps.setInt(2, userId);
            ps.setString(3, activity);
            if(timeStr==null || timeStr.trim().isEmpty()) ps.setNull(4, Types.VARCHAR); else ps.setString(4, timeStr.trim());
            return ps.executeUpdate()>0;
        }catch(Exception e){ LOGGER.log(Level.WARNING, "addRoutine failed", e); return false; }
    }
    public boolean toggleComplete(int userId, String routineId){
        ensureSchema();
        try(Connection con = DBConnection.getConnection()){
            // Read current state
            boolean completed=false; int streak=0; String sqlSel="SELECT completed, streak_count FROM routines WHERE user_id=? AND routine_id=?";
            try(PreparedStatement ps=con.prepareStatement(sqlSel)){
                ps.setInt(1, userId); ps.setString(2, routineId);
                try(ResultSet rs = ps.executeQuery()){ if(rs.next()){ completed = rs.getInt(1)==1; streak = rs.getInt(2);} else return false; }
            }
            boolean newCompleted = !completed;
            int newStreak = newCompleted ? streak+1 : Math.max(0, streak-1);
            String sqlUpd = "UPDATE routines SET completed=?, streak_count=? WHERE user_id=? AND routine_id=?";
            try(PreparedStatement ps=con.prepareStatement(sqlUpd)){
                ps.setInt(1, newCompleted?1:0); ps.setInt(2, newStreak); ps.setInt(3, userId); ps.setString(4, routineId);
                return ps.executeUpdate()>0;
            }
        }catch(Exception e){ LOGGER.log(Level.WARNING, "toggleComplete failed", e); return false; }
    }
    private Map<String,Object> mapRoutine(ResultSet rs) throws SQLException{
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("routine_id", rs.getString("routine_id"));
        m.put("activity", rs.getString("activity"));
        m.put("time", rs.getString("time_str"));
        m.put("completed", rs.getInt("completed") == 1);
        m.put("streak_count", rs.getInt("streak_count"));
        return m;
    }

    // Challenges
    public List<Map<String,Object>> listChallenges(){
        ensureSchema();
        List<Map<String,Object>> list = new ArrayList<>();
        try(Connection con = DBConnection.getConnection(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM community_challenges ORDER BY created_at DESC")){
            while(rs.next()) list.add(mapChallenge(rs));
        }catch(Exception e){ LOGGER.log(Level.WARNING, "listChallenges failed", e);}        
        return list;
    }
    public boolean createChallenge(String name, List<Integer> participants){
        ensureSchema();
        String sql = "INSERT INTO community_challenges(challenge_id,challenge_name,participants,progress_json) VALUES(?,?,?,?)";
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setString(1, UUID.randomUUID().toString());
            ps.setString(2, name);
            String part = (participants==null||participants.isEmpty())? null : joinInts(participants);
            ps.setString(3, part);
            // Init progress JSON (simple map userId->0)
            String prog = participants==null? "{}" : toJsonProgress(participants);
            ps.setString(4, prog);
            return ps.executeUpdate()>0;
        }catch(Exception e){ LOGGER.log(Level.WARNING, "createChallenge failed", e); return false; }
    }
    public boolean joinChallenge(int userId, String challengeId){
        ensureSchema();
        try(Connection con = DBConnection.getConnection()){
            // Load
            String participants=null, progress=null;
            try(PreparedStatement ps = con.prepareStatement("SELECT participants, progress_json FROM community_challenges WHERE challenge_id=?")){
                ps.setString(1, challengeId); try(ResultSet rs = ps.executeQuery()){ if(rs.next()){ participants=rs.getString(1); progress=rs.getString(2);} else return false; }
            }
            Set<Integer> parts = parseParticipants(participants); parts.add(userId);
            String newParts = joinInts(new ArrayList<>(parts));
            Map<Integer,Integer> prog = parseProgress(progress); prog.put(userId, prog.getOrDefault(userId,0));
            String newProg = toJsonProgressMap(prog);
            try(PreparedStatement ps = con.prepareStatement("UPDATE community_challenges SET participants=?, progress_json=? WHERE challenge_id=?")){
                ps.setString(1, newParts); ps.setString(2, newProg); ps.setString(3, challengeId); return ps.executeUpdate()>0;
            }
        }catch(Exception e){ LOGGER.log(Level.WARNING, "joinChallenge failed", e); return false; }
    }
    public boolean updateProgress(int userId, String challengeId, int delta){
        ensureSchema();
        try(Connection con = DBConnection.getConnection()){
            String progress=null; try(PreparedStatement ps = con.prepareStatement("SELECT progress_json FROM community_challenges WHERE challenge_id=?")){
                ps.setString(1, challengeId); try(ResultSet rs=ps.executeQuery()){ if(rs.next()) progress=rs.getString(1); else return false; }
            }
            Map<Integer,Integer> prog = parseProgress(progress);
            prog.put(userId, prog.getOrDefault(userId,0)+delta);
            String newProg = toJsonProgressMap(prog);
            try(PreparedStatement ps = con.prepareStatement("UPDATE community_challenges SET progress_json=? WHERE challenge_id=?")){
                ps.setString(1, newProg); ps.setString(2, challengeId); return ps.executeUpdate()>0;
            }
        }catch(Exception e){ LOGGER.log(Level.WARNING, "updateProgress failed", e); return false; }
    }
    private Map<String,Object> mapChallenge(ResultSet rs) throws SQLException{
        Map<String,Object> m = new LinkedHashMap<>();
        m.put("challenge_id", rs.getString("challenge_id"));
        m.put("challenge_name", rs.getString("challenge_name"));
        m.put("participants", new ArrayList<>(parseParticipants(rs.getString("participants"))));
        m.put("progress", parseProgress(rs.getString("progress_json")));
        return m;
    }

    // Feed (simple)
    public List<String> wellnessFeed(int userId){
        List<String> feed = new ArrayList<>();
        // Routine completions
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT activity, streak_count FROM routines WHERE user_id=? AND completed=1 ORDER BY created_at DESC LIMIT 5")){
            ps.setInt(1, userId); try(ResultSet rs=ps.executeQuery()){ while(rs.next()){ feed.add("Completed "+rs.getString(1)+" • Streak "+rs.getInt(2)); } }
        }catch(Exception ignored){}
        // Challenge progress (top 5)
        try(Connection con = DBConnection.getConnection(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT challenge_name FROM community_challenges ORDER BY created_at DESC LIMIT 3")){
            while(rs.next()) feed.add("New challenge: "+rs.getString(1));
        }catch(Exception ignored){}
        if(feed.isEmpty()) feed.add("Welcome! Start by adding your first routine ✨");
        return feed;
    }

    // Suggestions
    public List<String> suggestions(int userId){
        List<String> out = new ArrayList<>();
        // Hydration low => suggest water routine
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT AVG(water_ml) FROM hydration_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL 7 DAY)")){
            ps.setInt(1, userId); try(ResultSet rs = ps.executeQuery()){ if(rs.next()){ double w = rs.getDouble(1); if(!rs.wasNull() && w < 2000) out.add("Set a 11:00 AM water reminder to reach 2.5L/day."); }}
        }catch(Exception ignored){}
        // Sleep consistency
        try(Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT STDDEV_POP(hours) FROM sleep_logs WHERE user_id=? AND log_date >= (CURRENT_DATE - INTERVAL 14 DAY)")){
            ps.setInt(1, userId); try(ResultSet rs = ps.executeQuery()){ if(rs.next()){ double sd = rs.getDouble(1); if(!rs.wasNull() && sd>1.5) out.add("Aim for a consistent bedtime—try 10:30 PM lights out."); }}
        }catch(Exception ignored){}
        // Workout time heuristic
        out.add("You usually prefer evening routines—try a 6 PM workout slot.");
        // Missed streak encouragement
        out.add("Missed meditation yesterday? It’s okay—restart today 🌞.");
        return out;
    }

    // Helpers
    private Set<Integer> parseParticipants(String s){
        Set<Integer> set = new LinkedHashSet<>(); if(s==null||s.trim().isEmpty()) return set;
        for(String p: s.split(",")){ try{ set.add(Integer.parseInt(p.trim())); }catch(Exception ignored){} }
        return set;
    }
    private String joinInts(Collection<Integer> ids){ StringBuilder sb=new StringBuilder(); boolean f=true; for(Integer i: ids){ if(!f) sb.append(','); f=false; sb.append(i); } return sb.toString(); }
    private Map<Integer,Integer> parseProgress(String json){
        Map<Integer,Integer> m = new LinkedHashMap<>(); if(json==null||json.trim().isEmpty()) return m;
        // very small JSON parser for {"1":2,"3":0}
        String t = json.trim(); if(t.startsWith("{") && t.endsWith("}")){ t=t.substring(1,t.length()-1).trim(); if(!t.isEmpty()){
            for(String part: t.split(",")){
                String[] kv = part.split(":"); if(kv.length==2){ try{ int k=Integer.parseInt(kv[0].replaceAll("[^0-9]","")); int v=Integer.parseInt(kv[1].replaceAll("[^0-9-]","")); m.put(k,v);}catch(Exception ignored){} }
            }
        }}
        return m;
    }
    private String toJsonProgress(List<Integer> users){ Map<Integer,Integer> m=new LinkedHashMap<>(); for(Integer u: users){ m.put(u,0);} return toJsonProgressMap(m);}    
    private String toJsonProgressMap(Map<Integer,Integer> m){ StringBuilder sb=new StringBuilder("{"); boolean f=true; for(Map.Entry<Integer,Integer> e: m.entrySet()){ if(!f) sb.append(','); f=false; sb.append('"').append(e.getKey()).append('"').append(':').append(e.getValue()); } return sb.append('}').toString(); }
}
