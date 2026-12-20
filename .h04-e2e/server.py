from __future__ import annotations

import uvicorn

from e2e_common import configure

configure()

from app.main import app  # noqa: E402


if __name__ == "__main__":
    uvicorn.run(app, host="0.0.0.0", port=18001, log_level="warning")

