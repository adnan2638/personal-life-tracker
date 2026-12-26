# Android verification report

- Commit: `de61546f937a49b1031aa1c3880ae9c9afa706f2`
- Run: https://github.com/adnan2638/personal-life-tracker/actions/runs/51909178811
- Date: 2026-12-26T06:31:14Z

## Exit codes

```
prepare=0
stable_build=0
gating_stable=0
personal_build=0
gating_personal=0
tests=232 failures=0 errors=0 skipped=0
test_summary_exit=0
```

## Test summary

```
tests=232 failures=0 errors=0 skipped=0
test_summary_exit=0
```

## Gating

```
gating_stable=0
gating_personal=0
```

## Build errors — stable (compiler/gradle excerpts)

```
(no error lines found in build-stable.log)
```

## Build errors — personal (compiler/gradle excerpts)

```
(no error lines found in build-personal.log)
```

## Build log tail — stable (last 60 lines)

```
> Task :app:mergeDebugResources
> Task :app:parseDebugLocalResources
> Task :app:processDebugMainManifest
> Task :app:processDebugManifest
> Task :app:preDebugUnitTestBuild UP-TO-DATE
> Task :app:javaPreCompileDebugUnitTest
> Task :app:processDebugManifestForPackage
> Task :app:javaPreCompileDebug
> Task :app:mergeDebugNativeDebugMetadata NO-SOURCE
> Task :app:mergeDebugShaders
> Task :app:compileDebugShaders NO-SOURCE
> Task :app:generateDebugAssets UP-TO-DATE
> Task :app:mergeDebugAssets
> Task :app:compressDebugAssets
> Task :app:desugarDebugFileDependencies
> Task :app:processDebugResources
> Task :app:checkDebugDuplicateClasses
> Task :app:kspDebugKotlin
> Task :app:mergeExtDexDebug
> Task :app:mergeDebugJniLibFolders
> Task :app:mergeLibDexDebug
> Task :app:mergeDebugNativeLibs
> Task :app:validateSigningDebug
> Task :app:writeDebugAppMetadata
> Task :app:writeDebugSigningConfigVersions

> Task :app:stripDebugDebugSymbols
Unable to strip the following libraries, packaging them as they are: libandroidx.graphics.path.so, libdatastore_shared_counter.so.

> Task :app:compileDebugKotlin
w: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/MainActivity.kt:66:16 'fun setStatusBarColor(p0: Int): Unit' is deprecated. Deprecated in Java.
w: file:///home/runner/work/personal-life-tracker/personal-life-tracker/app/src/main/java/com/adnan/personallifetracker/MainActivity.kt:67:16 'fun setNavigationBarColor(p0: Int): Unit' is deprecated. Deprecated in Java.

> Task :app:compileDebugJavaWithJavac
> Task :app:hiltAggregateDepsDebug
> Task :app:hiltJavaCompileDebug
> Task :app:processDebugJavaRes
> Task :app:bundleDebugClassesToCompileJar
> Task :app:transformDebugClassesWithAsm
> Task :app:bundleDebugClassesToRuntimeJar
> Task :app:mergeDebugJavaResource
> Task :app:kspDebugUnitTestKotlin
> Task :app:dexBuilderDebug
> Task :app:mergeDebugGlobalSynthetics
> Task :app:mergeProjectDexDebug
> Task :app:packageDebug
> Task :app:createDebugApkListingFileRedirect
> Task :app:assembleDebug
> Task :app:compileDebugUnitTestKotlin
> Task :app:compileDebugUnitTestJavaWithJavac NO-SOURCE
> Task :app:hiltAggregateDepsDebugUnitTest
> Task :app:hiltJavaCompileDebugUnitTest NO-SOURCE
> Task :app:processDebugUnitTestJavaRes
> Task :app:transformDebugUnitTestClassesWithAsm
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 2m 41s
50 actionable tasks: 50 executed
--- stable apk outputs ---
app/build/outputs/apk/debug/app-debug.apk
```
