#
# Copyright (C) 2026 DxV Studio ~~ Dark
#
# Originally created by DxV Studio ~~ Dark.
# Credits: DxV Studio, AirBeats, and Dark.
#
# This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
# Any copying, modification, or redistribution of this code must strictly comply with the
# terms of the project LICENSE file and retain full author credit.
#

import os
import sys
import json
import html
import time
import requests

def create_telegraph_page(title_prefix, changelog_text, release_type, version, release_url=""):
    """
    Creates an online Telegraph page containing the full detailed changelog.
    Returns the public Telegraph URL (e.g. https://telegra.ph/iTune-v...) or None on error.
    """
    if not changelog_text:
        changelog_text = "• Continuous optimization and routine bug fixes."

    try:
        # 1. Create an anonymous Telegraph account
        account_res = requests.get(
            "https://api.telegra.ph/createAccount",
            params={
                "short_name": "iTune",
                "author_name": "iTune Team",
                "author_url": "https://github.com/d0x-dev/iTune"
            },
            timeout=15
        )
        acc_data = account_res.json()
        if not acc_data.get("ok"):
            print("Warning: Failed to create Telegraph account:", acc_data)
            return None
        access_token = acc_data["result"]["access_token"]

        # 2. Build structured nodes for the Telegraph page
        nodes = []
        nodes.append({"tag": "h3", "children": [f"iTune {release_type} v{version}"]})
        
        if release_url:
            nodes.append({
                "tag": "p",
                "children": [
                    "Build / Release Reference: ",
                    {"tag": "a", "attrs": {"href": release_url}, "children": [release_url]}
                ]
            })

        nodes.append({"tag": "hr"})
        nodes.append({"tag": "h4", "children": ["📝 What's Changed"]})

        lines = changelog_text.strip().split("\n")
        current_list = None
        for raw_line in lines:
            line = raw_line.strip()
            if not line:
                current_list = None
                continue

            if line.startswith("# ") or line.startswith("## "):
                current_list = None
                nodes.append({"tag": "h3", "children": [line.lstrip("#").strip()]})
            elif line.startswith("### "):
                current_list = None
                nodes.append({"tag": "h4", "children": [line.lstrip("#").strip()]})
            elif line.startswith(("- ", "* ", "• ")):
                item_text = line[2:].strip()
                if not current_list:
                    current_list = {"tag": "ul", "children": []}
                    nodes.append(current_list)
                current_list["children"].append({"tag": "li", "children": [item_text]})
            else:
                current_list = None
                nodes.append({"tag": "p", "children": [line]})

        nodes.append({"tag": "hr"})
        nodes.append({
            "tag": "p",
            "children": [
                "🎵 Download Official iTune APKs from ",
                {"tag": "a", "attrs": {"href": "https://github.com/d0x-dev/iTune/releases/latest"}, "children": ["GitHub Releases"]},
                "."
            ]
        })

        # 3. Create Page on Telegra.ph
        page_title = f"iTune v{version} {release_type} Notes"
        create_res = requests.post(
            "https://api.telegra.ph/createPage",
            data={
                "access_token": access_token,
                "title": page_title[:250],
                "author_name": "iTune Releases",
                "author_url": "https://github.com/d0x-dev/iTune",
                "content": json.dumps(nodes),
                "return_content": False
            },
            timeout=25
        )
        page_data = create_res.json()
        if page_data.get("ok"):
            telegraph_url = page_data["result"]["url"]
            print(f"Telegra.ph page created successfully: {telegraph_url}")
            return telegraph_url
        else:
            print("Warning: Telegraph createPage returned error:", page_data)
            return None
    except Exception as e:
        print(f"Warning: Exception while creating Telegra.ph page: {e}")
        return None

