# Scheduler for Android
A local-first goal tracker for 2027. No personal plans or credentials are included. Import a plan or backup from the existing Scheduler app, or add tasks and goals.

- Daily, weekly, monthly, quarterly, annual views, editable tasks and recurring schedules, goal and habit tracking, journal and category logs.
- Task stopwatch with saved time entries.
- Android notifications: enable notifications in Settings; edit a timed task and choose Reminder = Yes. Exact timing depends on Android alarm permission and device power management.
- Android home screen: long-press launcher, choose Widgets, add Scheduler. Scroll and tap a task to toggle completion.
- Import/export JSON and CSV; local data only. No cloud sync or account integration.

## Build
GitHub Actions runs Gradle assembleDebug and uploads the APK in a ZIP artifact. The debug APK is intended for personal testing. Export a backup before reinstalling; cloud builds can use different debug signing keys.


## Version 1.1
- Task-specific audible alarms with optional independent alert time, native alarm volume, vibration, 5-minute snooze, dismiss, 2-minute automatic stop, one-minute test, and exact-alarm permission guidance. If exact alarms are unavailable, Android may delay the fallback notification.
- Drag task cards by the handle to reorder within a day; moving to the top promotes the task to High. The widget mirrors the priority order.
- Daily planner no longer includes the daily reflection card; existing journal data remains available.

## Version 1.2

Multi-year planning: select any valid calendar date and change the planning year on dashboard/month/quarter/year. Navigate across year boundaries. Recurring tasks can have a custom end date across years. Existing 2027 plans, reviews and data remain compatible. Annual goal year is derived from its due date.


## Version 1.3
- Renamed the Android app and home-screen widget to Scheduler.
- Added category management: create, rename, recolour and delete categories. Deletion safely reassigns linked tasks, goals, records and sessions.
- Multiple independent task timers can run simultaneously. Each timer can be paused, resumed and saved separately; existing single-timer state migrates automatically.

## Version 1.3
- Daily-first Scheduler home with selected-date agenda, completion summary, priority count and upcoming tasks.
- Mobile navigation drawer; desktop navigation remains a persistent sidebar.
- Recurrence options now include yearly schedules, custom intervals in days/weeks/months, and individually selected dates through the calendar date picker.
- Selected-date recurrence creates task occurrences on the chosen dates and keeps them linked as a series for later edits.
- Existing alarms, independent timers, drag-to-prioritise, multi-year date navigation and local backup/import remain supported.

## Version 1.4
- Task cards across the dashboard, upcoming tasks, daily and weekly views, and category views now have icon-only timer, alarm, edit and delete actions.
- Time-based tasks show live actual duration against planned minutes, including paused/active timer time and saved sessions. Completion status remains independent of tracked time. Overruns retain actual time.
- Direct task deletion confirms first and keeps recorded sessions, saving any active timer as a final session. Recurring tasks delete only the selected occurrence.
