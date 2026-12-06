const state = {
    flags: {
        new_student_search: false,
        new_student_dashboard: false,
        student_export: false
    },
    userId: "",
    version: null,
    students: [],
    activeFilter: "Tous les étudiants",
    logs: []
};

const els = {
    versionBadge: document.getElementById("versionBadge"),
    versionText: document.getElementById("versionText"),
    lastUpdatedLabel: document.getElementById("lastUpdatedLabel"),
    refreshAllBtn: document.getElementById("refreshAllBtn"),
    userContextSelect: document.getElementById("userContextSelect"),
    customUserInput: document.getElementById("customUserInput"),

    flagCardSearch: document.getElementById("flagCardSearch"),
    flagBadgeSearch: document.getElementById("flagBadgeSearch"),
    flagCardDashboard: document.getElementById("flagCardDashboard"),
    flagBadgeDashboard: document.getElementById("flagBadgeDashboard"),
    flagCardExport: document.getElementById("flagCardExport"),
    flagBadgeExport: document.getElementById("flagBadgeExport"),

    dashboardContent: document.getElementById("dashboardContent"),
    dashboardDisabled: document.getElementById("dashboardDisabled"),
    testDashboardEndpointBtn: document.getElementById("testDashboardEndpointBtn"),
    kpiTotalStudents: document.getElementById("kpiTotalStudents"),
    kpiTotalCities: document.getElementById("kpiTotalCities"),
    kpiTopCity: document.getElementById("kpiTopCity"),
    kpiEmailDomainsCount: document.getElementById("kpiEmailDomainsCount"),
    cityChart: document.getElementById("cityChart"),
    domainChart: document.getElementById("domainChart"),

    exportCsvBtn: document.getElementById("exportCsvBtn"),
    exportJsonBtn: document.getElementById("exportJsonBtn"),
    previewExportBtn: document.getElementById("previewExportBtn"),
    testExportEndpointBtn: document.getElementById("testExportEndpointBtn"),

    classicSearchForm: document.getElementById("classicSearchForm"),
    classicNameInput: document.getElementById("classicNameInput"),
    resetSearchBtn: document.getElementById("resetSearchBtn"),

    advancedSearchForm: document.getElementById("advancedSearchForm"),
    advNameInput: document.getElementById("advNameInput"),
    advCityInput: document.getElementById("advCityInput"),
    advSearchSubmitBtn: document.getElementById("advSearchSubmitBtn"),
    advancedSearchTag: document.getElementById("advancedSearchTag"),
    advancedDisabledHint: document.getElementById("advancedDisabledHint"),
    testAdvancedEndpointBtn: document.getElementById("testAdvancedEndpointBtn"),

    studentsCountLabel: document.getElementById("studentsCountLabel"),
    activeFilterLabel: document.getElementById("activeFilterLabel"),
    studentsTableBody: document.getElementById("studentsTableBody"),

    apiLogList: document.getElementById("apiLogList"),
    clearLogsBtn: document.getElementById("clearLogsBtn"),

    modalBackdrop: document.getElementById("modalBackdrop"),
    modalTitle: document.getElementById("modalTitle"),
    modalBody: document.getElementById("modalBody"),
    closeModalBtn: document.getElementById("closeModalBtn"),
    toastContainer: document.getElementById("toastContainer")
};

function buildHeaders(extraHeaders = {}) {
    const headers = { ...extraHeaders };
    if (state.userId) {
        headers["X-User-Id"] = state.userId;
    }
    return headers;
}

async function apiRequest(url, options = {}) {
    const start = performance.now();
    const response = await fetch(url, {
        ...options,
        headers: buildHeaders(options.headers || {})
    });
    const durationMs = Math.round(performance.now() - start);
    const contentType = response.headers.get("content-type") || "";

    let payload;
    if (contentType.includes("application/json")) {
        payload = await response.json();
    } else {
        payload = await response.text();
    }

    const userTag = state.userId ? `user=${state.userId} · ` : "";
    const note = !response.ok && payload && typeof payload === "object" && payload.message
        ? `${userTag}${payload.message}`
        : `${userTag}${durationMs} ms`;

    addApiLog("GET", url, response.status, note);
    return { ok: response.ok, status: response.status, payload, contentType };
}

