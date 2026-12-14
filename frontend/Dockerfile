FROM node:22-bookworm-slim AS build
WORKDIR /ui
COPY package*.json ./
RUN npm ci
COPY public/ public/
COPY src/ src/
ENV REACT_APP_API_ORIGIN=/ GENERATE_SOURCEMAP=false
RUN npm run build

FROM nginxinc/nginx-unprivileged:stable-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /ui/build /usr/share/nginx/html
