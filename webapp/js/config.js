// Global API base URL used by all pages.
// - In local development, we default to the Node/Express backend on port 3000.
// - In production, override this to your public backend URL, for example:
//     window.API_BASE = 'https://mywellness-backend.azurewebsites.net/api';
//
// If a value is already set (e.g., by an environment-specific script tag), we keep it.
// Otherwise, ensure it points to the local backend to avoid accidental calls to the web server.
window.API_BASE = window.API_BASE || 'http://localhost:3000/api';

// Tip: If you see 405 Method Not Allowed during login or goal creation,
// it usually means the request is going to the wrong server (e.g., the static site on :8080)
// instead of the API on :3000. This file forces the frontend to talk to :3000 by default.
