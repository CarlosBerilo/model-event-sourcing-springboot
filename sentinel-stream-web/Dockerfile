FROM node:22-alpine AS build
WORKDIR /app
COPY sentinel-stream-web/package*.json ./
RUN npm ci
COPY sentinel-stream-web/ ./
RUN npm run build

FROM nginx:1.27-alpine
COPY sentinel-stream-web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
