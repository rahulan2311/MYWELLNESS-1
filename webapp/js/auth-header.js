(function(){
  function getToken(){ try{ return localStorage.getItem('authToken'); }catch{ return null; } }
  const API_BASE = (window.API_BASE || 'http://localhost:3000/api');
  const t = getToken();
  const ua = document.getElementById('userArea');
  if(!ua){ return; }
  if(!t){ return; }
  fetch(`${API_BASE}/userdata`, { headers:{ Authorization:'Bearer '+t }})
    .then(r => r.ok ? r.json() : null)
    .then(data => {
      if(!data) return;
      const name = data.name || data.email || 'User';
      ua.innerHTML = `<span class="muted" style="margin-right:8px">Hi, ${name}</span><button id="logoutBtn" class="cta" type="button" style="border:none;background:linear-gradient(135deg,#8B5CF6,#6D28D9);color:#fff;border-radius:999px;padding:8px 12px;cursor:pointer">Logout</button>`;
      const btn = document.getElementById('logoutBtn');
      if(btn){ btn.addEventListener('click', ()=>{ try{ localStorage.removeItem('authToken'); }catch{} window.location.href = 'login.html'; }); }
    })
    .catch(()=>{});
})();
