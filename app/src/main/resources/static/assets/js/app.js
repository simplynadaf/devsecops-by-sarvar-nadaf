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
  const LOGOS = new Set(["argo-rollouts", "argocd", "aws-eks", "checkov", "cosign", "defectdojo", "dependency-check", "docker", "falco", "flyway", "git", "github", "gitleaks", "grafana", "hadolint", "helm", "jenkins", "junit", "k6", "kubernetes", "kubescape", "kyverno", "loki", "maven", "mockito", "nexus", "playwright", "prometheus", "prowler", "semgrep", "sonarqube", "telegram", "terraform", "trivy", "zap"]);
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
    probe();
    document.getElementById("recheck").addEventListener("click", probe);
    reveal();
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
