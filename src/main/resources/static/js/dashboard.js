(function () {
  'use strict';

  const form = document.getElementById('analysisForm');
  const runBtn = document.getElementById('runBtn');
  const statusStrip = document.getElementById('statusStrip');
  const statusDot = document.getElementById('statusDot');
  const statusText = document.getElementById('statusText');
  const resultsPanel = document.getElementById('resultsPanel');
  const architecturePanel = document.getElementById('architecturePanel');
  const qualityGauges = document.getElementById('qualityGauges');
  const structureGauges = document.getElementById('structureGauges');
  const pkgBars = document.getElementById('pkgBars');
  const historyContainer = document.getElementById('historyContainer');

  let pollHandle = null;
  let network = null;

  document.addEventListener('DOMContentLoaded', loadHistory);

  form.addEventListener('submit', async (evt) => {
    evt.preventDefault();
    const repoUrl = document.getElementById('repoUrl').value.trim();
    const branch = document.getElementById('branch').value.trim() || 'master';

    runBtn.disabled = true;
    setStatus('running', 'Queuing analysis…');

    try {
      const res = await fetch('/api/analyses', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ repoUrl, branch })
      });
      if (!res.ok) {
        const err = await res.json().catch(() => ({ error: res.statusText }));
        throw new Error(err.error || 'Failed to start analysis');
      }
      const summary = await res.json();
      pollStatus(summary.id);
    } catch (e) {
      setStatus('failed', 'Failed to start: ' + e.message);
      runBtn.disabled = false;
    }
  });

  function pollStatus(id) {
    clearInterval(pollHandle);
    pollHandle = setInterval(async () => {
      try {
        const res = await fetch('/api/analyses/' + id);
        if (!res.ok) return;
        const a = await res.json();
        renderStatus(a);

        if (a.status === 'COMPLETED' || a.status === 'FAILED') {
          clearInterval(pollHandle);
          runBtn.disabled = false;
          if (a.status === 'COMPLETED') {
            renderQualityMetrics(a);
            renderStructureSummary(a);
            loadArchitecture(id);
          }
          loadHistory();
        }
      } catch (e) {
        // transient network hiccup while polling — ignore and retry on next tick
      }
    }, 2500);
  }

  function setStatus(kind, text) {
    statusStrip.style.display = 'flex';
    statusDot.className = 'status-dot ' + kind;
    statusText.textContent = text;
  }

  function renderStatus(a) {
    const labels = {
      QUEUED: 'Queued…',
      CLONING: 'Cloning repository…',
      REVERSE_ENGINEERING: 'Reverse engineering source tree (JavaParser)…',
      SONAR_SCANNING: 'Running SonarQube scan…',
      FETCHING_METRICS: 'Fetching quality metrics…',
      COMPLETED: 'Analysis complete.',
      FAILED: 'Analysis failed: ' + (a.failureReason || 'unknown error')
    };
    const kind = a.status === 'COMPLETED' ? 'completed' : (a.status === 'FAILED' ? 'failed' : 'running');
    setStatus(kind, labels[a.status] || a.status);
  }

  function gauge(value, label, colorClass) {
    const div = document.createElement('div');
    div.className = 'gauge';
    div.innerHTML =
      '<div class="corner-tl"></div><div class="corner-br"></div>' +
      '<div class="value ' + (colorClass || '') + '">' + (value === null || value === undefined ? '—' : value) + '</div>' +
      '<div class="label">' + label + '</div>';
    return div;
  }

  function renderQualityMetrics(a) {
    resultsPanel.style.display = 'block';
    qualityGauges.innerHTML = '';
    qualityGauges.appendChild(gauge(a.bugs, 'Bugs', a.bugs > 0 ? 'red' : 'green'));
    qualityGauges.appendChild(gauge(a.vulnerabilities, 'Vulnerabilities', a.vulnerabilities > 0 ? 'red' : 'green'));
    qualityGauges.appendChild(gauge(a.codeSmells, 'Code smells', 'amber'));
    qualityGauges.appendChild(gauge(a.securityHotspots, 'Security hotspots', 'amber'));
    qualityGauges.appendChild(gauge(fmtPct(a.duplicatedLinesDensity), 'Duplication', 'cyan'));
    qualityGauges.appendChild(gauge(fmtPct(a.coveragePercent), 'Coverage', 'cyan'));
    qualityGauges.appendChild(gauge(fmtDebt(a.technicalDebtMinutes), 'Technical debt', 'amber'));
    qualityGauges.appendChild(gauge(a.qualityGateStatus || '—', 'Quality gate',
      a.qualityGateStatus === 'OK' ? 'green' : 'red'));
  }

  function renderStructureSummary(a) {
    architecturePanel.style.display = 'block';
    structureGauges.innerHTML = '';
    structureGauges.appendChild(gauge(a.totalFiles, 'Files parsed', 'cyan'));
    structureGauges.appendChild(gauge(a.totalClasses, 'Classes', 'cyan'));
    structureGauges.appendChild(gauge(a.totalInterfaces, 'Interfaces', 'cyan'));
    structureGauges.appendChild(gauge(a.totalMethods, 'Methods', 'cyan'));
    structureGauges.appendChild(gauge(a.totalLinesOfCode, 'Lines of code', 'cyan'));
    structureGauges.appendChild(gauge(
      a.averageCyclomaticComplexity ? a.averageCyclomaticComplexity.toFixed(1) : '—',
      'Avg. complexity', 'amber'));
  }

  async function loadArchitecture(id) {
    try {
      const res = await fetch('/api/analyses/' + id + '/architecture');
      const graph = await res.json();
      renderPackageBars(graph.classesPerPackage || {});
      renderGraph(graph.packageDependencies || [], graph.classesPerPackage || {});
    } catch (e) {
      pkgBars.innerHTML = '<p class="empty-state">Architecture graph unavailable.</p>';
    }
  }

  function renderPackageBars(classesPerPackage) {
    pkgBars.innerHTML = '';
    const entries = Object.entries(classesPerPackage).sort((a, b) => b[1] - a[1]).slice(0, 15);
    if (entries.length === 0) {
      pkgBars.innerHTML = '<p class="empty-state">No packages discovered.</p>';
      return;
    }
    const max = Math.max(...entries.map(e => e[1]));
    entries.forEach(([pkg, count]) => {
      const row = document.createElement('div');
      row.className = 'pkg-bar-row';
      row.innerHTML =
        '<div class="pkg-bar-name" title="' + pkg + '">' + pkg + '</div>' +
        '<div class="pkg-bar-track"><div class="pkg-bar-fill" style="width:' + Math.max(4, (count / max) * 100) + '%"></div></div>' +
        '<div class="pkg-bar-count">' + count + '</div>';
      pkgBars.appendChild(row);
    });
  }

  function renderGraph(edges, classesPerPackage) {
    const container = document.getElementById('architectureGraph');
    const packages = Object.keys(classesPerPackage);
    if (packages.length === 0) {
      container.innerHTML = '<p class="empty-state" style="padding:16px;">No package-level dependencies to draw.</p>';
      return;
    }

    const nodes = packages.map(p => ({
      id: p,
      label: p.split('.').slice(-2).join('.'),
      title: p + ' (' + classesPerPackage[p] + ' classes)',
      value: classesPerPackage[p],
      color: { background: 'rgba(111,183,217,0.15)', border: '#6fb7d9', highlight: { background: 'rgba(242,169,59,0.25)', border: '#f2a93b' } },
      font: { color: '#eaf3fa', face: 'IBM Plex Mono', size: 11 },
      shape: 'box',
      borderWidth: 1
    }));

    const edgeData = edges
      .filter(e => classesPerPackage[e.fromPackage] !== undefined && classesPerPackage[e.toPackage] !== undefined)
      .map(e => ({
        from: e.fromPackage,
        to: e.toPackage,
        value: e.weight,
        color: { color: 'rgba(111,183,217,0.4)', highlight: '#f2a93b' },
        arrows: 'to',
        smooth: { type: 'continuous' }
      }));

    if (network) { network.destroy(); }
    network = new vis.Network(container, { nodes: new vis.DataSet(nodes), edges: new vis.DataSet(edgeData) }, {
      nodes: { scaling: { min: 10, max: 40 } },
      edges: { scaling: { min: 1, max: 8 } },
      physics: { stabilization: true, barnesHut: { gravitationalConstant: -8000, springLength: 140 } },
      interaction: { hover: true }
    });
  }

  async function loadHistory() {
    try {
      const res = await fetch('/api/analyses');
      const runs = await res.json();
      if (runs.length === 0) return;

      let html = '<table class="manifest"><thead><tr>' +
        '<th>Repository</th><th>Branch</th><th>Status</th><th>Bugs</th><th>Smells</th><th>Gate</th><th>Started</th>' +
        '</tr></thead><tbody>';

      runs.forEach(r => {
        html += '<tr class="clickable" data-id="' + r.id + '">' +
          '<td>' + shortRepo(r.repoUrl) + '</td>' +
          '<td>' + (r.projectKey || '—') + '</td>' +
          '<td><span class="badge ' + r.status.toLowerCase() + '">' + r.status + '</span></td>' +
          '<td>' + (r.bugs ?? '—') + '</td>' +
          '<td>' + (r.codeSmells ?? '—') + '</td>' +
          '<td>' + (r.qualityGateStatus || '—') + '</td>' +
          '<td>' + (r.startedAt ? new Date(r.startedAt).toLocaleString() : '—') + '</td>' +
          '</tr>';
      });
      html += '</tbody></table>';
      historyContainer.innerHTML = html;

      historyContainer.querySelectorAll('tr.clickable').forEach(row => {
        row.addEventListener('click', async () => {
          const id = row.getAttribute('data-id');
          const res = await fetch('/api/analyses/' + id);
          const a = await res.json();
          renderStatus(a);
          if (a.status === 'COMPLETED') {
            renderQualityMetrics(a);
            renderStructureSummary(a);
            loadArchitecture(id);
          }
        });
      });
    } catch (e) {
      // history is a nice-to-have; ignore transient failures
    }
  }

  function shortRepo(url) {
    return (url || '').replace(/^https?:\/\//, '').replace(/\.git$/, '');
  }

  function fmtPct(v) {
    return (v === null || v === undefined) ? '—' : v.toFixed(1) + '%';
  }

  function fmtDebt(minutes) {
    if (minutes === null || minutes === undefined) return '—';
    const hours = Math.round(minutes / 60);
    return hours + 'h';
  }
})();
