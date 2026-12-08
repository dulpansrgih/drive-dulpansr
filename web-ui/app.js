const CHUNK_SIZE = 8 * 1024 * 1024;
const IMAGE_EXTENSIONS = new Set([
  "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "hif", "dng", "avif",
]);
const VIDEO_EXTENSIONS = new Set([
  "mp4", "mov", "m4v", "mkv", "avi", "3gp", "webm",
]);
const $ = (selector) => document.querySelector(selector);

const sessionLoading = $("#session-loading");
const loginView = $("#login-view");
const connectionView = $("#connection-view");
const filesView = $("#files-view");
const loginError = $("#login-error");
const fileError = $("#file-error");
const fileList = $("#file-list");
const searchInput = $("#search-input");
const searchToggle = $("#search-toggle");
const headerSearchPanel = $("#header-search-panel");
const accountMenu = $("#account-menu");
const accountMenuTrigger = $("#account-menu-trigger");
const accountMenuPopup = $("#account-menu-popup");
const viewSettingsToggle = $("#view-settings-toggle");
const viewSettingsPopup = $("#view-settings-popup");
const storageToggle = $("#storage-toggle");
const storageDetails = $("#storage-details");
const sortMenu = $("#sort-menu");
const sortLabel = $("#sort-label");
const sortDirectionToggle = $("#sort-direction-toggle");
const sortDirectionIcon = $("#sort-direction-icon");
const sortDirectionLabel = $("#sort-direction-label");
const sortOptions = [...document.querySelectorAll(".sort-option")];
const viewGridBtn = $("#view-grid");
const viewListBtn = $("#view-list");
const selectAllBtn = $("#select-all-btn");
const selectAllLabel = $("#select-all-label");
const cancelSelectionBtn = $("#cancel-selection-btn");
const selectionModeToggle = $("#selection-mode-toggle");
const selectionModeLabel = $("#selection-mode-label");
const batchBar = $("#batch-bar");
const batchCount = $("#batch-count");
const batchMove = $("#batch-move");
const batchCopy = $("#batch-copy");
const batchDownloadMenu = $("#batch-download-menu");
const batchDeleteMenu = $("#batch-delete-menu");
const batchDownloadFiles = $("#batch-download-files");
const batchDownloadZip = $("#batch-download-zip");
const uploadOverlay = $("#upload-overlay");
const shareDialog = $("#share-dialog");
const guestDialog = $("#guest-dialog");
const guestAccessDialog = $("#guest-access-dialog");
const shareDialogTitle = $("#share-dialog-title");
const shareDialogDescription = $("#share-dialog-description");
const shareLinkInput = $("#share-link-input");
const shareExpiryMessage = $("#share-expiry-message");
const shareDialogStatus = $("#share-dialog-status");
const guestList = $("#guest-list");
const guestDialogStatus = $("#guest-dialog-status");
const guestPinPanel = $("#guest-pin-panel");
const guestPinValue = $("#guest-pin-value");
const guestPinStatus = $("#guest-pin-status");
const guestAccessList = $("#guest-access-list");
const guestAccessStatus = $("#guest-access-status");
const guestAccessItem = $("#guest-access-item");
const uploadHeading = $("#upload-heading");
const uploadSubtitle = $("#upload-subtitle");
const uploadName = $("#upload-name");
const uploadBarFill = $("#upload-bar-fill");
const uploadBytes = $("#upload-bytes");
const uploadPercent = $("#upload-percent");
const retryConnection = $("#retry-connection");
const connectionStatus = $("#connection-status");
const moveDialog = $("#move-dialog");
const moveCount = $("#move-count");
const moveUpButton = $("#move-up");
const movePathLabel = $("#move-path");
const moveHint = $("#move-hint");
const moveError = $("#move-error");
const moveFolderList = $("#move-folder-list");
const confirmMoveButton = $("#confirm-move");
const closeMoveButton = $("#close-move");
const cancelMoveButton = $("#cancel-move");
const backDialog = $("#back-dialog");
const backError = $("#back-error");
const backLogoutButton = $("#back-logout");

let currentPath = sessionStorage.getItem("currentPath") || "";
let viewMode = localStorage.getItem("viewMode") || "grid";
const savedSort = parseSortPreference(localStorage.getItem("sortBy"));
let sortField = savedSort.field;
let sortDirection = savedSort.direction;
let allItems = [];
let isVirtualRoot = false;
let selectionMode = false;
let transferAction = "move";
let movePath = "";
let moveIsVirtualRoot = false;
let moveItems = [];
let movePending = false;
let driveHistoryReady = false;
let backLogoutPending = false;
const selectedPaths = new Set();
let previewUrl = null;
let previewItem = null;
let previewImage = null;
let previewRotation = 0;
let uploading = false;
let guestAccessPath = "";

function setAccountMenuOpen(open) {
  accountMenuPopup.classList.toggle("hidden", !open);
  accountMenu.classList.toggle("menu-open", open);
  accountMenuTrigger.setAttribute("aria-expanded", String(open));
  if (!open) {
    viewSettingsPopup.classList.add("hidden");
    viewSettingsToggle.setAttribute("aria-expanded", "false");
    storageDetails.classList.add("hidden");
    storageToggle.setAttribute("aria-expanded", "false");
  }
}

function isImageItem(item) {
  if (item.directory) return false;
  if (item.mimeType && item.mimeType.startsWith("image/")) return true;
  const ext = item.name.split(".").pop()?.toLowerCase() || "";
  return IMAGE_EXTENSIONS.has(ext);
}

function isVideoItem(item) {
  if (item.directory) return false;
  if (item.mimeType && item.mimeType.startsWith("video/")) return true;
  const ext = item.name.split(".").pop()?.toLowerCase() || "";
  return VIDEO_EXTENSIONS.has(ext);
}

function fileExtension(name) {
  const parts = name.split(".");
  return parts.length > 1 ? parts.pop().toUpperCase().slice(0, 5) : "";
}

function thumbUrl(item, size = 360) {
  return `/api/thumb?path=${encodeURIComponent(item.path)}&size=${size}`;
}

async function api(url, options = {}) {
  const headers = new Headers(options.headers || {});
  let response;
  try {
    response = await fetch(url, {
      ...options,
      headers,
      cache: "no-store",
      credentials: "same-origin",
    });
  } catch {
    showConnectionUnavailable();
    throw new Error("Tidak dapat terhubung ke server Dulpansr Drive.");
  }
  if (response.status === 401) {
    showLogin();
    throw new Error("Sesi berakhir atau kredensial tidak valid. Silakan masuk kembali.");
  }
  if (!response.ok) {
    if (response.status >= 500) showConnectionUnavailable();
    let message = `Request gagal (${response.status}).`;
    let payload = null;
    try {
      payload = await response.json();
      message = payload.error || message;
    } catch {}
    const error = new Error(message);
    error.status = response.status;
    error.payload = payload;
    throw error;
  }
  return response;
}

function showLogin() {
  if (backDialog.open) backDialog.close();
  if (window.location.pathname === "/active" || window.location.pathname === "/active/") {
    window.history.replaceState({ dulpansrLogin: true }, "", "/");
  }
  driveHistoryReady = false;
  currentPath = "";
  sessionStorage.removeItem("currentPath");
  sessionLoading.classList.add("hidden");
  connectionView.classList.add("hidden");
  loginView.classList.remove("hidden");
  filesView.classList.add("hidden");
  $("#account-actions").classList.add("hidden");
  setAccountMenuOpen(false);
  setHeaderSearchOpen(false);
  selectionMode = false;
  selectedPaths.clear();
  updateBatchBar();
}

function showFiles() {
  initializeDriveHistory();
  sessionLoading.classList.add("hidden");
  connectionView.classList.add("hidden");
  loginView.classList.add("hidden");
  filesView.classList.remove("hidden");
  $("#account-actions").classList.remove("hidden");
  updateViewButtons();
  updateSortUi();
  loadFiles().catch(showFileError);
  loadStorage();
}

function initializeDriveHistory() {
  if (driveHistoryReady) return;
  const state = window.history.state;
  if ((window.location.pathname === "/active" || window.location.pathname === "/active/") &&
      state?.dulpansrDrive === true) {
    currentPath = typeof state.path === "string" ? state.path : "";
    sessionStorage.setItem("currentPath", currentPath);
    if (state.kind === "root") {
      window.history.pushState(
        { dulpansrDrive: true, kind: "guard", path: "" },
        "",
        "/active",
      );
    }
    driveHistoryReady = true;
    return;
  }

  const initialPath = currentPath;
  window.history.replaceState(
    { dulpansrDrive: true, kind: "root", path: "" },
    "",
    "/active",
  );
  window.history.pushState(
    { dulpansrDrive: true, kind: "guard", path: "" },
    "",
    "/active",
  );
  let path = "";
  initialPath.split("/").filter(Boolean).forEach((part) => {
    path = path ? `${path}/${part}` : part;
    window.history.pushState(
      { dulpansrDrive: true, kind: "folder", path },
      "",
      "/active",
    );
  });
  driveHistoryReady = true;
}

