import React, { useEffect, useState } from 'react';
import { api, setSession } from './api.js';
import { Logo, BuildingArt, Skyline, EmptyArt } from './art.jsx';

const LABEL = { owners: o => o.name, properties: p => p.name, tenants: t => t.name, units: u => `${u.unitNo} (#${u.id})` };
const PRI = [['LOW', 'Low'], ['MEDIUM', 'Medium'], ['HIGH', 'High']];
const inr = n => '₹' + Number(n).toLocaleString('en-IN');
const money = new Set(['monthlyRent', 'deposit', 'amount', 'paid', 'balance']);

/* ---------- modal form ---------- */
function Modal({ title, fields, onSubmit, onClose, ok = 'Save' }) {
  const [v, setV] = useState(() => Object.fromEntries(fields.map(f => [f.k, f.v ?? ''])));
  const [opts, setOpts] = useState({});
  const [err, setErr] = useState('');
  useEffect(() => {
    fields.filter(f => f.from).forEach(f =>
      api(`/${f.from}?size=200`).then(p => setOpts(o => ({ ...o, [f.k]: p.content }))).catch(() => {}));
  }, []);
  const submit = async e => {
    e.preventDefault();
    const body = {};
    for (const f of fields) {
      const x = v[f.k];
      if (x === '' || x === undefined) { if (!f.opt) return setErr(`Enter ${f.l.toLowerCase()}.`); continue; }
      body[f.k] = f.t === 'number' || f.from ? Number(x) : x;
    }
    try { await onSubmit(body); onClose(true); } catch (x) { setErr(x.message); }
  };
  return (
    <div className="scrim" onClick={e => e.target === e.currentTarget && onClose()}>
      <form className="modal" onSubmit={submit}>
        <h2>{title}</h2>
        {fields.map(f => (
          <label key={f.k}>{f.l}
            {f.from || f.o ? (
              <select value={v[f.k]} onChange={e => setV({ ...v, [f.k]: e.target.value })}>
                <option value="">Select…</option>
                {f.from ? (opts[f.k] || []).map(o => <option key={o.id} value={o.id}>{LABEL[f.from](o)}</option>)
                        : f.o.map(([a, b]) => <option key={a} value={a}>{b}</option>)}
              </select>
            ) : f.t === 'area'
              ? <textarea rows="3" value={v[f.k]} onChange={e => setV({ ...v, [f.k]: e.target.value })} />
              : <input type={f.t || 'text'} value={v[f.k]} onChange={e => setV({ ...v, [f.k]: e.target.value })} />}
          </label>
        ))}
        <p className="err">{err}</p>
        <div className="row"><button type="button" onClick={() => onClose()}>Cancel</button><button className="pri">{ok}</button></div>
      </form>
    </div>
  );
}

