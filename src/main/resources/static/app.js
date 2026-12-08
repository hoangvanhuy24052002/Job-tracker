// Job Tracker web app. Plain JavaScript, no build step: Spring Boot serves this file as-is.
// It talks to the same REST API that Swagger documents, using the JWT from /api/auth/login.

// ---------------------------------------------------------------------------
// Stages
// ---------------------------------------------------------------------------
const STATUSES = {
  WISHLIST:  { label: "Wishlist",  color: "var(--wishlist)" },
  APPLIED:   { label: "Applied",   color: "var(--applied)" },
  INTERVIEW: { label: "Interview", color: "var(--interview)" },
  OFFER:     { label: "Offer",     color: "var(--offer)" },
  REJECTED:  { label: "Rejected",  color: "var(--closed)" },
  WITHDRAWN: { label: "Withdrawn", color: "var(--wishlist)" },
};

// Board columns. "Closed" holds both rejected and withdrawn jobs.
const COLUMNS = [
  { id: "WISHLIST",  label: "Wishlist",  color: "var(--wishlist)",  statuses: ["WISHLIST"],  empty: "Jobs you want to apply to" },
  { id: "APPLIED",   label: "Applied",   color: "var(--applied)",   statuses: ["APPLIED"],   empty: "Drag a job here once you apply" },
  { id: "INTERVIEW", label: "Interview", color: "var(--interview)", statuses: ["INTERVIEW"], empty: "No interviews yet" },
  { id: "OFFER",     label: "Offer",     color: "var(--offer)",     statuses: ["OFFER"],     empty: "Offers will land here" },
  { id: "CLOSED",    label: "Closed",    color: "var(--closed)",    statuses: ["REJECTED", "WITHDRAWN"], empty: "Rejected or withdrawn jobs" },
];
const columnOf = (status) => COLUMNS.find((c) => c.statuses.includes(status));

// ---------------------------------------------------------------------------
// State
// ---------------------------------------------------------------------------
const TOKEN_KEY = "jobtracker.token";
const state = {
  token: readToken(),
  user: null,
  jobs: [],
  query: "",
  openId: null,     // job shown in the drawer
  editingId: null,  // job being edited in the modal (null = adding)
  justMovedId: null,
};

function readToken() {
  try { return localStorage.getItem(TOKEN_KEY); } catch { return null; }
}
function saveToken(token) {
  state.token = token;
  try { token ? localStorage.setItem(TOKEN_KEY, token) : localStorage.removeItem(TOKEN_KEY); } catch { /* private mode */ }
}

// ---------------------------------------------------------------------------
// API
// ---------------------------------------------------------------------------
class ApiError extends Error {
  constructor(status, problem) {
    super(problem?.detail || problem?.title || `Request failed (${status})`);
    this.status = status;
    this.fieldErrors = problem?.errors || {};
  }
}

async function api(path, { method = "GET", body } = {}) {
  const headers = { Accept: "application/json" };
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (state.token) headers.Authorization = `Bearer ${state.token}`;

  let res;
  try {
    res = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError(0, { detail: "Can't reach the server. Check your connection and try again." });
  }

  if (res.status === 401 && state.token && !path.startsWith("/api/auth/")) {
    signOut("Your session ended. Sign in again to continue.");
    throw new ApiError(401, { detail: "Session ended" });
  }
  if (res.status === 204) return null;

  const data = await res.json().catch(() => null);
  if (!res.ok) throw new ApiError(res.status, data);
  return data;
}

async function fetchAllJobs() {
  const all = [];
  for (let page = 0; ; page++) {
    const data = await api(`/api/applications?size=100&page=${page}&sort=updatedAt,desc`);
    all.push(...data.content);
    if (page + 1 >= data.totalPages) break;
  }
  return all;
}

const toRequest = (job, changes = {}) => {
  const j = { ...job, ...changes };
  return {
    company: j.company, position: j.position, status: j.status,
    jobUrl: j.jobUrl || null, location: j.location || null,
    salaryRange: j.salaryRange || null, appliedDate: j.appliedDate || null,
  };
};

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------
const $ = (sel, root = document) => root.querySelector(sel);

