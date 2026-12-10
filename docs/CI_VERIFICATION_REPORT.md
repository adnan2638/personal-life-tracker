# Android verification report

- Commit: `a83388f3ed8cd9391ffc04260a35f9c192a23870`
- Run: https://github.com/adnan2638/personal-life-tracker/actions/runs/48613936934
- Date: 2026-12-10T18:19:31Z

## Exit codes

```
prepare=0
stable_build=1
gating_stable=0
personal_build=0
gating_personal=0
tests=219 failures=2 errors=0 skipped=0
FAILING SUITE: app/build/test-results/testDebugUnitTest/TEST-com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPolicyTest.xml
   com.adnan.personallifetracker.feature.deepfocus.domain.DeepFocusPolicyTest essential_system_surfaces_are_never_blocked_even_if_the_user_selected_them -> java.lang.AssertionError: essential must stay available: android
FAILING SUITE: app/build/test-results/testDebugUnitTest/TEST-com.adnan.personallifetracker.feature.quran.domain.ObserveDailySurahUseCaseTest.xml
   com.adnan.personallifetracker.feature.quran.domain.ObserveDailySurahUseCaseTest disabling_preserves_history_and_anchor_and_reenabling_resumes_the_same_sequence -> java.util.NoSuchElementException: Collection contains no element matching the predicate.
test_summary_exit=1
```

## Test summary

```
tests=219 failures=2 errors=0 skipped=0
test_summary_exit=1
```

## Gating

```
gating_stable=0
gating_personal=0
```
