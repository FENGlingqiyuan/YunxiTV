package com.yunxi.tv.util

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Tiny LAN-only HTTP server used for "通过网页传送到电视".
 *
 * The phone opens the served page, picks a TXT file (read locally by the
 * browser's FileReader) or pastes text, and POSTs the UTF-8 text to /upload.
 * No Android APIs are used here so the whole flow can be tested on the JVM.
 */
class TxtUploadServer(private val onText: (String) -> Unit) {
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null
    @Volatile
    private var running = false
    private val delivered = AtomicBoolean(false)

    val port: Int get() = serverSocket?.localPort ?: -1

    fun start(): Int {
        stop()
        val socket = ServerSocket()
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(0))
        serverSocket = socket
        running = true
        delivered.set(false)
        acceptThread = thread(isDaemon = true, name = "YunxiTxtUpload") {
            while (running) {
                val client = try {
                    socket.accept()
                } catch (e: Throwable) {
                    break
                }
                try {
                    client.use { handleClient(it) }
                } catch (_: Throwable) {
                    // One malformed/late connection must not stop the server.
                }
            }
        }
        return socket.localPort
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread = null
    }

    private fun handleClient(client: Socket) {
        client.soTimeout = 8000
        val input = client.getInputStream()
        val output = client.getOutputStream()
        val header = readHeader(input) ?: return
        val lines = header.split("\r\n")
        val request = lines.firstOrNull()?.split(' ')
            ?: return
        if (request.size < 2) return
        val method = request[0].uppercase()
        val target = request[1].substringBefore('?')
        if (method == "GET" && (target == "/" || target == "/index.html")) {
            respond(output, 200, "OK", "text/html; charset=utf-8", UPLOAD_PAGE)
            return
        }
        if (method == "POST" && target == "/upload") {
            val length = lines.drop(1)
                .firstOrNull { it.startsWith("content-length:", ignoreCase = true) }
                ?.substringAfter(':')?.trim()?.toIntOrNull() ?: -1
            if (length <= 0) {
                respondText(output, 400, "没有收到文字内容，请先选择 TXT 文件或粘贴文字。")
                return
            }
            if (length > MAX_BYTES) {
                respondText(output, 413, "文件太大（上限 2 MB），请精简后再传送。")
                return
            }
            val body = readExactly(input, length)
            if (body == null) {
                respondText(output, 400, "上传中断，请重试。")
                return
            }
            val text = body.toString(Charsets.UTF_8).trimStart('\uFEFF')
            if (text.isBlank()) {
                respondText(output, 400, "文件是空的，请检查后重试。")
                return
            }
            respondText(output, 200, "已收到 ${text.length} 个字符，可以关闭此页面回到电视。")
            if (delivered.compareAndSet(false, true)) {
                onText(text)
            }
            return
        }
        respondText(output, 404, "Not found")
    }

    private fun readHeader(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        var tail = 0
        while (out.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b < 0) return null
            out.write(b)
            tail = (tail shl 8) or b
            if (tail == 0x0D0A0D0A) {
                return out.toByteArray().toString(Charsets.ISO_8859_1)
            }
        }
        return null
    }

    private fun readExactly(input: InputStream, length: Int): ByteArray? {
        val bytes = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(bytes, offset, length - offset)
            if (read <= 0) return null
            offset += read
        }
        return bytes
    }

    private fun respondText(output: OutputStream, status: Int, message: String) {
        respond(output, status, if (status == 200) "OK" else "Error", "text/plain; charset=utf-8", message)
    }

    private fun respond(
        output: OutputStream,
        status: Int,
        reason: String,
        contentType: String,
        body: String
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status $reason\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        output.write(head.toByteArray(Charsets.ISO_8859_1))
        output.write(bytes)
        output.flush()
    }

    companion object {
        private const val MAX_BYTES = 2 * 1024 * 1024
        private const val MAX_HEADER_BYTES = 32 * 1024

        private val UPLOAD_PAGE = """
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
<title>云汐电视 · 网页传 TXT</title>
<style>
*{box-sizing:border-box}body{margin:0;padding:22px 18px 42px;background:#08171d;color:#e7f5f1;font:16px/1.55 system-ui,sans-serif}
h1{font-size:23px;margin:0 0 6px;color:#53e3c4}p{color:#a8c9c3;margin:0 0 16px}
.card{background:#102a33;border:1px solid #214b55;border-radius:16px;padding:16px;margin:0 0 14px}
label{display:block;font-weight:600;margin-bottom:8px}
input[type=file]{display:block;width:100%;padding:13px;border:1px solid #36717a;border-radius:12px;background:#0b222b;color:#d7efeb;font-size:15px}
textarea{width:100%;min-height:185px;margin-top:12px;padding:12px;border:1px solid #36717a;border-radius:12px;background:#081b22;color:#e7f5f1;font:14px/1.6 monospace;resize:vertical}
button{display:block;width:100%;border:0;border-radius:13px;padding:15px;margin-top:12px;background:#41dfc0;color:#06251f;font-size:17px;font-weight:700}
button:active{opacity:.8}.hint{font-size:13px;color:#8bb3ae}.msg{min-height:25px;margin-top:12px;color:#ffd778;word-break:break-all}.ok{color:#6ee7b7}.err{color:#ff8d9d}
code{background:#07141a;padding:2px 5px;border-radius:4px;color:#7de8d0}
</style>
</head>
<body>
<h1>网页传 TXT 到云汐电视</h1>
<p>手机和电视连接同一个 Wi‑Fi。选择 <b>.txt</b> 文件，或直接把“频道名 链接”的文字粘到下面，点“发送到电视”。</p>
<div class="card">
  <label for="file">① 选择 TXT 文件</label>
  <input id="file" type="file" accept=".txt,text/plain">
  <label for="txt" style="margin-top:14px">② 内容预览 / 也可以直接粘贴</label>
  <textarea id="txt" placeholder="CCTV1综合 http://example.com/live.m3u8&#10;新闻网页 https://example.com/news"></textarea>
  <button id="send" type="button" onclick="sendTxt()">发送到电视</button>
  <div id="msg" class="msg"></div>
</div>
<p class="hint">每行：<code>频道名 链接</code>。导入后电视会自动识别直播源与网页；电视收到后会先打开导入预览，确认分区后保存。文件不会上传到互联网，只在你家局域网内传输。</p>
<script>
var fileEl=document.getElementById('file');
var txtEl=document.getElementById('txt');
var msgEl=document.getElementById('msg');
fileEl.addEventListener('change',function(){
  var f=fileEl.files&&fileEl.files[0];
  if(!f)return;
  var r=new FileReader();
  r.onload=function(){txtEl.value=String(r.result||'');msgEl.className='msg ok';msgEl.textContent='已读取：'+f.name+'（'+txtEl.value.length+' 个字符）';};
  r.onerror=function(){msgEl.className='msg err';msgEl.textContent='读取文件失败，请确认它是文本文件。';};
  r.readAsText(f);
});
async function sendTxt(){
  var text=txtEl.value;
  if(!text.trim()){msgEl.className='msg err';msgEl.textContent='请先选择 TXT 文件或粘贴文字。';return;}
  msgEl.className='msg';msgEl.textContent='正在发送到电视…';
  try{
    var res=await fetch('/upload',{method:'POST',headers:{'Content-Type':'text/plain;charset=utf-8'},body:text});
    var reply=await res.text();
    msgEl.className=res.ok?'msg ok':'msg err';msgEl.textContent=reply;
  }catch(e){msgEl.className='msg err';msgEl.textContent='发送失败：请确认手机和电视在同一个 Wi‑Fi，并且地址没有输错。';}
}
</script>
</body>
</html>
""".trimIndent()
    }
}
