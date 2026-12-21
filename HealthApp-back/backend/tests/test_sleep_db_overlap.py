"""Independent SQLite connections, without relying on API prechecks."""
from concurrent.futures import ThreadPoolExecutor
from threading import Barrier

from sqlalchemy import create_engine
from sqlalchemy.exc import IntegrityError

from app.db.sleep_overlap import install_sleep_overlap, is_sleep_overlap


def test_concurrent_sleep_writes(tmp_path):
    engine = create_engine(f"sqlite:///{tmp_path / 'sleep.db'}")
    with engine.begin() as conn:
        conn.exec_driver_sql("CREATE TABLE sleep_records (id INTEGER PRIMARY KEY, user_id INTEGER, sleep_start TEXT, sleep_end TEXT)")
        install_sleep_overlap(conn)
    barrier = Barrier(2)

    def write():
        barrier.wait(timeout=5)
        try:
            with engine.begin() as conn:
                conn.exec_driver_sql("INSERT INTO sleep_records (user_id, sleep_start, sleep_end) VALUES (1, '2026-05-01 23:00', '2026-05-02 07:00')")
            return True
        except IntegrityError as exc:
            assert is_sleep_overlap(exc)
            return False

    with ThreadPoolExecutor(max_workers=2) as pool:
        assert sorted(pool.map(lambda _: write(), range(2))) == [False, True]
    with engine.begin() as conn:
        assert conn.exec_driver_sql("SELECT count(*) FROM sleep_records").scalar() == 1
        conn.exec_driver_sql("INSERT INTO sleep_records VALUES (2, 1, '2026-05-02 07:00', '2026-05-02 09:00')")
        conn.exec_driver_sql("INSERT INTO sleep_records VALUES (3, 2, '2026-05-01 23:00', '2026-05-02 07:00')")
        conn.exec_driver_sql("UPDATE sleep_records SET sleep_end = sleep_end WHERE id = 1")
    engine.dispose()
