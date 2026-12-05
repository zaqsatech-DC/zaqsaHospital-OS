FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt .
RUN pip install --no-cache-dir --default-timeout=120 --retries 5 -r requirements.txt
COPY . .
EXPOSE 8094
CMD ["sh", "-c", "uvicorn main:app --host 0.0.0.0 --port ${PORT:-8094} --workers ${UVICORN_WORKERS:-1}"]