/** Small element builder. Text always goes through textContent, so user input is never parsed as HTML. */
function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (v == null || v === false) continue;
    if (k === "class") node.className = v;
    else if (k === "style") node.style.cssText = v;
    else if (k.startsWith("on")) node.addEventListener(k.slice(2), v);
    else node.setAttribute(k, v === true ? "" : v);
  }
  for (const c of children.flat()) {
    if (c == null || c === false) continue;
    node.append(c instanceof Node ? c : document.createTextNode(String(c)));
  }
  return node;
}

/** A Date (or ISO timestamp) as YYYY-MM-DD in the user's own time zone. */
function localDate(value = new Date()) {
  const d = new Date(value);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}
const todayLocal = () => localDate();

const rtf = new Intl.RelativeTimeFormat("en", { numeric: "auto" });
function daysAgo(dateStr) {
  const [y, m, d] = dateStr.split("-").map(Number);
  const then = new Date(y, m - 1, d);
  const now = new Date(); now.setHours(0, 0, 0, 0);
  return Math.round((now - then) / 86400000);
}
function relativeDay(dateStr) {
  const days = daysAgo(dateStr);
  if (Math.abs(days) < 7) return rtf.format(-days, "day");
  if (Math.abs(days) < 35) return rtf.format(-Math.round(days / 7), "week");
  return rtf.format(-Math.round(days / 30), "month");
}
function formatDate(dateStr) {
  const [y, m, d] = dateStr.split("-").map(Number);
  return new Date(y, m - 1, d).toLocaleDateString("en", { month: "short", day: "numeric", year: "numeric" });
}
function formatTimestamp(iso) {
  return new Date(iso).toLocaleString("en", { month: "short", day: "numeric", hour: "numeric", minute: "2-digit" });
}
function plural(n, one, many = one + "s") { return `${n} ${n === 1 ? one : many}`; }

function firstName(user) {
  const name = (user?.fullName || "").trim();
  if (name) return name.split(/\s+/)[0];
  return user?.email?.split("@")[0] || "";
}
function initials(user) {
  const name = (user?.fullName || "").trim();
  if (name) return name.split(/\s+/).slice(0, 2).map((p) => p[0]).join("").toUpperCase();
  return (user?.email?.[0] || "?").toUpperCase();
}

// ---------------------------------------------------------------------------
// Toasts
// ---------------------------------------------------------------------------
function toast(message, { error = false, action } = {}) {
  const node = el("div", { class: `toast${error ? " toast--error" : ""}` }, message);
  if (action) {
    node.append(el("button", { type: "button", onclick: () => { node.remove(); action.run(); } }, action.label));
  }
  $("#toasts").append(node);
  setTimeout(() => node.remove(), action ? 6000 : 3500);
}

// ---------------------------------------------------------------------------
// Auth screen
// ---------------------------------------------------------------------------
let authMode = "signin";

function setAuthMode(mode) {
  authMode = mode;
  const signup = mode === "signup";
  $("#auth-heading").textContent = signup ? "Create your account" : "Sign in";
  $("#auth-submit").textContent = signup ? "Create account" : "Sign in";
  $("#auth-switch-text").textContent = signup ? "Already have an account?" : "New here?";
  $("#auth-switch").textContent = signup ? "Sign in" : "Create an account";
  $("#name-field").hidden = !signup;
  $("#password-hint").hidden = !signup;
  $("#password").autocomplete = signup ? "new-password" : "current-password";
  clearErrors($("#auth-form"));
}

function clearErrors(form) {
  form.querySelectorAll(".field-error").forEach((p) => (p.textContent = ""));
  form.querySelectorAll("[aria-invalid]").forEach((i) => i.removeAttribute("aria-invalid"));
  const formError = form.querySelector(".form-error");
  if (formError) formError.textContent = "";
}
function showFieldErrors(form, errors) {
  let shown = false;
  for (const [field, msg] of Object.entries(errors)) {
    const p = form.querySelector(`.field-error[data-for="${field}"]`);
    const input = form.querySelector(`[name="${field}"]`);
    if (p) { p.textContent = msg; shown = true; }
    if (input) input.setAttribute("aria-invalid", "true");
  }
  return shown;
}

