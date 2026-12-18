# Tags say the version, digests make the build reproducible. Node 22.24, nginx 1.31.7
FROM node:22-alpine@sha256:83d923b3c7447fd998cbada9d918d67f64efc7375a104f4ce681f0e8cd496400 AS build
WORKDIR /build

# Dependencies first, so changing the code does not install them again
COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build

# Runs as a user without root, listening on 8080
FROM nginxinc/nginx-unprivileged:alpine@sha256:b5047b9b76845eac124358373c6852377c52e4b05834a47647e955dd91cb8f1e
COPY nginx/default.conf /etc/nginx/conf.d/default.conf
COPY nginx/security-headers.conf /etc/nginx/snippets/security-headers.conf
COPY --from=build /build/dist/ /usr/share/nginx/html/
EXPOSE 8080
