package com.jerryteam.lanbridge.engine

import android.content.Context
import com.jerryteam.lanbridge.R

object LanBridgeWebPage {

    fun render(context: Context, pinRequired: Boolean): String {
        val title = LanBridgeUtils.escapeHtml(context.getString(R.string.lanbridge_app_name))
        val subtitle = LanBridgeUtils.escapeHtml(context.getString(R.string.web_subtitle))
        val pinPrompt = LanBridgeUtils.escapeHtml(context.getString(R.string.web_pin_prompt))
        val pinPlaceholder = LanBridgeUtils.escapeHtml(context.getString(R.string.web_pin_placeholder))
        val pinUnlock = LanBridgeUtils.escapeHtml(context.getString(R.string.web_pin_unlock))
        val pinInvalid = LanBridgeUtils.escapeJson(context.getString(R.string.web_pin_invalid))

        val textTitle = LanBridgeUtils.escapeHtml(context.getString(R.string.web_text_title))
        val textPlaceholder = LanBridgeUtils.escapeHtml(context.getString(R.string.web_text_placeholder))
        val textSend = LanBridgeUtils.escapeHtml(context.getString(R.string.web_text_send))
        val textRefresh = LanBridgeUtils.escapeHtml(context.getString(R.string.web_text_refresh))
        val textCopy = LanBridgeUtils.escapeHtml(context.getString(R.string.web_text_copy))
        val textSaved = LanBridgeUtils.escapeJson(context.getString(R.string.web_text_saved))
        val textCopied = LanBridgeUtils.escapeJson(context.getString(R.string.web_text_copied))

        val uploadTitle = LanBridgeUtils.escapeHtml(context.getString(R.string.web_upload_title))
        val uploadDropHint = LanBridgeUtils.escapeHtml(context.getString(R.string.web_upload_drop_hint))
        val uploadChoose = LanBridgeUtils.escapeHtml(context.getString(R.string.web_upload_choose))
        val uploadUploading = LanBridgeUtils.escapeJson(context.getString(R.string.web_upload_uploading))
        val uploadDone = LanBridgeUtils.escapeJson(context.getString(R.string.web_upload_done))
        val uploadFailed = LanBridgeUtils.escapeJson(context.getString(R.string.web_upload_failed))

        val filesTitle = LanBridgeUtils.escapeHtml(context.getString(R.string.web_files_title))
        val filesEmpty = LanBridgeUtils.escapeJson(context.getString(R.string.web_files_empty))
        val filesDownload = LanBridgeUtils.escapeJson(context.getString(R.string.web_files_download))
        val filesDelete = LanBridgeUtils.escapeJson(context.getString(R.string.web_files_delete))
        val lanNotice = LanBridgeUtils.escapeHtml(context.getString(R.string.web_lan_notice))
        val connLost = LanBridgeUtils.escapeJson(context.getString(R.string.web_connection_lost))

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>$title</title>
<style>
  :root {
    --bg: #f1f5f9;
    --card: #ffffff;
    --text: #0f172a;
    --muted: #475569;
    --primary: #0369a1;
    --primary-hover: #0284c7;
    --danger: #dc2626;
    --border: #cbd5e1;
    --accent-bg: #e0f2fe;
  }
  * { box-sizing: border-box; }
  body {
    margin: 0;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg);
    color: var(--text);
    line-height: 1.5;
  }
  .container {
    max-width: 780px;
    margin: 0 auto;
    padding: 20px 16px 40px;
  }
  header {
    margin-bottom: 18px;
  }
  header h1 {
    margin: 0;
    font-size: 1.6rem;
    color: var(--primary);
  }
  header p {
    margin: 4px 0 0;
    color: var(--muted);
    font-size: 0.92rem;
  }
  .notice {
    background: var(--accent-bg);
    color: #0c4a6e;
    border-radius: 10px;
    padding: 10px 14px;
    font-size: 0.85rem;
    margin-bottom: 16px;
  }
  .card {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: 14px;
    padding: 18px;
    margin-bottom: 16px;
    box-shadow: 0 2px 6px rgba(15, 23, 42, 0.04);
  }
  .card h2 {
    margin: 0 0 12px;
    font-size: 1.08rem;
  }
  textarea {
    width: 100%;
    min-height: 120px;
    padding: 10px 12px;
    border: 1px solid var(--border);
    border-radius: 10px;
    font-size: 0.95rem;
    font-family: inherit;
    resize: vertical;
  }
  input[type="password"], input[type="text"] {
    padding: 10px 12px;
    border: 1px solid var(--border);
    border-radius: 10px;
    font-size: 1rem;
  }
  .row {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin-top: 10px;
    align-items: center;
  }
  button, .btn {
    display: inline-block;
    border: none;
    border-radius: 10px;
    padding: 9px 15px;
    font-size: 0.9rem;
    font-weight: 600;
    cursor: pointer;
    text-decoration: none;
    background: var(--primary);
    color: #fff;
  }
  button:hover, .btn:hover { background: var(--primary-hover); }
  button.secondary {
    background: #e2e8f0;
    color: var(--text);
  }
  button.secondary:hover { background: #cbd5e1; }
  button.danger {
    background: #fee2e2;
    color: var(--danger);
  }
  button.danger:hover { background: #fecaca; }
  .status {
    font-size: 0.85rem;
    color: var(--muted);
    margin-left: 6px;
  }
  .dropzone {
    border: 2px dashed var(--border);
    border-radius: 12px;
    padding: 24px 16px;
    text-align: center;
    background: #f8fafc;
    cursor: pointer;
    transition: border-color 0.15s, background 0.15s;
  }
  .dropzone.dragover {
    border-color: var(--primary);
    background: var(--accent-bg);
  }
  progress {
    width: 100%;
    height: 10px;
    margin-top: 10px;
    display: none;
  }
  .file-list {
    list-style: none;
    padding: 0;
    margin: 0;
  }
  .file-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    gap: 12px;
    padding: 10px 0;
    border-bottom: 1px solid #e2e8f0;
  }
  .file-item:last-child { border-bottom: none; }
  .file-meta {
    min-width: 0;
    flex: 1;
  }
  .file-name {
    font-weight: 600;
    word-break: break-all;
  }
  .file-size {
    font-size: 0.82rem;
    color: var(--muted);
  }
  .file-actions {
    display: flex;
    gap: 6px;
    flex-shrink: 0;
  }
  .hidden { display: none; }
  .error-text { color: var(--danger); font-size: 0.88rem; margin-top: 8px; }
</style>
</head>
<body>
<div class="container">
  <header>
    <h1>$title</h1>
    <p>$subtitle</p>
  </header>

  <div class="notice">$lanNotice</div>

  <div id="pinCard" class="card ${if (pinRequired) "" else "hidden"}">
    <h2>$pinPrompt</h2>
    <div class="row">
      <input id="pinInput" type="password" inputmode="numeric" maxlength="4" placeholder="$pinPlaceholder" autocomplete="off">
      <button id="pinBtn" type="button">$pinUnlock</button>
    </div>
    <div id="pinError" class="error-text hidden"></div>
  </div>

  <div id="mainApp" class="${if (pinRequired) "hidden" else ""}">
    <section class="card">
      <h2>$textTitle</h2>
      <textarea id="textBoard" placeholder="$textPlaceholder"></textarea>
      <div class="row">
        <button id="sendTextBtn" type="button">$textSend</button>
        <button id="refreshTextBtn" class="secondary" type="button">$textRefresh</button>
        <button id="copyTextBtn" class="secondary" type="button">$textCopy</button>
        <span id="textStatus" class="status"></span>
      </div>
    </section>

    <section class="card">
      <h2>$uploadTitle</h2>
      <div id="dropzone" class="dropzone">
        <p style="margin:0 0 10px;">$uploadDropHint</p>
        <button id="chooseBtn" type="button">$uploadChoose</button>
        <input id="fileInput" type="file" multiple class="hidden">
      </div>
      <progress id="uploadProgress" value="0" max="100"></progress>
      <div id="uploadStatus" class="status" style="margin-top:8px;margin-left:0;"></div>
    </section>

    <section class="card">
      <h2>$filesTitle</h2>
      <ul id="fileList" class="file-list"></ul>
    </section>
  </div>
</div>

<script>
(function() {
  const PIN_REQUIRED = $pinRequired;
  const STR = {
    pinInvalid: "$pinInvalid",
    textSaved: "$textSaved",
    textCopied: "$textCopied",
    uploading: "$uploadUploading",
    uploadDone: "$uploadDone",
    uploadFailed: "$uploadFailed",
    filesEmpty: "$filesEmpty",
    download: "$filesDownload",
    del: "$filesDelete",
    connLost: "$connLost"
  };

  let currentPin = "";
  let isEditingText = false;
  let hasUnsentText = false;
  let lastSyncedText = "";

  const pinCard = document.getElementById("pinCard");
  const mainApp = document.getElementById("mainApp");
  const pinInput = document.getElementById("pinInput");
  const pinBtn = document.getElementById("pinBtn");
  const pinError = document.getElementById("pinError");

  const textBoard = document.getElementById("textBoard");
  const textStatus = document.getElementById("textStatus");
  const dropzone = document.getElementById("dropzone");
  const fileInput = document.getElementById("fileInput");
  const chooseBtn = document.getElementById("chooseBtn");
  const uploadProgress = document.getElementById("uploadProgress");
  const uploadStatus = document.getElementById("uploadStatus");
  const fileList = document.getElementById("fileList");

  function authHeaders(extra) {
    const h = Object.assign({}, extra || {});
    if (currentPin) h["X-LanBridge-Pin"] = currentPin;
    return h;
  }

  function showPinGate(msg) {
    mainApp.classList.add("hidden");
    pinCard.classList.remove("hidden");
    if (msg) {
      pinError.textContent = msg;
      pinError.classList.remove("hidden");
    }
  }

  async function unlockWithPin() {
    currentPin = (pinInput.value || "").trim();
    pinError.classList.add("hidden");
    const ok = await refreshAll(true);
    if (ok) {
      pinCard.classList.add("hidden");
      mainApp.classList.remove("hidden");
    } else {
      showPinGate(STR.pinInvalid);
    }
  }

  pinBtn.addEventListener("click", unlockWithPin);
  pinInput.addEventListener("keydown", (e) => { if (e.key === "Enter") unlockWithPin(); });

  textBoard.addEventListener("focus", () => { isEditingText = true; });
  textBoard.addEventListener("blur", () => { isEditingText = false; });
  textBoard.addEventListener("input", () => {
    hasUnsentText = (textBoard.value !== lastSyncedText);
  });

  async function fetchText(force) {
    try {
      const res = await fetch("/api/text", { headers: authHeaders() });
      if (res.status === 401) {
        showPinGate(STR.pinInvalid);
        return false;
      }
      if (!res.ok) return false;
      const data = await res.json();
      const serverText = data.text || "";
      lastSyncedText = serverText;
      if (force || (!isEditingText && !hasUnsentText)) {
        textBoard.value = serverText;
        hasUnsentText = false;
      }
      if (textStatus.textContent === STR.connLost) {
        textStatus.textContent = "";
      }
      return true;
    } catch (_) {
      textStatus.textContent = STR.connLost;
      return false;
    }
  }

  document.getElementById("sendTextBtn").addEventListener("click", async () => {
    try {
      const payload = textBoard.value;
      const res = await fetch("/api/text", {
        method: "POST",
        headers: authHeaders({ "Content-Type": "text/plain; charset=utf-8" }),
        body: payload
      });
      if (res.status === 401) { showPinGate(STR.pinInvalid); return; }
      if (res.ok) {
        lastSyncedText = payload;
        hasUnsentText = false;
        textStatus.textContent = STR.textSaved;
        setTimeout(() => { textStatus.textContent = ""; }, 2500);
      }
    } catch (_) {
      textStatus.textContent = STR.connLost;
    }
  });

  document.getElementById("refreshTextBtn").addEventListener("click", () => fetchText(true));

  document.getElementById("copyTextBtn").addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(textBoard.value);
      textStatus.textContent = STR.textCopied;
      setTimeout(() => { textStatus.textContent = ""; }, 2000);
    } catch (_) {
      textBoard.select();
      document.execCommand("copy");
      textStatus.textContent = STR.textCopied;
      setTimeout(() => { textStatus.textContent = ""; }, 2000);
    }
  });

