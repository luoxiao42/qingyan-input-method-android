# 轻言 0.4.7 预览版 · v31 动词搭配与人物词库、26 键短音节邻键补位、分体布局优化

**[下载轻言 APK](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.7-preview/qingyan-arm64-preview.apk)** · Android 8.0 及以上 · ARM64

统一安装包可直接覆盖升级旧版，保留原有配置、学习记录与已下载语音模型。内置 [v31 词典](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.7-preview/docs/spoken.md#v31-动词搭配)（184,461 个词形、185,033 条读音）。

## 本版更新

- **v31 词典扩充（+281 条）**：新增「刷到」「忘带」「拧不开」「没打到车」「充完电」「解绑」等 213 条日常动词搭配，以及「马斯克」「黄仁勋」「扎克伯格」「梁文锋」「宇树科技」「米哈游」等 68 个常见人物与产品专名。全部通过完整九键编码零冲突及 20,489 组九键双字码前五零变动核验。
- **26 键短音节邻键安全补位（第 3 位）**：输入 2～4 键短音节（如 `ke`、`se`、`shu`、`zao`、`fe`）时，在候选第 3 位克制补出高频邻键单字（如 `ke` 补出「了」、`se` 补出「的」）。不改变第 1/2 位及空格默认上屏，保留真实读音，不会污染个人词库，不影响纯辅音简拼（如 `yw`、`dr`）或继续输入长词。
- **折叠屏/大屏分体布局与设置页精简**：可用宽度达到 560 dp 时 26 键左右分体支持双侧 `G/V` 重复键、双侧空格移光标与长按听写，优化首页与各设置页入口与文案；快捷短语支持 2～32 位字母或九键数字缩写。

## 语音模型（按需下载）

- **实时听写** · 推荐腾讯混元或豆包，边说边出字，需填写自己的服务凭据。
- **智能整理** · Paraformer 在本机听写，DeepSeek 等服务整理文字。
- **本机听写** · 支持 Paraformer（232 MiB）、Qwen 0.6B（803 MiB）或 Qwen 1.7B（1.47 GiB），点「下载并启用」才下载，默认离线。

[1.7B 专用模型](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/qwen17-v1/qingyan-qwen3-asr-1.7b-zh-en-v1.gguf) · [备用镜像与校验值](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.7-preview/offline-asr/qwen/README.md#mirrors) · [模型许可与修改说明](https://github.com/luoxiao42/qingyan-input-method-android/releases/tag/qwen17-v1)

## English · Qingyan 0.4.7 preview

One ARM64 APK upgrades previous editions in place while keeping your settings and downloaded speech models.

- **Dictionary v31 (+281 entries)**: adds 213 everyday verb phrases and 68 public figures/product names with zero T9 full-code collisions and zero top-5 regressions across 20,489 nine-key pair codes.
- **26-key short-syllable neighbor fallback (slot #3)**: safely surfaces a single high-frequency adjacent-key character (e.g. `ke` → `了`, `se` → `的`) in slot #3 without changing slot #1/#2, preedit spelling, consonant shorthands, or personal learning.
- **Split layout & settings polish**: refined 560dp+ split 26-key keyboard (`G/V` on both halves, dual space gestures) and streamlined settings screens. [English guide](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.7-preview/README.en.md)

## 源码与核验

[配套源码包](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.7-preview/qingyan-source.zip) · [SHA256SUMS](https://github.com/luoxiao42/qingyan-input-method-android/releases/download/v0.4.7-preview/SHA256SUMS)

将 APK、配套源码包和校验清单放在同一目录，执行 `shasum -a 256 -c SHA256SUMS`。APK 内的 `assets/legal/SOURCE.sha256` 与配套源码包的 `SOURCE.sha256` 一致。

[使用手册](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.7-preview/GUIDE.md) · [第三方声明](https://github.com/luoxiao42/qingyan-input-method-android/blob/v0.4.7-preview/NOTICE.md) · [版本差异](https://github.com/luoxiao42/qingyan-input-method-android/compare/v0.4.6-preview...v0.4.7-preview)
