// DompetKu — Interactive Infographic & Chart Engine
// T7: Donut Chart (<4% Lainnya grouping + bottom sheet, zero-overlap exact cumulative arcs, butt caps,
//     1.8 deg constant gap, single animation progress, polar atan2 ring hit-testing)
// T10: Multi-month Contribution-Graph Heatmap (weeks x 7 rows, horizontally scrollable, lazy viewport
//      column rendering for full year, 5-level quantile grey theme ramp, "Sedikit -> Banyak" legend)
(function () {
  const OTHER_SLICE_THRESHOLD = 0.04;
  const SLICE_GAP_DEGREES = 1.8;
  const OTHER_SLICE_KEY = "__other__";
  const SINGLE_MONTH_MAX_DAYS = 31;

  // Muted, AA-conscious data palette harmonizing with the neutral grey accent
  const CHART_PALETTE = [
    "#B23A3A", "#2B5B9E", "#A67C2E", "#6B529E",
    "#1E6F62", "#B85D38", "#25637A", "#2F6F4E",
    "#9E466E", "#465A75", "#7C6A2E", "#64748B"
  ];
  const INCOME_PALETTE = [
    "#1E6F4E", "#256F6A", "#25637A", "#2B5B9E",
    "#4F56A6", "#7C6A2E", "#465A75", "#64748B"
  ];
  const MONTH_SHORT = ["Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"];
  const WEEKDAY_SHORT = ["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"];

  const uiState = {
    donutPage: 0,
    linePage: 0,
    heatmapMode: "expense",
    selectedDonutKey: {},
    selectedHeatmapDay: {},
    viewport: {},
    lastSignature: {}
  };

  function renderIco(key, size = 16, fallback = "tag", catId = null) {
    return window.DompetKuIcons ? window.DompetKuIcons.render(key, size, "", fallback, catId) : "";
  }

  function getViewport(vpKey, allowZoom) {
    if (!allowZoom) return { zoom: 1, pan: 0 };
    if (!uiState.viewport[vpKey]) uiState.viewport[vpKey] = { zoom: 1, pan: 0 };
    return uiState.viewport[vpKey];
  }

  function clampZoom(z) { return Math.max(1, Math.min(10, z)); }
  function clampPan(pan, zoom) {
    const maxPan = Math.max(0, 1 - 1 / clampZoom(zoom));
    return Math.max(0, Math.min(maxPan, pan));
  }

  function zoomAround(vp, factor, anchorFrac = 0.5) {
    const a = Math.max(0, Math.min(1, anchorFrac));
    const oldZ = clampZoom(vp.zoom);
    const newZ = clampZoom(oldZ * factor);
    const dataAnchor = vp.pan + a * (1 / oldZ);
    vp.zoom = newZ;
    vp.pan = clampPan(dataAnchor - a * (1 / newZ), newZ);
    return vp;
  }

  function computeWindow(total, vp) {
    if (total <= 0) return { start: 0, end: -1 };
    if (total === 1) return { start: 0, end: 0 };
    const vis = 1 / clampZoom(vp.zoom);
    const sFrac = clampPan(vp.pan, vp.zoom);
    const eFrac = Math.min(1, sFrac + vis);
    const start = Math.max(0, Math.min(total - 1, Math.floor(sFrac * (total - 1))));
    const end = Math.max(start, Math.min(total - 1, Math.ceil(eFrac * (total - 1))));
    return { start, end };
  }

  function downsampleItems(items, valueFn, maxPoints = 48) {
    if (items.length <= maxPoints || maxPoints < 4) return items;
    const out = [items[0]];
    const innerLen = items.length - 2;
    const buckets = Math.max(1, Math.floor((maxPoints - 2) / 2));
    const size = innerLen / buckets;
    for (let b = 0; b < buckets; b++) {
      const s = 1 + Math.floor(b * size);
      const e = Math.min(items.length - 1, Math.max(s + 1, 1 + Math.floor((b + 1) * size)));
      let minIdx = s, maxIdx = s;
      let minV = valueFn(items[s]), maxV = minV;
      for (let i = s + 1; i < e; i++) {
        const v = valueFn(items[i]);
        if (v < minV) { minV = v; minIdx = i; }
        if (v > maxV) { maxV = v; maxIdx = i; }
      }
      if (minIdx === maxIdx) out.push(items[minIdx]);
      else if (minIdx < maxIdx) { out.push(items[minIdx], items[maxIdx]); }
      else { out.push(items[maxIdx], items[minIdx]); }
    }
    out.push(items[items.length - 1]);
    return out;
  }

  function selectLabelIndices(values, xCoords, minSpacingPx = 38) {
    const n = Math.min(values.length, xCoords.length);
    const chosen = new Set();
    const chosenXs = [];
    const tryAdd = (idx) => {
      if (idx < 0 || idx >= n || chosen.has(idx)) return false;
      const x = xCoords[idx];
      for (let i = 0; i < chosenXs.length; i++) {
        if (Math.abs(chosenXs[i] - x) < minSpacingPx) return false;
      }
      chosen.add(idx);
      chosenXs.push(x);
      return true;
    };
    if (n === 0) return chosen;
    let maxIdx = 0, minIdx = 0;
    for (let i = 1; i < n; i++) {
      if (values[i] > values[maxIdx]) maxIdx = i;
      if (values[i] < values[minIdx]) minIdx = i;
    }
    tryAdd(maxIdx);
    tryAdd(n - 1);
    if (minIdx !== maxIdx && values[minIdx] !== values[maxIdx]) tryAdd(minIdx);
    for (let i = 0; i < n; i++) {
      if (values[i] !== 0) tryAdd(i);
    }
    return chosen;
  }

  function renderEmpty(el, icoKey, title, sub) {
    el.innerHTML = `<div class="empty-state"><span class="empty-ico" style="display:inline-flex;justify-content:center;color:var(--text-muted);">${renderIco(icoKey, 28, "bar-chart-2")}</span><br/><b>${title}</b><br/>${sub}</div>`;
  }

  function buildDataSignature(prefix, txs, range, extra = "") {
    let sumInc = 0, sumExp = 0;
    for (let i = 0; i < txs.length; i++) {
      const t = txs[i];
      if (t.type === "income") sumInc += Number(t.amount || 0);
      else if (t.type === "expense") sumExp += Number(t.amount || 0);
    }
    return `${prefix}|${range.timeframe}|${range.startDate}|${range.endDate}|${txs.length}|${sumInc}|${sumExp}|${extra}`;
  }

  /* ==================== T7: DONUT MATH, GROUPING (<4% LAINNYA), ZERO-OVERLAP ARCS & ATAN2 HIT-TEST ==================== */
  function groupDonutSlices(rawSlices, threshold = OTHER_SLICE_THRESHOLD) {
    const positive = rawSlices.filter(s => s.val > 0).sort((a, b) => b.val - a.val);
    const total = positive.reduce((s, x) => s + x.val, 0);
    if (!positive.length || total <= 0) return { total: 0, slices: [] };

    const major = [];
    const minor = [];
    for (const s of positive) {
      const frac = s.val / total;
      if (frac < threshold) {
        minor.push({ ...s, frac, pct: Math.round(frac * 1000) / 10 });
      } else {
        major.push({ ...s, frac, pct: Math.round(frac * 100), isOtherGroup: false, groupedItems: [] });
      }
    }
    if (minor.length > 0) {
      const mSum = minor.reduce((acc, x) => acc + x.val, 0);
      const mFrac = mSum / total;
      major.push({
        key: OTHER_SLICE_KEY,
        label: "Lainnya",
        icon: "layers",
        val: mSum,
        frac: mFrac,
        pct: Math.round(mFrac * 100),
        color: "var(--donut-others)",
        isOtherGroup: true,
        groupedItems: minor
      });
    }
    return { total, slices: major };
  }

  function computeDonutArcs(slices, gapDeg = SLICE_GAP_DEGREES, animProgress = 1) {
    const valid = slices.filter(s => s.val > 0 && s.frac > 0);
    if (!valid.length) return [];
    const p = Math.max(0, Math.min(1, animProgress));
    const totalFrac = Math.max(1e-12, valid.reduce((acc, s) => acc + s.frac, 0));

    if (valid.length === 1) {
      const sweep = 360 * p;
      return [{ slice: valid[0], startDeg: 0, sweepDeg: sweep, endDeg: sweep }];
    }

    const out = [];
    let cum = 0;
    for (const s of valid) {
      const norm = s.frac / totalFrac;
      const start = Math.max(0, Math.min(360, cum * 360));
      cum = Math.min(1, cum + norm);
      const nextStart = Math.max(start, Math.min(360, cum * 360));
      const rawSweep = Math.max(0, nextStart - start);
      const effGap = Math.min(Math.max(0, gapDeg), rawSweep * 0.45);
      const gapStart = start + effGap / 2;
      const sweep = Math.max(0, rawSweep - effGap) * p;
      out.push({ slice: s, startDeg: gapStart, sweepDeg: sweep, endDeg: Math.min(360, gapStart + sweep) });
    }
    return out;
  }

  function describeArcPath(cx, cy, r, startDeg, sweepDeg) {
    if (sweepDeg <= 0.01) return "";
    // Full-circle edge case (single 100% slice): draw two 180-deg half arcs so SVG renders cleanly with butt caps
    if (sweepDeg >= 359.99) {
      const xTop = cx, yTop = cy - r;
      const xBot = cx, yBot = cy + r;
      return `M ${xTop.toFixed(2)} ${yTop.toFixed(2)} A ${r.toFixed(2)} ${r.toFixed(2)} 0 1 1 ${xBot.toFixed(2)} ${yBot.toFixed(2)} A ${r.toFixed(2)} ${r.toFixed(2)} 0 1 1 ${xTop.toFixed(2)} ${yTop.toFixed(2)}`;
    }
    const rad1 = ((startDeg - 90) * Math.PI) / 180;
    const rad2 = ((startDeg + sweepDeg - 90) * Math.PI) / 180;
    const x1 = cx + r * Math.cos(rad1), y1 = cy + r * Math.sin(rad1);
    const x2 = cx + r * Math.cos(rad2), y2 = cy + r * Math.sin(rad2);
    const largeArc = sweepDeg > 180 ? 1 : 0;
    return `M ${x1.toFixed(2)} ${y1.toFixed(2)} A ${r.toFixed(2)} ${r.toFixed(2)} 0 ${largeArc} 1 ${x2.toFixed(2)} ${y2.toFixed(2)}`;
  }

  function hitTestDonut(dx, dy, innerR, outerR, arcs) {
    if (!arcs || !arcs.length) return null;
    const dist = Math.hypot(dx, dy);
    if (dist < innerR || dist > outerR) return null;
    const angleDeg = (((Math.atan2(dy, dx) * 180) / Math.PI + 90) % 360 + 360) % 360;
    for (const a of arcs) {
      if (a.sweepDeg >= 359.99) return a;
      if (angleDeg >= a.startDeg && angleDeg <= a.endDeg) return a;
    }
    const tol = SLICE_GAP_DEGREES / 2 + 0.2;
    let best = null, bestD = 999;
    const circDist = (x, y) => { const d = Math.abs(x - y) % 360; return d > 180 ? 360 - d : d; };
    for (const a of arcs) {
      const d = Math.min(circDist(angleDeg, a.startDeg), circDist(angleDeg, a.endDeg));
      if (d <= tol && d < bestD) { bestD = d; best = a; }
    }
    return best;
  }

  function drawDonutPager(el, txs, range, ctx) {
    const containerId = el.id || "donut_default";
    const sig = buildDataSignature("donut", txs, range, `p${uiState.donutPage}|d${document.body.classList.contains("dark") ? 1 : 0}`);
    if (uiState.lastSignature[containerId] === sig && el.querySelector(".chart-pager-track")) {
      return;
    }
    uiState.lastSignature[containerId] = sig;

    const variants = [
      { id: "expense", title: "Pengeluaran", short: "Keluar" },
      { id: "income", title: "Pemasukan", short: "Masuk" },
      { id: "combined", title: "Masuk vs Keluar", short: "Gabungan" }
    ];

    const buildSliceData = (variantId) => {
      if (variantId === "expense" || variantId === "income") {
        const byCat = {};
        txs.filter(t => t.type === variantId).forEach(t => {
          const cid = t.categoryId || (variantId === "income" ? "c_other_i" : "c_other_e");
          const amt = Number(t.amount || 0);
          if (amt > 0) byCat[cid] = (byCat[cid] || 0) + amt;
        });
        const entries = Object.entries(byCat).sort((a, b) => b[1] - a[1]);
        const pal = variantId === "income" ? INCOME_PALETTE : CHART_PALETTE;
        const rawSlices = entries.map(([cid, val], i) => {
          const cat = ctx.getCat(cid);
          return { key: cid, label: cat.name, icon: cat.icon, val, color: pal[i % pal.length] };
        });
        const grouped = groupDonutSlices(rawSlices, OTHER_SLICE_THRESHOLD);
        return {
          total: grouped.total,
          centerTop: variantId === "income" ? "TOTAL MASUK" : "TOTAL KELUAR",
          centerMid: ctx.formatIdr(grouped.total),
          centerBot: `${entries.length} kategori`,
          centerColor: variantId === "income" ? "var(--tx-income)" : "var(--text)",
          slices: grouped.slices
        };
      }

      const inc = txs.filter(t => t.type === "income").reduce((s, t) => s + Math.max(0, Number(t.amount || 0)), 0);
      const exp = txs.filter(t => t.type === "expense").reduce((s, t) => s + Math.max(0, Number(t.amount || 0)), 0);
      const total = inc + exp;
      const net = inc - exp;
      const sign = ctx.signColor(net);
      const rawSlices = [];
      if (inc > 0) rawSlices.push({ key: "inc", label: "Pemasukan", icon: "arrow-down-left", val: inc, color: "var(--tx-income)" });
      if (exp > 0) rawSlices.push({ key: "exp", label: "Pengeluaran", icon: "arrow-up-right", val: exp, color: "var(--tx-expense)" });
      const slices = rawSlices.map(s => ({ ...s, frac: total > 0 ? s.val / total : 0, pct: total > 0 ? Math.round((s.val / total) * 100) : 0, isOtherGroup: false, groupedItems: [] }));
      return {
        total,
        centerTop: net >= 0 ? "SURPLUS BERSIH" : "DEFISIT BERSIH",
        centerMid: `${sign.signPrefix}${ctx.formatIdr(Math.abs(net))}`,
        centerBot: `${sign.arrowSymbol} ${total > 0 ? Math.round((inc / total) * 100) + "% masuk" : "0%"}`,
        centerColor: sign.textVar,
        slices
      };
    };

    const outerR = 84, baseStroke = 22, activeStroke = 27;
    const cx = 100, cy = 100;
    const insetR = outerR - baseStroke / 2; // 73 (clean inset by strokeWidth / 2)
    const hitInnerR = insetR - activeStroke / 2 - 6;
    const hitOuterR = insetR + activeStroke / 2 + 6;

    const slideModels = variants.map(v => buildSliceData(v.id));

    const slidesHtml = variants.map((v, pIdx) => {
      const data = slideModels[pIdx];
      if (!data.total || !data.slices.length) {
        return `<div class="chart-pager-slide" data-page="${pIdx}">
          <div class="empty-state" style="padding:28px 10px;">
            <span class="empty-ico" style="display:inline-flex;color:var(--text-muted);">${renderIco("bar-chart-2", 28)}</span><br/>
            <b>Belum Ada Data ${v.title}</b><br/>Transaksi ${v.title.toLowerCase()} periode ini akan muncul di sini.
          </div>
        </div>`;
      }
      const selKey = uiState.selectedDonutKey[`${containerId}:${pIdx}`] || null;
      const activeSlice = data.slices.find(s => s.key === selKey) || null;
      const arcs = computeDonutArcs(data.slices, SLICE_GAP_DEGREES, 1);

      const paths = arcs.map(a => {
        const s = a.slice;
        const isSel = selKey === s.key;
        const isDim = selKey && !isSel;
        const d = describeArcPath(cx, cy, insetR, a.startDeg, a.sweepDeg);
        return `<path class="donut-slice-v3" d="${d}" fill="none" stroke="${s.color}"
          stroke-width="${isSel ? activeStroke : baseStroke}" stroke-linecap="butt"
          opacity="${isDim ? 0.28 : 1}" data-slice-key="${ctx.escapeHtml(s.key)}" />`;
      }).join("");

      const topTxt = activeSlice ? activeSlice.label.slice(0, 16) : data.centerTop;
      const midTxt = activeSlice ? ctx.formatIdr(activeSlice.val) : data.centerMid;
      const botTxt = activeSlice ? (activeSlice.isOtherGroup ? `${activeSlice.pct}% • Tap lagi rincian` : `${activeSlice.pct}% dari total`) : data.centerBot;
      const midCol = activeSlice ? "var(--text)" : data.centerColor;

      const legend = data.slices.map(s => {
        const cls = selKey ? (selKey === s.key ? "legend-chip active" : "legend-chip dimmed") : "legend-chip";
        return `<button type="button" class="${cls}" data-slice-key="${ctx.escapeHtml(s.key)}">
          <span class="legend-dot" style="background:${s.color}"></span>
          <span class="legend-ico">${renderIco(s.icon, 13, "tag", s.isOtherGroup ? null : s.key)}</span>
          <span>${ctx.escapeHtml(s.label)} ${s.pct}%</span>
        </button>`;
      }).join("");

      return `<div class="chart-pager-slide" data-page="${pIdx}">
        <div class="donut-svg-stage">
          <svg class="donut-svg" viewBox="0 0 200 200" width="204" height="204" role="img" aria-label="Donut chart ${v.title}">
            <circle cx="${cx}" cy="${cy}" r="${insetR}" fill="none" stroke="var(--surface-3)" stroke-width="${baseStroke}" />
            <g class="donut-arcs-layer">${paths}</g>
            <text class="dc-top" x="100" y="88" text-anchor="middle" font-size="9.2" fill="var(--text-muted)" font-weight="700">${ctx.escapeHtml(topTxt)}</text>
            <text class="dc-mid" x="100" y="106" text-anchor="middle" font-size="11.5" fill="${midCol}" font-weight="800">${ctx.escapeHtml(midTxt)}</text>
            <text class="dc-bot" x="100" y="121" text-anchor="middle" font-size="9" fill="var(--text-muted)" font-weight="600">${ctx.escapeHtml(botTxt)}</text>
          </svg>
        </div>
        <div class="chart-legend">${legend}</div>
      </div>`;
    }).join("");

    const tabsHtml = variants.map((v, i) =>
      `<button type="button" class="pager-pill ${uiState.donutPage === i ? "active" : ""}" data-go-page="${i}">${v.short}</button>`
    ).join("");
    const dotsHtml = variants.map((_, i) =>
      `<span class="pager-dot ${uiState.donutPage === i ? "active" : ""}" data-go-page="${i}"></span>`
    ).join("");

    el.innerHTML = `
      <div class="chart-pager-wrap">
        <div class="pager-head-row">
          <div class="pager-pills">${tabsHtml}</div>
        </div>
        <div class="chart-pager-track" data-pager="donut">${slidesHtml}</div>
        <div class="pager-footer-row">
          <span class="chart-hint-bl" aria-hidden="true">Tap untuk sorot</span>
          <div class="pager-dots">${dotsHtml}</div>
          <span style="width:74px;"></span>
        </div>
      </div>`;

    // T7(b): ONE unified animation progress (0 -> 1) across all slices of each slide
    const startTs = performance.now();
    const animDur = 340;
    const animateAllArcs = (now) => {
      const t = Math.min(1, (now - startTs) / animDur);
      const eased = 1 - Math.pow(1 - t, 3);
      variants.forEach((_, pIdx) => {
        const data = slideModels[pIdx];
        if (!data.slices.length) return;
        const slide = el.querySelector(`.chart-pager-slide[data-page="${pIdx}"]`);
        if (!slide) return;
        const arcs = computeDonutArcs(data.slices, SLICE_GAP_DEGREES, eased);
        const pathNodes = slide.querySelectorAll(".donut-arcs-layer path[data-slice-key]");
        arcs.forEach((a, i) => {
          if (pathNodes[i]) pathNodes[i].setAttribute("d", describeArcPath(cx, cy, insetR, a.startDeg, a.sweepDeg));
        });
      });
      if (t < 1) requestAnimationFrame(animateAllArcs);
    };
    requestAnimationFrame(animateAllArcs);

    const track = el.querySelector(".chart-pager-track");
    const syncIndicators = (pIdx) => {
      uiState.donutPage = pIdx;
      el.querySelectorAll(".pager-pill").forEach((b, i) => b.classList.toggle("active", i === pIdx));
      el.querySelectorAll(".pager-dot").forEach((d, i) => d.classList.toggle("active", i === pIdx));
    };

    requestAnimationFrame(() => {
      if (track && track.clientWidth > 0 && uiState.donutPage > 0) {
        track.scrollTo({ left: uiState.donutPage * track.clientWidth, behavior: "instant" });
      }
    });

    let scrollTimer = null;
    track.addEventListener("scroll", () => {
      clearTimeout(scrollTimer);
      scrollTimer = setTimeout(() => {
        if (track.clientWidth > 0) {
          const pIdx = Math.round(track.scrollLeft / track.clientWidth);
          if (pIdx >= 0 && pIdx < variants.length && pIdx !== uiState.donutPage) {
            syncIndicators(pIdx);
          }
        }
      }, 60);
    }, { passive: true });

    el.querySelectorAll("[data-go-page]").forEach(btn => {
      btn.addEventListener("click", () => {
        const pIdx = Number(btn.getAttribute("data-go-page"));
        syncIndicators(pIdx);
        if (track.clientWidth > 0) track.scrollTo({ left: pIdx * track.clientWidth, behavior: "smooth" });
      });
    });

    // Wire polar atan2 ring hit-testing + legend tap + "Lainnya" bottom sheet
    variants.forEach((v, pIdx) => {
      const slide = el.querySelector(`.chart-pager-slide[data-page="${pIdx}"]`);
      const data = slideModels[pIdx];
      if (!slide || !data.slices.length) return;
      const finalArcs = computeDonutArcs(data.slices, SLICE_GAP_DEGREES, 1);

      const applyVisualSelection = (nextKey) => {
        const active = data.slices.find(s => s.key === nextKey) || null;
        slide.querySelectorAll("path[data-slice-key]").forEach(pNode => {
          const k = pNode.getAttribute("data-slice-key");
          const isSel = nextKey === k;
          const isDim = nextKey && !isSel;
          pNode.setAttribute("stroke-width", isSel ? String(activeStroke) : String(baseStroke));
          pNode.setAttribute("opacity", isDim ? "0.28" : "1");
        });
        slide.querySelectorAll(".legend-chip[data-slice-key]").forEach(b => {
          const k = b.getAttribute("data-slice-key");
          b.classList.toggle("active", nextKey === k);
          b.classList.toggle("dimmed", !!(nextKey && nextKey !== k));
        });
        const topEl = slide.querySelector(".dc-top");
        const midEl = slide.querySelector(".dc-mid");
        const botEl = slide.querySelector(".dc-bot");
        if (topEl && midEl && botEl) {
          topEl.textContent = active ? active.label.slice(0, 16) : data.centerTop;
          midEl.textContent = active ? ctx.formatIdr(active.val) : data.centerMid;
          midEl.setAttribute("fill", active ? "var(--text)" : data.centerColor);
          botEl.textContent = active ? (active.isOtherGroup ? `${active.pct}% • Tap lagi rincian` : `${active.pct}% dari total`) : data.centerBot;
        }
      };

      // R12: Two-step tap for "Lainnya" (1st tap selects only; 2nd tap opens detail sheet; empty space deselects)
      const handleSliceSelect = (key) => {
        const stateKey = `${containerId}:${pIdx}`;
        if (!key) {
          if (uiState.selectedDonutKey[stateKey] !== null) {
            uiState.selectedDonutKey[stateKey] = null;
            applyVisualSelection(null);
          }
          return;
        }
        const sliceObj = data.slices.find(s => s.key === key);
        if (!sliceObj) return;
        const curKey = uiState.selectedDonutKey[stateKey] || null;
        if (sliceObj.isOtherGroup) {
          if (curKey === key) {
            if (ctx.openDonutOtherSheet) ctx.openDonutOtherSheet(sliceObj.groupedItems, v.title, data.total);
            return;
          }
          uiState.selectedDonutKey[stateKey] = key;
          applyVisualSelection(key);
          return;
        }
        const nextKey = (curKey === key) ? null : key;
        uiState.selectedDonutKey[stateKey] = nextKey;
        applyVisualSelection(nextKey);
      };

      const svgEl = slide.querySelector(".donut-svg");
      if (svgEl) {
        svgEl.addEventListener("click", (ev) => {
          const rect = svgEl.getBoundingClientRect();
          if (!rect.width || !rect.height) return;
          const svgX = ((ev.clientX - rect.left) / rect.width) * 200;
          const svgY = ((ev.clientY - rect.top) / rect.height) * 200;
          const hit = hitTestDonut(svgX - cx, svgY - cy, hitInnerR, hitOuterR, finalArcs);
          handleSliceSelect(hit ? hit.slice.key : null);
        });
      }

      slide.querySelectorAll(".legend-chip[data-slice-key]").forEach(node => {
        node.addEventListener("click", () => handleSliceSelect(node.getAttribute("data-slice-key")));
      });
    });
  }

  /* ==================== BUCKET BUILDER FOR BAR & LINE ==================== */
  function buildAdaptiveBuckets(txs, range) {
    const tf = range.timeframe || "daily";
    const buckets = {};
    const order = [];
    const ensure = (key, label) => {
      if (!buckets[key]) { buckets[key] = { key, label, inc: 0, exp: 0 }; order.push(key); }
      return buckets[key];
    };

    if (tf === "daily") {
      const sorted = [...txs].sort((a, b) => (a.time || "00:00").localeCompare(b.time || "00:00"));
      sorted.forEach(t => {
        if (t.type !== "income" && t.type !== "expense") return;
        const hr = (t.time || "12:00").slice(0, 2) + ":00";
        const b = ensure(hr, hr);
        if (t.type === "income") b.inc += Number(t.amount || 0);
        else b.exp += Number(t.amount || 0);
      });
    } else if (tf === "three_months" || tf === "yearly") {
      const s = range.startDate.split("-").map(Number);
      const e = range.endDate.split("-").map(Number);
      let y = s[0], m = s[1], guard = 0;
      while ((y < e[0] || (y === e[0] && m <= e[1])) && guard++ < 36) {
        const key = `${y}-${String(m).padStart(2, "0")}`;
        ensure(key, MONTH_SHORT[m - 1]);
        m++;
        if (m > 12) { m = 1; y++; }
      }
      txs.forEach(t => {
        if (t.type !== "income" && t.type !== "expense") return;
        const key = (t.date || "").slice(0, 7);
        const b = ensure(key, MONTH_SHORT[(Number(key.slice(5, 7)) || 1) - 1] || key);
        if (t.type === "income") b.inc += Number(t.amount || 0);
        else b.exp += Number(t.amount || 0);
      });
    } else {
      const sorted = [...txs].sort((a, b) => (a.date || "").localeCompare(b.date || ""));
      sorted.forEach(t => {
        if (t.type !== "income" && t.type !== "expense") return;
        const key = t.date;
        const lbl = key.slice(8, 10) + "/" + key.slice(5, 7);
        const b = ensure(key, lbl);
        if (t.type === "income") b.inc += Number(t.amount || 0);
        else b.exp += Number(t.amount || 0);
      });
    }
    const all = order.map(k => buckets[k]);
    return tf === "custom" ? all : all.slice(-14);
  }

  /* ==================== ZOOM & PAN CONTROLLER (CUSTOM ONLY) ==================== */
  function attachZoomPan(stageEl, vpKey, allowZoom, onTransform, pagerTrackToArbitrate = null) {
    if (!allowZoom || !stageEl) return;
    const vp = getViewport(vpKey, true);

    const syncPagerLock = () => {
      if (!pagerTrackToArbitrate) return;
      const locked = vp.zoom > 1.01;
      pagerTrackToArbitrate.style.overflowX = locked ? "hidden" : "auto";
      stageEl.style.touchAction = locked ? "none" : "pan-y pinch-zoom";
    };
    syncPagerLock();

    let pinchStartDist = 0, pinchStartZoom = 1, pinchAnchor = 0.5;
    let dragStartX = null, dragStartPan = 0, lastTapAt = 0;

    stageEl.addEventListener("touchstart", (e) => {
      if (e.touches.length === 2) {
        const dx = e.touches[0].clientX - e.touches[1].clientX;
        const dy = e.touches[0].clientY - e.touches[1].clientY;
        pinchStartDist = Math.hypot(dx, dy) || 1;
        pinchStartZoom = vp.zoom;
        const rect = stageEl.getBoundingClientRect();
        const midX = (e.touches[0].clientX + e.touches[1].clientX) / 2;
        pinchAnchor = rect.width > 0 ? (midX - rect.left) / rect.width : 0.5;
        dragStartX = null;
      } else if (e.touches.length === 1) {
        const now = Date.now();
        if (now - lastTapAt < 280 && vp.zoom > 1.01) {
          vp.zoom = 1; vp.pan = 0; syncPagerLock(); onTransform(); lastTapAt = 0; return;
        }
        lastTapAt = now;
        if (vp.zoom > 1.01) { dragStartX = e.touches[0].clientX; dragStartPan = vp.pan; }
      }
    }, { passive: true });

    stageEl.addEventListener("touchmove", (e) => {
      if (e.touches.length === 2 && pinchStartDist > 0) {
        e.preventDefault();
        const dx = e.touches[0].clientX - e.touches[1].clientX;
        const dy = e.touches[0].clientY - e.touches[1].clientY;
        const curDist = Math.hypot(dx, dy) || 1;
        const targetZoom = clampZoom(pinchStartZoom * (curDist / pinchStartDist));
        zoomAround(vp, targetZoom / vp.zoom, pinchAnchor);
        syncPagerLock();
        onTransform();
      } else if (e.touches.length === 1 && dragStartX !== null && vp.zoom > 1.01) {
        e.preventDefault();
        const rect = stageEl.getBoundingClientRect();
        const dxPx = e.touches[0].clientX - dragStartX;
        const deltaPan = rect.width > 0 ? -(dxPx / rect.width) * (1 / vp.zoom) : 0;
        vp.pan = clampPan(dragStartPan + deltaPan, vp.zoom);
        onTransform();
      }
    }, { passive: false });

    stageEl.addEventListener("touchend", () => {
      pinchStartDist = 0; dragStartX = null; syncPagerLock();
    }, { passive: true });
  }

  function renderZoomToolbarHtml(vp, allowZoom) {
    if (!allowZoom) return "";
    return `<div class="zoom-toolbar">
      <span class="zoom-badge">${vp.zoom.toFixed(1)}x</span>
      <button type="button" class="zoom-btn" data-zoom-act="out" aria-label="Perkecil grafik">−</button>
      <button type="button" class="zoom-btn" data-zoom-act="in" aria-label="Perbesar grafik">+</button>
      <button type="button" class="zoom-btn" data-zoom-act="reset" aria-label="Reset zoom">Reset</button>
    </div>`;
  }

  function wireZoomToolbar(rootEl, vpKey, onTransform) {
    const vp = getViewport(vpKey, true);
    rootEl.querySelectorAll("[data-zoom-act]").forEach(btn => {
      btn.addEventListener("click", () => {
        const act = btn.getAttribute("data-zoom-act");
        if (act === "in") zoomAround(vp, 1.5, 0.5);
        else if (act === "out") zoomAround(vp, 1 / 1.5, 0.5);
        else { vp.zoom = 1; vp.pan = 0; }
        onTransform();
      });
    });
  }

  /* ==================== BAR CHART ==================== */
  function drawBar(el, txs, range, ctx) {
    const allItems = buildAdaptiveBuckets(txs, range);
    if (!allItems.length) {
      return renderEmpty(el, "bar-chart-2", "Belum Ada Aktivitas", "Pemasukan & pengeluaran periode ini akan tampil sebagai grafik batang.");
    }
    const allowZoom = range.timeframe === "custom" && allItems.length > 4;
    const vpKey = `${el.id || "bar"}:bar`;
    const vp = getViewport(vpKey, allowZoom);

    const draw = () => {
      const win = computeWindow(allItems.length, vp);
      const visibleRaw = allItems.slice(win.start, win.end + 1);
      const items = downsampleItems(visibleRaw, b => Math.max(b.inc, b.exp), allowZoom ? 28 : 14);
      const maxVal = Math.max(1, ...items.flatMap(b => [b.inc, b.exp]));

      const W = 340, H = 198, padL = 10, padR = 10, padB = 28, padT = 24;
      const plotH = H - padB - padT;
      const colW = (W - padL - padR) / items.length;

      const xCenters = items.map((_, i) => padL + i * colW + colW / 2);
      const peakVals = items.map(b => Math.max(b.inc, b.exp));
      const labelIdx = selectLabelIndices(peakVals, xCenters, items.length > 8 ? 44 : 34);

      const gridLines = [0.25, 0.5, 0.75, 1].map(f => {
        const gy = (H - padB) - f * plotH;
        return `<line x1="${padL}" y1="${gy}" x2="${W - padR}" y2="${gy}" stroke="var(--border)" stroke-dasharray="3 3" stroke-width="0.8" />`;
      }).join("");

      const bars = items.map((b, i) => {
        const x = padL + i * colW;
        const hInc = (b.inc / maxVal) * plotH;
        const hExp = (b.exp / maxVal) * plotH;
        const bw = Math.max(3.5, Math.min(13, colW * 0.36));
        const xInc = x + (colW - (bw * 2 + 2)) / 2;
        const xExp = xInc + bw + 2;
        const showX = items.length <= 7 || i % Math.ceil(items.length / 6) === 0 || i === items.length - 1;
        const tip = `${b.label}: Masuk ${ctx.formatIdr(b.inc)} | Keluar ${ctx.formatIdr(b.exp)}`;

        let valLbl = "";
        if (labelIdx.has(i) && peakVals[i] > 0) {
          const isIncTop = b.inc >= b.exp;
          const topY = Math.max(12, (H - padB) - (isIncTop ? hInc : hExp) - 4);
          const col = isIncTop ? "var(--tx-income)" : "var(--tx-expense)";
          valLbl = `<text x="${xCenters[i]}" y="${topY}" text-anchor="middle" font-size="8.5" font-weight="800" fill="${col}">${ctx.escapeHtml(ctx.formatCompact(peakVals[i]))}</text>`;
        }

        return `<g data-tip="${ctx.escapeHtml(tip)}" style="cursor:pointer;">
          <rect x="${xInc}" y="${H - padB - hInc}" width="${bw}" height="${Math.max(0, hInc)}" rx="3" fill="var(--tx-income)" />
          <rect x="${xExp}" y="${H - padB - hExp}" width="${bw}" height="${Math.max(0, hExp)}" rx="3" fill="var(--tx-expense)" />
          ${valLbl}
          ${showX ? `<text x="${xCenters[i]}" y="${H - 8}" text-anchor="middle" font-size="8.8" fill="var(--text-muted)" font-weight="600">${ctx.escapeHtml(b.label)}</text>` : ""}
        </g>`;
      }).join("");

      el.innerHTML = `
        <div class="zoom-header-row">
          <span class="zoom-meta">${allowZoom ? `Tampil ${visibleRaw.length} dari ${allItems.length} titik` : ""}</span>
          ${renderZoomToolbarHtml(vp, allowZoom)}
        </div>
        <div class="chart-stage" data-stage="bar">
          <svg viewBox="0 0 ${W} ${H}" width="100%" style="max-height:212px;">
            ${gridLines}
            ${bars}
          </svg>
        </div>
        <div class="chart-legend">
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-income)"></span>Pemasukan</span>
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-expense)"></span>Pengeluaran</span>
        </div>`;

      el.querySelectorAll("[data-tip]").forEach(g => g.addEventListener("click", () => ctx.toast(g.getAttribute("data-tip"))));
      if (allowZoom) {
        wireZoomToolbar(el, vpKey, draw);
        attachZoomPan(el.querySelector('[data-stage="bar"]'), vpKey, true, draw);
      }
    };
    draw();
  }

  /* ==================== LINE / AREA PAGER ==================== */
  function drawLinePager(el, txs, range, ctx) {
    const allItems = buildAdaptiveBuckets(txs, range);
    if (!allItems.length) {
      return renderEmpty(el, "trending-up", "Belum Ada Tren", "Catat transaksi untuk melihat grafik garis pengeluaran, pemasukan, dan gabungan.");
    }
    const allowZoom = range.timeframe === "custom" && allItems.length > 3;
    const containerId = el.id || "line_default";
    const vpKey = `${containerId}:line`;
    const vp = getViewport(vpKey, allowZoom);

    const variants = [
      { id: "expense", label: "Pengeluaran" },
      { id: "income", label: "Pemasukan" },
      { id: "combined", label: "Gabungan" }
    ];

    const renderSingleLineSvg = (variantId, rawVisible) => {
      const valSelector = variantId === "income" ? b => b.inc : variantId === "expense" ? b => b.exp : b => Math.max(b.inc, b.exp);
      const sampled = downsampleItems(rawVisible, valSelector, allowZoom ? 42 : 24);
      const pts = sampled.length === 1 ? [sampled[0], sampled[0]] : sampled;
      const W = 340, H = 196, padL = 22, padR = 22, padT = 24, padB = 26;
      const plotW = W - padL - padR, plotH = H - padT - padB;

      const seriesValues = variantId === "income" ? pts.map(p => p.inc) : variantId === "expense" ? pts.map(p => p.exp) : pts.flatMap(p => [p.inc, p.exp]);
      const maxV = Math.max(1, ...seriesValues) * 1.12;
      const xOf = (i) => padL + (i / Math.max(1, pts.length - 1)) * plotW;
      const yOf = (v) => (H - padB) - (Math.max(0, v) / maxV) * plotH;

      const xCoords = pts.map((_, i) => xOf(i));
      const grid = [0.25, 0.5, 0.75, 1].map(f => {
        const gy = (H - padB) - f * plotH;
        return `<line x1="${padL}" y1="${gy}" x2="${W - padR}" y2="${gy}" stroke="var(--border)" stroke-dasharray="3 3" stroke-width="0.7" />`;
      }).join("");

      const buildSeries = (vals, colorVar, gradId, isDashed = false, showArea = true, showLabels = true) => {
        const coords = vals.map((v, i) => ({ x: xCoords[i], y: yOf(v), val: v, label: pts[i].label }));
        const lineD = coords.map((c, i) => `${i === 0 ? "M" : "L"}${c.x.toFixed(1)},${c.y.toFixed(1)}`).join(" ");
        const areaD = `${lineD} L${coords[coords.length - 1].x},${H - padB} L${coords[0].x},${H - padB} Z`;
        const lblSet = showLabels ? selectLabelIndices(vals, xCoords, pts.length > 10 ? 48 : 36) : new Set();

        const dots = coords.map((c, i) => {
          const tip = `${c.label}: ${ctx.formatIdr(c.val)}`;
          const lbl = (lblSet.has(i) && c.val > 0)
            ? `<text x="${c.x.toFixed(1)}" y="${Math.max(12, c.y - 7).toFixed(1)}" text-anchor="middle" font-size="8.5" font-weight="800" fill="${colorVar}">${ctx.escapeHtml(ctx.formatCompact(c.val))}</text>`
            : "";
          return `${lbl}<circle cx="${c.x.toFixed(1)}" cy="${c.y.toFixed(1)}" r="${pts.length > 24 ? 2.6 : 3.8}" fill="${colorVar}" stroke="var(--surface)" stroke-width="1.3" style="cursor:pointer;" data-tip="${ctx.escapeHtml(tip)}" />`;
        }).join("");

        return `
          ${showArea ? `<defs><linearGradient id="${gradId}" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="${colorVar}" stop-opacity="0.26" /><stop offset="100%" stop-color="${colorVar}" stop-opacity="0.02" /></linearGradient></defs><path d="${areaD}" fill="url(#${gradId})" />` : ""}
          <path d="${lineD}" fill="none" stroke="${colorVar}" stroke-width="${isDashed ? 1.8 : 2.5}" ${isDashed ? 'stroke-dasharray="4 3"' : ""} stroke-linecap="round" stroke-linejoin="round" />
          ${dots}`;
      };

      let body = "", legendHtml = "";
      if (variantId === "expense") body = buildSeries(pts.map(p => p.exp), "var(--tx-expense)", `lg_exp_${containerId}`);
      else if (variantId === "income") body = buildSeries(pts.map(p => p.inc), "var(--tx-income)", `lg_inc_${containerId}`);
      else {
        body = buildSeries(pts.map(p => p.inc), "var(--tx-income)", `lg_cinc_${containerId}`, false, true, true)
             + buildSeries(pts.map(p => p.exp), "var(--tx-expense)", `lg_cexp_${containerId}`, false, true, false);
        legendHtml = `<div class="chart-legend" style="margin-top:6px;">
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-income)"></span>Pemasukan</span>
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-expense)"></span>Pengeluaran</span>
        </div>`;
      }

      return `<svg viewBox="0 0 ${W} ${H}" width="100%" style="max-height:210px;">
        ${grid}${body}
        <text x="${padL}" y="${H - 7}" font-size="9" fill="var(--text-muted)">${ctx.escapeHtml(pts[0].label)}</text>
        <text x="${W - padR}" y="${H - 7}" text-anchor="end" font-size="9" fill="var(--text-muted)">${ctx.escapeHtml(pts[pts.length - 1].label)}</text>
      </svg>${legendHtml}`;
    };

    const drawAllSlides = () => {
      const win = computeWindow(allItems.length, vp);
      const visibleRaw = allItems.slice(win.start, win.end + 1);
      const tabsHtml = variants.map((v, i) => `<button type="button" class="pager-pill ${uiState.linePage === i ? "active" : ""}" data-lgo="${i}">${v.label}</button>`).join("");
      const dotsHtml = variants.map((_, i) => `<span class="pager-dot ${uiState.linePage === i ? "active" : ""}" data-lgo="${i}"></span>`).join("");
      const slidesHtml = variants.map((v, i) => `<div class="chart-pager-slide" data-lpage="${i}"><div class="chart-stage" data-stage="line_${i}">${renderSingleLineSvg(v.id, visibleRaw)}</div></div>`).join("");

      el.innerHTML = `<div class="chart-pager-wrap">
        <div class="pager-head-row"><div class="pager-pills">${tabsHtml}</div>${renderZoomToolbarHtml(vp, allowZoom)}</div>
        <div class="chart-pager-track" data-pager="line">${slidesHtml}</div>
        <div class="pager-footer-row" style="justify-content:center;"><div class="pager-dots">${dotsHtml}</div></div>
      </div>`;

      const track = el.querySelector(".chart-pager-track");
      const syncInd = (idx) => {
        uiState.linePage = idx;
        el.querySelectorAll(".pager-pill").forEach((b, i) => b.classList.toggle("active", i === idx));
        el.querySelectorAll(".pager-dot").forEach((d, i) => d.classList.toggle("active", i === idx));
      };
      requestAnimationFrame(() => {
        if (track && track.clientWidth > 0 && uiState.linePage > 0) track.scrollTo({ left: uiState.linePage * track.clientWidth, behavior: "instant" });
      });

      let tmr = null;
      track.addEventListener("scroll", () => {
        if (vp.zoom > 1.01) return;
        clearTimeout(tmr);
        tmr = setTimeout(() => {
          if (track.clientWidth > 0) {
            const pIdx = Math.round(track.scrollLeft / track.clientWidth);
            if (pIdx >= 0 && pIdx < variants.length) syncInd(pIdx);
          }
        }, 60);
      }, { passive: true });

      el.querySelectorAll("[data-lgo]").forEach(btn => btn.addEventListener("click", () => {
        const idx = Number(btn.getAttribute("data-lgo")); syncInd(idx);
        if (track.clientWidth > 0) track.scrollTo({ left: idx * track.clientWidth, behavior: "smooth" });
      }));
      el.querySelectorAll("[data-tip]").forEach(node => node.addEventListener("click", () => ctx.toast(node.getAttribute("data-tip"))));

      if (allowZoom) {
        wireZoomToolbar(el, vpKey, drawAllSlides);
        el.querySelectorAll("[data-stage^='line_']").forEach(st => attachZoomPan(st, vpKey, true, drawAllSlides, track));
      }
    };
    drawAllSlides();
  }

  /* ==================== CANDLESTICK CHART ==================== */
  function buildBalanceOhlc(allTxs, activePockets, range) {
    const sorted = [...allTxs].sort((a, b) => (a.timestampEpochMs || 0) - (b.timestampEpochMs || 0));
    let bal = activePockets.reduce((s, p) => s + Number(p.initialBalance || 0), 0);
    const daily = {};
    for (const t of sorted) {
      const amt = Number(t.amount || 0);
      if (t.type === "income") bal += amt;
      else if (t.type === "expense") bal -= amt;
      else if (t.type === "adjustment") bal += amt;
      else if (t.type === "investment") bal += (t.invDir === "in" ? amt : -amt);

      if (t.date >= range.startDate && t.date <= range.endDate) {
        if (!daily[t.date]) daily[t.date] = { open: bal, high: bal, low: bal, close: bal };
        daily[t.date].high = Math.max(daily[t.date].high, bal);
        daily[t.date].low = Math.min(daily[t.date].low, bal);
        daily[t.date].close = bal;
      }
    }
    const dates = Object.keys(daily).sort();
    const trimmed = range.timeframe === "custom" ? dates : dates.slice(-14);
    let prev = trimmed.length ? daily[trimmed[0]].open : bal;
    return trimmed.map(d => {
      const o = prev;
      const item = { date: d, label: d.slice(8, 10) + "/" + d.slice(5, 7), open: o, high: Math.max(o, daily[d].high), low: Math.min(o, daily[d].low), close: daily[d].close };
      prev = item.close;
      return item;
    });
  }

  function drawCandle(el, allTxs, activePockets, range, ctx) {
    const allPts = buildBalanceOhlc(allTxs, activePockets, range);
    if (!allPts.length) {
      return renderEmpty(el, "bar-chart-2", "Belum Ada Pergerakan Saldo", "Grafik candlestick menampilkan rentang naik/turun saldo harian.");
    }
    const allowZoom = range.timeframe === "custom" && allPts.length > 4;
    const vpKey = `${el.id || "candle"}:candle`;
    const vp = getViewport(vpKey, allowZoom);

    const draw = () => {
      const win = computeWindow(allPts.length, vp);
      const visible = allPts.slice(win.start, win.end + 1);
      const pts = downsampleItems(visible, p => p.close, allowZoom ? 32 : 14);
      const W = 340, H = 198, padL = 16, padR = 16, padT = 24, padB = 26;
      const minV = Math.min(...pts.map(p => p.low));
      const maxV = Math.max(...pts.map(p => p.high));
      const span = Math.max(1, maxV - minV);
      const step = (W - padL - padR) / pts.length;
      const yOf = v => (H - padB) - ((v - minV) / span) * (H - padT - padB);

      const xCenters = pts.map((_, i) => padL + i * step + step / 2);
      const labelSet = selectLabelIndices(pts.map(p => p.close), xCenters, 48);

      const candles = pts.map((p, i) => {
        const cx = xCenters[i];
        const up = p.close >= p.open;
        const col = up ? "var(--tx-income)" : "var(--tx-expense)";
        const yTop = yOf(Math.max(p.open, p.close));
        const yBot = yOf(Math.min(p.open, p.close));
        const bw = Math.max(4, Math.min(13, step * 0.56));
        const tip = `${p.date}: Buka ${ctx.formatIdr(p.open)} → Tutup ${ctx.formatIdr(p.close)} (High ${ctx.formatIdr(p.high)}, Low ${ctx.formatIdr(p.low)})`;
        const lbl = labelSet.has(i)
          ? `<text x="${cx}" y="${Math.max(11, yOf(p.high) - 4)}" text-anchor="middle" font-size="8.2" font-weight="800" fill="${col}">${ctx.escapeHtml(ctx.formatCompact(p.close))}</text>`
          : "";
        return `<g data-tip="${ctx.escapeHtml(tip)}" style="cursor:pointer;">
          <line x1="${cx}" y1="${yOf(p.high)}" x2="${cx}" y2="${yOf(p.low)}" stroke="${col}" stroke-width="2" />
          <rect x="${cx - bw / 2}" y="${yTop}" width="${bw}" height="${Math.max(4, yBot - yTop)}" rx="2" fill="${col}" />
          ${lbl}
        </g>`;
      }).join("");

      el.innerHTML = `
        <div class="zoom-header-row">
          <span class="zoom-meta">High: ${ctx.escapeHtml(ctx.formatCompact(maxV))} • Low: ${ctx.escapeHtml(ctx.formatCompact(minV))}</span>
          ${renderZoomToolbarHtml(vp, allowZoom)}
        </div>
        <div class="chart-stage" data-stage="candle">
          <svg viewBox="0 0 ${W} ${H}" width="100%" style="max-height:212px;">
            ${candles}
            <text x="${padL}" y="${H - 7}" font-size="8.8" fill="var(--text-muted)">${ctx.escapeHtml(pts[0].label)}</text>
            <text x="${W - padR}" y="${H - 7}" text-anchor="end" font-size="8.8" fill="var(--text-muted)">${ctx.escapeHtml(pts[pts.length - 1].label)}</text>
          </svg>
        </div>
        <div class="chart-legend">
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-income)"></span>Saldo Naik</span>
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-expense)"></span>Saldo Turun</span>
        </div>`;

      el.querySelectorAll("[data-tip]").forEach(g => g.addEventListener("click", () => ctx.toast(g.getAttribute("data-tip"))));
      if (allowZoom) {
        wireZoomToolbar(el, vpKey, draw);
        attachZoomPan(el.querySelector('[data-stage="candle"]'), vpKey, true, draw);
      }
    };
    draw();
  }

  /* ==================== T10: HEATMAP (SINGLE-MONTH GRID <= 1 MONTH | CONTRIBUTION GRAPH > 1 MONTH) ==================== */
  function quantilePercentile(sorted, p) {
    if (!sorted.length) return 0;
    if (sorted.length === 1) return sorted[0];
    const pos = Math.max(0, Math.min(1, p)) * (sorted.length - 1);
    const lo = Math.floor(pos), hi = Math.ceil(pos);
    return lo === hi ? sorted[lo] : Math.round(sorted[lo] + (pos - lo) * (sorted[hi] - sorted[lo]));
  }

  function buildQuantileClassifier(values) {
    const nonZero = values.map(v => Math.abs(v)).filter(v => v > 0).sort((a, b) => a - b);
    const minMag = nonZero[0] || 0;
    const maxMag = nonZero[nonZero.length - 1] || 0;
    const distinct = new Set(nonZero).size;
    const q25 = quantilePercentile(nonZero, 0.25);
    const q50 = quantilePercentile(nonZero, 0.50);
    const q75 = quantilePercentile(nonZero, 0.75);
    const levelOf = (mag) => {
      if (mag <= 0) return 0;
      if (minMag === maxMag) return 2;
      if (distinct >= 4) return mag <= q25 ? 1 : mag <= q50 ? 2 : mag <= q75 ? 3 : 4;
      const r = (Math.sqrt(mag) - Math.sqrt(minMag)) / Math.max(1e-6, Math.sqrt(maxMag) - Math.sqrt(minMag));
      return r < 0.25 ? 1 : r < 0.5 ? 2 : r < 0.75 ? 3 : 4;
    };
    return { minMag, maxMag, levelOf };
  }

  function shouldUseMultiMonthHeatmap(range) {
    if (range.timeframe === "three_months" || range.timeframe === "yearly") return true;
    if (!range.startDate || !range.endDate) return false;
    const [sy, sm, sd] = range.startDate.split("-").map(Number);
    const [ey, em, ed] = range.endDate.split("-").map(Number);
    const d1 = new Date(sy, sm - 1, sd), d2 = new Date(ey, em - 1, ed);
    const spanDays = Math.round((d2 - d1) / 86400000) + 1;
    return spanDays > SINGLE_MONTH_MAX_DAYS;
  }

  function singleMonthLevelStyle(level, tone, isDark) {
    if (level === 0 || tone === "neutral") return { bg: "var(--surface-2)", fg: "var(--text-muted)" };
    if (tone === "positive") {
      const ramp = isDark ? ["#142D23", "#1C4D39", "#247052", "#4ADE80"] : ["#E7F4EE", "#B7DFCD", "#3B9C73", "#1E6F4E"];
      const fgs = isDark ? ["#D1FAE5", "#D1FAE5", "#FFFFFF", "#062A1B"] : ["#114732", "#114732", "#FFFFFF", "#FFFFFF"];
      return { bg: ramp[level - 1], fg: fgs[level - 1] };
    }
    const ramp = isDark ? ["#351B1D", "#5E2529", "#8E3338", "#D96B6B"] : ["#FBECEC", "#EBC0C0", "#CF6363", "#B23A3A"];
    const fgs = isDark ? ["#FAD2D2", "#FAD2D2", "#FFFFFF", "#2E0909"] : ["#6E1E1E", "#6E1E1E", "#FFFFFF", "#FFFFFF"];
    return { bg: ramp[level - 1], fg: fgs[level - 1] };
  }

  function drawMultiMonthContributionHeatmap(el, dayMap, range, ctx) {
    const mode = uiState.heatmapMode || "expense";
    const containerId = el.id || "hm_contrib";
    const [sy, sm, sd] = range.startDate.split("-").map(Number);
    const [ey, em, ed] = range.endDate.split("-").map(Number);
    const cur = new Date(sy, sm - 1, sd);
    const end = new Date(ey, em - 1, ed);

    const days = [];
    let guard = 0;
    while (cur <= end && guard++ < 1200) {
      const iso = `${cur.getFullYear()}-${String(cur.getMonth() + 1).padStart(2, "0")}-${String(cur.getDate()).padStart(2, "0")}`;
      const rec = dayMap[iso] || { exp: 0, inc: 0 };
      const val = mode === "income" ? rec.inc : mode === "net" ? (rec.inc - rec.exp) : rec.exp;
      days.push({ iso, dayNum: cur.getDate(), monIdx: cur.getMonth(), year: cur.getFullYear(), dow: cur.getDay(), exp: rec.exp, inc: rec.inc, val });
      cur.setDate(cur.getDate() + 1);
    }

    const { minMag, maxMag, levelOf } = buildQuantileClassifier(days.map(d => d.val));

    // Group into week columns (7 rows: Min..Sab) with collision-free month labels
    const columns = [];
    let slots = new Array(7).fill(null);
    let lastMonKey = "", lastLabelCol = -10;
    const flush = () => {
      const colIdx = columns.length;
      const firstValid = slots.find(Boolean);
      let mLabel = "";
      if (firstValid) {
        const day1 = slots.find(c => c && c.dayNum === 1);
        const target = day1 || (colIdx === 0 ? firstValid : null);
        if (target) {
          const mk = `${target.year}-${target.monIdx}`;
          if (mk !== lastMonKey && (colIdx - lastLabelCol) >= 2) {
            mLabel = MONTH_SHORT[target.monIdx];
            lastMonKey = mk; lastLabelCol = colIdx;
          }
        }
      }
      columns.push({ colIdx, mLabel, slots });
      slots = new Array(7).fill(null);
    };

    for (const d of days) {
      if (d.dow === 0 && slots.some(Boolean)) flush();
      slots[d.dow] = { ...d, lvl: levelOf(Math.abs(d.val)) };
    }
    if (slots.some(Boolean)) flush();

    const modeBtns = [
      { k: "expense", l: "Pengeluaran" },
      { k: "income", l: "Pemasukan" },
      { k: "net", l: "Bersih" }
    ].map(b => `<button type="button" class="pager-pill ${mode === b.k ? "active" : ""}" data-hm-mode="${b.k}">${b.l}</button>`).join("");

    const colStride = 18; // 14px cell + 4px gap
    const totalW = Math.max(240, columns.length * colStride);
    const wdLabels = WEEKDAY_SHORT.map((w, i) => `<div class="hm-contrib-wd">${i % 2 === 1 ? w : ""}</div>`).join("");
    const legendSwatches = [0, 1, 2, 3, 4].map(lv => `<span class="hm-swatch" style="background:var(--hm-grey-${lv});"></span>`).join("");

    const selDay = uiState.selectedHeatmapDay[containerId] || null;
    const selDetailText = selDay
      ? `${ctx.formatWeekdayDate(selDay.iso)} • Keluar ${ctx.formatIdr(selDay.exp)} | Masuk ${ctx.formatIdr(selDay.inc)}`
      : "Ketuk kotak hari untuk melihat total transaksi";

    el.innerHTML = `
      <div class="pager-head-row" style="margin-bottom:8px;">
        <div class="pager-pills">${modeBtns}</div>
        <span class="zoom-meta">${days.length} hari</span>
      </div>
      <div class="hm-contrib-wrap">
        <div class="hm-contrib-wd-col">
          <div class="hm-contrib-month-spacer"></div>
          ${wdLabels}
        </div>
        <div class="hm-contrib-scroll" data-hm-scroll="1">
          <div class="hm-contrib-canvas" style="width:${totalW}px;"></div>
        </div>
      </div>
      <div class="hm-contrib-detail" id="${containerId}_detail">${ctx.escapeHtml(selDetailText)}</div>
      <div class="hm-legend">
        <span>Sedikit</span>
        <div class="hm-swatches">${legendSwatches}</div>
        <span>Banyak${maxMag > 0 ? ` (${ctx.escapeHtml(ctx.formatCompact(maxMag))})` : ""}</span>
      </div>`;

    const scrollEl = el.querySelector("[data-hm-scroll]");
    const canvasEl = el.querySelector(".hm-contrib-canvas");
    const detailEl = el.querySelector(`#${containerId}_detail`);
    let lastWinKey = "";

    // Lazy horizontal window renderer: mounts only visible week columns + overscan buffer
    const renderVisibleColumns = () => {
      const vw = scrollEl.clientWidth || 300;
      const sl = scrollEl.scrollLeft || 0;
      const startCol = Math.max(0, Math.floor(sl / colStride) - 4);
      const endCol = Math.min(columns.length - 1, Math.ceil((sl + vw) / colStride) + 4);
      const winKey = `${startCol}:${endCol}`;
      if (winKey === lastWinKey) return;
      lastWinKey = winKey;

      let html = "";
      for (let c = startCol; c <= endCol; c++) {
        const col = columns[c];
        const leftPx = c * colStride;
        const cellsHtml = col.slots.map(cell => {
          if (!cell) return `<div class="hm-contrib-cell empty"></div>`;
          const isSel = uiState.selectedHeatmapDay[containerId]?.iso === cell.iso;
          return `<button type="button" class="hm-contrib-cell ${isSel ? "selected" : ""}"
            style="background:var(--hm-grey-${cell.lvl});"
            aria-label="${ctx.escapeHtml(cell.iso)}"
            data-iso="${cell.iso}" data-exp="${cell.exp}" data-inc="${cell.inc}"></button>`;
        }).join("");
        html += `<div class="hm-contrib-col" style="left:${leftPx}px;">
          <div class="hm-contrib-month">${ctx.escapeHtml(col.mLabel)}</div>
          ${cellsHtml}
        </div>`;
      }
      canvasEl.innerHTML = html;
      canvasEl.querySelectorAll(".hm-contrib-cell[data-iso]").forEach(btn => {
        btn.addEventListener("click", () => {
          const info = { iso: btn.getAttribute("data-iso"), exp: Number(btn.getAttribute("data-exp")), inc: Number(btn.getAttribute("data-inc")) };
          uiState.selectedHeatmapDay[containerId] = info;
          const msg = `${ctx.formatWeekdayDate(info.iso)} • Keluar ${ctx.formatIdr(info.exp)} | Masuk ${ctx.formatIdr(info.inc)}`;
          if (detailEl) detailEl.textContent = msg;
          canvasEl.querySelectorAll(".hm-contrib-cell.selected").forEach(n => n.classList.remove("selected"));
          btn.classList.add("selected");
          ctx.toast(msg);
        });
      });
    };

    renderVisibleColumns();
    scrollEl.addEventListener("scroll", () => requestAnimationFrame(renderVisibleColumns), { passive: true });
    // Auto-scroll to most recent weeks on initial render
    requestAnimationFrame(() => {
      if (scrollEl.scrollWidth > scrollEl.clientWidth) {
        scrollEl.scrollLeft = scrollEl.scrollWidth - scrollEl.clientWidth;
        renderVisibleColumns();
      }
    });

    el.querySelectorAll("[data-hm-mode]").forEach(b => {
      b.addEventListener("click", () => {
        uiState.heatmapMode = b.getAttribute("data-hm-mode");
        drawMultiMonthContributionHeatmap(el, dayMap, range, ctx);
      });
    });
  }

  function drawHeatmap(el, allTxs, range, ctx) {
    const dayMap = {};
    allTxs.forEach(t => {
      if (t.type !== "expense" && t.type !== "income") return;
      if (!dayMap[t.date]) dayMap[t.date] = { exp: 0, inc: 0 };
      if (t.type === "expense") dayMap[t.date].exp += Number(t.amount || 0);
      else dayMap[t.date].inc += Number(t.amount || 0);
    });

    // T10: Contribution-graph heatmap for ranges > 1 month (quarter, year, custom > 31 days)
    if (shouldUseMultiMonthHeatmap(range)) {
      drawMultiMonthContributionHeatmap(el, dayMap, range, ctx);
      return;
    }

    // Existing single-month calendar grid for <= 1 month
    const mode = uiState.heatmapMode || "expense";
    const isDark = document.body.classList.contains("dark");
    const parts = (range.endDate || "2026-12-01").split("-").map(Number);
    const y = parts[0], m = parts[1] - 1;
    const firstDow = new Date(y, m, 1).getDay();
    const daysInMonth = new Date(y, m + 1, 0).getDate();

    const visibleDays = [];
    for (let d = 1; d <= daysInMonth; d++) {
      const iso = `${y}-${String(m + 1).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
      const rec = dayMap[iso] || { exp: 0, inc: 0 };
      visibleDays.push({ iso, dayNum: d, exp: rec.exp, inc: rec.inc });
    }

    const getVal = (d) => mode === "income" ? d.inc : mode === "net" ? (d.inc - d.exp) : d.exp;
    const { minMag, maxMag, levelOf } = buildQuantileClassifier(visibleDays.map(getVal));

    const heads = WEEKDAY_SHORT.map(d => `<div class="hm-head">${d}</div>`).join("");
    let leadingBlanks = "";
    for (let i = 0; i < firstDow; i++) leadingBlanks += `<div></div>`;

    const cellsHtml = visibleDays.map(d => {
      const val = getVal(d);
      const mag = Math.abs(val);
      const lvl = levelOf(mag);
      const tone = mag === 0 ? "neutral" : mode === "income" ? "positive" : mode === "expense" ? "negative" : (val > 0 ? "positive" : "negative");
      const st = singleMonthLevelStyle(lvl, tone, isDark);
      const compact = mag > 0 ? ctx.formatCompact(mode === "net" ? val : mag) : "";
      const tip = `${ctx.formatWeekdayDate(d.iso)} • Keluar ${ctx.formatIdr(d.exp)} | Masuk ${ctx.formatIdr(d.inc)}`;
      return `<div class="hm-cell" style="background:${st.bg};color:${st.fg};" data-tip="${ctx.escapeHtml(tip)}">
        <span>${d.dayNum}</span>
        ${compact ? `<span class="hm-val">${ctx.escapeHtml(compact)}</span>` : ""}
      </div>`;
    }).join("");

    const legendTone = mode === "income" ? "positive" : "negative";
    const legendSwatches = [0, 1, 2, 3, 4].map(lv => {
      const st = singleMonthLevelStyle(lv, lv === 0 ? "neutral" : legendTone, isDark);
      return `<span class="hm-swatch" style="background:${st.bg};"></span>`;
    }).join("");

    const modeBtns = [
      { k: "expense", l: "Pengeluaran" },
      { k: "income", l: "Pemasukan" },
      { k: "net", l: "Bersih" }
    ].map(b => `<button type="button" class="pager-pill ${mode === b.k ? "active" : ""}" data-hm-mode="${b.k}">${b.l}</button>`).join("");

    el.innerHTML = `
      <div class="pager-head-row" style="margin-bottom:8px;">
        <div class="pager-pills">${modeBtns}</div>
      </div>
      <div style="font-size:11px;font-weight:700;color:var(--text-muted);margin-bottom:6px;width:100%;text-align:left;">${MONTH_SHORT[m]} ${y}</div>
      <div class="chart-stage" data-stage="hm" style="width:100%;">
        <div class="heatmap-grid">${heads}${leadingBlanks}${cellsHtml}</div>
      </div>
      <div class="hm-legend">
        <span>0</span>
        <div class="hm-swatches">${legendSwatches}</div>
        <span>${maxMag > 0 ? ctx.escapeHtml(ctx.formatCompact(minMag) + " – " + ctx.formatCompact(maxMag)) : "Kosong"}</span>
      </div>`;

    el.querySelectorAll("[data-hm-mode]").forEach(b => {
      b.addEventListener("click", () => {
        uiState.heatmapMode = b.getAttribute("data-hm-mode");
        drawHeatmap(el, allTxs, range, ctx);
      });
    });
    el.querySelectorAll("[data-tip]").forEach(c => c.addEventListener("click", () => ctx.toast(c.getAttribute("data-tip"))));
  }

  function invalidateCache() {
    uiState.lastSignature = {};
  }

  window.DompetKuCharts = {
    CHART_PALETTE,
    OTHER_SLICE_THRESHOLD,
    SLICE_GAP_DEGREES,
    groupDonutSlices,
    computeDonutArcs,
    hitTestDonut,
    drawDonut: drawDonutPager,
    drawBar,
    drawLine: drawLinePager,
    drawCandle,
    drawHeatmap,
    invalidateCache
  };
})();
