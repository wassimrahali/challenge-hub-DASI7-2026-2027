FROM python:3.11-slim-bookworm

RUN apt-get update \
    && apt-get install -y --no-install-recommends openjdk-17-jdk-headless tar \
    && rm -rf /var/lib/apt/lists/*

USER 65534:65534
WORKDIR /workspace
