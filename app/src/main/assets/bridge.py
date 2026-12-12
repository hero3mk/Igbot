#!/usr/bin/env python3
# Replix bridge
# ------------
# Reads the bot account's Instagram conversations (including big groups, where the Instagram app
# only posts "10 new messages" and no text) and asks the Replix app on this same phone for a reply.
# Everything stays on the phone. No server, no cloud, no account password leaves the device.
#
# How it listens:
#   1. realtime  - Instagram's MQTT connection, a message arrives in about a second
#   2. safety    - a slow HTTP check every few minutes (2/5/10/30, set in the app), in case realtime
#                  missed something
#   3. polling   - the fallback if realtime is not available in the installed version
#
# Written to survive instagrapi renames: every attribute of a thread, message or user is read
# with getattr and a fallback, so a field that moved does not stop the bot.
#
# First run:  python ~/bridge.py      (it asks for the username and password once)
# Later runs: python ~/bridge.py
# Stop:       Ctrl+C

import gzip
import json
import os
import queue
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
SAFETY_SECONDS = 600    # safety check while realtime is connected (default 10 minutes)
REALTIME_ON = True
MIN_GAP = 3.0           # seconds between two replies
BACKOFF_SECONDS = 900   # pause after Instagram refuses a send
SOCKET_TIMEOUT = 5.0    # realtime read timeout, so pings and safety checks still happen
THREADS_TO_LIST = 30    # how many conversations to show when picking

work_q = queue.Queue()
names = {}
recent_sent = {}   # text -> time, so the bot never answers its own reply


# ---------- how much mobile data this uses ----------
# Instagram answers gzipped, so the decoded body is measured and gzipped again: that is the size of
# what actually crossed the network, within a few percent. The live connection is counted per packet.
STAT = {"day": time.strftime("%Y-%m-%d"), "rx": 0, "tx": 0}
STAT_LOCK = threading.Lock()


def add_bytes(rx=0, tx=0):
    with STAT_LOCK:
        d = time.strftime("%Y-%m-%d")
        if d != STAT["day"]:
            STAT["day"] = d
            STAT["rx"] = 0
            STAT["tx"] = 0
        STAT["rx"] += max(0, int(rx))
        STAT["tx"] += max(0, int(tx))


def stat_snapshot():
    with STAT_LOCK:
        return STAT["day"], STAT["rx"], STAT["tx"]


def _wire_bytes(resp):
    """Bytes this reply cost on the network: the body as it was sent, plus its headers."""
    body = getattr(resp, "content", b"") or b""
    n = len(body)
    try:
        if body and "gzip" in (resp.headers.get("content-encoding") or "").lower():
            n = len(gzip.compress(body, 6))
    except Exception:
        pass
    try:
        n += 30 + sum(len(str(k)) + len(str(v)) + 4 for k, v in resp.headers.items())
    except Exception:
        n += 400
    return n


def count_http(cl):
    """Count what instagrapi sends and receives, so the app can show today's total."""
    for name in ("private", "public"):
        sess = getattr(cl, name, None)
        send = getattr(sess, "send", None)
        if sess is None or send is None or getattr(sess, "_replix_counted", False):
            continue

        def counted(request, _send=send, **kw):
            resp = _send(request, **kw)
            try:
                tx = len(request.url) + 40
                body = getattr(request, "body", None)
                if body:
                    tx += len(body if isinstance(body, (bytes, bytearray)) else str(body).encode())
                for k, v in (getattr(request, "headers", None) or {}).items():
                    tx += len(str(k)) + len(str(v)) + 4
                add_bytes(rx=_wire_bytes(resp), tx=tx)
            except Exception:
                pass
            return resp

        try:
            sess.send = counted
            sess._replix_counted = True
        except Exception:
            pass


def stats_loop():
    """Tell the app the running total every half minute, so the card shows real numbers."""
    while True:
        time.sleep(30)
        try:
            day, rx, tx = stat_snapshot()
            app_request("/stats", {"day": day, "rx": rx, "tx": tx})
        except Exception:
            pass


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


# ---------- reading instagrapi objects without trusting field names ----------

def pick(obj, *attrs, default=""):
    for a in attrs:
        try:
            v = getattr(obj, a)
        except Exception:
            continue
        if v is None:
            continue
        if isinstance(v, str) and not v.strip():
            continue
        return v
    return default


def user_name(u):
    if isinstance(u, str):
        return u.strip()
    v = pick(u, "username", "username_str", default="")
    return str(v).strip()


def thread_users(t):
    users = pick(t, "users", "participants", default=[])
    if not isinstance(users, (list, tuple)):
        return []
    return [x for x in users if x is not None]