function showConnectionUnavailable() {
  sessionLoading.classList.add("hidden");
  connectionView.classList.remove("hidden");
  loginView.classList.add("hidden");
  filesView.classList.add("hidden");
  $("#account-actions").classList.add("hidden");
  setAccountMenuOpen(false);
  setHeaderSearchOpen(false);
  if (moveDialog.open) moveDialog.close();
  selectionMode = false;
  selectedPaths.clear();
  updateBatchBar();
  uploadOverlay.classList.add("hidden");
  connectionStatus.textContent = navigator.onLine
    ? "Server tidak merespons."
    : "Tidak ada koneksi internet.";
}

function updateViewButtons() {
  viewGridBtn.classList.toggle("active", viewMode === "grid");
  viewListBtn.classList.toggle("active", viewMode === "list");
  fileList.className = viewMode === "grid" ? "file-grid" : "file-list";
}

function setHeaderSearchOpen(open) {
  headerSearchPanel.classList.toggle("hidden", !open);
  searchToggle.setAttribute("aria-expanded", String(open));
  if (open) searchInput.focus();
  else searchInput.blur();
}

function showFileError(error) {
  fileError.textContent = error.message || "Terjadi kesalahan.";
  fileError.classList.remove("hidden");
}

function clearFileError() {
  fileError.textContent = "";
  fileError.classList.add("hidden");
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

function escapeText(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character]);
}

function itemMenuMarkup(item, isProtected) {
  const primaryAction = item.directory
    ? '<button type="button" data-action="open">Buka</button>'
    : '<button type="button" data-action="preview">Lihat</button>';
  const shareAction = isProtected
    ? ""
    : '<button type="button" data-action="share">Share</button>';
  const guestAction = isProtected
    ? ""
    : '<button type="button" data-action="guest-share">Akses tamu</button>';
  const downloadAction = item.directory
    ? ""
    : '<button type="button" data-action="download">Unduh</button>';
  const manageActions = isProtected
    ? ""
    : '<button type="button" data-action="rename">Ganti Nama</button><button type="button" data-action="delete">Hapus</button>';
  const transferActions = isProtected
    ? ""
    : '<button type="button" data-action="move">Pindahkan</button><button type="button" data-action="copy">Salin</button>';
  const additionalActions = `${shareAction}${guestAction}${downloadAction}${transferActions}`;
  return `
    <details class="item-menu">
      <summary class="item-menu-trigger" aria-label="Aksi ${escapeText(item.name)}" title="Aksi">⋮</summary>
      <div class="item-menu-popup" role="group" aria-label="Aksi item">
        <div class="item-menu-group">${primaryAction}</div>
        ${additionalActions
          ? `<div class="item-menu-separator" role="separator"></div><div class="item-menu-group">${additionalActions}</div>`
          : ""}
        ${manageActions
          ? `<div class="item-menu-separator" role="separator"></div><div class="item-menu-group">${manageActions}</div>`
          : ""}
      </div>
    </details>`;
}

function updateBatchBar() {
  const selectableItems = getSelectableItems();
  const allVisibleSelected = selectableItems.length > 0 &&
    selectableItems.every((item) => selectedPaths.has(item.path));
  const selectedItems = getSelectedItems();
  const count = selectedItems.length;
  selectAllBtn.disabled = selectableItems.length === 0;
  selectAllLabel.textContent = allVisibleSelected ? "Batalkan semua" : "Pilih Semua";
  selectAllBtn.classList.toggle("hidden", !selectionMode);
  cancelSelectionBtn.classList.toggle("hidden", !selectionMode);
  selectionModeToggle.setAttribute("aria-pressed", String(selectionMode));
  selectionModeLabel.textContent = selectionMode ? "Batal pilih" : "Pilih";
  selectionModeToggle.classList.toggle("account-menu-item-active", selectionMode);

  if (!selectionMode || count === 0) {
    batchBar.classList.add("hidden");
    return;
  }

  const containsFolder = selectedItems.some((item) => item.directory);
  batchCount.textContent = `${count} item dipilih`;
  batchDownloadFiles.classList.toggle("hidden", containsFolder);
  batchBar.classList.remove("hidden");
}

function formatDate(epochMillis) {
  if (!epochMillis || epochMillis <= 0) return "";
  try {
    return new Intl.DateTimeFormat("id-ID", {
      day: "2-digit",
      month: "short",
      hour: "2-digit",
      minute: "2-digit",
    }).format(new Date(epochMillis));
  } catch {
    return "";
  }
}

function parseSortPreference(value) {
  const [field = "name", direction = "asc"] = (value || "name-asc").split("-");
  const validField = ["name", "modified", "size", "type"].includes(field) ? field : "name";
  return { field: validField, direction: direction === "desc" ? "desc" : "asc" };
}

function updateSortUi() {
  const labels = {
    name: "Nama",
    modified: "Tanggal diubah",
    size: "Ukuran",
    type: "Jenis file",
  };
  sortLabel.textContent = labels[sortField];
  sortDirectionIcon.style.transform = sortDirection === "asc" ? "" : "rotate(180deg)";
  sortDirectionLabel.textContent = sortDirection === "asc" ? "Naik" : "Turun";
  sortDirectionToggle.setAttribute(
    "aria-label",
    sortDirection === "asc" ? "Urutkan naik" : "Urutkan turun",
  );
  sortDirectionToggle.title = sortDirection === "asc" ? "Urutan naik" : "Urutan turun";
  sortOptions.forEach((option) => {
    const active = option.dataset.sortField === sortField;
    option.setAttribute("aria-checked", String(active));
    option.classList.toggle("active", active);
  });
}

function saveSortPreference() {
  localStorage.setItem("sortBy", `${sortField}-${sortDirection}`);
  updateSortUi();
}

function compareItems(a, b) {
  if (a.directory !== b.directory) return a.directory ? -1 : 1;
  let comparison = 0;
  switch (sortField) {
    case "modified":
      comparison = (a.modified || 0) - (b.modified || 0);
      break;
    case "size":
      comparison = (a.size || 0) - (b.size || 0);
      break;
    case "type": {
      const extA = fileExtension(a.name) || (a.mimeType || "");
      const extB = fileExtension(b.name) || (b.mimeType || "");
      comparison = extA.localeCompare(extB, "id");
      break;
    }
    case "name":
    default:
      comparison = a.name.localeCompare(b.name, "id", { sensitivity: "base" });
      break;
  }
  if (comparison !== 0) return sortDirection === "asc" ? comparison : -comparison;
  return a.name.localeCompare(b.name, "id", { sensitivity: "base" });
}

function getVisibleItems() {
  const query = searchInput.value.trim().toLowerCase();
  const filtered = query
    ? allItems.filter((item) => item.name.toLowerCase().includes(query))
    : [...allItems];
  return filtered.sort(compareItems);
}

function getSelectableItems(items = getVisibleItems()) {
  return items.filter((item) => !(Boolean(item.protectedRoot) || (isVirtualRoot && item.directory)));
}

function getSelectedItems() {
  return allItems.filter((item) => selectedPaths.has(item.path));
}

function toggleSelect(path, checked, container) {
  if (checked) selectedPaths.add(path);
  else selectedPaths.delete(path);
  const checkbox = container.querySelector(".select-check");
  if (checkbox) checkbox.checked = checked;
  container.classList.toggle("selected", checked);
  updateBatchBar();
}

function setSelectionMode(enabled) {
  if (selectionMode === enabled) return;
  selectionMode = enabled;
  if (!enabled) selectedPaths.clear();
  renderItems();
}

function renderBreadcrumbs() {
  const container = $("#breadcrumbs");
  container.replaceChildren();
  const parts = currentPath ? currentPath.split("/") : [];
  const root = document.createElement("button");
  root.type = "button";
  root.className = "crumb crumb-home";
  root.setAttribute("aria-label", "Kembali ke penyimpanan");
  root.title = "Penyimpanan";
  root.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m3 10 9-7 9 7"></path><path d="M5 9v11h14V9M9 20v-6h6v6"></path></svg>';
  root.onclick = () => navigate("");
  container.append(root);
  let path = "";
  parts.forEach((part) => {
    const separator = document.createElement("span");
    separator.textContent = "/";
    container.append(separator);
    path = path ? `${path}/${part}` : part;
    const targetPath = path;
    const button = document.createElement("button");
    button.type = "button";
    button.className = "crumb";
    button.textContent = part;
    button.onclick = () => navigate(targetPath);
    container.append(button);
  });
  container.scrollLeft = container.scrollWidth;
}

