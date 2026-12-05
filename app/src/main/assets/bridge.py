#!/usr/bin/env python3
# Replix bridge
# ------------
# Reads the bot account's Instagram conversations (including big groups, where the Instagram app
# only posts "10 new messages" and no text) and asks the Replix app on this same phone for a reply.
# Everything stays on the phone. No server, no cloud, no account password leaves the device.
#
# How it listens:
#   1. realtime  - Instagram's MQTT connection, a message arrives in about a second
#   2. safety    - a slow HTTP check every couple of minutes, in case realtime missed something
#   3. polling   - the fallback if realtime is not available in the installed version
#
# First run:  python ~/bridge.py      (it asks for the username and password once)
# Later runs: python ~/bridge.py
# Stop:       Ctrl+C
#
# Optional: to start it without typing the password, put the password alone in
# ~/.replix_pass and run:  chmod 600 ~/.replix_pass

import json
import os
import queue
import socket
import sys
import time
import getpass
import threading
import urllib.request
import urllib.error

BASE = "http://127.0.0.1:__PORT__"
TOKEN = "__TOKEN__"

HOME = os.path.expanduser("~")
SESSION = os.path.join(HOME, ".replix_session.json")
USERNAME_FILE = os.path.join(HOME, ".replix_user")
PASS_FILE = os.path.join(HOME, ".replix_pass")
THREADS_FILE = os.path.join(HOME, ".replix_threads.json")
SEEN_FILE = os.path.join(HOME, ".replix_seen.json")

POLL_SECONDS = 30       # fallback poll, only used when realtime is not running
SAFETY_SECONDS = 120    # safety check while realtime is connected
REALTIME_ON = True
MIN_GAP = 3.0           # seconds between two replies
BACKOFF_SECONDS = 900   # pause after Instagram refuses a send
SOCKET_TIMEOUT = 5.0    # realtime read timeout, so pings and safety checks still happen

work_q = queue.Queue()
names = {}
recent_sent = {}   # text -> time, so the bot never answers its own reply


def load_json(path, default):
    try:
        with open(path, "r", encoding="utf-8") as f:
            return json.load(f)
    except Exception:
        return default


def save_json(path, data):
    try:
        with open(path, "w", encoding="utf-8") as f:
            json.dump(data, f)
    except Exception as e:
        print("could not save", path, ":", e)


# ---------- talking to the app ----------

def app_request(path, body=None):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method="POST" if data else "GET")
    req.add_header("X-Replix-Token", TOKEN)
    if data:
        req.add_header("Content-Type", "application/json")
    with urllib.request.urlopen(req, timeout=25) as r:
        return json.loads(r.read().decode("utf-8"))


def ping():
    try:
        app_request("/ping")
        return True
    except Exception as e:
        print("[!] Replix app not reachable:", e)
        return False


def app_reply(sender, text, conv, is_group):
    try:
        return app_request("/msg", {"sender": sender, "text": text, "conv": conv, "group": is_group}).get("reply")
    except urllib.error.URLError as e:
        print("[!] Replix app not reachable:", e)
        return None
    except Exception as e:
        print("[!] bridge error:", e)
        return None


def apply_settings():
    """The app owns the intervals, so he changes them there and restarts this script."""
    global POLL_SECONDS, SAFETY_SECONDS, REALTIME_ON
    env = os.environ.get("REPLIX_POLL", "").strip()
    if env:
        try:
            POLL_SECONDS = max(3, int(env))
        except ValueError:
            print("REPLIX_POLL is not a number, ignoring it")
    try:
        cfg = app_request("/config")
        if cfg.get("poll"):
            if not env:
                POLL_SECONDS = max(3, int(cfg["poll"]))
        if cfg.get("safety"):
            SAFETY_SECONDS = max(30, int(cfg["safety"]))
        REALTIME_ON = bool(cfg.get("realtime", True))
    except Exception:
        pass
    print("Fallback poll:", POLL_SECONDS, "s | safety check:", SAFETY_SECONDS, "s | realtime:", "on" if REALTIME_ON else "off")


# ---------- environment report ----------

def realtime_available():
    try:
        from instagrapi.realtime import RealtimeClient  # noqa: F401
        from instagrapi.realtime.mqttot import SocketMQTToTTransport  # noqa: F401
        from instagrapi.realtime.client import REALTIME_HOST  # noqa: F401
        return True
    except Exception:
        return False


def report_env():
    try:
        import instagrapi
        print("instagrapi", getattr(instagrapi, "__version__", "unknown"))
    except Exception:
        print("[!] instagrapi is not installed. In Termux run:")
        print("    python -m pip install -U instagrapi")
        sys.exit(1)
    if realtime_available():
        print("realtime: available")
    else:
        print("realtime: NOT in this version")
        print("    to upgrade: python -m pip install -U instagrapi")