async function onAuthSubmit(e) {
  e.preventDefault();
  const form = e.currentTarget;
  clearErrors(form);
  const email = form.email.value.trim();
  const password = form.password.value;
  const fullName = form.fullName.value.trim();

  const errors = {};
  if (!/^\S+@\S+\.\S+$/.test(email)) errors.email = "Enter your email address, like name@example.com.";
  if (!password) errors.password = "Enter your password.";
  else if (authMode === "signup" && password.length < 8) errors.password = "Use at least 8 characters.";
  if (showFieldErrors(form, errors)) return;

  const button = $("#auth-submit");
  button.disabled = true;
  try {
    if (authMode === "signup") {
      await api("/api/auth/register", { method: "POST", body: { email, password, fullName: fullName || null } });
    }
    const { accessToken } = await api("/api/auth/login", { method: "POST", body: { email, password } });
    saveToken(accessToken);
    form.reset();
    await startApp();
  } catch (err) {
    if (err.status === 409) showFieldErrors(form, { email: "An account with this email already exists. Sign in instead." });
    else if (err.status === 401) $("#auth-error").textContent = "That email and password don't match. Check them and try again.";
    else if (!showFieldErrors(form, err.fieldErrors)) $("#auth-error").textContent = err.message;
  } finally {
    button.disabled = false;
  }
}

function showAuth(message) {
  $("#app-view").hidden = true;
  $("#auth-view").hidden = false;
  setAuthMode("signin");
  if (message) $("#auth-error").textContent = message;
  $("#email").focus();
}

function signOut(message) {
  saveToken(null);
  state.user = null;
  state.jobs = [];
  closeDrawer();
  if ($("#job-modal").open) $("#job-modal").close();
  showAuth(message);
}

// ---------------------------------------------------------------------------
// App start
// ---------------------------------------------------------------------------
async function startApp() {
  try {
    const [user, jobs] = await Promise.all([api("/api/me"), fetchAllJobs()]);
    state.user = user;
    state.jobs = jobs;
  } catch (err) {
    if (err.status !== 401) showAuth(err.message);
    return;
  }
  $("#auth-view").hidden = true;
  $("#app-view").hidden = false;
  $("#user-name").textContent = state.user.fullName || state.user.email;
  $("#user-email").textContent = state.user.email;
  $("#avatar").textContent = initials(state.user);
  render();
}

// ---------------------------------------------------------------------------
// Rendering
// ---------------------------------------------------------------------------
function render() {
  renderPipeline();
  renderBoard();
  if (state.openId != null) renderDrawer();
}

function greeting() {
  const h = new Date().getHours();
  const part = h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening";
  const name = firstName(state.user);
  return name ? `${part}, ${name}` : part;
}

function renderPipeline() {
  const counts = Object.fromEntries(COLUMNS.map((c) => [c.id, 0]));
  for (const job of state.jobs) counts[columnOf(job.status).id]++;
  const total = state.jobs.length;

  $("#pipeline-title").textContent = greeting();

  const summary = $("#pipeline-summary");
  summary.replaceChildren();
  if (total === 0) {
    summary.append("Add a job to start your board.");
  } else {
    const active = counts.APPLIED + counts.INTERVIEW;
    const parts = [el("strong", {}, plural(total, "job")), " tracked"];
    if (counts.OFFER) parts.push(", ", el("strong", {}, plural(counts.OFFER, "offer")));
    if (counts.INTERVIEW) parts.push(", ", el("strong", {}, String(counts.INTERVIEW)), ` in interviews`);
    else if (active) parts.push(", ", el("strong", {}, String(active)), " waiting to hear back");
    summary.append(...parts, ".");
  }

  const bar = $("#pipeline-bar");
  bar.replaceChildren(...COLUMNS.filter((c) => counts[c.id] > 0).map((c) =>
    el("span", { style: `--c:${c.color}; flex-grow:${counts[c.id]}`, title: `${c.label}: ${counts[c.id]}` })));
  bar.hidden = total === 0;

  // Interview rate: of the jobs you actually applied to, how many got to an interview or offer.
  const applied = total - counts.WISHLIST;
  const reached = counts.INTERVIEW + counts.OFFER;
  $("#pipeline-stats").replaceChildren(
    ...COLUMNS.map((c) => el("li", { style: `--c:${c.color}` },
      el("span", { class: "stat-num" }, counts[c.id]),
      el("span", { class: "stat-label" }, c.label))),
  );
  if (applied > 0) {
    $("#pipeline-stats").append(el("li", { style: "--c: var(--ink)" },
      el("span", { class: "stat-num" }, `${Math.round((reached / applied) * 100)}%`),
      el("span", { class: "stat-label" }, "Interview rate")));
  }
}

