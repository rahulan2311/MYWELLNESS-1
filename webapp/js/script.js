'use strict';

// Helpers
const $ = (sel, root=document) => root.querySelector(sel);
const $$ = (sel, root=document) => Array.from(root.querySelectorAll(sel));
const qs = (obj) => new URLSearchParams(obj).toString();
const flash = (el, msg, ok=true) => { el.innerHTML = `<div class="alert ${ok?'alert-success':'alert-error'}">${msg}</div>`; setTimeout(()=>el.innerHTML='', 4000); };

// API endpoints (relative)
const API = {
  login: 'login',
  signup: 'signup',
  forgot: 'forgot',
  contact: 'contact',
  log: 'log',
  goals: 'goals',
  insights: 'insights',
  community: 'community',
  logout: 'logout'
};

async function postForm(url, data){
  const res = await fetch(url, { method:'POST', headers:{ 'Content-Type':'application/x-www-form-urlencoded' }, body: qs(data) });
  const txt = await res.text();
  try{ return JSON.parse(txt); } catch{ return { success:false, error: 'Invalid server response', raw: txt }; }
}

async function getJSON(url){
  const res = await fetch(url, { headers: { 'Accept':'application/json' } });
  const txt = await res.text();
  try{ return JSON.parse(txt); } catch{ return { success:false, error: 'Invalid server response', raw: txt }; }
}

// Auth pages
function initLogin(){
  const form = $('#loginForm'); if(!form) return;
  const out = $('#loginOut');
  form.addEventListener('submit', async (e)=>{
    e.preventDefault();
    const data = Object.fromEntries(new FormData(form));
    const r = await postForm(API.login, data);
    if(r.success){ flash(out, 'Logged in. Redirecting...'); setTimeout(()=> location.href = 'dashboard.html', 800); }
    else flash(out, r.error || 'Login failed', false);
  });
}

function initSignup(){
  const form = $('#signupForm'); if(!form) return;
  const out = $('#signupOut');
  form.addEventListener('submit', async (e)=>{
    e.preventDefault();
    const data = Object.fromEntries(new FormData(form));
    const r = await postForm(API.signup, data);
    if(r.success){ flash(out, 'Account created. Please login.'); form.reset(); setTimeout(()=> location.href='login.html', 900); }
    else flash(out, r.error || 'Signup failed', false);
  });
}

function initForgot(){
  const form = $('#forgotForm'); if(!form) return;
  const out = $('#forgotOut');
  form.addEventListener('submit', async (e)=>{
    e.preventDefault();
    const data = Object.fromEntries(new FormData(form));
    const r = await postForm(API.forgot, data);
    if(r.success){ flash(out, 'If the email exists, a reset link has been sent.'); form.reset(); }
    else flash(out, r.error || 'Request failed', false);
  });
}

function initContact(){
  const form = $('#contactForm'); if(!form) return;
  const out = $('#contactOut');
  form.addEventListener('submit', async (e)=>{
    e.preventDefault();
    const data = Object.fromEntries(new FormData(form));
    const r = await postForm(API.contact, data);
    if(r.success){ flash(out, 'Message sent. We\'ll get back to you.'); form.reset(); }
    else flash(out, r.error || 'Submission failed', false);
  });
}

function initLog(){
  const form = $('#logForm'); if(!form) return;
  const out = $('#logOut');
  form.addEventListener('submit', async (e)=>{
    e.preventDefault();
    const data = Object.fromEntries(new FormData(form));
    const r = await postForm(API.log, data);
    if(r.success){ flash(out, 'Log saved.'); form.reset(); }
    else if(r.code === 401){ flash(out, 'Please login first.', false); setTimeout(()=> location.href='login.html', 800); }
    else flash(out, r.error || 'Save failed', false);
  });
}

function initDashboard(){
  const dash = $('#dashboard'); if(!dash) return;
  const out = $('#dashOut');
  const addBtn = $('#addLogBtn');
  if(addBtn) addBtn.addEventListener('click', ()=> location.href='log.html');
  const logoutBtn = $('#logoutBtn');
  if(logoutBtn) logoutBtn.addEventListener('click', async ()=>{ const r = await postForm(API.logout, {}); location.href='index.html'; });

  getJSON(API.log).then(data=>{
    if(!data.success){
      if(data.code === 401){ flash(out, 'Please login first.', false); setTimeout(()=> location.href='login.html', 800); return; }
      flash(out, data.error || 'Failed to load dashboard', false); return;
    }
    // Latest logs table
  const tbody = $('#latestBody');
  tbody.innerHTML = (data.latestLogs||[]).map(l=>`<tr><td>${l.log_date}</td><td>${l.mood}</td><td>${l.activity}</td><td>${l.activity_duration||''}</td><td>${l.sleep_hours||''}</td><td>${l.bmi||''}</td><td>${(l.notes||'')}</td></tr>`).join('') || '<tr><td colspan="7">No logs yet</td></tr>';

    // Activity frequency
    const list = $('#activityList');
    list.innerHTML = (data.activityFrequency||[]).map(a=>`<li>${a.activity} — <strong>${a.count}</strong></li>`).join('') || '<li>No data</li>';

    // Mood trend chart
    if(window.Chart){
      const ctx = $('#moodChart').getContext('2d');
      const labels = (data.moodTrend||[]).map(m=>m.log_date);
      const values = (data.moodTrend||[]).map(m=>Number(m.mood_score||m.mood || 0));
      new Chart(ctx,{
        type:'line',
        data:{ labels, datasets:[{ label:'Mood', data:values, tension:.35, borderColor:'#8B5CF6', backgroundColor:'rgba(139,92,246,.15)', fill:true, pointRadius:3 }]},
        options:{ plugins:{ legend:{ display:false } }, scales:{ y:{ beginAtZero:true, suggestedMax:5, ticks:{ stepSize:1 } } } }
      });
      // BMI
      const bctx = $('#bmiChart')?.getContext('2d');
      if(bctx){ const bl=(data.bmiTrend||[]).map(x=>x.log_date), bv=(data.bmiTrend||[]).map(x=>x.bmi); new Chart(bctx,{ type:'line', data:{ labels:bl, datasets:[{ label:'BMI', data:bv, tension:.35, borderColor:'#9333ea' }] } }); }
      // Sleep
      const sctx = $('#sleepChart')?.getContext('2d');
      if(sctx){ const sl=(data.sleepTrend||[]).map(x=>x.log_date), sv=(data.sleepTrend||[]).map(x=>x.sleep_hours); new Chart(sctx,{ type:'line', data:{ labels:sl, datasets:[{ label:'Sleep (hrs)', data:sv, tension:.35, borderColor:'#a855f7' }] } }); }
    }
  });
}

// Boot
window.addEventListener('DOMContentLoaded',()=>{
  initLogin();
  initSignup();
  initForgot();
  initContact();
  initLog();
  initDashboard();
  // Optional dark mode toggle stored in localStorage
  const modeKey='myw_dark_mode';
  const isDark = localStorage.getItem(modeKey)==='1';
  if(isDark) document.documentElement.classList.add('dark');
  // You can wire a toggle button with id #toggleDark elsewhere
  const tgl=$('#toggleDark'); if(tgl){ tgl.addEventListener('click',()=>{ const on=document.documentElement.classList.toggle('dark'); localStorage.setItem(modeKey, on?'1':'0'); }); }
});