async function navigate(path) {
  if (uploading) return;
  if (driveHistoryReady && path !== currentPath) {
    window.history.pushState(
      { dulpansrDrive: true, kind: "folder", path },
      "",
      "/active",
    );
  }
  currentPath = path;
  sessionStorage.setItem("currentPath", path);
  searchInput.value = "";
  selectedPaths.clear();
  updateBatchBar();
  await loadFiles();
}

function restoreDrivePath(path) {
  const nextPath = typeof path === "string" ? path : "";
  if (nextPath === currentPath) return;
  currentPath = nextPath;
  sessionStorage.setItem("currentPath", nextPath);
  searchInput.value = "";
  selectedPaths.clear();
  updateBatchBar();
  loadFiles().catch(showFileError);
}

function showBackExitDialog() {
  if (!backDialog.open) {
    backError.textContent = "";
    backError.classList.add("hidden");
    backDialog.showModal();
  }
}

async function loadFiles() {
  clearFileError();
  renderBreadcrumbs();
  updateViewButtons();
  fileList.innerHTML = '<div class="empty">Memuat file…</div>';
  const data = await (await api(`/api/files?path=${encodeURIComponent(currentPath)}`)).json();
  allItems = data.items || [];
  isVirtualRoot = Boolean(data.isVirtualRoot);
  const newFolderButton = $("#new-folder");
  const uploadLabel = $("#upload-label");
  const uploadInput = $("#file-input");
  newFolderButton.disabled = isVirtualRoot;
  newFolderButton.classList.toggle("menu-action-unavailable", isVirtualRoot);
  newFolderButton.title = isVirtualRoot ? "Pilih memori terlebih dahulu." : "";
  uploadLabel.classList.toggle("menu-action-unavailable", isVirtualRoot);
  uploadLabel.setAttribute("aria-disabled", String(isVirtualRoot));
  uploadLabel.title = isVirtualRoot ? "Pilih memori terlebih dahulu." : "";
  uploadInput.disabled = isVirtualRoot;
  selectedPaths.clear();
  updateBatchBar();
  renderItems();
}

function renderItems() {
  updateViewButtons();
  updateBatchBar();
  fileList.replaceChildren();
  const items = getVisibleItems();
  const query = searchInput.value.trim();

  if (!items.length) {
    fileList.innerHTML = query
      ? '<div class="empty">Tidak ada file yang cocok dengan pencarian.</div>'
      : '<div class="empty">Folder ini belum memiliki file.</div>';
    return;
  }

  items.forEach((item) => {
    const isImg = isImageItem(item);
    const isVid = isVideoItem(item);
    const hasThumb = isImg || isVid;
    const icon = item.directory ? "📁" : (isImg ? "🖼️" : isVid ? "🎬" : "📄");
    const dateText = formatDate(item.modified);
    const details = item.directory
      ? (dateText ? `Folder • ${dateText}` : "Folder")
      : (dateText ? `${formatSize(item.size)} • ${dateText}` : formatSize(item.size));
    const ext = item.directory ? "" : fileExtension(item.name);
    const isProtected = Boolean(item.protectedRoot) || (isVirtualRoot && item.directory);
    const isSelected = !isProtected && selectedPaths.has(item.path);

    if (viewMode === "grid") {
      const card = document.createElement("article");
      card.className = `file-card${isSelected ? " selected" : ""}`;
      card.innerHTML = `
        ${selectionMode && !isProtected ? `<input class="select-check" type="checkbox" aria-label="Pilih ${escapeText(item.name)}" ${isSelected ? "checked" : ""}>` : ""}
        <div class="thumb-box">
          ${hasThumb
            ? `<img class="thumb-img" loading="lazy" src="${thumbUrl(item)}" alt="${escapeText(item.name)}">`
            : `<span class="thumb-badge">${icon}</span>`}
          ${isVid ? '<span class="play-pill">▶</span>' : ""}
          ${ext ? `<span class="ext-pill">${escapeText(ext)}</span>` : ""}
        </div>
        <div class="card-body">
          <div>
            <div class="file-name" title="${escapeText(item.name)}">${escapeText(item.name)}</div>
            <div class="file-meta">${details}</div>
          </div>
        </div>`;
        card.insertAdjacentHTML("beforeend", itemMenuMarkup(item, isProtected));

      if (hasThumb) {
        const img = card.querySelector(".thumb-img");
        img.addEventListener("error", () => {
          img.replaceWith(Object.assign(document.createElement("span"), {
            className: "thumb-badge",
            textContent: icon,
          }));
        }, { once: true });
      }
      bindFileDrag(card, item);
      card.querySelector(".select-check")?.addEventListener("change", (event) => {
        toggleSelect(item.path, event.target.checked, card);
      });
      card.querySelector(".thumb-box").addEventListener("click", () => {
        if (selectionMode && !isProtected) {
          toggleSelect(item.path, !selectedPaths.has(item.path), card);
          return;
        }
        if (item.directory) navigate(item.path);
        else preview(item);
      });
      bindItemActions(card, item);
      fileList.append(card);
    } else {
      const row = document.createElement("div");
      row.className = `file-row${selectionMode ? " selection-enabled" : ""}${isSelected ? " selected" : ""}`;
      row.innerHTML = `
        ${selectionMode && !isProtected
          ? `<input class="select-check" type="checkbox" aria-label="Pilih ${escapeText(item.name)}" ${isSelected ? "checked" : ""}>`
          : (selectionMode ? '<span class="selection-spacer"></span>' : "")}
        <div class="file-main">
          <div class="row-thumb">
            ${hasThumb ? `<img loading="lazy" src="${thumbUrl(item, 160)}" alt="">` : icon}
          </div>
          <div class="file-text">
            <div class="file-name">${escapeText(item.name)}</div>
            <div class="file-meta">${details}</div>
          </div>
        </div>
        ${itemMenuMarkup(item, isProtected)}`;
      if (hasThumb) {
        const img = row.querySelector("img");
        img.addEventListener("error", () => {
          img.parentElement.textContent = icon;
        }, { once: true });
      }
      bindFileDrag(row.querySelector(".file-main"), item);
      row.querySelector(".select-check")?.addEventListener("change", (event) => {
        toggleSelect(item.path, event.target.checked, row);
      });
      row.querySelector(".file-main").addEventListener("click", () => {
        if (selectionMode && !isProtected) {
          toggleSelect(item.path, !selectedPaths.has(item.path), row);
          return;
        }
        if (item.directory) navigate(item.path);
        else preview(item);
      });
      bindItemActions(row, item);
      fileList.append(row);
    }
  });
}

function bindItemActions(element, item) {
  const menu = element.querySelector(".item-menu");
  menu?.addEventListener("toggle", () => {
    element.classList.toggle("menu-open", menu.open);
    if (menu.open) {
      const popup = menu.querySelector(".item-menu-popup");
      menu.classList.toggle(
        "opens-up",
        menu.getBoundingClientRect().bottom + popup.offsetHeight > window.innerHeight - 8,
      );
    }
  });
  element.querySelector('[data-action="open"]')?.addEventListener("click", () => navigate(item.path));
  element.querySelector('[data-action="preview"]')?.addEventListener("click", () => preview(item));
  element.querySelector('[data-action="download"]')?.addEventListener("click", () => download(item));
  element.querySelector('[data-action="share"]')?.addEventListener("click", async () => {
    menu.open = false;
    try {
      await createShareLink(item);
    } catch (error) {
      showFileError(error);
    }
  });
  element.querySelector('[data-action="guest-share"]')?.addEventListener("click", () => {
    menu.open = false;
    openGuestAccessDialog(item);
  });
  element.querySelector('[data-action="move"]')?.addEventListener("click", () => openMoveDialog(item));
  element.querySelector('[data-action="copy"]')?.addEventListener("click", () => openMoveDialog(item, "copy"));
  element.querySelector('[data-action="rename"]')?.addEventListener("click", () => rename(item));
  element.querySelector('[data-action="delete"]')?.addEventListener("click", () => remove(item));
  element.querySelectorAll(".item-menu-popup [data-action]").forEach((button) => {
    button.addEventListener("click", () => { menu.open = false; });
  });
}

