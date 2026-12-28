#!/usr/bin/env python3
"""Fetches Cable's App Store download reports through App Store Connect analytics.

    python3 ios-app/scripts/app-store-downloads.py OUT_DIR

The first run asks Apple to start making the reports; that takes a day or two. This repository's logs
are public, so only file counts are printed, never a number from a report.
"""
import gzip
import os
import pathlib
import sys
import time

import jwt
import requests

API = "https://api.appstoreconnect.apple.com/v1"
BUNDLE = "nl.nielsnotsmurf.cable"


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
                      os.environ["ASC_KEY_P8"], algorithm="ES256", headers={"kid": os.environ["ASC_KEY_ID"]})


HEADERS = {"Authorization": f"Bearer {token()}"}


def call(method, url, **kwargs):
    response = requests.request(method, url if url.startswith("http") else API + url, headers=HEADERS, timeout=60, **kwargs)
    if not response.ok:
        try:
            detail = "; ".join(f"{e.get('code')}: {e.get('title')}" for e in response.json()["errors"])
        except (ValueError, KeyError):
            detail = ""
        sys.exit(f"::error::App Store Connect: HTTP {response.status_code} {detail}")
    return response.json()


def every(url):
    while url:
        page = call("GET", url)
        yield from page["data"]
        url = page.get("links", {}).get("next")


def main():
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    app = next(every(f"/apps?filter[bundleId]={BUNDLE}"))["id"]
    ongoing = [r for r in every(f"/apps/{app}/analyticsReportRequests?filter[accessType]=ONGOING")
               if not r["attributes"].get("stoppedDueToInactivity")]
    status = "ready"
    if not ongoing:
        call("POST", "/analyticsReportRequests", json={"data": {
            "type": "analyticsReportRequests", "attributes": {"accessType": "ONGOING"},
            "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})
        status = "requested"
    count = 0
    for request in ongoing:
        for report in every(f"/analyticsReportRequests/{request['id']}/reports?filter[category]=COMMERCE"):
            name = report["attributes"]["name"]
            if "Downloads" not in name or "Standard" not in name:
                continue
            for instance in every(f"/analyticsReports/{report['id']}/instances?filter[granularity]=DAILY"):
                for number, segment in enumerate(every(f"/analyticsReportInstances/{instance['id']}/segments")):
                    data = requests.get(segment["attributes"]["url"], timeout=60)
                    data.raise_for_status()
                    (out / f"{instance['attributes']['processingDate']}-{number}.tsv").write_bytes(gzip.decompress(data.content))
                    count += 1
    if status == "ready" and not count:
        status = "waiting"
    (out / "status.txt").write_text(status)
    print(f"::notice::App Store downloads: {status}, {count} report files")


main()
