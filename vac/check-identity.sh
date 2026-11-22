#!/usr/bin/env bash
# Source-level identity + icon check for VAC HA (runs before every release build).
set -euo pipefail
cd "$(dirname "$0")/.."
fail=0
grep -q 'private const val VAC_APPLICATION_ID = "us.vacinc.ha"' build-logic/convention/src/main/kotlin/AndroidApplicationConventionPlugin.kt \
    && grep -q 'applicationId = VAC_APPLICATION_ID' build-logic/convention/src/main/kotlin/AndroidApplicationConventionPlugin.kt \
    || { echo "applicationId is not us.vacinc.ha" >&2; fail=1; }
grep -q '<string name="app_name">VAC HA</string>' common/src/main/res/values/strings.xml || { echo "app_name is not VAC HA" >&2; fail=1; }
grep -q '<color name="colorLauncherBackground">#8E24AA</color>' common/src/main/res/values/colors.xml || { echo "launcher color drifted" >&2; fail=1; }
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
    for f in ic_launcher ic_launcher_round; do
        [[ -s "app/src/main/res/mipmap-$d/$f.png" ]] || { echo "missing icon mipmap-$d/$f.png" >&2; fail=1; }
    done
done
for f in app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml \
         wear/src/main/res/mipmap-anydpi/ic_launcher.xml wear/src/main/res/mipmap-anydpi/ic_launcher_round.xml; do
    [[ -s "$f" ]] || { echo "missing adaptive icon $f" >&2; fail=1; }
done
exit $fail
