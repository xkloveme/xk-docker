FROM alpine:edge
LABEL xkloveme="xkloveme@gmail.com"
ARG PNPM_VERSION=9.11.0
ENV PNPM_HOME=/root/.local/share/pnpm
ENV PATH=$PATH:$PNPM_HOME
RUN apk update \
    && apk add --no-cache --update curl nodejs npm git \
    && arch="$(apk --print-arch)" \
    && case "$arch" in \
         x86_64) pnpm_arch="x64" ;; \
         aarch64) pnpm_arch="arm64" ;; \
         *) echo "unsupported arch: $arch" >&2; exit 1 ;; \
       esac \
    && curl -fsSL --connect-timeout 15 --retry 5 --retry-delay 3 --retry-all-errors \
         "https://github.com/pnpm/pnpm/releases/download/v${PNPM_VERSION}/pnpm-linuxstatic-${pnpm_arch}" -o /bin/pnpm \
    && chmod +x /bin/pnpm \
    && apk del curl \
    && node -v && npm -v && pnpm -v \
    && pnpm config set registry https://registry.npmmirror.com/
