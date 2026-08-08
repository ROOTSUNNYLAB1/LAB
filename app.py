#!/usr/bin/env python3
"""
AI Chat Application — Single-file Flask web app.
Uses NVIDIA's OpenAI-compatible API for chat completions.
Dark-mode only, premium enterprise UI.
"""

import json
import uuid
import time
import requests
from flask import Flask, request, Response, render_template_string, jsonify, session

# ---------------------------------------------------------------------------
# Configuration
# ---------------------------------------------------------------------------
BASE_URL = "https://integrate.api.nvidia.com/v1"
DEFAULT_MODEL = "nvidia/llama-3.1-nemotron-70b-instruct"

AVAILABLE_MODELS = [
    {"id": "nvidia/llama-3.1-nemotron-70b-instruct", "name": "Llama 3.1 Nemotron 70B"},
    {"id": "meta/llama-3.1-70b-instruct", "name": "Llama 3.1 70B"},
    {"id": "meta/llama-3.1-405b-instruct", "name": "Llama 3.1 405B"},
    {"id": "nvidia/llama-3.1-nemotron-ultra-253b-v1", "name": "Llama 3.1 Nemotron Ultra 253B"},
    {"id": "google/gemma-3-27b-it", "name": "Gemma 3 27B"},
    {"id": "deepseek/deepseek-r1", "name": "DeepSeek R1"},
    {"id": "deepseek/deepseek-v3", "name": "DeepSeek V3"},
    {"id": "qwen/qwen2.5-72b-instruct", "name": "Qwen 2.5 72B"},
    {"id": "mistralai/mixtral-8x7b-instruct-v0.1", "name": "Mixtral 8x7B"},
]

# In-memory store: session_id -> { "api_key": str, "messages": list }
sessions: dict = {}

app = Flask(__name__)
app.secret_key = "ai-chat-secret-" + uuid.uuid4().hex[:16]

# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

def get_session_data():
    """Return the mutable session dict for the current user."""
    sid = session.get("sid")
    if sid is None or sid not in sessions:
        sid = uuid.uuid4().hex
        session["sid"] = sid
        sessions[sid] = {"api_key": "", "messages": []}
    return sessions[sid]


def _sse(data: dict) -> str:
    return f"data: {json.dumps(data)}\n\n"


def stream_chat(api_key: str, model: str, messages: list):
    """Yield SSE-formatted tokens from NVIDIA API."""
    url = f"{BASE_URL}/chat/completions"
    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
        "Accept": "text/event-stream",
    }
    payload = {
        "model": model,
        "messages": messages,
        "stream": True,
        "max_tokens": 4096,
        "temperature": 0.7,
        "top_p": 0.9,
    }
    try:
        resp = requests.post(url, headers=headers, json=payload, stream=True, timeout=120)
    except requests.exceptions.Timeout:
        yield _sse({"error": "Request timed out. Please try again."})
        return
    except requests.exceptions.ConnectionError:
        yield _sse({"error": "Cannot connect to NVIDIA API. Check your network."})
        return
    except Exception as exc:
        yield _sse({"error": f"Unexpected error: {exc}"})
        return

    if resp.status_code != 200:
        try:
            err = resp.json()
            msg = err.get("error", {}).get("message", resp.text[:300])
        except Exception:
            msg = resp.text[:300]
        if resp.status_code == 401:
            msg = "Invalid API key. Please restart and enter a valid key."
        elif resp.status_code == 429:
            msg = "Rate limit exceeded. Please wait a moment and try again."
        yield _sse({"error": msg})
        return

    full_content = ""
    for line in resp.iter_lines(decode_unicode=True):
        if not line:
            continue
        if line.startswith("data: "):
            data = line[6:]
            if data.strip() == "[DONE]":
                yield _sse({"done": True, "content": full_content})
                return
            try:
                chunk = json.loads(data)
                delta = chunk["choices"][0].get("delta", {})
                token = delta.get("content", "")
                if token:
                    full_content += token
                    yield _sse({"token": token})
            except (json.JSONDecodeError, KeyError, IndexError):
                continue

    yield _sse({"done": True, "content": full_content})

