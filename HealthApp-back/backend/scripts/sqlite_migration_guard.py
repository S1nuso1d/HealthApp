"""Create and rehearse a SQLite migration without mutating its source.

This tool does not promote or overwrite a database. Stop all writers before
making a durable candidate and before any independently approved cutover.
"""

from __future__ import annotations

import argparse
import os
import sqlite3
import subprocess
import sys
import tempfile
from contextlib import closing
from collections import Counter
from pathlib import Path

BACKEND = Path(__file__).resolve().parents[1]
SQLITE_HEADER = b"SQLite format 3\x00"
MERGE_REVISION = "7217297a4e06"
SLEEP_TRIGGERS = {"sleep_overlap_insert", "sleep_overlap_update"}


def source_path(path: Path) -> Path:
    source = path.resolve(strict=True)
    if not source.is_file():
        raise ValueError("Source must be a SQLite file.")
    with source.open("rb") as stream:
        if stream.read(len(SQLITE_HEADER)) != SQLITE_HEADER:
            raise ValueError("Source does not have a SQLite header.")
    return source


def exists_including_symlink(path: Path) -> bool:
    return path.exists() or path.is_symlink()


def new_destination(path: Path) -> Path:
    target = path.parent.resolve(strict=True) / path.name
    if not target.parent.is_dir():
        raise ValueError("Destination parent must exist.")
    if any(exists_including_symlink(Path(str(target) + suffix)) for suffix in ("", "-wal", "-shm", "-journal")):
        raise FileExistsError("Destination or a SQLite sidecar already exists. Nothing was overwritten.")
    return target


def read_only(path: Path):
    return sqlite3.connect(path.as_uri() + "?mode=ro", uri=True, timeout=5)


def inspect(path: Path) -> dict:
    src = source_path(path)
    with closing(read_only(src)) as db:
        integrity = db.execute("PRAGMA integrity_check").fetchall() == [("ok",)]
        # No row IDs or stored values leave this inspection.
        fk_by_table = Counter(f"{row[0]} -> {row[2]}" for row in db.execute("PRAGMA foreign_key_check"))
        schema = {
            kind: {name for (name,) in db.execute(
                "select name from sqlite_schema where type=? and name not like 'sqlite_%'", (kind,)
            )}
            for kind in ("table", "trigger")
        }
        revisions = (
            [str(row[0]) for row in db.execute("select version_num from alembic_version order by version_num")]
            if "alembic_version" in schema["table"]
            else []
        )
        columns = {
            table: {name for name, in db.execute("select name from pragma_table_info(?)", (table,))}
            for table in sorted(schema["table"])
        }
    return {
        "integrity": integrity,
        "foreign_key_clean": not fk_by_table,
        "foreign_key_violations": dict(sorted(fk_by_table.items())),
        "revisions": revisions,
        "triggers": schema["trigger"],
        "columns": columns,
    }


