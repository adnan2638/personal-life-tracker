# Android verification report

- Commit: `26101734796e9ce98d463b9927acc4f6ec37d7c2`
- Run: https://github.com/adnan2638/personal-life-tracker/actions/runs/50929240877
- Date: 2026-12-21T23:53:59Z

## Exit codes

```
prepare=0
stable_build=1
gating_stable=0
personal_build=1
gating_personal=0
tests=0 failures=0 errors=0 skipped=0
no_test_results=1
test_summary_exit=1
```

## Test summary

```
tests=0 failures=0 errors=0 skipped=0
no_test_results=1
test_summary_exit=1
```

## Gating

```
gating_stable=0
gating_personal=0
```

## Build log errors (diagnostic)

```
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/deepfocus/data/DataStoreDeepFocusRepository.kt:39:17 Unresolved reference 'DeepFocusPolicy'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayScreen.kt:340:17 Unresolved reference 'onOpenDeepFocus'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayScreen.kt:355:46 Unresolved reference 'onOpenDeepFocus'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Not enough information to infer type argument for 'T1'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Not enough information to infer type argument for 'T2'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:109:9 Unresolved reference 'deepFocusRepository'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:110:9 Unresolved reference 'deepFocusRepository'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:111:9 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:111:17 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:113:9 Unresolved reference 'DeepFocusTodaySummary'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:114:30 Unresolved reference 'enabled'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:19 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:19 Not enough information to infer type argument for 'T'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:26 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:28 Unresolved reference 'DeepFocusPolicy'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:117:19 Unresolved reference 'endAtEpochMillis'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:118:36 Unresolved reference 'deepFocusPermissionSource'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:119:17 Unresolved reference 'DeepFocusAccessibilityStatus'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:120:35 Unresolved reference 'blockedPackages'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:124:38 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:124:38 Not enough information to infer type argument for 'T4'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:124:38 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:129:40 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:130:9 Unresolved reference 'ExtraSummaries'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:133:42 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:133:42 Not enough information to infer type argument for 'T4'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:133:42 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:139:34 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:140:55 Function 'component1()' is ambiguous for this expression: 
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:140:55 Function 'component2()' is ambiguous for this expression: 
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:140:55 Function 'component3()' is ambiguous for this expression: 
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:169:46 Unresolved reference 'overview'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:170:42 Unresolved reference 'overview'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:171:39 Unresolved reference 'isEnabled'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/navigation/PersonalLifeTrackerNavHost.kt:217:21 No parameter with name 'onOpenDeepFocus' found.
FAILURE: Build failed with an exception.
* What went wrong:
Execution failed for task ':app:compileDebugKotlin'.
org.gradle.api.tasks.TaskExecutionException: Execution failed for task ':app:compileDebugKotlin'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/deepfocus/data/DataStoreDeepFocusRepository.kt:39:17 Unresolved reference 'DeepFocusPolicy'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayScreen.kt:340:17 Unresolved reference 'onOpenDeepFocus'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayScreen.kt:355:46 Unresolved reference 'onOpenDeepFocus'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Not enough information to infer type argument for 'T1'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Not enough information to infer type argument for 'T2'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:108:40 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:109:9 Unresolved reference 'deepFocusRepository'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:110:9 Unresolved reference 'deepFocusRepository'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:111:9 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:111:17 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:113:9 Unresolved reference 'DeepFocusTodaySummary'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:114:30 Unresolved reference 'enabled'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:19 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:19 Not enough information to infer type argument for 'T'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:26 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:116:28 Unresolved reference 'DeepFocusPolicy'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:117:19 Unresolved reference 'endAtEpochMillis'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:118:36 Unresolved reference 'deepFocusPermissionSource'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:119:17 Unresolved reference 'DeepFocusAccessibilityStatus'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:120:35 Unresolved reference 'blockedPackages'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:124:38 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:124:38 Not enough information to infer type argument for 'T4'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:124:38 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:129:40 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:130:9 Unresolved reference 'ExtraSummaries'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:133:42 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:133:42 Not enough information to infer type argument for 'T4'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:133:42 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:139:34 Cannot infer type for this parameter. Please specify it explicitly.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:140:55 Function 'component1()' is ambiguous for this expression: 
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:140:55 Function 'component2()' is ambiguous for this expression: 
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:140:55 Function 'component3()' is ambiguous for this expression: 
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:169:46 Unresolved reference 'overview'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:170:42 Unresolved reference 'overview'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/feature/today/presentation/TodayViewModel.kt:171:39 Unresolved reference 'isEnabled'.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/navigation/PersonalLifeTrackerNavHost.kt:217:21 No parameter with name 'onOpenDeepFocus' found.
FAILURE: Build failed with an exception.
* What went wrong:
Execution failed for task ':app:compileDebugKotlin'.
```
