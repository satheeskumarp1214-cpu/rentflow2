import React from 'react';
const lcg = s => () => (s = (s * 9301 + 49297) % 233280) / 233280;

function Tower({ x, y, w, h, fill, r, lit, cell = 11, door }) {
  const cols = Math.floor((w - 8) / cell), rows = Math.floor((h - 12) / cell), ws = [];
  for (let i = 0; i < rows; i++) for (let j = 0; j < cols; j++) {
    const on = r() < lit;
    ws.push(<rect key={i + '-' + j} x={x + 6 + j * cell} y={y + 8 + i * cell} width={cell - 4} height={cell - 5} rx="1"
      fill={on ? '#ffe9a8' : '#0b1b2b'} opacity={on ? 0.95 : 0.3} />);
  }
  return <g><rect x={x} y={y} width={w} height={h} fill={fill} /><rect x={x} y={y} width={w} height="4" fill="#0b1b2b" opacity=".25" />{ws}
    {door && <rect x={x + w / 2 - 5} y={y + h - 14} width="10" height="14" rx="1" fill="#0b1b2b" opacity=".55" />}</g>;
}

export function BuildingArt({ category, seed = 1 }) {
  const r = lcg(seed * 97 + 13), com = category === 'COMMERCIAL', id = `g${seed}${com ? 'c' : 'r'}`;
  const sky = com ? ['#8fc1e6', '#e8f3fb'] : ['#f4b97a', '#fdebd6'];
  const pal = com ? ['#35506b', '#2b4258', '#4a6785', '#1f3447'] : ['#c9704f', '#e0a35e', '#b5523b', '#d98c6a'];
  const b = []; let x = 16;
  for (let i = 0; i < (com ? 3 : 4); i++) {
    const w = com ? 72 + r() * 20 : 56 + r() * 16, h = com ? 110 + r() * 60 : 70 + r() * 40;
    b.push(<Tower key={i} x={x} y={188 - h} w={w} h={h} fill={pal[i % 4]} r={r} lit={0.5} door={!com} />); x += w + (com ? 12 : 8);
  }
  return (
    <svg viewBox="0 0 320 200" preserveAspectRatio="xMidYMid slice" role="img" aria-label={(com ? 'Commercial' : 'Residential') + ' building illustration'}>
      <defs><linearGradient id={id} x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor={sky[0]} /><stop offset="1" stopColor={sky[1]} /></linearGradient></defs>
      <rect width="320" height="200" fill={`url(#${id})`} />
      {!com && <circle cx="270" cy="42" r="20" fill="#fff3c4" />}
      {com && <><ellipse cx="240" cy="40" rx="30" ry="9" fill="#fff" opacity=".7" /><ellipse cx="60" cy="28" rx="24" ry="7" fill="#fff" opacity=".6" /></>}
      {b}
      <rect y="188" width="320" height="12" fill={com ? '#1f3447' : '#6b8f5e'} />
      {!com && <g><rect x="292" y="160" width="4" height="28" fill="#6b4a2f" /><circle cx="294" cy="154" r="15" fill="#4f7a43" /></g>}
    </svg>
  );
}

export function Skyline() {
  const r = lcg(42), b = []; let x = -10;
  for (let i = 0; i < 12; i++) {
    const w = 52 + r() * 40, h = 170 + r() * 330;
    b.push(<Tower key={i} x={x} y={800 - h} w={w} h={h} fill={['#1d3248', '#243d57', '#182a3d'][i % 3]} r={r} lit={0.38} cell={14} />); x += w + 6;
  }
  return (
    <svg className="sk" viewBox="0 0 640 800" preserveAspectRatio="xMidYMax slice" aria-hidden="true">
      <defs><linearGradient id="dusk" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stopColor="#0e1a28" /><stop offset=".6" stopColor="#0f5a56" /><stop offset="1" stopColor="#f0a85f" /></linearGradient></defs>
      <rect width="640" height="800" fill="url(#dusk)" /><circle cx="500" cy="470" r="58" fill="#ffd89a" opacity=".85" />{b}
    </svg>
  );
}

export const Logo = ({ size = 30 }) => (
  <svg width={size} height={size} viewBox="0 0 32 32" aria-hidden="true"><rect width="32" height="32" rx="8" fill="#0f766e" />
    <path d="M7 15 16 7l9 8v10H7z" fill="#fff" /><rect x="13" y="18" width="6" height="7" rx="1" fill="#0f766e" /></svg>
);

export const EmptyArt = () => (
  <svg width="96" height="64" viewBox="0 0 96 64" aria-hidden="true"><rect x="14" y="14" width="30" height="42" rx="2" fill="none" stroke="#9aa8b6" strokeWidth="2" strokeDasharray="4 3" />
    <rect x="50" y="26" width="32" height="30" rx="2" fill="none" stroke="#9aa8b6" strokeWidth="2" strokeDasharray="4 3" /><path d="M8 56h80" stroke="#9aa8b6" strokeWidth="2" /></svg>
);
