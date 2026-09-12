# syntax=docker/dockerfile:1.7
FROM python:3.12-slim

RUN addgroup --system --gid 10001 sentinal \
    && adduser --system --uid 10001 --gid 10001 --home /home/sentinal sentinal

WORKDIR /app
COPY ai/requirements.txt ./requirements.txt
RUN pip install --no-cache-dir -r requirements.txt
COPY ai/app ./app

USER 10001:10001
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
