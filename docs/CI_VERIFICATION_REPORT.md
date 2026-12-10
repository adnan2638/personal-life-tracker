# Android verification report

- Commit: `f3bb772f8302e3f8e03b03dbeb048c0aee65db43`
- Run: https://github.com/adnan2638/personal-life-tracker/actions/runs/48616121908
- Date: 2026-12-10T18:29:52Z

## Exit codes

```
prepare=0
stable_build=1
gating_stable=0
personal_build=0
gating_personal=0
tests=219 failures=2 errors=0 skipped=0
FAILING SUITE: app/build/test-results/testDebugUnitTest/TEST-com.adnan.personallifetracker.feature.quran.data.DataStoreDailySurahPreferencesRepositoryTest.xml
   com.adnan.personallifetracker.feature.quran.data.DataStoreDailySurahPreferencesRepositoryTest stored_choice_survives_a_repository_restart_over_the_same_file -> java.lang.IllegalStateException: There are multiple DataStores active for the same file: /tmp/daily_surah_prefs_test16753597728878379425/app_preferences.preferences_pb. You should either maintain your DataStore as a singleton or confirm that there is no two DataStore's active on the same file (by confirming that the scope is cancelled).
   com.adnan.personallifetracker.feature.quran.data.DataStoreDailySurahPreferencesRepositoryTest pending_marker_survives_a_restart_so_the_prompt_is_never_lost -> java.lang.IllegalStateException: There are multiple DataStores active for the same file: /tmp/daily_surah_prefs_test2178110896582881442/app_preferences.preferences_pb. You should either maintain your DataStore as a singleton or confirm that there is no two DataStore's active on the same file (by confirming that the scope is cancelled).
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