function addApiLog(method, url, status, note) {
    const timestamp = new Date().toLocaleTimeString("fr-FR");
    state.logs.unshift({ method, url, status, note, timestamp });
    if (state.logs.length > 20) {
        state.logs.pop();
    }
    renderLogs();
}

function renderLogs() {
    if (state.logs.length === 0) {
        els.apiLogList.innerHTML = `<div class="api-log-empty">Aucun appel enregistré pour le moment.</div>`;
        return;
    }

    els.apiLogList.innerHTML = state.logs.map(log => {
        const statusClass = log.status >= 200 && log.status < 300 ? "status-ok" : "status-err";
        return `
            <div class="api-log-item">
                <div class="api-log-left">
                    <span class="status-code ${statusClass}">${log.status}</span>
                    <span class="log-url">${escapeHtml(log.method)} ${escapeHtml(log.url)}</span>
                </div>
                <span class="log-note">${escapeHtml(log.note)} · ${escapeHtml(log.timestamp)}</span>
            </div>
        `;
    }).join("");
}

function showToast(message, type = "success") {
    const toast = document.createElement("div");
    toast.className = `toast toast-${type}`;
    toast.textContent = message;
    els.toastContainer.appendChild(toast);
    setTimeout(() => toast.remove(), 3500);
}

async function loadVersionAndFlags(silent = false) {
    try {
        const [versionRes, featuresRes] = await Promise.all([
            fetch("/api/version").then(r => r.json()),
            fetch("/api/features", { headers: buildHeaders() }).then(r => r.json())
        ]);

        state.version = versionRes;
        state.flags = featuresRes.flags || state.flags;

        renderVersionBadge(versionRes);
        renderFlagCards();
        applyFeatureStates();

        els.lastUpdatedLabel.textContent = `Dernière synchro : ${new Date().toLocaleTimeString("fr-FR")}`;

        if (state.flags.new_student_dashboard) {
            await loadDashboard(true);
        } else {
            renderDashboardLocked();
        }
    } catch (error) {
        if (!silent) {
            showToast("Impossible de contacter l'API Spring Boot.", "error");
        }
    }
}

function renderVersionBadge(versionData) {
    const isV2 = (versionData.version || "").toLowerCase() === "v2";
    els.versionBadge.className = `version-pill ${isV2 ? "version-canary" : "version-stable"}`;
    els.versionText.textContent = `${versionData.version} · ${versionData.message}`;
}

function renderFlagCards() {
    updateFlagCard(els.flagCardSearch, els.flagBadgeSearch, Boolean(state.flags.new_student_search));
    updateFlagCard(els.flagCardDashboard, els.flagBadgeDashboard, Boolean(state.flags.new_student_dashboard));
    updateFlagCard(els.flagCardExport, els.flagBadgeExport, Boolean(state.flags.student_export));
}

function updateFlagCard(cardEl, badgeEl, enabled) {
    cardEl.classList.toggle("flag-on", enabled);
    cardEl.classList.toggle("flag-off", !enabled);
    badgeEl.className = `flag-status-badge ${enabled ? "badge-on" : "badge-off"}`;
    badgeEl.textContent = enabled ? "Actif" : "Désactivé";
}

function applyFeatureStates() {
    const searchOn = Boolean(state.flags.new_student_search);
    els.advNameInput.disabled = !searchOn;
    els.advCityInput.disabled = !searchOn;
    els.advSearchSubmitBtn.disabled = !searchOn;
    els.advancedDisabledHint.classList.toggle("hidden", searchOn);
    els.advancedSearchTag.className = `tag ${searchOn ? "tag-on" : "tag-off"}`;
    els.advancedSearchTag.textContent = searchOn ? "new_student_search · ON" : "new_student_search · OFF";

    const exportOn = Boolean(state.flags.student_export);
    els.exportCsvBtn.disabled = !exportOn;
    els.exportJsonBtn.disabled = !exportOn;
    els.previewExportBtn.disabled = !exportOn;
}

