FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    PIP_NO_CACHE_DIR=1 \
    PIP_DISABLE_PIP_VERSION_CHECK=1

WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

RUN groupadd --gid 10001 petpulse \
    && useradd --uid 10001 --gid 10001 --create-home --shell /usr/sbin/nologin petpulse \
    && mkdir -p /data/uploads \
    && chown -R petpulse:petpulse /app /data

COPY --chown=petpulse:petpulse app ./app

USER petpulse

EXPOSE 8000

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "1"]
