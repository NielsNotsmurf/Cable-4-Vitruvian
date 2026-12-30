#!/usr/bin/env python3
"""Turn on a public TestFlight link for Cable via the App Store Connect API.

Env: ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_P8 (key contents), BUNDLE_ID; optional REVIEW_EMAIL/FIRST/LAST/PHONE (else the contact already in App Store Connect is kept).
Steps: find app, newest processed build, external group "Public" with public link,
add the build, fill beta review details, submit for beta review. Idempotent; prints the link.
"""
import json, os, sys, time, urllib.request, urllib.error
import jwt  # PyJWT[crypto]
from asc_contact import review_contact

API = "https://api.appstoreconnect.apple.com/v1"
GROUP = "Public"
REPO = "https://github.com/NielsNotsmurf/Cable-4-Vitruvian"
PRIVACY = "https://cable.nielsscholtes.nl/privacy"
DESCRIPTION = ("Cable is a free, unofficial workout app for the Vitruvian V-Form and Trainer+. Load by % of your 1RM, train with up to "
               "four people and see which muscles you trained. No trainer nearby? Use Simulate. "
               "Not affiliated with Vitruvian. Feedback: " + REPO + "/issues")
WHATS_NEW = ("First public test. Please try: connecting your trainer over Bluetooth, a full set, and whether every button is "
             "within reach on your iPhone or iPad. Without a trainer, use Simulate.")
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
    for v in call("GET", f"/apps/{app}/appStoreVersions?filter[platform]=IOS&limit=5")["data"]:
        print(f"::notice::App Store version {v['attributes']['versionString']}: {v['attributes']['appStoreState']}")
    for r in call("GET", f"/reviewSubmissions?filter[app]={app}&filter[platform]=IOS&limit=5&include=items")["data"]:
        items = call("GET", f"/reviewSubmissions/{r['id']}/items")["data"]
        print(f"::notice::Review submission {r['attributes'].get('state')} {r['attributes'].get('submittedDate')}, items: {[i['attributes'] for i in items]}".replace("%", "%25"))
    number = os.environ["BUILD"]
    builds = call("GET", f"/builds?filter[app]={app}&filter[version]={number}&filter[processingState]=VALID&limit=1")["data"]
    if not builds:
        print(f"::error::Build {number} is not processed by Apple (yet).")
        sys.exit(1)
    build = builds[0]["id"]
    print("app", app, "build", build)

    # Beta app details (needed for external testing)
    primary = call("GET", f"/apps/{app}")["data"]["attributes"].get("primaryLocale") or "en-US"
    about = {"description": DESCRIPTION, "marketingUrl": "https://cable.nielsscholtes.nl/", "privacyPolicyUrl": PRIVACY}
    locs = call("GET", f"/apps/{app}/betaAppLocalizations")["data"]
    # Testers see the feedback address, so only reuse one that is already public to testers: here or in TRECK.
    mail = next((l["attributes"]["feedbackEmail"] for l in locs if l["attributes"].get("feedbackEmail")), None)
    if not mail:
        for a in call("GET", "/apps?limit=200")["data"]:
            if "treck" in a["attributes"]["name"].lower():
                for l in call("GET", f"/apps/{a['id']}/betaAppLocalizations")["data"]:
                    mail = mail or l["attributes"].get("feedbackEmail")
    print(f"::notice::Tester feedback address found: {bool(mail)}")
    if mail:
        about["feedbackEmail"] = mail
    print(f"::notice::TestFlight info languages: {[l['attributes'].get('locale') for l in locs]}, primary {primary}")
    for l in locs:
        call("PATCH", f"/betaAppLocalizations/{l['id']}", {"data": {"type": "betaAppLocalizations", "id": l["id"], "attributes": about}})
    if primary not in [l["attributes"].get("locale") for l in locs]:
        call("POST", "/betaAppLocalizations", {"data": {"type": "betaAppLocalizations", "attributes": {"locale": primary, **about},
            "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})
    # Apple needs a review contact.
    rev = call("GET", f"/apps/{app}/betaAppReviewDetail")["data"]
    contact, source = review_contact(lambda path: call("GET", path, ok=(403, 404)).get("data"), app)
    if not contact:
        print(f"::error::No complete review contact found (looked at this app and: {source})")
        sys.exit(1)
    print(f"::notice::Review contact taken from: {source}")
    attrs = {"demoAccountRequired": False, "notes": rev["attributes"].get("notes") or NOTES, **contact}
    call("PATCH", f"/betaAppReviewDetails/{rev['id']}", {"data": {"type": "betaAppReviewDetails", "id": rev["id"], "attributes": attrs}})

    groups = call("GET", f"/apps/{app}/betaGroups?limit=200")["data"]
    g = next((x for x in groups if x["attributes"]["name"] == GROUP), None)
    if not g:
        g = call("POST", "/betaGroups", {"data": {"type": "betaGroups", "attributes": {
            "name": GROUP, "isInternalGroup": False, "publicLinkEnabled": True, "publicLinkLimitEnabled": False,
            "feedbackEnabled": True}, "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})["data"]
    call("POST", f"/betaGroups/{g['id']}/relationships/builds", {"data": [{"type": "builds", "id": build}]}, ok=(204, 409))
    notes = call("GET", f"/builds/{build}/betaBuildLocalizations")["data"]
    for n in notes:
        call("PATCH", f"/betaBuildLocalizations/{n['id']}", {"data": {"type": "betaBuildLocalizations", "id": n["id"], "attributes": {"whatsNew": WHATS_NEW}}})
    if not notes:
        call("POST", "/betaBuildLocalizations", {"data": {"type": "betaBuildLocalizations", "attributes": {"locale": primary, "whatsNew": WHATS_NEW},
            "relationships": {"build": {"data": {"type": "builds", "id": build}}}}})
    # A build can be submitted once; Apple's decision stays on it.
    if not call("GET", f"/builds/{build}/betaAppReviewSubmission", ok=(404,)).get("data"):
        call("POST", "/betaAppReviewSubmissions", {"data": {"type": "betaAppReviewSubmissions", "relationships": {
            "build": {"data": {"type": "builds", "id": build}}}}}, ok=(409,))
    g = call("GET", f"/betaGroups/{g['id']}")["data"]["attributes"]
    state = call("GET", f"/builds/{build}/betaAppReviewSubmission").get("data") or {"attributes": {}}
    print(f"::notice::Build {number}, public link: {g.get('publicLink')}, enabled: {g.get('publicLinkEnabled')}, "
          f"beta review: {state['attributes'].get('betaReviewState')}")


main()
