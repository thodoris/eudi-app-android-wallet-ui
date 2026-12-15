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
# grnetlab CI: the Gradle commands of the build and tests, in one place, so that CI
# (.github/workflows/grnetlab-ci.yml) and the weekly drift job (grnetlab-drift.yml) run the same.
set -euo pipefail

usage() {
  cat <<'EOF'
Usage: grnetlab/ci/build-and-test.sh apk|tests|build-logic|all

Runs, in the repository this script belongs to (from any folder):
  apk          the debug APK of our flavour, arm64-v8a only (abi-arm64.init.gradle)
  tests        upstream's unit tests (testDemoDebugUnitTest), the app's tests in our flavour,
               and grnetlabCheck (each of our modules' tests and coverage minimum); goes on after
               a failure (--continue), so one run reports every compile error and failing module
  build-logic  the tests of our build logic, a build of its own (ADR-0004)
  all          the three, in this order; stops at the first that fails

It needs the memory upstream's gradle.properties asks for (an 8 GB heap).
EOF
}

cd "$(dirname "$0")/../.."

apk() { ./gradlew --no-daemon --init-script grnetlab/ci/abi-arm64.init.gradle :app:assembleGrnetlabDebug; }
tests() { ./gradlew --no-daemon --continue testDemoDebugUnitTest :app:testGrnetlabDebugUnitTest grnetlabCheck; }
build_logic() { ./gradlew --no-daemon -p grnetlab/build-logic check; }

case "${1:-}" in
  apk) apk ;;
  tests) tests ;;
  build-logic) build_logic ;;
  all) apk && tests && build_logic ;;
  -h | --help) usage ;;
  *) usage >&2; exit 2 ;;
esac
