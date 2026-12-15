#!/usr/bin/env bash
#
# Copyright (c) 2026 GRNET
#
# Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
# Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
# except in compliance with the Licence.
#
# You may obtain a copy of the Licence at:
# https://joinup.ec.europa.eu/software/page/eupl
#
# Unless required by applicable law or agreed to in writing, software distributed under
# the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
# ANY KIND, either express or implied. See the Licence for the specific language
# governing permissions and limitations under the Licence.
#
# Makes the certificates of this folder, which the tests of :grnetlab-trust-adapter read. They are
# committed, and valid for 100 years; their keys were never kept, so running this again replaces
# them all with new ones. Run it from any folder; it changes only the .pem files beside it.
# None carries a revocation address, as most certificates of the first pilot's lists do not.
set -euo pipefail
cd "$(dirname "$0")"
keys="$(mktemp -d)"
trap 'rm -rf "$keys"' EXIT

# certificate <file> <CA:TRUE|CA:FALSE> <its CA's file, or - for self-signed> [openssl options]
certificate() {
  local name="$1" constraint="$2" issuer="$3" usage=digitalSignature
  shift 3
  if [ "$constraint" = CA:TRUE ]; then usage=keyCertSign; fi
  local signer=()
  if [ "$issuer" != - ]; then signer=(-CA "$issuer.pem" -CAkey "$keys/$issuer"); fi
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -keyout "$keys/$name" \
    -subj "/CN=Test $name" -addext "basicConstraints=critical,$constraint" \
    -addext "keyUsage=critical,$usage" "${signer[@]}" -days 36500 "$@" -out "$name.pem" 2>/dev/null
}

# A CA and an issuer under it for each kind of attestation, and a CA for registration certificates.
for area in pid pub-eaa qeaa eaa; do
  certificate "$area-ca" CA:TRUE -
  certificate "$area-issuer" CA:FALSE "$area-ca"
done
certificate registration-ca CA:TRUE -

# PID issuers: under a second CA that the trusted one signed, and one whose time is over.
certificate pid-intermediate-ca CA:TRUE pid-ca
certificate pid-issuer-under-intermediate CA:FALSE pid-intermediate-ca
certificate pid-issuer-expired CA:FALSE pid-ca -not_before 20200101000000Z -not_after 20210101000000Z

# Verifiers: the CA that lists name is not self-signed, and verifiers send it with their own
# certificate (seen at a pilot's test bed, 2026-12-15).
certificate access-root-ca CA:TRUE -
certificate access-ca CA:TRUE access-root-ca
certificate verifier CA:FALSE access-ca