/* ---------- resource configuration ---------- */
const CFG = {
  owners: { title: 'Owners', path: 'owners', avatar: 1, cols: ['name', 'phone', 'email', 'status'], add: 'Add owner',
    fields: [{ k: 'name', l: 'Full name' }, { k: 'phone', l: 'Phone' }, { k: 'email', l: 'Email', opt: 1 }, { k: 'photoUrl', l: 'Photo URL (optional)', opt: 1 }] },
  properties: { title: 'Properties', path: 'properties', view: 'cards', cols: ['name', 'category', 'address', 'ownerId'], add: 'Add property',
    fields: [{ k: 'name', l: 'Property name' }, { k: 'ownerId', l: 'Owner', from: 'owners' },
      { k: 'category', l: 'Category', o: [['RESIDENTIAL', 'Residential'], ['COMMERCIAL', 'Commercial']] }, { k: 'address', l: 'Address' }, { k: 'imageUrl', l: 'Photo URL (optional)', opt: 1 }] },
  units: { title: 'Units', path: 'units', cols: ['propertyId', 'unitNo', 'floor', 'areaSqFt', 'monthlyRent', 'status'], add: 'Add unit',
    fields: [{ k: 'propertyId', l: 'Property', from: 'properties' }, { k: 'unitNo', l: 'Unit number' }, { k: 'floor', l: 'Floor', t: 'number', opt: 1 },
      { k: 'areaSqFt', l: 'Area (sq ft)', t: 'number', opt: 1 }, { k: 'monthlyRent', l: 'Monthly rent (₹)', t: 'number' }] },
  tenants: { title: 'Tenants', path: 'tenants', avatar: 1, cols: ['name', 'phone', 'email', 'status'], add: 'Register tenant',
    fields: [{ k: 'name', l: 'Name' }, { k: 'phone', l: 'Phone' }, { k: 'email', l: 'Email', opt: 1 }, { k: 'photoUrl', l: 'Photo URL (optional)', opt: 1 }] },
  leases: { title: 'Leases', path: 'leases', cols: ['id', 'tenantId', 'unitId', 'startDate', 'endDate', 'monthlyRent', 'deposit', 'status'], add: 'Create lease',
    fields: [{ k: 'tenantId', l: 'Tenant', from: 'tenants' }, { k: 'unitId', l: 'Unit', from: 'units' }, { k: 'startDate', l: 'Start date', t: 'date' },
      { k: 'endDate', l: 'End date', t: 'date' }, { k: 'monthlyRent', l: 'Monthly rent (₹)', t: 'number' }, { k: 'deposit', l: 'Security deposit (₹)', t: 'number' },
      { k: 'dueDay', l: 'Rent due day (1–28)', t: 'number', v: 5 }, { k: 'agreementRef', l: 'Agreement reference', opt: 1 }],
    actions: (r, c) => r.status !== 'ACTIVE' ? [] : [
      ['Renew', () => c.open(`Renew lease #${r.id}`, [{ k: 'newEndDate', l: 'New end date', t: 'date' }], b => api(`/leases/${r.id}/renew`, { method: 'POST', body: b }), 'Renew')],
      ['Terminate', () => window.confirm('Terminate this lease? Future unpaid invoices will be cancelled.') && api(`/leases/${r.id}/terminate`, { method: 'POST' }).then(c.reload).catch(c.fail)],
      ['Deposit', async () => { const d = await api(`/leases/${r.id}/deposit`);
        c.open(`Deposit: refundable ${inr(d.refundable)} of ${inr(d.received)}`, [{ k: 'reason', l: 'Deduction reason' }, { k: 'amount', l: 'Amount (₹)', t: 'number' }],
          b => api(`/leases/${r.id}/deposit/deductions`, { method: 'POST', body: b }), 'Record deduction'); }]] },
  invoices: { title: 'Rent & payments', path: 'invoices', cols: ['id', 'leaseId', 'billingMonth', 'dueDate', 'amount', 'paid', 'balance', 'status'], noAdd: true, month: true,
    actions: (r, c) => r.balance > 0 && !r.cancelled ? [['Record payment', () =>
      c.open(`Payment for invoice #${r.id} (balance ${inr(r.balance)})`, [{ k: 'amount', l: 'Amount (₹)', t: 'number', v: r.balance },
        { k: 'mode', l: 'Mode', o: ['UPI', 'Bank transfer', 'Cheque', 'Cash'].map(x => [x, x]) }, { k: 'reference', l: 'Reference', opt: 1 }],
        b => api(`/invoices/${r.id}/payments`, { method: 'POST', body: b }), 'Record payment')]] : [] },
  maintenance: { title: 'Maintenance', path: 'maintenance', cols: ['id', 'unitId', 'category', 'description', 'priority', 'assignedTo', 'status', 'expense'], add: 'New request',
    fields: [{ k: 'unitId', l: 'Unit', from: 'units' }, { k: 'category', l: 'Category', o: ['Plumbing', 'Electrical', 'Civil', 'Appliance', 'Other'].map(x => [x, x]) },
      { k: 'priority', l: 'Priority', o: PRI }, { k: 'description', l: 'Issue description', t: 'area' }],
    actions: (r, c) => {
      const patch = (b) => api(`/maintenance/${r.id}`, { method: 'PATCH', body: b });
      const a = [];
      if (r.status === 'OPEN' && c.write) a.push(['Assign', () => c.open('Assign request', [{ k: 'assignedTo', l: 'Employee', o: [['Suresh', 'Suresh'], ['Lakshmi', 'Lakshmi']] }], b => patch({ ...b, status: 'ASSIGNED' }), 'Assign')]);
      if (r.status === 'ASSIGNED') a.push(['Start work', () => patch({ status: 'IN_PROGRESS' }).then(c.reload).catch(c.fail)]);
      if (r.status === 'IN_PROGRESS') a.push(['Resolve', () => c.open('Resolve request', [{ k: 'resolution', l: 'Resolution details', t: 'area' }, { k: 'expense', l: 'Expense (₹)', t: 'number', opt: 1 }], b => patch({ ...b, status: 'RESOLVED' }), 'Mark resolved')]);
      if (r.status === 'RESOLVED' && c.write) a.push(['Close', () => patch({ status: 'CLOSED' }).then(c.reload).catch(c.fail)]);
      return a; } },
  audit: { title: 'Audit log', path: 'audit', cols: ['at', 'username', 'action'], noAdd: true },
};

