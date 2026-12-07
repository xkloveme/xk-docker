# xk-docker

公司专用的运行/构建基础镜像，均基于 Alpine。Node 镜像内置 apk / npm / pnpm 国内加速源，Java 镜像内置 apk 阿里云源。

| 镜像 | 用途 | 标签 |
| --- | --- | --- |
| `xkloveme/xk-node` | Node.js + npm + pnpm + git | `16-alpine`、`18-alpine`、`20-alpine`、`latest` |
| `xkloveme/xk-bun` | Bun.js（bun / bunx / node 兼容入口）+ git | `latest` |
| `xkloveme/xk-nginx` | Nginx（含 brotli 模块） | `latest`、`stable-alpine` |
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

最小 Bun 运行/构建镜像：Alpine + Bun 静态二进制（musl）+ git，无 Node.js / npm / pnpm。内置 `ghproxy.cc` 下载加速与 npmmirror 安装源，支持 amd64 / arm64。

```sh
docker pull xkloveme/xk-bun:latest
```

```sh
/ # bun --version
1.4.5
```

| 组件 | 说明 |
| --- | --- |
| Bun | `bun` / `bunx`（`/usr/local/bin`），版本由构建参数 `BUN_VERSION` 指定 |
| node 兼容入口 | `/usr/local/bun-node-fallback-bin/node` 指向 bun，供 postinstall 脚本调用 `node` |
| 包源 | 全局 `~/.bunfig.toml` 指向 `https://registry.npmmirror.com` |
| git | 安装 git 依赖时需要 |

构建时已断言 `bun --version` 与 `BUN_VERSION` 一致、`bunx` / `node` 入口可执行、JS 执行正常，任一失败即 `docker build` 失败：

```sh
docker build -f Dockerfile.bun --build-arg BUN_VERSION=1.4.5 -t xkloveme/xk-bun:latest .
```

Apple Silicon 上构建 amd64 镜像需加 `--platform linux/amd64`。

## nginx

```sh
docker pull xkloveme/xk-nginx:latest
```

```sh
/ # nginx -v
nginx version: nginx/1.26.2
```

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
| `Dockerfile.bun` | `alpine:3.24.2` | `xkloveme/xk-bun:latest`（未接入 CI，手动构建） |
| `Dockerfile.nginx` | `alpine:3.19.1` | `xkloveme/xk-nginx:latest` |
| `Dockerfile.java` | `eclipse-temurin:21.0.8_9-jdk-alpine-3.22` | `jxk/xk-java:21-ffmpeg-office` |

> Node 系列统一由 `build.sh` 构建推送：`./build.sh 20` 或 `./build.sh all`；Java 镜像未接入 CI，需手工构建推送。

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

### [1.1.0] - 2025-11-09
- 新增 Java 21 多媒体镜像：`Dockerfile.java`（JDK 21 + FFmpeg + LibreOffice + 中文字体）
- 补充 Dockerfile 一览表与 Node 镜像拉取 tag 说明

### [1.0.0] - 2024-03-17
- 初始版本发布
- 支持 Node.js 16、18、20 版本
- 支持 Nginx 镜像构建
- 添加多架构支持