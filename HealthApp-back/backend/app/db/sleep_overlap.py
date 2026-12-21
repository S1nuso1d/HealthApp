"""SQLite write-time protection for sleep intervals."""

from sqlalchemy.exc import IntegrityError

MARKER = "healthapp_sleep_overlap"
DETAIL = "На выбранное время уже записан сон. Измените интервал."


def install_sleep_overlap(connection):
    if connection.dialect.name != "sqlite":
        return
    for operation, name, exclusion in (
        ("INSERT", "sleep_overlap_insert", ""),
        ("UPDATE OF user_id, sleep_start, sleep_end", "sleep_overlap_update", "AND id != OLD.id"),
    ):
        connection.exec_driver_sql(f"""
            CREATE TRIGGER IF NOT EXISTS {name}
            BEFORE {operation} ON sleep_records
            WHEN EXISTS (
                SELECT 1 FROM sleep_records
                WHERE user_id = NEW.user_id
                  AND sleep_start < NEW.sleep_end
                  AND sleep_end > NEW.sleep_start
                  {exclusion}
            )
            BEGIN
                SELECT RAISE(ABORT, '{MARKER}');
            END
        """)


def is_sleep_overlap(exc):
    return isinstance(exc, IntegrityError) and MARKER in str(exc.orig)