function matchesQuery(job) {
  if (!state.query) return true;
  const q = state.query.toLowerCase();
  return [job.company, job.position, job.location].some((v) => v && v.toLowerCase().includes(q));
}

function renderBoard() {
  const board = $("#board");
  const isEmpty = state.jobs.length === 0;
  $("#empty").hidden = !isEmpty;
  board.hidden = isEmpty;
  if (isEmpty) return;

  board.replaceChildren(...COLUMNS.map((col) => {
    const jobs = state.jobs.filter((j) => col.statuses.includes(j.status) && matchesQuery(j));
    const column = el("section", {
      class: "column", style: `--c:${col.color}`, "data-column": col.id, "aria-label": col.label,
    },
      el("header", { class: "column-head" },
        el("h2", {}, col.label),
        el("span", { class: "column-count", "aria-label": plural(jobs.length, "job") }, jobs.length)),
      jobs.length
        ? jobs.map(renderCard)
        : el("p", { class: "column-empty" }, state.query ? "No matches" : col.empty),
    );
    wireDropZone(column, col);
    return column;
  }));
  state.justMovedId = null;
}

function renderCard(job) {
  const col = columnOf(job.status);
  const meta = [];
  if (job.location) meta.push(el("span", {}, job.location));
  if (job.appliedDate) meta.push(el("span", { title: formatDate(job.appliedDate) }, `Applied ${relativeDay(job.appliedDate)}`));
  else if (job.status === "WISHLIST") meta.push(el("span", {}, `Added ${relativeDay(localDate(job.createdAt))}`));

  const card = el("button", {
    type: "button",
    class: `card${state.justMovedId === job.id ? " is-new" : ""}`,
    style: `--c:${col.color}`,
    draggable: "true",
    "data-id": job.id,
    "aria-label": `${job.company}, ${job.position}. ${STATUSES[job.status].label}. Open details.`,
    onclick: () => openDrawer(job.id),
  },
    el("span", { class: "card-company" }, job.company),
    el("span", { class: "card-role" }, job.position),
    meta.length ? el("span", { class: "card-meta" }, meta) : null,
    col.id === "CLOSED"
      ? el("span", { class: `card-tag${job.status === "WITHDRAWN" ? " card-tag--withdrawn" : ""}` }, STATUSES[job.status].label)
      : null,
  );

  card.addEventListener("dragstart", (e) => {
    e.dataTransfer.setData("text/plain", String(job.id));
    e.dataTransfer.effectAllowed = "move";
    requestAnimationFrame(() => card.classList.add("is-dragging"));
  });
  card.addEventListener("dragend", () => card.classList.remove("is-dragging"));
  return card;
}

function wireDropZone(column, col) {
  let depth = 0;
  column.addEventListener("dragenter", (e) => { e.preventDefault(); depth++; column.classList.add("is-over"); });
  column.addEventListener("dragover", (e) => { e.preventDefault(); e.dataTransfer.dropEffect = "move"; });
  column.addEventListener("dragleave", () => { if (--depth <= 0) { depth = 0; column.classList.remove("is-over"); } });
  column.addEventListener("drop", (e) => {
    e.preventDefault();
    depth = 0;
    column.classList.remove("is-over");
    const job = state.jobs.find((j) => j.id === Number(e.dataTransfer.getData("text/plain")));
    if (!job || col.statuses.includes(job.status)) return;
    moveJob(job, col.statuses[0]);
  });
}

// ---------------------------------------------------------------------------
// Moving a job between stages (drag, or the stage chips in the drawer)
// ---------------------------------------------------------------------------
async function moveJob(job, status, { undo = true } = {}) {
  const previous = job.status;
  if (previous === status) return;
  const changes = { status };
  // Moving out of the wishlist means you've applied: fill in today's date if it's missing.
  if (previous === "WISHLIST" && status !== "WISHLIST" && !job.appliedDate) changes.appliedDate = todayLocal();

  Object.assign(job, changes);
  state.justMovedId = job.id;
  render();

  try {
    const saved = await api(`/api/applications/${job.id}`, { method: "PUT", body: toRequest(job) });
    Object.assign(job, saved);
    toast(`Moved ${job.company} to ${STATUSES[status].label}`, undo ? {
      action: { label: "Undo", run: () => moveJob(job, previous, { undo: false }) },
    } : {});
  } catch (err) {
    job.status = previous;
    if (changes.appliedDate) job.appliedDate = null;
    render();
    if (err.status !== 401) toast(`Couldn't move ${job.company}. ${err.message}`, { error: true });
  }
}

