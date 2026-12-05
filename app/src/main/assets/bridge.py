#!/usr/bin/env python3
# Replix bridge
# ------------
# Reads the bot account's Instagram conversations (including big groups, where the Instagram app
# only posts "10 new messages" and no text) and asks the Replix app on this same phone for a reply.
# Everything stays on the phone. No server, no cloud, no account password leaves the device.
#
# First run:  python ~/bridge.py      (it asks for the username and password once)
# Later runs: python ~/bridge.py
# Stop:       Ctrl+C
#
# Optional: to start it without typing the password, put the password alone in
# ~/.replix_pass and run:  chmod 600 ~/.replix_pass

import json
import os
import sys
import time
import getpass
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

POLL_SECONDS = 30      # how often the conversations are checked (the app can change this)
MIN_GAP = 3.0          # seconds between two replies
BACKOFF_SECONDS = 900  # pause after Instagram refuses a send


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


def app_reply(sender, text, conv, is_group):
    body = json.dumps({"sender": sender, "text": text, "conv": conv, "group": is_group}).encode("utf-8")
    req = urllib.request.Request(BASE + "/msg", data=body, method="POST")
    req.add_header("Content-Type", "application/json")
    req.add_header("X-Replix-Token", TOKEN)
    try:
        with urllib.request.urlopen(req, timeout=25) as r:
            data = json.loads(r.read().decode("utf-8"))
            return data.get("reply")
    except urllib.error.URLError as e:
        print("[!] Replix app not reachable:", e)
        return None
    except Exception as e:
        print("[!] bridge error:", e)
        return None


def apply_poll_setting():
    """The app owns the interval: he changes it there and restarts this script, no re-download."""
    global POLL_SECONDS
    env = os.environ.get("REPLIX_POLL", "").strip()
    if env:
        try:
            POLL_SECONDS = max(3, int(env))
            print("Interval from REPLIX_POLL:", POLL_SECONDS, "seconds")
            return
        except ValueError:
            print("REPLIX_POLL is not a number, ignoring it")
    try:
        req = urllib.request.Request(BASE + "/config")
        req.add_header("X-Replix-Token", TOKEN)
        with urllib.request.urlopen(req, timeout=8) as r:
            data = json.loads(r.read().decode("utf-8"))
            v = int(data.get("poll") or 0)
            if v > 0:
                POLL_SECONDS = max(3, v)
    except Exception:
        pass
    print("Checking every", POLL_SECONDS, "seconds.")


def ping():
    try:
        req = urllib.request.Request(BASE + "/ping")
        req.add_header("X-Replix-Token", TOKEN)
        with urllib.request.urlopen(req, timeout=8) as r:
            return r.status == 200
    except Exception as e:
        print("[!] Replix app not reachable:", e)
        return False


def pick_threads(cl):
    threads = cl.direct_threads(amount=20)
    print("\nYour conversations:")
    for i, t in enumerate(threads):
        names = ", ".join(u.username for u in t.users[:3])
        title = t.title or names or str(t.id)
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
            names = ", ".join(u.username for u in t.users[:3])
            picks.append({"id": str(t.id), "title": t.title or names or str(t.id)})
    return picks


def challenge_code_handler(username, choice):
    print("\nInstagram wants to confirm it is you (%s)." % choice)
    try:
        return input("Code Instagram sent you: ").strip()
    except EOFError:
        return ""


def explain(e):
    """Return 'stop' for errors the user has to clear in the Instagram app, 'wait' for a pause."""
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
        print("    pkg install python python-pillow")
        print("    python -m pip install -U pip setuptools wheel")
        print("    python -m pip install --extra-index-url https://termux-user-repository.github.io/pypi/ instagrapi")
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


def watch(cl):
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
    print("\nBridge running. Polling every %d seconds. Ctrl+C to stop.\n" % POLL_SECONDS)

    while True:
        for t in threads:
            tid = t["id"]
            try:
                msgs = cl.direct_messages(tid, amount=15)
            except Exception as e:
                if explain(e) == "stop":
                    return
                time.sleep(BACKOFF_SECONDS)
                continue

            ids = seen.setdefault(tid, [])
            fresh = [m for m in msgs if str(m.id) not in ids]
            fresh.sort(key=lambda m: m.timestamp)
            first_look = len(ids) == 0

            for m in fresh:
                ids.append(str(m.id))
                if first_look:
                    continue                      # do not answer the backlog on the first look
                if m.user_id and str(m.user_id) == str(cl.user_id):
                    continue                      # never answer the bot itself
                text = (m.text or "").strip()
                if not text:
                    continue
                who = m.user.username if getattr(m, "user", None) else t.get("title", "")
                print("[%s] %s: %s" % (t.get("title"), who, text[:90]))
                reply = app_reply(who, text, t.get("title", ""), True)
                if not reply:
                    print("    (no reply from the app)")
                    continue
                try:
                    cl.direct_answer(tid, reply)
                    print("    ->", reply[:90])
                except Exception as e:
                    if explain(e) == "stop":
                        return
                    time.sleep(BACKOFF_SECONDS)
                time.sleep(MIN_GAP)

            if len(ids) > 300:
                del ids[:len(ids) - 300]

        save_json(SEEN_FILE, seen)
        time.sleep(POLL_SECONDS)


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
    if not ping():
        print("[!] Start the app first, and turn on 'Direct bridge' in it.")
        print("    The app must stay running for the bridge to work.")
        sys.exit(1)
    keep_awake()
    apply_poll_setting()
    cl = connect()
    watch(cl)


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        print("\nStopped.")
