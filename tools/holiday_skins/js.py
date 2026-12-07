"""Runs a JavaScript file in Blockbench through risky_eval, wrapped in a function so `return` works. Usage: js.py file.js"""
import json, subprocess, sys
code = "(() => {\n" + open(sys.argv[1], encoding="utf-8").read() + "\n})()"
r = subprocess.run([sys.executable, "bb.py", "call", "risky_eval", json.dumps({"code": code})], capture_output=True, text=True, encoding="utf-8")
print(r.stdout, r.stderr[-2000:])