# ---------------------------------------------------------------------------
# Routes — API
# ---------------------------------------------------------------------------

@app.route("/api/key", methods=["POST"])
def set_key():
    """Store the NVIDIA API key for this session."""
    body = request.get_json(force=True)
    key = body.get("key", "").strip()
    if not key:
        return jsonify({"ok": False, "error": "API key is required."}), 400
    data = get_session_data()
    data["api_key"] = key
    return jsonify({"ok": True})


@app.route("/api/chat", methods=["POST"])
def chat():
    """Stream a chat completion back as Server-Sent Events."""
    data = get_session_data()
    api_key = data.get("api_key", "")
    if not api_key:
        return jsonify({"error": "No API key set."}), 401

    body = request.get_json(force=True)
    model = body.get("model", DEFAULT_MODEL)
    user_msg = body.get("message", "").strip()
    if not user_msg:
        return jsonify({"error": "Empty message."}), 400

    data["messages"].append({"role": "user", "content": user_msg})

    def generate():
        collected = ""
        for chunk in stream_chat(api_key, model, data["messages"]):
            for line in chunk.split("\n"):
                if line.startswith("data: "):
                    yield line + "\n\n"
                    try:
                        payload = json.loads(line[6:])
                        if "token" in payload:
                            collected += payload["token"]
                    except Exception:
                        pass
        if collected:
            data["messages"].append({"role": "assistant", "content": collected})
        yield "data: [DONE]\n\n"

    return Response(generate(), mimetype="text/event-stream", headers={
        "Cache-Control": "no-cache",
        "X-Accel-Buffering": "no",
    })


@app.route("/api/clear", methods=["POST"])
def clear():
    """Clear conversation history."""
    data = get_session_data()
    data["messages"] = []
    return jsonify({"ok": True})


@app.route("/api/regenerate", methods=["POST"])
def regenerate():
    """Remove last assistant message so client can re-request."""
    data = get_session_data()
    if data["messages"] and data["messages"][-1]["role"] == "assistant":
        data["messages"].pop()
    return jsonify({"ok": True})


@app.route("/api/models", methods=["GET"])
def models():
    return jsonify({"models": AVAILABLE_MODELS, "default": DEFAULT_MODEL})

# ---------------------------------------------------------------------------
# Routes — Frontend
# ---------------------------------------------------------------------------

@app.route("/")
def index():
    return render_template_string(HTML_TEMPLATE)

# ---------------------------------------------------------------------------
# Embedded HTML / CSS / JS
# ---------------------------------------------------------------------------

