

## To Run Unit Test Suite
Select  Run ‘Tests in app’   in the test app module.
## To Generate Coverage Report
```
    ./gradlew :app:jacocoTestReport
    
```
View the report: The HTML report is generated at: app/build/reports/jacoco/jacocoTestReport/html/index.html

## Android device test coverage

Device coverage instrumentation is disabled for normal debug launches. Enable it when running coverage tests with

```sh
./gradlew :app:connectedDebugAndroidTest -PandroidTestCoverage=true
```

## Slow emulator startup

If a debug launch times out on an emulator, install the normal APK and precompile it on the device. This preserves app data and can take several minutes. Use the emulator serial shown by `adb devices`.

```powershell
.\gradlew.bat :app:assembleDebug
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
& $adb -s emulator-5554 install -r .\app\build\outputs\apk\debug\app-debug.apk
& $adb -s emulator-5554 shell cmd package compile -m speed -f com.example.pw
& $adb -s emulator-5554 shell am start -W -n com.example.pw/.MainActivity
```

Android Studio's Apply Changes can attach a deployment agent during startup. Use a regular Run when diagnosing startup timeouts. Reinstalling the APK may require repeating the compilation step.

