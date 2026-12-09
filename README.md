# xk-docker

公司专用的运行/构建基础镜像：Node / Bun 基于 Alpine，Nginx 基于 `scratch`（只保留 nginx，体积最小）。Node 镜像内置 apk / npm / pnpm 国内加速源，Java 镜像内置 apk 阿里云源。

| 镜像 | 用途 | 标签 |
| --- | --- | --- |
| `xkloveme/xk-node` | Node.js + npm + pnpm + git | `16-alpine`、`18-alpine`、`20-alpine`、`latest` |
| `xkloveme/xk-bun` | 只跑 Bun 的运行时（bun / bunx / node 入口，无 nginx、无 git、无 curl） | `latest`、`1.4.5` |
| `xkloveme/xk-nginx` | 只保留 Nginx 的 scratch 极简镜像（含 brotli 模块，9.6 MB） | `latest`、`stable-alpine` |
| `registry.cn-hangzhou.aliyuncs.com/jxk/xk-java` | JDK 21 + FFmpeg（x264/AAC）+ LibreOffice(Writer/Impress) + 中文字体 | `21-ffmpeg-office` |

> aliyun 镜像源（公司内网）
```sh
docker pull registry.cn-hangzhou.aliyuncs.com/watone_docker/xk-node:[镜像版本号]
docker pull registry.cn-hangzhou.aliyuncs.com/watone_docker/xk-nginx:latest
```

## V16

```sh
docker pull xkloveme/xk-node:16-alpine
```

```sh
/ # node -v
v16.20.2
/ # npm -v
8.1.3
/ # pnpm -v
9.11.0
```

## V18

```sh
docker pull xkloveme/xk-node:18-alpine
```

```sh
/ # node -v
v18.19.1
/ # npm -v
9.6.6
/ # pnpm -v
9.11.0
```

## V20

```sh
docker pull xkloveme/xk-node:20-alpine
```

```sh
/ # node -v
v20.11.1
/ # npm -v
10.4.0
/ # pnpm -v
9.11.0
```

## Bun

`xk-bun` 是只跑 Bun 的镜像：alpine 底座，去掉 nginx / git / curl / npm / pnpm，只补 bun 自己缺的两个库。

| 组成 | 说明 |
| --- | --- |
| 底座 | `alpine:3.24`（构建参数 `ALPINE_IMAGE` 可覆盖） |
| bun | 1.4.5，`bun`、`bunx`、`node` 三个入口都在 `/usr/local/bin`，版本由 `BUN_VERSION` 指定 |
| 运行库 | `libstdc++`、`libgcc`（musl 版 bun 依赖）、`ca-certificates`（`bun install` / `fetch` 走 https） |
| 时区 | 只留 `Asia/Shanghai` 一个 zone 文件（全量 tzdata 约 3.5 MB），`TZ` 生效 |
| 包源 | `/root/.bunfig.toml` 指向 `https://registry.npmmirror.com` |
| 体积 | 112 MB（bun 二进制本身 95 MB），压缩后约 51 MB；旧版 nginx + bun 为 126 MB |

```sh
docker pull xkloveme/xk-bun:latest
```

```sh
$ docker run --rm xkloveme/xk-bun:latest
1.4.5
$ docker run --rm --entrypoint node xkloveme/xk-bun:latest -v
v26.3.0
```

构建（会断言 `bun --version` 与 `BUN_VERSION` 一致，不一致直接构建失败）：

```sh
./build.sh bun
# 或
docker build -f Dockerfile.bun --build-arg BUN_VERSION=1.4.5 -t xkloveme/xk-bun:latest .
```

Apple Silicon 上构建 amd64 镜像需加 `--platform linux/amd64`。

运行（入口就是 `bun`，所以第一条命令等价于 `bun run start`）：

```sh
docker run --rm -p 3000:3000 -v "$PWD:/app" xkloveme/xk-bun:latest run start
docker run --rm -v "$PWD:/app" xkloveme/xk-bun:latest install --frozen-lockfile
docker run --rm xkloveme/xk-bun:latest -e 'console.log("hi")'
```

要跑 `bun` 以外的命令，覆盖 entrypoint：

```sh
docker run --rm --entrypoint sh -v "$PWD:/app" xkloveme/xk-bun:latest -c 'ls -la /app'
```

没有 nginx：静态资源交给 CDN / 对象存储，或者用 `Bun.serve` 自己托管，或者单独起一个 `xk-nginx` 容器。

## nginx

`xk-nginx` 是只跑 nginx 的极简镜像：`scratch` 底座，只放 nginx 二进制 + 动态库 + 本仓库 conf，没有 apk、没有全量 tzdata、没有发行版自带的 `/etc/nginx` 样例配置。

