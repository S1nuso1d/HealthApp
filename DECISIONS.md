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
