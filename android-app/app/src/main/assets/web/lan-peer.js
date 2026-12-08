const $ = (selector) => document.querySelector(selector);
const tokenFromLink = location.hash.slice(1);
if (tokenFromLink) {
  sessionStorage.setItem("dulpansr-lan-token", tokenFromLink);
  history.replaceState(null, "", location.pathname);
}
const token = tokenFromLink || sessionStorage.getItem("dulpansr-lan-token") || "";
const peerStatus = $("#peer-status");
const peerContent = $("#peer-content");
const peerItems = $("#peer-items");
const uploadResults = $("#upload-results");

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

async function getSession() {
  const response = await fetch("/api/lan-transfer/session", {
    cache: "no-store",
    headers: { "X-Lan-Transfer-Token": token },
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.error || "Sesi transfer tidak tersedia.");
  return data;
}

function addDownloadForm(item, index) {
  const row = document.createElement("div");
  row.className = "lan-file-row";
  const name = document.createElement("span");
  name.className = "lan-file-name";
  name.textContent = item.name;
  const size = document.createElement("span");
  size.className = "lan-file-meta";
  size.textContent = formatSize(item.size);
  const form = document.createElement("form");
  form.method = "post";
  form.action = `/api/lan-transfer/download/${index}`;
  const hiddenToken = document.createElement("input");
  hiddenToken.type = "hidden";
  hiddenToken.name = "token";
  hiddenToken.value = token;
  const button = document.createElement("button");
  button.type = "submit";
  button.className = "lan-button lan-button-secondary";
  button.textContent = "Unduh";
  form.append(hiddenToken, button);
  row.append(name, size, form);
  peerItems.append(row);
}

function uploadFile(file) {
  return new Promise((resolve, reject) => {
    const result = document.createElement("div");
    result.className = "lan-upload-result";
    const label = document.createElement("span");
    label.textContent = `${file.name} — menunggu`;
    const progress = document.createElement("progress");
    progress.max = 100;
    progress.value = 0;
    result.append(label, progress);
    uploadResults.prepend(result);

    const request = new XMLHttpRequest();
    request.open("POST", "/api/lan-transfer/upload");
    request.timeout = 0;
    request.setRequestHeader("X-Lan-Transfer-Token", token);
    request.setRequestHeader("X-Lan-Transfer-Name", encodeURIComponent(file.name));
    request.setRequestHeader("Content-Type", file.type || "application/octet-stream");
    request.upload.addEventListener("progress", (event) => {
      if (event.lengthComputable) {
        progress.value = (event.loaded / event.total) * 100;
        label.textContent = `${file.name} — ${Math.round(progress.value)}%`;
      } else {
        label.textContent = `${file.name} — mengunggah ${formatSize(event.loaded)}`;
      }
    });
    request.addEventListener("load", () => {
      let data = {};
      try { data = JSON.parse(request.responseText); } catch {}
      if (request.status >= 200 && request.status < 300) {
        progress.value = 100;
        label.textContent = `${file.name} — selesai`;
        resolve(data);
      } else {
        result.classList.add("error");
        label.textContent = `${file.name} — ${data.error || `gagal (${request.status})`}`;
        reject(new Error(data.error || `Unggah gagal (${request.status}).`));
      }
    });
    request.addEventListener("error", () => {
      result.classList.add("error");
      label.textContent = `${file.name} — koneksi terputus`;
      reject(new Error(`Koneksi terputus saat mengunggah ${file.name}.`));
    });
    request.send(file);
    label.textContent = `${file.name} — mengunggah`;
  });
}

$("#peer-file-input").addEventListener("change", async (event) => {
  const files = [...event.target.files];
  for (const file of files) {
    try {
      await uploadFile(file);
    } catch (error) {
      peerStatus.textContent = error.message;
    }
  }
  event.target.value = "";
});

async function initializePeer() {
  if (!token) {
    peerStatus.textContent = "Tautan tidak memiliki token. Pindai QR yang baru dari perangkat server.";
    return;
  }
  try {
    const session = await getSession();
    peerContent.classList.remove("hidden");
    $("#peer-expiry").textContent = `Tautan berlaku sampai ${new Date(session.expiresAt).toLocaleString("id-ID")}.`;
    if (session.mode === "send") {
      $("#peer-description").textContent = "Pilih file di bawah untuk mengunduhnya ke perangkat ini.";
      (session.items || []).forEach(addDownloadForm);
      if (!session.items?.length) peerItems.textContent = "Tidak ada file yang tersedia.";
    } else {
      $("#peer-description").textContent = `Kirim file ke folder “${session.destinationName || "Penyimpanan"}” pada perangkat server.`;
      $("#receive-controls").classList.remove("hidden");
    }
    peerStatus.textContent = "Terhubung langsung melalui jaringan lokal.";
  } catch (error) {
    peerStatus.textContent = error.message;
    sessionStorage.removeItem("dulpansr-lan-token");
  }
}

initializePeer();