  function formatBytes(bytes) {
    if (!bytes || bytes <= 0) return "0 B";
    if (bytes < 1024) return bytes + " B";
    const units = ["KB", "MB", "GB", "TB"];
    let v = bytes, idx = -1;
    while (v >= 1024 && idx < units.length - 1) { v /= 1024; idx++; }
    return v.toFixed(2) + " " + units[idx];
  }

  async function fetchFiles() {
    try {
      const res = await fetch("/api/files", { headers: authHeaders() });
      if (res.status === 401) {
        showPinGate(STR.pinInvalid);
        return false;
      }
      if (!res.ok) return false;
      const data = await res.json();
      const files = data.files || [];
      fileList.innerHTML = "";
      if (files.length === 0) {
        const li = document.createElement("li");
        li.className = "status";
        li.style.marginLeft = "0";
        li.textContent = STR.filesEmpty;
        fileList.appendChild(li);
        return true;
      }
      files.forEach((f) => {
        const li = document.createElement("li");
        li.className = "file-item";

        const meta = document.createElement("div");
        meta.className = "file-meta";
        const nameDiv = document.createElement("div");
        nameDiv.className = "file-name";
        nameDiv.textContent = f.name;
        const sizeDiv = document.createElement("div");
        sizeDiv.className = "file-size";
        sizeDiv.textContent = formatBytes(f.size);
        meta.appendChild(nameDiv);
        meta.appendChild(sizeDiv);

        const actions = document.createElement("div");
        actions.className = "file-actions";

        const dl = document.createElement("a");
        dl.className = "btn";
        const pinQuery = currentPin ? ("?pin=" + encodeURIComponent(currentPin)) : "";
        dl.href = "/files/" + encodeURIComponent(f.name) + pinQuery;
        dl.textContent = STR.download;

        const delBtn = document.createElement("button");
        delBtn.className = "danger";
        delBtn.type = "button";
        delBtn.textContent = STR.del;
        delBtn.addEventListener("click", async () => {
          try {
            const delRes = await fetch("/files/" + encodeURIComponent(f.name), {
              method: "DELETE",
              headers: authHeaders()
            });
            if (delRes.status === 401) { showPinGate(STR.pinInvalid); return; }
            fetchFiles();
          } catch (_) {
            uploadStatus.textContent = STR.connLost;
          }
        });

        actions.appendChild(dl);
        actions.appendChild(delBtn);
        li.appendChild(meta);
        li.appendChild(actions);
        fileList.appendChild(li);
      });
      return true;
    } catch (_) {
      return false;
    }
  }