# ---------- login ----------

def challenge_code_handler(username, choice):
    print("\nInstagram wants to confirm it is you (%s)." % choice)
    try:
        return input("Code Instagram sent you: ").strip()
    except EOFError:
        return ""


def explain(e):
    """'stop' for something only he can clear in the Instagram app, 'wait' for a pause."""
    name = e.__class__.__name__
    if name in ("ChallengeRequired", "CheckpointRequired"):
        print("\n[!] Instagram wants a confirmation for this account.")
        print("    Open the Instagram app on this phone, clear the 'confirm it is you' prompt,")
        print("    then start the bridge again.")
        return "stop"
    if name in ("LoginRequired", "ClientLoginRequired"):
        print("\n[!] The session is no longer valid. Start the bridge again and log in once.")
        return "stop"
    if name in ("ClientForbiddenError", "PleaseWaitFewMinutes", "RateLimitError"):
        print("\n[!] Instagram is refusing actions for a while. Pausing 15 minutes.")
        print("    This is the account being rate limited, not a crash. Leave the bridge running.")
        return "wait"
    print("\n[!]", name, ":", e)
    return "wait"


def connect():
    try:
        from instagrapi import Client
    except Exception:
        print("[!] instagrapi is not installed. In Termux run:")
        print("    python -m pip install -U instagrapi")
        sys.exit(1)

    cl = Client()
    cl.delay_range = [1, 3]
    cl.challenge_code_handler = challenge_code_handler

    if os.path.exists(SESSION):
        cl.load_settings(SESSION)

    user = ""
    if os.path.exists(USERNAME_FILE):
        try:
            user = open(USERNAME_FILE, "r", encoding="utf-8").read().strip()
        except Exception:
            user = ""
    if not user:
        user = input("Bot account username: ").strip()
        try:
            with open(USERNAME_FILE, "w", encoding="utf-8") as f:
                f.write(user)
        except Exception:
            pass

    password = ""
    if os.path.exists(PASS_FILE):
        try:
            password = open(PASS_FILE, "r", encoding="utf-8").read().strip()
        except Exception:
            password = ""
    if not password:
        password = getpass.getpass("Password (hidden): ")

    cl.login(user, password)
    try:
        cl.dump_settings(SESSION)
    except Exception as e:
        print("[!] could not save the session:", e)
    print("Logged in as", user)
    return cl


# ---------- conversations ----------

def pick_threads(cl):
    threads = cl.direct_threads(amount=20)
    print("\nYour conversations:")
    for i, t in enumerate(threads):
        people = ", ".join(u.username for u in t.users[:3])
        title = t.title or people or str(t.id)
        print("  [%d] %s%s" % (i, title, "   (group)" if len(t.users) > 1 else ""))
    raw = input("\nNumbers to watch, separated by spaces (e.g. 0 3): ").strip()
    picks = []
    for part in raw.replace(",", " ").split():
        try:
            i = int(part)
        except ValueError:
            continue
        if 0 <= i < len(threads):
            t = threads[i]
            people = ", ".join(u.username for u in t.users[:3])
            picks.append({"id": str(t.id), "title": t.title or people or str(t.id)})
    return picks


def username_of(cl, user_id):
    key = str(user_id or "")
    if not key:
        return ""
    if key in names:
        return names[key]
    try:
        who = cl.username_from_user_id(key)
    except Exception:
        who = ""
    if who:
        names[key] = who
    return who


def handle_new(cl, watched, seen, thread_id, item_id, text, user_id):
    """One place where a new message becomes a reply, whatever brought it in."""
    tid = str(thread_id)
    if tid not in watched:
        return
    if not text:
        return
    if str(user_id or "") == str(cl.user_id):
        return
    if text in recent_sent and time.time() - recent_sent[text] < 180:
        return
    ids = seen.setdefault(tid, [])
    if str(item_id) in ids:
        return
    ids.append(str(item_id))
    if len(ids) > 400:
        del ids[: len(ids) - 400]
    who = username_of(cl, user_id) or watched[tid]
    work_q.put((tid, who, text, watched[tid]))


def sender_loop(cl):
    """Replies are built and sent here, so the listener never blocks on a slow answer."""
    while True:
        job = work_q.get()
        if job is None:
            return
        tid, who, text, conv = job
        print("[%s] %s: %s" % (conv, who, text[:90]))
        reply = app_reply(who, text, conv, True)
        if not reply:
            print("    (no reply from the app)")
            continue
        try:
            cl.direct_answer(tid, reply)
            recent_sent[reply] = time.time()
            if len(recent_sent) > 200:
                for k in [k for k, v in recent_sent.items() if time.time() - v > 600]:
                    recent_sent.pop(k, None)
            print("    ->", reply[:90])
        except Exception as e:
            if explain(e) == "stop":
                return
            time.sleep(BACKOFF_SECONDS)
        time.sleep(MIN_GAP)


