# Android verification report

- Commit: `57ba9ec622fd6e9ca510844c87ceccf14836e018`
- Run: https://github.com/adnan2638/personal-life-tracker/actions/runs/51907878929
- Date: 2026-12-26T06:17:52Z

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

## Build errors — stable (compiler/gradle excerpts)

```
> Task :app:processDebugResources FAILED
FAILURE: Build failed with an exception.
* What went wrong:
Execution failed for task ':app:processDebugResources'.
     ERROR: /home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/res/xml/deep_focus_accessibility_service.xml:19: AAPT: error: 'flagDefault|flagIncludeNotImportantWindows' is incompatible with attribute accessibilityFlags (attr) flags [flagDefault=1, flagEnableAccessibilityVolume=128, flagIncludeNotImportantViews=2, flagInputMethodEditor=32768, flagReportViewIds=16, flagRequestAccessibilityButton=256, flagRequestEnhancedWebAccessibility=8, flagRequestFilterKeyEvents=32, flagRequestFingerprintGestures=512, flagRequestMultiFingerGestures=4096, flagRequestShortcutWarningDialogSpokenFeedback=1024, flagRequestTouchExplorationMode=4, flagRetrieveInteractiveWindows=64, flagSendMotionEvents=16384, flagServiceHandlesDoubleTap=2048].
org.gradle.api.tasks.TaskExecutionException: Execution failed for task ':app:processDebugResources'.
ERROR: /home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/res/xml/deep_focus_accessibility_service.xml:19: AAPT: error: 'flagDefault|flagIncludeNotImportantWindows' is incompatible with attribute accessibilityFlags (attr) flags [flagDefault=1, flagEnableAccessibilityVolume=128, flagIncludeNotImportantViews=2, flagInputMethodEditor=32768, flagReportViewIds=16, flagRequestAccessibilityButton=256, flagRequestEnhancedWebAccessibility=8, flagRequestFilterKeyEvents=32, flagRequestFingerprintGestures=512, flagRequestMultiFingerGestures=4096, flagRequestShortcutWarningDialogSpokenFeedback=1024, flagRequestTouchExplorationMode=4, flagRetrieveInteractiveWindows=64, flagSendMotionEvents=16384, flagServiceHandlesDoubleTap=2048].
```

## Build errors — personal (compiler/gradle excerpts)

```
> Task :app:processDebugResources FAILED
FAILURE: Build failed with an exception.
* What went wrong:
Execution failed for task ':app:processDebugResources'.
     ERROR: /home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/res/xml/deep_focus_accessibility_service.xml:19: AAPT: error: 'flagDefault|flagIncludeNotImportantWindows' is incompatible with attribute accessibilityFlags (attr) flags [flagDefault=1, flagEnableAccessibilityVolume=128, flagIncludeNotImportantViews=2, flagInputMethodEditor=32768, flagReportViewIds=16, flagRequestAccessibilityButton=256, flagRequestEnhancedWebAccessibility=8, flagRequestFilterKeyEvents=32, flagRequestFingerprintGestures=512, flagRequestMultiFingerGestures=4096, flagRequestShortcutWarningDialogSpokenFeedback=1024, flagRequestTouchExplorationMode=4, flagRetrieveInteractiveWindows=64, flagSendMotionEvents=16384, flagServiceHandlesDoubleTap=2048].
```

## Build log tail — stable (last 60 lines)

