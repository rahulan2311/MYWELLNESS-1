package com.mywellness;

import java.security.MessageDigest;
import java.sql.*;
import java.util.Base64;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AuthDAO {
    private static final Logger LOGGER = Logger.getLogger(AuthDAO.class.getName());

    public void ensureSchema(){
        try (Connection con = DBConnection.getConnection(); Statement st = con.createStatement()){
            st.executeUpdate("CREATE TABLE IF NOT EXISTS users ("+
                    "user_id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "username VARCHAR(64) UNIQUE NOT NULL, "+
                    "email VARCHAR(255) UNIQUE NOT NULL, "+
                    "password VARCHAR(255) NOT NULL, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS auth_tokens ("+
                    "id INT AUTO_INCREMENT PRIMARY KEY, "+
                    "user_id INT NOT NULL, "+
                    "token_hash VARCHAR(64) NOT NULL, "+
                    "expires_at TIMESTAMP NOT NULL, "+
                    "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "+
                    "INDEX(token_hash), INDEX(expires_at), "+
                    "FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE)");
        } catch (Exception e){ LOGGER.log(Level.WARNING, "ensureSchema users/tokens failed", e); }
    }

    public void purgeExpired(){
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "DELETE FROM auth_tokens WHERE expires_at < CURRENT_TIMESTAMP")){
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    public boolean createToken(int userId, String rawToken, Timestamp expiresAt){
        String sql = "INSERT INTO auth_tokens (user_id, token_hash, expires_at) VALUES (?,?,?)";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setInt(1, userId);
            ps.setString(2, sha256hex(rawToken));
            ps.setTimestamp(3, expiresAt);
            return ps.executeUpdate()>0;
        } catch (Exception e){ LOGGER.log(Level.WARNING, "createToken failed", e); return false; }
    }

    public User resolveUserByToken(String rawToken){
        String sql = "SELECT u.user_id, u.username FROM auth_tokens t JOIN users u ON u.user_id=t.user_id WHERE t.token_hash=? AND t.expires_at >= CURRENT_TIMESTAMP LIMIT 1";
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)){
            ps.setString(1, sha256hex(rawToken));
            try (ResultSet rs = ps.executeQuery()){
                if (rs.next()) return new User(rs.getInt(1), rs.getString(2));
            }
        } catch (Exception e){ LOGGER.log(Level.WARNING, "resolveUserByToken failed", e); }
        return null;
    }

    public void deleteToken(String rawToken){
        try (Connection con = DBConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "DELETE FROM auth_tokens WHERE token_hash=?")){
            ps.setString(1, sha256hex(rawToken));
            ps.executeUpdate();
        } catch (Exception ignored) {}
    }

    public static class User { public final int id; public final String username; public User(int id, String u){ this.id=id; this.username=u; } }

    private static String sha256hex(String s){
        try{
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b: dig) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e){ throw new RuntimeException(e); }
    }
}