async function loadStorage() {
  try {
    const storage = await (await api("/api/storage")).json();
    const wrap = $("#storage-bar-wrap");
    const breakdown = $("#storage-breakdown");
    if (storage.availableBytes == null || !storage.totalBytes) {
      $("#storage-info").textContent = `${storage.name} • Informasi kapasitas tidak tersedia`;
      wrap.classList.add("hidden");
      breakdown.classList.add("hidden");
      breakdown.replaceChildren();
    } else {
      const used = Math.max(0, storage.totalBytes - storage.availableBytes);
      const pct = Math.min(100, Math.round((used / storage.totalBytes) * 100));
      const prefix = Array.isArray(storage.volumes) && storage.volumes.length > 1
        ? `Total Dibagikan (${storage.volumes.length} memori)`
        : storage.name;
      $("#storage-info").textContent = `${prefix} • Tersedia ${formatSize(storage.availableBytes)} dari ${formatSize(storage.totalBytes)} (${pct}% terpakai)`;
      $("#storage-bar-fill").style.width = `${pct}%`;
      wrap.classList.remove("hidden");

      const volumes = Array.isArray(storage.volumes) ? storage.volumes : [];
      if (volumes.length > 0) {
        breakdown.replaceChildren();
        volumes.forEach((vol) => {
          const vUsed = Math.max(0, vol.totalBytes - vol.availableBytes);
          const vPct = vol.totalBytes ? Math.min(100, Math.round((vUsed / vol.totalBytes) * 100)) : 0;
          const chip = document.createElement("div");
          chip.className = "storage-chip";
          chip.innerHTML = `
            <div class="storage-chip-head">
              <span>${escapeText(vol.name)}</span>
              <span>${vPct}%</span>
            </div>
            <div class="storage-chip-meta">Tersedia ${formatSize(vol.availableBytes)} / ${formatSize(vol.totalBytes)}</div>
            <div class="storage-chip-bar"><div class="storage-chip-fill" style="width:${vPct}%"></div></div>`;
          breakdown.append(chip);
        });
        breakdown.classList.remove("hidden");
      } else {
        breakdown.classList.add("hidden");
        breakdown.replaceChildren();
      }
    }
  } catch (error) {
    $("#storage-info").textContent = error.message;
  }
}

async function loadActivityLogs() {
  const output = $("#activity-log");
  output.textContent = "Memuat aktivitas…";
  try {
    const response = await api("/api/logs");
    const data = await response.json();
    output.textContent = data.logs || "Belum ada aktivitas atau keluaran dari server.";
  } catch (error) {
    output.textContent = `Gagal memuat aktivitas: ${error.message}`;
  }
}

function fitPreviewImage() {
  if (!previewImage?.naturalWidth || !previewImage.naturalHeight) return;
  const body = $("#preview-body");
  const maxWidth = Math.max(1, body.clientWidth - 48);
  const maxHeight = Math.max(1, body.clientHeight - 48);
  const quarterTurn = Math.abs(previewRotation) % 180 === 90;
  const rotatedWidth = quarterTurn ? previewImage.naturalHeight : previewImage.naturalWidth;
  const rotatedHeight = quarterTurn ? previewImage.naturalWidth : previewImage.naturalHeight;
  const scale = Math.min(1, maxWidth / rotatedWidth, maxHeight / rotatedHeight);
  previewImage.style.maxWidth = "none";
  previewImage.style.maxHeight = "none";
  previewImage.style.width = `${previewImage.naturalWidth * scale}px`;
  previewImage.style.height = `${previewImage.naturalHeight * scale}px`;
  previewImage.style.transform = `rotate(${previewRotation}deg)`;
}

function rotatePreview(degrees) {
  if (!previewImage) return;
  previewRotation = (previewRotation + degrees + 360) % 360;
  fitPreviewImage();
}

function preview(item) {
  const dialog = $("#preview-dialog");
  const body = $("#preview-body");
  previewItem = item;
  previewImage = null;
  previewRotation = 0;
  $("#preview-title").textContent = item.name;
  $("#preview-type").textContent = item.mimeType || fileExtension(item.name) || "File";
  const updated = formatDate(item.modified) || "Tidak tersedia";
  const size = Number.isFinite(item.size) ? formatSize(item.size) : "Ukuran tidak tersedia";
  $("#preview-meta").textContent = `Diperbarui ${updated} · ${size}`;
  $("#preview-action-menu").open = false;
  $("#preview-rotate-controls").classList.add("hidden");
  body.textContent = "Membuka pratinjau…";
  if (typeof dialog.showModal === "function") {
    dialog.classList.remove("preview-fallback-open");
    dialog.showModal();
  } else {
    dialog.classList.add("preview-fallback-open");
    dialog.setAttribute("open", "");
  }
  try {
    if (isVideoItem(item)) {
      const video = document.createElement("video");
      video.controls = true;
      video.playsInline = true;
      video.preload = "metadata";
      video.addEventListener("error", () => {
        if (previewItem === item && video.isConnected) {
          body.textContent = "Video tidak dapat diputar di browser ini. Format atau codec mungkin tidak didukung; coba buka di tab baru atau unduh file.";
        }
      }, { once: true });
      body.replaceChildren(video);
      video.src = `/api/file?path=${encodeURIComponent(item.path)}`;
      video.load();
      return;
    }
    if (isImageItem(item)) {
      if (item.size > 100 * 1024 * 1024) {
        throw new Error("Pratinjau gambar dibatasi di bawah 100 MiB. Unduh untuk membuka file.");
      }
      const image = document.createElement("img");
      image.alt = item.name;
      image.addEventListener("load", () => {
        if (previewItem !== item || !image.isConnected) return;
        previewImage = image;
        fitPreviewImage();
      });
      let thumbnailFallbackUsed = false;
      image.addEventListener("error", () => {
        if (previewItem !== item || !image.isConnected) return;
        if (!thumbnailFallbackUsed) {
          thumbnailFallbackUsed = true;
          image.src = thumbUrl(item, 1440);
          return;
        }
        previewImage = null;
        $("#preview-rotate-controls").classList.add("hidden");
        body.textContent = "Gambar tidak dapat dimuat. Periksa koneksi server atau buka file di tab baru.";
      });
      body.replaceChildren(image);
      previewImage = image;
      $("#preview-rotate-controls").classList.remove("hidden");
      image.src = `/api/file?path=${encodeURIComponent(item.path)}`;
      return;
    }
    const unavailable = document.createElement("div");
    unavailable.className = "preview-unavailable";
    unavailable.textContent = "📄 Jenis file ini tidak dapat dipratinjau di sini. Buka di tab baru atau gunakan menu unduh.";
    body.replaceChildren(unavailable);
  } catch (error) {
    body.textContent = error.message;
  }
}

window.addEventListener("resize", fitPreviewImage);

function fileDownloadUrl(item) {
  return `/api/file?path=${encodeURIComponent(item.path)}&download=1`;
}

async function createShareLink(item) {
  const response = await api("/api/share", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ path: item.path }),
  });
  const share = await response.json();
  if (typeof share.token !== "string" || !Number.isFinite(share.expiresAt)) {
    throw new Error("Server tidak mengembalikan tautan berbagi yang valid.");
  }
  shareDialogTitle.textContent = item.directory ? "Bagikan folder" : "Bagikan file";
  shareDialogDescription.textContent = item.name;
  shareLinkInput.value = new URL(
    `/share/${encodeURIComponent(share.token)}`,
    window.location.origin,
  ).toString();
  const expiration = new Intl.DateTimeFormat("id-ID", {
    hour: "2-digit",
    minute: "2-digit",
  }).format(new Date(share.expiresAt));
  shareExpiryMessage.textContent =
    `Siapa pun yang memiliki tautan dapat melihat ${item.directory ? "folder beserta isinya" : "file ini"} tanpa login. Tautan berakhir pukul ${expiration} (maksimal 1 jam).`;
  shareDialogStatus.textContent = "";
  shareDialog.showModal();
}

