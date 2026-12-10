#!/usr/bin/env python3
"""CI helper: assert PERSONAL_BUILD gating in the freshly built APK configuration.

usage: verify_gating.py {stable|personal}

Checks the merged AndroidManifest (android:enabled on every Deep Focus component) and the
generated BuildConfig.PERSONAL_BUILD flag for the requested configuration. Exits non-zero on
any mismatch so CI fails loudly if the stable build ever exposes Deep Focus.
"""
import glob
import re
import sys
import xml.etree.ElementTree as ET

NS = "{http://schemas.android.com/apk/res/android}"
COMPONENTS = (
    "DeepFocusAccessibilityService",
    "DeepFocusBlockActivity",
    "DeepFocusEndSessionReceiver",
    "DeepFocusBootReceiver",
)


def main() -> int:
    if len(sys.argv) != 2 or sys.argv[1] not in ("stable", "personal"):
        print("usage: verify_gating.py {stable|personal}")
        return 2
    variant = sys.argv[1]
    expected = variant == "personal"
    ok = True

    manifests = [
        p for p in glob.glob("app/build/intermediates/**/AndroidManifest.xml", recursive=True)
        if "merged" in p
    ]
    if not manifests:
        print("FAIL: merged manifest not found")
        ok = False
    else:
        root = ET.parse(manifests[0]).getroot()
        app = root.find("application")
        for suffix in COMPONENTS:
            node = None
            for tag in ("service", "activity", "receiver"):
                for candidate in app.findall(tag):
                    if (candidate.get(NS + "name") or "").endswith(suffix):
                        node = candidate
            enabled = node.get(NS + "enabled") if node is not None else None
            print(f"{variant} merged manifest {suffix} android:enabled={enabled}")
            if enabled != str(expected).lower():
                print(f"FAIL: {variant} build must set android:enabled={str(expected).lower()} on {suffix}")
                ok = False

    build_configs = glob.glob("app/build/generated/source/buildConfig/**/BuildConfig.java", recursive=True)
    if not build_configs:
        print("FAIL: BuildConfig.java not found")
        ok = False
    else:
        text = open(build_configs[0], encoding="utf-8").read()
        match = re.search(r"PERSONAL_BUILD\s*=\s*(true|false)", text)
        actual = match.group(1) if match else "MISSING"
        print(f"{variant} BuildConfig.PERSONAL_BUILD={actual}")
        if actual != str(expected).lower():
            print(f"FAIL: {variant} build must have PERSONAL_BUILD={str(expected).lower()}")
            ok = False

    print("gating check:", "PASSED" if ok else "FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
