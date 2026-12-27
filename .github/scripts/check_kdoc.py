# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0

"""Check KDoc on the public API of the published modules. Run from the repo root.

Reports public composables without KDoc or @param, development history in public KDoc,
@param tags for parameters that do not exist, and [Mochi…] references that do not exist.
"""

import re
from pathlib import Path

MODULES = [
    "mochi-compose",
    "mochi-icons",
    "mochi-ios",
    "mochi-nothing",
    "mochi-m3",
    "mochi-material3",
    "mochi-navigation3",
    "mochi-nav-typed",
    "mochi-markdown",
]

# 会话背景和开发历史，不该出现在给使用者看的说明里
BACKGROUND = re.compile(r"逆向|录屏|拟合|旧版|(?<!可)以前|模拟器|保留兼容|不再像|24A\d+|FlClash|reverse[- ]engineer", re.I)

# 名称本身已经说清楚的参数
OBVIOUS = {"modifier", "content", "enabled", "colors"}

# 参数与某个类的属性一一对应、说明写在那个类上的工厂函数
FACTORY = re.compile(r"\w*[cC]olors$|\w*[bB]ehavior$|^physics$")

DECLARATION = re.compile(
    r"^[ \t]*((?:@[\w.:]+(?:\((?:[^()]|\([^()]*\))*\))?\s+)*)public\s+"
    r"((?:(?:actual|expect|inline|suspend|abstract|sealed|open|data|value|infix|operator|const|override|lateinit"
    r"|enum|annotation|companion|final|tailrec|external)\s+)*)"
    r"(fun\s+interface|fun|class|object|interface|val|var|typealias)\b[ \t]*"
    r"(?:<(?:[^<>]|<[^<>]*>)*>\s*)?(?:[\w.]+(?:<(?:[^<>]|<[^<>]*>)*>)?\??\.)?(\w+)?",
    re.M,
)


def closing(text, index):
    """Index of the parenthesis closing the one at index, skipping strings and comments."""
    depth = 0
    pattern = re.compile(r'"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/|[()]')
    for match in pattern.finditer(text, index):
        if match.group() == "(":
            depth += 1
        elif match.group() == ")":
            depth -= 1
            if depth == 0:
                return match.start()
    raise ValueError("unbalanced parentheses")


def parameters(text):
    """Parameter names of a declaration, without private and internal constructor properties."""
    text = re.sub(r"/\*[\s\S]*?\*/|//[^\n]*", "", text)
    text = re.sub(r'"(?:\\.|[^"\\])*"', '""', text).replace("->", "  ")
    parts, depth, start = [], 0, 0
    for index, char in enumerate(text):
        if char in "([{<":
            depth += 1
        elif char in ")]}>":
            depth -= 1
        elif char == "," and depth == 0:
            parts.append(text[start:index])
            start = index + 1
    parts.append(text[start:])
    names = []
    for part in parts:
        match = re.match(r"\s*(?:@\w+(?:\([^)]*\))?\s+)*((?:\w+\s+)*)(\w+)\s*:", part)
        if match and not re.search(r"private|internal", match.group(1)):
            names.append(match.group(2))
    return names


def main():
    sources = {
        path: path.read_text(encoding="utf-8")
        for module in MODULES
        for path in sorted(Path(module).glob("src/*Main/**/*.kt"))
    }
    known = set(re.findall(r"\b\w*[mM]ochi\w*", "\n".join(re.sub(r"/\*[\s\S]*?\*/", "", s) for s in sources.values())))
    errors = []
    for path, text in sources.items():
        for match in DECLARATION.finditer(text):
            annotations, modifiers, kind, name = match.groups()
            if "override" in modifiers or "HIDDEN" in annotations:
                continue
            where = f"{path.as_posix()}:{text.count(chr(10), 0, match.start(3)) + 1}: {name}"
            before = text[: match.start()].rstrip()
            doc = before[before.rfind("/**") :] if before.endswith("*/") else ""
            if "Deprecated(" in annotations and not doc:
                continue
            composable = "@Composable" in annotations and kind == "fun"
            if composable and not doc:
                errors.append(f"{where}: missing KDoc")
                continue
            found = BACKGROUND.search(doc)
            if found:
                errors.append(f"{where}: development history in KDoc: {found.group()}")
            for reference in re.findall(r"\[(?:[\w.]+\.)?(\w*[mM]ochi\w*)[\].]", doc):
                if reference not in known:
                    errors.append(f"{where}: unknown reference [{reference}]")
            if kind != "fun":
                continue
            opening = re.compile(r"\s*\(").match(text, match.end())
            if not opening:
                continue
            names = parameters(text[opening.end() : closing(text, opening.end() - 1)])
            tags = re.findall(r"@param (\w+)", doc)
            for tag in tags:
                if tag not in names:
                    errors.append(f"{where}: @param {tag} does not exist")
            if composable and "含义见" not in doc and not FACTORY.match(name):
                for parameter in names:
                    if parameter not in OBVIOUS and parameter not in tags:
                        errors.append(f"{where}: missing @param {parameter}")
    if errors:
        raise SystemExit("\n".join(errors) + f"\n{len(errors)} KDoc problems")
    print(f"KDoc OK: {len(sources)} files")


if __name__ == "__main__":
    main()
