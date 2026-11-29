FROM node:22.22.3-bookworm-slim AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN npx --yes npm@11.6.4 ci
COPY . .
RUN npm run build

FROM nginx:1.30.0-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist/armp/browser/ /usr/share/nginx/html/
