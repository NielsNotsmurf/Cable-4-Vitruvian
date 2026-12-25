#!/usr/bin/env python3
"""Sends the store listing and/or a signed bundle to Google Play in one edit.

    PLAY_TOKEN=... play/upload.py [--listing] [--bundle app.aab]

Bundles only ever go to the internal test track. Promoting to production is done by hand.
"""
import argparse
import json
import os
import pathlib
import sys
import urllib.error
import urllib.request

PACKAGE = "nl.nielsnotsmurf.cable"
TRACK = "internal"
HOST = "https://androidpublisher.googleapis.com"
BASE = f"/androidpublisher/v3/applications/{PACKAGE}/edits"
STORE = pathlib.Path(__file__).parent / "store"
IMAGES = {
    "icon": ["icon.png"],
    "featureGraphic": ["feature-graphic.jpg"],
    "phoneScreenshots": [f"phone-{i}.jpg" for i in range(1, 7)],
}
TYPES = {".png": "image/png", ".jpg": "image/jpeg", ".aab": "application/octet-stream"}


class PlayError(Exception):
    pass


def call(method, path, body=None, file=None):
    headers = {"Authorization": f"Bearer {os.environ['PLAY_TOKEN']}"}
    data = b"" if method == "POST" else None
    url = HOST + path
    if file is not None:
        url = f"{HOST}/upload{path}?uploadType=media"
        data = file.read_bytes()
        headers["Content-Type"] = TYPES[file.suffix]
    elif body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    request = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=600) as response:
            return json.loads(response.read() or b"{}")
    except urllib.error.HTTPError as error:
        text = error.read().decode(errors="replace")
        try:
            text = json.loads(text)["error"]["message"]
        except (ValueError, KeyError, TypeError):
            pass
        raise PlayError(f"{method} {path}: {error.code} {text}") from None


def text(name):
    return (STORE / name).read_text(encoding="utf-8").strip()


def send_listing(edit):
    language = call("GET", f"{edit}/details")["defaultLanguage"]
    listing = f"{edit}/listings/{language}"
    call("PUT", listing, {
        "language": language,
        "title": text("title.txt"),
        "shortDescription": text("short-description.txt"),
        "fullDescription": text("full-description.txt"),
    })
    for kind, names in IMAGES.items():
        call("DELETE", f"{listing}/{kind}")
        for name in names:
            call("POST", f"{listing}/{kind}", file=STORE / name)
    print(f"Listing ({language}): texts and {sum(map(len, IMAGES.values()))} images sent")


def set_release(edit, code, status):
    call("PUT", f"{edit}/tracks/{TRACK}", {
        "track": TRACK,
        "releases": [{
            "versionCodes": [str(code)],
            "status": status,
            "releaseNotes": [{"language": "en-US", "text": text("release-notes.txt")}],
        }],
    })


def commit(edit, code):
    """Commits, adapting to the two states Play only reports at commit time."""
    query, status = "", "completed"
    for _ in range(3):
        try:
            call("POST", f"{edit}:commit{query}")
            return status, bool(query)
        except PlayError as error:
            message = str(error)
            if "changesNotSentForReview" in message and not query:
                query = "?changesNotSentForReview=true"
            elif "draft app" in message and code and status == "completed":
                # An app that was never published only accepts draft releases through the API.
                status = "draft"
                set_release(edit, code, status)
            else:
                raise
    raise PlayError("commit kept failing")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--listing", action="store_true")
    parser.add_argument("--bundle", type=pathlib.Path)
    args = parser.parse_args()
    if not args.listing and not args.bundle:
        parser.error("nothing to upload")

    edit = f"{BASE}/{call('POST', BASE)['id']}"
    code = None
    if args.listing:
        send_listing(edit)
    if args.bundle:
        code = call("POST", f"{edit}/bundles", file=args.bundle)["versionCode"]
        set_release(edit, code, "completed")
    status, held = commit(edit, code)
    if code:
        print(f"Bundle {code}: {status} on the {TRACK} track")
        if status == "draft":
            print("::warning::The release is a draft. Open it in Play Console and press roll out.")
    if held:
        print("::warning::Saved, but not sent for review. Send it from Publishing overview in Play Console.")


if __name__ == "__main__":
    try:
        main()
    except PlayError as error:
        sys.exit(f"::error::{error}")
