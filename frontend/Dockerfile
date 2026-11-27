FROM node:24-alpine AS build
WORKDIR /workspace
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.30-alpine@sha256:f5116ed4606f3eb015dd4a8e28cb9b351476dc0ad4bc6e9f93b19cec130cdf03 AS runtime
USER root
# Unused dynamic modules pin the old nginx build. Remove them, then install the reviewed patch.
# apk preserves the base image's modified non-root nginx.conf as a user configuration.
RUN apk del nginx-module-geoip nginx-module-image-filter nginx-module-njs nginx-module-xslt \
    && apk add --no-cache nginx=1.30.8-r0 \
    && apk upgrade --no-cache
ENV NGINX_ENVSUBST_FILTER=PROXY_SHARED_SECRET
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /workspace/dist/finora/browser /usr/share/nginx/html
USER 101
EXPOSE 8080