# ---------- polling (fallback and safety check) ----------

def poll_once(cl, threads, seen):
    for t in threads:
        tid = t["id"]
        try:
            msgs = cl.direct_messages(tid, amount=15)
        except Exception as e:
            if explain(e) == "stop":
                return False
            continue
        ids = seen.setdefault(tid, [])
        fresh = [m for m in msgs if str(m.id) not in ids]
        fresh.sort(key=lambda m: m.timestamp)
        first_look = len(ids) == 0
        for m in fresh:
            if first_look:
                ids.append(str(m.id))       # do not answer the backlog on the first look
                continue
            handle_new(cl, {tid: t.get("title", tid)}, seen, tid, m.id, (m.text or "").strip(), m.user_id)
    save_json(SEEN_FILE, seen)
    return True


def poll_session(cl, threads, seen):
    print("\nPolling every %d seconds. Ctrl+C to stop.\n" % POLL_SECONDS)
    while True:
        if not poll_once(cl, threads, seen):
            return
        time.sleep(POLL_SECONDS)


# ---------- realtime ----------

def realtime_open(cl, threads, seen, watched):
    from instagrapi.realtime.mqttot import SocketMQTToTTransport
    from instagrapi.realtime.client import REALTIME_HOST

    transport = SocketMQTToTTransport(REALTIME_HOST, timeout=SOCKET_TIMEOUT)
    rt = cl.realtime_connect(transport)

    def on_message(payload):
        try:
            msg = payload.get("message") if isinstance(payload, dict) else None
            if not isinstance(msg, dict):
                return
            handle_new(cl, watched, seen,
                       msg.get("thread_id"), msg.get("item_id") or msg.get("id"),
                       str(msg.get("text") or "").strip(), msg.get("user_id"))
        except Exception as e:
            print("[!] realtime event:", e)

    rt.on("message", on_message)
    rt.direct_subscribe()
    print("Realtime connected, messages arrive as they are sent.")
    return rt


def realtime_session(cl, threads, seen, watched):
    """Returns True when it ended cleanly, False when realtime gave up and polling takes over."""
    rt = None
    fails = 0
    last_ping = 0.0
    last_safety = time.time()
    print("\nListening in realtime. Ctrl+C to stop.\n")
    while True:
        try:
            if rt is None:
                rt = realtime_open(cl, threads, seen, watched)
                fails = 0
                last_ping = time.time()
            rt.read_once()
        except KeyboardInterrupt:
            raise
        except TimeoutError:
            pass
        except Exception as e:
            if explain(e) == "stop":
                return True
            print("[!] realtime:", e.__class__.__name__, e)
            try:
                cl.realtime_disconnect()
            except Exception:
                pass
            rt = None
            fails += 1
            if fails >= 2:
                print("[!] realtime failed twice, using the fallback poll for this session.")
                return False
            time.sleep(5)
            continue

        now = time.time()
        if rt is not None and now - last_ping >= 60:
            try:
                rt.ping()
            except TimeoutError:
                pass
            except Exception as e:
                print("[!] ping:", e.__class__.__name__)
            last_ping = now
        if now - last_safety >= SAFETY_SECONDS:
            try:
                poll_once(cl, threads, seen)
            except Exception as e:
                print("[!] safety check:", e)
            last_safety = now


def keep_awake():
    """Termux wake lock, so Android does not freeze the session when the screen goes off."""
    try:
        import subprocess
        subprocess.run(["termux-wake-lock"], check=False)
        print("Wake lock on.")
    except Exception:
        print("(termux-wake-lock not available, that is fine)")


def main():
    print("Replix bridge, talking to the app on", BASE)
    report_env()
    if not ping():
        print("[!] Start the app first, and turn on 'Direct bridge' in it.")
        print("    The app must stay running for the bridge to work.")
        sys.exit(1)
    apply_settings()
    keep_awake()

    cl = connect()

    threads = load_json(THREADS_FILE, [])
    if not threads:
        threads = pick_threads(cl)
        if not threads:
            print("Nothing picked, stopping.")
            return
        save_json(THREADS_FILE, threads)
        print("Watching:", ", ".join(t["title"] for t in threads))
        print("(to change this later, delete ~/.replix_threads.json and start again)")

    seen = load_json(SEEN_FILE, {})
    watched = {str(t["id"]): t.get("title", str(t["id"])) for t in threads}

    sender = threading.Thread(target=sender_loop, args=(cl,), daemon=True)
    sender.start()

    done = False
    if REALTIME_ON and realtime_available():
        done = realtime_session(cl, threads, seen, watched)
    if not done:
        if REALTIME_ON and not realtime_available():
            print("(realtime is not available in this instagrapi version)")
        poll_session(cl, threads, seen)


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        print("\nStopped.")
