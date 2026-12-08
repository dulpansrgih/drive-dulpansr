const $ = (selector) => document.querySelector(selector);
const hostStatus = $("#host-status");
const hostError = $("#host-error");
const controls = $("#transfer-controls");
const loginRequired = $("#login-required");
const folderList = $("#folder-list");
const selectedPaths = new Set();
let currentPath = "";
let currentItems = [];
let mode = "send";
let sessionToken = "";
let qrObjectUrl = "";

async function requestJson(url, options = {}) {
  const response = await fetch(url, {
    cache: "no-store",
    credentials: "same-origin",
    ...options,
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const error = new Error(data.error || `Request gagal (${response.status}).`);
    error.status = response.status;
    throw error;
  }
  return data;
}

function showHostError(message) {
  hostError.textContent = message;
  hostError.classList.remove("hidden");
}

function formatSize(bytes) {
  if (!Number.isFinite(bytes) || bytes < 0) return "";
  if (bytes < 1024) return `${bytes} B`;
  const units = ["KB", "MB", "GB", "TB"];
  let value = bytes;
  let unit = -1;
  do {
    value /= 1024;
    unit += 1;
  } while (value >= 1024 && unit < units.length - 1);
  return `${value.toFixed(value >= 10 ? 0 : 1)} ${units[unit]}`;
}

function updateSelectionSummary() {
  const count = selectedPaths.size;
  $("#selection-summary").textContent = count
    ? `${count} file dipilih. Maksimal 20 file per QR.`
    : "Belum ada file dipilih.";
  $("#create-session").disabled = mode === "send" && count === 0;
  if (count > 20) $("#create-session").disabled = true;
}

function renderItems() {
  folderList.replaceChildren();
  if (!currentItems.length) {
    const empty = document.createElement("p");
    empty.className = "lan-selection";
    empty.textContent = "Folder ini kosong.";
    folderList.append(empty);
    return;
  }
  currentItems.forEach((item) => {
    const row = document.createElement("div");
    row.className = "lan-file-row";
    if (item.directory) {
      const open = document.createElement("button");
      open.className = "lan-folder-button lan-file-name";
      open.type = "button";
      open.textContent = `📁 ${item.name}`;
      open.addEventListener("click", () => loadFolder(item.path));
      row.append(open);
    } else {
      if (mode === "send") {
        const checkbox = document.createElement("input");
        checkbox.type = "checkbox";
        checkbox.checked = selectedPaths.has(item.path);
        checkbox.disabled = !checkbox.checked && selectedPaths.size >= 20;
        checkbox.setAttribute("aria-label", `Pilih ${item.name}`);
        checkbox.addEventListener("change", () => {
          if (checkbox.checked) selectedPaths.add(item.path);
          else selectedPaths.delete(item.path);
          updateSelectionSummary();
          renderItems();
        });
        row.append(checkbox);
      }
      const name = document.createElement("span");
      name.className = "lan-file-name";
      name.textContent = item.name;
      const size = document.createElement("span");
      size.className = "lan-file-meta";
      size.textContent = formatSize(item.size);
      row.append(name, size);
    }
    folderList.append(row);
  });
}

async function loadFolder(path) {
  folderList.textContent = "Memuat isi folder…";
  try {
    const data = await requestJson(`/api/files?path=${encodeURIComponent(path)}`);
    currentPath = data.path || "";
    currentItems = data.items || [];
    $("#folder-path").textContent = currentPath || "Penyimpanan";
    $("#folder-up").disabled = !currentPath;
    renderItems();
  } catch (error) {
    folderList.replaceChildren();
    showHostError(error.message);
  }
}

$("#folder-up").addEventListener("click", () => {
  const segments = currentPath.split("/").filter(Boolean);
  segments.pop();
  loadFolder(segments.join("/"));
});

function setMode(nextMode) {
  mode = nextMode;
  selectedPaths.clear();
  $("#mode-send").classList.toggle("active", mode === "send");
  $("#mode-receive").classList.toggle("active", mode === "receive");
  $("#mode-send").setAttribute("aria-pressed", String(mode === "send"));
  $("#mode-receive").setAttribute("aria-pressed", String(mode === "receive"));
  $("#mode-help").textContent = mode === "send"
    ? "Pilih satu atau beberapa file di penyimpanan Android."
    : "Buka folder yang akan menjadi tujuan file dari perangkat lain.";
  updateSelectionSummary();
  renderItems();
}

$("#mode-send").addEventListener("click", () => setMode("send"));
$("#mode-receive").addEventListener("click", () => setMode("receive"));

$("#create-session").addEventListener("click", async () => {
  hostError.classList.add("hidden");
  const button = $("#create-session");
  let createdToken = "";
  button.disabled = true;
  button.textContent = "Membuat QR…";
  try {
    if (sessionToken) {
      await requestJson("/api/lan-transfer/sessions", {
        method: "DELETE",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ token: sessionToken }),
      });
      sessionToken = "";
      $("#session-panel").classList.add("hidden");
    }
    const body = mode === "send"
      ? { mode, paths: [...selectedPaths] }
      : { mode, destination: currentPath };
    const session = await requestJson("/api/lan-transfer/sessions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body),
    });
    sessionToken = session.token;
    createdToken = sessionToken;
    const qrResponse = await fetch("/api/lan-transfer/qr", {
      method: "POST",
      cache: "no-store",
      credentials: "same-origin",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token: sessionToken }),
    });
    if (!qrResponse.ok) {
      const error = await qrResponse.json().catch(() => ({}));
      throw new Error(error.error || "QR tidak dapat dibuat.");
    }
    if (qrObjectUrl) URL.revokeObjectURL(qrObjectUrl);
    qrObjectUrl = URL.createObjectURL(await qrResponse.blob());
    $("#session-qr").src = qrObjectUrl;
    $("#session-url").value = session.url;
    $("#session-description").textContent = mode === "send"
      ? `${selectedPaths.size} file siap diunduh.`
      : `File akan disimpan ke folder “${currentPath || "Penyimpanan"}”.`;
    $("#session-expiry").textContent =
      `Berlaku sampai ${new Date(session.expiresAt).toLocaleString("id-ID")}.`;
    $("#session-panel").classList.remove("hidden");
    hostStatus.textContent = "QR siap. Pastikan perangkat lain terhubung ke Wi-Fi yang sama.";
  } catch (error) {
    if (createdToken) {
      try {
        await requestJson("/api/lan-transfer/sessions", {
          method: "DELETE",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ token: createdToken }),
        });
        sessionToken = "";
      } catch (revokeError) {
        console.error("Sesi QR yang tidak tampil gagal dibatalkan.", revokeError);
      }
    }
    showHostError(error.message);
  } finally {
    button.textContent = "Buat QR";
    updateSelectionSummary();
  }
});

