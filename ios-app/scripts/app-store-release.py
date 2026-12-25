#!/usr/bin/env python3
"""Prepare the App Store listing for Cable and submit it for review via the App Store Connect API.

Env: ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_P8. Optional: BUNDLE_ID, VERSION, SUBMIT (default 1),
REVIEW_FIRST/LAST/EMAIL/PHONE (else the contact already saved in App Store Connect is reused).
Idempotent. Steps the API cannot do (App Privacy labels, pricing) are reported at the end, not skipped silently.
"""
import glob, hashlib, json, os, sys, time, urllib.request, urllib.error
import jwt  # PyJWT[crypto]

API = "https://api.appstoreconnect.apple.com/v1"
HERE = os.path.dirname(os.path.abspath(__file__))
SUPPORT = "https://github.com/NielsNotsmurf/Cable-4-Vitruvian"
PRIVACY = "https://nielsnotsmurf.github.io/Cable-4-Vitruvian/privacy/"
DESCRIPTION = """Cable is a free, open-source workout logger for the Vitruvian V-Form and Trainer+ home gym. It talks to the trainer directly over Bluetooth: no subscription, no ads, no tracking, no account.

• Up to 4 lifters per session, sets rotate, each with their own 1RM and PIN
• Loads as a % of your 1RM, with estimated 1RMs for hundreds of exercises
• Analytics with a muscle body map
• Offline first: everything stays on your device, back up to one JSON file
• Live Bluetooth heart rate from a chest strap

No trainer yet? Every workout can run on a built-in simulated trainer.

Cable is an unofficial, independent community project. It is not affiliated with, made, endorsed or supported by Vitruvian. "Vitruvian", "V-Form" and "Trainer+" are trademarks of their owner and are only used to say which hardware the app works with."""
NOTES = ("No account or login is needed. A Vitruvian trainer is not required to review the app: open a workout and use the "
         "'Simulate' button to run a full session on a simulated trainer. Bluetooth is used only to connect to a trainer "
         "and a heart rate strap; nothing is sent off the device. The app contains no purchases, ads or tracking.")


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
                      os.environ["ASC_KEY_P8"], algorithm="ES256", headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def raw(method, url, data=None, headers=None):
    req = urllib.request.Request(url, method=method, data=data, headers=headers or {})
    with urllib.request.urlopen(req) as r:
        return r.read()


