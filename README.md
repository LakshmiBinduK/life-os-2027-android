# Life OS 2027 for Android
A local-first goal tracker for 2027. No personal plans or credentials are included. Import a plan or backup from the existing Life OS app, or add tasks and goals.

- Daily, weekly, monthly, quarterly, annual views, editable tasks and recurring schedules, goal and habit tracking, journal and category logs.
- Task stopwatch with saved time entries.
- Android notifications: enable notifications in Settings; edit a timed task and choose Reminder = Yes. Exact timing depends on Android alarm permission and device power management.
- Android home screen: long-press launcher, choose Widgets, add Life OS. Scroll and tap a task to toggle completion.
- Import/export JSON and CSV; local data only. No cloud sync or account integration.

## Build
GitHub Actions runs Gradle assembleDebug and uploads the APK in a ZIP artifact. The debug APK is intended for personal testing. Export a backup before reinstalling; cloud builds can use different debug signing keys.