function renderGuestList(guests) {
  guestList.replaceChildren();
  if (!guests.length) {
    const empty = document.createElement("p");
    empty.className = "move-empty";
    empty.textContent = "Belum ada tamu. Buat PIN untuk mulai berbagi.";
    guestList.append(empty);
    return;
  }
  guests.forEach((guest) => {
    const row = document.createElement("div");
    row.className = "guest-row";
    const details = document.createElement("div");
    details.className = "guest-row-details";
    const name = document.createElement("strong");
    name.textContent = guest.name;
    const meta = document.createElement("small");
    meta.textContent = `${guest.shareCount} item dibagikan`;
    details.append(name, meta);
    const revoke = document.createElement("button");
    revoke.className = "button button-quiet guest-revoke";
    revoke.type = "button";
    revoke.textContent = "Cabut";
    revoke.addEventListener("click", async () => {
      if (!window.confirm(`Cabut akses tamu "${guest.name}"?`)) return;
      revoke.disabled = true;
      try {
        await api(`/api/guests/${encodeURIComponent(guest.id)}`, { method: "DELETE" });
        guestDialogStatus.textContent = `Akses ${guest.name} sudah dicabut.`;
        await loadGuestList();
      } catch (error) {
        guestDialogStatus.textContent = error.message || "Akses tamu tidak dapat dicabut.";
        revoke.disabled = false;
      }
    });
    row.append(details, revoke);
    guestList.append(row);
  });
}

async function loadGuestList() {
  guestDialogStatus.textContent = "Memuat daftar tamu…";
  guestList.replaceChildren();
  try {
    const response = await api("/api/guests");
    const payload = await response.json();
    renderGuestList(payload.guests || []);
    guestDialogStatus.textContent = "";
  } catch (error) {
    guestDialogStatus.textContent = error.message || "Daftar tamu tidak dapat dimuat.";
  }
}

function openGuestManager() {
  guestDialogStatus.textContent = "";
  guestPinPanel.classList.add("hidden");
  guestPinValue.value = "";
  guestPinStatus.textContent = "";
  guestDialog.showModal();
  loadGuestList();
}

async function openGuestAccessDialog(item) {
  guestAccessPath = item.path;
  guestAccessItem.textContent = item.name;
  guestAccessStatus.textContent = "Memuat tamu…";
  guestAccessList.replaceChildren();
  guestAccessDialog.showModal();
  try {
    const response = await api(`/api/guest-access?path=${encodeURIComponent(item.path)}`);
    const payload = await response.json();
    if (guestAccessPath !== item.path) return;
    guestAccessList.replaceChildren();
    if (!payload.guests.length) {
      const empty = document.createElement("p");
      empty.className = "move-empty";
      empty.textContent = "Buat PIN tamu dari menu ⋮ terlebih dahulu.";
      guestAccessList.append(empty);
      guestAccessStatus.textContent = "";
      return;
    }
    payload.guests.forEach((guest) => {
      const label = document.createElement("label");
      label.className = "guest-access-option";
      const checkbox = document.createElement("input");
      checkbox.type = "checkbox";
      checkbox.dataset.guestId = guest.id;
      checkbox.checked = Boolean(guest.shared);
      const name = document.createElement("span");
      name.textContent = guest.name;
      label.append(checkbox, name);
      guestAccessList.append(label);
    });
    guestAccessStatus.textContent = "";
  } catch (error) {
    guestAccessStatus.textContent = error.message || "Daftar tamu tidak dapat dimuat.";
  }
}

async function saveGuestAccess() {
  const guestIds = [...guestAccessList.querySelectorAll("input[type=checkbox]:checked")]
    .map((checkbox) => checkbox.dataset.guestId);
  const saveButton = $("#save-guest-access");
  saveButton.disabled = true;
  guestAccessStatus.textContent = "Menyimpan akses…";
  try {
    await api("/api/guest-access", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ path: guestAccessPath, guestIds }),
    });
    guestAccessStatus.textContent = "Akses tamu berhasil diperbarui.";
    await loadGuestList();
  } catch (error) {
    guestAccessStatus.textContent = error.message || "Akses tamu tidak dapat disimpan.";
  } finally {
    saveButton.disabled = false;
  }
}

async function copyShareLink() {
  if (window.isSecureContext && navigator.clipboard?.writeText) {
    try {
      await navigator.clipboard.writeText(shareLinkInput.value);
      return;
    } catch {}
  }
  shareLinkInput.focus();
  shareLinkInput.select();
  if (!document.execCommand("copy")) {
    throw new Error("Penyalinan otomatis gagal. Pilih tautan di atas untuk menyalinnya.");
  }
}

function bindFileDrag(element, item) {
  if (item.directory) return;
  element.draggable = true;
  element.addEventListener("dragstart", (event) => {
    const transfer = event.dataTransfer;
    if (!transfer) return;
    const fileName = item.name
      .replace(/[<>:"/\\|?*\u0000-\u001f]/g, "_")
      .replace(/[. ]+$/g, "") || "download";
    const mimeType = item.mimeType || "application/octet-stream";
    const url = new URL(fileDownloadUrl(item), window.location.origin).toString();
    transfer.effectAllowed = "copy";
    transfer.setData("DownloadURL", `${mimeType}:${fileName}:${url}`);
  });
}

function download(item) {
  const anchor = document.createElement("a");
  anchor.href = fileDownloadUrl(item);
  anchor.download = item.name;
  document.body.append(anchor);
  anchor.click();
  anchor.remove();
}

function downloadSelectedFiles() {
  const items = getSelectedItems();
  if (!items.length || items.some((item) => item.directory)) return;
  items.forEach(download);
}

function downloadZip(paths) {
  if (!paths.length) return;
  const url = new URL("/api/download-zip", window.location.origin);
  paths.forEach((path) => url.searchParams.append("path", path));
  const anchor = document.createElement("a");
  anchor.href = url.toString();
  anchor.download = "Dulpansr-Drive-files.zip";
  document.body.append(anchor);
  anchor.click();
  anchor.remove();
}

function downloadSelectedZip() {
  downloadZip([...selectedPaths]);
}

function askConfirm(title, message) {
  return new Promise((resolve) => {
    const dialog = $("#confirm-dialog");
    $("#confirm-title").textContent = title;
    $("#confirm-message").textContent = message;
    const okBtn = $("#confirm-ok");
    const cancelBtn = $("#confirm-cancel");
    function cleanup(result) {
      okBtn.removeEventListener("click", onOk);
      cancelBtn.removeEventListener("click", onCancel);
      dialog.removeEventListener("cancel", onCancel);
      dialog.close();
      resolve(result);
    }
    function onOk() { cleanup(true); }
    function onCancel() { cleanup(false); }
    okBtn.addEventListener("click", onOk);
    cancelBtn.addEventListener("click", onCancel);
    dialog.addEventListener("cancel", onCancel);
    dialog.showModal();
  });
}

function askInput(title, initialValue = "") {
  return new Promise((resolve) => {
    const dialog = $("#input-dialog");
    const form = $("#input-form");
    const input = $("#input-value");
    const cancelBtn = $("#input-cancel");
    $("#input-title").textContent = title;
    input.value = initialValue;
    function cleanup(result) {
      form.removeEventListener("submit", onSubmit);
      cancelBtn.removeEventListener("click", onCancel);
      dialog.removeEventListener("cancel", onCancel);
      dialog.close();
      resolve(result);
    }
    function onSubmit(event) {
      event.preventDefault();
      cleanup(input.value.trim());
    }
    function onCancel() { cleanup(null); }
    form.addEventListener("submit", onSubmit);
    cancelBtn.addEventListener("click", onCancel);
    dialog.addEventListener("cancel", onCancel);
    dialog.showModal();
    input.focus();
    input.select();
  });
}

async function remove(item) {
  const label = item.directory ? "folder" : "file";
  const ok = await askConfirm(
    `Hapus ${label}?`,
    `"${item.name}" akan dihapus permanen dari penyimpanan perangkat dan tidak dapat dikembalikan.`,
  );
  if (!ok) return;
  try {
    await api(`/api/file?path=${encodeURIComponent(item.path)}`, { method: "DELETE" });
    await loadFiles();
    loadStorage();
  } catch (error) { showFileError(error); }
}

async function removeSelected() {
  const count = selectedPaths.size;
  if (!count) return;
  const ok = await askConfirm(
    `Hapus ${count} item terpilih?`,
    `Sebanyak ${count} file/folder yang dipilih akan dihapus permanen dari penyimpanan perangkat dan tidak dapat dikembalikan.`,
  );
  if (!ok) return;
  try {
    for (const path of selectedPaths) {
      await api(`/api/file?path=${encodeURIComponent(path)}`, { method: "DELETE" });
    }
    await loadFiles();
    loadStorage();
  } catch (error) { showFileError(error); }
}

async function rename(item) {
  const name = await askInput("Ganti Nama", item.name);
  if (!name || name === item.name) return;
  try {
    await api("/api/rename", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ path: item.path, name }),
    });
    await loadFiles();
  } catch (error) { showFileError(error); }
}

function parentPath(path) {
  return path.split("/").slice(0, -1).join("/");
}

