#!/usr/bin/env python3
"""Downloads Cable's install reports from the private Google Play reports bucket (read-only).

    PLAY_TOKEN=... PLAY_REPORTS_BUCKET=pubsite_prod_... play/reports.py OUT_DIR

Prints only how many files it fetched, never a number from them: this repository's logs are public.
"""
import json
import os
import pathlib
import sys
import urllib.error
import urllib.parse
import urllib.request

PACKAGE = "nl.nielsnotsmurf.cable"
PREFIX = f"stats/installs/installs_{PACKAGE}_"
KINDS = ("_overview.csv", "_country.csv")


def get(path):
    request = urllib.request.Request(
        f"https://storage.googleapis.com/storage/v1/b/{os.environ['PLAY_REPORTS_BUCKET']}/o{path}",
        headers={"Authorization": f"Bearer {os.environ['PLAY_TOKEN']}"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def main():
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    try:
        listing = json.loads(get("?" + urllib.parse.urlencode({"prefix": PREFIX, "maxResults": 1000})))
        names = [item["name"] for item in listing.get("items", []) if item["name"].endswith(KINDS)]
        for name in names:
            (out / pathlib.PurePosixPath(name).name).write_bytes(
                get(f"/{urllib.parse.quote(name, safe='')}?alt=media"))
    except urllib.error.HTTPError as error:
        sys.exit(f"::error::Google Play reports: HTTP {error.code}. The service account needs "
                 "'View app information' for the whole account in Play Console; this can take a day to apply.")
    if not names:
        sys.exit("::error::No install reports yet. Google posts them a few days after the first installs.")
    print(f"{len(names)} report files fetched")


main()