def thread_id(t):
    v = pick(t, "id", "thread_id", "pk", default="")
    return str(v)


def thread_title(t):
    v = pick(t, "thread_title", "title", "name", "thread_name", default="")
    if isinstance(v, str) and v.strip():
        return v.strip()
    people = [user_name(u) for u in thread_users(t)]
    people = [p for p in people if p]
    if people:
        return ", ".join(people[:3])
    return thread_id(t)


def thread_is_group(t):
    flag = pick(t, "is_group", default=None)
    if isinstance(flag, bool):
        return flag
    return len(thread_users(t)) > 1


def thread_meta(t):
    bits = []
    people = [user_name(u) for u in thread_users(t)]
    people = [p for p in people if p]
    if people:
        bits.append(", ".join("@" + p for p in people[:3]))
    if thread_is_group(t):
        bits.append("group")
    if pick(t, "muted", default=False) is True:
        bits.append("muted")
    when = pick(t, "last_activity_at", "last_activity", default=None)
    if when:
        bits.append(str(when)[:16])
    return "   ".join(bits)


def msg_id(m):
    v = pick(m, "id", "item_id", "pk", default="")
    return str(v)


def msg_text(m):
    v = pick(m, "text", default="")
    return str(v).strip() if isinstance(v, str) else ""


def msg_user(m):
    v = pick(m, "user_id", "sender_id", default=None)
    return None if v is None else str(v)


def msg_mine(m):
    flag = pick(m, "is_sent_by_viewer", default=None)
    return flag is True


def msg_order(m):
    return str(pick(m, "timestamp", "created_at", default=""))


def tid_arg(tid):
    s = str(tid)
    return int(s) if s.isdigit() else s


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


def app_reply(sender, text, conv, is_group, sender_id=""):
    try:
        return app_request("/msg", {"sender": sender, "text": text, "conv": conv, "group": is_group, "sender_id": str(sender_id or "")}).get("reply")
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
        if cfg.get("poll") and not env:
            POLL_SECONDS = max(3, int(cfg["poll"]))
        if cfg.get("safety"):
            SAFETY_SECONDS = max(60, int(cfg["safety"]) * 60)
        REALTIME_ON = bool(cfg.get("realtime", True))
    except Exception:
        pass
    print("Fallback poll:", POLL_SECONDS, "s | safety check:", SAFETY_SECONDS, "s | realtime:", "on" if REALTIME_ON else "off")


# ---------- environment report ----------

def realtime_available():
    try:
        from instagrapi.realtime import RealtimeClient  # noqa: F401
        from instagrapi.realtime.mqttot import SocketMQTToTTransport  # noqa: F401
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
    try:
        cl.delay_range = [1, 3]
    except Exception:
        pass
    try:
        cl.challenge_code_handler = challenge_code_handler
    except Exception:
        pass

    have_session = False
    if os.path.exists(SESSION):
        try:
            cl.load_settings(SESSION)
            have_session = True
        except Exception as e:
            print("[!] could not load the saved session:", e)

    if have_session:
        # the session already carries the device fingerprint and cookies: prove it still works
        # before asking for a password, so a crash later never costs another login
        try:
            cl.account_info()
            print("Reusing the saved session, no password needed.")
            return cl
        except Exception as e:
            print("Saved session did not work (%s), logging in again." % e.__class__.__name__)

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
        print("Session saved in", SESSION, "- next time no password is needed.")
    except Exception as e:
        print("[!] could not save the session:", e)
    print("Logged in as", user)
    return cl


# ---------- conversations ----------

def pick_threads(cl):
    try:
        threads = cl.direct_threads(amount=THREADS_TO_LIST)
    except Exception as e:
        explain(e)
        return []
    if not threads:
        print("No conversations found on this account.")
        return []

    print("\nYour conversations, newest first:")
    for i, t in enumerate(threads):
        print("  [%d] %s" % (i, thread_title(t)))
        meta = thread_meta(t)
        if meta:
            print("        " + meta)

    print("\nGroups are the ones marked (group). Pick the ones to watch.")
    try:
        raw = input("Numbers separated by spaces (e.g. 0 3): ").strip()
    except EOFError:
        return []
    picks = []
    for part in raw.replace(",", " ").split():
        try:
            i = int(part)
        except ValueError:
            continue
        if 0 <= i < len(threads):
            t = threads[i]
            picks.append({"id": thread_id(t), "title": thread_title(t)})
    if not picks:
        return []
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
    who = str(who or "").strip()
    if who:
        names[key] = who
    return who


