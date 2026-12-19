let token = localStorage.getItem('token');
export const setSession = (t, role) => {
  token = t;
  if (t) { localStorage.setItem('token', t); localStorage.setItem('role', role); }
  else { localStorage.removeItem('token'); localStorage.removeItem('role'); }
};
export async function api(path, { method = 'GET', body } = {}) {
  const r = await fetch('/api' + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  if (r.status === 401 && !path.startsWith('/auth')) { setSession(null); location.reload(); }
  const j = await r.json().catch(() => ({}));
  if (!r.ok) throw new Error(j.message || j.error || 'Request failed');
  return j;
}
