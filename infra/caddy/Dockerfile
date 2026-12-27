# Contexto de build: raíz del repositorio (docker build -f infra/caddy/Dockerfile .)
FROM node:22-alpine AS web-build
WORKDIR /app

ARG EXPO_PUBLIC_API_URL
ENV EXPO_PUBLIC_API_URL=$EXPO_PUBLIC_API_URL
ENV NODE_ENV=production
ENV EXPO_NO_TELEMETRY=1

COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci

COPY frontend/ ./
RUN npx expo export --platform web --output-dir dist

FROM caddy:2.9-alpine AS proxy
COPY --from=web-build /app/dist /srv/www
COPY infra/caddy/Caddyfile /etc/caddy/Caddyfile
