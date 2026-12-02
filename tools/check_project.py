# -*- coding: utf-8 -*-
"""工程自检：XML 合法性 / Java 括号配平 / R.* 资源引用完整性。

在没有 Android SDK 的机器上也能跑，用来提前发现低级错误。
用法：python tools/check_project.py
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APP = os.path.join(ROOT, "app", "src", "main")
problems = []


def walk(suffix):
    for base, _, files in os.walk(APP):
        for f in files:
            if f.endswith(suffix):
                yield os.path.join(base, f)


# ---------------------------------------------------------------- 1. XML
def check_xml():
    files = list(walk(".xml")) + [os.path.join(APP, "AndroidManifest.xml")]
    for path in files:
        if not os.path.isfile(path):
            continue
        try:
            ET.parse(path)
        except Exception as e:
            problems.append("XML 解析失败 %s: %s" % (path, e))
    print("XML 文件: %d 个" % len(files))


# ---------------------------------------------------------------- 2. Java 括号
def strip_java(src):
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if c == "/" and i + 1 < n and src[i + 1] == "/":
            while i < n and src[i] != "\n":
                i += 1
        elif c == "/" and i + 1 < n and src[i + 1] == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
        elif c == '"':
            i += 1
            while i < n and src[i] != '"':
                i += 2 if src[i] == "\\" else 1
            i += 1
        elif c == "'":
            i += 1
            while i < n and src[i] != "'":
                i += 2 if src[i] == "\\" else 1
            i += 1
        else:
            out.append(c)
            i += 1
    return "".join(out)


def check_java():
    files = list(walk(".java"))
    for path in files:
        src = strip_java(open(path, encoding="utf-8").read())
        for open_c, close_c in (("{", "}"), ("(", ")"), ("[", "]")):
            if src.count(open_c) != src.count(close_c):
                problems.append("括号不配平 %s: %s%s vs %s%s" % (
                    os.path.basename(path), src.count(open_c), open_c,
                    src.count(close_c), close_c))
    print("Java 文件: %d 个" % len(files))


# ---------------------------------------------------------------- 3. R 引用
def check_resources():
    ids, strings, layouts, dimens = set(), set(), set(), set()
    for path in walk(".xml"):
        tree = ET.parse(path).getroot()
        base = os.path.basename(path)
        if base == "strings.xml":
            strings |= {e.get("name") for e in tree.findall("string")}
        if base == "dimens.xml":
            dimens |= {e.get("name") for e in tree.findall("dimen")}
        if "layout" in path:
            layouts.add(base[:-4])
        for e in tree.iter():
            id_value = e.get("{http://schemas.android.com/apk/res/android}id") or e.get("id") or ""
            if id_value.startswith("@+id/"):
                ids.add(id_value[5:])
    for path in walk(".java"):
        src = open(path, encoding="utf-8").read()
        for kind, pool in (("id", ids), ("string", strings),
                           ("layout", layouts), ("dimen", dimens)):
            for name in re.findall(r"(?<!android\.)R\.%s\.(\w+)" % kind, src):
                if name not in pool:
                    problems.append("R.%s.%s 不存在（%s）" % (
                        kind, name, os.path.basename(path)))
    # 布局里引用的 dimen
    for path in walk(".xml"):
        src = open(path, encoding="utf-8").read()
        for name in re.findall(r"@dimen/(\w+)", src):
            if name not in dimens:
                problems.append("@dimen/%s 不存在（%s）" % (name, os.path.basename(path)))
        for name in re.findall(r"@string/(\w+)", src):
            if name not in strings:
                problems.append("@string/%s 不存在（%s）" % (name, os.path.basename(path)))


check_xml()
check_java()
check_resources()

if problems:
    print("\n发现 %d 个问题：" % len(problems))
    for p in problems:
        print("  -", p)
    sys.exit(1)
print("\n全部通过。")
