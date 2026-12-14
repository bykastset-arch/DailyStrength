# Daily Strength (Android)

Gaming-style workout tracker built with Kotlin, Jetpack Compose, Room and WorkManager.

## Included
- Daily workout logging: push-ups, squats, abs, plank seconds, notes.
- Editable daily targets.
- Room database for persistent workout history.
- Statistics: total push-ups, workout days, current streak, recent history.
- Daily reminder notification at a chosen time, scheduled with WorkManager.
- Android 13+ notification permission handling.

## Open in Android Studio
1. Install Android Studio (with Android SDK).
2. Choose **Open** and select this `DailyStrength` folder.
3. Allow Gradle sync. Use JDK 17.
4. Run the `app` configuration on an Android device or emulator.

The Gradle wrapper is not included; Android Studio can use its bundled Gradle or you can add a wrapper from Android Studio.

## Reminder behavior
WorkManager schedules a persistent one-time task and reschedules it for the next selected time. Android may defer background work slightly to preserve battery; this is not an exact-to-the-minute alarm. On Android 13+, allow notifications when prompted.

## Package
`com.example.dailystrength`