function isMoveDestinationValid(items) {
  if (moveIsVirtualRoot || items.length === 0) return false;
  const sameParent = items.every((item) => parentPath(item.path) === movePath);
  const insideSelectedFolder = items.some((item) =>
    item.directory && (movePath === item.path || movePath.startsWith(`${item.path}/`)),
  );
  return !sameParent && !insideSelectedFolder;
}

function updateMoveDialogState(items) {
  const sameParent = items.length > 0 && items.every((item) => parentPath(item.path) === movePath);
  const insideSelectedFolder = items.some((item) =>
    item.directory && (movePath === item.path || movePath.startsWith(`${item.path}/`)),
  );
  confirmMoveButton.disabled = !isMoveDestinationValid(items);
  if (moveIsVirtualRoot) {
    moveHint.textContent = "Pilih memori terlebih dahulu untuk menentukan folder tujuan.";
  } else if (insideSelectedFolder) {
    moveHint.textContent = transferAction === "copy"
      ? "Folder tidak dapat disalin ke dalam dirinya sendiri."
      : "Folder tidak dapat dipindahkan ke dalam dirinya sendiri.";
  } else if (sameParent) {
    moveHint.textContent = transferAction === "copy"
      ? "Item dengan nama yang sama sudah ada di lokasi ini."
      : "Pilih folder tujuan yang berbeda dari lokasi item saat ini.";
  } else {
    moveHint.textContent = `Tujuan: ${movePath ? `/${movePath}` : "penyimpanan utama"}.`;
  }
}

async function loadMoveFolders() {
  moveError.classList.add("hidden");
  movePathLabel.textContent = movePath || "Penyimpanan utama";
  moveUpButton.disabled = !movePath;
  moveFolderList.innerHTML = '<div class="move-loading">Memuat folder…</div>';
  try {
    const data = await (await api(`/api/files?path=${encodeURIComponent(movePath)}`)).json();
    moveIsVirtualRoot = Boolean(data.isVirtualRoot);
    movePathLabel.textContent = moveIsVirtualRoot
      ? "Pilih memori"
      : (movePath || "Penyimpanan utama");
    updateMoveDialogState(moveItems);
    moveFolderList.replaceChildren();
    const folders = (data.items || []).filter((item) => item.directory);
    if (!folders.length) {
      const empty = document.createElement("div");
      empty.className = "move-empty";
      empty.textContent = "Tidak ada subfolder di lokasi ini.";
      moveFolderList.append(empty);
      return;
    }

    folders.forEach((folder) => {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "move-folder-option";
      button.setAttribute("aria-label", `Buka folder ${folder.name}`);
      const icon = document.createElement("span");
      icon.className = "move-folder-icon";
      icon.textContent = "📁";
      const name = document.createElement("span");
      name.className = "move-folder-name";
      name.textContent = folder.name;
      const arrow = document.createElement("span");
      arrow.className = "move-folder-arrow";
      arrow.textContent = "›";
      button.append(icon, name, arrow);
      button.addEventListener("click", () => {
        movePath = folder.path;
        loadMoveFolders();
      });
      moveFolderList.append(button);
    });
  } catch (error) {
    moveFolderList.replaceChildren();
    moveError.textContent = error.message || "Daftar folder tujuan tidak dapat dimuat.";
    moveError.classList.remove("hidden");
    confirmMoveButton.disabled = true;
  }
}

async function openMoveDialog(item = null, action = "move") {
  const items = item ? [item] : getSelectedItems();
  if (!items.length || moveDialog.open) return;
  transferAction = action;
  moveItems = items;
  movePath = currentPath;
  moveIsVirtualRoot = isVirtualRoot;
  moveCount.textContent = items.length === 1 ? items[0].name : `${items.length} item dipilih`;
  $("#move-title").textContent = action === "copy" ? "Salin item" : "Pindahkan item";
  confirmMoveButton.textContent = action === "copy" ? "Salin ke sini" : "Pindahkan ke sini";
  moveDialog.showModal();
  await loadMoveFolders();
}

async function moveSelectedItems() {
  const items = moveItems;
  if (movePending || !isMoveDestinationValid(items)) return;
  const action = transferAction;
  const verb = action === "copy" ? "Menyalin" : "Memindahkan";
  const countKey = action === "copy" ? "copiedCount" : "movedCount";
  movePending = true;
  confirmMoveButton.disabled = true;
  closeMoveButton.disabled = true;
  cancelMoveButton.disabled = true;
  moveError.classList.add("hidden");
  confirmMoveButton.textContent = `${verb}…`;
  try {
    await api(action === "copy" ? "/api/copy" : "/api/move", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        paths: items.map((item) => item.path),
        destination: movePath,
      }),
    });
    moveDialog.close();
    if (selectionMode) setSelectionMode(false);
    else selectedPaths.clear();
    moveItems = [];
    await loadFiles();
    await loadStorage();
  } catch (error) {
    moveError.textContent = error.message || "Item tidak dapat dipindahkan.";
    moveError.classList.remove("hidden");
    if (Number(error.payload?.[countKey]) > 0) {
      await loadFiles().catch(showFileError);
      await loadStorage();
    }
  } finally {
    movePending = false;
    closeMoveButton.disabled = false;
    cancelMoveButton.disabled = false;
    confirmMoveButton.textContent = transferAction === "copy" ? "Salin ke sini" : "Pindahkan ke sini";
    if (moveDialog.open) updateMoveDialogState(moveItems);
  }
}

function showUploadOverlay(heading, subtitle, name = "Menunggu perangkat…") {
  uploadHeading.textContent = heading;
  uploadSubtitle.textContent = subtitle;
  uploadName.textContent = name;
  uploadOverlay.classList.remove("hidden");
}

function hideUploadOverlay() {
  uploadOverlay.classList.add("hidden");
}

function updateUploadProgress(file, uploaded, complete = false) {
  const transferred = Math.max(0, Math.min(file.size, uploaded));
  const percent = file.size
    ? Math.floor((transferred / file.size) * 100)
    : complete ? 100 : 0;
  uploadBarFill.style.width = `${percent}%`;
  uploadBytes.textContent = `${formatSize(transferred)} / ${formatSize(file.size)}`;
  uploadPercent.textContent = `${percent}%`;
}

let screenWakeLock = null;

async function acquireScreenWakeLock() {
  try {
    if ("wakeLock" in navigator && !screenWakeLock) {
      screenWakeLock = await navigator.wakeLock.request("screen");
      screenWakeLock.addEventListener("release", () => {
        screenWakeLock = null;
      });
    }
  } catch {}
}

function releaseScreenWakeLock() {
  try {
    screenWakeLock?.release();
  } catch {}
  screenWakeLock = null;
}

window.addEventListener("beforeunload", (event) => {
  if (uploading) {
    event.preventDefault();
    event.returnValue = "";
  }
});

document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "visible" && uploading) {
    acquireScreenWakeLock();
  }
});

async function uploadFiles(files) {
  if (!files.length) return;
  if (uploading) {
    showFileError(new Error("Upload sedang berlangsung."));
    return;
  }
  uploading = true;
  clearFileError();
  await acquireScreenWakeLock();
  showUploadOverlay("Sedang Mengunggah", `Memulai upload ${files.length} file…`, files[0].name);
  let completedCount = 0;
  let currentFileName = files[0].name;
  try {
    for (let i = 0; i < files.length; i += 1) {
      const file = files[i];
      currentFileName = file.name;
      uploadHeading.textContent = `Mengunggah ${i + 1} dari ${files.length}`;
      uploadSubtitle.textContent = "Layar dijaga tetap aktif. Harap tunggu…";
      await uploadFile(file);
      completedCount += 1;
    }
    uploadHeading.textContent = "Upload Selesai";
    uploadSubtitle.textContent = `${files.length} file berhasil disimpan.`;
    uploadBarFill.style.width = "100%";
    uploadPercent.textContent = "100%";
    await loadFiles();
    loadStorage();
  } catch (error) {
    const prefix = completedCount > 0
      ? `${completedCount} file berhasil disimpan. Gagal pada "${currentFileName}": `
      : `Gagal pada "${currentFileName}": `;
    showFileError(new Error(`${prefix}${error.message || "Terjadi kesalahan."}`));
    if (completedCount > 0) {
      loadFiles().catch(() => {});
      loadStorage();
    }
  } finally {
    uploading = false;
    $("#file-input").value = "";
    releaseScreenWakeLock();
    hideUploadOverlay();
  }
}

