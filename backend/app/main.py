from __future__ import annotations

from contextlib import asynccontextmanager
from typing import AsyncIterator

from fastapi import FastAPI, Request

from app.config import get_settings
from app.db import init_schema, open_db
from app.errors import register_exception_handlers
from app.routers import admin, ai, auth, files, households, sync
from app.schemas import HealthResponse
from app.time_utils import now_ms


@asynccontextmanager
async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    settings = get_settings()
    if (
        settings.environment == "production"
        and settings.jwt_secret == "dev-insecure-change-me-in-production"
    ):
        raise RuntimeError(
            "JWT_SECRET must be set to a strong random value in production (refusing insecure default)."
        )
    settings.uploads_path.mkdir(parents=True, exist_ok=True)
    db = await open_db(settings.db_path)
    await init_schema(db)
    app.state.db = db
    app.state.ai_job_tasks = set()
    try:
        yield
    finally:
        pending = list(getattr(app.state, "ai_job_tasks", ()))
        for task in pending:
            task.cancel()
        await db.close()


def create_app() -> FastAPI:
    app = FastAPI(
        title="PetPulse API",
        version="1.0.0",
        description="Lightweight ARM64 backend for PetPulse (com.petpulse.tracker).",
        lifespan=lifespan,
    )
    register_exception_handlers(app)

    @app.get("/health", response_model=HealthResponse, tags=["health"])
    async def health(request: Request) -> HealthResponse:
        db = request.app.state.db
        async with db.execute("SELECT 1") as cur:
            await cur.fetchone()
        return HealthResponse(status="ok", db="ok", serverTime=now_ms())

    app.include_router(auth.router)
    app.include_router(admin.router)
    app.include_router(households.router)
    app.include_router(sync.router)
    app.include_router(files.router)
    app.include_router(ai.router)
    return app


app = create_app()
