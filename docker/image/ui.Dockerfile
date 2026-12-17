# syntax=docker/dockerfile:1@sha256:572cebbc2b15e6f84c077742952674889cb63cd5e9b80abdffcbe587b6f19183
FROM node:24.24.0-bookworm-slim@sha256:115c0283a4266dd3efe6c0cd3841738842d8fd66fb8b4fd2eebbaee2ff7d27b8 AS toolchain
WORKDIR /app
ENV NG_CLI_ANALYTICS=false

FROM toolchain AS frontend
COPY frontend/package*.json ./
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY frontend/angular.json frontend/tsconfig.json frontend/proxy.conf.mjs ./
COPY frontend/src/ src/
COPY frontend/scripts/ scripts/
RUN chown node:node /app
USER node
CMD ["node", "scripts/start.mjs", "--host", "0.0.0.0"]

FROM toolchain AS observatory-build
COPY observatory/package*.json ./
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY observatory/data/ data/
COPY observatory/src/ src/
COPY observatory/scripts/ scripts/
COPY imagenes/ /imagenes/
COPY docs/auditoria-seguridad/data/ /docs/auditoria-seguridad/data/
RUN npm run validate && npm run build

FROM toolchain AS observatory
COPY --from=observatory-build /app/dist/ dist/
COPY observatory/scripts/serve.mjs scripts/
USER node
CMD ["node", "scripts/serve.mjs", "--container"]
