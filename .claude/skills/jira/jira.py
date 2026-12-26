"""Small Jira helper: next, show, move, tasks. See SKILL.md. Standard library only."""

import base64
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

PROJECT = "SCRUM"
SPRINT, START, RANK = "customfield_10020", "customfield_10015", "customfield_10019"
FIELDS = f"summary,status,priority,issuetype,parent,duedate,issuelinks,description,{SPRINT},{START},{RANK}"


def api(method, path, body=None):
    missing = [n for n in ("JIRA_BASE_URL", "JIRA_EMAIL", "JIRA_API_TOKEN") if not os.environ.get(n)]
    if missing:
        sys.exit("Jira is not configured. Missing: " + ", ".join(missing))
    login = f"{os.environ['JIRA_EMAIL']}:{os.environ['JIRA_API_TOKEN']}"
    request = urllib.request.Request(
        os.environ["JIRA_BASE_URL"].rstrip("/") + path, method=method,
        data=None if body is None else json.dumps(body).encode(),
        headers={"Authorization": "Basic " + base64.b64encode(login.encode()).decode(),
                 "Accept": "application/json", "Content-Type": "application/json"})
    for attempt in range(4):
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                raw = response.read()
                return json.loads(raw) if raw else {}
        except urllib.error.HTTPError as error:
            if error.code == 429 and attempt < 3:
                time.sleep(int(error.headers.get("Retry-After", "5")))
                continue
            sys.exit(f"Jira {method} failed: HTTP {error.code} {error.read().decode()[:300]}")
        except urllib.error.URLError as error:
            sys.exit(f"Jira cannot be reached: {error.reason}")


def load():
    issues, token = [], ""
    while True:
        query = {"jql": f"project={PROJECT}", "maxResults": 100, "fields": FIELDS}
        if token:
            query["nextPageToken"] = token
        page = api("GET", "/rest/api/3/search/jql?" + urllib.parse.urlencode(query))
        issues += page["issues"]
        token = page.get("nextPageToken")
        if not token:
            return issues


def title(issue):
    return issue["fields"]["summary"]


def kind(issue):
    return issue["fields"]["issuetype"]["name"]


def status(issue):
    return issue["fields"]["status"]["name"]


def is_done(issue):
    return issue["fields"]["status"]["statusCategory"]["key"] == "done"


def reference(issue):
    """CDL-12, T031 or 002-T014, taken from the start of the title."""
    match = re.match(r"(CDL-\d+)(?=: )|((?:\d{3}-)?T\d{3})(?= )", title(issue))
    return match[0] if match else issue["key"]


def find(issues, name):
    found = [i for i in issues if name.upper() in (i["key"], reference(i).upper())]
    if len(found) != 1:
        sys.exit(f"{name}: {len(found)} matching issues in Jira")
    return found[0]


def children(issues, ticket):
    return sorted((i for i in issues if (i["fields"].get("parent") or {}).get("key") == ticket["key"]
                   and kind(i) == "Subtask"), key=reference)


def blockers(ticket):
    return [link["inwardIssue"] for link in ticket["fields"]["issuelinks"]
            if link["type"]["name"] == "Blocks" and "inwardIssue" in link]


def text(node):
    if not node:
        return ""
    inner = "".join(text(child) for child in node.get("content", []))
    ends = ("paragraph", "heading", "listItem", "taskItem")
    return node.get("text", "") + inner + ("\n" if node.get("type") in ends else "")


def line(ticket):
    fields = ticket["fields"]
    sprint = [s["name"] for s in fields.get(SPRINT) or [] if s["state"] != "closed"]
    return (f"{ticket['key']} | {title(ticket)} | {status(ticket)} | {fields['priority']['name']} | "
            f"{fields.get(START)} to {fields['duedate']} | {sprint[-1] if sprint else 'no sprint'}")


def show_next():
    issues = load()
    # Same due date: the order of the Jira board decides
    order = lambda i: (i["fields"]["duedate"] or "9999", i["fields"].get(RANK) or "~")
    # Planned tickets only: ideas wait for the user, and other cards on the board have no CDL number
    tickets = sorted((i for i in issues if kind(i) not in ("Epic", "Subtask") and not is_done(i)
                      and status(i) != "Idea" and reference(i).startswith("CDL-")), key=order)
    active = [t for t in tickets if status(t) != "To Do"]
    waiting = [t for t in tickets if status(t) == "To Do"]
    ready = [t for t in waiting if all(is_done(b) for b in blockers(t))]
    print("IN PROGRESS")
    for ticket in active:
        print("  " + line(ticket))
        for task in [c for c in children(issues, ticket) if not is_done(c)]:
            print(f"      open {task['key']} {title(task)[:150]}")
    print("READY TO START")
    for ticket in ready[:3]:
        print("  " + line(ticket))
    print("NEXT, BUT WAITING")
    for ticket in [t for t in waiting if t not in ready][:3]:
        needs = ", ".join(b["key"] for b in blockers(ticket) if not is_done(b))
        print(f"  {line(ticket)} | needs {needs}")