function Avatar({ name, src }) {
  const [bad, setBad] = useState(false);
  return src && !bad ? <img className="av" src={src} alt="" onError={() => setBad(true)} /> : <i className="av">{String(name)[0]}</i>;
}

function PropImg({ p }) {
  const [bad, setBad] = useState(false);
  return p.imageUrl && !bad ? <img src={p.imageUrl} alt={p.name} loading="lazy" onError={() => setBad(true)} /> : <BuildingArt category={p.category} seed={p.id} />;
}

function Cards({ rows, units }) {
  if (!rows.length) return <div className="sc"><div className="em"><EmptyArt /><div>No properties yet.</div></div></div>;
  return <div className="cards">{rows.map(p => {
    const us = units.filter(u => u.propertyId === p.id), oc = us.filter(u => u.status === 'OCCUPIED').length;
    return <article className="card" key={p.id}>
      <div className="ph"><PropImg p={p} /><span className="tag">{p.category}</span></div>
      <div className="cb"><h3>{p.name}</h3><p>{p.address}</p><div className="meta"><span>{us.length} units</span><span>{oc} occupied</span><span>{us.length - oc} vacant</span></div></div>
    </article>; })}</div>;
}

function Resource({ cfg, role }) {
  const [rows, setRows] = useState([]);
  const [m, setM] = useState(null);
  const [msg, setMsg] = useState('');
  const [units, setUnits] = useState([]);
  const [month, setMonth] = useState(new Date().toISOString().slice(0, 7));
  const write = role === 'ADMIN' || role === 'MANAGER';
  const load = () => {
    api(`/${cfg.path}?size=200&sort=id,desc`).then(p => setRows(p.content || p)).catch(e => setMsg(e.message));
    if (cfg.view === 'cards') api('/units?size=500').then(p => setUnits(p.content)).catch(() => {});
  };
  useEffect(() => { setRows([]); setMsg(''); load(); }, [cfg.path]);
  const ctx = { write, reload: load, fail: e => setMsg(e.message),
    open: (title, fields, onSubmit, ok) => setM({ title, fields, onSubmit, ok }) };
  const gen = () => api(`/invoices/generate?month=${month}`, { method: 'POST' })
    .then(r => { setMsg(`${r.generated} invoice(s) generated for ${r.month}`); load(); }).catch(e => setMsg(e.message));
  const canAdd = !cfg.noAdd && (cfg.path === 'maintenance' ? write : write);
  return (
    <>
      <div className="hd"><h1>{cfg.title}</h1><div className="tb">
        {cfg.month && <><input type="month" value={month} onChange={e => setMonth(e.target.value)} /><button onClick={gen}>Generate invoices</button></>}
        {canAdd && <button className="pri" onClick={() => ctx.open(cfg.add, cfg.fields, b => api(`/${cfg.path}`, { method: 'POST', body: b }))}>{cfg.add}</button>}
      </div></div>
      {msg && <p className="note" role="status">{msg}</p>}
      {cfg.view === 'cards' ? <Cards rows={rows} units={units} /> : <div className="sc"><table>
        <thead><tr>{cfg.cols.map(c => <th key={c}>{c}</th>)}{cfg.actions && <th></th>}</tr></thead>
        <tbody>
          {rows.length === 0 && <tr><td className="em" colSpan={cfg.cols.length + 1}><EmptyArt /><div>Nothing here yet.</div></td></tr>}
          {rows.map(r => (
            <tr key={r.id}>
              {cfg.cols.map(c => <td key={c}>{c === 'name' && cfg.avatar ? <span className="who"><Avatar name={r.name} src={r.photoUrl} />{r.name}</span> : c === 'status' ? <span className={'bg ' + String(r[c]).toLowerCase()}>{r[c]}</span> : money.has(c) ? inr(r[c] ?? 0) : String(r[c] ?? '-')}</td>)}
              {cfg.actions && <td>{cfg.actions(r, ctx).map(([t, f]) => <button key={t} className="sm" onClick={f}>{t}</button>)}</td>}
            </tr>))}
        </tbody>
      </table></div>}
      {m && <Modal {...m} onClose={done => { setM(null); if (done) load(); }} />}
    </>
  );
}