def call(method, path, body=None, soft=False):
    url = path if path.startswith("http") else API + path
    try:
        out = raw(method, url, json.dumps(body).encode() if body else None,
                  {"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
        return json.loads(out) if out else {}
    except urllib.error.HTTPError as e:
        msg = f"{method} {path} -> {e.code}: {e.read().decode()[:700]}"
        print(("WARN " if soft else "ERROR ") + msg, file=sys.stderr)
        if soft:
            return {}
        raise


todo = []


def main():
    bundle = os.environ.get("BUNDLE_ID", "nl.nielsnotsmurf.cable")
    app = call("GET", f"/apps?filter[bundleId]={bundle}")["data"][0]["id"]
    b = call("GET", f"/builds?filter[app]={app}&sort=-uploadedDate&limit=1&filter[processingState]=VALID")["data"]
    if not b:
        sys.exit("No processed build. Run 'iOS TestFlight' first.")
    build = b[0]["id"]

    # Version (editable one, else new)
    vs = call("GET", f"/apps/{app}/appStoreVersions?filter[platform]=IOS&limit=20")["data"]
    ver = next((v for v in vs if v["attributes"]["appStoreState"] in
                ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", "INVALID_BINARY")), None)
    if not ver:
        ver = call("POST", "/appStoreVersions", {"data": {"type": "appStoreVersions", "attributes": {
            "platform": "IOS", "versionString": os.environ.get("VERSION", "1.0.0"), "releaseType": "AFTER_APPROVAL",
            "copyright": "2026 Cable (open source)"}, "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})["data"]
    vid = ver["id"]
    call("PATCH", f"/appStoreVersions/{vid}", {"data": {"type": "appStoreVersions", "id": vid, "attributes": {
        "copyright": "2026 Cable (open source)", "releaseType": "AFTER_APPROVAL"}}}, soft=True)
    call("PATCH", f"/appStoreVersions/{vid}/relationships/build", {"data": {"type": "builds", "id": build}})

    # Version localization
    locs = call("GET", f"/appStoreVersions/{vid}/appStoreVersionLocalizations")["data"]
    attrs = {"description": DESCRIPTION, "keywords": "workout,gym,cable,trainer,1RM,strength,lifting,bluetooth,heart rate",
             "supportUrl": SUPPORT, "marketingUrl": SUPPORT,
             "promotionalText": "Free, open source and private: no subscription, no ads, no account."}
    loc = next((l for l in locs if l["attributes"]["locale"] == "en-US"), None)
    if loc:
        call("PATCH", f"/appStoreVersionLocalizations/{loc['id']}", {"data": {"type": "appStoreVersionLocalizations", "id": loc["id"], "attributes": attrs}})
    else:
        loc = call("POST", "/appStoreVersionLocalizations", {"data": {"type": "appStoreVersionLocalizations",
            "attributes": {"locale": "en-US", **attrs}, "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}})["data"]

    # App info: subtitle, privacy policy URL, age rating
    info = call("GET", f"/apps/{app}/appInfos")["data"][0]["id"]
    il = call("GET", f"/appInfos/{info}/appInfoLocalizations")["data"]
    ila = {"subtitle": "Free cable trainer workout log", "privacyPolicyUrl": PRIVACY}
    il_en = next((l for l in il if l["attributes"]["locale"] == "en-US"), None)
    if il_en:
        call("PATCH", f"/appInfoLocalizations/{il_en['id']}", {"data": {"type": "appInfoLocalizations", "id": il_en["id"], "attributes": ila}}, soft=True)
    age = call("GET", f"/appInfos/{info}/ageRatingDeclaration")["data"]
    none = {k: "NONE" for k in ("alcoholTobaccoOrDrugUseOrReferences", "contests", "gamblingSimulated", "horrorOrFearThemes",
            "matureOrSuggestiveThemes", "medicalOrTreatmentInformation", "profanityOrCrudeHumor", "sexualContentGraphicAndNudity",
            "sexualContentOrNudity", "violenceCartoonOrFantasy", "violenceRealistic", "violenceRealisticProlongedGraphicOrSadistic")}
    flags = {"gambling": False, "unrestrictedWebAccess": False, "seventeenPlus": False}
    call("PATCH", f"/ageRatingDeclarations/{age['id']}", {"data": {"type": "ageRatingDeclarations", "id": age["id"], "attributes": {**none, **flags}}}, soft=True)

    # Screenshots (6.7-inch set; Apple scales it for other iPhones)
    sets = call("GET", f"/appStoreVersionLocalizations/{loc['id']}/appScreenshotSets")["data"]
    st = next((s for s in sets if s["attributes"]["screenshotDisplayType"] == "APP_IPHONE_67"), None)
    if not st:
        st = call("POST", "/appScreenshotSets", {"data": {"type": "appScreenshotSets", "attributes": {"screenshotDisplayType": "APP_IPHONE_67"},
            "relationships": {"appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": loc["id"]}}}}})["data"]
    if not call("GET", f"/appScreenshotSets/{st['id']}/appScreenshots")["data"]:
        for f in sorted(glob.glob(os.path.join(HERE, "..", "store", "screenshot-*.png"))):
            blob = open(f, "rb").read()
            sc = call("POST", "/appScreenshots", {"data": {"type": "appScreenshots", "attributes": {"fileName": os.path.basename(f), "fileSize": len(blob)},
                "relationships": {"appScreenshotSet": {"data": {"type": "appScreenshotSets", "id": st["id"]}}}}})["data"]
            for op in sc["attributes"]["uploadOperations"]:
                raw(op["method"], op["url"], blob[op["offset"]:op["offset"] + op["length"]], {h["name"]: h["value"] for h in op["requestHeaders"]})
            call("PATCH", f"/appScreenshots/{sc['id']}", {"data": {"type": "appScreenshots", "id": sc["id"],
                "attributes": {"uploaded": True, "sourceFileChecksum": hashlib.md5(blob).hexdigest()}}})

    # App review details (reuse saved contact unless REVIEW_* given)
    rd = call("GET", f"/appStoreVersions/{vid}/appStoreReviewDetail", soft=True).get("data")
    ra = {"demoAccountRequired": False, "notes": NOTES}
    for key, env in (("contactFirstName", "REVIEW_FIRST"), ("contactLastName", "REVIEW_LAST"),
                     ("contactEmail", "REVIEW_EMAIL"), ("contactPhone", "REVIEW_PHONE")):
        if os.environ.get(env):
            ra[key] = os.environ[env]
    if rd:
        call("PATCH", f"/appStoreReviewDetails/{rd['id']}", {"data": {"type": "appStoreReviewDetails", "id": rd["id"], "attributes": ra}}, soft=True)
    else:
        call("POST", "/appStoreReviewDetails", {"data": {"type": "appStoreReviewDetails", "attributes": ra,
            "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}}, soft=True)

    todo.append("App Privacy labels: App Store Connect > App Privacy > answer 'Data Not Collected' (the API cannot set this)")
    todo.append("Pricing: App Store Connect > Pricing and Availability > Free, if not set yet")

    if os.environ.get("SUBMIT", "1") == "1":
        rs = call("POST", "/reviewSubmissions", {"data": {"type": "reviewSubmissions", "attributes": {"platform": "IOS"},
            "relationships": {"app": {"data": {"type": "apps", "id": app}}}}}, soft=True).get("data")
        if rs:
            call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {
                "reviewSubmission": {"data": {"type": "reviewSubmissions", "id": rs["id"]}},
                "appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}}, soft=True)
            r = call("PATCH", f"/reviewSubmissions/{rs['id']}", {"data": {"type": "reviewSubmissions", "id": rs["id"], "attributes": {"submitted": True}}}, soft=True)
            print("SUBMITTED FOR REVIEW" if r else "Submission refused: see WARN lines above (usually privacy labels or pricing missing). Fix, then re-run.")
    print("\nStill to do by hand:")
    for t in todo:
        print(" -", t)


main()