async function loadDashboard(silent = false) {
    const res = await apiRequest("/api/students/dashboard");
    if (!res.ok) {
        renderDashboardLocked();
        if (!silent) {
            showToast(res.payload?.message || "Tableau de bord désactivé (404)", "error");
        }
        return;
    }

    const data = res.payload;
    els.dashboardDisabled.classList.add("hidden");
    els.dashboardContent.classList.remove("hidden");

    els.kpiTotalStudents.textContent = data.totalStudents;
    els.kpiTotalCities.textContent = data.totalCities;
    els.kpiTopCity.textContent = data.topCity;
    els.kpiEmailDomainsCount.textContent = Object.keys(data.emailDomains || {}).length;

    renderBarChart(els.cityChart, data.studentsByCity || {}, data.totalStudents || 1);
    renderDomainList(els.domainChart, data.emailDomains || {});
}

function renderDashboardLocked() {
    els.dashboardContent.classList.add("hidden");
    els.dashboardDisabled.classList.remove("hidden");
}

function renderBarChart(container, dataMap, maxFallback) {
    const entries = Object.entries(dataMap);
    if (entries.length === 0) {
        container.innerHTML = `<span class="muted-text">Aucune donnée</span>`;
        return;
    }
    const maxVal = Math.max(...entries.map(([, count]) => count), 1);
    container.innerHTML = entries.map(([label, count]) => {
        const width = Math.round((count / Math.max(maxVal, 1)) * 100);
        return `
            <div class="bar-row">
                <span class="bar-label" title="${escapeHtml(label)}">${escapeHtml(label)}</span>
                <div class="bar-track">
                    <div class="bar-fill" style="width: ${width}%"></div>
                </div>
                <span class="bar-count">${count}</span>
            </div>
        `;
    }).join("");
}

function renderDomainList(container, domainMap) {
    const entries = Object.entries(domainMap);
    if (entries.length === 0) {
        container.innerHTML = `<span class="muted-text">Aucun domaine</span>`;
        return;
    }
    container.innerHTML = entries.map(([domain, count]) => `
        <div class="domain-item">
            <span>@${escapeHtml(domain)}</span>
            <span class="domain-count">${count}</span>
        </div>
    `).join("");
}

async function loadAllStudents() {
    const res = await apiRequest("/api/students");
    if (res.ok) {
        state.students = res.payload;
        state.activeFilter = "Tous les étudiants";
        renderStudents();
    }
}

async function runClassicSearch(name) {
    const url = `/api/students/search?name=${encodeURIComponent(name)}`;
    const res = await apiRequest(url);
    if (res.ok) {
        state.students = res.payload;
        state.activeFilter = name ? `Recherche classique : "${name}"` : "Tous les étudiants";
        renderStudents();
    }
}

async function runAdvancedSearch(name, city) {
    const url = `/api/students/search/advanced?name=${encodeURIComponent(name)}&city=${encodeURIComponent(city)}`;
    const res = await apiRequest(url);
    if (!res.ok) {
        showToast(res.payload?.message || "Recherche avancée désactivée (404)", "error");
        return;
    }
    state.students = res.payload;
    state.activeFilter = `Recherche avancée (${name || "*"} / ${city || "*"})`;
    renderStudents();
}

function renderStudents() {
    const list = state.students || [];
    els.studentsCountLabel.textContent = `${list.length} étudiant(s) affiché(s)`;
    els.activeFilterLabel.textContent = state.activeFilter;

    if (list.length === 0) {
        els.studentsTableBody.innerHTML = `
            <tr>
                <td colspan="5" class="empty-cell">Aucun étudiant ne correspond aux critères.</td>
            </tr>
        `;
        return;
    }

    els.studentsTableBody.innerHTML = list.map(student => {
        const initials = (student.name || "?").slice(0, 2).toUpperCase();
        return `
            <tr>
                <td>#${student.id}</td>
                <td>
                    <div class="student-name-cell">
                        <span class="avatar">${escapeHtml(initials)}</span>
                        <span>${escapeHtml(student.name)}</span>
                    </div>
                </td>
                <td>${escapeHtml(student.email)}</td>
                <td><span class="city-pill">${escapeHtml(student.city)}</span></td>
                <td class="text-right">
                    <button class="btn btn-ghost btn-sm" type="button" onclick="openStudentDetail(${student.id})">
                        Détails
                    </button>
                </td>
            </tr>
        `;
    }).join("");
}

