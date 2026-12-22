"""Regression tests for the migration tooling; all databases are synthetic."""

from contextlib import closing
import sqlite3

import pytest

from sqlite_migration_guard import copy_sqlite, inspect, migrate_disposable


def test_backup_includes_committed_wal_and_does_not_overwrite(tmp_path):
    source = tmp_path / "source.db"
    backup = tmp_path / "backup.db"
    with closing(sqlite3.connect(source)) as db:
        db.execute("PRAGMA journal_mode=WAL")
        db.execute("CREATE TABLE sample (n INTEGER)")
        db.execute("INSERT INTO sample VALUES (1)")
        db.commit()

        copy_sqlite(source, backup)
        with closing(sqlite3.connect(backup)) as copied:
            assert copied.execute("SELECT n FROM sample").fetchall() == [(1,)]
        before = backup.read_bytes()
        db.execute("INSERT INTO sample VALUES (2)")
        db.commit()
        with pytest.raises(FileExistsError):
            copy_sqlite(source, backup)
        assert backup.read_bytes() == before
        with pytest.raises(FileExistsError):
            copy_sqlite(source, source)


def test_destination_sidecars_prevent_copy(tmp_path):
    source = tmp_path / "source.db"
    with closing(sqlite3.connect(source)) as db:
        db.execute("CREATE TABLE sample (n INTEGER)")
    backup = tmp_path / "backup.db"
    (tmp_path / "backup.db-wal").touch()
    with pytest.raises(FileExistsError):
        copy_sqlite(source, backup)
    assert not backup.exists()


def test_restore_creates_new_file_and_preserves_known_inconsistency(tmp_path):
    source = tmp_path / "source.db"
    backup = tmp_path / "backup.db"
    restore = tmp_path / "restored.db"
    with closing(sqlite3.connect(source)) as db:
        db.execute("CREATE TABLE parent (n INTEGER PRIMARY KEY)")
        db.execute("CREATE TABLE child (parent_id INTEGER REFERENCES parent(n))")
        db.execute("INSERT INTO child VALUES (3)")
        db.commit()
    assert inspect(source)["foreign_key_violations"] == {"child -> parent": 1}
    copy_sqlite(source, backup)
    copy_sqlite(backup, restore)
    assert inspect(restore)["integrity"]
    assert inspect(restore)["foreign_key_violations"] == {"child -> parent": 1}


def test_fresh_migration_reaches_merge_and_installs_sleep_guards(tmp_path):
    db = tmp_path / "fresh.db"
    migrate_disposable(db)
    state = inspect(db)
    assert state["revisions"] == ["7217297a4e06"]
    assert state["foreign_key_clean"]
    assert state["triggers"] >= {"sleep_overlap_insert", "sleep_overlap_update"}
