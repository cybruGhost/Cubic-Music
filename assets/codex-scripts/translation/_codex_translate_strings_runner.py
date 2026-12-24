from __future__ import annotations

import argparse
import json
import time
import urllib.parse
import urllib.request

import _codex_translate_strings as sync


def translate_request(text: str, language: str) -> str:
    data = urllib.parse.urlencode(
        {"client": "gtx", "sl": "en", "tl": language, "dt": "t", "q": text}
    ).encode("utf-8")
    request = urllib.request.Request(
        "https://translate.googleapis.com/translate_a/single",
        data=data,
        headers={"User-Agent": "Mozilla/5.0"},
    )
    last_error: Exception | None = None
    for attempt in range(6):
        try:
            with urllib.request.urlopen(request, timeout=90) as response:
                payload = json.loads(response.read().decode("utf-8"))
            time.sleep(0.5)
            return "".join(part[0] for part in payload[0] if part and part[0] is not None)
        except Exception as error:
            last_error = error
            time.sleep(3 * (attempt + 1))
    raise RuntimeError(f"Translation request failed for {language}") from last_error


def make_batches(
    items: list[tuple[str, str]], max_chars: int = 2200
) -> list[list[tuple[str, str]]]:
    batches: list[list[tuple[str, str]]] = []
    current: list[tuple[str, str]] = []
    current_size = 0
    for item in items:
        item_size = len(item[1]) + 32
        if current and current_size + item_size > max_chars:
            batches.append(current)
            current = []
            current_size = 0
        current.append(item)
        current_size += item_size
    if current:
        batches.append(current)
    return batches


sync.translate_request = translate_request
sync.make_batches = make_batches

parser = argparse.ArgumentParser()
parser.add_argument("--apply", action="store_true")
args = parser.parse_args()
sync.run(args.apply)