def copy_sqlite(source: Path, destination: Path) -> Path:
    src = source_path(source)
    target = new_destination(destination)
    # O_EXCL also guards against races and denies non-file aliases.
    fd = os.open(target, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    os.close(fd)
    try:
        # sqlite3 backup captures a consistent snapshot including committed WAL data.
        with closing(read_only(src)) as original, closing(sqlite3.connect(target)) as backup:
            original.backup(backup)
        state = inspect(target)
        if not state["integrity"]:
            raise ValueError("Backup integrity check failed.")
        return target
    except BaseException:
        for suffix in ("", "-wal", "-shm", "-journal"):
            Path(str(target) + suffix).unlink(missing_ok=True)
        raise


def alembic_command(paths: list[str], target: Path) -> bool:
    env = {
        **os.environ,
        "DATABASE_URL": "sqlite:///" + target.as_posix(),
        "PYTHON_DOTENV_DISABLED": "1",
        "APP_ENV": "dev",
        "LLM_ENABLED": "false",
    }
    run = subprocess.run(
        [sys.executable, "-m", "alembic", *paths],
        cwd=BACKEND,
        env=env,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        timeout=120,
        check=False,
    )
    return run.returncode == 0


def model_column_drift(columns: dict[str, set[str]]) -> tuple[list[str], list[str]]:
    # Import metadata from the checkout, never from a live service or database.
    os.environ["PYTHON_DOTENV_DISABLED"] = "1"
    os.environ["DATABASE_URL"] = "sqlite://"
    sys.path.insert(0, str(BACKEND))
    import app.models  # noqa: F401
    from app.db.database import Base

    missing = []
    extra = []
    for table in Base.metadata.sorted_tables:
        expected = set(table.columns.keys())
        known = columns.get(table.name)
        if known is None:
            missing.append(f"{table.name}.*")
        else:
            missing.extend(f"{table.name}.{col}" for col in sorted(expected - known))
            extra.extend(f"{table.name}.{col}" for col in sorted(known - expected))
    return sorted(missing), sorted(extra)


def print_status(state: dict, model: bool = False) -> None:
    print("Revisions: " + (", ".join(state["revisions"]) or "unversioned"))
    print(f"SQLite integrity: {'PASS' if state['integrity'] else 'FAIL'}")
    print(f"Foreign keys: {'PASS' if state['foreign_key_clean'] else 'FAIL'}")
    if state["foreign_key_violations"]:
        print("FK violations by child and parent table (counts only): " + ", ".join(
            f"{table}={count}" for table, count in state["foreign_key_violations"].items()
        ))
    print(f"Sleep overlap triggers: {len(SLEEP_TRIGGERS & state['triggers'])}/2")
    if model:
        missing, extra = model_column_drift(state["columns"])
        print("Missing ORM tables/columns: " + (", ".join(missing) or "none"))
        print("Extra columns in ORM-managed tables: " + (", ".join(extra) or "none"))


def migrate_disposable(target: Path, allowed_fk_violations: dict | None = None) -> None:
    if not alembic_command(["upgrade", "head"], target):
        raise RuntimeError("Alembic upgrade failed on the disposable candidate; source was not changed.")
    state = inspect(target)
    print_status(state, model=True)
    if not state["integrity"]:
        raise RuntimeError("Integrity verification failed after migration.")
    if state["foreign_key_violations"] != (allowed_fk_violations or {}):
        raise RuntimeError("Foreign-key violations changed after migration; candidate was not accepted.")
    if state["revisions"] != [MERGE_REVISION] or not SLEEP_TRIGGERS <= state["triggers"]:
        raise RuntimeError("Unexpected revision or missing sleep-overlap protection.")
    print("Alembic full model-diff check: " + (
        "PASS" if alembic_command(["check"], target) else "DRIFT (inspect before cutover)"
    ))


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    modes = parser.add_subparsers(dest="command", required=True)
    for command in ("backup", "restore-new"):
        sub = modes.add_parser(command)
        sub.add_argument("--source", required=True, type=Path)
        sub.add_argument("--destination", required=True, type=Path)
    verify = modes.add_parser("verify")
    verify.add_argument("--source", required=True, type=Path)
    rehearse = modes.add_parser("rehearse")
    source = rehearse.add_mutually_exclusive_group(required=True)
    source.add_argument("--source", type=Path)
    source.add_argument("--fresh", action="store_true")
    rehearse.add_argument(
        "--diagnostic-allow-existing-fk", action="store_true",
        help="Inspect migration on a disposable dirty copy; never approve that copy for cutover.",
    )
    args = parser.parse_args()
    try:
        if args.command in ("backup", "restore-new"):
            copied = copy_sqlite(args.source, args.destination)
            state = inspect(copied)
            print_status(state)
            print("Created a structurally verified new copy. No existing file was overwritten.")
            if not state["foreign_key_clean"]:
                print("Warning: source foreign-key violations were preserved in the backup; do not promote it.")
        elif args.command == "verify":
            state = inspect(args.source)
            print_status(state, model=True)
            return 0 if state["integrity"] and state["foreign_key_clean"] else 1
        else:
            with tempfile.TemporaryDirectory(prefix="healthapp-migration-") as directory:
                candidate = Path(directory) / "candidate.db"
                allowed_fk = {}
                if args.source:
                    copy_sqlite(args.source, candidate)
                    print("Before:")
                    before = inspect(candidate)
                    print_status(before)
                    if not before["foreign_key_clean"]:
                        if not args.diagnostic_allow_existing_fk:
                            raise RuntimeError("Foreign-key violations already exist. Rehearsal stopped before upgrade.")
                        allowed_fk = before["foreign_key_violations"]
                        print("DIAGNOSTIC ONLY: pre-existing foreign-key violations; cutover is not approved.")
                print("After:")
                migrate_disposable(candidate, allowed_fk)
            print("Rehearsal complete. The temporary candidate was deleted.")
    except (OSError, sqlite3.Error, ValueError, RuntimeError, subprocess.SubprocessError) as error:
        # Don't leak driver diagnostics, SQL arguments or any stored values.
        if isinstance(error, (FileExistsError, RuntimeError, ValueError)):
            print(str(error), file=sys.stderr)
        else:
            print(f"Operation stopped safely ({type(error).__name__}).", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
