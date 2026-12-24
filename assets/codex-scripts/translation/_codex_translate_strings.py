from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path


ROOT = Path(__file__).resolve().parent / "composeApp/src/androidMain/res"
DEFAULT_FILE = ROOT / "values/strings.xml"
TARGETS = {
    "fr": ROOT / "values-fr/strings.xml",
    "ru": ROOT / "values-ru/strings.xml",
    "zh-CN": ROOT / "values-zh/strings.xml",
    "zh-rCN": ROOT / "values-zh-rCN/strings.xml",
    "zh-TW": ROOT / "values-zh-rTW/strings.xml",
}
CACHE_FILE = Path(os.environ.get("TEMP", ".")) / "backupcubic-l10n-cache-v1.json"
REVIEW_DIR = Path(os.environ.get("TEMP", "."))

STRING_RE = re.compile(r"<string\b(?P<attrs>[^>]*)>(?P<body>.*?)</string>", re.DOTALL)
NAME_RE = re.compile(r"\bname\s*=\s*([\"'])(?P<name>[^\"']+)\1")
PROTECTED_RE = re.compile(
    r"</?[^>]+?>"
    r"|&(?:#\d+|#x[0-9A-Fa-f]+|[A-Za-z][A-Za-z0-9]+);"
    r"|%(?:%|(?:\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?[tT]?[A-Za-z])"
    r"|\\(?:u[0-9A-Fa-f]{4}|.)"
    r"|https?://[^\s<]+"
    r"|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}"
)
PLACEHOLDER_RE = re.compile(
    r"%(?:%|(?:\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?[tT]?[A-Za-z])"
)
TOKEN_RE = re.compile(r"ZXQ\d{4}P\d{3}ZXQ")


@dataclass(frozen=True)
class Entry:
    name: str
    opening: str
    body: str


def read_text(path: Path) -> tuple[str, bool]:
    data = path.read_bytes()
    has_bom = data.startswith(b"\xef\xbb\xbf")
    return data.decode("utf-8-sig"), has_bom


def write_text(path: Path, text: str, has_bom: bool) -> None:
    data = text.encode("utf-8")
    if has_bom:
        data = b"\xef\xbb\xbf" + data
    path.write_bytes(data)


def parse_entries(text: str, path: Path) -> list[Entry]:
    entries: list[Entry] = []
    for match in STRING_RE.finditer(text):
        name_match = NAME_RE.search(match.group("attrs"))
        if name_match is None:
            raise ValueError(f"String without name in {path}")
        opening = match.group(0)[: match.start("body") - match.start()]
        entries.append(Entry(name_match.group("name"), opening, match.group("body")))
    names = [entry.name for entry in entries]
    if len(names) != len(set(names)):
        duplicates = sorted({name for name in names if names.count(name) > 1})
        raise ValueError(f"Duplicate strings in {path}: {duplicates}")
    return entries


def load_cache() -> dict[str, str]:
    if not CACHE_FILE.exists():
        return {}
    return json.loads(CACHE_FILE.read_text(encoding="utf-8"))


def save_cache(cache: dict[str, str]) -> None:
    CACHE_FILE.write_text(
        json.dumps(cache, ensure_ascii=False, indent=2, sort_keys=True),
        encoding="utf-8",
    )


def cache_key(language: str, source: str) -> str:
    digest = hashlib.sha256(source.encode("utf-8")).hexdigest()
    return f"{language}:{digest}"


def protect(text: str, item_number: int) -> tuple[str, dict[str, str]]:
    replacements: dict[str, str] = {}

    def replace(match: re.Match[str]) -> str:
        token = f"ZXQ{item_number:04d}P{len(replacements):03d}ZXQ"
        replacements[token] = match.group(0)
        return token

    protected = PROTECTED_RE.sub(replace, text)
    if protected[:1].isspace():
        leading = re.match(r"\s+", protected)
        assert leading is not None
        token = f"ZXQ{item_number:04d}P{len(replacements):03d}ZXQ"
        replacements[token] = leading.group(0)
        protected = token + protected[leading.end() :]
    if protected[-1:].isspace():
        trailing = re.search(r"\s+$", protected)
        assert trailing is not None
        token = f"ZXQ{item_number:04d}P{len(replacements):03d}ZXQ"
        replacements[token] = trailing.group(0)
        protected = protected[: trailing.start()] + token
    return protected, replacements