| 组成 | 说明 |
| --- | --- |
| 底座 | `scratch`（Alpine 3.24 只用于构建阶段，不进产物） |
| nginx | 1.30.8，含 `http_ssl` / `http_v2` / `http_v3` / `gzip_static` 等，brotli 模块在 `/usr/lib/nginx/modules` |
| 运行库 | `libpcre2-8`、`libssl`、`libcrypto`、`libz`、`libbrotlienc`、`libbrotlicommon` + musl 加载器 |
| 配置 | 本仓库 `conf/`（`nginx.conf` + `mime.types`），另留空 `conf.d/`、`www/` 供挂载 |
| 时区 | 只保留 `Asia/Shanghai` 一个 zone 文件（全量 tzdata 约 2.8 MB），`TZ` 生效 |
| 证书 | `ca-certificates.crt`，反代 https 上游不缺根证书 |
| 体积 | 9.57 MB（旧版 alpine + nginx + tzdata 为 11.5 MB / 压缩后 4.24 MB vs 4.34 MB） |

```sh
docker pull xkloveme/xk-nginx:latest
```

```sh
$ docker run --rm xkloveme/xk-nginx:latest nginx -v
nginx version: nginx/1.30.8
```

构建（`chroot` 到最终 rootfs 跑 `nginx -t`，配置有错直接构建失败）：

```sh
./build.sh nginx
# 或
docker build -f Dockerfile.nginx -t xkloveme/xk-nginx:latest .
```

产物里没有 shell，`docker exec` 进不去 `sh`。需要 `sh` / `ls` / `wget` 之类工具时构建调试版（busybox，多约 1 MB）：

```sh
docker build --target shell -f Dockerfile.nginx -t xkloveme/xk-nginx:shell .
```

`user nginx`（uid 100）、`/var/lib/nginx/tmp/*`、`/var/log/nginx`、`/var/run` 都已按 Alpine 的默认布局建好；`conf/nginx.conf` 里 `include ./www/*.conf`、`include ./conf.d/*.conf` 对应的目录是空的，挂载自己的站点配置即可。

Apple Silicon 上构建 amd64 镜像需加 `--platform linux/amd64`。

## Java 21 + FFmpeg + LibreOffice

面向 Java 服务端的多媒体处理镜像：JDK 21、FFmpeg（含 x264/AAC）、LibreOffice 无界面转换、Noto CJK 中文字体。字体是必需的——否则 soffice 转 PDF、ffmpeg 烧字幕都会出现方框。

```sh
docker pull registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office
```

| 组件 | 版本 / 路径 |
| --- | --- |
| 基础镜像 | `eclipse-temurin:21.0.8_9-jdk-alpine-3.22` |
| JDK | 21（`java` 在 PATH 中） |
| FFmpeg / FFprobe | `/usr/bin/ffmpeg`、`/usr/bin/ffprobe`（ENV `FFMPEG_PATH` / `FFPROBE_PATH`） |
| LibreOffice | `soffice`（ENV `SOFFICE_PATH`），仅 writer + impress |
| 字体 | `font-noto-cjk` |

构建时已断言关键能力，任何一项缺失都会让 `docker build` 直接失败：ffmpeg 过滤器（`scale`、`xfade`、`concat`、`acrossfade`、`trim` 等）、`xfade` 转场（`dissolve` / `fadeblack` / `slideleft`）、`libx264` 与 `aac` 编码器、`soffice` 可执行。

### 构建与推送

```sh
docker login registry.cn-hangzhou.aliyuncs.com
docker build -f Dockerfile.java -t registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office .
docker push registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office
```

先打成简短本地 tag、推送时再补全地址也可以，只是推送前必须 `docker tag`，否则 `docker push` 找不到该仓库的 tag：

```sh
docker build -f Dockerfile.java -t xk-java:21-ffmpeg-office .
docker tag xk-java:21-ffmpeg-office registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office
docker push registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office
```

首次构建在笔记本上约 10～20 分钟（`libreoffice-*` 与 Qt 依赖较重），建议开启 buildx 缓存；Apple Silicon 上构建 amd64 镜像需加 `--platform linux/amd64`。

### 运行示例

```sh
# 校验环境
docker run --rm registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office \
  sh -c 'java -version && ffmpeg -version | head -1 && soffice --version'

# 两段视频拼接 + 画面交叉淡化、音频交叉淡入淡出
docker run --rm -v "$PWD/data:/data" -w /data \
  registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office \
  ffmpeg -y -i a.mp4 -i b.mp4 \
    -filter_complex "[0:v]scale=1280:720,setsar=1[a];[1:v]scale=1280:720,setsar=1[b];[a][b]xfade=transition=dissolve:duration=1:offset=4,format=yuv420p[v];[0:a][1:a]acrossfade=d=1[au]" \
    -map "[v]" -map "[au]" -c:v libx264 -c:a aac out.mp4

# Word / PPT 转 PDF
docker run --rm -v "$PWD/data:/data" \
  registry.cn-hangzhou.aliyuncs.com/jxk/xk-java:21-ffmpeg-office \
  soffice --headless --convert-to pdf --outdir /data /data/input.docx
```

注意：LibreOffice 转换需要可写的 HOME，默认 `root` 用户可直接运行；若切换为非 root 用户，需设置可写的 `HOME` 或挂载用户目录。

## 版本标签说明

### Node.js 镜像
- `16-alpine`: Node.js 16 版本
- `18-alpine`: Node.js 18 版本
- `20-alpine`: Node.js 20 版本
- `latest`: 最新版本（指向 Node.js 20）