window.openStudentDetail = async function(id) {
    const res = await apiRequest(`/api/students/${id}`);
    if (!res.ok) {
        showToast("Étudiant introuvable", "error");
        return;
    }
    const s = res.payload;
    els.modalTitle.textContent = `Fiche étudiant #${s.id}`;
    els.modalBody.innerHTML = `
        <div class="detail-row"><span class="detail-label">Nom complet</span><strong>${escapeHtml(s.name)}</strong></div>
        <div class="detail-row"><span class="detail-label">Adresse email</span><span>${escapeHtml(s.email)}</span></div>
        <div class="detail-row"><span class="detail-label">Ville</span><span class="city-pill">${escapeHtml(s.city)}</span></div>
        <div class="detail-row"><span class="detail-label">Version API</span><span>${escapeHtml(state.version?.version || "—")}</span></div>
    `;
    els.modalBackdrop.classList.remove("hidden");
};

async function exportStudents(format, previewOnly = false) {
    const url = `/api/students/export?format=${encodeURIComponent(format)}`;
    const res = await apiRequest(url);
    if (!res.ok) {
        showToast(res.payload?.message || "Export désactivé (404)", "error");
        return;
    }

    const textContent = typeof res.payload === "string"
        ? res.payload
        : JSON.stringify(res.payload, null, 2);

    if (previewOnly) {
        els.modalTitle.textContent = `Aperçu export (${format.toUpperCase()})`;
        els.modalBody.innerHTML = `<pre class="preview-pre">${escapeHtml(textContent)}</pre>`;
        els.modalBackdrop.classList.remove("hidden");
        return;
    }

    const mimeType = format === "csv" ? "text/csv;charset=utf-8;" : "application/json;charset=utf-8;";
    const blob = new Blob([textContent], { type: mimeType });
    const downloadUrl = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = downloadUrl;
    link.download = `students.${format}`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    URL.revokeObjectURL(downloadUrl);
    showToast(`Fichier students.${format} téléchargé !`, "success");
}

function escapeHtml(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

// Event Listeners
els.userContextSelect.addEventListener("change", async () => {
    const value = els.userContextSelect.value;
    if (value === "custom") {
        els.customUserInput.classList.remove("hidden");
        els.customUserInput.focus();
        state.userId = els.customUserInput.value.trim();
    } else {
        els.customUserInput.classList.add("hidden");
        state.userId = value;
    }
    await loadVersionAndFlags(false);
});

els.customUserInput.addEventListener("input", async () => {
    if (els.userContextSelect.value === "custom") {
        state.userId = els.customUserInput.value.trim();
        await loadVersionAndFlags(true);
    }
});

els.refreshAllBtn.addEventListener("click", async () => {
    await loadVersionAndFlags(false);
    await loadAllStudents();
    showToast("Données actualisées");
});

els.classicSearchForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    await runClassicSearch(els.classicNameInput.value.trim());
});

els.resetSearchBtn.addEventListener("click", async () => {
    els.classicNameInput.value = "";
    els.advNameInput.value = "";
    els.advCityInput.value = "";
    await loadAllStudents();
});

els.advancedSearchForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    await runAdvancedSearch(els.advNameInput.value.trim(), els.advCityInput.value.trim());
});

els.testDashboardEndpointBtn.addEventListener("click", () => loadDashboard(false));
els.testAdvancedEndpointBtn.addEventListener("click", () =>
    runAdvancedSearch(els.advNameInput.value.trim(), els.advCityInput.value.trim())
);
els.testExportEndpointBtn.addEventListener("click", () => exportStudents("csv", true));

els.exportCsvBtn.addEventListener("click", () => exportStudents("csv", false));
els.exportJsonBtn.addEventListener("click", () => exportStudents("json", false));
els.previewExportBtn.addEventListener("click", () => exportStudents("csv", true));

els.clearLogsBtn.addEventListener("click", () => {
    state.logs = [];
    renderLogs();
});

els.closeModalBtn.addEventListener("click", () => els.modalBackdrop.classList.add("hidden"));
els.modalBackdrop.addEventListener("click", (e) => {
    if (e.target === els.modalBackdrop) {
        els.modalBackdrop.classList.add("hidden");
    }
});

// Initial load + Unleash polling every 5s
(async function init() {
    await loadVersionAndFlags(true);
    await loadAllStudents();
    setInterval(() => loadVersionAndFlags(true), 5000);
})();