// ---------------------------------------------------------------------------
// Drawer (details + notes)
// ---------------------------------------------------------------------------
let lastFocus = null;

function stageChips(container, name, selected, onChange) {
  const legend = container.querySelector("legend");
  container.replaceChildren(legend, ...Object.entries(STATUSES).map(([value, s]) =>
    el("label", { class: "stage-chip", style: `--c:${s.color}` },
      el("input", {
        type: "radio", name, value, checked: value === selected,
        onchange: onChange ? () => onChange(value) : null,
      }),
      el("span", {}, s.label))));
}

async function openDrawer(id) {
  lastFocus = document.activeElement;
  state.openId = id;
  $("#scrim").hidden = false;
  $("#drawer").hidden = false;
  document.body.style.overflow = "hidden";
  renderDrawer();
  $("#drawer .icon-btn").focus();
  await loadNotes(id);
}

function closeDrawer() {
  if (state.openId == null) return;
  state.openId = null;
  $("#scrim").hidden = true;
  $("#drawer").hidden = true;
  document.body.style.overflow = "";
  resetDeleteButton();
  if (lastFocus?.isConnected) lastFocus.focus();
  else {
    const card = document.querySelector(".card");
    if (card) card.focus();
  }
}

function renderDrawer() {
  const job = state.jobs.find((j) => j.id === state.openId);
  if (!job) return closeDrawer();
  $("#drawer-company").textContent = job.company;
  $("#drawer-position").textContent = job.position;

  stageChips($("#drawer-stages"), "drawer-stage", job.status, (status) => moveJob(job, status));

  const facts = [];
  const add = (label, value) => { if (value) facts.push(el("dt", {}, label), el("dd", {}, value)); };
  add("Location", job.location);
  add("Applied", job.appliedDate && `${formatDate(job.appliedDate)} (${relativeDay(job.appliedDate)})`);
  add("Salary", job.salaryRange);
  if (job.jobUrl) {
    let host = job.jobUrl;
    try { host = new URL(job.jobUrl).hostname.replace(/^www\./, ""); } catch { /* keep raw */ }
    add("Posting", el("a", { href: job.jobUrl, target: "_blank", rel: "noopener noreferrer" }, host));
  }
  add("Last updated", formatTimestamp(job.updatedAt));
  $("#drawer-facts").replaceChildren(...facts);
}

async function loadNotes(id) {
  const list = $("#note-list");
  list.replaceChildren();
  try {
    const notes = await api(`/api/applications/${id}/notes`);
    if (state.openId === id) renderNotes(notes);
  } catch (err) {
    if (err.status !== 401) list.replaceChildren(el("li", { class: "notes-empty" }, "Couldn't load notes. Close and reopen this job to try again."));
  }
}

function renderNotes(notes) {
  const list = $("#note-list");
  if (!notes.length) {
    list.replaceChildren(el("li", { class: "notes-empty" }, "No notes yet. Add interview dates, contacts or anything you want to remember."));
    return;
  }
  list.replaceChildren(...notes.map((n) => el("li", { class: "note" },
    el("span", { class: "note-time" },
      formatTimestamp(n.createdAt),
      el("button", { type: "button", class: "note-delete", onclick: () => deleteNote(n.id) }, "Delete")),
    el("p", { class: "note-text" }, n.content))));
}

async function onNoteSubmit(e) {
  e.preventDefault();
  const input = $("#note-input");
  const content = input.value.trim();
  if (!content || state.openId == null) { input.focus(); return; }
  const id = state.openId;
  const button = e.currentTarget.querySelector("button");
  button.disabled = true;
  try {
    await api(`/api/applications/${id}/notes`, { method: "POST", body: { content } });
    input.value = "";
    await loadNotes(id);
    toast("Note added");
  } catch (err) {
    if (err.status !== 401) toast(`Couldn't add the note. ${err.message}`, { error: true });
  } finally {
    button.disabled = false;
  }
}

async function deleteNote(noteId) {
  const id = state.openId;
  try {
    await api(`/api/applications/${id}/notes/${noteId}`, { method: "DELETE" });
    await loadNotes(id);
    toast("Note deleted");
  } catch (err) {
    if (err.status !== 401) toast(`Couldn't delete the note. ${err.message}`, { error: true });
  }
}

