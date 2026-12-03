/* P00 is a read-only, dependency-free view over committed snapshot data. */
(function () {
  'use strict';
  const $ = (id) => document.getElementById(id);
  const safe = (value) => String(value == null ? '' : value);
  const pill = (status) => ({implemented:'Implemented',pending:'Pending',approval:'Approval needed'}[status] || 'Unknown');

  function el(tag, options) {
    const node = document.createElement(tag);
    if (options && options.className) node.className = options.className;
    if (options && options.text !== undefined) node.textContent = safe(options.text);
    return node;
  }

  function drawRows(data, filter) {
    const body = $('deliverable-rows');
    body.replaceChildren();
    const rows = data.deliverables.filter((item) => filter === 'all' || item.status === filter);
    if (!rows.length) {
      const tr = el('tr'); const td = el('td', {text:'No workstreams match this filter.'}); td.colSpan = 4; tr.append(td); body.append(tr); return;
    }
    rows.forEach((item) => {
      const tr = el('tr');
      tr.append(el('td',{text:item.name}),el('td',{text:item.outcome}));
      const status = el('td'); status.append(el('span',{className:'pill '+item.status,text:pill(item.status)})); tr.append(status);
      const evidence = el('td');
      const link = el('a',{text:'View evidence ↗'}); link.href = item.evidence; link.setAttribute('aria-label','Xem bằng chứng '+item.name);
      evidence.append(link); tr.append(evidence); body.append(tr);
    });
  }

  function render(data) {
    if (!data || data.schemaVersion !== 1 || !Array.isArray(data.deliverables)) throw Error('Invalid P00 snapshot schema');
    const done = data.deliverables.filter((d)=>d.status==='implemented').length;
    $('metric-deliverables').textContent = String(data.deliverables.length);
    $('metric-implemented').textContent = String(done);
    $('metric-decisions').textContent = String(data.decisions.filter((d)=>d.status==='proposed').length);
    $('snapshot-label').textContent = 'Repository snapshot · '+data.snapshotLabel+' · Not a live GitHub status';
    drawRows(data, 'all');
    $('deliverable-filter').addEventListener('change',(event)=>drawRows(data,event.target.value));

    const checks = $('check-list'); checks.replaceChildren();
    data.checks.forEach((item)=>{
      const row=el('div',{className:'check-item'});
      row.append(el('span',{className:'check-icon'+(item.kind==='manual'?' manual':''),text:item.kind==='manual'?'!':'✓'}));
      const content=el('div'); content.append(el('strong',{text:item.name}),el('small',{text:item.details}));
      row.append(content); checks.append(row);
    });
    const decisions=$('decision-list'); decisions.replaceChildren();
    data.decisions.forEach((item)=>{
      const block=el('article',{className:'decision'}); block.append(el('span',{className:'decision-code',text:item.id+' · '+item.status.toUpperCase()}),el('strong',{text:item.title}),el('small',{text:item.description})); decisions.append(block);
    });
  }

  function error(reason) {
    $('snapshot-label').textContent = 'Snapshot unavailable: '+safe(reason);
    $('deliverable-rows').replaceChildren(el('tr'));
    $('deliverable-rows').firstChild.append(el('td',{text:'Unable to load P00 snapshot. Serve from the repository root using python -m http.server 8000.'}));
    $('deliverable-rows').firstChild.firstChild.colSpan=4;
    $('check-list').textContent='Snapshot unavailable';
    $('decision-list').textContent='Snapshot unavailable';
  }

  async function start() {
    $('copy-command').addEventListener('click',async()=>{
      const command='python scripts/ai/state.py resume';
      try {
        if (!navigator.clipboard || !navigator.clipboard.writeText) throw Error('Clipboard API unavailable');
        await navigator.clipboard.writeText(command);
        $('copy-status').textContent='Copied resume command';
        $('copy-command').textContent='Copied';
      } catch (_) {
        $('copy-status').textContent='Copy unavailable. Select the displayed command.';
        $('copy-command').textContent='Select command';
      }
    });
    try {
      const response=await fetch('./snapshot.json',{cache:'no-store'});
      if (!response.ok) throw Error('HTTP '+response.status);
      render(await response.json());
    } catch (reason) { error(reason && reason.message || 'unknown error'); }
  }
  if (document.readyState==='loading') document.addEventListener('DOMContentLoaded',start); else start();
})();