function uploadChunk(url, body, onProgress) {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open("POST", url, true);
    request.setRequestHeader("Content-Type", "application/octet-stream");
    request.upload.addEventListener("progress", (event) => {
      onProgress(Math.min(body.byteLength, event.loaded));
    });
    request.addEventListener("load", () => {
      if (request.status === 401) {
        showLogin();
        reject(new Error("Sesi berakhir atau kredensial tidak valid. Silakan masuk kembali."));
        return;
      }
      if (request.status < 200 || request.status >= 300) {
        let message = `Request gagal (${request.status}).`;
        try {
          message = JSON.parse(request.responseText).error || message;
        } catch {}
        reject(new Error(message));
        return;
      }
      resolve();
    });
    request.addEventListener("error", () => {
      reject(new Error("Koneksi terputus saat mengunggah."));
    });
    request.addEventListener("abort", () => {
      reject(new Error("Upload dibatalkan."));
    });
    request.send(body);
  });
}

async function uploadFile(file) {
  const uploadId = crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(16).slice(2)}`;
  const total = Math.max(1, Math.ceil(file.size / CHUNK_SIZE));
  const targetPath = currentPath ? `${currentPath}/${file.name}` : file.name;
  uploadName.textContent = file.name;
  updateUploadProgress(file, 0);

  for (let index = 0; index < total; index += 1) {
    const start = index * CHUNK_SIZE;
    const chunk = file.slice(start, Math.min(start + CHUNK_SIZE, file.size));
    let bodyBuffer = await chunk.arrayBuffer();
    const query = new URLSearchParams({
      uploadId, path: targetPath, index: String(index), total: String(total),
    });
    await uploadChunk(`/api/upload-chunk?${query}`, bodyBuffer, (chunkUploaded) => {
      updateUploadProgress(file, start + chunkUploaded);
    });
    bodyBuffer = null;
    updateUploadProgress(file, start + chunk.size);
  }
  updateUploadProgress(file, file.size, true);
}

$("#login-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  loginError.classList.add("hidden");
  const password = $("#password").value;
  const pin = $("#pin").value;
  try {
    const response = await fetch("/api/login", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ password, pin }),
      cache: "no-store",
      credentials: "same-origin",
    });
    if (!response.ok) {
      const body = await response.json().catch(() => ({}));
      throw new Error(body.error || "Password atau PIN tidak valid.");
    }
    $("#password").value = "";
    $("#pin").value = "";
    showFiles();
  } catch (error) {
    loginError.textContent = error.message;
    loginError.classList.remove("hidden");
  }
});

$("#logout").addEventListener("click", async () => {
  setAccountMenuOpen(false);
  try {
    const response = await fetch("/api/logout", {
      method: "POST",
      cache: "no-store",
      credentials: "same-origin",
    });
    if (!response.ok) throw new Error("Sesi tidak dapat diakhiri. Periksa koneksi lalu coba lagi.");
    currentPath = "";
    sessionStorage.removeItem("currentPath");
    showLogin();
  } catch (error) {
    showFileError(error);
  }
});

$("#new-folder").addEventListener("click", async () => {
  setAccountMenuOpen(false);
  const name = await askInput("Buat Folder Baru", "");
  if (!name) return;
  const path = currentPath ? `${currentPath}/${name}` : name;
  try {
    await api("/api/mkdir", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ path }),
    });
    await loadFiles();
  } catch (error) { showFileError(error); }
});

$("#activity-logs").addEventListener("click", () => {
  setAccountMenuOpen(false);
  const dialog = $("#activity-dialog");
  dialog.showModal();
  loadActivityLogs();
});
$("#refresh-activity").addEventListener("click", loadActivityLogs);
$("#close-activity").addEventListener("click", () => $("#activity-dialog").close());
closeMoveButton.addEventListener("click", () => moveDialog.close());
cancelMoveButton.addEventListener("click", () => moveDialog.close());
moveDialog.addEventListener("cancel", (event) => {
  if (movePending) event.preventDefault();
});
moveUpButton.addEventListener("click", () => {
  if (!movePath) return;
  movePath = parentPath(movePath);
  loadMoveFolders();
});
confirmMoveButton.addEventListener("click", moveSelectedItems);

$("#file-input").addEventListener("change", async (event) => {
  setAccountMenuOpen(false);
  const files = [...event.target.files];
  if (!files.length) {
    if (!uploading) hideUploadOverlay();
    return;
  }
  await uploadFiles(files);
});

$("#close-share").addEventListener("click", () => shareDialog.close());
$("#copy-share-link").addEventListener("click", async () => {
  try {
    await copyShareLink();
    shareDialogStatus.textContent = "Tautan berhasil disalin.";
  } catch (error) {
    shareDialogStatus.textContent = error.message || "Tautan tidak dapat disalin.";
    shareLinkInput.focus();
    shareLinkInput.select();
  }
});

$("#manage-guests").addEventListener("click", () => {
  setAccountMenuOpen(false);
  openGuestManager();
});
$("#close-guests").addEventListener("click", () => guestDialog.close());
guestDialog.addEventListener("close", () => {
  guestPinPanel.classList.add("hidden");
  guestPinValue.value = "";
});
$("#guest-create-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const createButton = $("#create-guest");
  createButton.disabled = true;
  guestDialogStatus.textContent = "Membuat PIN tamu…";
  guestPinPanel.classList.add("hidden");
  try {
    const response = await api("/api/guests", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ name: $("#guest-name").value }),
    });
    const guest = await response.json();
    guestPinValue.value = guest.pin;
    guestPinPanel.classList.remove("hidden");
    guestPinStatus.textContent = "";
    $("#guest-name").value = "";
    guestDialogStatus.textContent = "";
    await loadGuestList();
  } catch (error) {
    guestDialogStatus.textContent = error.message || "PIN tamu tidak dapat dibuat.";
  } finally {
    createButton.disabled = false;
  }
});
$("#copy-guest-pin").addEventListener("click", async () => {
  try {
    if (window.isSecureContext && navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(guestPinValue.value);
    } else {
      guestPinValue.focus();
      guestPinValue.select();
      if (!document.execCommand("copy")) throw new Error("Salin PIN secara manual.");
    }
    guestPinStatus.textContent = "PIN berhasil disalin.";
  } catch (error) {
    guestPinStatus.textContent = error.message || "PIN tidak dapat disalin.";
    guestPinValue.focus();
    guestPinValue.select();
  }
});
$("#close-guest-access").addEventListener("click", () => guestAccessDialog.close());
$("#save-guest-access").addEventListener("click", saveGuestAccess);

const dropOverlay = $("#drop-overlay");
let dropOverlayTimer;

function hideDropOverlay() {
  clearTimeout(dropOverlayTimer);
  dropOverlay.classList.add("hidden");
}

function hasExternalFiles(event) {
  const transfer = event.dataTransfer;
  return Array.from(transfer?.types || []).includes("Files") || Boolean(transfer?.files?.length);
}

document.addEventListener("dragover", (event) => {
  if (!hasExternalFiles(event)) return;
  event.preventDefault();
  const canUpload = !filesView.classList.contains("hidden") && !uploading && !isVirtualRoot;
  event.dataTransfer.dropEffect = canUpload ? "copy" : "none";
  if (!filesView.classList.contains("hidden") && !uploading && !isVirtualRoot) {
    dropOverlay.classList.remove("hidden");
    clearTimeout(dropOverlayTimer);
    dropOverlayTimer = setTimeout(hideDropOverlay, 180);
  }
});

document.addEventListener("drop", async (event) => {
  if (!hasExternalFiles(event)) return;
  event.preventDefault();
  hideDropOverlay();
  if (filesView.classList.contains("hidden")) return;
  if (isVirtualRoot) {
    showFileError(new Error("Pilih memori terlebih dahulu sebelum mengunggah."));
    return;
  }
  await uploadFiles([...(event.dataTransfer?.files || [])]);
});

selectAllBtn.addEventListener("click", () => {
  const selectable = getSelectableItems();
  const allSelected = selectable.length > 0 && selectable.every((item) => selectedPaths.has(item.path));
  if (allSelected) {
    selectable.forEach((item) => selectedPaths.delete(item.path));
  } else {
    selectable.forEach((item) => selectedPaths.add(item.path));
  }
  renderItems();
});

selectionModeToggle.addEventListener("click", () => {
  setSelectionMode(!selectionMode);
  setAccountMenuOpen(false);
});
cancelSelectionBtn.addEventListener("click", () => setSelectionMode(false));

batchMove.addEventListener("click", () => {
  batchDownloadMenu.open = false;
  openMoveDialog();
});
batchCopy.addEventListener("click", () => {
  batchDownloadMenu.open = false;
  openMoveDialog(null, "copy");
});
batchDownloadFiles.addEventListener("click", () => {
  batchDownloadMenu.open = false;
  downloadSelectedFiles();
});
batchDownloadZip.addEventListener("click", () => {
  batchDownloadMenu.open = false;
  downloadSelectedZip();
});
$("#batch-delete").addEventListener("click", () => {
  batchDeleteMenu.open = false;
  removeSelected();
});

searchInput.addEventListener("input", renderItems);
searchInput.addEventListener("keydown", (event) => {
  if (event.key === "Escape") {
    searchInput.value = "";
    renderItems();
    setHeaderSearchOpen(false);
  }
});
searchToggle.addEventListener("click", () => {
  setAccountMenuOpen(false);
  setHeaderSearchOpen(headerSearchPanel.classList.contains("hidden"));
});
accountMenu.addEventListener("click", () => setHeaderSearchOpen(false));
accountMenuTrigger.addEventListener("click", (event) => {
  event.stopPropagation();
  setHeaderSearchOpen(false);
  setAccountMenuOpen(accountMenuPopup.classList.contains("hidden"));
});
viewSettingsToggle.addEventListener("click", () => {
  const open = viewSettingsPopup.classList.contains("hidden");
  viewSettingsPopup.classList.toggle("hidden", !open);
  viewSettingsToggle.setAttribute("aria-expanded", String(open));
});
storageToggle.addEventListener("click", () => {
  const open = storageDetails.classList.contains("hidden");
  storageDetails.classList.toggle("hidden", !open);
  storageToggle.setAttribute("aria-expanded", String(open));
});
sortOptions.forEach((option) => {
  option.addEventListener("click", () => {
    sortField = option.dataset.sortField;
    saveSortPreference();
    sortMenu.open = false;
    renderItems();
  });
});
sortDirectionToggle.addEventListener("click", () => {
  sortDirection = sortDirection === "asc" ? "desc" : "asc";
  saveSortPreference();
  renderItems();
});
document.addEventListener("click", (event) => {
  const eventTarget = event.target;
  const target = eventTarget instanceof Element
    ? eventTarget
    : eventTarget instanceof Node
      ? eventTarget.parentElement
      : null;
  const activeItemMenu = target?.closest(".item-menu");
  document.querySelectorAll(".item-menu[open]").forEach((menu) => {
    if (menu !== activeItemMenu) menu.open = false;
  });
  if (!target?.closest("#batch-download-menu")) batchDownloadMenu.open = false;
  if (!target?.closest("#batch-delete-menu")) batchDeleteMenu.open = false;
  if (!target?.closest("#account-menu")) setAccountMenuOpen(false);
  if (!target?.closest("#sort-menu")) sortMenu.open = false;
  if (!target?.closest("#preview-action-menu")) $("#preview-action-menu").open = false;
  if (!target?.closest("#account-actions")) setHeaderSearchOpen(false);
});
viewGridBtn.addEventListener("click", () => {
  viewMode = "grid";
  localStorage.setItem("viewMode", viewMode);
  renderItems();
  setAccountMenuOpen(false);
});
viewListBtn.addEventListener("click", () => {
  viewMode = "list";
  localStorage.setItem("viewMode", viewMode);
  renderItems();
  setAccountMenuOpen(false);
});

window.addEventListener("popstate", (event) => {
  if (!driveHistoryReady) {
    if (window.location.pathname === "/active" || window.location.pathname === "/active/") {
      window.history.replaceState({ dulpansrLogin: true }, "", "/");
    }
    return;
  }
  const state = event.state;
  if (backDialog.open) {
    window.history.pushState(
      { dulpansrDrive: true, kind: "guard", path: currentPath },
      "",
      "/active",
    );
    backDialog.close();
    return;
  }
  if (state?.dulpansrDrive === true) {
    if (state.kind === "root" && currentPath === "") {
      window.history.pushState(
        { dulpansrDrive: true, kind: "guard", path: "" },
        "",
        "/active",
      );
      showBackExitDialog();
      return;
    }
    restoreDrivePath(state.path);
    return;
  }

  window.history.pushState(
    { dulpansrDrive: true, kind: "guard", path: currentPath },
    "",
    "/active",
  );
  showBackExitDialog();
});

$("#back-stay").addEventListener("click", () => backDialog.close());
backLogoutButton.addEventListener("click", async () => {
  if (backLogoutPending) return;
  backLogoutPending = true;
  backLogoutButton.disabled = true;
  backError.classList.add("hidden");
  try {
    const response = await fetch("/api/logout", {
      method: "POST",
      cache: "no-store",
      credentials: "same-origin",
    });
    if (!response.ok) throw new Error("Sesi tidak dapat diakhiri. Periksa koneksi lalu coba lagi.");
    backDialog.close();
    showLogin();
  } catch (error) {
    backError.textContent = error.message || "Sesi tidak dapat diakhiri.";
    backError.classList.remove("hidden");
  } finally {
    backLogoutPending = false;
    backLogoutButton.disabled = false;
  }
});

$("#preview-rotate-left").addEventListener("click", () => rotatePreview(-90));
$("#preview-rotate-right").addEventListener("click", () => rotatePreview(90));
$("#preview-open-view").addEventListener("click", () => {
  if (!previewItem) return;
  const url = `/api/file?path=${encodeURIComponent(previewItem.path)}`;
  window.open(url, "_blank", "noopener,noreferrer");
});
document.querySelectorAll("[data-preview-action]").forEach((button) => {
  button.addEventListener("click", () => {
    const item = previewItem;
    const action = button.dataset.previewAction;
    $("#preview-action-menu").open = false;
    if (!item) return;
    if (action === "move" || action === "copy") {
      closePreview();
      openMoveDialog(item, action);
    } else if (action === "download") {
      download(item);
    } else if (action === "zip") {
      downloadZip([item.path]);
    }
  });
});

function closePreview() {
  const dialog = $("#preview-dialog");
  if (typeof dialog.close === "function" && dialog.open) {
    dialog.close();
  } else {
    dialog.removeAttribute("open");
    dialog.classList.remove("preview-fallback-open");
    $("#preview-body").replaceChildren();
    $("#preview-meta").textContent = "";
    $("#preview-type").textContent = "";
    $("#preview-rotate-controls").classList.add("hidden");
    $("#preview-action-menu").open = false;
    previewItem = null;
    previewImage = null;
    previewRotation = 0;
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    previewUrl = null;
  }
}

$("#close-preview").addEventListener("click", () => {
  closePreview();
});
$("#preview-dialog").addEventListener("close", () => {
  $("#preview-dialog").classList.remove("preview-fallback-open");
  $("#preview-body").replaceChildren();
  $("#preview-meta").textContent = "";
  $("#preview-type").textContent = "";
  $("#preview-rotate-controls").classList.add("hidden");
  $("#preview-action-menu").open = false;
  if (previewUrl) URL.revokeObjectURL(previewUrl);
  previewUrl = null;
  previewItem = null;
  previewImage = null;
  previewRotation = 0;
});

async function checkSession() {
  connectionView.classList.add("hidden");
  sessionLoading.classList.remove("hidden");
  connectionStatus.textContent = "Memeriksa koneksi server…";
  retryConnection.disabled = true;
  try {
    const response = await fetch("/api/session", {
      cache: "no-store",
      credentials: "same-origin",
    });
    if (response.ok && response.headers.get("content-type")?.includes("application/json")) showFiles();
    else if (response.status === 401) showLogin();
    else showConnectionUnavailable();
  } catch {
    showConnectionUnavailable();
  } finally {
    retryConnection.disabled = false;
  }
}

retryConnection.addEventListener("click", checkSession);
window.addEventListener("offline", showConnectionUnavailable);
window.addEventListener("online", () => {
  if (!connectionView.classList.contains("hidden")) checkSession();
});

if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("/service-worker.js").catch((error) => {
    console.error("Pendaftaran offline fallback gagal.", error);
  });
}

let deferredInstallPrompt = null;
const pwaInstallButton = $("#pwa-install-button");

window.addEventListener("beforeinstallprompt", (event) => {
  event.preventDefault();
  deferredInstallPrompt = event;
  pwaInstallButton?.classList.remove("hidden");
});

pwaInstallButton?.addEventListener("click", async () => {
  if (!deferredInstallPrompt) return;
  const prompt = deferredInstallPrompt;
  deferredInstallPrompt = null;
  setAccountMenuOpen(false);
  pwaInstallButton.classList.add("hidden");
  try {
    await prompt.prompt();
    await prompt.userChoice;
  } catch (error) {
    console.error("Prompt pemasangan PWA gagal ditampilkan.", error);
  }
});

window.addEventListener("appinstalled", () => {
  deferredInstallPrompt = null;
  pwaInstallButton?.classList.add("hidden");
});

checkSession();