// Delete asks for a second click instead of a pop-up confirm.
let deleteTimer = null;
function resetDeleteButton() {
  clearTimeout(deleteTimer);
  const b = $("#delete-btn");
  b.textContent = "Delete job";
  b.className = "btn btn--danger-quiet";
  b.dataset.armed = "";
}
async function onDeleteClick() {
  const b = $("#delete-btn");
  const job = state.jobs.find((j) => j.id === state.openId);
  if (!job) return;
  if (!b.dataset.armed) {
    b.dataset.armed = "1";
    b.textContent = "Click again to delete";
    b.className = "btn btn--danger";
    deleteTimer = setTimeout(resetDeleteButton, 4000);
    return;
  }
  resetDeleteButton();
  try {
    await api(`/api/applications/${job.id}`, { method: "DELETE" });
    state.jobs = state.jobs.filter((j) => j.id !== job.id);
    closeDrawer();
    render();
    toast(`Deleted ${job.company}`);
  } catch (err) {
    if (err.status !== 401) toast(`Couldn't delete ${job.company}. ${err.message}`, { error: true });
  }
}

// ---------------------------------------------------------------------------
// Add / edit modal
// ---------------------------------------------------------------------------
function openJobModal(job = null) {
  const form = $("#job-form");
  form.reset();
  clearErrors(form);
  state.editingId = job ? job.id : null;

  $("#job-modal-title").textContent = job ? `Edit ${job.company}` : "Add a job";
  $("#job-submit").textContent = job ? "Save changes" : "Add job";
  stageChips($("#f-stages"), "status", job ? job.status : "APPLIED");

  form.company.value = job?.company || "";
  form.position.value = job?.position || "";
  form.location.value = job?.location || "";
  form.salaryRange.value = job?.salaryRange || "";
  form.jobUrl.value = job?.jobUrl || "";
  form.appliedDate.value = job ? job.appliedDate || "" : todayLocal();
  form.appliedDate.max = todayLocal();

  $("#job-modal").showModal();
  form.company.focus();
}

