# Decisions

## V5-001 — preserve baseline
Use separate worktree from confirmed v4.3.14. Do not change original checkout, user files, or main.

## V5-002 — narrow LAN bind
Default loopback for USB/emulator. Bind only the explicitly selected host on a Windows Private connection in LAN mode, rather than automatically opening all interfaces (0.0.0.0). Both workflows remain available; changing modes requires restarting launcher. No firewall changes automatically. Never use public HTTP or production secrets with this dev launcher.

## V5-003 — physical checks
No device support, health sensor accuracy or LAN acceptance claims unless confirmed physically. Preserve existing records and avoid loading user's measurements for diagnostic tests.

## V5-004 — migrations
Keep two historical chains intact until their compatibility has been proven on isolated databases. No stamp, destructive reset or production migration.

The compatibility check passed on fresh, both historical starting revisions and a disposable copy of the actual SQLite. Restore code only in V5; don't apply to the working DB until approved maintenance.

## V5.1-001 - identity and legacy data preservation
Preserve original/manual health records. Only adopt a unique exact previous HC row; reject ambiguous collisions. Never generate workouts or quantities to fill missing observations. Normalize raw timestamps to UTC before SQLite writes, reject future measurement intervals and distant future revisions.

## V5.1-002 - delete and permission safety
Backend supports explicit tombstones. Android manual snapshots are upserts only until durable scoped change-token state is implemented and verified. Do not equate inaccessible, revoked, missing or out-of-window records with deletion. Background uploads remain disabled.

## V5.1-003 - migration stop condition
Existing working SQLite contains two orphaned community relationships. Preserve data and block strict rehearsal/actual upgrade until parent recovery or an approved retention/quarantine policy. Do not stamp, delete or disable FK checks to make migration appear successful.

## V5.1-004 - physical compatibility evidence
Contributor application identity is not a hardware model. Report documented Health Connect export separately from real-device acceptance. Separate QA app ID and disposable database permit visual test without altering the installed user's application.
