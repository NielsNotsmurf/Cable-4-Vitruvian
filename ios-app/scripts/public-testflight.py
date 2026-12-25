#!/usr/bin/env python3
"""Turn on a public TestFlight link for Cable via the App Store Connect API.

Env: ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_P8 (key contents), BUNDLE_ID; optional REVIEW_EMAIL/FIRST/LAST/PHONE (else the contact already in App Store Connect is kept).
Steps: find app, newest processed build, external group "Public" with public link,
add the build, fill beta review details, submit for beta review. Idempotent; prints the link.
"""
import json, os, sys, time, urllib.request, urllib.error
import jwt  # PyJWT[crypto]

API = "https://api.appstoreconnect.apple.com/v1"
GROUP = "Public"
NOTES = ("Cable is an unofficial, free cable-trainer workout logger. A Bluetooth trainer is not needed to review it: "
         "open a workout and tap 'Simulate' to run a session without hardware. No account or login is required.")


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
                      os.environ["ASC_KEY_P8"], algorithm="ES256",
                      headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def call(method, path, body=None, ok=(200, 201, 204)):
    url = path if path.startswith("http") else API + path
    req = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body else None,
                                 headers={"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req) as r:
            raw = r.read()
            return json.loads(raw) if raw else {}
    except urllib.error.HTTPError as e:
        msg = f"{method} {path} -> {e.code}: {e.read().decode()[:1500]}".replace("%", "%25").replace("\n", " ")
        print(f"::{'warning' if e.code in ok else 'error'}::{msg}")
        if e.code in ok:
            return {}
        raise


def main():
    bundle = os.environ.get("BUNDLE_ID", "nl.nielsnotsmurf.cable")
    app = call("GET", f"/apps?filter[bundleId]={bundle}")["data"][0]["id"]
    number = os.environ["BUILD"]
    builds = call("GET", f"/builds?filter[app]={app}&filter[version]={number}&filter[processingState]=VALID&limit=1")["data"]
    if not builds:
        print(f"::error::Build {number} is not processed by Apple (yet).")
        sys.exit(1)
    build = builds[0]["id"]
    print("app", app, "build", build)

    # Beta app details (needed for external testing)
    loc = call("GET", f"/apps/{app}/betaAppLocalizations")["data"]
    if not loc:
        call("POST", "/betaAppLocalizations", {"data": {"type": "betaAppLocalizations", "attributes": {
            "locale": "en-US", "description": "Cable: free, unofficial workout logger for cable trainers."},
            "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})
    # Apple needs a review contact: REVIEW_* when set, else the saved one, else the one on the App Store version.
    rev = call("GET", f"/apps/{app}/betaAppReviewDetail")["data"]
    store = {}
    for v in call("GET", f"/apps/{app}/appStoreVersions?filter[platform]=IOS&limit=5")["data"]:
        d = call("GET", f"/appStoreVersions/{v['id']}/appStoreReviewDetail", ok=(404,)).get("data")
        store = store or (d or {}).get("attributes", {})
    attrs = {"demoAccountRequired": False, "notes": rev["attributes"].get("notes") or NOTES}
    for key, env in (("contactFirstName", "REVIEW_FIRST"), ("contactLastName", "REVIEW_LAST"),
                     ("contactEmail", "REVIEW_EMAIL"), ("contactPhone", "REVIEW_PHONE")):
        attrs[key] = os.environ.get(env) or rev["attributes"].get(key) or store.get(key)
    missing = [k for k, v in attrs.items() if v is None]
    if missing:
        print(f"::error::No review contact saved in App Store Connect, missing: {', '.join(missing)}")
        sys.exit(1)
    call("PATCH", f"/betaAppReviewDetails/{rev['id']}", {"data": {"type": "betaAppReviewDetails", "id": rev["id"], "attributes": attrs}})

    groups = call("GET", f"/apps/{app}/betaGroups?limit=200")["data"]
    g = next((x for x in groups if x["attributes"]["name"] == GROUP), None)
    if not g:
        g = call("POST", "/betaGroups", {"data": {"type": "betaGroups", "attributes": {
            "name": GROUP, "isInternalGroup": False, "publicLinkEnabled": True, "publicLinkLimitEnabled": False,
            "feedbackEnabled": True}, "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})["data"]
    call("POST", f"/betaGroups/{g['id']}/relationships/builds", {"data": [{"type": "builds", "id": build}]}, ok=(204, 409))
    call("POST", "/betaAppReviewSubmissions", {"data": {"type": "betaAppReviewSubmissions", "relationships": {
        "build": {"data": {"type": "builds", "id": build}}}}}, ok=(409,))
    g = call("GET", f"/betaGroups/{g['id']}")["data"]["attributes"]
    state = call("GET", f"/builds/{build}/betaAppReviewSubmission").get("data") or {"attributes": {}}
    print(f"::notice::Build {number}, public link: {g.get('publicLink')}, enabled: {g.get('publicLinkEnabled')}, "
          f"beta review: {state['attributes'].get('betaReviewState')}")


main()