HTML_TEMPLATE = r"""
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1.0"/>
<title>AI Chat</title>
<script src="https://cdn.jsdelivr.net/npm/marked@12.0.2/marked.min.js"></script>
<link rel="stylesheet" href="https://cdn.jsdelivr.net/gh/highlightjs/cdn-release@11.9.0/build/styles/github-dark-dimmed.min.css"/>
<script src="https://cdn.jsdelivr.net/gh/highlightjs/cdn-release@11.9.0/build/highlight.min.js"></script>
<style>
*,*::before,*::after{box-sizing:border-box;margin:0;padding:0}
:root{--bg-primary:#0a0a0a;--bg-secondary:#111111;--bg-tertiary:#1a1a1a;--bg-hover:#222222;--bg-active:#2a2a2a;--border:#262626;--border-light:#333333;--text-primary:#f5f5f5;--text-secondary:#a0a0a0;--text-tertiary:#6b6b6b;--accent:#e0e0e0;--accent-hover:#ffffff;--user-bubble:#1e1e1e;--assistant-bubble:transparent;--danger:#ef4444;--radius:12px;--radius-sm:8px;--radius-lg:16px;--shadow:0 1px 3px rgba(0,0,0,.4),0 1px 2px rgba(0,0,0,.3);--shadow-lg:0 10px 40px rgba(0,0,0,.5);--transition:all .2s cubic-bezier(.4,0,.2,1);--font:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,"Helvetica Neue",Arial,sans-serif;--font-mono:"SF Mono","Fira Code","Fira Mono",Menlo,Consolas,monospace}
html,body{height:100%;font-family:var(--font);background:var(--bg-primary);color:var(--text-primary);-webkit-font-smoothing:antialiased;-moz-osx-font-smoothing:grayscale}a{color:inherit;text-decoration:none}button{cursor:pointer;font-family:inherit;border:none;background:none;color:inherit}input,textarea{font-family:inherit;color:inherit;background:none;border:none;outline:none}::selection{background:rgba(255,255,255,.15)}::-webkit-scrollbar{width:6px}::-webkit-scrollbar-track{background:transparent}::-webkit-scrollbar-thumb{background:var(--border-light);border-radius:3px}::-webkit-scrollbar-thumb:hover{background:var(--text-tertiary)}
.login-page{display:flex;align-items:center;justify-content:center;min-height:100vh;padding:24px;background:var(--bg-primary);animation:fadeIn .5s ease}@keyframes fadeIn{from{opacity:0;transform:translateY(8px)}to{opacity:1;transform:translateY(0)}}.login-card{width:100%;max-width:440px;background:var(--bg-secondary);border:1px solid var(--border);border-radius:var(--radius-lg);padding:48px 40px;box-shadow:var(--shadow-lg);text-align:center}.login-card h1{font-size:28px;font-weight:600;letter-spacing:-.5px;margin-bottom:8px;color:var(--text-primary)}.login-card p{font-size:14px;color:var(--text-secondary);margin-bottom:32px}.login-input-wrap{position:relative;margin-bottom:20px}.login-input-wrap input{width:100%;padding:14px 16px;background:var(--bg-tertiary);border:1px solid var(--border);border-radius:var(--radius);font-size:15px;color:var(--text-primary);transition:var(--transition)}.login-input-wrap input::placeholder{color:var(--text-tertiary)}.login-input-wrap input:focus{border-color:var(--border-light);background:var(--bg-hover)}.login-btn{width:100%;padding:14px;background:var(--text-primary);color:var(--bg-primary);font-size:15px;font-weight:600;border-radius:var(--radius);transition:var(--transition);letter-spacing:-.2px}.login-btn:hover{background:var(--accent-hover);transform:translateY(-1px);box-shadow:0 4px 12px rgba(255,255,255,.08)}.login-btn:active{transform:translateY(0)}.login-error{margin-top:16px;font-size:13px;color:var(--danger);min-height:20px}
.chat-app{display:flex;height:100vh;overflow:hidden}.sidebar{width:260px;min-width:260px;background:var(--bg-secondary);border-right:1px solid var(--border);display:flex;flex-direction:column;transition:var(--transition);z-index:50}.sidebar-header{padding:16px 20px;border-bottom:1px solid var(--border);display:flex;align-items:center;justify-content:space-between}.sidebar-header h2{font-size:15px;font-weight:600;letter-spacing:-.2px}.sidebar-header button{width:32px;height:32px;display:flex;align-items:center;justify-content:center;border-radius:var(--radius-sm);transition:var(--transition);color:var(--text-secondary)}.sidebar-header button:hover{background:var(--bg-hover);color:var(--text-primary)}.sidebar-model{padding:12px 20px;border-bottom:1px solid var(--border)}.sidebar-model select{width:100%;padding:10px 12px;background:var(--bg-tertiary);border:1px solid var(--border);border-radius:var(--radius-sm);color:var(--text-primary);font-size:13px;cursor:pointer;transition:var(--transition);appearance:none;background-image:url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='12' fill='%236b6b6b' viewBox='0 0 16 16'%3E%3Cpath d='M8 11L3 6h10z'/%3E%3C/svg%3E");background-repeat:no-repeat;background-position:right 12px center}.sidebar-model select:focus{border-color:var(--border-light)}.sidebar-model select option{background:var(--bg-tertiary);color:var(--text-primary)}.sidebar-body{flex:1;overflow-y:auto;padding:12px}.sidebar-empty{text-align:center;padding:40px 20px;color:var(--text-tertiary);font-size:13px;line-height:1.6}.sidebar-footer{padding:16px 20px;border-top:1px solid var(--border)}.sidebar-footer button{width:100%;padding:10px;background:var(--bg-tertiary);border:1px solid var(--border);border-radius:var(--radius-sm);font-size:13px;color:var(--text-secondary);transition:var(--transition);display:flex;align-items:center;justify-content:center;gap:8px}.sidebar-footer button:hover{background:var(--bg-hover);color:var(--text-primary);border-color:var(--border-light)}
.chat-main{flex:1;display:flex;flex-direction:column;min-width:0}.chat-header{padding:14px 24px;border-bottom:1px solid var(--border);display:flex;align-items:center;gap:12px;background:var(--bg-primary)}.chat-header .menu-btn{display:none;width:36px;height:36px;align-items:center;justify-content:center;border-radius:var(--radius-sm);transition:var(--transition);color:var(--text-secondary)}.chat-header .menu-btn:hover{background:var(--bg-hover);color:var(--text-primary)}.chat-header-title{font-size:15px;font-weight:500;color:var(--text-secondary)}.messages-area{flex:1;overflow-y:auto;padding:24px 0;scroll-behavior:smooth}.messages-inner{max-width:780px;margin:0 auto;padding:0 24px}.empty-state{display:flex;flex-direction:column;align-items:center;justify-content:center;height:100%;text-align:center;padding:40px 24px}.empty-state .logo{width:56px;height:56px;background:var(--bg-tertiary);border:1px solid var(--border);border-radius:16px;display:flex;align-items:center;justify-content:center;margin-bottom:20px}.empty-state .logo svg{width:28px;height:28px;color:var(--text-secondary)}.empty-state h3{font-size:20px;font-weight:600;margin-bottom:8px;letter-spacing:-.3px}.empty-state p{font-size:14px;color:var(--text-tertiary);max-width:360px;line-height:1.5}.message{padding:20px 0;animation:msgIn .3s ease}@keyframes msgIn{from{opacity:0;transform:translateY(6px)}to{opacity:1;transform:translateY(0)}}.message+.message{border-top:1px solid var(--border)}.message-header{display:flex;align-items:center;gap:10px;margin-bottom:10px}.message-avatar{width:28px;height:28px;border-radius:8px;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:600;flex-shrink:0}.message-avatar.user{background:var(--bg-active);color:var(--text-primary)}.message-avatar.assistant{background:var(--bg-tertiary);color:var(--text-secondary);border:1px solid var(--border)}.message-name{font-size:13px;font-weight:600;color:var(--text-secondary)}.message-body{font-size:15px;line-height:1.75;color:var(--text-primary);word-wrap:break-word;overflow-wrap:break-word}.message-body p{margin-bottom:12px}.message-body p:last-child{margin-bottom:0}.message-body h1,.message-body h2,.message-body h3,.message-body h4{margin:20px 0 10px;font-weight:600;letter-spacing:-.2px}.message-body h1{font-size:22px}.message-body h2{font-size:19px}.message-body h3{font-size:16px}.message-body ul,.message-body ol{margin:8px 0 12px 20px}.message-body li{margin-bottom:4px}.message-body blockquote{border-left:3px solid var(--border-light);padding:4px 0 4px 16px;margin:12px 0;color:var(--text-secondary)}.message-body table{border-collapse:collapse;margin:12px 0;width:100%;font-size:14px}.message-body th,.message-body td{border:1px solid var(--border);padding:8px 12px;text-align:left}.message-body th{background:var(--bg-tertiary);font-weight:600}.message-body code{background:var(--bg-tertiary);padding:2px 6px;border-radius:4px;font-family:var(--font-mono);font-size:13px;border:1px solid var(--border)}.message-body pre{margin:12px 0;border-radius:var(--radius);overflow:hidden;border:1px solid var(--border);background:var(--bg-secondary);position:relative}.message-body pre code{display:block;padding:16px 20px;overflow-x:auto;background:transparent;border:none;font-size:13px;line-height:1.6}.code-header{display:flex;align-items:center;justify-content:space-between;padding:8px 12px;background:var(--bg-tertiary);border-bottom:1px solid var(--border);font-size:12px;color:var(--text-tertiary)}.copy-btn{padding:4px 10px;border-radius:6px;font-size:12px;color:var(--text-secondary);transition:var(--transition);display:flex;align-items:center;gap:4px}.copy-btn:hover{background:var(--bg-hover);color:var(--text-primary)}.message-body a{color:var(--accent);text-decoration:underline;text-underline-offset:2px}.message-body a:hover{color:var(--accent-hover)}.message-body hr{border:none;border-top:1px solid var(--border);margin:16px 0}.message-body img{max-width:100%;border-radius:var(--radius-sm)}.message-body strong{font-weight:600}.message-actions{display:flex;gap:4px;margin-top:12px;opacity:0;transition:var(--transition)}.message:hover .message-actions{opacity:1}.message-actions button{padding:6px 10px;border-radius:6px;font-size:12px;color:var(--text-tertiary);transition:var(--transition);display:flex;align-items:center;gap:4px}.message-actions button:hover{background:var(--bg-hover);color:var(--text-secondary)}.typing-indicator{display:inline-flex;align-items:center;gap:4px;padding:4px 0}.typing-indicator span{width:6px;height:6px;border-radius:50%;background:var(--text-tertiary);animation:typing 1.4s infinite ease-in-out}.typing-indicator span:nth-child(2){animation-delay:.2s}.typing-indicator span:nth-child(3){animation-delay:.4s}@keyframes typing{0%,60%,100%{opacity:.3;transform:scale(.8)}30%{opacity:1;transform:scale(1)}.error-bubble{background:rgba(239,68,68,.08);border:1px solid rgba(239,68,68,.2);border-radius:var(--radius);padding:12px 16px;color:var(--danger);font-size:14px;margin:8px 0;display:flex;align-items:center;gap:8px}.input-area{padding:16px 24px 24px;background:var(--bg-primary)}.input-wrap{max-width:780px;margin:0 auto;position:relative;background:var(--bg-secondary);border:1px solid var(--border);border-radius:var(--radius-lg);transition:var(--transition);box-shadow:var(--shadow)}.input-wrap:focus-within{border-color:var(--border-light)}.input-wrap textarea{width:100%;padding:16px 56px 16px 20px;font-size:15px;line-height:1.5;resize:none;min-height:52px;max-height:200px;color:var(--text-primary);background:transparent}.input-wrap textarea::placeholder{color:var(--text-tertiary)}.send-btn{position:absolute;right:10px;bottom:10px;width:36px;height:36px;background:var(--text-primary);color:var(--bg-primary);border-radius:10px;display:flex;align-items:center;justify-content:center;transition:var(--transition)}.send-btn:hover{background:var(--accent-hover);transform:scale(1.05)}.send-btn:disabled{opacity:.3;cursor:not-allowed;transform:none}.send-btn.stop{background:var(--danger);color:#fff}.send-btn.stop:hover{background:#dc2626}.input-hint{text-align:center;margin-top:8px;font-size:12px;color:var(--text-tertiary)}.hidden{display:none!important}
@media(max-width:768px){.sidebar{position:fixed;left:0;top:0;bottom:0;transform:translateX(-100%);box-shadow:var(--shadow-lg)}.sidebar.open{transform:translateX(0)}.chat-header .menu-btn{display:flex}.messages-inner{padding:0 16px}.input-area{padding:12px 16px 16px}.overlay{display:none;position:fixed;inset:0;background:rgba(0,0,0,.5);z-index:40}.overlay.active{display:block}}
.loading-spinner{display:inline-block;width:18px;height:18px;border:2px solid var(--border);border-top-color:var(--text-secondary);border-radius:50%;animation:spin .6s linear infinite}@keyframes spin{to{transform:rotate(360deg)}}
</style>
</head>
<body>
<div id="loginPage" class="login-page"><div class="login-card"><h1>AI Chat</h1><p>Enter your NVIDIA API key to get started</p><div class="login-input-wrap"><input type="password" id="apiKeyInput" placeholder="nvapi-..." autocomplete="off" spellcheck="false"/></div><button class="login-btn" id="guestBtn" onclick="handleGuest()">Continue as Guest</button><div class="login-error" id="loginError"></div></div></div>
<div id="chatApp" class="chat-app hidden"><div class="overlay" id="overlay" onclick="toggleSidebar()"></div><aside class="sidebar" id="sidebar"><div class="sidebar-header"><h2>AI Chat</h2><button onclick="toggleSidebar()" title="Close sidebar">×</button></div><div class="sidebar-model"><select id="modelSelect"></select></div><div class="sidebar-body"><div class="sidebar-empty"><p>Start a conversation.<br/>Your messages stay in this session only.</p></div></div><div class="sidebar-footer"><button onclick="clearConversation()">Clear conversation</button></div></aside><main class="chat-main"><header class="chat-header"><button class="menu-btn" onclick="toggleSidebar()">☰</button><span class="chat-header-title" id="headerTitle">New conversation</span></header><div class="messages-area" id="messagesArea"><div class="messages-inner" id="messagesInner"><div class="empty-state" id="emptyState"><div class="logo">AI</div><h3>How can I help you today?</h3><p>Ask me anything. I can help with code, writing, analysis, math, and more.</p></div></div></div><div class="input-area"><div class="input-wrap"><textarea id="chatInput" rows="1" placeholder="Type your message..." onkeydown="handleKey(event)" oninput="autoResize(this)"></textarea><button class="send-btn" id="sendBtn" onclick="sendMessage()" disabled>→</button></div><div class="input-hint">Shift + Enter for newline · Enter to send</div></div></main></div>
<script>
let isStreaming=false,abortController=null;
marked.setOptions({breaks:true,gfm:true});
async function handleGuest(){const key=document.getElementById('apiKeyInput').value.trim(),errEl=document.getElementById('loginError');if(!key){errEl.textContent='Please enter your NVIDIA API key.';return}errEl.textContent='';try{const res=await fetch('/api/key',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({key})}),data=await res.json();if(!data.ok){errEl.textContent=data.error||'Failed to set key.';return}document.getElementById('loginPage').classList.add('hidden');document.getElementById('chatApp').classList.remove('hidden');await loadModels();document.getElementById('chatInput').focus()}catch(e){errEl.textContent='Network error. Please try again.'}}
async function loadModels(){try{const res=await fetch('/api/models'),data=await res.json(),sel=document.getElementById('modelSelect');sel.innerHTML='';data.models.forEach(m=>{const opt=document.createElement('option');opt.value=m.id;opt.textContent=m.name;if(m.id===data.default)opt.selected=true;sel.appendChild(opt)})}catch(e){}}
function toggleSidebar(){document.getElementById('sidebar').classList.toggle('open');document.getElementById('overlay').classList.toggle('active')}
function handleKey(e){if(e.key==='Enter'&&!e.shiftKey){e.preventDefault();sendMessage()}}
function autoResize(el){el.style.height='auto';el.style.height=Math.min(el.scrollHeight,200)+'px';document.getElementById('sendBtn').disabled=!el.value.trim()&&!isStreaming}
function scrollToBottom(){const area=document.getElementById('messagesArea');requestAnimationFrame(()=>area.scrollTop=area.scrollHeight)}
function hideEmptyState(){const el=document.getElementById('emptyState');if(el)el.remove()}
function addUserMessage(text){hideEmptyState();const inner=document.getElementById('messagesInner'),div=document.createElement('div');div.className='message';div.innerHTML=`<div class="message-header"><div class="message-avatar user">U</div><span class="message-name">You</span></div><div class="message-body">${escapeHtml(text).replace(/\n/g,'<br>')}</div>`;inner.appendChild(div);scrollToBottom()}
function addAssistantMessage(){hideEmptyState();const inner=document.getElementById('messagesInner'),div=document.createElement('div');div.className='message';div.id='currentAssistant';div.innerHTML='<div class="message-header"><div class="message-avatar assistant">AI</div><span class="message-name">Assistant</span></div><div class="message-body" id="assistantBody"><div class="typing-indicator"><span></span><span></span><span></span></div></div><div class="message-actions" id="assistantActions" style="display:none"><button onclick="copyMessage(this)">Copy</button><button onclick="regenerateResponse()">Regenerate</button></div>';inner.appendChild(div);scrollToBottom();return div}
function addErrorMessage(text){const inner=document.getElementById('messagesInner'),div=document.createElement('div');div.className='error-bubble';div.textContent=text;inner.appendChild(div);scrollToBottom()}
function escapeHtml(str){return str.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;')}
async function sendMessage(){if(isStreaming){stopGenerating();return}const input=document.getElementById('chatInput'),text=input.value.trim();if(!text)return;input.value='';autoResize(input);document.getElementById('headerTitle').textContent=text.slice(0,40)+(text.length>40?'...':'');addUserMessage(text);const msgDiv=addAssistantMessage(),body=document.getElementById('assistantBody');isStreaming=true;updateSendButton();const model=document.getElementById('modelSelect').value;abortController=new AbortController();try{const res=await fetch('/api/chat',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({model,message:text}),signal:abortController.signal});if(!res.ok){const err=await res.json().catch(()=>({}));addErrorMessage(err.error||`Server error (${res.status})`);msgDiv.remove();finishStreaming();return}const reader=res.body.getReader(),decoder=new TextDecoder();let fullContent='',buffer='';while(true){const {done,value}=await reader.read();if(done)break;buffer+=decoder.decode(value,{stream:true});const lines=buffer.split('\n');buffer=lines.pop()||'';for(const line of lines){if(!line.startsWith('data: '))continue;const raw=line.slice(6).trim();if(raw==='[DONE]'){finishStreaming();break}try{const data=JSON.parse(raw);if(data.token){fullContent+=data.token;body.innerHTML=marked.parse(fullContent);scrollToBottom()}if(data.error){body.innerHTML='';addErrorMessage(data.error);msgDiv.remove()}if(data.done)finishStreaming()}catch(e){}}}}catch(e){if(e.name!=='AbortError'){body.innerHTML='';addErrorMessage('Connection lost. Please try again.');msgDiv.remove()}}finishStreaming()}
function stopGenerating(){if(abortController)abortController.abort();finishStreaming()}
function finishStreaming(){isStreaming=false;abortController=null;updateSendButton();const actions=document.getElementById('assistantActions');if(actions)actions.style.display='flex';const body=document.getElementById('assistantBody');if(body&&body.querySelector('.typing-indicator'))body.innerHTML='<p style="color:var(--text-tertiary)">Response stopped.</p>'}
function updateSendButton(){const btn=document.getElementById('sendBtn');if(isStreaming){btn.className='send-btn stop';btn.disabled=false;btn.textContent='■'}else{btn.className='send-btn';btn.disabled=!document.getElementById('chatInput').value.trim();btn.textContent='→'}}
async function clearConversation(){try{await fetch('/api/clear',{method:'POST'})}catch(e){}document.getElementById('messagesInner').innerHTML='<div class="empty-state" id="emptyState"><div class="logo">AI</div><h3>How can I help you today?</h3><p>Ask me anything. I can help with code, writing, analysis, math, and more.</p></div>';document.getElementById('headerTitle').textContent='New conversation'}
async function regenerateResponse(){if(isStreaming)return;try{await fetch('/api/regenerate',{method:'POST'})}catch(e){}const msgs=document.querySelectorAll('#messagesInner .message');if(msgs.length>=2)msgs[msgs.length-1].remove();const allMsgs=document.querySelectorAll('#messagesInner .message');if(!allMsgs.length)return;const lastUser=allMsgs[allMsgs.length-1],userText=lastUser.querySelector('.message-body').innerText;lastUser.remove();const input=document.getElementById('chatInput');input.value=userText;sendMessage()}
function copyMessage(btn){const msgDiv=btn.closest('.message'),body=msgDiv.querySelector('.message-body');navigator.clipboard.writeText(body.innerText)}
document.getElementById('apiKeyInput').addEventListener('keydown',e=>{if(e.key==='Enter')handleGuest()});document.getElementById('chatInput').addEventListener('input',function(){document.getElementById('sendBtn').disabled=!this.value.trim()&&!isStreaming});
</script>
</body>
</html>
"""

if __name__ == "__main__":
    app.run(host="0.0.0.0", port=8800, debug=False)