def restore(text: str, replacements: dict[str, str]) -> str:
    found = TOKEN_RE.findall(text)
    expected = list(replacements)
    if sorted(found) != sorted(expected):
        raise ValueError(f"Protected tokens changed: expected {expected}, got {found}")
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    text = re.sub(r"(?<!\\)'", r"\\'", text)
    for token, original in replacements.items():
        text = text.replace(token, original)
    return text


def translate_request(text: str, language: str) -> str:
    params = urllib.parse.urlencode(
        {"client": "gtx", "sl": "en", "tl": language, "dt": "t", "q": text}
    )
    request = urllib.request.Request(
        "https://translate.googleapis.com/translate_a/single?" + params,
        headers={"User-Agent": "Mozilla/5.0"},
    )
    last_error: Exception | None = None
    for attempt in range(5):
        try:
            with urllib.request.urlopen(request, timeout=90) as response:
                payload = json.loads(response.read().decode("utf-8"))
            return "".join(part[0] for part in payload[0] if part and part[0] is not None)
        except Exception as error:  # Network retries are deliberately bounded.
            last_error = error
            time.sleep(2**attempt)
    raise RuntimeError(f"Translation request failed for {language}") from last_error


def make_batches(items: list[tuple[str, str]], max_chars: int = 5000) -> list[list[tuple[str, str]]]:
    batches: list[list[tuple[str, str]]] = []
    current: list[tuple[str, str]] = []
    current_size = 0
    for item in items:
        item_size = len(urllib.parse.quote(item[1], safe="")) + 32
        if current and current_size + item_size > max_chars:
            batches.append(current)
            current = []
            current_size = 0
        current.append(item)
        current_size += item_size
    if current:
        batches.append(current)
    return batches


def translate_missing(
    language: str,
    entries: list[Entry],
    cache: dict[str, str],
) -> dict[str, str]:
    translated: dict[str, str] = {}
    pending: list[tuple[str, str]] = []
    protected_by_name: dict[str, tuple[str, dict[str, str]]] = {}

    for item_number, entry in enumerate(entries):
        key = cache_key(language, entry.body)
        if key in cache:
            translated[entry.name] = cache[key]
            continue
        protected = protect(entry.body, item_number)
        protected_by_name[entry.name] = protected
        pending.append((entry.name, protected[0]))

    batches = make_batches(pending)
    for batch_number, batch in enumerate(batches):
        separator = f"ZXQSEP{batch_number:04d}ZXQ"
        joined = ("\n" + separator + "\n").join(text for _, text in batch)
        result = translate_request(joined, language)
        pieces = re.split(rf"\s*{re.escape(separator)}\s*", result)
        if len(pieces) != len(batch):
            pieces = [translate_request(text, language) for _, text in batch]
        for (name, _), piece in zip(batch, pieces, strict=True):
            _, replacements = protected_by_name[name]
            value = restore(piece.strip("\r\n"), replacements)
            source = next(entry.body for entry in entries if entry.name == name)
            cache[cache_key(language, source)] = value
            translated[name] = value
        save_cache(cache)
        print(f"{language}: translated batch {batch_number + 1}/{len(batches)}")

    return translated


def placeholder_signature(text: str) -> list[str]:
    return sorted(PLACEHOLDER_RE.findall(text))


def validate_new_entry(entry: Entry, value: str) -> None:
    if placeholder_signature(entry.body) != placeholder_signature(value):
        raise ValueError(
            f"Placeholder mismatch for {entry.name}: "
            f"{placeholder_signature(entry.body)} != {placeholder_signature(value)}"
        )
    ET.fromstring(f"<resources>{entry.opening}{value}</string></resources>")