async function onJobSubmit(e) {
  e.preventDefault();
  const form = e.currentTarget;
  clearErrors(form);

  const data = {
    company: form.company.value.trim(),
    position: form.position.value.trim(),
    status: form.status.value,
    location: form.location.value.trim(),
    salaryRange: form.salaryRange.value.trim(),
    jobUrl: form.jobUrl.value.trim(),
    appliedDate: form.appliedDate.value,
  };
  if (data.jobUrl && !/^https?:\/\//i.test(data.jobUrl)) data.jobUrl = `https://${data.jobUrl}`;

  const errors = {};
  if (!data.company) errors.company = "Enter the company name.";
  if (!data.position) errors.position = "Enter the role you applied for.";
  if (data.appliedDate && data.appliedDate > todayLocal()) errors.appliedDate = "The date can't be in the future.";
  if (showFieldErrors(form, errors)) {
    form.querySelector('[aria-invalid="true"]')?.focus();
    return;
  }

  const button = $("#job-submit");
  button.disabled = true;
  try {
    const editing = state.editingId != null;
    const saved = await api(editing ? `/api/applications/${state.editingId}` : "/api/applications", {
      method: editing ? "PUT" : "POST",
      body: toRequest(data),
    });
    if (editing) {
      Object.assign(state.jobs.find((j) => j.id === saved.id), saved);
    } else {
      state.jobs.unshift(saved);
    }
    state.justMovedId = saved.id;
    $("#job-modal").close();
    render();
    toast(editing ? "Changes saved" : `Added ${saved.company}`);
  } catch (err) {
    if (err.status === 401) return;
    if (!showFieldErrors(form, err.fieldErrors)) $("#job-error").textContent = err.message;
  } finally {
    button.disabled = false;
  }
}

// ---------------------------------------------------------------------------
// Sample data, so a new visitor can see the board working right away
// ---------------------------------------------------------------------------
function daysBefore(n) {
  const d = new Date(); d.setDate(d.getDate() - n);
  return localDate(d);
}
const SAMPLE_JOBS = [
  { company: "Shopify", position: "Backend Developer (Java)", status: "INTERVIEW", location: "Remote, Canada", salaryRange: "$95k–$115k", appliedDate: 12,
    notes: ["Recruiter call went well. Technical interview next Tuesday at 10am.", "Review Spring Security and SQL joins before the tech round."] },
  { company: "Clio", position: "Software Developer, Platform", status: "APPLIED", location: "Vancouver", appliedDate: 5 },
  { company: "Hootsuite", position: "Junior Java Developer", status: "INTERVIEW", location: "Vancouver", salaryRange: "$75k–$90k", appliedDate: 18,
    notes: ["Take-home: build a small REST API. Due Friday."] },
  { company: "Electronic Arts", position: "Associate Software Engineer", status: "APPLIED", location: "Burnaby", appliedDate: 3 },
  { company: "SAP", position: "Developer Associate", status: "OFFER", location: "Vancouver", salaryRange: "$80k + bonus", appliedDate: 30,
    notes: ["Offer received! Decision needed by the 20th."] },
  { company: "Amazon", position: "SDE I", status: "REJECTED", location: "Vancouver", appliedDate: 40 },
  { company: "Thinkific", position: "Full Stack Developer", status: "WISHLIST", location: "Remote" },
  { company: "Visier", position: "Software Engineer, Data", status: "WISHLIST", location: "Vancouver" },
];

async function loadSampleJobs() {
  const button = $("#sample-btn");
  button.disabled = true;
  button.textContent = "Adding sample jobs…";
  try {
    for (const s of SAMPLE_JOBS) {
      const saved = await api("/api/applications", {
        method: "POST",
        body: toRequest({ ...s, appliedDate: s.appliedDate != null ? daysBefore(s.appliedDate) : null }),
      });
      for (const content of s.notes || []) {
        await api(`/api/applications/${saved.id}/notes`, { method: "POST", body: { content } });
      }
    }
    state.jobs = await fetchAllJobs();
    render();
    toast(`Added ${SAMPLE_JOBS.length} sample jobs. Drag one to another column to try it.`);
  } catch (err) {
    if (err.status !== 401) toast(`Couldn't add the sample jobs. ${err.message}`, { error: true });
  } finally {
    button.disabled = false;
    button.textContent = "Try it with sample jobs";
  }
}

// ---------------------------------------------------------------------------
// Wiring
// ---------------------------------------------------------------------------
function toggleUserMenu(open) {
  const menu = $("#user-menu");
  const show = open ?? menu.hidden;
  menu.hidden = !show;
  $("#user-btn").setAttribute("aria-expanded", String(show));
}

$("#auth-form").addEventListener("submit", onAuthSubmit);
$("#auth-switch").addEventListener("click", () => setAuthMode(authMode === "signin" ? "signup" : "signin"));

$("#add-btn").addEventListener("click", () => openJobModal());
$("#empty-add").addEventListener("click", () => openJobModal());
$("#sample-btn").addEventListener("click", loadSampleJobs);
$("#search").addEventListener("input", (e) => { state.query = e.target.value.trim(); renderBoard(); });

$("#user-btn").addEventListener("click", (e) => { e.stopPropagation(); toggleUserMenu(); });
document.addEventListener("click", (e) => { if (!$("#user-menu").hidden && !e.target.closest(".user")) toggleUserMenu(false); });
$("#logout-btn").addEventListener("click", () => { toggleUserMenu(false); signOut(); });

$("#scrim").addEventListener("click", closeDrawer);
$("#drawer [data-close]").addEventListener("click", closeDrawer);
$("#edit-btn").addEventListener("click", () => openJobModal(state.jobs.find((j) => j.id === state.openId)));
$("#delete-btn").addEventListener("click", onDeleteClick);
$("#note-form").addEventListener("submit", onNoteSubmit);
$("#note-input").addEventListener("keydown", (e) => {
  if (e.key === "Enter" && (e.metaKey || e.ctrlKey)) $("#note-form").requestSubmit();
});

$("#job-form").addEventListener("submit", onJobSubmit);
document.querySelectorAll("[data-close-modal]").forEach((b) => b.addEventListener("click", () => $("#job-modal").close()));
$("#job-modal").addEventListener("click", (e) => { if (e.target === e.currentTarget) e.currentTarget.close(); });

document.addEventListener("keydown", (e) => {
  if (e.key !== "Escape") return;
  if ($("#job-modal").open) return; // the dialog closes itself
  if (!$("#user-menu").hidden) return toggleUserMenu(false);
  closeDrawer();
});

// Go: show the board if we already have a token, otherwise the sign-in screen.
if (state.token) startApp(); else showAuth();