```
	at org.gradle.internal.operations.DefaultBuildOperationRunner.execute(DefaultBuildOperationRunner.java:59)
	at org.gradle.internal.operations.DefaultBuildOperationRunner.call(DefaultBuildOperationRunner.java:53)
	at org.gradle.internal.operations.DefaultBuildOperationExecutor.call(DefaultBuildOperationExecutor.java:73)
	at org.gradle.api.internal.tasks.execution.EventFiringTaskExecuter.execute(EventFiringTaskExecuter.java:52)
	at org.gradle.execution.plan.LocalTaskNodeExecutor.execute(LocalTaskNodeExecutor.java:42)
	at org.gradle.execution.taskgraph.DefaultTaskExecutionGraph$InvokeNodeExecutorsAction.execute(DefaultTaskExecutionGraph.java:331)
	at org.gradle.execution.taskgraph.DefaultTaskExecutionGraph$InvokeNodeExecutorsAction.execute(DefaultTaskExecutionGraph.java:318)
	at org.gradle.execution.taskgraph.DefaultTaskExecutionGraph$BuildOperationAwareExecutionAction.lambda$execute$0(DefaultTaskExecutionGraph.java:314)
	at org.gradle.internal.operations.CurrentBuildOperationRef.with(CurrentBuildOperationRef.java:80)
	at org.gradle.execution.taskgraph.DefaultTaskExecutionGraph$BuildOperationAwareExecutionAction.execute(DefaultTaskExecutionGraph.java:314)
	at org.gradle.execution.taskgraph.DefaultTaskExecutionGraph$BuildOperationAwareExecutionAction.execute(DefaultTaskExecutionGraph.java:303)
	at org.gradle.execution.plan.DefaultPlanExecutor$ExecutorWorker.execute(DefaultPlanExecutor.java:463)
	at org.gradle.execution.plan.DefaultPlanExecutor$ExecutorWorker.run(DefaultPlanExecutor.java:380)
	at org.gradle.internal.concurrent.ExecutorPolicy$CatchAndRecordFailures.onExecute(ExecutorPolicy.java:64)
	at org.gradle.internal.concurrent.AbstractManagedExecutor$1.run(AbstractManagedExecutor.java:47)
Caused by: com.android.builder.internal.aapt.v2.Aapt2Exception: Android resource linking failed
ERROR: /home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/res/xml/deep_focus_accessibility_service.xml:19: AAPT: error: 'flagDefault|flagIncludeNotImportantWindows' is incompatible with attribute accessibilityFlags (attr) flags [flagDefault=1, flagEnableAccessibilityVolume=128, flagIncludeNotImportantViews=2, flagInputMethodEditor=32768, flagReportViewIds=16, flagRequestAccessibilityButton=256, flagRequestEnhancedWebAccessibility=8, flagRequestFilterKeyEvents=32, flagRequestFingerprintGestures=512, flagRequestMultiFingerGestures=4096, flagRequestShortcutWarningDialogSpokenFeedback=1024, flagRequestTouchExplorationMode=4, flagRetrieveInteractiveWindows=64, flagSendMotionEvents=16384, flagServiceHandlesDoubleTap=2048].
    
	at com.android.builder.internal.aapt.v2.Aapt2Exception$Companion.create(Aapt2Exception.kt:45)
	at com.android.builder.internal.aapt.v2.Aapt2Exception$Companion.create$default(Aapt2Exception.kt:33)
	at com.android.build.gradle.internal.res.Aapt2ErrorUtils.rewriteException(Aapt2ErrorUtils.kt:262)
	at com.android.build.gradle.internal.res.Aapt2ErrorUtils.rewriteLinkException(Aapt2ErrorUtils.kt:133)
	at com.android.build.gradle.internal.res.Aapt2ProcessResourcesRunnableKt.processResources(Aapt2ProcessResourcesRunnable.kt:76)
	at com.android.build.gradle.internal.res.LinkApplicationAndroidResourcesTask$Companion.invokeAaptForSplit(LinkApplicationAndroidResourcesTask.kt:942)
	at com.android.build.gradle.internal.res.LinkApplicationAndroidResourcesTask$Companion.access$invokeAaptForSplit(LinkApplicationAndroidResourcesTask.kt:796)
	at com.android.build.gradle.internal.res.LinkApplicationAndroidResourcesTask$TaskAction.run(LinkApplicationAndroidResourcesTask.kt:432)
	at com.android.build.gradle.internal.profile.ProfileAwareWorkAction.execute(ProfileAwareWorkAction.kt:74)
	at org.gradle.workers.internal.DefaultWorkerServer.execute(DefaultWorkerServer.java:63)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1$1.create(NoIsolationWorkerFactory.java:66)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1$1.create(NoIsolationWorkerFactory.java:62)
	at org.gradle.internal.classloader.ClassLoaderUtils.executeInClassloader(ClassLoaderUtils.java:100)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1.lambda$execute$0(NoIsolationWorkerFactory.java:62)
	at org.gradle.workers.internal.AbstractWorker$1.call(AbstractWorker.java:44)
	at org.gradle.workers.internal.AbstractWorker$1.call(AbstractWorker.java:41)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$CallableBuildOperationWorker.execute(DefaultBuildOperationRunner.java:200)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$CallableBuildOperationWorker.execute(DefaultBuildOperationRunner.java:195)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$2.execute(DefaultBuildOperationRunner.java:66)
	at org.gradle.internal.operations.DefaultBuildOperationRunner$2.execute(DefaultBuildOperationRunner.java:59)
	at org.gradle.internal.operations.DefaultBuildOperationRunner.execute(DefaultBuildOperationRunner.java:157)
	at org.gradle.internal.operations.DefaultBuildOperationRunner.execute(DefaultBuildOperationRunner.java:59)
	at org.gradle.internal.operations.DefaultBuildOperationRunner.call(DefaultBuildOperationRunner.java:53)
	at org.gradle.internal.operations.DefaultBuildOperationExecutor.call(DefaultBuildOperationExecutor.java:73)
	at org.gradle.workers.internal.AbstractWorker.executeWrappedInBuildOperation(AbstractWorker.java:41)
	at org.gradle.workers.internal.NoIsolationWorkerFactory$1.execute(NoIsolationWorkerFactory.java:59)
	at org.gradle.workers.internal.DefaultWorkerExecutor.lambda$submitWork$0(DefaultWorkerExecutor.java:174)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.runExecution(DefaultConditionalExecutionQueue.java:187)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.access$700(DefaultConditionalExecutionQueue.java:120)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner$1.run(DefaultConditionalExecutionQueue.java:162)
	at org.gradle.internal.Factories$1.create(Factories.java:31)
	at org.gradle.internal.work.DefaultWorkerLeaseService.withLocks(DefaultWorkerLeaseService.java:264)
	at org.gradle.internal.work.DefaultWorkerLeaseService.runAsWorkerThread(DefaultWorkerLeaseService.java:128)
	at org.gradle.internal.work.DefaultWorkerLeaseService.runAsWorkerThread(DefaultWorkerLeaseService.java:133)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.runBatch(DefaultConditionalExecutionQueue.java:157)
	at org.gradle.internal.work.DefaultConditionalExecutionQueue$ExecutionRunner.run(DefaultConditionalExecutionQueue.java:126)
	... 2 more


BUILD FAILED in 1m 13s
21 actionable tasks: 21 executed
--- stable apk outputs ---
```
