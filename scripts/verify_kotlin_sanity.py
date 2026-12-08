#!/usr/bin/env python3
"""
Cheap, honest pre-commit checks for newly written Kotlin (no JDK/Android SDK in this sandbox).

Checks, for every file passed on the command line:
  1. balanced (), [], {} — ignoring string literals, char literals and comments;
  2. every `import com.adnan.personallifetracker.X.Y` resolves to a declared top-level
     `X.Y` symbol in app/src/main/java;
  3. unbalanced raw-string (\"\"\") delimiters.

It prints one line per problem and exits non-zero if any were found. It does NOT prove the code
compiles; it only catches the mechanical mistakes that a compiler would catch first.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN = os.path.join(ROOT, "app", "src", "main", "java")

DECL = re.compile(
    r"^(?:public\s+|internal\s+|private\s+)?(?:abstract\s+|open\s+|sealed\s+|data\s+|enum\s+|annotation\s+)*"
    r"(?:class|interface|object|fun|val|var|typealias)\s+([A-Za-z_][A-Za-z0-9_]*)",
    re.MULTILINE,
)


def strip_code(text):
    """Remove comments and string/char literal contents, keeping newlines for line numbers."""
    out = []
    i, n = 0, len(text)
    mode = None  # None | 'line' | 'block' | 'str' | 'raw' | 'char'
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if mode is None:
            if c == "/" and nxt == "/":
                mode = "line"; out.extend("  "); i += 2; continue
            if c == "/" and nxt == "*":
                mode = "block"; out.extend("  "); i += 2; continue
            if text.startswith('"""', i):
                mode = "raw"; out.extend("   "); i += 3; continue
            if c == '"':
                mode = "str"; out.append(" "); i += 1; continue
            if c == "'":
                mode = "char"; out.append(" "); i += 1; continue
            out.append(c); i += 1; continue
        # inside something
        if mode == "line":
            if c == "\n":
                mode = None; out.append("\n")
            else:
                out.append(" ")
            i += 1; continue
        if mode == "block":
            if c == "*" and nxt == "/":
                mode = None; out.extend("  "); i += 2; continue
            out.append("\n" if c == "\n" else " "); i += 1; continue
        if mode == "raw":
            if text.startswith('"""', i):
                mode = None; out.extend("   "); i += 3; continue
            out.append("\n" if c == "\n" else " "); i += 1; continue
        if mode in ("str", "char"):
            if c == "\\":
                out.extend("  "); i += 2; continue
            if (mode == "str" and c == '"') or (mode == "char" and c == "'"):
                mode = None
            out.append("\n" if c == "\n" else " ")
            i += 1; continue
    if mode == "raw":
        out.append("<<UNTERMINATED_RAW_STRING>>")
    return "".join(out)


def declared_symbols():
    """Map package path -> set of top-level declared names across main sources."""
    symbols = {}
    for dirpath, _dirs, files in os.walk(MAIN):
        for f in files:
            if not f.endswith(".kt"):
                continue
            path = os.path.join(dirpath, f)
            rel = os.path.relpath(path, MAIN)
            pkg = os.path.dirname(rel).replace(os.sep, ".")
            text = open(path, encoding="utf-8").read()
            pkg_match = re.search(r"^package\s+([\w.]+)", text, re.MULTILINE)
            if pkg_match:
                pkg = pkg_match.group(1)
            bare = strip_code(text)
            names = set(DECL.findall(bare))
            symbols.setdefault(pkg, set()).update(names)
    return symbols


def main(argv):
    symbols = declared_symbols()
    problems = 0
    for path in argv:
        rel = os.path.relpath(path, ROOT)
        text = open(path, encoding="utf-8").read()
        bare = strip_code(text)
        if "<<UNTERMINATED_RAW_STRING>>" in bare:
            print(f"{rel}: unterminated raw string")
            problems += 1
        for open_c, close_c in (("(", ")"), ("[", "]"), ("{", "}")):
            if bare.count(open_c) != bare.count(close_c):
                print(f"{rel}: unbalanced {open_c}{close_c} "
                      f"({bare.count(open_c)} vs {bare.count(close_c)})")
                problems += 1
        for imp in re.findall(r"^import\s+(com\.adnan\.[\w.]+)", text, re.MULTILINE):
            parts = imp.split(".")
            pkg, name = ".".join(parts[:-1]), parts[-1]
            if name not in symbols.get(pkg, set()):
                print(f"{rel}: import does not resolve -> {imp}")
                problems += 1
    print(("OK — no mechanical problems found in %d file(s)" % len(argv))
          if problems == 0 else f"{problems} problem(s) found")
    return 0 if problems == 0 else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
