// app.js - small helper used by all pages

async function apiFetch(path, method='GET', body=null) {
  const opts = {
    method,
    headers: { 'Accept': 'application/json' }
  };
  if (body !== null) {
    opts.headers['Content-Type'] = 'application/json';
    opts.body = JSON.stringify(body);
  }
  try {
    const res = await fetch(path, opts);
    // try parse JSON
    const data = await res.json().catch(() => null);
    if (!res.ok) return data || { error: `HTTP ${res.status}` };
    return data;
  } catch (e) {
    console.error('apiFetch error', e);
    return { error: e.message };
  }
}

function escapeHtml(s) {
  if (!s) return '';
  return String(s).replace(/[&<>"']/g, (c) => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
}

function showMsg(text, isError=false) {
  const el = document.getElementById('msg') || document.getElementById('regMsg');
  if (!el) return;
  el.textContent = text;
  if (isError) el.classList.add('error'); else el.classList.remove('error');
}
