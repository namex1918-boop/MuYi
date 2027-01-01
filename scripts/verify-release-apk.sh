#!/usr/bin/env bash
set -euo pipefail

expected=770ef990a793378940c6ae8c97a7c62fd0b564766a0c6acaf9edce05ab74af54
report=$("$1" verify --print-certs "$2")
actual=$(printf '%s\n' "$report" |
  awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ {print tolower($NF)}')
if [[ "$actual" != "$expected" ]]; then
  printf 'Release signing certificate mismatch. Expected exactly one signer: %s. Found: %s\n' "$expected" "${actual:-none}" >&2
  exit 1
fi
printf 'Verified release signing certificate SHA-256: %s\n' "$actual"
