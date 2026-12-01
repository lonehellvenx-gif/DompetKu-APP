// DompetKu v3.0.0 — Interactive Infographic & Chart Engine
// Implements: [4] Heatmap (Expense/Income/Net quantile gradient), [5] Compact Value Labels,
// [8] 3-Variant Swipeable Donut Pager, [9] 3-Variant Swipeable Line/Area Pager,
// [15] Hoisted Signature Cache (Zero Tab-Switch Spin), [16] Custom-Period Zoom + Pan.
(function () {
  const CHART_PALETTE = [
    "#E11D48", "#2563EB", "#D97706", "#7C3AED",
    "#0D9488", "#EA580C", "#0284C7", "#16A34A",
    "#DB2777", "#4F46E5", "#CA8A04", "#64748B"
  ];
  const INCOME_PALETTE = [
    "#157A4B", "#0D9488", "#0284C7", "#16A34A",
    "#7C3AED", "#D97706", "#2563EB", "#64748B"
  ];
  const MONTH_SHORT = ["Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"];

  // Hoisted UI state across tab switches (prevents [15] animation replay & preserves active pager/mode)
  const uiState = {
    donutPage: 0,           // 0 = Pengeluaran, 1 = Pemasukan, 2 = Gabungan
    linePage: 0,            // 0 = Pengeluaran, 1 = Pemasukan, 2 = Gabungan
    heatmapMode: "expense", // "expense" | "income" | "net"
    selectedDonutKey: {},   // key: containerId:page -> selectedSliceId
    viewport: {},           // key: containerId:chartType -> { zoom: 1..10, pan: 0..1 }
    lastSignature: {}       // key: containerId -> signature string (skips redraw on tab switch!)
  };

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

  // Peak-preserving downsampler (mirrors ChartViewportMath.kt for 60 fps on 1-3 years daily data)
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

  // Collision-free compact value label selector (Work Item [5])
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

  function renderEmpty(el, ico, title, sub) {
    el.innerHTML = `<div class="empty-state"><span class="empty-ico">${ico}</span><b>${title}</b><br/>${sub}</div>`;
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

  /* ==================== [8] & [15] 3-VARIANT SWIPEABLE DONUT PAGER ==================== */
  function drawDonutPager(el, txs, range, ctx) {
    const containerId = el.id || "donut_default";
    const sig = buildDataSignature("donut", txs, range, `p${uiState.donutPage}|d${document.body.classList.contains("dark") ? 1 : 0}`);
    // [15] Tab-switch protection: if data & theme unchanged, skip DOM rebuild so animation NEVER replays!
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
      // Strictly exclude Koreksi Saldo (adjustment), transfer, and investment from category donut ([6])
      if (variantId === "expense" || variantId === "income") {
        const byCat = {};
        txs.filter(t => t.type === variantId).forEach(t => {
          const cid = t.categoryId || (variantId === "income" ? "c_other_i" : "c_other_e");
          byCat[cid] = (byCat[cid] || 0) + Math.max(0, Number(t.amount || 0));
        });
        const entries = Object.entries(byCat).sort((a, b) => b[1] - a[1]);
        const total = entries.reduce((s, [, v]) => s + v, 0);
        const pal = variantId === "income" ? INCOME_PALETTE : CHART_PALETTE;
        const slices = entries.map(([cid, val], i) => {
          const cat = ctx.getCat(cid);
          return {
            key: cid,
            label: cat.name,
            icon: cat.icon,
            val,
            pct: total > 0 ? Math.round((val / total) * 100) : 0,
            color: pal[i % pal.length]
          };
        });
        return {
          total,
          centerTop: variantId === "income" ? "TOTAL MASUK" : "TOTAL KELUAR",
          centerMid: ctx.formatIdr(total),
          centerBot: `${slices.length} kategori`,
          centerColor: variantId === "income" ? "var(--tx-income)" : "var(--text)",
          slices
        };
      }

      // Page 3: Combined Income vs Expense with Net Surplus/Defisit in center colored by [3]
      const inc = txs.filter(t => t.type === "income").reduce((s, t) => s + Math.max(0, Number(t.amount || 0)), 0);
      const exp = txs.filter(t => t.type === "expense").reduce((s, t) => s + Math.max(0, Number(t.amount || 0)), 0);
      const total = inc + exp;
      const net = inc - exp;
      const sign = ctx.signColor(net);
      const slices = [];
      if (inc > 0) slices.push({ key: "inc", label: "Pemasukan", icon: "↙️", val: inc, pct: Math.round((inc / total) * 100), color: "var(--tx-income)" });
      if (exp > 0) slices.push({ key: "exp", label: "Pengeluaran", icon: "↗️", val: exp, pct: Math.round((exp / total) * 100), color: "var(--tx-expense)" });
      return {
        total,
        centerTop: net >= 0 ? "SURPLUS BERSIH" : "DEFISIT BERSIH",
        centerMid: `${sign.signPrefix}${ctx.formatIdr(Math.abs(net))}`,
        centerBot: `${sign.arrowSymbol} ${total > 0 ? Math.round((inc / total) * 100) + "% masuk" : "0%"}`,
        centerColor: sign.textVar,
        slices
      };
    };

    const slidesHtml = variants.map((v, pIdx) => {
      const data = buildSliceData(v.id);
      if (!data.total || !data.slices.length) {
        return `<div class="chart-pager-slide" data-page="${pIdx}">
          <div class="empty-state" style="padding:28px 10px;"><span class="empty-ico">🍩</span><b>Belum Ada Data ${v.title}</b><br/>Transaksi ${v.title.toLowerCase()} periode ini akan muncul di sini.</div>
        </div>`;
      }
      const r = 68, cx = 100, cy = 100, C = 2 * Math.PI * r;
      let offset = 0;
      const selKey = uiState.selectedDonutKey[`${containerId}:${pIdx}`] || null;
      const activeSlice = data.slices.find(s => s.key === selKey) || null;

      // Static parent <g transform="rotate(-90 100 100)"> prevents CSS transform collision ([15])!
      const circles = data.slices.map(s => {
        const len = Math.max(1.8, (s.val / data.total) * C);
        const isSel = selKey === s.key;
        const isDim = selKey && !isSel;
        const cStr = `<circle class="donut-slice-v3" cx="${cx}" cy="${cy}" r="${r}" fill="none"
          stroke="${s.color}" stroke-width="${isSel ? 30 : 23}" opacity="${isDim ? 0.28 : 1}"
          stroke-dasharray="${len} ${Math.max(0, C - len)}" stroke-dashoffset="${-offset}"
          data-slice-key="${ctx.escapeHtml(s.key)}" />`;
        offset += len;
        return cStr;
      }).join("");

      const topTxt = activeSlice ? `${activeSlice.icon} ${activeSlice.label.slice(0, 14)}` : data.centerTop;
      const midTxt = activeSlice ? ctx.formatIdr(activeSlice.val) : data.centerMid;
      const botTxt = activeSlice ? `${activeSlice.pct}% dari total` : data.centerBot;
      const midCol = activeSlice ? "var(--text)" : data.centerColor;

      const legend = data.slices.slice(0, 8).map(s => {
        const cls = selKey ? (selKey === s.key ? "legend-chip active" : "legend-chip dimmed") : "legend-chip";
        return `<button type="button" class="${cls}" data-slice-key="${ctx.escapeHtml(s.key)}">
          <span class="legend-dot" style="background:${s.color}"></span>
          <span>${ctx.escapeHtml(s.label)} ${s.pct}%</span>
        </button>`;
      }).join("");

      return `<div class="chart-pager-slide" data-page="${pIdx}">
        <div class="donut-svg-stage">
          <svg viewBox="0 0 200 200" width="194" height="194" class="donut-fade-once">
            <circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="var(--surface-3)" stroke-width="23" />
            <g transform="rotate(-90 ${cx} ${cy})">${circles}</g>
            <text class="dc-top" x="100" y="88" text-anchor="middle" font-size="9" fill="var(--text-muted)" font-weight="700">${ctx.escapeHtml(topTxt)}</text>
            <text class="dc-mid" x="100" y="106" text-anchor="middle" font-size="11.2" fill="${midCol}" font-weight="800">${ctx.escapeHtml(midTxt)}</text>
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

    // Strip one-shot fade class after animation completes so tab switch never replays it ([15])
    el.querySelectorAll(".donut-fade-once").forEach(svg => {
      svg.addEventListener("animationend", () => svg.classList.remove("donut-fade-once"), { once: true });
    });

    const track = el.querySelector(".chart-pager-track");
    const syncIndicators = (pIdx) => {
      uiState.donutPage = pIdx;
      el.querySelectorAll(".pager-pill").forEach((b, i) => b.classList.toggle("active", i === pIdx));
      el.querySelectorAll(".pager-dot").forEach((d, i) => d.classList.toggle("active", i === pIdx));
    };

    // Scroll to active page immediately without spin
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
        if (track.clientWidth > 0) {
          track.scrollTo({ left: pIdx * track.clientWidth, behavior: "smooth" });
        }
      });
    });

    // In-place highlight mutation (zero SVG DOM teardown!)
    variants.forEach((v, pIdx) => {
      const slide = el.querySelector(`.chart-pager-slide[data-page="${pIdx}"]`);
      if (!slide) return;
      const data = buildSliceData(v.id);
      if (!data.slices.length) return;

      const applyHighlight = (key) => {
        const stateKey = `${containerId}:${pIdx}`;
        const nextKey = (uiState.selectedDonutKey[stateKey] === key) ? null : key;
        uiState.selectedDonutKey[stateKey] = nextKey;
        const active = data.slices.find(s => s.key === nextKey) || null;

        slide.querySelectorAll("circle[data-slice-key]").forEach(c => {
          const k = c.getAttribute("data-slice-key");
          const isSel = nextKey === k;
          const isDim = nextKey && !isSel;
          c.setAttribute("stroke-width", isSel ? "30" : "23");
          c.setAttribute("opacity", isDim ? "0.28" : "1");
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
          topEl.textContent = active ? `${active.icon} ${active.label.slice(0, 14)}` : data.centerTop;
          midEl.textContent = active ? ctx.formatIdr(active.val) : data.centerMid;
          midEl.setAttribute("fill", active ? "var(--text)" : data.centerColor);
          botEl.textContent = active ? `${active.pct}% dari total` : data.centerBot;
        }
      };

      slide.querySelectorAll("[data-slice-key]").forEach(node => {
        node.addEventListener("click", () => applyHighlight(node.getAttribute("data-slice-key")));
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
      // Weekly, Monthly, Custom: daily resolution (preserving all days for Custom zoom!)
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

  /* ==================== [16] ZOOM & PAN GESTURE CONTROLLER (CUSTOM ONLY) ==================== */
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

    let pinchStartDist = 0;
    let pinchStartZoom = 1;
    let pinchAnchor = 0.5;
    let dragStartX = null;
    let dragStartPan = 0;
    let lastTapAt = 0;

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
          vp.zoom = 1; vp.pan = 0;
          syncPagerLock();
          onTransform();
          lastTapAt = 0;
          return;
        }
        lastTapAt = now;
        if (vp.zoom > 1.01) {
          dragStartX = e.touches[0].clientX;
          dragStartPan = vp.pan;
        }
      }
    }, { passive: true });

    stageEl.addEventListener("touchmove", (e) => {
      if (e.touches.length === 2 && pinchStartDist > 0) {
        e.preventDefault();
        const dx = e.touches[0].clientX - e.touches[1].clientX;
        const dy = e.touches[0].clientY - e.touches[1].clientY;
        const curDist = Math.hypot(dx, dy) || 1;
        const targetZoom = clampZoom(pinchStartZoom * (curDist / pinchStartDist));
        const factor = targetZoom / vp.zoom;
        zoomAround(vp, factor, pinchAnchor);
        syncPagerLock();
        onTransform();
      } else if (e.touches.length === 1 && dragStartX !== null && vp.zoom > 1.01) {
        e.preventDefault();
        const rect = stageEl.getBoundingClientRect();
        const dxPx = e.touches[0].clientX - dragStartX;
        const visFrac = 1 / vp.zoom;
        const deltaPan = rect.width > 0 ? -(dxPx / rect.width) * visFrac : 0;
        vp.pan = clampPan(dragStartPan + deltaPan, vp.zoom);
        onTransform();
      }
    }, { passive: false });

    stageEl.addEventListener("touchend", () => {
      pinchStartDist = 0;
      dragStartX = null;
      syncPagerLock();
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

  /* ==================== [5] & [16] BAR CHART ==================== */
  function drawBar(el, txs, range, ctx) {
    const allItems = buildAdaptiveBuckets(txs, range);
    if (!allItems.length) {
      return renderEmpty(el, "📊", "Belum Ada Aktivitas", "Pemasukan & pengeluaran periode ini akan tampil sebagai grafik batang.");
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

  /* ==================== [9], [5] & [16] 3-VARIANT SWIPEABLE LINE / AREA PAGER ==================== */
  function drawLinePager(el, txs, range, ctx) {
    const allItems = buildAdaptiveBuckets(txs, range);
    if (!allItems.length) {
      return renderEmpty(el, "📈", "Belum Ada Tren", "Catat transaksi untuk melihat grafik garis pengeluaran, pemasukan, dan gabungan.");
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
      const valSelector = variantId === "income" ? b => b.inc
        : variantId === "expense" ? b => b.exp
        : b => Math.max(b.inc, b.exp);
      const sampled = downsampleItems(rawVisible, valSelector, allowZoom ? 42 : 24);
      const pts = sampled.length === 1 ? [sampled[0], sampled[0]] : sampled;
      const W = 340, H = 196, padL = 22, padR = 22, padT = 24, padB = 26;
      const plotW = W - padL - padR, plotH = H - padT - padB;

      const seriesValues = variantId === "income" ? pts.map(p => p.inc)
        : variantId === "expense" ? pts.map(p => p.exp)
        : pts.flatMap(p => [p.inc, p.exp]);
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
          ${showArea ? `<defs><linearGradient id="${gradId}" x1="0" y1="0" x2="0" y2="1"><stop offset="0%" stop-color="${colorVar}" stop-opacity="0.28" /><stop offset="100%" stop-color="${colorVar}" stop-opacity="0.02" /></linearGradient></defs><path d="${areaD}" fill="url(#${gradId})" />` : ""}
          <path d="${lineD}" fill="none" stroke="${colorVar}" stroke-width="${isDashed ? 1.8 : 2.5}" ${isDashed ? 'stroke-dasharray="4 3"' : ""} stroke-linecap="round" stroke-linejoin="round" />
          ${dots}`;
      };

      let body = "";
      let legendHtml = "";
      if (variantId === "expense") {
        body = buildSeries(pts.map(p => p.exp), "var(--tx-expense)", `lg_exp_${containerId}`);
      } else if (variantId === "income") {
        body = buildSeries(pts.map(p => p.inc), "var(--tx-income)", `lg_inc_${containerId}`);
      } else {
        body = buildSeries(pts.map(p => p.inc), "var(--tx-income)", `lg_cinc_${containerId}`, false, true, true)
             + buildSeries(pts.map(p => p.exp), "var(--tx-expense)", `lg_cexp_${containerId}`, false, true, false);
        legendHtml = `<div class="chart-legend" style="margin-top:6px;">
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-income)"></span>Pemasukan</span>
          <span class="legend-chip"><span class="legend-dot" style="background:var(--tx-expense)"></span>Pengeluaran</span>
        </div>`;
      }

      return `
        <svg viewBox="0 0 ${W} ${H}" width="100%" style="max-height:210px;">
          ${grid}
          ${body}
          <text x="${padL}" y="${H - 7}" font-size="9" fill="var(--text-muted)">${ctx.escapeHtml(pts[0].label)}</text>
          <text x="${W - padR}" y="${H - 7}" text-anchor="end" font-size="9" fill="var(--text-muted)">${ctx.escapeHtml(pts[pts.length - 1].label)}</text>
        </svg>${legendHtml}`;
    };

    const drawAllSlides = () => {
      const win = computeWindow(allItems.length, vp);
      const visibleRaw = allItems.slice(win.start, win.end + 1);
      const tabsHtml = variants.map((v, i) =>
        `<button type="button" class="pager-pill ${uiState.linePage === i ? "active" : ""}" data-lgo="${i}">${v.label}</button>`
      ).join("");
      const dotsHtml = variants.map((_, i) =>
        `<span class="pager-dot ${uiState.linePage === i ? "active" : ""}" data-lgo="${i}"></span>`
      ).join("");
      const slidesHtml = variants.map((v, i) =>
        `<div class="chart-pager-slide" data-lpage="${i}"><div class="chart-stage" data-stage="line_${i}">${renderSingleLineSvg(v.id, visibleRaw)}</div></div>`
      ).join("");

      el.innerHTML = `
        <div class="chart-pager-wrap">
          <div class="pager-head-row">
            <div class="pager-pills">${tabsHtml}</div>
            ${renderZoomToolbarHtml(vp, allowZoom)}
          </div>
          <div class="chart-pager-track" data-pager="line">${slidesHtml}</div>
          <div class="pager-footer-row" style="justify-content:center;">
            <div class="pager-dots">${dotsHtml}</div>
          </div>
        </div>`;

      const track = el.querySelector(".chart-pager-track");
      const syncInd = (idx) => {
        uiState.linePage = idx;
        el.querySelectorAll(".pager-pill").forEach((b, i) => b.classList.toggle("active", i === idx));
        el.querySelectorAll(".pager-dot").forEach((d, i) => d.classList.toggle("active", i === idx));
      };
      requestAnimationFrame(() => {
        if (track && track.clientWidth > 0 && uiState.linePage > 0) {
          track.scrollTo({ left: uiState.linePage * track.clientWidth, behavior: "instant" });
        }
      });

      let tmr = null;
      track.addEventListener("scroll", () => {
        if (vp.zoom > 1.01) return; // Gesture arbitration: pager locked while zoomed ([9] + [16])
        clearTimeout(tmr);
        tmr = setTimeout(() => {
          if (track.clientWidth > 0) {
            const pIdx = Math.round(track.scrollLeft / track.clientWidth);
            if (pIdx >= 0 && pIdx < variants.length) syncInd(pIdx);
          }
        }, 60);
      }, { passive: true });

      el.querySelectorAll("[data-lgo]").forEach(btn => {
        btn.addEventListener("click", () => {
          const idx = Number(btn.getAttribute("data-lgo"));
          syncInd(idx);
          if (track.clientWidth > 0) track.scrollTo({ left: idx * track.clientWidth, behavior: "smooth" });
        });
      });

      el.querySelectorAll("[data-tip]").forEach(node => {
        node.addEventListener("click", () => ctx.toast(node.getAttribute("data-tip")));
      });

      if (allowZoom) {
        wireZoomToolbar(el, vpKey, drawAllSlides);
        el.querySelectorAll("[data-stage^='line_']").forEach(st => {
          attachZoomPan(st, vpKey, true, drawAllSlides, track);
        });
      }
    };
    drawAllSlides();
  }

  /* ==================== [5] & [16] CANDLESTICK CHART ==================== */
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
      return renderEmpty(el, "🕯️", "Belum Ada Pergerakan Saldo", "Grafik candlestick menampilkan rentang naik/turun saldo harian.");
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

  /* ==================== [4], [5] & [16] QUANTILE HEATMAP (EXPENSE | INCOME | NET) ==================== */
  function quantilePercentile(sorted, p) {
    if (!sorted.length) return 0;
    if (sorted.length === 1) return sorted[0];
    const pos = Math.max(0, Math.min(1, p)) * (sorted.length - 1);
    const lo = Math.floor(pos), hi = Math.ceil(pos);
    return lo === hi ? sorted[lo] : Math.round(sorted[lo] + (pos - lo) * (sorted[hi] - sorted[lo]));
  }

  function heatmapLevelStyle(level, tone, isDark) {
    if (level === 0 || tone === "neutral") {
      return { bg: "var(--surface-2)", fg: "var(--text-muted)" };
    }
    if (tone === "positive") {
      // Green intensity ramp (light & dark mode WCAG-safe)
      const ramp = isDark
        ? ["#123524", "#166534", "#15803D", "#22C55E"]
        : ["#DCFCE7", "#86EFAC", "#22C55E", "#15803D"];
      const fgs = isDark ? ["#BBF7D0", "#DCFCE7", "#FFFFFF", "#032814"] : ["#14532D", "#14532D", "#FFFFFF", "#FFFFFF"];
      return { bg: ramp[level - 1], fg: fgs[level - 1] };
    }
    // Red intensity ramp (expense / negative)
    const ramp = isDark
      ? ["#451A1F", "#7F1D1D", "#B91C1C", "#EF4444"]
      : ["#FEE2E2", "#FCA5A5", "#EF4444", "#B91C1C"];
    const fgs = isDark ? ["#FECACA", "#FEE2E2", "#FFFFFF", "#FFFFFF"] : ["#7F1D1D", "#7F1D1D", "#FFFFFF", "#FFFFFF"];
    return { bg: ramp[level - 1], fg: fgs[level - 1] };
  }

  function drawHeatmap(el, allTxs, range, ctx) {
    const mode = uiState.heatmapMode || "expense";
    const isDark = document.body.classList.contains("dark");
    const allowZoom = range.timeframe === "custom";
    const vpKey = `${el.id || "hm"}:hm`;
    const vp = getViewport(vpKey, allowZoom);

    // Build day list: for Custom period span the entire custom range; otherwise show the active month calendar
    const dayMap = {};
    allTxs.forEach(t => {
      if (t.type !== "expense" && t.type !== "income") return;
      if (!dayMap[t.date]) dayMap[t.date] = { exp: 0, inc: 0 };
      if (t.type === "expense") dayMap[t.date].exp += Number(t.amount || 0);
      else dayMap[t.date].inc += Number(t.amount || 0);
    });

    const parts = (range.endDate || "2026-12-01").split("-").map(Number);
    const y = parts[0], m = parts[1] - 1;
    const firstDow = new Date(y, m, 1).getDay();
    const daysInMonth = new Date(y, m + 1, 0).getDate();

    const buildDays = () => {
      if (allowZoom) {
        const out = [];
        const sParts = range.startDate.split("-").map(Number);
        const cur = new Date(sParts[0], sParts[1] - 1, sParts[2]);
        const end = new Date(y, m, parts[2]);
        let guard = 0;
        while (cur <= end && guard++ < 1200) {
          const iso = `${cur.getFullYear()}-${String(cur.getMonth() + 1).padStart(2, "0")}-${String(cur.getDate()).padStart(2, "0")}`;
          const rec = dayMap[iso] || { exp: 0, inc: 0 };
          out.push({ iso, dayNum: cur.getDate(), monIdx: cur.getMonth(), year: cur.getFullYear(), exp: rec.exp, inc: rec.inc });
          cur.setDate(cur.getDate() + 1);
        }
        return out;
      }
      const out = [];
      for (let d = 1; d <= daysInMonth; d++) {
        const iso = `${y}-${String(m + 1).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
        const rec = dayMap[iso] || { exp: 0, inc: 0 };
        out.push({ iso, dayNum: d, monIdx: m, year: y, exp: rec.exp, inc: rec.inc });
      }
      return out;
    };

    const allDays = buildDays();
    const draw = () => {
      const win = allowZoom && allDays.length > 31 ? computeWindow(allDays.length, vp) : { start: 0, end: allDays.length - 1 };
      const visibleDays = allDays.slice(win.start, win.end + 1);

      const getVal = (d) => mode === "income" ? d.inc : mode === "net" ? (d.inc - d.exp) : d.exp;
      const nonZeroMags = visibleDays.map(d => Math.abs(getVal(d))).filter(v => v > 0).sort((a, b) => a - b);
      const minMag = nonZeroMags[0] || 0;
      const maxMag = nonZeroMags[nonZeroMags.length - 1] || 0;
      const distinct = new Set(nonZeroMags).size;
      const q25 = quantilePercentile(nonZeroMags, 0.25);
      const q50 = quantilePercentile(nonZeroMags, 0.50);
      const q75 = quantilePercentile(nonZeroMags, 0.75);

      const levelOf = (mag) => {
        if (mag <= 0) return 0;
        if (minMag === maxMag) return 2;
        if (distinct >= 4) return mag <= q25 ? 1 : mag <= q50 ? 2 : mag <= q75 ? 3 : 4;
        const r = (Math.sqrt(mag) - Math.sqrt(minMag)) / Math.max(1e-6, Math.sqrt(maxMag) - Math.sqrt(minMag));
        return r < 0.25 ? 1 : r < 0.5 ? 2 : r < 0.75 ? 3 : 4;
      };

      const heads = ["Min", "Sen", "Sel", "Rab", "Kam", "Jum", "Sab"].map(d => `<div class="hm-head">${d}</div>`).join("");
      let leadingBlanks = "";
      if (!allowZoom) {
        for (let i = 0; i < firstDow; i++) leadingBlanks += `<div></div>`;
      } else if (visibleDays.length) {
        const fp = visibleDays[0].iso.split("-").map(Number);
        const dow = new Date(fp[0], fp[1] - 1, fp[2]).getDay();
        for (let i = 0; i < dow; i++) leadingBlanks += `<div></div>`;
      }

      const showCellSubVal = visibleDays.length <= 42;
      const cellsHtml = visibleDays.map(d => {
        const val = getVal(d);
        const mag = Math.abs(val);
        const lvl = levelOf(mag);
        const tone = mag === 0 ? "neutral" : mode === "income" ? "positive" : mode === "expense" ? "negative" : (val > 0 ? "positive" : "negative");
        const st = heatmapLevelStyle(lvl, tone, isDark);
        const compact = (showCellSubVal && mag > 0) ? ctx.formatCompact(mode === "net" ? val : mag) : "";
        const tip = `${ctx.formatWeekdayDate(d.iso)} • Keluar ${ctx.formatIdr(d.exp)} | Masuk ${ctx.formatIdr(d.inc)}`;
        return `<div class="hm-cell" style="background:${st.bg};color:${st.fg};" data-tip="${ctx.escapeHtml(tip)}">
          <span>${d.dayNum}</span>
          ${compact ? `<span class="hm-val">${ctx.escapeHtml(compact)}</span>` : ""}
        </div>`;
      }).join("");

      const legendTone = mode === "income" ? "positive" : "negative";
      const legendSwatches = [0, 1, 2, 3, 4].map(lv => {
        const st = heatmapLevelStyle(lv, lv === 0 ? "neutral" : legendTone, isDark);
        return `<span class="hm-swatch" style="background:${st.bg};"></span>`;
      }).join("");

      const modeBtns = [
        { k: "expense", l: "Pengeluaran" },
        { k: "income", l: "Pemasukan" },
        { k: "net", l: "Bersih" }
      ].map(b => `<button type="button" class="pager-pill ${mode === b.k ? "active" : ""}" data-hm-mode="${b.k}">${b.l}</button>`).join("");

      const titleStr = allowZoom && visibleDays.length
        ? `${visibleDays[0].iso} s/d ${visibleDays[visibleDays.length - 1].iso}`
        : `${MONTH_SHORT[m]} ${y}`;

      el.innerHTML = `
        <div class="pager-head-row" style="margin-bottom:8px;">
          <div class="pager-pills">${modeBtns}</div>
          ${renderZoomToolbarHtml(vp, allowZoom && allDays.length > 31)}
        </div>
        <div style="font-size:11px;font-weight:700;color:var(--text-muted);margin-bottom:6px;width:100%;text-align:left;">${ctx.escapeHtml(titleStr)}</div>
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
      if (allowZoom && allDays.length > 31) {
        wireZoomToolbar(el, vpKey, draw);
        attachZoomPan(el.querySelector('[data-stage="hm"]'), vpKey, true, draw);
      }
    };
    draw();
  }

  function invalidateCache() {
    uiState.lastSignature = {};
  }

  window.DompetKuCharts = {
    CHART_PALETTE,
    drawDonut: drawDonutPager,
    drawBar,
    drawLine: drawLinePager,
    drawCandle,
    drawHeatmap,
    invalidateCache
  };
})();
