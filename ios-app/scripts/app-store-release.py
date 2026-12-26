#!/usr/bin/env python3
"""Prepare the App Store listing for Cable and submit it for review via the App Store Connect API.

Env: ASC_KEY_ID, ASC_ISSUER_ID, ASC_KEY_P8, BUILD (build number = run number of "iOS TestFlight").
Optional: BUNDLE_ID, VERSION, SUBMIT (1 submits; default 0 fills in the draft and checks that it is complete),
REVIEW_FIRST/LAST/EMAIL/PHONE (else the contact already saved in App Store Connect is reused).
Idempotent. Exits non-zero when Apple refuses the submission. Results are also GitHub annotations.
"""
import glob, hashlib, json, os, sys, time, urllib.request, urllib.error
import jwt  # PyJWT[crypto]
from asc_contact import review_contact

API = "https://api.appstoreconnect.apple.com/v1"
HERE = os.path.dirname(os.path.abspath(__file__))
SUPPORT = "https://github.com/NielsNotsmurf/Cable-4-Vitruvian"
PRIVACY = "https://nielsnotsmurf.github.io/Cable-4-Vitruvian/privacy/"
def _description():
    import re
    html = open(os.path.join(HERE, "..", "..", "fastlane", "metadata", "android", "en-US", "full_description.txt")).read()
    html = re.sub(r"</p>|</ul>", "\n", html)
    html = html.replace("<li>", "\u2022 ").replace("</li>", "\n")
    return re.sub(r"\n{3,}", "\n\n", re.sub(r"<[^>]+>", "", html)).replace("&amp;", "&").strip()


DESCRIPTION = _description()
NOTES = open(os.path.join(HERE, "..", "store", "review-notes.txt")).read().strip()  # Apple's limit: 4000 characters


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 900, "aud": "appstoreconnect-v1"},
                      os.environ["ASC_KEY_P8"], algorithm="ES256", headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def raw(method, url, data=None, headers=None):
    req = urllib.request.Request(url, method=method, data=data, headers=headers or {})
    with urllib.request.urlopen(req) as r:
        return r.read()


def reasons(text):
    """Apple's error answer in short: code and detail of every error, nested ones too."""
    out = []

    def walk(x, where=""):
        if isinstance(x, list):
            for i in x:
                walk(i, where)
        elif isinstance(x, dict):
            if "code" in x:
                out.append(f"[{where}] {x['code']}: {x.get('detail')}")
            for k, v in x.items():
                walk(v, k if k.startswith("/v1/") else where)
    try:
        walk(json.loads(text))
    except ValueError:
        pass
    return " | ".join(out) or text[:1500]


