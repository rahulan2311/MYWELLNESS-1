<%@ page import="java.util.*" %>
<%@ page import="com.mywellness.WellnessLog" %>
<%
    // Retrieve logs from request attribute set by DashboardServlet
    List<WellnessLog> logs = (List<WellnessLog>) request.getAttribute("logs");
    int totalLogs = (logs != null) ? logs.size() : 0;
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>MyWellness Dashboard</title>
    <style>
        body { font-family: Arial, sans-serif; margin: 16px; }
        h1 { margin: 0 0 8px 0; }
        .actions { margin: 12px 0 20px 0; }
        table { width: 100%; border-collapse: collapse; }
        th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }
        thead { background: #f4f4f4; }
        .muted { color: #666; font-size: 0.9em; }
    </style>
</head>
<body>
    <h1>Dashboard</h1>
    <div class="muted">Total logs: <strong><%= totalLogs %></strong></div>
    <div class="actions">
        <a href="log.html">Add New Log</a> | 
        <a href="index.html">Home</a>
    </div>

    <!-- Logs Table (Minimal) -->
    <h2>Your Wellness Logs</h2>
    <table>
        <thead>
            <tr>
                <th>Date</th>
                <th>Mood</th>
                <th>Activity</th>
                <th>Notes</th>
            </tr>
        </thead>
        <tbody>
            <% if (logs != null && !logs.isEmpty()) {
                   for (WellnessLog log : logs) { %>
                <tr>
                    <td><%= log.getLogDate() %></td>
                    <td><%= log.getMood() %></td>
                    <td><%= log.getActivity() %></td>
                    <td><%= log.getNotes() %></td>
                </tr>
            <% } } else { %>
                <tr>
                    <td colspan="4">No logs found.</td>
                </tr>
            <% } %>
        </tbody>
    </table>
</body>
</html>