def upload_to_single_chat(base_url, chat_id, thread_id, apk_file, file_basename, file_size, size_mb, icon, release_type, version, caption, inline_keyboard, pin_message):
    MAX_BOT_API_SIZE = 50 * 1024 * 1024

    if file_size >= MAX_BOT_API_SIZE:
        print(f"Notice: APK size ({size_mb} MB) exceeds Telegram's 50 MB Bot API upload limit for {chat_id}.", flush=True)
        oversize_text = (
            f"{icon} <b>iTune {release_type} v{version}</b>\n\n"
            f"⚠️ <b>Notice:</b> APK size ({size_mb} MB) exceeds Telegram's 50 MB Bot API upload limit.\n"
            f"Please download the APK directly using the buttons below:"
        )
        msg_data = {
            "chat_id": chat_id,
            "text": oversize_text,
            "parse_mode": "HTML",
            "disable_web_page_preview": True
        }
        if thread_id:
            msg_data["message_thread_id"] = int(thread_id)
        if inline_keyboard:
            msg_data["reply_markup"] = json.dumps({"inline_keyboard": inline_keyboard})

        try:
            res = requests.post(f"{base_url}/sendMessage", json=msg_data, timeout=30)
            print(f"Notice message sent for {chat_id}: {res.json()}", flush=True)
        except Exception as e:
            print(f"Failed to send oversize notification to {chat_id}: {e}", flush=True)
        return

    apk_msg_id = None
    max_attempts = 3
    for attempt in range(1, max_attempts + 1):
        try:
            print(f"Uploading {file_basename} ({size_mb} MB) to chat {chat_id} (Thread: {thread_id}). Attempt {attempt}/{max_attempts}...", flush=True)
            with open(apk_file, "rb") as f:
                post_data = {
                    "chat_id": chat_id,
                    "caption": caption,
                    "parse_mode": "HTML"
                }
                if thread_id:
                    post_data["message_thread_id"] = int(thread_id)
                if inline_keyboard:
                    post_data["reply_markup"] = json.dumps({"inline_keyboard": inline_keyboard})

                res = requests.post(
                    f"{base_url}/sendDocument",
                    data=post_data,
                    files={"document": (file_basename, f, "application/vnd.android.package-archive")},
                    timeout=(30, 300)
                )

            res_json = res.json()
            if not res_json.get("ok"):
                print(f"Warning: Telegram API error for {chat_id} on attempt {attempt}: {res_json}", flush=True)
                if attempt < max_attempts:
                    time.sleep(5)
                    continue
                return

            apk_msg_id = res_json["result"]["message_id"]
            print(f"APK successfully uploaded to {chat_id}! Telegram Message ID: {apk_msg_id}", flush=True)
            break
        except Exception as e:
            print(f"Warning: Upload attempt {attempt} to {chat_id} failed with exception: {e}", flush=True)
            if attempt < max_attempts:
                print("Retrying in 5 seconds...", flush=True)
                time.sleep(5)
                continue
            return

    if apk_msg_id and pin_message:
        try:
            print(f"Pinning APK message {apk_msg_id} in chat {chat_id}...", flush=True)
            pin_payload = {
                "chat_id": chat_id,
                "message_id": apk_msg_id,
                "disable_notification": False
            }
            pin_res = requests.post(
                f"{base_url}/pinChatMessage",
                json=pin_payload,
                timeout=30
            )
            pin_json = pin_res.json()
            if pin_json.get("ok"):
                print(f"Successfully pinned latest APK message in {chat_id}!", flush=True)
            else:
                print(f"Notice: pinChatMessage in {chat_id} response: {pin_json}", flush=True)
        except Exception as pin_err:
            print(f"Notice: Failed to pin message in {chat_id}: {pin_err}", flush=True)

def main():
    bot_token = os.environ.get("BOT_TOKEN")
    chat_ids_raw = os.environ.get("CHAT_IDS") or os.environ.get("ADMIN_CHAT_IDS") or os.environ.get("CHAT_ID", "")
    target_chat_ids = list(dict.fromkeys(c.strip() for c in chat_ids_raw.replace(";", ",").split(",") if c.strip()))
    raw_thread_id = os.environ.get("THREAD_ID")
    default_thread_id = raw_thread_id if raw_thread_id and raw_thread_id.strip() not in ("", "0", "none", "null") else None
    apk_file = os.environ.get("APK_FILE")
    version = os.environ.get("VERSION", "Release")
    release_type = os.environ.get("RELEASE_TYPE", "Official Release")
    release_url = os.environ.get("RELEASE_URL", "")
    raw_changelog = os.environ.get("CHANGELOG", "").strip()
    global_pin = os.environ.get("PIN_MESSAGE", "true").lower() not in ("false", "0", "no")

    if not bot_token or not target_chat_ids:
        print("Error: BOT_TOKEN or CHAT_ID / CHAT_IDS is missing.")
        sys.exit(1)

    if not apk_file or not os.path.exists(apk_file):
        print(f"Error: APK file '{apk_file}' not found.")
        sys.exit(1)

    base_url = f"https://api.telegram.org/bot{bot_token}"

    if "nightly" in release_type.lower():
        icon = "🌙"
        apk_desc = "Nightly APK attached"
    elif "debug" in release_type.lower():
        icon = "🛠️"
        apk_desc = "Debug APK attached"
    elif "temp" in release_type.lower():
        icon = "🚀"
        apk_desc = "Temp Signed Release APK attached (Admin DM Only)"
    else:
        icon = "🚀"
        apk_desc = "Signed Release APK attached"

    telegraph_url = None
    if raw_changelog and release_url:
        print(f"Generating online Telegraph changelog for {release_type} v{version}...")
        telegraph_url = create_telegraph_page(
            title_prefix="iTune",
            changelog_text=raw_changelog,
            release_type=release_type,
            version=version,
            release_url=release_url
        )

    caption = f"{icon} <b>iTune {release_type} v{version}</b>\n📦 <i>{apk_desc}</i>"

    inline_keyboard = []
    if telegraph_url:
        inline_keyboard.append([{"text": "📖 View Full Changelog", "url": telegraph_url}])
    if release_url:
        inline_keyboard.append([{"text": "🔗 View on GitHub", "url": release_url}])

    file_size = os.path.getsize(apk_file)
    file_basename = os.path.basename(apk_file)
    size_mb = round(file_size / (1024 * 1024), 2)
    print(f"File size of {file_basename}: {size_mb} MB ({file_size} bytes)", flush=True)

    for target_chat_id in target_chat_ids:
        is_dm = not str(target_chat_id).startswith("-")
        current_thread_id = None if is_dm else default_thread_id
        should_pin = False if is_dm else global_pin

        upload_to_single_chat(
            base_url=base_url,
            chat_id=target_chat_id,
            thread_id=current_thread_id,
            apk_file=apk_file,
            file_basename=file_basename,
            file_size=file_size,
            size_mb=size_mb,
            icon=icon,
            release_type=release_type,
            version=version,
            caption=caption,
            inline_keyboard=inline_keyboard,
            pin_message=should_pin
        )

    print("All Telegram notifications completed successfully!", flush=True)

if __name__ == "__main__":
    main()
