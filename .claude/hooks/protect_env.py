"""PreToolUse hook: keep Claude away from .env files. .env.example stays readable.

Exit code 2 blocks the tool call and shows stderr to Claude.
This stops direct and accidental access; it is not a sandbox.
"""

import json
import re
import sys

# ".env" or ".env.<something>", but not ".env.example" and not "process.env"
ENV_FILE = re.compile(r"(?<!\w)\.env(?!\.example(?![\w.-]))(?![\w-])", re.IGNORECASE)
# Prints the values that compose reads from .env
COMPOSE_CONFIG = re.compile(r"docker(?:-|\s+)compose\b[^;&|\n]*\bconfig\b", re.IGNORECASE)

# Tool inputs that name files or run commands. File contents are not inspected.
CHECKED_FIELDS = {
    "Read": ("file_path",),
    "Edit": ("file_path",),
    "Write": ("file_path",),
    "Grep": ("path", "glob"),
    "Glob": ("path", "pattern"),
    "Bash": ("command",),
    "PowerShell": ("command",),
}


def block(reason: str) -> None:
    print(reason, file=sys.stderr)
    sys.exit(2)


def main() -> None:
    try:
        call = json.load(sys.stdin)
        tool = call["tool_name"]
        values = [str(call["tool_input"].get(f) or "") for f in CHECKED_FIELDS.get(tool, ())]
    except Exception:
        block("Blocked: the .env protection hook could not parse this tool call.")

    for value in values:
        if ENV_FILE.search(value):
            block("Blocked: .env files hold secrets and must not be accessed. "
                  "Use .env.example, or ask the user to make the change.")
        if tool in ("Bash", "PowerShell") and COMPOSE_CONFIG.search(value):
            block("Blocked: 'docker compose config' prints the values from .env.")


if __name__ == "__main__":
    main()
