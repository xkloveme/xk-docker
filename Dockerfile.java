FROM swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/eclipse-temurin:21.0.8_9-jdk-alpine-3.22

RUN set -eux; \
    sed -i 's/dl-cdn.alpinelinux.org/mirrors.aliyun.com/g' /etc/apk/repositories; \
    apk add --no-cache ffmpeg libreoffice-writer libreoffice-impress font-noto-cjk; \
    test -x /usr/bin/soffice; \
    for filter in scale pad fps setsar format tpad trim settb setpts xfade \
        aresample aformat apad atrim asetpts anullsrc concat acrossfade; do \
        ffmpeg -hide_banner -filters 2>/dev/null | grep -Eq "[[:space:]]${filter}[[:space:]]"; \
    done; \
    ffmpeg -hide_banner -h filter=xfade 2>&1 | grep -q dissolve; \
    ffmpeg -hide_banner -h filter=xfade 2>&1 | grep -q fadeblack; \
    ffmpeg -hide_banner -h filter=xfade 2>&1 | grep -q slideleft; \
    ffmpeg -hide_banner -encoders 2>/dev/null | grep -Eq '[[:space:]]libx264[[:space:]]'; \
    ffmpeg -hide_banner -encoders 2>/dev/null | grep -Eq '[[:space:]]aac[[:space:]]'; \
    ffprobe -hide_banner -version >/dev/null

ENV FFMPEG_PATH=/usr/bin/ffmpeg \
    FFPROBE_PATH=/usr/bin/ffprobe \
    SOFFICE_PATH=/usr/bin/soffice
