FROM python:3.12-slim

WORKDIR /app
COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
RUN groupadd --system app && useradd --system --gid app --home-dir /app app \
    && mkdir -p /data && chown app:app /data

ENV PYTHONUNBUFFERED=1
ENV PORT=8080
ENV SHELF_SENSE_DB_PATH=/data/shelfsense.sqlite3
EXPOSE 8080
USER app
CMD ["sh", "-c", "uvicorn app.main:app --host 0.0.0.0 --port ${PORT:-8080}"]