  function uploadSingleFile(file) {
    return new Promise((resolve) => {
      const xhr = new XMLHttpRequest();
      xhr.open("POST", "/upload?name=" + encodeURIComponent(file.name), true);
      xhr.setRequestHeader("Content-Type", "application/octet-stream");
      xhr.setRequestHeader("X-Filename", encodeURIComponent(file.name));
      if (currentPin) xhr.setRequestHeader("X-LanBridge-Pin", currentPin);

      xhr.upload.onprogress = (ev) => {
        if (ev.lengthComputable && ev.total > 0) {
          uploadProgress.style.display = "block";
          uploadProgress.value = Math.round((ev.loaded / ev.total) * 100);
        }
      };
      xhr.onload = () => {
        if (xhr.status === 401) {
          showPinGate(STR.pinInvalid);
          resolve(false);
          return;
        }
        resolve(xhr.status >= 200 && xhr.status < 300);
      };
      xhr.onerror = () => resolve(false);
      xhr.send(file);
    });
  }

  async function handleFiles(files) {
    if (!files || files.length === 0) return;
    uploadProgress.style.display = "block";
    uploadProgress.value = 0;
    let allOk = true;
    for (const file of files) {
      uploadStatus.textContent = STR.uploading + " " + file.name;
      const ok = await uploadSingleFile(file);
      if (!ok) allOk = false;
    }
    uploadProgress.style.display = "none";
    uploadStatus.textContent = allOk ? STR.uploadDone : STR.uploadFailed;
    await fetchFiles();
  }

  chooseBtn.addEventListener("click", (e) => { e.stopPropagation(); fileInput.click(); });
  dropzone.addEventListener("click", () => fileInput.click());
  fileInput.addEventListener("change", () => {
    const selectedFiles = Array.from(fileInput.files || []);
    fileInput.value = "";
    handleFiles(selectedFiles);
  });
  dropzone.addEventListener("dragover", (e) => { e.preventDefault(); dropzone.classList.add("dragover"); });
  dropzone.addEventListener("dragleave", () => dropzone.classList.remove("dragover"));
  dropzone.addEventListener("drop", (e) => {
    e.preventDefault();
    dropzone.classList.remove("dragover");
    handleFiles(Array.from((e.dataTransfer && e.dataTransfer.files) || []));
  });

  async function refreshAll(forceText) {
    const tOk = await fetchText(forceText);
    if (!tOk) return false;
    const fOk = await fetchFiles();
    return fOk;
  }

  if (!PIN_REQUIRED) {
    refreshAll(true);
  }
  setInterval(() => {
    if (!mainApp.classList.contains("hidden")) {
      fetchText(false);
      fetchFiles();
    }
  }, 4000);
})();
</script>
</body>
</html>
""".trimIndent()
    }
}
