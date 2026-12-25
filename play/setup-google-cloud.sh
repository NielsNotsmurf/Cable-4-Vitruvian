#!/usr/bin/env bash
# One-time setup, run in Google Cloud Shell (https://shell.cloud.google.com).
# Lets the "Google Play bundle" workflow on the play-store branch of this repository, and nothing
# else, sign in as a service account. No key is created, so there is no secret to store.
set -euo pipefail

PROJECT="${1:-cable-play-79429520}"
REPO="NielsNotsmurf/Cable-4-Vitruvian"
SA="cable-play-upload@${PROJECT}.iam.gserviceaccount.com"

gcloud projects describe "$PROJECT" >/dev/null 2>&1 || gcloud projects create "$PROJECT" --name="Cable Play upload"
gcloud services enable androidpublisher.googleapis.com iam.googleapis.com \
  iamcredentials.googleapis.com sts.googleapis.com --project="$PROJECT"

NUMBER="$(gcloud projects describe "$PROJECT" --format='value(projectNumber)')"
POOL="projects/${NUMBER}/locations/global/workloadIdentityPools/github"

gcloud iam service-accounts describe "$SA" --project="$PROJECT" >/dev/null 2>&1 ||
  gcloud iam service-accounts create cable-play-upload --project="$PROJECT" --display-name="Cable Play upload"

gcloud iam workload-identity-pools describe github --project="$PROJECT" --location=global >/dev/null 2>&1 ||
  gcloud iam workload-identity-pools create github --project="$PROJECT" --location=global --display-name="GitHub Actions"

gcloud iam workload-identity-pools providers describe cable --project="$PROJECT" --location=global \
  --workload-identity-pool=github >/dev/null 2>&1 ||
  gcloud iam workload-identity-pools providers create-oidc cable --project="$PROJECT" --location=global \
    --workload-identity-pool=github --issuer-uri="https://token.actions.githubusercontent.com" \
    --attribute-mapping="google.subject=assertion.sub,attribute.repository=assertion.repository" \
    --attribute-condition="assertion.repository == '${REPO}' && assertion.ref == 'refs/heads/play-store' && assertion.workflow_ref == '${REPO}/.github/workflows/play-bundle.yml@refs/heads/play-store'"

# A new service account can take a few seconds to become visible.
for try in 1 2 3 4 5 6; do
  gcloud iam service-accounts add-iam-policy-binding "$SA" --project="$PROJECT" \
    --role=roles/iam.workloadIdentityUser \
    --member="principalSet://iam.googleapis.com/${POOL}/attribute.repository/${REPO}" >/dev/null && break
  [ "$try" = 6 ] && exit 1
  sleep 10
done

echo
echo "=== Klaar / done ==="
echo "Project number : $NUMBER"
echo "Service account: $SA"
