"""A tiny client for the Blockbench MCP server (streamable HTTP). Usage: bb.py list | bb.py call <tool> '<json args>'"""
import json, sys, urllib.request
URL = "http://localhost:3000/bb-mcp"
sys.stdout.reconfigure(encoding="utf-8")
def post(body, sid=None):
    h = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
    if sid: h["mcp-session-id"] = sid
    r = urllib.request.urlopen(urllib.request.Request(URL, json.dumps(body).encode(), h), timeout=120)
    raw = r.read().decode("utf-8", "replace"); sid = r.headers.get("mcp-session-id") or sid
    if raw.lstrip().startswith("event:") or raw.lstrip().startswith("data:"):
        datas = [l[5:].strip() for l in raw.splitlines() if l.startswith("data:")]
        raw = datas[-1] if datas else "{}"
    return (json.loads(raw) if raw.strip() else {}), sid
res, sid = post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "claude-code", "version": "1"}}})
post({"jsonrpc": "2.0", "method": "notifications/initialized"}, sid)
if sys.argv[1] == "list":
    out, _ = post({"jsonrpc": "2.0", "id": 2, "method": "tools/list"}, sid)
    for t in out["result"]["tools"]:
        print(t["name"], "-", t.get("description", "")[:150].replace("\n", " "))
        if len(sys.argv) > 2 and t["name"] in sys.argv[2:]: print(json.dumps(t["inputSchema"], indent=1))
else:
    out, _ = post({"jsonrpc": "2.0", "id": 2, "method": "tools/call", "params": {"name": sys.argv[2], "arguments": json.loads(sys.argv[3] if len(sys.argv) > 3 else "{}")}}, sid)
    for c in out.get("result", {}).get("content", []) or [out]:
        if isinstance(c, dict) and c.get("type") == "image":
            import base64, pathlib
            p = pathlib.Path(sys.argv[4] if len(sys.argv) > 4 else "shot.png"); p.write_bytes(base64.b64decode(c["data"])); print("image ->", p)
        else:
            print(c.get("text", json.dumps(c))[:6000] if isinstance(c, dict) else c)
