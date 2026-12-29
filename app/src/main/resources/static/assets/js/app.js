/* Release Radar: the app the DevSecOps pipeline ships.
   Reads the running release (/api/site), the change-me file (/release.json),
   the last pipeline receipt (/receipt.json) and the course stages, then shows
   what is live, where it runs and which gates it passed. */
(() => {
  "use strict";
  const main = document.getElementById("main");
  const esc = (v) => String(v ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  const BRAND = () => window.BRAND_ICONS || {};
  const getJson = (url) => fetch(url, { headers: { Accept: "application/json" } }).then((r) => { if (!r.ok) throw new Error(url + " " + r.status); return r.json(); });
  const LOGOS = new Set(["argo-rollouts", "argocd", "aws-eks", "checkov", "cosign", "defectdojo", "dependency-check", "docker", "falco", "flyway", "git", "github", "gitleaks", "grafana", "hadolint", "helm", "jenkins", "junit", "k6", "kubernetes", "kubescape", "kyverno", "loki", "maven", "mockito", "nexus", "playwright", "prometheus", "prowler", "quality-gate", "semgrep", "sonarqube", "telegram", "terraform", "trivy", "zap"]);
  const MONO = { jacoco: "JaC", "external-secrets": "ES", postgresql: "PG" };
  const ico = (id, label) => LOGOS.has(id)
    ? `<span class="ico" title="${esc(label || id)}"><img src="/assets/img/tools/${esc(id)}.webp" alt="${esc(label || id)}" loading="lazy" decoding="async"></span>`
    : `<span class="ico" title="${esc(label || id)}"><span class="l">${esc(MONO[id] || String(id).slice(0, 2).toUpperCase())}</span></span>`;
  const CHECK = `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 12.5 4.5 4.5L19 7.5"/></svg>`;
  const ARROW = `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14m-6-6 6 6-6 6"/></svg>`;
  const ENV = {
    dev: { label: "dev", line: "dev: every merge lands here first" },
    preprod: { label: "preprod", line: "preprod: the tests attack this copy" },
    prod: { label: "prod", line: "prod: real users, canary first" },
  };
  const isHex = (c) => /^#[0-9a-f]{6}$/i.test(String(c || ""));

  async function load() {
    const [site, release, receipt, stages, tools, course, health] = await Promise.all([
      getJson("/api/site"),
      getJson("/release.json").catch(() => ({})),
      getJson("/receipt.json").catch(() => null),
      getJson("/api/stages"),
      getJson("/api/tools"),
      getJson("/api/course").catch(() => null),
      getJson("/actuator/health").catch(() => ({ status: "DOWN" })),
    ]);
    render({ site, release, receipt, stages, tools, course, health });
  }

  function render({ site, release, receipt, stages, tools, course, health }) {
    const env = String(site.environment || "local").toLowerCase();
    const known = ENV[env];
    const version = site.version && site.version !== "dev" ? site.version : receipt ? receipt.version : "dev";
    const commit = site.commit && site.commit !== "unknown" ? site.commit : receipt ? receipt.commit : "local";
    const up = health.status === "UP";
    if (isHex(release.accent)) document.documentElement.style.setProperty("--accent", release.accent);

    const strip = document.getElementById("env-strip");
    strip.dataset.env = known ? env : "local";
    document.getElementById("env-strip-text").textContent = known ? `On ${ENV[env].line}` : `Running ${env === "local" ? "on a laptop" : env}: not deployed by the pipeline yet`;
    document.title = `v${version} on ${env} | Release Radar`;

    const toolName = Object.fromEntries(tools.map((t) => [t.id, t.name]));
    const gatesOn = new Set(receipt?.gates || []);
    const passed = stages.filter((s) => gatesOn.has(s.id)).length;

    main.innerHTML = `
      <section class="hero">
        <div class="wrap hero-grid">
          <div>
            <span class="kicker rv"><span class="live-dot${up ? "" : " down"}"></span>${up ? "Live and healthy" : "Health check failing"} · ${esc(env)}</span>
            <div class="version rv">v${esc(version)}<small>${esc(commit)}</small></div>
            <h1 class="headline rv">${esc(release.headline || "Shipped by the pipeline.")}</h1>
            <p class="message rv">${esc(release.message || "")}</p>
            <div class="facts rv">
              <span class="fact ${up ? "ok" : "bad"}">health <b>${esc(health.status)}</b></span>
              <span class="fact ok">gates passed <b>${passed} of ${stages.length}</b></span>
              ${receipt ? `<span class="fact">build <b>#${esc(receipt.build)}</b></span>` : ""}
            </div>
          </div>
          ${receipt ? receiptCard(receipt, toolName) : `<div class="card receipt in"><p class="muted">No pipeline receipt yet. Push a change and the pipeline writes one.</p></div>`}
        </div>
      </section>

      <section class="sec live-sec" id="live">
        <div class="wrap">
          <div class="sec-head rv">
            <span class="kicker"><span class="live-dot" id="live-dot"></span>Live pipeline</span>
            <h2 id="live-title">Watching Jenkins.</h2>
            <p id="live-sub">Push a commit and every stage lights up here while it runs, from the first checkout to prod.</p>
          </div>
          <div class="card live-card rv">
            <div class="live-top">
              <div class="live-run"><span class="run-badge" id="run-badge">idle</span><b id="run-name">No run yet</b><span class="muted mono" id="run-time"></span></div>
              <div class="live-meter" aria-hidden="true"><i id="run-meter"></i></div>
            </div>
            <ol class="stage-line" id="stage-line" aria-live="polite"></ol>
            <div class="lanes" id="lanes"></div>
          </div>
          <div class="live-bottom">
            <div class="card hist rv"><div class="hist-head"><h3>Build time, last builds</h3><span class="muted mono" id="hist-note"></span></div><div class="legend-row" aria-hidden="true"><span class="lg done"><i></i>passed</span><span class="lg fail"><i></i>failed</span><span class="lg run"><i></i>running</span><span class="lg med"><i></i>median of passed</span></div><div class="chart" id="chart"></div></div>
            <div class="card metrics rv" id="metrics"></div>
          </div>
        </div>
      </section>

      <section class="sec" id="gates">
        <div class="wrap">
          <div class="sec-head rv">
            <span class="kicker">Gates</span>
            <h2>${passed} of ${stages.length} gates guard this app today.</h2>
            <p>Each part of the course switches one more gate on. A switched-off gate is not skipped by mistake: it simply is not built yet.</p>
          </div>
          <div class="track">${stages.map((s, i) => {
            const on = gatesOn.has(s.id);
            return `<div class="gate rv ${on ? "on" : "off"}"><span class="n">${String(i + 1).padStart(2, "0")}</span><h3>${esc(s.name)}</h3><span class="state">${on ? "passing" : "coming"}</span><div class="tools">${(s.tools || []).slice(0, 3).map((t) => ico(t, toolName[t])).join("")}</div></div>`;
          }).join("")}</div>
          <div class="track-legend"><span><b>Passing</b>: ran on this release</span><span><b>Coming</b>: switched on later in the course</span></div>
        </div>
      </section>

      <section class="sec" id="change">
        <div class="wrap change">
          <div class="card rv">
            <span class="kicker">Change me</span>
            <h3>Push one line. Watch it arrive.</h3>
            <p>This page reads one small file. Change it on a branch and every gate above runs before your words show up here.</p>
            <ol class="steps">
              <li><span>Edit <code>release.json</code>: the headline, the message or the colour.</span></li>
              <li><span>Commit and push. Jenkins starts on its own.</span></li>
              <li><span>Every gate passes, the pipeline ships.</span></li>
              <li><span>Refresh this page: your change is live.</span></li>
            </ol>
          </div>
          <div class="codebox rv" aria-label="release.json as it is live right now">
            <div class="cb-bar"><i></i><i></i><i></i><span>app/src/main/resources/static/release.json</span></div>
            <pre>{
  <span class="k">"headline"</span>: <span class="s">"${esc(release.headline || "")}"</span>,
  <span class="k">"message"</span>: <span class="s">"${esc(release.message || "")}"</span>,
  <span class="k">"accent"</span>: <span class="s"><span class="swatch"></span>"${esc(release.accent || "")}"</span>
}</pre>
          </div>
        </div>
      </section>

      <section class="sec" id="promote">
        <div class="wrap">
          <div class="sec-head rv">
            <span class="kicker">Promotion</span>
            <h2>One image, three places.</h2>
            <p>The same build moves forward. Only the settings change, never the code.</p>
          </div>
          <div class="promo rv">
            ${envCard("dev", "Move fast", "Every merge to main lands here first.", env)}
            <span class="arrow">${ARROW}</span>
            ${envCard("preprod", "Prove it", "A copy of prod where the tests attack.", env)}
            <span class="arrow">${ARROW}</span>
            ${envCard("prod", "Ship safely", "A canary first, and a rollback ready.", env)}
          </div>
          <p class="promo-note rv">This copy runs as <code>SITE_ENVIRONMENT=${esc(env)}</code>. The pipeline sets it per environment; the jar stays the same.</p>
        </div>
      </section>

      <section class="sec" id="api">
        <div class="wrap">
          <div class="api-head sec-head rv">
            <div><span class="kicker">Live API</span><h2>Checked from your browser, just now.</h2></div>
            <button class="btn" type="button" id="recheck">${ARROW} Check again</button>
          </div>
          <div class="apis" id="apis"></div>
        </div>
      </section>

      <section class="sec">
        <div class="wrap">
          <div class="band rv">
            <div><h2>Want to build this pipeline yourself?</h2><p>A free course, 30 short parts, 38 open source tools. Every gate on this page is a lesson.</p></div>
            <a class="btn" href="https://devsecops.sarvarnadaf.com" target="_blank" rel="noopener">devsecops.sarvarnadaf.com ${ARROW}</a>
          </div>
        </div>
      </section>`;

    if (course?.instructor?.links) {
      document.getElementById("foot-socials").innerHTML = course.instructor.links.map((l) => {
        const p = BRAND()[l.label];
        const icon = p ? `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${p}"/></svg>` : `<svg class="stroke" viewBox="0 0 24 24" aria-hidden="true"><path d="M7 17 17 7M9 7h8v8"/></svg>`;
        return `<a href="${esc(l.url)}" target="_blank" rel="noopener" aria-label="${esc(l.label)}" title="${esc(l.label)}">${icon}</a>`;
      }).join("");
    }
    document.getElementById("foot-build").textContent = `v${version} · ${commit} · ${env}`;
    startLive(receipt, env);
    probe();
    document.getElementById("recheck").addEventListener("click", probe);
    reveal();
  }


  // ---------- live pipeline (reads /api/pipeline/live, falls back to the receipt) ----------
  const STAGE_TOOL = [[/checkout|scm/i, "git"], [/gitleaks|secret/i, "gitleaks"], [/version/i, "maven"], [/unit|junit/i, "junit"], [/coverage|jacoco/i, "jacoco"],
    [/quality gate/i, "quality-gate"], [/sonar|sast/i, "sonarqube"], [/semgrep/i, "semgrep"], [/dependency|owasp|\bsca\b/i, "dependency-check"], [/hadolint|dockerfile/i, "hadolint"],
    [/trivy|image scan/i, "trivy"], [/docker|image/i, "docker"], [/nexus|publish/i, "nexus"], [/cosign|sign/i, "cosign"], [/terraform|infra/i, "terraform"], [/checkov/i, "checkov"],
    [/zap|dast/i, "zap"], [/k6|load/i, "k6"], [/playwright|e2e/i, "playwright"], [/canary|rollout/i, "argo-rollouts"], [/helm|deploy/i, "helm"], [/kyverno|policy/i, "kyverno"], [/build|maven|package/i, "maven"]];
  const toolFor = (name) => (STAGE_TOOL.find(([re]) => re.test(name)) || [0, "jenkins"])[1];
  const LANES = [["dev", /\bdev\b/i], ["preprod", /pre-?prod|staging/i], ["prod", /\bprod(uction)?\b/i]];
  const ST = { SUCCESS: "done", FAILED: "fail", UNSTABLE: "fail", ABORTED: "fail", IN_PROGRESS: "run", PAUSED_PENDING_INPUT: "run", NOT_EXECUTED: "skipped" };
  const fmtDur = (ms) => { const t = Math.max(0, Math.round(ms / 1000)); return t < 60 ? `${t} s` : `${Math.floor(t / 60)} m ${String(t % 60).padStart(2, "0")} s`; };
  const ago = (ms) => { const m = Math.round((Date.now() - ms) / 60000); return m < 1 ? "just now" : m < 60 ? `${m} min ago` : m < 1440 ? `${Math.round(m / 60)} h ago` : `${Math.round(m / 1440)} d ago`; };
  let liveTimer = 0, tick = 0, selected = null, lastRuns = [], lastKey = "";

  function startLive(receipt, env) {
    const fallback = () => {
      if (!receipt) return;
      lastRuns = [{ id: String(receipt.build), name: `#${receipt.build} v${receipt.version}`, status: receipt.result, startTimeMillis: Date.parse(receipt.date) || 0, durationMillis: 0,
        stages: receipt.stages.map((x) => ({ name: x.name, status: "SUCCESS", durationMillis: 0, detail: x.detail })) }];
      drawLive(lastRuns, false, env);
    };
    const poll = async () => {
      clearTimeout(liveTimer);
      let next = 4000;
      try {
        const r = await getJson("/api/pipeline/live");
        if (!r.configured) { fallback(); setLiveNote("Not connected to Jenkins on this copy, so this is the last build receipt."); return; }
        if (!r.reachable) { setLiveNote("Jenkins did not answer. Trying again in a few seconds."); next = 8000; }
        else {
          lastRuns = r.runs;
          drawLive(r.runs, true, env);
          if (r.runs[0]?.status === "IN_PROGRESS") next = 2000;
        }
      } catch { fallback(); return; }
      if (!document.hidden) liveTimer = setTimeout(poll, next);
    };
    document.addEventListener("visibilitychange", () => { if (!document.hidden) poll(); else clearTimeout(liveTimer); });
    clearInterval(tick);
    tick = setInterval(() => { const run = currentRun(); if (run?.status === "IN_PROGRESS") updateClock(run); }, 1000);
    poll();
  }
  const setLiveNote = (t) => { const el = document.getElementById("live-sub"); if (el) el.textContent = t; };
  const currentRun = () => lastRuns.find((r) => r.id === selected) || lastRuns[0];

  function updateClock(run) {
    const el = document.getElementById("run-time");
    if (el && run.startTimeMillis) el.textContent = `running for ${fmtDur(Date.now() - run.startTimeMillis)}`;
    const st = document.querySelector('.stage.run .sdur');
    const live = run.stages.find((x) => x.status === "IN_PROGRESS");
    if (st && live?.startTimeMillis) st.textContent = fmtDur(Date.now() - live.startTimeMillis);
  }

  function drawLive(runs, connected, env) {
    if (!runs.length) { setLiveNote("No builds yet. Push a commit and watch this space."); return; }
    if (selected && !runs.some((r) => r.id === selected)) selected = null;
    const raw = currentRun();
    const running = raw.status === "IN_PROGRESS";
    // a running build only lists stages that started: borrow the plan from the last finished build
    const plan = running ? runs.find((r) => r.status !== "IN_PROGRESS" && r.stages.length) : null;
    const base = plan ? [...raw.stages, ...plan.stages.filter((x) => !raw.stages.some((y) => y.name === x.name)).map((x) => ({ name: x.name, status: "WAITING" }))] : raw.stages;
    // the last box is the destination: the website itself, live once every stage passed
    const liveStage = { name: LIVE_NAME, live: true, status: raw.status === "SUCCESS" ? "SUCCESS" : raw.status === "IN_PROGRESS" ? "WAITING" : "NOT_EXECUTED", detail: raw.status === "SUCCESS" ? `${raw.name.split(" ").pop()} is live` : "" };
    const run = { ...raw, stages: [...base, liveStage] };
    const done = base.filter((x) => x.status === "SUCCESS").length;
    const failed = run.stages.find((x) => ST[x.status] === "fail");
    const pct = base.length ? Math.round(((done + (running ? 0.5 : 0)) / base.length) * 100) : 0;
    const state = running ? "run" : ST[run.status] === "fail" ? "fail" : "done";

    document.getElementById("live-dot").className = `live-dot ${state === "fail" ? "down" : state === "run" ? "busy" : ""}`;
    const replay = raw !== runs[0];
    document.getElementById("live-title").textContent = replay ? `Replaying build ${raw.name.split(" ")[0]}: ${state === "fail" ? `stopped at ${failed ? failed.name : "a gate"}` : "passed every stage"}.` : running ? `Build ${run.name.split(" ")[0]} is running right now.`
      : state === "fail" ? `Build ${run.name.split(" ")[0]} stopped at ${failed ? failed.name : "a gate"}.` : connected ? "All quiet. The last build passed." : "The last build passed every stage.";
    if (connected) setLiveNote(running ? "Stages light up as Jenkins finishes them. This page asks again every 2 seconds." : "Push a commit and every stage lights up here while it runs, from the first checkout to prod.");
    const badge = document.getElementById("run-badge");
    badge.className = `run-badge ${state}`; badge.textContent = running ? "running" : state === "fail" ? "failed" : "passed";
    document.getElementById("run-name").textContent = run.name;
    document.getElementById("run-time").textContent = running ? "" : run.durationMillis ? `${fmtDur(run.durationMillis)} · ${ago(run.startTimeMillis + run.durationMillis)}` : "";
    const meter = document.getElementById("run-meter");
    meter.style.transform = `scaleX(${(state === "done" ? 100 : pct) / 100})`; meter.className = state;

    // build the stage row once per run; after that only update each box in place (no re-render)
    const struct = raw.id + "|" + run.stages.map((x) => x.name).join("|");
    const line = document.getElementById("stage-line");
    const stateOf = (x) => ST[x.status] || "wait";
    if (struct !== lastKey) {
      line.innerHTML = `<svg class="links" aria-hidden="true"></svg>` + run.stages.map((x, i) => {
        const s = stateOf(x);
        return `<li class="stage ${s}${x.live ? " live" : ""}" data-name="${esc(x.name)}" data-state="${s}" data-i="${i}">
          <span class="node">${x.live ? GLOBE : ico(toolFor(x.name))}<span class="mark">${markFor(s)}</span></span>
          <span class="sname">${esc(x.name)}</span>
          <span class="sdur">${sdurFor(x, s)}</span>
        </li>`;
      }).join("");
      line.querySelectorAll(".stage").forEach((li) => li.style.setProperty("--i", li.dataset.i));
      snake(line);
      lastKey = struct;
      watchSnake();
    } else {
      const lis = [...line.querySelectorAll(".stage")];
      run.stages.forEach((x, i) => {
        const li = lis[i], s = stateOf(x), was = li.dataset.state;
        if (s !== "run") li.querySelector(".sdur").textContent = sdurFor(x, s);
        if (s === was || li.dataset.pending === s) return;
        const apply = () => {
          delete li.dataset.pending;
          li.className = `stage ${s} settled${x.live ? " live" : ""}`; li.dataset.state = s;
          li.querySelector(".mark").innerHTML = markFor(s);
          li.querySelector(".sdur").textContent = sdurFor(x, s);
        };
        // the website box lights up when the light from the last stage arrives
        if (x.live && s === "done") { li.dataset.pending = s; setTimeout(apply, 1500); } else apply();
        if (s === "done" && was !== "done" && !x.live) passLight(line, i);
      });
    }
    if (running) updateClock(run);

    // environment lanes: a lane lights up when a stage that names it passed in this run
    const lanes = document.getElementById("lanes");
    lanes.innerHTML = LANES.map(([id, re]) => {
      const st = run.stages.filter((x) => re.test(x.name));
      const s = !st.length ? "none" : st.some((x) => ST[x.status] === "fail") ? "fail" : st.every((x) => x.status === "SUCCESS") ? "done" : st.some((x) => x.status === "IN_PROGRESS") ? "run" : running ? "wait" : "skipped";
      const txt = { none: "no deploy stage yet", fail: "blocked", done: "deployed", run: "deploying", wait: "waiting", skipped: "not reached" }[s];
      return `<div class="lane ${id} ${s}${id === env ? " here" : ""}"><span class="lamp"></span><b>${id}</b><span>${txt}</span>${id === env ? `<em>this copy</em>` : ""}</div>`;
    }).join(`<span class="lane-arrow">${ARROW}</span>`);

    // history chart (oldest left): one axis, build time in seconds, status as colour + icon
    const hist = [...runs].reverse();
    const secs = (r) => Math.max(0, Math.round((r.durationMillis || (r.status === "IN_PROGRESS" && r.startTimeMillis ? Date.now() - r.startTimeMillis : 0)) / 1000));
    const okSecs = runs.filter((r) => r.status === "SUCCESS").map(secs).filter(Boolean).sort((x, y) => x - y);
    const medS = okSecs.length ? okSecs[Math.floor(okSecs.length / 2)] : 0;
    const maxS = Math.max(1, medS, ...hist.map(secs));
    const step = [5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 300, 600, 900, 1800].find((x) => x * 2 >= maxS) || Math.ceil(maxS / 2);
    const top = step * 2;
    const pctOf = (v) => Math.min(100, (v / top) * 100);
    const ICON = { done: CHECK, fail: `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 7l10 10M17 7 7 17"/></svg>`, run: `<svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="4"/></svg>` };
    const word = { done: "passed", fail: "failed", run: "running" };
    const cols = hist.map((r) => ({ r, s: r.status === "IN_PROGRESS" ? "run" : ST[r.status] === "fail" ? "fail" : "done", v: secs(r) }));
    const chart = document.getElementById("chart");
    const chartKey = cols.map(({ r, s, v }) => `${r.id}:${s}:${s === "run" ? Math.floor(v / 3) : v}`).join() + "|" + run.id;
    if (chart.dataset.key === chartKey) return drawMetrics(runs, connected, run);
    if (chart.dataset.key) chart.classList.add("still");
    chart.dataset.key = chartKey;
    chart.innerHTML = `
      <div class="c-y" aria-hidden="true">${[2, 1, 0].map((k) => `<span data-y="${pctOf(step * k)}">${fmtDur(step * k * 1000)}</span>`).join("")}</div>
      <div class="c-main">
        <div class="c-plot">
          ${[0, 1, 2].map((k) => `<i class="c-grid" data-y="${pctOf(step * k)}"></i>`).join("")}
          ${medS ? `<i class="c-med" data-y="${pctOf(medS)}"><b>median ${fmtDur(medS * 1000)}</b></i>` : ""}
          <div class="c-cols">${cols.map(({ r, s, v }) => `<button type="button" class="c-col ${s}${r.id === run.id ? " sel" : ""}" data-id="${esc(r.id)}" data-y="${Math.max(3, pctOf(v))}" aria-label="${esc(r.name)}, ${word[s]}, ${fmtDur(v * 1000)}" data-tip="${esc(r.name)} · ${word[s]} · ${fmtDur(v * 1000)}"><i class="c-bar">${r.id === run.id ? `<em>${fmtDur(v * 1000)}</em>` : ""}</i></button>`).join("")}</div>
        </div>
        <div class="c-x" aria-hidden="true">${cols.map(({ r, s }) => `<span class="${s}${r.id === run.id ? " sel" : ""}"><b class="st">${ICON[s]}</b>${esc(r.name.split(" ")[0])}</span>`).join("")}</div>
      </div>
      <div class="c-tip" id="c-tip" role="status" hidden></div>
      <table class="sr-only"><caption>Build time per build</caption><thead><tr><th>Build</th><th>Result</th><th>Time</th></tr></thead><tbody>${cols.map(({ r, s, v }) => `<tr><td>${esc(r.name)}</td><td>${word[s]}</td><td>${fmtDur(v * 1000)}</td></tr>`).join("")}</tbody></table>`;
    chart.querySelectorAll("[data-y]").forEach((el) => el.style.setProperty("--y", `${el.dataset.y}%`));
    // keep the median label clear of the selected bar's value label
    const medB = chart.querySelector(".c-med b"), valEm = chart.querySelector(".c-bar em");
    if (medB && valEm) {
      const hit = () => { const a = medB.getBoundingClientRect(), b = valEm.getBoundingClientRect(); return a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom; };
      const place = () => { medB.classList.remove("left", "below"); if (hit()) medB.classList.add("left"); if (hit()) medB.classList.add("below"); };
      place();
      valEm.parentElement.addEventListener("animationend", place, { once: true });
    }
    const tip = document.getElementById("c-tip");
    chart.querySelectorAll(".c-col").forEach((b) => {
      const show = () => {
        tip.textContent = b.dataset.tip; tip.hidden = false;
        const cr = chart.getBoundingClientRect(), br = b.querySelector(".c-bar").getBoundingClientRect();
        const x = Math.min(Math.max(br.left + br.width / 2 - cr.left, tip.offsetWidth / 2), cr.width - tip.offsetWidth / 2);
        tip.style.left = `${x}px`; tip.style.top = `${br.top - cr.top - 10}px`;
      };
      b.addEventListener("pointerenter", show); b.addEventListener("focus", show);
      b.addEventListener("pointerleave", () => { tip.hidden = true; }); b.addEventListener("blur", () => { tip.hidden = true; });
      b.addEventListener("click", () => { selected = b.dataset.id === runs[0].id ? null : b.dataset.id; lastKey = ""; drawLive(lastRuns, connected, env); });
    });
    document.getElementById("hist-note").textContent = connected ? "tap a bar to replay it" : "receipt only";

    drawMetrics(runs, connected, run);
  }

  function drawMetrics(runs, connected, run) {
    const finished = runs.filter((r) => r.status !== "IN_PROGRESS");
    const ok = finished.filter((r) => r.status === "SUCCESS");
    const durs = ok.map((r) => r.durationMillis).filter(Boolean).sort((a, b) => a - b);
    const median = durs.length ? durs[Math.floor(durs.length / 2)] : 0;
    const lastOk = ok[0];
    let streak = 0; for (const r of finished) { if (r.status === "SUCCESS") streak++; else break; }
    document.getElementById("metrics").innerHTML = connected ? `
      <div class="m"><b>${finished.length ? Math.round((ok.length / finished.length) * 100) : 0}%</b><span>pass rate</span><small>${ok.length} of ${finished.length} builds</small></div>
      <div class="m"><b>${median ? fmtDur(median) : "n/a"}</b><span>median build</span><small>passing builds only</small></div>
      <div class="m"><b>${streak}</b><span>green in a row</span><small>since the last failure</small></div>
      <div class="m"><b>${lastOk ? ago(lastOk.startTimeMillis + lastOk.durationMillis) : "n/a"}</b><span>last green build</span><small>${lastOk ? esc(lastOk.name) : "none yet"}</small></div>`
      : `<div class="m"><b>${run.stages.length - 1}</b><span>stages passed</span><small>in the last receipt</small></div><div class="m wide"><span>Connect Jenkins to see live stages, pass rate and build times. Set JENKINS_URL, JENKINS_USER and JENKINS_TOKEN on the server, with a read only user.</span></div>`;
  }



  const LIVE_NAME = "Website live";
  const GLOBE = `<span class="globe" aria-hidden="true"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c2.6 2.7 3.9 5.7 3.9 9s-1.3 6.3-3.9 9c-2.6-2.7-3.9-5.7-3.9-9s1.3-6.3 3.9-9z"/></svg><i></i></span>`;
  const markFor = (s) => s === "done" ? CHECK : s === "fail" ? `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M7 7l10 10M17 7 7 17"/></svg>` : "";
  const sdurFor = (x, s) => s === "run" ? (x.startTimeMillis ? fmtDur(Date.now() - x.startTimeMillis) : "running") : s === "wait" ? "waiting" : s === "skipped" ? "skipped" : x.detail ? x.detail : x.durationMillis ? fmtDur(x.durationMillis) : "done";
  // one light runs along the line from a finished box to the next one, filling it green behind it
  function passLight(line, i) {
    const seg = line.querySelectorAll(".links .seg")[i];
    if (!seg) return;
    const reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (reduce || !seg.animate) { seg.classList.add("done"); return; }
    const len = seg.getTotalLength();
    const fill = seg.cloneNode(); fill.setAttribute("class", "seg done fill");
    const spark = seg.cloneNode(); spark.setAttribute("class", "spark");
    fill.setAttribute("stroke-dasharray", `${len} ${len}`);
    spark.setAttribute("stroke-dasharray", `22 ${len + 22}`);
    seg.after(fill, spark);
    const opts = { duration: Math.min(1400, 500 + len * 2.2), easing: "cubic-bezier(.45,.05,.35,1)", fill: "forwards" };
    fill.animate([{ strokeDashoffset: len }, { strokeDashoffset: 0 }], opts);
    const anim = spark.animate([{ strokeDashoffset: 22, opacity: 1 }, { strokeDashoffset: -len, opacity: 1 }, { strokeDashoffset: -len - 4, opacity: 0 }], opts);
    anim.onfinish = () => { seg.classList.add("done"); fill.remove(); spark.remove(); };
  }

  // lay stages out as a snake: row 1 left to right, turn down, row 2 right to left, and so on.
  // Connectors are one SVG drawn from measured node edges, so a line never runs inside a node.
  const SVGNS = "http://www.w3.org/2000/svg";
  function snake(line) {
    const items = [...line.querySelectorAll(".stage")];
    const svg = line.querySelector(".links");
    if (!items.length || !svg) return;
    const cs = getComputedStyle(line);
    const lane = parseFloat(cs.paddingLeft);
    const inner = line.clientWidth - lane * 2;
    const minW = matchMedia("(max-width: 640px)").matches ? 92 : 112;
    let k = Math.max(1, Math.min(items.length, Math.floor(inner / minW)));
    if (items.length > k) { const rows = Math.ceil(items.length / k); k = Math.ceil(items.length / rows); }
    line.style.setProperty("--cols", String(k));
    items.forEach((li, i) => {
      const r = Math.floor(i / k), j = i % k;
      li.style.gridRow = String(r + 1);
      li.style.gridColumn = String(r % 2 === 0 ? j + 1 : k - j);
    });
    const W = line.clientWidth, H = line.clientHeight;
    svg.setAttribute("viewBox", `0 0 ${W} ${H}`); svg.setAttribute("width", W); svg.setAttribute("height", H);
    const pts = items.map((li) => { const n = li.querySelector(".node"); const rad = n.offsetWidth / 2; return { x: li.offsetLeft + n.offsetLeft + rad, y: li.offsetTop + n.offsetTop + rad, r: rad, s: li.dataset.state }; });
    const gap = 7, R = Math.min(18, lane - 6);
    svg.replaceChildren();
    for (let i = 0; i < pts.length - 1; i++) {
      const a = pts[i], b = pts[i + 1];
      let d;
      if (Math.abs(a.y - b.y) < 2) {
        const dir = b.x > a.x ? 1 : -1;
        d = `M ${a.x + dir * (a.r + gap)} ${a.y} H ${b.x - dir * (b.r + gap)}`;
      } else {
        const right = Math.floor(i / k) % 2 === 0, dir = right ? 1 : -1;
        const xv = right ? W - lane / 2 : lane / 2;
        d = `M ${a.x + dir * (a.r + gap)} ${a.y} H ${xv - dir * R} Q ${xv} ${a.y} ${xv} ${a.y + R} V ${b.y - R} Q ${xv} ${b.y} ${xv - dir * R} ${b.y} H ${b.x + dir * (b.r + gap)}`;
      }
      const path = document.createElementNS(SVGNS, "path");
      path.setAttribute("d", d);
      path.setAttribute("class", `seg ${a.s === "done" ? "done" : "wait"}`);
      svg.appendChild(path);
    }
  }
  let snakeRO;
  function watchSnake() {
    const line = document.getElementById("stage-line");
    if (!line || snakeRO || !("ResizeObserver" in window)) return;
    let w = line.clientWidth;
    snakeRO = new ResizeObserver(() => { if (line.clientWidth !== w) { w = line.clientWidth; snake(line); } });
    snakeRO.observe(line);
  }

  function receiptCard(r, toolName) {
    return `<div class="card receipt" id="receipt">
      <div class="rc-head">
        <div class="who">${ico("jenkins", "Jenkins")}<div><h2>Build #${esc(r.build)} · v${esc(r.version)}</h2><div class="sub">${esc(r.source)}</div></div></div>
        <span class="stamp">${r.result === "SUCCESS" ? "PASSED" : esc(r.result)}</span>
      </div>
      <dl class="rc-meta"><div><dt>Commit</dt><dd>${esc(r.commit)}</dd></div><div><dt>Date</dt><dd>${esc(r.date)}</dd></div><div><dt>Stages</dt><dd>${r.stages.length} of ${r.stages.length}</dd></div></dl>
      <ul class="rc-list">${r.stages.map((s) => `<li>${ico(s.tool, toolName[s.tool])}<span class="nm">${CHECK}${esc(s.name)}</span><span class="dt">${esc(s.detail)}</span></li>`).join("")}</ul>
    </div>`;
  }

  const envCard = (id, title, line, current) => `<div class="env ${id}${id === current ? " current" : ""}">${id === current ? `<span class="here">YOU ARE HERE</span>` : ""}<span class="tag"><i></i>${id}</span><h3>${title}</h3><p>${line}</p></div>`;

  const ENDPOINTS = [
    ["/actuator/health", "Liveness and readiness for the load balancer"],
    ["/api/site", "Which environment, version and commit is running"],
    ["/api/stages", "The 14 pipeline stages"],
    ["/api/tools", "Every tool in the course"],
    ["/api/modules", "The 30 parts, grouped in modules"],
    ["/api/search?q=trivy", "Search across tools, parts and terms"],
  ];
  async function probe() {
    const box = document.getElementById("apis");
    if (!box) return;
    box.innerHTML = ENDPOINTS.map(([path, what]) => `<div class="api"><div class="ep"><span class="verb">GET</span>${esc(path)}</div><div class="res" data-res="${esc(path)}">checking</div><p>${esc(what)}</p></div>`).join("");
    await Promise.all(ENDPOINTS.map(async ([path]) => {
      const out = box.querySelector(`[data-res="${CSS.escape(path)}"]`);
      const t0 = performance.now();
      try {
        const r = await fetch(path, { cache: "no-store" });
        const ms = Math.round(performance.now() - t0);
        const size = (await r.text()).length;
        out.innerHTML = `<span class="code ${r.ok ? "ok" : "bad"}">${r.status}</span>${ms} ms · ${size.toLocaleString()} bytes`;
      } catch {
        out.innerHTML = `<span class="code bad">ERR</span>no response`;
      }
    }));
  }

  function reveal() {
    const els = document.querySelectorAll(".rv, .receipt");
    if (!("IntersectionObserver" in window) || matchMedia("(prefers-reduced-motion: reduce)").matches) { els.forEach((e) => e.classList.add("in")); return; }
    const io = new IntersectionObserver((entries) => entries.forEach((e) => { if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); } }), { rootMargin: "0px 0px -8% 0px" });
    els.forEach((e) => io.observe(e));
  }

  load().catch((err) => {
    main.innerHTML = `<section class="hero"><div class="wrap"><span class="kicker"><span class="live-dot down"></span>Something is off</span><h1 class="headline">This release could not read its own data.</h1><p class="message">${esc(err.message)}</p></div></section>`;
  });
})();
