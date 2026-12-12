const el = id => document.getElementById(id);
const names = { bell: 'Bell pair', ghz: 'GHZ state', grover: 'Grover search', custom: 'Custom circuit' };
const captions = {
  bell: 'H creates a superposition on q0. CX links q1 to q0, so both measurements agree.',
  ghz: 'A chain of controlled X gates shares one superposition across every wire.',
  grover: 'The oracle flips the marked phase. One diffusion step concentrates probability on the marked state.',
  custom: 'Gates run from left to right. Wire q0 is the rightmost bit in each measured state.'
};
function config() {
  const preset = el('preset').value;
  const wires = ['ghz', 'custom'].includes(preset) ? Number(el('width').value) : 2;
  let gates = ['H 0', 'CX 0 1'];
  if (preset === 'ghz') gates = ['H 0', ...Array.from({length:wires-1}, (_,i) => 'CX '+i+' '+(i+1))];
  if (preset === 'custom') gates = el('editor').value.toUpperCase().split(/\n/).map(s => s.trim()).filter(Boolean);
  if (preset === 'grover') {
    const mark = target => {
      const flips = [0,1].filter(q => !(target & (1<<q))).map(q => 'X '+q);
      return [...flips, 'CZ 0 1', ...flips];
    };
    const hs = ['H 0','H 1'];
    gates = [...hs, ...mark(parseInt(el('target').value,2)), ...hs, ...mark(0), ...hs];
  }
  return { preset, wires, gates, shots: Number(el('shots').value), seed: el('seed').value };
}
function diagram({wires, gates}) {
  const box = el('diagram'), canvas = document.createElement('canvas');
  const step = 68, width = Math.max(box.clientWidth-2, 90+step*gates.length), height = 28+50*wires;
  const ratio = Math.min(devicePixelRatio || 1, 2);
  canvas.width=width*ratio; canvas.height=height*ratio;
  canvas.style.width=width+'px'; canvas.style.height=height+'px';
  canvas.setAttribute('role','img');
  canvas.setAttribute('aria-label',wires+' wires. Gate sequence: '+gates.join(', '));
  box.replaceChildren(canvas);
  const ctx=canvas.getContext('2d'); ctx.scale(ratio,ratio);
  ctx.textAlign='center'; ctx.textBaseline='middle'; ctx.font='14px monospace';
  const y=q=>38+50*q;
  function line(x1,y1,x2,y2,color) {
    ctx.strokeStyle=color; ctx.beginPath(); ctx.moveTo(x1,y1); ctx.lineTo(x2,y2); ctx.stroke();
  }
  for(let q=0;q<wires;q++) {
    line(52,y(q),width-14,y(q),'#647183');
    ctx.fillStyle='#acb8c7'; ctx.fillText('q'+q,24,y(q));
  }
  gates.forEach((gate,i)=>{
    const [name,wire,arg]=gate.split(/\s+/), x=82+i*step;
    let target=Number(wire);
    if(name==='CX'||name==='CZ') {
      target=Number(arg); line(x,y(wire),x,y(target),'#b3a3ff');
      ctx.fillStyle='#b3a3ff'; ctx.beginPath();ctx.arc(x,y(wire),5,0,2*Math.PI);ctx.fill();
    }
    ctx.fillStyle='#1d3333';ctx.strokeStyle='#78e7c3';
    ctx.fillRect(x-17,y(target)-16,34,32);ctx.strokeRect(x-17,y(target)-16,34,32);
    ctx.fillStyle='#a4f5db';ctx.fillText(name==='CX'?'X':name==='CZ'?'Z':name,x,y(target));
  });
}
function results(rows,c) {
  const list=document.createDocumentFragment();
  rows.forEach(([prob,count],i)=>{
    if(prob<1e-14 && !count) return;
    const row=document.createElement('div'); row.className='row';
    const ket=document.createElement('strong');ket.textContent='|'+i.toString(2).padStart(c.wires,'0')+'⟩';
    const tracks=document.createElement('div');tracks.className='tracks';
    for(const fraction of [prob,count/c.shots]) {
      const track=document.createElement('div'), fill=document.createElement('div');
      track.className='track'; fill.className='fill'; fill.style.width=100*fraction+'%';
      track.append(fill);tracks.append(track);
    }
    const p=document.createElement('span'),n=document.createElement('span');
    p.textContent=(100*prob).toFixed(2)+'%';n.textContent=count+' hits';
    row.append(ket,tracks,p,n);list.append(row);
  });
  el('results').replaceChildren(list);
}
let revision=0;
async function run() {
  const id=++revision, c=config();
  el('status').textContent='Simulating…';
  try {
    const query=new URLSearchParams({wires:c.wires,shots:c.shots,seed:c.seed,gates:c.gates.join(';')});
    const response=await fetch('/api/run?'+query);
    if(!response.ok) throw new Error(await response.text());
    const rows=await response.json();
    if(id!==revision) return;
    diagram(c); results(rows,c);
    el('title').textContent=names[c.preset];el('caption').textContent=captions[c.preset];
    el('meta').textContent=c.wires+' qubits · '+c.gates.length+' gates';
    el('status').textContent=c.shots.toLocaleString()+' shots complete · seed '+c.seed;
  } catch(e) { if(id===revision) el('status').textContent=e.message; }
}
el('form').addEventListener('submit',e=>{e.preventDefault();run();});
el('form').addEventListener('input',()=>{revision++;el('status').textContent='Controls changed. Run to update.';el('widthValue').textContent=el('width').value;});
el('preset').addEventListener('change',()=>{
  const p=el('preset').value;
  el('widthBox').hidden=!['custom','ghz'].includes(p);
  el('targetBox').hidden=p!=='grover';el('editorBox').hidden=p!=='custom';
  if(el('form').reportValidity()) run();
});
run();