def show(name):
    issues = load()
    ticket = find(issues, name)
    print(line(ticket) + "\n\n" + text(ticket["fields"]["description"]).strip())
    print("\nWaits for: " + (", ".join(f"{b['key']} ({status(b)})" for b in blockers(ticket)) or "nothing"))
    for task in children(issues, ticket):
        print(f"{task['key']} [{status(task)}] {title(task)[:150]}")


def set_status(key, name):
    options = api("GET", f"/rest/api/3/issue/{key}/transitions")["transitions"]
    match = [t for t in options if t["to"]["name"].lower() == name.lower()]
    if not match:
        sys.exit(f"{key} cannot move to {name}. Possible: " + ", ".join(t["to"]["name"] for t in options))
    api("POST", f"/rest/api/3/issue/{key}/transitions", {"transition": {"id": match[0]["id"]}})
    return api("GET", f"/rest/api/3/issue/{key}?fields=status")["fields"]["status"]["name"]


def move(name, target):
    issues = load()
    ticket = find(issues, name)
    unfinished = [reference(c) for c in children(issues, ticket) if not is_done(c)]
    if target.lower() == "done" and unfinished:
        sys.exit(f"{name} still has open subtasks: " + ", ".join(unfinished))
    print(f"{ticket['key']} {reference(ticket)}: {status(ticket)} -> {set_status(ticket['key'], target)}")


def task_numbers(ranges):
    numbers = set()
    for part in ranges.split(","):
        ends = [int(n.strip().lstrip("Tt")) for n in part.split("-")]
        numbers |= set(range(ends[0], ends[-1] + 1))
    return numbers


def sync_tasks(path, name, ranges, apply):
    issues = load()
    ticket, wanted = find(issues, name), task_numbers(ranges)
    existing = {reference(i): i for i in issues if kind(i) == "Subtask"}
    spec = Path(path).resolve().parent.name
    prefix = "" if spec.startswith("001-") else spec[:3] + "-"
    pattern = r"^- \[([ xX])\] T(\d{3}) (?:\[P\] )?(?:\[US\d+\] )?(.+)$"
    changes = 0
    for mark, number, words in re.findall(pattern, Path(path).read_text(encoding="utf-8"), re.M):
        if int(number) not in wanted:
            continue
        wanted.discard(int(number))
        ref, target = f"{prefix}T{number}", "To Do" if mark == " " else "Done"
        words = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", words).replace("`", "")
        words = re.sub(r"\s+", " ", words).strip()
        summary = f"{ref} {words}"
        if len(summary) > 200:
            summary = summary[:197].rsplit(" ", 1)[0] + "..."
        fields = {"summary": summary, "description": {"type": "doc", "version": 1, "content": [
            {"type": "paragraph", "content": [{"type": "text", "text": t}]}
            for t in (words, f"Source: specs/{spec}/tasks.md")]}}
        issue = existing.get(ref)
        if issue and issue["fields"]["parent"]["key"] != ticket["key"]:
            sys.exit(f"{ref} belongs to {issue['fields']['parent']['key']}, not {name}")
        if not issue:
            changes += 1
            print(f"create {ref} [{target}]")
            if apply:
                subtask = next(i["fields"]["issuetype"]["id"] for i in issues if kind(i) == "Subtask")
                fields.update(project={"key": PROJECT}, issuetype={"id": subtask},
                              parent={"key": ticket["key"]}, labels=[reference(ticket)])
                set_status(api("POST", "/rest/api/3/issue", {"fields": fields})["key"], target)
            continue
        if title(issue) != summary:
            changes += 1
            print(f"reword {ref}")
            if apply:
                api("PUT", f"/rest/api/3/issue/{issue['key']}", {"fields": fields})
        if is_done(issue) != (target == "Done"):
            changes += 1
            print(f"status {ref}: {status(issue)} -> {target}")
            if apply:
                set_status(issue["key"], target)
    if wanted:
        print("not in the file: " + ", ".join(f"T{n:03d}" for n in sorted(wanted)))
    print(f"{changes} change(s) " + ("applied" if apply else "found, nothing written"))


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    args = [a for a in sys.argv[1:] if a != "--apply"]
    if args == ["next"]:
        show_next()
    elif len(args) == 2 and args[0] == "show":
        show(args[1])
    elif len(args) == 3 and args[0] == "move":
        move(args[1], args[2])
    elif len(args) == 4 and args[0] == "tasks":
        sync_tasks(*args[1:], apply="--apply" in sys.argv)
    else:
        sys.exit("usage: jira.py next | show KEY | move KEY STATUS | tasks FILE TICKET RANGES [--apply]")


if __name__ == "__main__":
    main()
