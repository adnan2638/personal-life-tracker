#!/usr/bin/env python3
"""CI helper: print unit-test totals and every failing testcase from the Gradle XML results."""
import glob
import xml.etree.ElementTree as ET


def main() -> int:
    xmls = sorted(glob.glob("app/build/test-results/**/*.xml", recursive=True))
    if not xmls:
        print("tests=0 failures=0 errors=0 skipped=0")
        print("no_test_results=1")
        return 1

    tests = fails = errors = skipped = 0
    failing = []
    for path in xmls:
        root = ET.parse(path).getroot()
        tests += int(root.get("tests", 0))
        fails += int(root.get("failures", 0))
        errors += int(root.get("errors", 0))
        skipped += int(root.get("skipped", 0))
        if int(root.get("failures", 0)) or int(root.get("errors", 0)):
            failing.append((path, root))
    print(f"tests={tests} failures={fails} errors={errors} skipped={skipped}")
    for path, root in failing:
        print("FAILING SUITE:", path)
        for case in root.iter("testcase"):
            for bad in list(case.iter("failure")) + list(case.iter("error")):
                print("  ", case.get("classname"), case.get("name"), "->", (bad.get("message") or "")[:500])
    return 1 if (fails or errors) else 0


if __name__ == "__main__":
    raise SystemExit(main())
