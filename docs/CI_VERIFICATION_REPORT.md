# Android verification report

- Commit: `f51f64ceb9068958a2082e0f74aaba00c13d73cb`
- Run: https://github.com/adnan2638/personal-life-tracker/actions/runs/50929774430
- Date: 2026-12-21T23:59:18Z

## Exit codes

```
prepare=0
stable_build=1
gating_stable=0
personal_build=0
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
e: The daemon has terminated unexpectedly on startup attempt #1 with error code: 0. The daemon process output:
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/test/java/com/adnan/personallifetracker/feature/deepfocus/domain/DeepFocusPolicyTest.kt:268:20 Argument type mismatch: actual type is 'kotlin.collections.Set<kotlin.String>', but 'kotlin.Boolean' was expected.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/test/java/com/adnan/personallifetracker/feature/deepfocus/domain/DeepFocusPolicyTest.kt:268:59 Argument type mismatch: actual type is 'kotlin.Boolean', but 'kotlin.collections.Iterable<T>' was expected.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/test/java/com/adnan/personallifetracker/feature/deepfocus/domain/DeepFocusPolicyTest.kt:269:20 Argument type mismatch: actual type is 'kotlin.collections.Set<kotlin.String>', but 'kotlin.Boolean' was expected.
e: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/test/java/com/adnan/personallifetracker/feature/deepfocus/domain/DeepFocusPolicyTest.kt:269:59 Argument type mismatch: actual type is 'kotlin.Boolean', but 'kotlin.collections.Iterable<T>' was expected.
FAILURE: Build failed with an exception.
* What went wrong:
Execution failed for task ':app:compileDebugUnitTestKotlin'.
org.gradle.api.tasks.TaskExecutionException: Execution failed for task ':app:compileDebugUnitTestKotlin'.
```
