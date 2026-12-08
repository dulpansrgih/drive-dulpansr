const $ = (selector) => document.querySelector(selector);
const loginForm = $("#guest-login-form");
const loginError = $("#guest-login-error");
const loginButton = $("#guest-login-button");
const guestView = $("#guest-view");
const guestTitle = $("#guest-title");
const guestDescription = $("#guest-description");
const guestWelcome = $("#guest-welcome");
const contentTitle = $("#guest-content-title");
const breadcrumbs = $("#guest-breadcrumbs");
const fileList = $("#guest-file-list");
const viewError = $("#guest-view-error");
const guestCard = $(".guest-card");
const driveLink = $("#guest-drive-link");
const driveStatus = $("#guest-drive-status");
let currentGuest = null;
let currentShare = null;
let currentPath = "";

async function requestJson(url, options = {}) {
  const response = await fetch(url, {
    ...options,
    cache: "no-store",
    credentials: "same-origin",
    headers: {
      Accept: "application/json",
      ...(options.headers || {}),
    },
  });
  let payload = null;
  try {
    payload = await response.json();
  } catch {
    if (response.ok) throw new Error("Respons server tidak dapat dibaca.");
  }
  if (!response.ok) {
    const error = new Error(payload?.error || `Request gagal (${response.status}).`);
    error.status = response.status;
    throw error;
  }
  return payload;
}

function showLogin(message = "") {
  currentGuest = null;
  currentShare = null;
  guestCard.classList.remove("guest-card-authenticated");
  guestView.classList.add("hidden");
  loginForm.classList.remove("hidden");
  guestTitle.textContent = "Berbagi dengan aman";
  guestDescription.textContent = "Masukkan PIN yang diberikan pemilik Dulpansr Drive.";
  $("#guest-pin").value = "";
  loginError.textContent = message;
  loginError.classList.toggle("hidden", !message);
}

function showGuest(guest) {
  currentGuest = guest;
  guestCard.classList.add("guest-card-authenticated");
  loginForm.classList.add("hidden");
  guestView.classList.remove("hidden");
  guestTitle.textContent = "Ruang berbagi";
  guestDescription.textContent = "Akses baca-saja untuk file dan folder yang dibagikan.";
  guestWelcome.textContent = `Masuk sebagai ${guest.name}`;
  renderShares();
}

function formatSize(bytes) {
  if (!Number.isFinite(bytes)) return "";
  if (bytes < 1024) return `${bytes} B`;
  const units = ["KB", "MB", "GB", "TB"];
  let value = bytes / 1024;
  let unit = 0;
  while (value >= 1024 && unit < units.length - 1) {
    value /= 1024;
    unit += 1;
  }
  return `${value.toFixed(value < 10 ? 1 : 0)} ${units[unit]}`;
}

function createEntry(name, directory, metadata, onOpen) {
  const row = document.createElement("div");
  row.className = "shared-folder-entry";
  const icon = document.createElement("span");
  icon.className = "shared-folder-icon";
  icon.setAttribute("aria-hidden", "true");
  icon.innerHTML = directory
    ? '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M3 7a2 2 0 0 1 2-2h5l2 2h7a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"></path></svg>'
    : '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M13 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V10z"></path><path d="M13 3v7h7M12 13v5m-2-2 2 2 2-2"></path></svg>';
  const details = document.createElement("span");
  details.className = "shared-folder-entry-details";
  const title = document.createElement("strong");
  title.textContent = name;
  const meta = document.createElement("small");
  meta.textContent = metadata;
  details.append(title, meta);
  const action = document.createElement("span");
  action.className = "shared-folder-entry-action";
  action.innerHTML = directory
    ? '<span>Buka folder</span><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m9 18 6-6-6-6"></path></svg>'
    : '<span>Unduh</span><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 4v11m-4-4 4 4 4-4M5 20h14"></path></svg>';

  if (directory) {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "shared-folder-entry-link";
    button.append(icon, details);
    button.append(action);
    button.addEventListener("click", onOpen);
    row.append(button);
  } else {
    const link = document.createElement("a");
    link.className = "shared-folder-entry-link";
    link.rel = "noopener noreferrer";
    link.target = "_blank";
    link.href = onOpen;
    link.append(icon, details);
    link.append(action);
    row.append(link);
  }
  return row;
}

function guestFileUrl(share, path = "") {
  const url = new URL(
    `/api/guest/file/${encodeURIComponent(share.id)}`,
    window.location.origin,
  );
  if (path) url.searchParams.set("path", path);
  return url.toString();
}

