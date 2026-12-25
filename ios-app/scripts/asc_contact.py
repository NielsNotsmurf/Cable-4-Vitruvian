"""The App Review contact, read from App Store Connect at run time. Never printed and never in the repo."""
import os

FIELDS = (("contactFirstName", "REVIEW_FIRST"), ("contactLastName", "REVIEW_LAST"),
          ("contactEmail", "REVIEW_EMAIL"), ("contactPhone", "REVIEW_PHONE"))


def review_contact(get, app, other="treck"):
    """REVIEW_* when set, else what is saved for [app], else for the developer's own app named like [other].

    [get] returns the "data" of a GET, or None when there is nothing. All fields come from one source.
    """
    env = {k: os.environ.get(e) for k, e in FIELDS}
    if all(env.values()):
        return env, "secrets"
    others = [a for a in get("/apps?limit=200") or [] if other in a["attributes"]["name"].lower() and a["id"] != app]
    for aid, name in [(app, "this app")] + [(a["id"], a["attributes"]["name"]) for a in others]:
        details = [get(f"/apps/{aid}/betaAppReviewDetail")]
        for v in get(f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=10") or []:
            details.append(get(f"/appStoreVersions/{v['id']}/appStoreReviewDetail"))
        for d in details:
            found = {k: (d or {}).get("attributes", {}).get(k) for k, _ in FIELDS}
            if all(found.values()):
                return found, name
    return None, ", ".join(a["attributes"]["name"] for a in others) or f"no app named {other}"