$("#copy-session-url").addEventListener("click", async () => {
  try {
    await navigator.clipboard.writeText($("#session-url").value);
    $("#copy-session-url").textContent = "Tersalin";
    setTimeout(() => { $("#copy-session-url").textContent = "Salin"; }, 1600);
  } catch {
    $("#session-url").select();
    document.execCommand("copy");
  }
});

$("#revoke-session").addEventListener("click", async () => {
  if (!sessionToken) return;
  try {
    await requestJson("/api/lan-transfer/sessions", {
      method: "DELETE",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token: sessionToken }),
    });
    sessionToken = "";
    $("#session-panel").classList.add("hidden");
    hostStatus.textContent = "Sesi transfer dibatalkan.";
    if (qrObjectUrl) URL.revokeObjectURL(qrObjectUrl);
    qrObjectUrl = "";
  } catch (error) {
    showHostError(error.message);
  }
});

async function initialize() {
  try {
    const response = await fetch("/api/session", { cache: "no-store", credentials: "same-origin" });
    if (response.status === 401) {
      loginRequired.classList.remove("hidden");
      hostStatus.textContent = "Sesi Web UI belum masuk.";
      return;
    }
    if (!response.ok) throw new Error("Status server tidak dapat diperiksa.");
    controls.classList.remove("hidden");
    hostStatus.textContent = "Siap. Pilih arah transfer.";
    await loadFolder("");
    updateSelectionSummary();
  } catch (error) {
    hostStatus.textContent = error.message;
  }
}

initialize();