function renderShares() {
  currentShare = null;
  currentPath = "";
  contentTitle.textContent = "File yang dibagikan";
  breadcrumbs.replaceChildren();
  breadcrumbs.classList.add("hidden");
  fileList.replaceChildren();
  viewError.textContent = "";
  viewError.classList.add("hidden");
  if (!currentGuest.shares.length) {
    const empty = document.createElement("p");
    empty.className = "empty";
    empty.textContent = "Belum ada file atau folder yang dibagikan kepada kamu.";
    fileList.append(empty);
    return;
  }
  currentGuest.shares.forEach((share) => {
    const row = createEntry(
      share.name,
      share.directory,
      share.directory ? "Folder • hanya lihat dan unduh" : "File • unduh",
      share.directory
        ? () => loadFolder(share, "")
        : guestFileUrl(share),
    );
    fileList.append(row);
  });
}

function renderBreadcrumbs(share, path) {
  breadcrumbs.replaceChildren();
  breadcrumbs.classList.remove("hidden");
  const root = document.createElement("button");
  root.type = "button";
  root.className = "crumb";
  root.textContent = share.name;
  root.addEventListener("click", () => loadFolder(share, ""));
  breadcrumbs.append(root);

  let partialPath = "";
  path.split("/").filter(Boolean).forEach((part) => {
    const separator = document.createElement("span");
    separator.textContent = "/";
    breadcrumbs.append(separator);
    partialPath = partialPath ? `${partialPath}/${part}` : part;
    const button = document.createElement("button");
    button.type = "button";
    button.className = "crumb";
    button.textContent = part;
    const targetPath = partialPath;
    button.addEventListener("click", () => loadFolder(share, targetPath));
    breadcrumbs.append(button);
  });
}

async function loadFolder(share, path) {
  currentShare = share;
  currentPath = path;
  contentTitle.textContent = "Memuat folder…";
  fileList.innerHTML = '<p class="empty">Memuat isi folder…</p>';
  viewError.textContent = "";
  viewError.classList.add("hidden");
  const url = new URL(
    `/api/guest/files/${encodeURIComponent(share.id)}`,
    window.location.origin,
  );
  if (path) url.searchParams.set("path", path);
  try {
    const payload = await requestJson(url);
    contentTitle.textContent = payload.name;
    renderBreadcrumbs(share, path);
    fileList.replaceChildren();
    if (!payload.items.length) {
      const empty = document.createElement("p");
      empty.className = "empty";
      empty.textContent = "Folder ini kosong.";
      fileList.append(empty);
      return;
    }
    payload.items.forEach((item) => {
      const row = createEntry(
        item.name,
        item.directory,
        item.directory ? "Folder" : formatSize(item.size),
        item.directory
          ? () => loadFolder(share, item.path)
          : guestFileUrl(share, item.path),
      );
      fileList.append(row);
    });
  } catch (error) {
    if (error.status === 401) {
      showLogin("Sesi tamu berakhir. Masukkan PIN kembali.");
      return;
    }
    fileList.replaceChildren();
    viewError.textContent = error.message || "Folder tidak dapat dimuat.";
    viewError.classList.remove("hidden");
  }
}

loginForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  loginError.textContent = "";
  loginError.classList.add("hidden");
  loginButton.disabled = true;
  try {
    await requestJson("/api/guest/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ pin: $("#guest-pin").value }),
    });
    const guest = await requestJson("/api/guest/session");
    showGuest(guest);
  } catch (error) {
    loginError.textContent = error.message || "PIN tamu tidak valid.";
    loginError.classList.remove("hidden");
  } finally {
    loginButton.disabled = false;
  }
});

$("#guest-logout").addEventListener("click", async () => {
  try {
    await requestJson("/api/guest/logout", { method: "POST" });
    showLogin();
  } catch (error) {
    viewError.textContent = error.message || "Sesi tamu tidak dapat diakhiri.";
    viewError.classList.remove("hidden");
  }
});

async function restoreGuestSession() {
  try {
    showGuest(await requestJson("/api/guest/session"));
  } catch (error) {
    if (error.status === 401) showLogin();
    else showLogin(error.message || "Server tidak dapat dihubungi.");
  }
}

async function updateDriveLink() {
  try {
    await requestJson("/api/session");
    driveLink.href = "/active";
  } catch (error) {
    if (error.status === 401) return;
    driveStatus.textContent = `Status sesi Drive tidak dapat diperiksa: ${error.message}`;
    driveStatus.classList.remove("hidden");
  }
}

updateDriveLink();
restoreGuestSession();
