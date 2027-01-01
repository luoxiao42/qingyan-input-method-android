# 轻言 0.4.6 预览版 · 一个安装包，语音模型按需下载

**[下载轻言 APK](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.6-preview/qingyan-arm64-preview.apk)** · Android 8.0 及以上 · ARM64

原标准版和 Qwen 离线版都可以直接覆盖安装。保留原应用即可沿用配置、学习记录和已下载模型。打字内置 v30 词典，实时 ASR 不需要下载离线模型。

## 语音怎么选

- **实时听写** · 推荐腾讯混元或豆包，边说边出字。需要自己的服务凭据，录音发给所选服务。
- **智能整理** · Paraformer 在本机听写，DeepSeek 等服务整理文字。录音留在手机，文字和相关提示会发送给所选服务。
- **本机听写** · 选 Paraformer（232 MiB）、Qwen 0.6B（803 MiB）或 Qwen 1.7B（1.47 GiB）。点「下载并启用」才下载。默认离线，1.7B 可单独开启 DeepSeek 纠错建议，点选才替换。

Qwen 需要 Android 9 及以上、支持 FP16 和 dotprod 的 ARM64 处理器。1.7B 适合中英混说和长句，连续使用可能增加发热。手机上打开「语音输入 → 本机听写 → 1.7B」，可直接下载，失败自动换线。也能从「备用线路与本地导入」选取已下载的专用 GGUF。

[1.7B 专用模型](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/qwen17-v1/qingyan-qwen3-asr-1.7b-zh-en-v1.gguf) · [备用镜像与校验值](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.6-preview/offline-asr/qwen/README.md#mirrors) · [模型许可与修改说明](https://github.com/luoxiao42/qingyan-input-method-android/releases/tag/qwen17-v1)

## 稳定性与体验

- 修复流式听写修改前文后，手动标点附近可能重复或漏字的问题。离线识别明确返回空结果时，不再把临时预览当作定稿。
- 等待云端听写时移动光标，保留结果供手动取回。取消录音后忽略迟到的响应。
- 文A 在同一输入框重启时尽量保留草稿，位置不确定时暂停替换。切换数字和大小写不会无故中断翻译。
- 输入框拒绝写入时保留拼音候选，方便直接重试。粘贴保留原文空格和标点。
- 键盘切换只留全拼、九键和语音。录音球随音量起伏，空闲时停止动画。

## English · Qingyan 0.4.6 preview

One ARM64 APK upgrades both previous editions. Speech models download on demand. Choose Paraformer, Qwen 0.6B or Qwen 1.7B under **语音输入 → 本机听写**. The 1.7B pack now supports direct downloads, automatic mirror fallback and local import. Qwen requires Android 9+ and compatible hardware. Local dictation stays offline unless you opt into cloud assistance.

This update improves dictation after manual edits, draft recovery, translation continuity, retrying rejected commits, literal paste and recording feedback. [English guide](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.6-preview/README.en.md)

## 源码与核验

[配套源码包](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.6-preview/qingyan-source.zip) · [SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.6-preview/SHA256SUMS)

将 APK、配套源码包和校验清单放在同一目录，执行 `shasum -a 256 -c SHA256SUMS`。APK 内的 `assets/legal/SOURCE.sha256` 与配套源码包的 `SOURCE.sha256` 一致。GitHub 自动生成的整仓归档未包含构建时生成的校验清单。

[使用手册](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.6-preview/GUIDE.md) · [第三方声明](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.6-preview/NOTICE.md) · [版本差异](https://github.com/luoxiao42/qingyan-input-method-android/compare/v0.4.5-preview...v0.4.6-preview)