function Dashboard() {
  const [d, setD] = useState(null);
  const [err, setErr] = useState('');
  useEffect(() => { api('/dashboard').then(setD).catch(e => setErr(e.message)); }, []);
  if (err) return <p className="note">{err}</p>;
  if (!d) return <p>Loading…</p>;
  const k = [['Properties', d.properties], ['Units', d.units], ['Occupied', d.occupiedUnits], ['Vacant', d.vacantUnits], ['Active leases', d.activeLeases],
    ['Leases ending in 60 days', d.expiringIn60Days], ['Billed this month', inr(d.billedThisMonth)], ['Collected this month', inr(d.collectedThisMonth)],
    ['Outstanding rent', inr(d.outstandingRent)], ['Overdue invoices', d.overdueInvoices], ['Open maintenance', d.openMaintenance]];
  return <><div className="hd"><h1>Dashboard</h1></div><div className="kp">{k.map(([l, v]) => <div key={l}><strong>{v}</strong><span>{l}</span></div>)}</div></>;
}

function Login({ onDone }) {
  const [u, setU] = useState('manager'); const [p, setP] = useState('Rentflow@123'); const [err, setErr] = useState('');
  const go = async e => { e.preventDefault(); try { const r = await api('/auth/login', { method: 'POST', body: { username: u, password: p } }); setSession(r.token, r.role); onDone(r.role); } catch (x) { setErr(x.message); } };
  return <div className="split">
    <div className="hero"><Skyline /><div className="ht"><Logo size={44} /><h1>RentFlow</h1><p>One place for owners, properties, tenants, rent and maintenance.</p></div></div>
    <form className="login" onSubmit={go}><h2>Sign in</h2>
      <label>Username<input value={u} onChange={e => setU(e.target.value)} /></label>
      <label>Password<input type="password" value={p} onChange={e => setP(e.target.value)} /></label>
      <p className="err">{err}</p><button className="pri">Sign in</button>
      <p className="hint">Demo users: admin, manager, finance, staff</p></form>
  </div>;
}

const NAV = {
  ADMIN: ['dash', 'owners', 'properties', 'units', 'tenants', 'leases', 'invoices', 'maintenance', 'audit'],
  MANAGER: ['dash', 'owners', 'properties', 'units', 'tenants', 'leases', 'invoices', 'maintenance'],
  FINANCE: ['dash', 'leases', 'invoices'],
  MAINTENANCE: ['maintenance'],
};

export default function App() {
  const [role, setRole] = useState(localStorage.getItem('token') ? localStorage.getItem('role') : null);
  const [view, setView] = useState(null);
  if (!role) return <Login onDone={r => { setRole(r); setView(null); }} />;
  const nav = NAV[role]; const cur = nav.includes(view) ? view : nav[0];
  return (
    <div id="app">
      <aside><div className="brand"><Logo /><b>RentFlow</b></div>
        {nav.map(v => <button key={v} className={'nv ' + (v === cur ? 'on' : '')} onClick={() => setView(v)}>{v === 'dash' ? 'Dashboard' : CFG[v].title}</button>)}
        <div className="me"><i className="av">{role[0]}</i> {role}<br /><button onClick={() => { setSession(null); setRole(null); }}>Sign out</button></div>
      </aside>
      <main>{cur === 'dash' ? <Dashboard /> : <Resource key={cur} cfg={CFG[cur]} role={role} />}</main>
    </div>
  );
}