def handle_new(cl, watched, seen, thread_id_value, item_id, text, user_id, mine=False):
    """One place where a new message becomes a reply, whatever brought it in."""
    tid = str(thread_id_value or "")
    if not tid or tid not in watched:
        return
    if not text or mine:
        return
    me = str(pick(cl, "user_id", default="") or "")
    if me and str(user_id or "") == me:
        return
    if text in recent_sent and time.time() - recent_sent[text] < 180:
        return
    key = str(item_id or "")
    if not key:
        return
    ids = seen.setdefault(tid, [])
    if key in ids:
        return
    ids.append(key)
    if len(ids) > 400:
        del ids[: len(ids) - 400]
    who = username_of(cl, user_id) or watched[tid]
    save_json(SEEN_FILE, seen)
    work_q.put((tid, who, text, watched[tid]))


def sender_loop(cl):
    """Replies are built and sent here, so the listener never blocks on a slow answer."""
    while True:
        job = work_q.get()
        if job is None:
            return
        tid, who, text, conv = job
        print("[%s] %s: %s" % (conv, who, text[:90]))
        reply = app_reply(who, text, conv, True, user_id)
        if not reply:
            print("    (no reply from the app)")
            continue
        try:
            cl.direct_answer(tid_arg(tid), reply)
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
        tid = str(t.get("id", ""))
        title = t.get("title", tid)
        try:
            msgs = cl.direct_messages(tid_arg(tid), amount=15)
        except Exception as e:
            if explain(e) == "stop":
                return False
            continue
        ids = seen.setdefault(tid, [])
        fresh = []
        for m in msgs or []:
            mid = msg_id(m)
            if not mid or mid in ids:
                continue
            fresh.append(m)
        fresh.sort(key=msg_order)
        first_look = len(ids) == 0
        for m in fresh:
            mid = msg_id(m)
            if first_look:
                ids.append(mid)          # do not answer the backlog on the first look
                continue
            handle_new(cl, {tid: title}, seen, tid, mid, msg_text(m), msg_user(m), msg_mine(m))
    save_json(SEEN_FILE, seen)
    return True


def poll_session(cl, threads, seen):
    print("\nPolling every %d seconds. Ctrl+C to stop.\n" % POLL_SECONDS)
    while True:
        if not poll_once(cl, threads, seen):
            return
        time.sleep(POLL_SECONDS)


# ---------- realtime ----------

def count_packets(transport):
    """The live connection: pings are 2 bytes, a message a few hundred, so count each packet."""
    send = getattr(transport, "send", None)
    recv = getattr(transport, "recv_packet", None)
    if send is None or recv is None:
        return

    def counted_send(packet):
        try:
            add_bytes(tx=len(packet) + 60)   # + TLS record and TCP/IP headers
        except Exception:
            pass
        return send(packet)

    def counted_recv():
        packet = recv()
        try:
            add_bytes(rx=len(packet) + 60)
        except Exception:
            pass
        return packet

    try:
        transport.send = counted_send
        transport.recv_packet = counted_recv
    except Exception:
        pass


def realtime_open(cl, threads, seen, watched):
    from instagrapi.realtime.mqttot import SocketMQTToTTransport
    try:
        from instagrapi.realtime.client import REALTIME_HOST
    except Exception:
        REALTIME_HOST = "edge-mqtt.facebook.com"

    transport = SocketMQTToTTransport(REALTIME_HOST, timeout=SOCKET_TIMEOUT)
    count_packets(transport)
    rt = cl.realtime_connect(transport)

    def on_message(payload):
        try:
            msg = payload.get("message") if isinstance(payload, dict) else None
            if not isinstance(msg, dict):
                return
            handle_new(cl, watched, seen,
                       msg.get("thread_id"), msg.get("item_id") or msg.get("id"),
                       str(msg.get("text") or "").strip(), msg.get("user_id"),
                       bool(msg.get("is_sent_by_viewer")))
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
    count_http(cl)
    threading.Thread(target=stats_loop, daemon=True).start()
    print("Data counter: on (the app shows today's total on the bridge card).")

    threads = load_json(THREADS_FILE, [])
    if not threads:
        threads = pick_threads(cl)
        if not threads:
            print("Nothing picked, stopping.")
            return
        save_json(THREADS_FILE, threads)
        print("\nWatching:", ", ".join(t.get("title", t.get("id", "")) for t in threads))
        print("(to change this later, delete ~/.replix_threads.json and start again)")

    seen = load_json(SEEN_FILE, {})
    watched = {str(t.get("id", "")): t.get("title", str(t.get("id", ""))) for t in threads}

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
