"""PreToolUse hook: keep Claude away from .env files and the keys/ folder. .env.example stays readable.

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

# A folder named "keys" in a path, but not "keys.ts" or "api-keys"
KEYS_PATH = re.compile(r"(?<![\w.-])keys(?![\w.-])", re.IGNORECASE)
# In a command "keys" can also be a normal word, so it counts next to a slash ...
KEYS_IN_COMMAND = re.compile(r"(?<![\w.-])keys[\"']?[\\/]|[\\/]keys(?![\w.-])", re.IGNORECASE)
# ... or as an argument of a command that opens, lists, copies or searches files
KEYS_ARGUMENT = re.compile(
    r"(?<![\w.-])(?:cd|pushd|sl|set-location|ls|dir|gci|get-childitem|cat|type|gc|get-content|head|tail"
    r"|less|more|find|tree|cp|copy|copy-item|mv|move|move-item|tar|zip|compress-archive"
    r"|(?:grep|rg|findstr|select-string)\s(?:[^;&|\n]*\s)?[^-\s;&|]\S*)"
    r"\s(?:[^;&|\n]*\s)?[\"']?keys[\"']?(?=$|[\s;&|)])", re.IGNORECASE)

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


def names_keys_folder(value: str, is_command: bool) -> bool:
    if is_command:
        return bool(KEYS_IN_COMMAND.search(value) or KEYS_ARGUMENT.search(value))
    return bool(KEYS_PATH.search(value))


def main() -> None:
    try:
        call = json.load(sys.stdin)
        tool = call["tool_name"]
        values = [str(call["tool_input"].get(f) or "") for f in CHECKED_FIELDS.get(tool, ())]
    except Exception:
        block("Blocked: the secrets protection hook could not parse this tool call.")

    is_command = tool in ("Bash", "PowerShell")
    for value in values:
        if ENV_FILE.search(value):
            block("Blocked: .env files hold secrets and must not be accessed. "
                  "Use .env.example, or ask the user to make the change.")
        if names_keys_folder(value, is_command):
            block("Blocked: the keys/ folder holds secret key files and must not be accessed. "
                  "Ask the user to make the change.")
        if is_command and COMPOSE_CONFIG.search(value):
            block("Blocked: 'docker compose config' prints the values from .env.")


if __name__ == "__main__":
    main()