### Nginx 镜像
- `latest`: 最新版本
- `stable-alpine`: 稳定版本

### Bun 镜像
- `latest`: 最新版本
- `1.4.5`: 版本号与内置 Bun 版本一致

### Java 镜像
- `21-ffmpeg-office`: JDK 21 + FFmpeg + LibreOffice（writer/impress）+ Noto CJK 字体，发布在 `jxk` 仓库

## Dockerfile 一览

| Dockerfile | 基础镜像 | 产物 tag |
| --- | --- | --- |
| `Dockerfile` | `alpine:edge` | 未被 `build.sh` / CI 引用，仅手动构建 |
| `Dockerfile.16` | `alpine:3.15` | `xkloveme/xk-node:16-alpine` |
| `Dockerfile.18` | `alpine:3.18` | `xkloveme/xk-node:18-alpine` |
| `Dockerfile.20` | `alpine:edge` | `xkloveme/xk-node:20-alpine` |
| `Dockerfile.24` | `alpine:3.8` | 未发布；基础镜像疑似写错（3.8 源里 node 只有 8.14），构建前应先改成 `alpine:3.24` |
| `Dockerfile.26` | `alpine:3.24.2` | 预留，未发布 |
| `Dockerfile.bun` | `alpine:3.24`（`fetch` 阶段下载 bun） | `xkloveme/xk-bun:latest`、`xkloveme/xk-bun:1.4.5` |
| `Dockerfile.nginx` | `scratch`（构建阶段 `alpine:3.24`） | `xkloveme/xk-nginx:latest`、`stable-alpine`；`--target shell` 产出调试版 |
| `Dockerfile.java` | `eclipse-temurin:21.0.8_9-jdk-alpine-3.22` | `jxk/xk-java:21-ffmpeg-office` |

> Node 系列统一由 `build.sh` 构建推送：`./build.sh 20` 或 `./build.sh all`；Bun 镜像 `./build.sh bun`，已是独立最小镜像，不再依赖 `xk-nginx`。CI 里 Node / Nginx / Bun 三套镜像并行构建；Java 镜像未接入 CI，需手工构建推送。

## 贡献指南

1. Fork 本仓库
2. 创建特性分支：`git checkout -b feature/AmazingFeature`
3. 提交改动：`git commit -m 'Add some AmazingFeature'`
4. 推送分支：`git push origin feature/AmazingFeature`
5. 提交 Pull Request

## 许可证

本项目采用 MIT 许可证 - 查看 [LICENSE](LICENSE) 文件了解详情

## 联系方式

- 作者：xkloveme
- 邮箱：xkloveme@gmail.com
- 项目链接：[https://github.com/xkloveme/xk-docker](https://github.com/xkloveme/xk-docker)

## 更新日志

### [1.3.0] - 2026-12-09
- `xk-bun` 改为独立镜像：`alpine:3.24` 底座，去掉 nginx / git / curl / npm / pnpm，只补 `libstdc++`、`libgcc`、`ca-certificates`
- `xk-bun` 体积 126 MB → 112 MB（压缩后 59 MB → 51 MB），并去掉对 `xk-nginx` 的构建依赖
- `xk-bun` 时区只保留 `Asia/Shanghai`，入口改为 `ENTRYPOINT ["bun"]`（`docker run 镜像 run start` 即 `bun run start`）
- `xk-nginx` 改为 `scratch` 极简镜像：Alpine 3.19.1 → 3.24、nginx 1.24.0 → 1.30.8，去掉 apk / 全量 tzdata / 发行版默认配置
- `xk-nginx` 体积 11.5 MB → 9.57 MB（压缩后 4.34 MB → 4.24 MB），新增 `--target shell` 调试变体
- CI：`build-bun` 不再 `needs: build-nginx`，去掉 `XK_NGINX_IMAGE` 构建参数

### [1.2.0] - 2026-12-09
- `xk-bun` 改为基于 `xk-nginx:latest` 构建（Alpine 3.19 + nginx 1.24 + brotli），镜像内同时具备 nginx 与 bun
- Bun 二进制改从 npmmirror 下载并回落 GitHub Releases，去掉已失效的 `ghproxy.cc`
- `node` 兼容入口改为包装脚本，支持 `node -v` / `node --version`
- 修复 CI：`xk-bun` 接入工作流（`build-bun` 依赖 `build-nginx`）；Node 系列 Dockerfile 的 pnpm 下载去 `ghproxy.cc` 并区分 amd64 / arm64；修正 tags 里的空行；矩阵改 `fail-fast: false`；PR 只构建不推送

### [1.1.0] - 2025-11-09
- 新增 Java 21 多媒体镜像：`Dockerfile.java`（JDK 21 + FFmpeg + LibreOffice + 中文字体）
- 补充 Dockerfile 一览表与 Node 镜像拉取 tag 说明

### [1.0.0] - 2024-03-17
- 初始版本发布
- 支持 Node.js 16、18、20 版本
- 支持 Nginx 镜像构建
- 添加多架构支持