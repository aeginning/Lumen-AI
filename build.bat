@echo off
where gradle >nul 2>nul || (echo Gradle 9.6.0 is required. Install Gradle or open this project in Android Studio.& exit /b 1)
gradle --version | findstr /c:"Gradle 9.6.0" >nul || (echo Expected Gradle 9.6.0.& exit /b 1)
gradle --no-daemon :app:assembleDebug :app:testDebugUnitTest
