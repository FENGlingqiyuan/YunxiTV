// Evaluate JavaScript in the current WebView page via Chrome DevTools Protocol.
// Usage: node tools/cdp_eval.mjs "expression" [port]
let expression = process.argv[2];
const port = process.argv[3] || "9222";
if (!expression) throw new Error("expression required");
if (expression.startsWith("@")) {
  const fs = await import("node:fs/promises");
  expression = await fs.readFile(expression.slice(1), "utf8");
}
const list = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
const pages = list.filter((p) => p.type === "page");
if (!pages.length) throw new Error("no page targets");
const page = pages.find((p) => p.url && p.url.startsWith("http")) || pages[0];
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise((resolve, reject) => {
  ws.onopen = resolve;
  ws.onerror = reject;
});
let nextId = 1;
const pending = new Map();
ws.onmessage = (event) => {
  const msg = JSON.parse(event.data);
  if (msg.id && pending.has(msg.id)) {
    pending.get(msg.id)(msg);
    pending.delete(msg.id);
  }
};
function send(method, params) {
  const id = nextId++;
  return new Promise((resolve) => {
    pending.set(id, resolve);
    ws.send(JSON.stringify({ id, method, params }));
  });
}
const response = await send("Runtime.evaluate", {
  expression,
  returnByValue: true,
  awaitPromise: true,
});
if (response.result?.exceptionDetails) {
  console.error(JSON.stringify(response.result.exceptionDetails, null, 2));
  process.exitCode = 1;
} else {
  const value = response.result?.result?.value;
  console.log(typeof value === "string" ? value : JSON.stringify(value, null, 2));
}
ws.close();