def write_review(language: str, entries: list[Entry], values: dict[str, str]) -> None:
    path = REVIEW_DIR / f"backupcubic-l10n-review-{language}.tsv"
    lines = ["key\tEnglish\tTranslation"]
    for entry in entries:
        source = entry.body.replace("\t", "\\t").replace("\r", "\\r").replace("\n", "\\n")
        value = values[entry.name].replace("\t", "\\t").replace("\r", "\\r").replace("\n", "\\n")
        lines.append(f"{entry.name}\t{source}\t{value}")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def append_entries(path: Path, additions: list[tuple[Entry, str]]) -> None:
    text, has_bom = read_text(path)
    if not additions:
        return
    newline = "\r\n" if "\r\n" in text else "\n"
    close_at = text.rfind("</resources>")
    if close_at < 0:
        raise ValueError(f"Missing </resources> in {path}")
    prefix = text[:close_at].rstrip("\r\n")
    suffix = text[close_at:]
    rendered = newline.join(f"  {entry.opening}{value}</string>" for entry, value in additions)
    updated = prefix + newline + rendered + newline + suffix
    write_text(path, updated, has_bom)


def current_state() -> tuple[list[Entry], dict[str, list[Entry]], dict[str, str]]:
    default_text, _ = read_text(DEFAULT_FILE)
    default_entries = parse_entries(default_text, DEFAULT_FILE)
    target_entries: dict[str, list[Entry]] = {}
    target_texts: dict[str, str] = {}
    for language, path in TARGETS.items():
        text, _ = read_text(path)
        target_texts[language] = text
        target_entries[language] = parse_entries(text, path)
    return default_entries, target_entries, target_texts


def run(apply_changes: bool) -> None:
    default_entries, target_entries, _ = current_state()
    default_by_name = {entry.name: entry for entry in default_entries}
    existing = {
        language: {entry.name: entry.body for entry in entries}
        for language, entries in target_entries.items()
    }
    missing = {
        language: [entry for entry in default_entries if entry.name not in existing[language]]
        for language in TARGETS
    }

    cache = load_cache()
    fr_values = translate_missing("fr", missing["fr"], cache)
    ru_values = translate_missing("ru", missing["ru"], cache)
    simplified_entries = missing["zh-CN"]
    simplified_values = translate_missing("zh-CN", simplified_entries, cache)
    traditional_values = translate_missing("zh-TW", missing["zh-TW"], cache)

    values: dict[str, dict[str, str]] = {
        "fr": fr_values,
        "ru": ru_values,
        "zh-CN": simplified_values,
        "zh-TW": traditional_values,
        "zh-rCN": {},
    }
    for entry in missing["zh-rCN"]:
        if entry.name in existing["zh-CN"]:
            values["zh-rCN"][entry.name] = existing["zh-CN"][entry.name]
        else:
            values["zh-rCN"][entry.name] = simplified_values[entry.name]

    for language, entries in missing.items():
        for entry in entries:
            validate_new_entry(entry, values[language][entry.name])
        write_review(language, entries, values[language])
        print(f"{language}: {len(entries)} missing entries prepared")

    if not apply_changes:
        return

    # Re-read just before writing so concurrent locale additions are preserved.
    refreshed_default, refreshed_targets, _ = current_state()
    refreshed_by_name = {entry.name: entry for entry in refreshed_default}
    for language, path in TARGETS.items():
        present = {entry.name for entry in refreshed_targets[language]}
        additions: list[tuple[Entry, str]] = []
        for entry in refreshed_default:
            if entry.name in present:
                continue
            if entry.name not in values[language]:
                source_entry = refreshed_by_name[entry.name]
                generated = translate_missing(
                    "zh-CN" if language == "zh-rCN" else language,
                    [source_entry],
                    cache,
                )[entry.name]
                values[language][entry.name] = generated
            validate_new_entry(entry, values[language][entry.name])
            additions.append((entry, values[language][entry.name]))
        append_entries(path, additions)
        print(f"{language}: appended {len(additions)} entries")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--apply", action="store_true")
    args = parser.parse_args()
    run(args.apply)