def call(method, path, body=None, soft=False):
    url = path if path.startswith("http") else API + path
    try:
        out = raw(method, url, json.dumps(body).encode() if body else None,
                  {"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
        return json.loads(out) if out else {}
    except urllib.error.HTTPError as e:
        msg = f"{method} {path} -> {e.code}: {reasons(e.read().decode())}"
        if not (soft and e.code == 404 and method == "GET"):
            note("warning" if soft else "error", msg)
        if soft:
            return {}
        raise


def note(level, msg):
    print(f"::{level}::" + msg.replace("%", "%25").replace("\n", " "))


def attach_video(rd):
    from cryptography.hazmat.primitives.asymmetric import ec
    from cryptography.hazmat.primitives import hashes, serialization
    from cryptography.hazmat.primitives.kdf.hkdf import HKDF
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
    d = open(os.path.join(HERE, "..", "store", "review-video.enc"), "rb").read()
    key = serialization.load_pem_private_key(os.environ["ASC_KEY_P8"].encode(), None)
    k = HKDF(hashes.SHA256(), 32, None, b"cable-review-video").derive(key.exchange(ec.ECDH(), ec.EllipticCurvePublicKey.from_encoded_point(ec.SECP256R1(), d[:65])))
    v = AESGCM(k).decrypt(d[65:77], d[77:], None)
    have = [x for x in call("GET", f"/appStoreReviewDetails/{rd}/appStoreReviewAttachments")["data"] if x["attributes"]["fileName"] == "cable-review.mp4"]
    if not have:
        a = call("POST", "/appStoreReviewAttachments", {"data": {"type": "appStoreReviewAttachments", "attributes": {"fileName": "cable-review.mp4", "fileSize": len(v)},
            "relationships": {"appStoreReviewDetail": {"data": {"type": "appStoreReviewDetails", "id": rd}}}}})["data"]
        for op in a["attributes"]["uploadOperations"]:
            raw(op["method"], op["url"], v[op["offset"]:op["offset"] + op["length"]], {h["name"]: h["value"] for h in op["requestHeaders"]})
        call("PATCH", f"/appStoreReviewAttachments/{a['id']}", {"data": {"type": "appStoreReviewAttachments", "id": a["id"],
            "attributes": {"uploaded": True, "sourceFileChecksum": hashlib.md5(v).hexdigest()}}})
        have = [a]
    for _ in range(12):
        st = call("GET", f"/appStoreReviewAttachments/{have[0]['id']}")["data"]["attributes"]["assetDeliveryState"]
        if st["state"] in ("COMPLETE", "FAILED"):
            break
        time.sleep(5)
    note("notice", f"Review video: {st['state']} {st.get('errors')}")
    if st["state"] != "COMPLETE":
        sys.exit(1)


def main():
    bundle = os.environ.get("BUNDLE_ID", "nl.nielsnotsmurf.cable")
    app = call("GET", f"/apps?filter[bundleId]={bundle}")["data"][0]["id"]
    number = os.environ["BUILD"]
    b = call("GET", f"/builds?filter[app]={app}&filter[version]={number}&filter[processingState]=VALID&limit=1")["data"]
    if not b:
        note("error", f"Build {number} is not processed by Apple (yet).")
        sys.exit(1)
    build = b[0]["id"]

    # Version (editable one, else new)
    vs = call("GET", f"/apps/{app}/appStoreVersions?filter[platform]=IOS&limit=20")["data"]
    ver = next((v for v in vs if v["attributes"]["appStoreState"] in
                ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", "INVALID_BINARY", "READY_FOR_REVIEW")), None)
    if not ver:
        ver = call("POST", "/appStoreVersions", {"data": {"type": "appStoreVersions", "attributes": {
            "platform": "IOS", "versionString": os.environ.get("VERSION", "1.0.0"), "releaseType": "AFTER_APPROVAL",
            "copyright": "2026 Cable (open source)"}, "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})["data"]
    vid = ver["id"]
    call("PATCH", f"/appStoreVersions/{vid}", {"data": {"type": "appStoreVersions", "id": vid, "attributes": {
        "versionString": os.environ.get("VERSION", "1.0.0"), "copyright": "2026 Cable (open source)", "releaseType": "AFTER_APPROVAL"}}})
    call("PATCH", f"/appStoreVersions/{vid}/relationships/build", {"data": {"type": "builds", "id": build}})

    # Version localization
    locs = call("GET", f"/appStoreVersions/{vid}/appStoreVersionLocalizations")["data"]
    attrs = {"description": DESCRIPTION, "keywords": "gym,strength,weights,resistance,routine,muscle,bluetooth,fitness,sets,logbook,amrap,heart rate",
             "supportUrl": SUPPORT, "marketingUrl": SUPPORT,
             "promotionalText": "Every weight starts from your 1RM. Pick an exercise, set the load and lift, alone or with up to four people. See which muscles you trained."}
    if not locs:
        locs = [call("POST", "/appStoreVersionLocalizations", {"data": {"type": "appStoreVersionLocalizations",
            "attributes": {"locale": "en-US"}, "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}})["data"]]
    # Every language the listing has gets the same English text, also when the primary one is not en-US.
    for loc in locs:
        call("PATCH", f"/appStoreVersionLocalizations/{loc['id']}", {"data": {"type": "appStoreVersionLocalizations", "id": loc["id"], "attributes": attrs}})

    # App info: subtitle, privacy policy URL, age rating
    infos = call("GET", f"/apps/{app}/appInfos")["data"]
    info = next((i for i in infos if i["attributes"].get("state") not in ("ACCEPTED", "READY_FOR_DISTRIBUTION", "REPLACED_WITH_NEW_INFO")), infos[0])["id"]
    for l in call("GET", f"/appInfos/{info}/appInfoLocalizations")["data"]:
        call("PATCH", f"/appInfoLocalizations/{l['id']}", {"data": {"type": "appInfoLocalizations", "id": l["id"],
            "attributes": {"subtitle": "Lift by 1RM, track every rep", "privacyPolicyUrl": PRIVACY}}})
    call("PATCH", f"/appInfos/{info}", {"data": {"type": "appInfos", "id": info, "relationships": {
        "primaryCategory": {"data": {"type": "appCategories", "id": "HEALTH_AND_FITNESS"}}}}})
    # The exercise photos come from free-exercise-db (public domain).
    call("PATCH", f"/apps/{app}", {"data": {"type": "apps", "id": app, "attributes": {"contentRightsDeclaration": "USES_THIRD_PARTY_CONTENT"}}})
    age = call("GET", f"/appInfos/{info}/ageRatingDeclaration")["data"]
    none = {k: "NONE" for k in ("alcoholTobaccoOrDrugUseOrReferences", "contests", "gamblingSimulated", "horrorOrFearThemes",
            "matureOrSuggestiveThemes", "medicalOrTreatmentInformation", "profanityOrCrudeHumor", "sexualContentGraphicAndNudity",
            "sexualContentOrNudity", "violenceCartoonOrFantasy", "violenceRealistic", "violenceRealisticProlongedGraphicOrSadistic", "gunsOrOtherWeapons")}
    flags = {k: False for k in ("gambling", "unrestrictedWebAccess", "lootBox", "messagingAndChat",
             "parentalControls", "ageAssurance", "userGeneratedContent", "socialMedia", "socialMediaAgeRestricted",
             "sharedLocation", "datingAndRelationships")}
    flags["healthOrWellnessTopics"] = True  # it is a fitness app
    flags["advertising"] = True  # the notice for the author's other app, Treck
    call("PATCH", f"/ageRatingDeclarations/{age['id']}", {"data": {"type": "ageRatingDeclarations", "id": age["id"], "attributes": {**none, **flags}}})

    # Screenshots: one set per display type (file prefix -> API display type; the API files 6.9" under
    # APP_IPHONE_67 and 6.3" under APP_IPHONE_61). Images that changed replace the whole set.
    for loc in locs:
        sets = call("GET", f"/appStoreVersionLocalizations/{loc['id']}/appScreenshotSets")["data"]
        for prefix, types in (("iphone-6.9", ["APP_IPHONE_67"]), ("iphone-6.5", ["APP_IPHONE_65"]), ("iphone-6.3", ["APP_IPHONE_61"]),
                              ("ipad-13", ["APP_IPAD_PRO_3GEN_129"])):
            files = sorted(glob.glob(os.path.join(HERE, "..", "store", prefix + "-*.jpg")))
            for dt in types:
                st = next((x for x in sets if x["attributes"]["screenshotDisplayType"] == dt), None)
                if not st:
                    st = call("POST", "/appScreenshotSets", {"data": {"type": "appScreenshotSets", "attributes": {"screenshotDisplayType": dt},
                        "relationships": {"appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": loc["id"]}}}}}, soft=True).get("data")
                if not st:
                    continue
                old = call("GET", f"/appScreenshotSets/{st['id']}/appScreenshots")["data"]
                want = [hashlib.md5(open(f, "rb").read()).hexdigest() for f in files]
                if not files or [o["attributes"].get("sourceFileChecksum") for o in old] == want:
                    break
                for o in old:
                    call("DELETE", f"/appScreenshots/{o['id']}")
                for f in files:
                    blob = open(f, "rb").read()
                    sc = call("POST", "/appScreenshots", {"data": {"type": "appScreenshots", "attributes": {"fileName": os.path.basename(f), "fileSize": len(blob)},
                        "relationships": {"appScreenshotSet": {"data": {"type": "appScreenshotSets", "id": st["id"]}}}}})["data"]
                    for op in sc["attributes"]["uploadOperations"]:
                        raw(op["method"], op["url"], blob[op["offset"]:op["offset"] + op["length"]], {h["name"]: h["value"] for h in op["requestHeaders"]})
                    call("PATCH", f"/appScreenshots/{sc['id']}", {"data": {"type": "appScreenshots", "id": sc["id"],
                        "attributes": {"uploaded": True, "sourceFileChecksum": hashlib.md5(blob).hexdigest()}}})
                break

    # App review details (reuse saved contact unless REVIEW_* given)
    rd = call("GET", f"/appStoreVersions/{vid}/appStoreReviewDetail", soft=True).get("data")
    ra = {"demoAccountRequired": False, "notes": NOTES}
    contact, source = review_contact(lambda path: call("GET", path, soft=True).get("data"), app)
    ra.update(contact or {})
    note("notice" if contact else "warning", f"Review contact from: {source}" if contact else f"No review contact found ({source})")
    if rd:
        call("PATCH", f"/appStoreReviewDetails/{rd['id']}", {"data": {"type": "appStoreReviewDetails", "id": rd["id"], "attributes": ra}}, soft=True)
    else:
        call("POST", "/appStoreReviewDetails", {"data": {"type": "appStoreReviewDetails", "attributes": ra,
            "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}}, soft=True)

    d = call("GET", f"/appStoreVersions/{vid}/appStoreReviewDetail")["data"]
    if d["attributes"]["notes"].strip() != NOTES:
        note("error", "Notes not saved")
        sys.exit(1)
    attach_video(d["id"])
    free_everywhere(app)

    submit = os.environ.get("SUBMIT", "0") == "1"
    # After a rejection the same submission stays open: mark its items as resolved and send it again.
    rejected = call("GET", f"/reviewSubmissions?filter[app]={app}&filter[platform]=IOS&filter[state]=UNRESOLVED_ISSUES")["data"]
    if rejected:
        rs = rejected[0]
        if not submit:
            return note("notice", f"Listing and review notes updated for build {number}. The rejected submission is still open, not resubmitted.")
        for it in call("GET", f"/reviewSubmissions/{rs['id']}/items")["data"]:
            if it["attributes"].get("state") == "REJECTED":
                call("PATCH", f"/reviewSubmissionItems/{it['id']}", {"data": {"type": "reviewSubmissionItems", "id": it["id"], "attributes": {"resolved": True}}})
        r = call("PATCH", f"/reviewSubmissions/{rs['id']}", {"data": {"type": "reviewSubmissions", "id": rs["id"], "attributes": {"submitted": True}}})
        return note("notice", f"Resubmitted build {number} for App Review, state {r['data']['attributes'].get('state')}")
    open_ = call("GET", f"/reviewSubmissions?filter[app]={app}&filter[platform]=IOS&filter[state]=READY_FOR_REVIEW")["data"]
    rs = open_[0] if open_ else call("POST", "/reviewSubmissions", {"data": {"type": "reviewSubmissions", "attributes": {"platform": "IOS"},
        "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})["data"]
    items = call("GET", f"/reviewSubmissions/{rs['id']}/items")["data"]
    if not items:
        # Apple checks everything here and refuses with the full list of what is missing.
        items = [call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {
            "reviewSubmission": {"data": {"type": "reviewSubmissions", "id": rs["id"]}},
            "appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}})["data"]]
    if not submit:
        for it in items:  # taken out again, so the draft stays editable
            call("DELETE", f"/reviewSubmissionItems/{it['id']}")
        return note("notice", f"Draft with build {number} is complete and ready to submit. Not submitted.")
    r = call("PATCH", f"/reviewSubmissions/{rs['id']}", {"data": {"type": "reviewSubmissions", "id": rs["id"], "attributes": {"submitted": True}}})
    note("notice", f"Submitted build {number} for App Review, state {r['data']['attributes'].get('state')}")


def free_everywhere(app):
    """Price 0 and all countries, only when nothing was set yet."""
    # A schedule exists before any price does, so look at the prices themselves.
    sched = call("GET", f"/apps/{app}/appPriceSchedule", soft=True).get("data")
    if not (sched and call("GET", f"/appPriceSchedules/{sched['id']}/manualPrices", soft=True).get("data")):
        pts = call("GET", f"/apps/{app}/appPricePoints?filter[territory]=USA&limit=200")["data"]
        free = next(p for p in pts if float(p["attributes"]["customerPrice"]) == 0)
        call("POST", "/appPriceSchedules", {"data": {"type": "appPriceSchedules", "relationships": {
            "app": {"data": {"type": "apps", "id": app}}, "baseTerritory": {"data": {"type": "territories", "id": "USA"}},
            "manualPrices": {"data": [{"type": "appPrices", "id": "${free}"}]}}},
            "included": [{"type": "appPrices", "id": "${free}", "attributes": {"startDate": None},
                          "relationships": {"appPricePoint": {"data": {"type": "appPricePoints", "id": free["id"]}}}}]})
    av = call("GET", f"/apps/{app}/appAvailabilityV2", soft=True).get("data")
    if av:
        ts = call("GET", API.replace("/v1", "/v2") + f"/appAvailabilities/{av['id']}/territoryAvailabilities?limit=200", soft=True).get("data", [])
        note("notice", f"Available in {sum(bool(t['attributes'].get('available')) for t in ts)} of {len(ts)} countries")
    else:
        terr = [t["id"] for t in call("GET", "/territories?limit=200")["data"]]
        call("POST", API.replace("/v1", "/v2") + "/appAvailabilities", {"data": {"type": "appAvailabilities",
            "attributes": {"availableInNewTerritories": True}, "relationships": {"app": {"data": {"type": "apps", "id": app}},
            "territoryAvailabilities": {"data": [{"type": "territoryAvailabilities", "id": "${%s}" % t} for t in terr]}}},
            "included": [{"type": "territoryAvailabilities", "id": "${%s}" % t, "attributes": {"available": True},
                          "relationships": {"territory": {"data": {"type": "territories", "id": t}}}} for t in terr]})


main()
