const token = window.location.pathname.split("/")[2] || "";
const folderTitle = document.querySelector("#shared-folder-title");
const folderExpiry = document.querySelector("#shared-folder-expiry");
const breadcrumbs = document.querySelector("#shared-folder-breadcrumbs");
const folderList = document.querySelector("#shared-folder-list");
const folderError = document.querySelector("#shared-folder-error");
let currentPath = "";
let rootName = "";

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

function renderBreadcrumbs(path) {
  breadcrumbs.replaceChildren();
  const root = document.createElement("button");
  root.type = "button";
  root.className = "crumb";
  root.textContent = rootName;
  root.addEventListener("click", () => loadFolder(""));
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
    button.addEventListener("click", () => loadFolder(targetPath));
    breadcrumbs.append(button);
  });
}

function renderItems(items) {
  folderList.replaceChildren();
  if (!items.length) {
    const empty = document.createElement("p");
    empty.className = "empty";
    empty.textContent = "Folder ini kosong.";
    folderList.append(empty);
    return;
  }

  items.forEach((item) => {
    const row = document.createElement("div");
    row.className = "shared-folder-entry";
    const icon = document.createElement("span");
    icon.className = "shared-folder-icon";
    icon.setAttribute("aria-hidden", "true");
    icon.textContent = item.directory ? "📁" : "📄";
    const details = document.createElement("span");
    details.className = "shared-folder-entry-details";
    const name = document.createElement("strong");
    name.textContent = item.name;
    const meta = document.createElement("small");
    meta.textContent = item.directory ? "Folder" : formatSize(item.size);
    details.append(name, meta);

    if (item.directory) {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "shared-folder-entry-link";
      button.append(icon, details);
      button.addEventListener("click", () => loadFolder(item.path));
      row.append(button);
    } else {
      const link = document.createElement("a");
      const fileUrl = new URL(
        `/api/public-share/${encodeURIComponent(token)}/file`,
        window.location.origin,
      );
      fileUrl.searchParams.set("path", item.path);
      link.href = fileUrl.toString();
      link.target = "_blank";
      link.rel = "noopener noreferrer";
      link.className = "shared-folder-entry-link";
      link.append(icon, details);
      row.append(link);
    }
    folderList.append(row);
  });
}

async function loadFolder(path) {
  currentPath = path;
  folderError.textContent = "";
  folderError.classList.add("hidden");
  folderList.innerHTML = '<p class="empty">Memuat isi folder…</p>';
  const url = new URL(
    `/api/public-share/${encodeURIComponent(token)}/files`,
    window.location.origin,
  );
  if (currentPath) url.searchParams.set("path", currentPath);

  try {
    const response = await fetch(url, {
      cache: "no-store",
      credentials: "omit",
      headers: { Accept: "application/json" },
    });
    let payload;
    try {
      payload = await response.json();
    } catch {
      throw new Error("Respons server tidak dapat dibaca.");
    }
    if (!response.ok) throw new Error(payload.error || `Request gagal (${response.status}).`);

    rootName = payload.rootName;
    folderTitle.textContent = payload.name;
    const expiry = new Intl.DateTimeFormat("id-ID", {
      dateStyle: "medium",
      timeStyle: "short",
    }).format(new Date(payload.expiresAt));
    folderExpiry.textContent = `Hanya dapat dilihat. Tautan kedaluwarsa ${expiry}.`;
    renderBreadcrumbs(currentPath);
    renderItems(payload.items);
  } catch (error) {
    folderList.replaceChildren();
    folderError.textContent = error.message || "Folder tidak dapat dimuat.";
    folderError.classList.remove("hidden");
  }
}

loadFolder("");
