#!/usr/bin/env bash
# Creates TAZA test-mode products and recurring prices. Safe to run again.
# Refuses any key that is not an sk_test_ key. Does not create live prices.
set -euo pipefail

if [[ -z "${STRIPE_SECRET_KEY:-}" ]]; then
  echo "Set STRIPE_SECRET_KEY to a test secret (sk_test_...) before running." >&2
  exit 1
fi
if [[ "${STRIPE_SECRET_KEY}" != sk_test_* ]]; then
  echo "Refusing to run: STRIPE_SECRET_KEY is not a test key." >&2
  exit 1
fi

api() {
  curl -sS https://api.stripe.com/v1/"$1" -u "${STRIPE_SECRET_KEY}:" "${@:2}"
}

price_for() {
  local lookup="$1"
  api "prices?lookup_keys[]=${lookup}&limit=1" | python3 -c 'import json,sys; data=json.load(sys.stdin); print(data["data"][0]["id"] if data.get("data") else "")'
}

product_for() {
  local code="$1"
  api "products/search?query=metadata[\"taza_plan\"]:\"${code}\"" | python3 -c 'import json,sys; data=json.load(sys.stdin); print(data["data"][0]["id"] if data.get("data") else "")'
}

ensure_product() {
  local code="$1" name="$2"
  local existing
  existing="$(product_for "$code")"
  if [[ -n "$existing" ]]; then
    echo "$existing"
    return
  fi
  api products -d "name=${name}" -d "metadata[taza_plan]=${code}" | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])'
}

ensure_price() {
  local lookup="$1" product="$2" amount="$3" interval="$4"
  local existing
  existing="$(price_for "$lookup")"
  if [[ -n "$existing" ]]; then
    echo "$existing"
    return
  fi
  api prices \
    -d "product=${product}" \
    -d "currency=eur" \
    -d "unit_amount=${amount}" \
    -d "recurring[interval]=${interval}" \
    -d "lookup_key=${lookup}" \
    -d "nickname=${lookup}" | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])'
}

essential="$(ensure_product ESSENTIAL "TAZA Essential")"
pro="$(ensure_product PRO "TAZA Pro")"
business="$(ensure_product BUSINESS "TAZA Business")"

echo "STRIPE_PRICE_ESSENTIAL_MONTHLY=$(ensure_price taza_essential_monthly "$essential" 1499 month)"
echo "STRIPE_PRICE_ESSENTIAL_YEARLY=$(ensure_price taza_essential_yearly "$essential" 14990 year)"
echo "STRIPE_PRICE_PRO_MONTHLY=$(ensure_price taza_pro_monthly "$pro" 2999 month)"
echo "STRIPE_PRICE_PRO_YEARLY=$(ensure_price taza_pro_yearly "$pro" 29990 year)"
echo "STRIPE_PRICE_BUSINESS_MONTHLY=$(ensure_price taza_business_monthly "$business" 5999 month)"
echo "STRIPE_PRICE_BUSINESS_YEARLY=$(ensure_price taza_business_yearly "$business" 59990 year)"
echo
echo "Copy those lines into .env. You can also paste existing Price IDs there and skip this script."
echo "Then configure the Customer Portal in the Stripe Dashboard and forward webhooks. See docs/STRIPE_SETUP.md."
