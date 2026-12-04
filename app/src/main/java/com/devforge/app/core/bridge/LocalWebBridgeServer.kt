package com.devforge.app.core.bridge

import com.devforge.app.core.macro.MacroEngine
import com.devforge.app.core.pipe.PipePayload
import com.devforge.app.core.pipe.ToolPipeEngine
import com.devforge.app.data.repository.DevForgeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class WebBridgeState(
    val isRunning: Boolean = false,
    val port: Int = LocalWebBridgeServer.DEFAULT_PORT,
    val localIp: String = "127.0.0.1",
    val sessionPin: String = "",
    val requirePin: Boolean = true,
    val connectedClientsCount: Int = 0,
    val lastEvent: String = "Bridge idle",
    val error: String? = null
) {
    val companionUrl: String
        get() = if (requirePin && sessionPin.isNotBlank()) {
            "http://$localIp:$port/?pin=$sessionPin"
        } else {
            "http://$localIp:$port"
        }
}

@Singleton
class LocalWebBridgeServer @Inject constructor(
    private val toolPipeEngine: ToolPipeEngine,
    private val repository: DevForgeRepository,
    private val macroEngine: MacroEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(WebBridgeState(localIp = resolveLocalIpv4()))
    val state: StateFlow<WebBridgeState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    fun toggle() {
        if (_state.value.isRunning) stop() else start()
    }

    fun setRequirePin(require: Boolean) {
        _state.update { it.copy(requirePin = require) }
    }

    fun start(port: Int = DEFAULT_PORT) {
        if (_state.value.isRunning) return
        val ip = resolveLocalIpv4()
        val pin = generateSessionPin()

        acceptJob = scope.launch {
            try {
                repository.ensureDefaultMacros()
                val ss = ServerSocket(port, 50, InetAddress.getByName("0.0.0.0"))
                serverSocket = ss
                _state.update {
                    it.copy(
                        isRunning = true,
                        port = port,
                        localIp = ip,
                        sessionPin = pin,
                        lastEvent = "Listening on http://$ip:$port",
                        error = null
                    )
                }

                while (isActive && !ss.isClosed) {
                    val client = try {
                        ss.accept()
                    } catch (_: SocketException) {
                        break
                    } catch (_: IOException) {
                        break
                    }
                    launch(Dispatchers.IO) {
                        handleClient(client)
                    }
                }
            } catch (e: IOException) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        error = e.message ?: "Failed to bind 0.0.0.0:$port"
                    )
                }
            } catch (e: SecurityException) {
                _state.update {
                    it.copy(
                        isRunning = false,
                        error = e.message ?: "Socket permission denied on port $port"
                    )
                }
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _state.update {
            it.copy(
                isRunning = false,
                lastEvent = "Bridge stopped",
                error = null
            )
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                client.soTimeout = 5000
                val input = BufferedInputStream(client.getInputStream())
                val headerBytes = ByteArrayOutputStream()
                var p3 = 0
                var p2 = 0
                var p1 = 0
                var b: Int
                while (headerBytes.size() < 32_768) {
                    b = input.read()
                    if (b == -1) break
                    headerBytes.write(b)
                    if (p3 == '\r'.code && p2 == '\n'.code && p1 == '\r'.code && b == '\n'.code) break
                    p3 = p2; p2 = p1; p1 = b
                }

                val rawHeader = headerBytes.toString(Charsets.UTF_8.name())
                val lines = rawHeader.split("\r\n")
                val reqLine = lines.firstOrNull().orEmpty().split(" ")
                val method = reqLine.getOrElse(0) { "GET" }.uppercase(Locale.US)
                val fullPath = reqLine.getOrElse(1) { "/" }
                val path = fullPath.substringBefore('?')
                val query = fullPath.substringAfter('?', "")

                val headers = mutableMapOf<String, String>()
                lines.drop(1).forEach { line ->
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        headers[line.substring(0, colon).trim().lowercase(Locale.US)] =
                            line.substring(colon + 1).trim()
                    }
                }

                val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
                val bodyText = if (contentLength > 0) {
                    val buf = ByteArray(contentLength)
                    var readTotal = 0
                    while (readTotal < contentLength) {
                        val n = input.read(buf, readTotal, contentLength - readTotal)
                        if (n == -1) break
                        readTotal += n
                    }
                    String(buf, 0, readTotal, Charsets.UTF_8)
                } else ""

                if (path == "/" || path == "/index.html") {
                    sendResponse(
                        client,
                        200,
                        "text/html; charset=utf-8",
                        buildDashboardHtml()
                    )
                    return@runCatching
                }

                val currentState = _state.value
                if (currentState.requirePin) {
                    val providedPin = headers["x-devforge-pin"]
                        ?: query.split('&')
                            .firstOrNull { it.startsWith("pin=") }
                            ?.substringAfter("pin=")
                        ?: ""
                    if (providedPin != currentState.sessionPin) {
                        sendJson(client, 401, JSONObject().put("error", "Unauthorized: invalid or missing pairing PIN"))
                        return@runCatching
                    }
                }

                when {
                    method == "GET" && path == "/api/state" -> {
                        val stateJson = runBlocking { buildApiStateJson() }
                        sendJson(client, 200, stateJson)
                    }
                    method == "POST" && path == "/api/pipe" -> {
                        val json = JSONObject(bodyText)
                        val data = json.optString("data")
                        val mime = json.optString("mimeType", PipePayload.MIME_TEXT_PLAIN)
                            .takeIf { it.isNotBlank() } ?: PipePayload.MIME_TEXT_PLAIN
                        if (data.isBlank()) {
                            sendJson(client, 400, JSONObject().put("error", "Payload 'data' cannot be empty"))
                        } else {
                            toolPipeEngine.stageOutput(
                                PipePayload(
                                    data = data,
                                    mimeType = mime,
                                    sourceToolId = "web_bridge"
                                )
                            )
                            recordEvent("Pushed ${data.length} chars from PC (${client.inetAddress?.hostAddress})")
                            sendJson(client, 200, JSONObject().put("ok", true).put("bytes", data.toByteArray().size))
                        }
                    }
                    method == "POST" && path == "/api/snippet" -> {
                        val json = JSONObject(bodyText)
                        val title = json.optString("title").trim().ifBlank { "PC Companion Snippet" }.take(64)
                        val content = json.optString("content")
                        val mime = json.optString("mimeType", PipePayload.MIME_TEXT_PLAIN)
                        if (content.isBlank()) {
                            sendJson(client, 400, JSONObject().put("error", "Snippet content required"))
                        } else {
                            runBlocking {
                                repository.saveSnippet(
                                    toolId = "web_bridge",
                                    title = title,
                                    content = content,
                                    mimeType = mime,
                                    encrypt = false
                                )
                            }
                            recordEvent("Saved snippet '$title' from PC")
                            sendJson(client, 200, JSONObject().put("ok", true))
                        }
                    }
                    method == "POST" && path == "/api/macro/run" -> {
                        val json = JSONObject(bodyText)
                        val macroId = json.optLong("macroId", -1L)
                        val customInput = json.optString("input").takeIf { it.isNotBlank() }
                        val macros = runBlocking { repository.getMacrosOnce() }
                        val target = macros.firstOrNull { it.id == macroId }
                        if (target == null) {
                            sendJson(client, 404, JSONObject().put("error", "Macro not found"))
                        } else {
                            val result = runBlocking { macroEngine.executeMacro(target, customInput) }
                            recordEvent("Executed macro '${target.name}' via PC")
                            val resp = JSONObject().apply {
                                put("success", result.success)
                                put("macroName", result.macroName)
                                put("logs", JSONArray(result.stepLogs))
                                put("output", JSONObject().apply {
                                    put("data", result.outputPayload.data)
                                    put("mimeType", result.outputPayload.mimeType)
                                })
                                result.error?.let { put("error", it) }
                            }
                            sendJson(client, 200, resp)
                        }
                    }
                    else -> sendJson(client, 404, JSONObject().put("error", "Route not found"))
                }
            }
        }
    }

    private suspend fun buildApiStateJson(): JSONObject {
        val active = toolPipeEngine.activePayload.value
        val history = toolPipeEngine.pipeHistory.value
        val snippets = repository.getPublicSnippetsOnce()
        val macros = repository.getMacrosOnce()
        val s = _state.value

        return JSONObject().apply {
            put("ip", s.localIp)
            put("port", s.port)
            put("activePipe", active?.let {
                JSONObject().apply {
                    put("data", it.data)
                    put("mimeType", it.mimeType)
                    put("sourceToolId", it.sourceToolId ?: "unknown")
                    put("byteSize", it.byteSize)
                }
            } ?: JSONObject.NULL)
            put("history", JSONArray().apply {
                history.take(8).forEach { item ->
                    put(JSONObject().apply {
                        put("preview", item.data.take(180))
                        put("data", item.data)
                        put("mimeType", item.mimeType)
                        put("sourceToolId", item.sourceToolId ?: "local")
                    })
                }
            })
            put("snippets", JSONArray().apply {
                snippets.take(15).forEach { snip ->
                    put(JSONObject().apply {
                        put("id", snip.id)
                        put("title", snip.title)
                        put("content", snip.content)
                        put("mimeType", snip.mimeType)
                    })
                }
            })
            put("macros", JSONArray().apply {
                macros.forEach { macro ->
                    put(JSONObject().apply {
                        put("id", macro.id)
                        put("name", macro.name)
                        put("description", macro.description)
                        put("isFavorite", macro.isFavorite)
                        put("steps", JSONArray(macro.resolveTools().map { it.title }))
                    })
                }
            })
        }
    }

    private fun recordEvent(message: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        _state.update {
            it.copy(
                connectedClientsCount = it.connectedClientsCount + 1,
                lastEvent = "[$ts] $message"
            )
        }
    }

    private fun sendJson(client: Socket, status: Int, json: JSONObject) {
        sendResponse(client, status, "application/json; charset=utf-8", json.toString())
    }

    private fun sendResponse(client: Socket, status: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val reason = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            else -> "Error"
        }
        val headers = buildString {
            append("HTTP/1.1 $status $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        val out = client.getOutputStream()
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun generateSessionPin(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        return buildString {
            repeat(6) { append(chars[rng.nextInt(chars.length)]) }
        }
    }

    fun resolveLocalIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
            "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    private fun buildDashboardHtml(): String {
        val s = _state.value
        val pinRequiredJs = if (s.requirePin) "true" else "false"
        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>DevForge Web-Bridge</title>
<style>
:root{--bg:#000;--card:#0a0d12;--elev:#111722;--border:#232d3b;--green:#00e676;--blue:#00b0ff;--amber:#ffb300;--err:#ff5252;--txt:#f2f6fa;--mut:#94a3b8}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--txt);font-family:ui-monospace,SFMono-Regular,Menlo,monospace;padding:20px;line-height:1.45}
.wrap{max-width:1040px;margin:0 auto;display:grid;gap:16px}
.hdr{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:12px;padding:16px;background:var(--card);border:1px solid var(--border);border-radius:14px}
.brand{font-size:20px;font-weight:700;color:var(--blue)}.sub{font-size:12px;color:var(--mut)}
.pill{display:inline-block;padding:4px 10px;border-radius:999px;font-size:11px;font-weight:700;background:#003d20;color:var(--green)}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(310px,1fr));gap:16px}
.card{background:var(--card);border:1px solid var(--border);border-radius:14px;padding:16px;display:flex;flex-direction:column;gap:10px}
.ctitle{font-size:12px;font-weight:700;letter-spacing:.08em;color:var(--blue);text-transform:uppercase}
textarea,input,select{width:100%;background:#040608;color:var(--txt);border:1px solid var(--border);border-radius:10px;padding:10px;font-family:inherit;font-size:13px}
textarea{min-height:130px;resize:vertical}
button{background:var(--blue);color:#000;border:none;border-radius:10px;padding:10px 14px;font-weight:700;font-family:inherit;cursor:pointer}
button.sec{background:var(--elev);color:var(--txt);border:1px solid var(--border)}
button.grn{background:var(--green);color:#000}
pre{background:#040608;border:1px solid var(--border);border-radius:10px;padding:12px;overflow:auto;max-height:240px;margin:0;font-size:12px;white-space:pre-wrap;word-break:break-word}
.item{background:var(--elev);border:1px solid var(--border);border-radius:10px;padding:10px;display:flex;flex-direction:column;gap:6px}
.row{display:flex;gap:8px;align-items:center;flex-wrap:wrap}
.err{color:var(--err);font-size:12px}
</style>
</head>
<body>
<div class="wrap">
  <div class="hdr">
    <div>
      <div class="brand">&gt;_ DevForge Web-Bridge</div>
      <div class="sub">Local Wi-Fi Companion • http://${s.localIp}:${s.port} • Zero Cloud</div>
    </div>
    <div class="row">
      <span class="pill" id="statusPill">CONNECTED</span>
      <button class="sec" onclick="refreshState()">Refresh</button>
    </div>
  </div>
  <div class="card" id="authCard" style="display:none">
    <div class="ctitle">Pairing PIN Required</div>
    <div class="row">
      <input id="pinInput" placeholder="Enter 6-character PIN shown in DevForge app" style="flex:1"/>
      <button onclick="savePin()">Unlock Bridge</button>
    </div>
    <div class="err" id="authErr"></div>
  </div>
  <div class="grid">
    <div class="card">
      <div class="ctitle">Active Phone Pipe Payload</div>
      <div class="sub" id="pipeMeta">Waiting for payload...</div>
      <pre id="pipeData">// Empty</pre>
      <div class="row">
        <button class="sec" onclick="copyPipe()">Copy to PC Clipboard</button>
        <button class="sec" onclick="loadPipeToEditor()">Edit &amp; Repush</button>
      </div>
    </div>
    <div class="card">
      <div class="ctitle">Push Payload to Phone Pipe</div>
      <select id="pushMime">
        <option value="text/plain">text/plain</option>
        <option value="application/json">application/json</option>
        <option value="text/uri-list">text/uri-list</option>
        <option value="text/x-host">text/x-host</option>
        <option value="text/x-code">text/x-code</option>
        <option value="text/markdown">text/markdown</option>
        <option value="application/jwt">application/jwt</option>
      </select>
      <textarea id="pushData" placeholder="Paste JSON, URL, JWT, code, or command to stage on phone..."></textarea>
      <div class="row">
        <button class="grn" onclick="pushPipe()">Push to Phone</button>
        <input id="snipTitle" placeholder="Optional snippet title" style="flex:1"/>
        <button class="sec" onclick="saveSnippet()">Save Snippet</button>
      </div>
      <div class="sub" id="pushMsg"></div>
    </div>
  </div>
  <div class="grid">
    <div class="card">
      <div class="ctitle">Visual Macro Workflows</div>
      <div id="macrosList"></div>
      <pre id="macroOut" style="display:none"></pre>
    </div>
    <div class="card">
      <div class="ctitle">Shared Local Snippets</div>
      <div id="snippetsList"></div>
    </div>
  </div>
</div>
<script>
const requirePin = $pinRequiredJs;
const urlParams = new URLSearchParams(window.location.search);
if (urlParams.get('pin')) sessionStorage.setItem('df_pin', urlParams.get('pin'));
function getPin(){ return sessionStorage.getItem('df_pin') || ''; }
function hdrs(){ const h={'Content-Type':'application/json'}; const p=getPin(); if(p) h['X-DevForge-Pin']=p; return h; }
function esc(s){ const d=document.createElement('div'); d.textContent=s||''; return d.innerHTML; }
function savePin(){ sessionStorage.setItem('df_pin', document.getElementById('pinInput').value.trim().toUpperCase()); refreshState(); }
let currentPipe='';
async function refreshState(){
  try{
    const r = await fetch('/api/state', {headers: hdrs()});
    if(r.status===401){ document.getElementById('authCard').style.display='flex'; document.getElementById('statusPill').textContent='LOCKED'; document.getElementById('authErr').textContent='Enter pairing PIN from DevForge.'; return; }
    document.getElementById('authCard').style.display='none';
    document.getElementById('statusPill').textContent='BRIDGE LIVE';
    const d = await r.json();
    if(d.activePipe){
      currentPipe = d.activePipe.data || '';
      document.getElementById('pipeMeta').textContent = d.activePipe.mimeType + ' • ' + d.activePipe.byteSize + ' bytes • from ' + d.activePipe.sourceToolId;
      document.getElementById('pipeData').textContent = currentPipe;
    } else {
      currentPipe='';
      document.getElementById('pipeMeta').textContent = 'Pipe bus idle';
      document.getElementById('pipeData').textContent = '// Empty';
    }
    const ml = document.getElementById('macrosList'); ml.innerHTML='';
    (d.macros||[]).forEach(m=>{
      const div=document.createElement('div'); div.className='item';
      div.innerHTML='<div class="row" style="justify-content:space-between"><strong>'+esc(m.name)+'</strong><button onclick="runMacro('+m.id+')">Run Macro</button></div><div class="sub">'+esc((m.steps||[]).join(' -> '))+'</div>';
      ml.appendChild(div);
    });
    const sl = document.getElementById('snippetsList'); sl.innerHTML='';
    (d.snippets||[]).forEach(sn=>{
      const div=document.createElement('div'); div.className='item';
      const btn=document.createElement('button'); btn.className='sec'; btn.textContent='Stage to Pipe';
      btn.onclick=()=>{ document.getElementById('pushData').value=sn.content; document.getElementById('pushMime').value=sn.mimeType; pushPipe(); };
      div.innerHTML='<div class="row" style="justify-content:space-between"><strong>'+esc(sn.title)+'</strong><span class="sub">'+esc(sn.mimeType)+'</span></div><pre>'+esc(sn.content.slice(0,220))+'</pre>';
      div.appendChild(btn); sl.appendChild(div);
    });
  }catch(e){ document.getElementById('statusPill').textContent='OFFLINE'; }
}
async function pushPipe(){
  const data = document.getElementById('pushData').value;
  const mimeType = document.getElementById('pushMime').value;
  const r = await fetch('/api/pipe',{method:'POST',headers:hdrs(),body:JSON.stringify({data,mimeType})});
  document.getElementById('pushMsg').textContent = r.ok ? 'Staged on phone ToolPipeEngine.' : 'Failed ('+r.status+')';
  refreshState();
}
async function saveSnippet(){
  const content = document.getElementById('pushData').value;
  const title = document.getElementById('snipTitle').value || 'PC Snippet';
  const mimeType = document.getElementById('pushMime').value;
  const r = await fetch('/api/snippet',{method:'POST',headers:hdrs(),body:JSON.stringify({title,content,mimeType})});
  document.getElementById('pushMsg').textContent = r.ok ? 'Saved snippet to phone Room DB.' : 'Failed ('+r.status+')';
  refreshState();
}
async function runMacro(id){
  const input = document.getElementById('pushData').value;
  const r = await fetch('/api/macro/run',{method:'POST',headers:hdrs(),body:JSON.stringify({macroId:id,input})});
  const res = await r.json();
  const out = document.getElementById('macroOut'); out.style.display='block';
  out.textContent = (res.logs||[]).join('\n') + '\n\n--- OUTPUT ---\n' + ((res.output&&res.output.data)||res.error||'');
  refreshState();
}
function copyPipe(){ navigator.clipboard?.writeText(currentPipe); }
function loadPipeToEditor(){ document.getElementById('pushData').value=currentPipe; }
refreshState(); setInterval(refreshState, 4000);
</script>
</body>
</html>
        """.trimIndent()
    }

    companion object {
        const val DEFAULT_PORT = 9090
        private const val MAX_BODY_BYTES = 524_288
    }
}
